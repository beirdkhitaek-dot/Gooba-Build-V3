package ru.avdeeeeeva.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.Sprite;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import ru.avdeeeeeva.utils.render.font.FontRenderer;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Render2D {
   private final FontRenderer fontRenderer;
   private final RectPipeline rectPipeline;
   private final CircleProgressPipeline circleProgressPipeline;
   private final OutlinePipeline outlinePipeline;
   private final TexturePipeline texturePipeline;
   private final BlurPipeline blurPipeline;
   private boolean fontsLoaded = false;
   private static boolean inOverlayMode = false;
   private static boolean savedDepthTest = false;
   private static boolean savedDepthMask = false;
   private static boolean savedBlend = false;

   public Render2D() {
      this.fontRenderer = new FontRenderer();
      this.rectPipeline = new RectPipeline();
      this.circleProgressPipeline = new CircleProgressPipeline();
      this.outlinePipeline = new OutlinePipeline();
      this.blurPipeline = new BlurPipeline();
      this.texturePipeline = new TexturePipeline();
   }

   private void ensureFontsLoaded() {
      if (!this.fontsLoaded) {
         this.fontsLoaded = true;
         this.fontRenderer.loadAllFonts(Fonts.getRegistry());
      }
   }

   public TexturePipeline getTexturePipeline() {
      return this.texturePipeline;
   }

   public BlurPipeline getBlurPipeline() {
      return this.blurPipeline;
   }

   public FontRenderer getFontRenderer() {
      this.ensureFontsLoaded();
      return this.fontRenderer;
   }

   public void flushAll() {
      DrawBatcher.flushPending();
      this.blurPipeline.flush();
      this.rectPipeline.flush();
      this.circleProgressPipeline.flush();
      this.fontRenderer.flush();
   }

   public void close() {
      this.rectPipeline.close();
      this.circleProgressPipeline.close();
      this.fontRenderer.close();
      this.texturePipeline.close();
      this.blurPipeline.close();
      this.outlinePipeline.close();
      ScreenBlur.close();
   }

   public OutlinePipeline getOutlinePipeline() {
      return this.outlinePipeline;
   }

   public RectPipeline getRectPipeline() {
      return this.rectPipeline;
   }

   public CircleProgressPipeline getCircleProgressPipeline() {
      return this.circleProgressPipeline;
   }

   public static void beginOverlay() {
      inOverlayMode = true;
      DrawBatcher.setEnabled(true);
      savedDepthTest = GL11.glIsEnabled(2929);
      savedDepthMask = GL11.glGetBoolean(2930);
      savedBlend = GL11.glIsEnabled(3042);
      GL11.glDisable(2929);
      GL11.glDepthMask(false);
      GL11.glEnable(3042);
      GL14.glBlendFuncSeparate(770, 771, 1, 771);
   }

   public static void endOverlay() {
      DrawBatcher.setEnabled(false);
      if (savedDepthMask) {
         GL11.glDepthMask(true);
      }

      if (savedDepthTest) {
         GL11.glEnable(2929);
      } else {
         GL11.glDisable(2929);
      }

      if (!savedBlend) {
         GL11.glDisable(3042);
      }

      inOverlayMode = false;
   }

   public static void drawSprite(Sprite sprite, float x, float y, float width, float height, int color, boolean pixelPerfect) {
      if (sprite != null && width != 0.0F && height != 0.0F) {
         float smoothness = pixelPerfect ? 1.0F : 0.0F;
         RenderUtil.Images.texture(
            sprite.getAtlasId(),
            x,
            y,
            width,
            height,
            sprite.getMinU(),
            sprite.getMinV(),
            sprite.getMaxU(),
            sprite.getMaxV(),
            color,
            smoothness,
            0.0F
         );
      }
   }

   static {
   }
}
