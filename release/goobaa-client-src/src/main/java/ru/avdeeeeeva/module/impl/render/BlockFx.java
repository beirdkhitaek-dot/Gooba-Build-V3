package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.world.BlockRenderView;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.world.LightType;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.random.Random;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class BlockFx {
   private static final long POP_MS = 230L;
   private static final long SETTLE_MS = 180L;
   private static final long BREAK_MS = 170L;
   private static final Set<Long> HIDDEN = ConcurrentHashMap.newKeySet();
   private static final List<BlockFx.Anim> ANIMS = new CopyOnWriteArrayList<>();
   private static volatile boolean placing;
   private static long lastPlace;
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   public static long testNow = -1L;
   public static float testMining = -1.0F;
   private static final RenderPipeline SOLID_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/outline_3d"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(true)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/outline_3d_glow"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderPipeline SOLID_HIDDEN_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/outline_3d_hidden"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.GREATER_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderPipeline GLOW_HIDDEN_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/outline_3d_glow_hidden"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.GREATER_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer RODS = RenderLayer.of(
      "client_outline_3d", RenderSetup.builder(SOLID_PIPELINE).expectedBufferSize(32768).build()
   );
   private static final RenderLayer GLOW = RenderLayer.of(
      "client_outline_3d_glow", RenderSetup.builder(GLOW_PIPELINE).expectedBufferSize(16384).build()
   );
   private static final RenderLayer RODS_HIDDEN = RenderLayer.of(
      "client_outline_3d_hidden", RenderSetup.builder(SOLID_HIDDEN_PIPELINE).expectedBufferSize(32768).build()
   );
   private static final RenderLayer GLOW_HIDDEN = RenderLayer.of(
      "client_outline_3d_glow_hidden", RenderSetup.builder(GLOW_HIDDEN_PIPELINE).expectedBufferSize(16384).build()
   );
   private static final BufferAllocator OUTLINE_ALLOCATOR = new BufferAllocator(131072);

   private BlockFx() {
   }

   static long now() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }

   public static void placing(boolean on) {
      placing = on;
      if (on) {
         lastPlace = System.currentTimeMillis();
      }
   }

   public static boolean hidden(BlockPos pos) {
      return !HIDDEN.isEmpty() && HIDDEN.contains(pos.asLong());
   }

   public static void changed(BlockPos pos, BlockState old, BlockState now) {
      BlockOutlines m = BlockOutlines.get();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (m != null && m.isEnabled() && mc.player != null && old != now && !(mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)) > 64.0)) {
         boolean wasSolid = shown(old);
         boolean isSolid = shown(now);
         long t = now();
         if (!m.placePop.getValue() || wasSolid || !isSolid || !placing && System.currentTimeMillis() - lastPlace >= 400L) {
            if (m.smoothBreak.getValue() && wasSolid && !isSolid && mc.crosshairTarget instanceof BlockHitResult hit && hit.getBlockPos().equals(pos)) {
               ANIMS.removeIf(a -> a.pos.equals(pos));
               ANIMS.add(new BlockFx.Anim(pos.toImmutable(), old, t, false));
            }
         } else {
            ANIMS.removeIf(a -> a.pos.equals(pos));
            ANIMS.add(new BlockFx.Anim(pos.toImmutable(), now, t, true));
            HIDDEN.add(pos.asLong());
         }
      }
   }

   private static boolean shown(BlockState s) {
      return s != null && !s.isAir() && s.getRenderType() == BlockRenderType.MODEL;
   }

   public static void test(BlockPos pos, BlockState state, boolean pop) {
      ANIMS.add(new BlockFx.Anim(pos.toImmutable(), state, now(), pop));
      if (pop) {
         HIDDEN.add(pos.asLong());
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.worldRenderer != null) {
            mc.worldRenderer.scheduleBlockRenders(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
         }
      }
   }

   static void clear() {
      for (BlockFx.Anim a : ANIMS) {
         if (a.pop) {
            unhide(a.pos);
         }
      }

      ANIMS.clear();
   }

   private static void unhide(BlockPos pos) {
      if (HIDDEN.remove(pos.asLong())) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.worldRenderer != null) {
            mc.worldRenderer.scheduleBlockRenders(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
         }
      }
   }

   private static float easeOutBack(float t) {
      float c = 1.9F;
      float u = t - 1.0F;
      return 1.0F + (c + 1.0F) * u * u * u + c * u * u;
   }

   static void render(Matrix4f view, Vec3d cam) {
      if (!ANIMS.isEmpty()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world == null) {
            clear();
         } else {
            long t = now();
            BlockRenderManager brm = mc.getBlockRenderManager();
            Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
            MatrixStack ms = new MatrixStack();
            ms.multiplyPositionMatrix(new Matrix4f(view));

            for (BlockFx.Anim a : ANIMS) {
               long age = t - a.start;
               float scale;
               if (a.pop) {
                  float k = Math.min(1.0F, (float)age / 230.0F);
                  scale = 0.45F + 0.55F * easeOutBack(k);
                  if (k >= 1.0F) {
                     unhide(a.pos);
                  }

                  if (age > 410L || !shown(mc.world.getBlockState(a.pos))) {
                     unhide(a.pos);
                     ANIMS.remove(a);
                     continue;
                  }
               } else {
                  float kx = Math.min(1.0F, (float)age / 170.0F);
                  scale = 1.0F - kx * kx;
                  if (kx >= 1.0F) {
                     ANIMS.remove(a);
                     continue;
                  }
               }

               ms.push();
               ms.translate(
                  a.pos.getX() - cam.x + 0.5, a.pos.getY() - cam.y + 0.5, a.pos.getZ() - cam.z + 0.5
               );
               ms.scale(scale, scale, scale);
               ms.translate(-0.5, -0.5, -0.5);
               List<BlockModelPart> parts = brm.getModel(a.state).getParts(Random.create(a.state.getRenderingSeed(a.pos)));
               brm.renderBlock(
                  a.state, a.pos, new BlockFx.CopyView(mc.world, a.pos, a.state), ms, imm.getBuffer(RenderLayers.cutout()), false, parts
               );
               ms.pop();
            }

            imm.draw();
         }
      }
   }

   public static void outline3d(
      Entry entry, float x0, float y0, float z0, float x1, float y1, float z1, int[] colors, float thickness, float alpha, float glow, float mining
   ) {
      outline3d(entry, x0, y0, z0, x1, y1, z1, colors, thickness, alpha, glow, mining, false);
   }

   public static void outline3d(
      Entry entry,
      float x0,
      float y0,
      float z0,
      float x1,
      float y1,
      float z1,
      int[] colors,
      float thickness,
      float alpha,
      float glow,
      float mining,
      boolean hidden
   ) {
      RenderLayer rodsLayer = hidden ? RODS_HIDDEN : RODS;
      RenderLayer glowLayer = hidden ? GLOW_HIDDEN : GLOW;
      Matrix4f m = entry.getPositionMatrix();
      float r = 0.006F + thickness * 0.0045F;
      Immediate imm = VertexConsumerProvider.immediate(OUTLINE_ALLOCATOR);
      Vector3f[] c = new Vector3f[8];

      for (int i = 0; i < 8; i++) {
         c[i] = new Vector3f((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
      }

      Matrix4f inv = new Matrix4f(m).invert();
      Vector3f light = inv.transformDirection(new Vector3f(-0.4F, 0.8F, 0.45F)).normalize();
      Vector3f eye = inv.transformPosition(new Vector3f());
      VertexConsumer out = imm.getBuffer(rodsLayer);

      for (int i = 0; i < 8; i++) {
         for (int bit = 1; bit <= 4; bit <<= 1) {
            if ((i & bit) == 0) {
               rod(out, m, c[i], c[i | bit], r, colors[i], colors[i | bit], alpha, light, eye);
            }
         }
      }

      for (int i = 0; i < 8; i++) {
         ball(out, m, c[i], r * 1.35F, colors[i], alpha, light, eye);
      }

      imm.draw(rodsLayer);
      VertexConsumer g = imm.getBuffer(glowLayer);
      if (glow > 0.0F) {
         for (int i = 0; i < 8; i++) {
            for (int bitx = 1; bitx <= 4; bitx <<= 1) {
               if ((i & bitx) == 0) {
                  halo(g, m, c[i], c[i | bitx], r * (4.5F + 3.0F * mining), colors[i], colors[i | bitx], alpha * glow * (0.5F + 0.4F * mining), eye);
               }
            }
         }
      }

      int[][] faces = new int[][]{{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};

      for (int[] f : faces) {
         for (int v : f) {
            Vector3f p = c[v];
            float h = (p.y - y0) / Math.max(1.0E-4F, y1 - y0);
            float fill = 0.06F + (mining > 0.0F ? 0.45F * Math.max(0.0F, Math.min(1.0F, (mining * 1.15F - h) * 3.0F)) : 0.0F);
            int col = colors[v];
            g.vertex(m, p.x, p.y, p.z).color(col >> 16 & 0xFF, col >> 8 & 0xFF, col & 0xFF, Math.round(255.0F * alpha * fill));
         }
      }

      imm.draw(glowLayer);
   }

   private static int shade(int rgb, float k, float spec, float alpha) {
      int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * k + 255.0F * spec));
      int g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * k + 255.0F * spec));
      int b = Math.min(255, Math.round((rgb & 0xFF) * k + 255.0F * spec));
      return Math.round(alpha * 255.0F) << 24 | r << 16 | g << 8 | b;
   }

   private static int lit(Vector3f n, Vector3f pos, int rgb, float alpha, Vector3f light, Vector3f eye) {
      float lambert = Math.max(0.0F, n.dot(light));
      Vector3f v = new Vector3f(eye).sub(pos).normalize();
      Vector3f h = new Vector3f(light).add(v).normalize();
      float spec = (float)Math.pow(Math.max(0.0F, n.dot(h)), 28.0) * 0.55F;
      float rim = (float)Math.pow(1.0F - Math.max(0.0F, n.dot(v)), 3.0) * 0.25F;
      return shade(rgb, 0.62F + 0.55F * lambert, spec + rim, alpha);
   }

   private static void rod(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, float r, int ca, int cb, float alpha, Vector3f light, Vector3f eye) {
      Vector3f axis = new Vector3f(b).sub(a).normalize();
      Vector3f u = Math.abs(axis.y) < 0.9F ? new Vector3f(axis).cross(0.0F, 1.0F, 0.0F).normalize() : new Vector3f(axis).cross(1.0F, 0.0F, 0.0F).normalize();
      Vector3f w = new Vector3f(axis).cross(u).normalize();
      int sides = 16;

      for (int i = 0; i < sides; i++) {
         double t0 = (double)i / sides * Math.PI * 2.0;
         double t1 = (double)(i + 1) / sides * Math.PI * 2.0;
         Vector3f n0 = new Vector3f(u).mul((float)Math.cos(t0)).add(new Vector3f(w).mul((float)Math.sin(t0)));
         Vector3f n1 = new Vector3f(u).mul((float)Math.cos(t1)).add(new Vector3f(w).mul((float)Math.sin(t1)));
         Vector3f a0 = new Vector3f(a).fma(r, n0);
         Vector3f a1 = new Vector3f(a).fma(r, n1);
         Vector3f b0 = new Vector3f(b).fma(r, n0);
         Vector3f b1 = new Vector3f(b).fma(r, n1);
         out.vertex(m, a0.x, a0.y, a0.z).color(lit(n0, a0, ca, alpha, light, eye));
         out.vertex(m, b0.x, b0.y, b0.z).color(lit(n0, b0, cb, alpha, light, eye));
         out.vertex(m, b1.x, b1.y, b1.z).color(lit(n1, b1, cb, alpha, light, eye));
         out.vertex(m, a1.x, a1.y, a1.z).color(lit(n1, a1, ca, alpha, light, eye));
      }
   }

   private static void ball(VertexConsumer out, Matrix4f m, Vector3f c, float r, int col, float alpha, Vector3f light, Vector3f eye) {
      int lon = 16;
      int lat = 10;

      for (int j = 0; j < lat; j++) {
         double p0 = (double)j / lat * Math.PI - (Math.PI / 2);
         double p1 = (double)(j + 1) / lat * Math.PI - (Math.PI / 2);

         for (int i = 0; i < lon; i++) {
            double t0 = (double)i / lon * Math.PI * 2.0;
            double t1 = (double)(i + 1) / lon * Math.PI * 2.0;
            Vector3f[] n = new Vector3f[]{
               new Vector3f((float)(Math.cos(p0) * Math.cos(t0)), (float)Math.sin(p0), (float)(Math.cos(p0) * Math.sin(t0))),
               new Vector3f((float)(Math.cos(p1) * Math.cos(t0)), (float)Math.sin(p1), (float)(Math.cos(p1) * Math.sin(t0))),
               new Vector3f((float)(Math.cos(p1) * Math.cos(t1)), (float)Math.sin(p1), (float)(Math.cos(p1) * Math.sin(t1))),
               new Vector3f((float)(Math.cos(p0) * Math.cos(t1)), (float)Math.sin(p0), (float)(Math.cos(p0) * Math.sin(t1)))
            };

            for (Vector3f nn : n) {
               Vector3f p = new Vector3f(c).fma(r, nn);
               out.vertex(m, p.x, p.y, p.z).color(lit(nn, p, col, alpha, light, eye));
            }
         }
      }
   }

   private static void halo(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, float width, int ca, int cb, float alpha, Vector3f eye) {
      Vector3f mid = new Vector3f(a).add(b).mul(0.5F).sub(eye);
      Vector3f side = new Vector3f(b).sub(a).cross(mid);
      if (!(side.lengthSquared() < 1.0E-12F)) {
         side.normalize(width);
         int aa = Math.round(alpha * 255.0F);

         for (int s = -1; s <= 1; s += 2) {
            Vector3f o = new Vector3f(side).mul(s);
            out.vertex(m, a.x, a.y, a.z).color(ca >> 16 & 0xFF, ca >> 8 & 0xFF, ca & 0xFF, aa);
            out.vertex(m, b.x, b.y, b.z).color(cb >> 16 & 0xFF, cb >> 8 & 0xFF, cb & 0xFF, aa);
            out.vertex(m, b.x + o.x, b.y + o.y, b.z + o.z).color(cb >> 16 & 0xFF, cb >> 8 & 0xFF, cb & 0xFF, 0);
            out.vertex(m, a.x + o.x, a.y + o.y, a.z + o.z).color(ca >> 16 & 0xFF, ca >> 8 & 0xFF, ca & 0xFF, 0);
         }
      }
   }

   private record Anim(BlockPos pos, BlockState state, long start, boolean pop) {
   }

   private static final class CopyView implements BlockRenderView {
      private final ClientWorld world;
      private final BlockPos self;
      private final BlockState state;

      CopyView(ClientWorld world, BlockPos self, BlockState state) {
         this.world = world;
         this.self = self;
         this.state = state;
      }

      private BlockPos lit(BlockPos pos) {
         return new BlockPos(pos.getX(), this.self.getY() + 1, pos.getZ());
      }

      public float getBrightness(Direction direction, boolean shaded) {
         return this.world.getBrightness(direction, shaded);
      }

      public LightingProvider getLightingProvider() {
         return this.world.getLightingProvider();
      }

      public int getColor(BlockPos pos, ColorResolver resolver) {
         return this.world.getColor(pos, resolver);
      }

      public int getLightLevel(LightType type, BlockPos pos) {
         return this.world.getLightLevel(type, this.lit(pos));
      }

      public int getBaseLightLevel(BlockPos pos, int ambientDarkness) {
         return this.world.getBaseLightLevel(this.lit(pos), ambientDarkness);
      }

      public boolean isSkyVisible(BlockPos pos) {
         return this.world.isSkyVisible(this.lit(pos));
      }

      public BlockEntity getBlockEntity(BlockPos pos) {
         return null;
      }

      public BlockState getBlockState(BlockPos pos) {
         return pos.equals(this.self) ? this.state : Blocks.AIR.getDefaultState();
      }

      public FluidState getFluidState(BlockPos pos) {
         return Fluids.EMPTY.getDefaultState();
      }

      public int getHeight() {
         return this.world.getHeight();
      }

      public int getBottomY() {
         return this.world.getBottomY();
      }
   }
}
