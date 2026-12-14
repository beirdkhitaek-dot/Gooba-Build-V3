package ru.avdeeeeeva.utils.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.block.BlockState;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;

public final class MenuBlockTextures {
   private static final Identifier ATLAS = Identifier.of("client", "textures/menu/block_atlas.png");
   private static JsonObject data;
   private static final Map<BlockState, MenuBlockTextures.Tex[]> CACHE = new IdentityHashMap<>();
   private static GpuTextureView view;

   private MenuBlockTextures() {
   }

   public static void ready() throws IOException {
      if (data == null) {
         MinecraftClient mc = MinecraftClient.getInstance();

         JsonObject loaded;
         try (
            InputStream in = mc.getResourceManager().getResourceOrThrow(Identifier.of("client", "data/menu_block_textures.json")).getInputStream();
            InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
         ) {
            loaded = JsonParser.parseReader(reader).getAsJsonObject();
         }

         if (view == null) {
            try (InputStream in = mc.getResourceManager().getResourceOrThrow(ATLAS).getInputStream()) {
               NativeImage image = NativeImage.read(in);

               try {
                  GpuDevice device = RenderSystem.getDevice();
                  GpuTexture texture = device.createTexture(
                     () -> "client:menu_block_atlas", 5, TextureFormat.RGBA8, image.getWidth(), image.getHeight(), 1, 1
                  );
                  device.createCommandEncoder().writeToTexture(texture, image);
                  view = device.createTextureView(texture);
               } catch (Throwable var111) {
                  if (image != null) {
                     try {
                        image.close();
                     } catch (Throwable var71) {
                        var111.addSuppressed(var71);
                     }
                  }

                  throw var111;
               }

               if (image != null) {
                  image.close();
               }
            }
         }

         data = loaded;
      }
   }

   public static GpuTextureView textureView() {
      return view;
   }

   private static String value(Property property, Comparable value) {
      return property.name(value);
   }

   public static MenuBlockTextures.Tex face(BlockState state, int direction) {
      return CACHE.computeIfAbsent(state, MenuBlockTextures::resolve)[direction];
   }

   private static MenuBlockTextures.Tex[] resolve(BlockState state) {
      MenuBlockTextures.Tex[] result = new MenuBlockTextures.Tex[6];
      String id = state == null ? "minecraft:stone" : Registries.BLOCK.getId(state.getBlock()).toString();
      JsonArray rules = data.getAsJsonObject("blocks").getAsJsonArray(id);
      JsonArray faces = null;
      if (rules != null) {
         for (JsonElement rule : rules) {
            JsonObject object = rule.getAsJsonObject();
            boolean match = true;

            for (Entry<String, JsonElement> condition : object.getAsJsonObject("when").entrySet()) {
               boolean found = false;
               if (state != null) {
                  for (Entry<Property<?>, Comparable<?>> entry : state.getEntries().entrySet()) {
                     if (entry.getKey().getName().equals(condition.getKey())
                        && value(entry.getKey(), entry.getValue()).equals(condition.getValue().getAsString())) {
                        found = true;
                        break;
                     }
                  }
               }

               if (!found) {
                  match = false;
                  break;
               }
            }

            if (match) {
               faces = object.getAsJsonArray("faces");
               break;
            }
         }
      }

      if (faces == null && rules != null && !rules.isEmpty()) {
         faces = rules.get(0).getAsJsonObject().getAsJsonArray("faces");
      }

      for (int d = 0; d < 6; d++) {
         String name = faces == null ? "block/stone" : faces.get(d).getAsString();
         JsonArray coords = data.getAsJsonObject("uv").getAsJsonArray(name);
         if (coords == null) {
            coords = data.getAsJsonObject("uv").getAsJsonArray("block/stone");
         }

         float[] uv = new float[4];

         for (int i = 0; i < 4; i++) {
            uv[i] = coords.get(i).getAsFloat();
         }

         int tint = id.equals("minecraft:water") ? 4159204 : 16777215;
         if (state != null && (name.contains("grass_block_top") || name.contains("leaves") || name.contains("fern") || name.contains("vine"))) {
            tint = name.contains("leaves") ? 7842607 : 9551193;
            if (tint == 0) {
               tint = 9549914;
            }
         }

         MenuBlockTextures.Tex overlay = null;
         if (name.equals("block/grass_block_side")) {
            JsonArray o = data.getAsJsonObject("uv").getAsJsonArray("block/grass_block_side_overlay");
            if (o != null) {
               overlay = new MenuBlockTextures.Tex(
                  new float[]{o.get(0).getAsFloat(), o.get(1).getAsFloat(), o.get(2).getAsFloat(), o.get(3).getAsFloat()}, 9551193, null
               );
            }
         }

         result[d] = new MenuBlockTextures.Tex(uv, tint, overlay);
      }

      return result;
   }

   public record Tex(float[] uv, int tint, MenuBlockTextures.Tex overlay) {
   }
}
