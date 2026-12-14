package ru.avdeeeeeva.utils.render;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage.Format;

@Environment(EnvType.CLIENT)
public final class MediaTextureUtil {
   public static final Identifier ARTWORK_ID = Identifier.of("client", "media/artwork");
   private static byte[] lastArtwork = new byte[0];
   private static volatile boolean registered;
   private static volatile int averageColor = -1;

   private MediaTextureUtil() {
   }

   public static void updateArtwork(byte[] png) {
      if (png == null) {
         png = new byte[0];
      }

      if (!Arrays.equals(png, lastArtwork)) {
         lastArtwork = (byte[])png.clone();
         if (png.length == 0) {
            registered = false;
            averageColor = -1;
         } else {
            NativeImage prepared = prepare(png);
            if (prepared == null) {
               registered = false;
               return;
            }

            MinecraftClient.getInstance().execute(() -> upload(prepared));
         }
      }
   }

   private static NativeImage prepare(byte[] png) {
      try {
         BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
         if (image == null) {
            return null;
         } else {
            averageColor = averageColor(image);
            int w = image.getWidth();
            int h = image.getHeight();
            int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
            NativeImage nativeImage = new NativeImage(Format.RGBA, w, h, false);

            for (int y = 0; y < h; y++) {
               for (int x = 0; x < w; x++) {
                  nativeImage.setColorArgb(x, y, argb[y * w + x]);
               }
            }

            return nativeImage;
         }
      } catch (Exception var8) {
         return null;
      }
   }

   private static void upload(NativeImage nativeImage) {
      try {
         NativeImageBackedTexture backed = new NativeImageBackedTexture(() -> ARTWORK_ID.toString(), nativeImage);
         backed.upload();
         MinecraftClient.getInstance().getTextureManager().registerTexture(ARTWORK_ID, backed);
         registered = true;
      } catch (Exception var2) {
         registered = false;
      }
   }

   public static boolean hasArtwork() {
      return registered;
   }

   public static int getAverageColor() {
      return averageColor;
   }

   public static void reset() {
      lastArtwork = new byte[0];
      registered = false;
      averageColor = -1;
   }

   private static int averageColor(BufferedImage image) {
      long red = 0L;
      long green = 0L;
      long blue = 0L;
      long samples = 0L;
      int width = image.getWidth();
      int height = image.getHeight();

      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int color = image.getRGB(x, y);
            if (color >>> 24 != 0) {
               red += color >> 16 & 0xFF;
               green += color >> 8 & 0xFF;
               blue += color & 0xFF;
               samples++;
            }
         }
      }

      if (samples == 0L) {
         return -1;
      } else {
         int r = Math.min(255, (int)(red / samples) + 50);
         int g = Math.min(255, (int)(green / samples) + 50);
         int b = Math.min(255, (int)(blue / samples) + 50);
         return 0xFF000000 | r << 16 | g << 8 | b;
      }
   }
}
