package ru.avdeeeeeva.utils.render.font;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.utils.colors.ColorFormatting;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class Font {
   private final String name;

   public Font(String name) {
      this.name = name;
   }

   public void draw(String text, float x, float y, float size, int color) {
      Client.get().render2D().getFontRenderer().drawText(this.name, text, x, y, size, color);
   }

   public void drawCentered(String text, float x, float y, float size, int color) {
      Client.get().render2D().getFontRenderer().drawCenteredText(this.name, text, x, y, size, color);
   }

   public void drawCenterGradient(String text, float x, float y, float size, int color, int color2) {
      this.drawGradient(text, x - this.getWidth(text, size) / 2.0F, y, color, color2, size);
   }

   public void drawGradient(String text, float x, float y, int color1, int color2, float size) {
      this.drawGradient(text, x, y, color1, color2, size, 8);
   }

   public void drawGradient(String text, float x, float y, int color1, int color2, float size, int speed) {
      StringBuilder sb = new StringBuilder(text.length() * 12);

      for (int i = 0; i < text.length(); i++) {
         char ch = text.charAt(i);
         sb.append(ColorFormatting.getColor(ColorUtil.fade(speed, i * speed, color1, color2))).append(ch);
      }

      this.draw(sb.toString(), x, y, size, -1);
   }

   public void drawGradientB(String text, float x, float y, int color1, int color2, float size) {
      if (text != null && !text.isEmpty()) {
         int len = text.length();
         if (len == 1) {
            this.draw(ColorFormatting.getColor(color1) + text, x, y, size, -1);
         } else {
            int a1 = color1 >> 24 & 0xFF;
            int r1 = color1 >> 16 & 0xFF;
            int g1 = color1 >> 8 & 0xFF;
            int b1 = color1 & 0xFF;
            int a2 = color2 >> 24 & 0xFF;
            int r2 = color2 >> 16 & 0xFF;
            int g2 = color2 >> 8 & 0xFF;
            int b2 = color2 & 0xFF;
            float inv = 1.0F / (len - 1);
            StringBuilder sb = new StringBuilder(len * 12);

            for (int i = 0; i < len; i++) {
               float t = i * inv;
               t = 0.5F - 0.5F * (float)Math.cos(Math.PI * t);
               int a = a1 + Math.round((a2 - a1) * t);
               int r = r1 + Math.round((r2 - r1) * t);
               int g = g1 + Math.round((g2 - g1) * t);
               int b = b1 + Math.round((b2 - b1) * t);
               int argb = a << 24 | r << 16 | g << 8 | b;
               sb.append(ColorFormatting.getColor(argb)).append(text.charAt(i));
            }

            this.draw(sb.toString(), x, y, size, -1);
         }
      }
   }

   public void drawGRS(CharSequence text, double x, double y, int c1, int c2, float size) {
      if (text != null) {
         int len = text.length();
         if (len != 0) {
            float xOff = 0.0F;
            boolean single = len == 1;
            float invDen = single ? 0.0F : 1.0F / (len - 1);
            int a1 = c1 >>> 24 & 0xFF;
            int r1 = c1 >>> 16 & 0xFF;
            int g1 = c1 >>> 8 & 0xFF;
            int b1 = c1 & 0xFF;
            int a2 = c2 >>> 24 & 0xFF;
            int r2 = c2 >>> 16 & 0xFF;
            int g2 = c2 >>> 8 & 0xFF;
            int b2 = c2 & 0xFF;
            StringBuilder sb = new StringBuilder(1);
            sb.append('\u0000');

            for (int i = 0; i < len; i++) {
               char ch = text.charAt(i);
               float t = single ? 0.0F : i * invDen;
               int a = a1 + Math.round((a2 - a1) * t);
               int r = r1 + Math.round((r2 - r1) * t);
               int g = g1 + Math.round((g2 - g1) * t);
               int b = b1 + Math.round((b2 - b1) * t);
               int argb = (a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
               sb.setCharAt(0, ch);
               String chunk = ColorFormatting.getColor(argb) + sb;
               this.draw(chunk, (float)(x + xOff), (float)y, size, -1);
               xOff += this.getWidth(chunk, size);
            }
         }
      }
   }

   public float getWidth(String text, float size) {
      return Client.get().render2D().getFontRenderer().getTextWidth(this.name, text, size);
   }

   public void drawFadingText(String text, float x, float y, float maxWidth, int color, float size) {
      Client.get().render2D().getFontRenderer().drawTextFading(this.name, text, x, y, size, maxWidth, color);
   }

   public void drawFadingTextReverse(String text, float x, float y, float maxWidth, int color, float size) {
      Client.get().render2D().getFontRenderer().drawTextFadingReverse(this.name, text, x, y, size, maxWidth, color);
   }

   public void drawWrappedText(String text, float x, float y, float maxWidth, int color, float size) {
      String[] words = text.split(" ");
      StringBuilder currentLine = new StringBuilder();
      float currentY = y;

      for (String word : words) {
         String potentialLine = currentLine.length() == 0 ? word : currentLine + " " + word;
         float lineWidth = this.getWidth(potentialLine, size);
         if (lineWidth > maxWidth) {
            this.draw(currentLine.toString(), x, currentY, size, color);
            currentLine = new StringBuilder(word);
            currentY += this.getHeight(size);
         } else {
            currentLine = new StringBuilder(potentialLine);
         }
      }

      if (currentLine.length() > 0) {
         this.draw(currentLine.toString(), x, currentY, size, color);
      }
   }

   public float getWrappedHeight(String text, float maxWidth, float size) {
      if (text != null && !text.isEmpty()) {
         String[] words = text.split(" ");
         StringBuilder currentLine = new StringBuilder();
         int lines = 1;

         for (String word : words) {
            String potentialLine = currentLine.length() == 0 ? word : currentLine + " " + word;
            if (this.getWidth(potentialLine, size) > maxWidth) {
               currentLine = new StringBuilder(word);
               lines++;
            } else {
               currentLine = new StringBuilder(potentialLine);
            }
         }

         return lines * this.getHeight(size);
      } else {
         return 0.0F;
      }
   }

   public void drawRightAlignFadeLeft(String text, float rightX, float y, float fadeStartX, int color, float size) {
      Client.get().render2D().getFontRenderer().drawTextRightAlignFadeLeft(this.name, text, rightX, y, size, fadeStartX, color);
   }

   public float getHeight(float size) {
      return Client.get().render2D().getFontRenderer().getLineHeight(this.name, size);
   }

   public float getCenteredY(String text, float y, float height, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         float top = Float.MAX_VALUE;
         float bottom = -Float.MAX_VALUE;
         int index = 0;

         while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            Glyph glyph = atlas.getGlyph(codePoint);
            if (glyph != null && glyph.width > 0.0F && glyph.height > 0.0F) {
               top = Math.min(top, glyph.yOffset);
               bottom = Math.max(bottom, glyph.yOffset + glyph.height);
            }

            index += Character.charCount(codePoint);
         }

         if (top == Float.MAX_VALUE) {
            return y + (height - this.getHeight(size)) / 2.0F;
         } else {
            float scale = size / atlas.getFontSize();
            return y + (height - (bottom - top) * scale) / 2.0F - top * scale;
         }
      } else {
         return y + (height - this.getHeight(size)) / 2.0F;
      }
   }

   public float getBaselineCenteredY(String text, float centerY, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         Glyph glyph = atlas.getGlyph(text.codePointAt(0));
         if (glyph == null) {
            return centerY - size * 0.5F;
         } else {
            float scale = size / atlas.getFontSize();
            return centerY - (glyph.yOffset + glyph.height * 0.5F) * scale;
         }
      } else {
         return centerY - size * 0.5F;
      }
   }

   public float getGlyphWidth(String text, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         Glyph glyph = atlas.getGlyph(text.codePointAt(0));
         return glyph == null ? 0.0F : glyph.width * size / atlas.getFontSize();
      } else {
         return 0.0F;
      }
   }

   public float getGlyphHeight(String text, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         Glyph glyph = atlas.getGlyph(text.codePointAt(0));
         return glyph == null ? 0.0F : glyph.height * size / atlas.getFontSize();
      } else {
         return 0.0F;
      }
   }

   public float getGlyphCenteredX(String text, float x, float width, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         Glyph glyph = atlas.getGlyph(text.codePointAt(0));
         if (glyph == null) {
            return x + width * 0.5F;
         } else {
            float scale = size / atlas.getFontSize();
            return x + (width - glyph.width * scale) * 0.5F - glyph.xOffset * scale;
         }
      } else {
         return x + width * 0.5F;
      }
   }

   public float getCenteredX(String text, float x, float width, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         float left = Float.MAX_VALUE;
         float right = -Float.MAX_VALUE;
         float cursor = 0.0F;
         int index = 0;

         while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            Glyph glyph = atlas.getGlyph(codePoint);
            if (glyph != null) {
               if (glyph.width > 0.0F && glyph.height > 0.0F) {
                  float inset = Math.min(atlas.getDistanceRange(), glyph.width / 2.0F);
                  left = Math.min(left, cursor + glyph.xOffset + inset);
                  right = Math.max(right, cursor + glyph.xOffset + glyph.width - inset);
               }

               cursor += glyph.xAdvance;
            }

            index += Character.charCount(codePoint);
         }

         if (left == Float.MAX_VALUE) {
            return x + (width - this.getWidth(text, size)) / 2.0F;
         } else {
            float scale = size / atlas.getFontSize();
            return x + (width - (right - left) * scale) / 2.0F - left * scale;
         }
      } else {
         float textWidth = text == null ? 0.0F : this.getWidth(text, size);
         return x + (width - textWidth) / 2.0F;
      }
   }

   public float getVisibleWidth(String text, float size) {
      FontAtlas atlas = Client.get().render2D().getFontRenderer().getFont(this.name);
      if (atlas != null && text != null && !text.isEmpty()) {
         atlas.ensureLoaded();
         float left = Float.MAX_VALUE;
         float right = -Float.MAX_VALUE;
         float cursor = 0.0F;
         int index = 0;

         while (index < text.length()) {
            int codePoint = text.codePointAt(index);
            Glyph glyph = atlas.getGlyph(codePoint);
            if (glyph != null) {
               if (glyph.width > 0.0F && glyph.height > 0.0F) {
                  float inset = Math.min(atlas.getDistanceRange(), glyph.width / 2.0F);
                  left = Math.min(left, cursor + glyph.xOffset + inset);
                  right = Math.max(right, cursor + glyph.xOffset + glyph.width - inset);
               }

               cursor += glyph.xAdvance;
            }

            index += Character.charCount(codePoint);
         }

         return left == Float.MAX_VALUE ? this.getWidth(text, size) : (right - left) * size / atlas.getFontSize();
      } else {
         return text == null ? 0.0F : this.getWidth(text, size);
      }
   }

   public String getName() {
      return this.name;
   }
}
