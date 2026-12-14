package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.Scissor;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class HudPanel {
   public static final float COLUMN_GAP = 20.0F;
   public static final float ROW_HEIGHT = 21.0F;
   public static final float PAD_Y = 8.0F;
   public static final float TEXT_SIZE = 14.0F;
   public static final float LEAD_GAP = 10.0F;
   public static final int NAME_COLOR = -169088011;
   private static final float BAR_WIDTH = 5.0F;
   private static final float BAR_HEIGHT = 14.0F;
   private static final int BAR_TRACK = 1509949439;
   private final Animation visibility = Potions.animation(0.0F);
   private final Animation widthAnimation = Potions.animation(0.0F);
   private float nameColumn;
   private float valueColumn;
   private float heldHeight;
   private float lastWidth;
   private float lastHeight;

   public float width() {
      return this.lastWidth;
   }

   public float height() {
      return this.lastHeight;
   }

   public void render(DragSetting drag, InterFace interFace, String panelIcon, List<HudPanel.Row> rows, HudPanel.Lead lead) {
      this.renderAt(drag.position.x, drag.position.y, interFace, panelIcon, rows, lead);
      drag.active = true;
      drag.size.set(this.lastWidth, this.lastHeight);
   }

   public void renderAt(float x, float y, InterFace interFace, String panelIcon, List<HudPanel.Row> rows, HudPanel.Lead lead) {
      float scale = 0.5F * interFace.sizeHud.getValue();
      int accent = interFace.getClientColor(1.0F);
      float names = 0.0F;
      float values = 0.0F;
      float strongest = 0.0F;
      boolean live = false;
      int present = 0;

      for (HudPanel.Row row : rows) {
         row.alpha = Potions.animateVisibility(row.animation, row.active ? 1.0F : 0.0F);
         if (row.alpha > 0.01F) {
            present++;
         }

         strongest = Math.max(strongest, row.alpha);
         if (row.active) {
            live = true;
            names = Math.max(names, leadWidth(lead, row) + nameFont(row).getWidth(row.name, 14.0F));
            values = Math.max(values, valueWidth(row));
         }
      }

      float rowsHeight = 0.0F;

      for (HudPanel.Row row : rows) {
         row.expand = row.alpha <= 0.01F ? 0.0F : (present <= 1 ? 1.0F : row.alpha);
         rowsHeight += 21.0F * row.expand;
      }

      float panelAlpha = Potions.animateVisibility(this.visibility, live ? 1.0F : 0.0F);
      if (rowsHeight > 0.001F) {
         this.heldHeight = rowsHeight;
      } else {
         rowsHeight = this.heldHeight;
      }

      if (live) {
         this.nameColumn = names;
         this.valueColumn = values;
      }

      float targetWidth = 76.0F + this.nameColumn + this.valueColumn;
      if (this.widthAnimation.getValue() <= 0.001) {
         this.widthAnimation.setValue(targetWidth).setToValue(targetWidth);
      } else if (this.widthAnimation.getToValue() != targetWidth) {
         this.widthAnimation.run(targetWidth, 0.3F, Easings.EXPO_OUT, false);
      }

      this.widthAnimation.update();
      float width = this.widthAnimation.get() * scale;
      float height = (rowsHeight + 16.0F) * scale;
      this.lastWidth = width;
      this.lastHeight = height;
      if (!(panelAlpha <= 0.01F) && !(width <= 0.5F) && !(height <= 0.5F)) {
         WaterMark.drawPill(x, y, width, height, scale, panelAlpha);
         float iconX = x + 10.0F * scale;
         WaterMark.drawIconAt(panelIcon, iconX, y, height, scale, ColorUtil.applyOpacity(accent, strongest * panelAlpha));
         float nameX = iconX + 36.0F * scale;
         float rowY = y + 8.0F * scale;
         float rowHeight = 21.0F * scale;

         for (HudPanel.Row row : rows) {
            if (!(row.alpha <= 0.01F)) {
               float slot = rowHeight * row.expand;
               if (slot > 0.1F) {
                  boolean clip = row.expand < 0.999F || width < targetWidth * scale - 0.5F;
                  if (clip) {
                     Scissor.enable(x, rowY, width, slot, 2.0F);
                  }

                  float alpha = row.alpha * panelAlpha;
                  float textX = nameX;
                  float lw = leadWidth(lead, row);
                  if (lw > 0.0F) {
                     lead.draw(row, nameX, rowY, rowHeight, scale, alpha * row.expand);
                     textX = nameX + lw * scale;
                  }

                  if (row.alertColor != 0) {
                     float size = 14.0F * scale;
                     Fonts.inter_semi
                        .draw(
                           row.name, textX, rowY + (rowHeight - Fonts.inter_semi.getHeight(size)) * 0.5F, size, ColorUtil.applyOpacity(row.alertColor, alpha)
                        );
                  } else {
                     drawText(row.name, textX, rowY, rowHeight, scale, ColorUtil.applyOpacity(-169088011, alpha));
                  }

                  if (row.active) {
                     row.valueOffset = targetWidth - 10.0F - valueWidth(row);
                  }

                  float valueX = x + row.valueOffset * scale;
                  if (row.bar) {
                     drawBar(valueX, rowY, rowHeight, scale, row.barProgress, row.alertColor != 0 ? row.alertColor : accent, alpha);
                  } else if (row.dot) {
                     if (row.eye < 0.99F) {
                        drawDot(valueX, rowY, rowHeight, scale, row.dotColor, alpha * (1.0F - row.eye));
                     }

                     if (row.eye > 0.01F) {
                        drawEye(valueX, rowY, rowHeight, scale, row.dotColor, alpha * row.eye);
                     }
                  } else {
                     drawText(row.value, valueX, rowY, rowHeight, scale, ColorUtil.applyOpacity(row.accent ? accent : row.valueColor, alpha));
                  }

                  if (clip) {
                     Scissor.disable();
                  }
               }

               rowY += slot;
            }
         }
      }
   }

   private static void drawBar(float x, float y, float rowHeight, float scale, float progress, int accent, float alpha) {
      float barWidth = 5.0F * scale;
      float barHeight = 14.0F * scale;
      float barY = y + (rowHeight - barHeight) * 0.5F;
      float radius = barWidth * 0.5F;
      RenderUtil.Render2D.rect(x, barY, barWidth, barHeight, ColorUtil.applyOpacity(1509949439, alpha), radius);
      float filled = barHeight * Math.max(0.0F, Math.min(1.0F, progress));
      if (filled > 0.2F) {
         RenderUtil.Render2D.rect(x, barY + barHeight - filled, barWidth, filled, ColorUtil.applyOpacity(accent, alpha), radius);
      }
   }

   private static void drawDot(float x, float y, float rowHeight, float scale, int color, float alpha) {
      float size = 7.0F * scale;
      float cx = x + 4.0F * scale;
      float cy = y + rowHeight * 0.5F;
      RenderUtil.Render2D.rect(cx - size * 0.5F, cy - size * 0.5F, size, size, ColorUtil.applyOpacity(color, alpha), size * 0.5F);
   }

   private static void drawEye(float x, float y, float rowHeight, float scale, int color, float alpha) {
      float w = 12.0F * scale;
      float h = 7.0F * scale;
      float cx = x + 4.0F * scale;
      float cy = y + rowHeight * 0.5F;
      RenderUtil.Render2D.rect(cx - w * 0.5F, cy - h * 0.5F, w, h, ColorUtil.applyOpacity(color, alpha), h * 0.5F);
      float iris = 4.6F * scale;
      RenderUtil.Render2D.rect(cx - iris * 0.5F, cy - iris * 0.5F, iris, iris, ColorUtil.applyOpacity(-15853038, alpha), iris * 0.5F);
      float glint = 1.6F * scale;
      RenderUtil.Render2D.rect(cx + iris * 0.08F, cy - iris * 0.32F, glint, glint, ColorUtil.applyOpacity(-1, alpha * 0.9F), glint * 0.5F);
   }

   private static Font nameFont(HudPanel.Row row) {
      return row.alertColor != 0 ? Fonts.inter_semi : Fonts.inter_medium;
   }

   private static float leadWidth(HudPanel.Lead lead, HudPanel.Row row) {
      return lead == null ? 0.0F : lead.width(row);
   }

   private static float valueWidth(HudPanel.Row row) {
      if (row.bar) {
         return 5.0F;
      } else {
         return row.dot ? 8.0F : Fonts.inter_medium.getWidth(row.value, 14.0F);
      }
   }

   static void drawText(String text, float x, float y, float slot, float scale, int color) {
      float size = 14.0F * scale;
      Fonts.inter_medium.draw(text, x, y + (slot - Fonts.inter_medium.getHeight(size)) * 0.5F, size, color);
   }

   @Environment(EnvType.CLIENT)
   public interface Lead {
      float width(HudPanel.Row var1);

      void draw(HudPanel.Row var1, float var2, float var3, float var4, float var5, float var6);
   }

   @Environment(EnvType.CLIENT)
   public static class Row {
      public final Animation animation = Potions.animation(0.0F);
      public String name = "";
      public String value = "";
      public boolean accent = true;
      public int valueColor;
      public boolean bar;
      public boolean dot;
      public int dotColor = -12723068;
      public float barProgress = 1.0F;
      public float eye;
      public float eyeTarget;
      public int alertColor;
      public boolean active;
      public Object payload;
      float alpha;
      float expand;
      float valueOffset;
   }
}
