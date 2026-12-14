package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.MinecraftClient;
import ru.avdeeeeeva.module.impl.display.InterFace;

@Environment(EnvType.CLIENT)
public class ScreenBlur {
   private static final KawaseBlurPipeline pipeline = new KawaseBlurPipeline();
   private static GpuTextureView blurredView = null;
   private static int cachedWidth = 0;
   private static int cachedHeight = 0;
   private static boolean usedThisFrame = false;
   private static boolean usedLastFrame = true;

   public static void markUsed() {
      usedThisFrame = true;
   }

   public static void frame() {
      frame(false);
   }

   public static void frame(boolean guiStyle) {
      boolean wanted = usedThisFrame || usedLastFrame;
      usedLastFrame = usedThisFrame;
      usedThisFrame = false;
      if (!wanted) {
         blurredView = null;
      } else if (guiStyle) {
         captureGui();
      } else {
         captureThemeBlur();
      }
   }

   public static void capture() {
      usedLastFrame = true;
      captureThemeBlur();
   }

   public static void capture(int size) {
      usedLastFrame = true;
      doCapture(size, size);
   }

   public static void captureGui() {
      usedLastFrame = true;
      doCapture(4, 24.0F, true);
   }

   private static void captureThemeBlur() {
      float radius = InterFace.getBlurRadius();
      if (radius <= 0.0F) {
         blurredView = null;
      } else {
         int strength = Math.max(1, Math.min(6, Math.round(radius / 3.5F)));
         doCapture(strength, radius * 0.5F);
      }
   }

   private static void doCapture(int iterations, float offset) {
      doCapture(iterations, offset, false);
   }

   private static void doCapture(int iterations, float offset, boolean screenSpaceOffsets) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null) {
         Framebuffer fb = mc.getFramebuffer();
         if (fb != null) {
            DrawBatcher.flushPending();

            try {
               GpuTexture colorAttachment = fb.getColorAttachment();
               GpuTextureView colorAttachmentView = fb.getColorAttachmentView();
               if (colorAttachment != null && colorAttachmentView != null) {
                  int w = fb.textureWidth;
                  int h = fb.textureHeight;
                  if (w > 0 && h > 0) {
                     blurredView = pipeline.blur(colorAttachment, colorAttachmentView, w, h, iterations, offset, screenSpaceOffsets);
                     if (blurredView != null) {
                        cachedWidth = w;
                        cachedHeight = h;
                     }

                     return;
                  }

                  blurredView = null;
                  return;
               }

               blurredView = null;
               return;
            } catch (Exception var91) {
               blurredView = null;
            }
         }
      }
   }

   public static boolean isReady() {
      return blurredView != null;
   }

   public static GpuTextureView getBlurredView() {
      return blurredView;
   }

   public static int getCachedWidth() {
      return cachedWidth;
   }

   public static int getCachedHeight() {
      return cachedHeight;
   }

   public static void invalidate() {
      blurredView = null;
   }

   public static void close() {
      blurredView = null;
      pipeline.close();
   }
}
