package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.item.ItemStack;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.utils.render.BlockGlassScene;

@Environment(EnvType.CLIENT)
public final class GlintFx {
   private static final RenderPipeline ITEM_PIPELINE = pipeline("gear_material_item", true);
   private static final RenderPipeline GLASS_PIPELINE = glassPipeline("glass_item", false);
   private static final RenderPipeline GLASS_GLINT_PIPELINE = glassPipeline("glass_item_glint", true);
   private static final Map<Identifier, RenderLayer> GLASS_GLINT_LAYERS = new HashMap<>();
   private static final Identifier GLASS_PARAMS = Identifier.of("goobaa", "textures/misc/glass_item_params");
   private static final Map<Identifier, RenderLayer> GLASS_LAYERS = new HashMap<>();
   private static final Map<RenderLayer, Boolean> GLASS = new IdentityHashMap<>();
   private static NativeImageBackedTexture glassParams;
   private static long glassKey = Long.MIN_VALUE;
   private static int warned;
   private static final RenderPipeline ARMOR_PIPELINE = pipeline("gear_material_armor", false);
   private static final Identifier PARAMS = Identifier.of("goobaa", "textures/misc/glint_params");
   private static final Map<Identifier, RenderLayer> ITEM_LAYERS = new HashMap<>();
   private static final Map<Identifier, RenderLayer> ARMOR_LAYERS = new HashMap<>();
   private static final Map<RenderLayer, Boolean> OURS = new IdentityHashMap<>();
   private static NativeImageBackedTexture params;
   private static long lastKey = Long.MIN_VALUE;
   public static int itemScope;
   public static boolean armorScope;

   private GlintFx() {
   }

   private static RenderPipeline pipeline(String name, boolean item) {
      RenderPipeline.Builder b = RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_PROJECTION_FOG_LIGHTING_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("goobaa", "pipeline/" + name))
         .withVertexShader(Identifier.of("goobaa", "core/gear_material"))
         .withFragmentShader(Identifier.of("goobaa", "core/gear_material"))
         .withSampler("Sampler0")
         .withSampler("Sampler2")
         .withSampler("Sampler3")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withCull(item)
         .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.QUADS);
      if (item) {
         b.withShaderDefine("GEAR_ITEM");
      }

      return RenderPipelines.register(b.build());
   }

   private static RenderPipeline glassPipeline(String name, boolean glint) {
      RenderPipeline.Builder b = RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_PROJECTION_FOG_LIGHTING_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("goobaa", "pipeline/" + name))
         .withVertexShader(Identifier.of("goobaa", "core/glass_item"))
         .withFragmentShader(Identifier.of("goobaa", "core/glass_item"))
         .withSampler("Sampler0")
         .withSampler("Sampler2")
         .withSampler("Sampler3")
         .withSampler("Sampler4")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withCull(true)
         .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.QUADS);
      if (glint) {
         b.withSampler("Sampler5").withShaderDefine("GLASS_GLINT");
      }

      return RenderPipelines.register(b.build());
   }

   public static boolean isGear(ItemStack stack) {
      return stack != null && !stack.isEmpty()
         ? stack.isIn(ItemTags.SWORDS)
            || stack.isIn(ItemTags.PICKAXES)
            || stack.isIn(ItemTags.HEAD_ARMOR)
            || stack.isIn(ItemTags.CHEST_ARMOR)
            || stack.isIn(ItemTags.LEG_ARMOR)
            || stack.isIn(ItemTags.FOOT_ARMOR)
         : false;
   }

   public static boolean wears(ItemStack stack, ItemDisplayContext context) {
      CustomGlint g = CustomGlint.get();
      if (g == null || !g.isEnabled() || !isGear(stack)) {
         return false;
      } else if (!g.applyTo.is("All") && !stack.hasGlint()) {
         return false;
      } else {
         boolean shown = switch (context) {
            case GUI -> g.inventory.getValue();
            case GROUND -> g.dropped.getValue();
            case FIXED -> g.frames.getValue();
            default -> g.held.getValue();
         };
         if (shown) {
            prepare();
         }

         return shown;
      }
   }

   public static boolean glassWears(ItemStack stack, ItemDisplayContext context) {
      Glass g = Glass.get();
      if (g == null || !g.isEnabled() || !g.heldItems.getValue() || stack == null || stack.isEmpty()) {
         return false;
      } else if (!context.isFirstPerson() && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
         return false;
      } else {
         prepareGlass(g);
         return true;
      }
   }

   public static RenderLayer glassLayer(List<BakedQuad> quads, RenderLayer fallback, boolean glint) {
      if (quads != null && !quads.isEmpty()) {
         Identifier atlas = quads.get(0).sprite().getAtlasId();
         return (glint ? GLASS_GLINT_LAYERS : GLASS_LAYERS)
            .computeIfAbsent(
               atlas,
               id -> {
                  BlockGlassScene.update(false);
                  RenderSetup.Builder setup = RenderSetup.builder(glint ? GLASS_GLINT_PIPELINE : GLASS_PIPELINE)
                     .texture("Sampler0", id)
                     .texture("Sampler3", GLASS_PARAMS)
                     .texture("Sampler4", BlockGlassScene.ID);
                  if (glint) {
                     setup.texture("Sampler5", PARAMS);
                  }

                  RenderLayer layer = RenderLayer.of(
                     glint ? "goobaa_glass_item_glint" : "goobaa_glass_item", setup.useLightmap().expectedBufferSize(32768).build()
                  );
                  OURS.put(layer, Boolean.TRUE);
                  GLASS.put(layer, Boolean.TRUE);
                  return layer;
               }
            );
      } else {
         return fallback;
      }
   }

   private static void prepareGlass(Glass g) {
      int tint = g.tintColor() & 16777215;
      int frost = Math.round(g.clarity.getValue() * 255.0F);
      int edge = Math.round(Math.min(1.0F, g.edges.getValue() / 2.0F) * 255.0F);
      long key = (tint * 1031L + frost) * 1031L + edge;
      if (glassParams == null || key != glassKey) {
         glassKey = key;
         if (glassParams == null) {
            glassParams = new NativeImageBackedTexture(() -> "goobaa glass item settings", 2, 1, false);
            MinecraftClient.getInstance().getTextureManager().registerTexture(GLASS_PARAMS, glassParams);
         }

         NativeImage image = glassParams.getImage();
         if (image != null) {
            image.setColorArgb(0, 0, 0xFF000000 | tint);
            image.setColorArgb(1, 0, 0xFF000000 | frost << 16 | edge << 8 | 205);
            glassParams.upload();
         }
      }
   }

   public static boolean armorWears(ItemStack stack) {
      CustomGlint g = CustomGlint.get();
      if (g == null || !g.isEnabled() || !g.armor.getValue() || !isGear(stack)) {
         return false;
      } else if (!g.applyTo.is("All") && !stack.hasGlint()) {
         return false;
      } else {
         prepare();
         return true;
      }
   }

   public static boolean ours(RenderLayer layer) {
      return OURS.containsKey(layer);
   }

   public static RenderLayer itemLayer(List<BakedQuad> quads, RenderLayer fallback) {
      if (quads != null && !quads.isEmpty()) {
         Identifier atlas = quads.get(0).sprite().getAtlasId();
         return ITEM_LAYERS.computeIfAbsent(
            atlas,
            id -> {
               RenderLayer layer = RenderLayer.of(
                  "goobaa_gear_item",
                  RenderSetup.builder(ITEM_PIPELINE)
                     .texture("Sampler0", id)
                     .texture("Sampler3", PARAMS)
                     .useLightmap()
                     .expectedBufferSize(32768)
                     .build()
               );
               OURS.put(layer, Boolean.TRUE);
               return layer;
            }
         );
      } else {
         return fallback;
      }
   }

   public static RenderLayer armorLayer(Identifier texture) {
      return ARMOR_LAYERS.computeIfAbsent(
         texture,
         id -> {
            RenderLayer layer = RenderLayer.of(
               "goobaa_gear_armor",
               RenderSetup.builder(ARMOR_PIPELINE)
                  .texture("Sampler0", id)
                  .texture("Sampler3", PARAMS)
                  .useLightmap()
                  .expectedBufferSize(32768)
                  .build()
            );
            OURS.put(layer, Boolean.TRUE);
            return layer;
         }
      );
   }

   public static void emit(MatrixStack matrices, VertexConsumerProvider consumers, int light, int[] tints, List<BakedQuad> quads, RenderLayer layer) {
      if (GLASS.containsKey(layer)) {
         try {
            BlockGlassScene.update(true);
         } catch (Throwable var28) {
            if (warned++ < 3) {
               LoggerFactory.getLogger("Goobaa").warn("glass item screen copy failed", var28);
            }
         }
      }

      VertexConsumer out;
      try {
         out = consumers.getBuffer(layer);
      } catch (IllegalStateException var27) {
         return;
      }

      Entry entry = matrices.peek();
      Vector3f pos = new Vector3f();
      Vector3f normal = new Vector3f();
      boolean glass = GLASS.containsKey(layer);

      for (int q = 0; q < quads.size(); q++) {
         BakedQuad quad = quads.get(q);
         int tint = quad.hasTint() && quad.tintIndex() < tints.length ? tints[quad.tintIndex()] : -1;
         if (glass && overlays(quads, q)) {
            tint = tint & 16777215 | -2147483648;
         }

         Sprite sprite = quad.sprite();
         float u0 = sprite.getMinU();
         float du = Math.max(1.0E-6F, sprite.getMaxU() - u0);
         float v0 = sprite.getMinV();
         float dv = Math.max(1.0E-6F, sprite.getMaxV() - v0);
         entry.transformNormal(quad.face().getFloatVector(), normal);
         int lit = LightmapTextureManager.applyEmission(light, quad.lightEmission());

         for (int j = 0; j < 4; j++) {
            entry.getPositionMatrix().transformPosition(quad.getPosition(j), pos);
            long uv = quad.getTexcoords(j);
            float u = Vector2f.getX(uv);
            float v = Vector2f.getY(uv);
            int lu = Math.max(0, Math.min(32767, Math.round((u - u0) / du * 32767.0F)));
            int lv = Math.max(0, Math.min(32767, Math.round((v - v0) / dv * 32767.0F)));
            out.vertex(pos.x, pos.y, pos.z, tint, u, v, OverlayTexture.packUv(lu, lv), lit, normal.x, normal.y, normal.z);
         }
      }
   }

   private static boolean overlays(List<BakedQuad> quads, int q) {
      if (q != 0 && quads.size() <= 96) {
         BakedQuad a = quads.get(q);

         for (int i = 0; i < q; i++) {
            BakedQuad b = quads.get(i);
            if (b.face() == a.face()) {
               boolean same = true;

               for (int j = 0; j < 4 && same; j++) {
                  Vector3fc p = a.getPosition(j);
                  boolean found = false;

                  for (int k = 0; k < 4 && !found; k++) {
                     found = p.distanceSquared(b.getPosition(k)) < 1.0E-6F;
                  }

                  same = found;
               }

               if (same) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static void prepare() {
      CustomGlint g = CustomGlint.get();
      if (g != null) {
         int a = g.colorA();
         int b = g.colorB();
         int style = Math.round(g.styleIndex() / 32.0F * 255.0F);
         int speed = Math.round(g.speed.getValue() / 4.0F * 255.0F);
         int strength = Math.round(g.strength.getValue() * 255.0F);
         int show = Math.round(g.show() * 255.0F);
         int size = Math.round(g.size.getValue() / 4.0F * 255.0F);
         int glow = Math.round(g.glow.getValue() * 255.0F);
         int flow = g.reverse.getValue() ? 0 : 255;
         long key = ((((((a * 31L + b) * 31L + style) * 31L + speed) * 31L + strength) * 31L + show) * 31L + size) * 31L + glow * 2L + flow;
         if (params == null || key != lastKey) {
            lastKey = key;
            if (params == null) {
               params = new NativeImageBackedTexture(() -> "goobaa glint settings", 4, 1, false);
               MinecraftClient.getInstance().getTextureManager().registerTexture(PARAMS, params);
            }

            NativeImage image = params.getImage();
            if (image != null) {
               image.setColorArgb(0, 0, 0xFF000000 | a);
               image.setColorArgb(1, 0, 0xFF000000 | b);
               image.setColorArgb(2, 0, show << 24 | style << 16 | speed << 8 | strength);
               image.setColorArgb(3, 0, 0xFF000000 | size << 16 | flow << 8 | glow);
               params.upload();
            }
         }
      }
   }
}
