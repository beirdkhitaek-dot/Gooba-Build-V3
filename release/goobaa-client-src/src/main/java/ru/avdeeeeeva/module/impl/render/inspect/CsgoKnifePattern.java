package ru.avdeeeeeva.module.impl.render.inspect;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
final class CsgoKnifePattern {
   static final Identifier ID = Identifier.of("goobaa", "textures/misc/csgo_knife_pattern");
   static final int W = 1024;
   static final int PATTERN_H = 512;
   static final int H = 520;
   static final float WHITE_U = 0.5F;
   static final float WHITE_V = 0.99230766F;
   static final float V_SCALE = 0.9826923F;
   private static NativeImageBackedTexture texture;
   private static long shown = Long.MIN_VALUE;
   private static long requested = Long.MIN_VALUE;
   private static int[] ready;
   private static long readyKey;
   private static volatile boolean busy;

   private CsgoKnifePattern() {
   }

   static long shownKey() {
      return shown;
   }

   static void update(int look, int seed) {
      if (texture == null) {
         NativeImage image = new NativeImage(1024, 520, false);

         for (int y = 0; y < 520; y++) {
            for (int x = 0; x < 1024; x++) {
               image.setColorArgb(x, y, -1);
            }
         }

         texture = new CsgoKnifePattern.Smooth(image);
         MinecraftClient.getInstance().getTextureManager().registerTexture(ID, texture);
         texture.upload();
      }

      long key = ((long)look << 32 | seed & 4294967295L) ^ CsgoKnifeMesh.customColour * -7046029254386353131L;
      int[] pixels = null;
      long readyAt = 0L;
      synchronized (CsgoKnifePattern.class) {
         if (ready != null) {
            pixels = ready;
            readyAt = readyKey;
            ready = null;
         }
      }

      if (pixels != null) {
         NativeImage image = texture.getImage();
         if (image != null) {
            for (int y = 0; y < 512; y++) {
               for (int x = 0; x < 1024; x++) {
                  image.setColorArgb(x, y, pixels[y * 1024 + x]);
               }
            }

            texture.upload();
            shown = readyAt;
         }
      }

      if (key != shown && key != requested && look > 0 && !busy) {
         requested = key;
         busy = true;
         int[] colour = CsgoKnifeMesh.colourNow();
         CompletableFuture.runAsync(() -> {
            CsgoKnifeMesh.JOB_COLOUR.set(colour);

            try {
               int[] px = new int[524288];

               for (int yx = 0; yx < 512; yx++) {
                  float v = (yx + 0.5F) / 512.0F;

                  for (int x = 0; x < 1024; x++) {
                     float u = (x + 0.5F) / 1024.0F;
                     px[yx * 1024 + x] = 0xFF000000 | CsgoKnifeMesh.pattern(look, seed, u, u * 22.0F, (v - 0.5F) * 22.0F);
                  }
               }

               synchronized (CsgoKnifePattern.class) {
                  ready = px;
                  readyKey = key;
               }
            } finally {
               CsgoKnifeMesh.JOB_COLOUR.remove();
               synchronized (CsgoKnifePattern.class) {
                  busy = false;
                  requested = Long.MIN_VALUE;
               }
            }
         });
      }
   }

   private static final class Smooth extends NativeImageBackedTexture {
      Smooth(NativeImage image) {
         super(() -> "goobaa_csgo_knife_pattern", image);
      }

      public GpuSampler getSampler() {
         return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }
}
