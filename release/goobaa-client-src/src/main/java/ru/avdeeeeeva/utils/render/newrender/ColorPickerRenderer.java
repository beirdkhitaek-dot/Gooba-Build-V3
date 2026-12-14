package ru.avdeeeeeva.utils.render.newrender;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public final class ColorPickerRenderer {
   private static final Identifier ICONS = Identifier.of("client", "fonts/toggle_icons.png");

   private ColorPickerRenderer() {
   }

   public static void renderIcon(DrawContext context, float x, float y, int selectedColor, Color accent, float opacity) {
      float alpha = clamp(opacity);
      if (!(alpha <= 0.0F)) {
         fill(context, ColorPickerPipelines.ICON_FILL, x, y, 11.0F, 11.0F, 11.0F, 11.0F, color(accent, Math.round(10.0F * alpha)));
         fill(context, ColorPickerPipelines.ICON_OUTLINE, x, y, 11.0F, 11.0F, 11.0F, 11.0F, new Color(255, 255, 255, Math.round(22.0F * alpha)).getRGB());
         drawGlyph(context, x + 2.554688F, y + 2.453125F, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), Math.round(255.0F * alpha)).getRGB());
         int swatchAlpha = Math.round((selectedColor >>> 24 & 0xFF) * alpha);
         int swatch = selectedColor & 16777215 | swatchAlpha << 24;
         fill(context, ColorPickerPipelines.ICON_FILL, x + 6.75F, y + 6.75F, 3.0F, 3.0F, 11.0F, 11.0F, swatch);
      }
   }

   public static void renderIconContent(DrawContext context, float x, float y, int selectedColor, Color accent, float opacity, float scale) {
      float alpha = clamp(opacity);
      if (!(alpha <= 0.0F)) {
         Matrix3x2fStack matrices = context.getMatrices();
         matrices.pushMatrix();
         matrices.translate(x, y);
         matrices.scale(scale, scale);
         drawGlyph(context, 2.554688F, 2.453125F, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), Math.round(255.0F * alpha)).getRGB());
         int swatchAlpha = Math.round((selectedColor >>> 24 & 0xFF) * alpha);
         int swatch = selectedColor & 16777215 | swatchAlpha << 24;
         fill(context, ColorPickerPipelines.ICON_FILL, 6.75F, 6.75F, 3.0F, 3.0F, 11.0F, 11.0F, swatch);
         matrices.popMatrix();
      }
   }

   public static void renderPicker(
      DrawContext context,
      float saturationX,
      float saturationY,
      float hueX,
      float alphaX,
      float hue,
      float saturation,
      float brightness,
      float selectedAlpha,
      Color accent,
      float opacity
   ) {
      float progress = clamp(opacity);
      if (!(progress <= 0.0F)) {
         float backgroundX = saturationX - 5.0F;
         float backgroundY = saturationY - 5.0F;
         float scale = 0.85F + progress * 0.15F;
         float centerX = backgroundX + 42.0F;
         float centerY = backgroundY + 33.0F;
         Matrix3x2fStack matrices = context.getMatrices();
         matrices.pushMatrix();
         matrices.translate(centerX, centerY + (1.0F - progress) * 6.0F);
         matrices.scale(scale, scale);
         matrices.translate(-centerX, -centerY);
         Color background = mix(new Color(2, 10, 17), accent, 0.05F);
         fill(
            context,
            ColorPickerPipelines.BACKGROUND_FILL,
            backgroundX,
            backgroundY,
            84.0F,
            66.0F,
            84.0F,
            66.0F,
            new Color(background.getRed(), background.getGreen(), background.getBlue(), Math.round(210.0F * progress)).getRGB()
         );
         int hueRgb = Color.HSBtoRGB(clamp(hue), 1.0F, 1.0F);
         int hueColor = hueRgb & 16777215 | Math.round(255.0F * progress) << 24;
         fill(context, ColorPickerPipelines.AREA, saturationX, saturationY, 56.0F, 56.0F, 56.0F, 56.0F, hueColor);
         float cursorX = saturationX + 2.0F + clamp(saturation) * 52.0F;
         float cursorY = saturationY + 2.0F + (1.0F - clamp(brightness)) * 52.0F;
         fill(
            context,
            ColorPickerPipelines.CURSOR,
            cursorX - 2.0F,
            cursorY - 2.0F,
            4.0F,
            4.0F,
            4.0F,
            4.0F,
            new Color(255, 255, 255, Math.round(255.0F * progress)).getRGB()
         );
         fill(context, ColorPickerPipelines.HUE, hueX, saturationY, 4.0F, 56.0F, 4.0F, 56.0F, new Color(255, 255, 255, Math.round(255.0F * progress)).getRGB());
         int valueRgb = Color.HSBtoRGB(clamp(hue), clamp(saturation), clamp(brightness));
         int valueColor = valueRgb & 16777215 | Math.round(255.0F * progress) << 24;
         fill(context, ColorPickerPipelines.ALPHA, alphaX, saturationY, 4.0F, 56.0F, 4.0F, 56.0F, valueColor);
         int marker = new Color(255, 255, 255, Math.round(255.0F * progress)).getRGB();
         context.fill(
            Math.round(hueX - 1.0F),
            Math.round(saturationY + clamp(hue) * 55.0F - 0.5F),
            Math.round(hueX + 5.0F),
            Math.round(saturationY + clamp(hue) * 55.0F + 0.5F) + 1,
            marker
         );
         float alphaY = saturationY + (1.0F - clamp(selectedAlpha)) * 55.0F;
         context.fill(Math.round(alphaX - 1.0F), Math.round(alphaY - 0.5F), Math.round(alphaX + 5.0F), Math.round(alphaY + 0.5F) + 1, marker);
         matrices.popMatrix();
      }
   }

   private static void drawGlyph(DrawContext context, float x, float y, int color) {
      Matrix3x2fStack matrices = context.getMatrices();
      matrices.pushMatrix();
      matrices.translate(x, y);
      matrices.scale(0.1015625F, 0.10156251F);
      context.drawTexture(ColorPickerPipelines.MSDF_ICON, ICONS, 0, 0, 473.5F, 0.5F, 58, 59, 532, 532, color);
      matrices.popMatrix();
   }

   private static void fill(
      DrawContext context, RenderPipeline pipeline, float x, float y, float width, float height, float shaderWidth, float shaderHeight, int color
   ) {
      Matrix3x2fStack matrices = context.getMatrices();
      matrices.pushMatrix();
      matrices.translate(x, y);
      matrices.scale(width / shaderWidth, height / shaderHeight);
      context.fill(pipeline, 0, 0, Math.round(shaderWidth), Math.round(shaderHeight), color);
      matrices.popMatrix();
   }

   private static int color(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, alpha))).getRGB();
   }

   private static Color mix(Color first, Color second, float amount) {
      float factor = clamp(amount);
      return new Color(
         Math.round(first.getRed() + (second.getRed() - first.getRed()) * factor),
         Math.round(first.getGreen() + (second.getGreen() - first.getGreen()) * factor),
         Math.round(first.getBlue() + (second.getBlue() - first.getBlue()) * factor)
      );
   }

   private static float clamp(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }
}
