package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.client.Friends;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.render.Tracers;
import ru.avdeeeeeva.screen.XmasTheme;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easing;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.Draw;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class ArrayListHud implements element {
   private static final float OFFSET = 12.0F;
   private static final float TEXT_SIZE = 8.0F;
   private static final float PADDING = 4.0F;
   private static final float SLIDE_OUT = 8.0F;
   private static final int BACKGROUND_COLOR = -2146891511;
   private static final int TEXT_COLOR = -1;
   private static final float CORNER = 4.0F;
   private static final float WIDTH_ALIGNMENT = 1.0F;
   private static final double X_DURATION = 0.28;
   private static final double Y_DURATION = 0.3;
   private static final Font FONT = Fonts.sfprosemibold;
   private final IdentityHashMap<Module, ArrayListHud.Entry> entries = new IdentityHashMap<>();
   private final List<ArrayListHud.Entry> candidates = new ArrayList<>();
   private final List<ArrayListHud.Entry> visible = new ArrayList<>();
   private static float listLeft;
   private static float listTop;
   private static float listW = 1.0F;
   private static float listH = 1.0F;

   @Override
   public void onRender(DragSetting dragSetting, InterFace interFace) {
      if (mc.player != null && mc.world != null) {
         float scale = interFace.sizeHud.getValue();
         this.candidates.clear();

         for (Module module : Client.get().moduleManager().values()) {
            ArrayListHud.Entry entry = this.entries.computeIfAbsent(module, ArrayListHud.Entry::new);
            entry.measure();
            entry.shown = this.shown(module);
            if (entry.shown || entry.visible) {
               this.candidates.add(entry);
            }
         }

         this.candidates.sort(Comparator.comparingDouble(entryxx -> -entryxx.width));
         float alignedWidth = -1.0F;

         for (ArrayListHud.Entry entry : this.candidates) {
            if (alignedWidth < 0.0F || alignedWidth - entry.width > 1.0F) {
               alignedWidth = entry.width;
            }

            entry.backgroundWidth = alignedWidth;
         }

         this.visible.clear();
         int index = 0;

         for (ArrayListHud.Entry entry : this.candidates) {
            entry.update(index);
            if (entry.visible) {
               this.visible.add(entry);
               index++;
            }
         }

         float widest = 0.0F;

         for (ArrayListHud.Entry entryx : this.entries.values()) {
            widest = Math.max(widest, entryx.width + 8.0F);
         }

         float total = this.visible.size() * 12.0F;
         dragSetting.size.set(widest * scale, total * scale);
         float right = dragSetting.position.x + widest * scale;
         float top = dragSetting.position.y;

         for (ArrayListHud.Entry entryx : this.visible) {
            entryx.animate();
         }

         listLeft = right - widest * scale;
         listTop = top;
         listW = Math.max(1.0F, widest * scale);
         listH = Math.max(1.0F, total * scale);

         for (int position = 0; position < this.visible.size(); position++) {
            ArrayListHud.Entry entryx = this.visible.get(position);
            ArrayListHud.Entry next = position + 1 < this.visible.size() ? this.visible.get(position + 1) : null;
            entryx.render(position, scale, right, top, next);
         }
      }
   }

   private boolean shown(Module module) {
      return module.isEnabled()
         && !module.isHidden()
         && module.getCategory() != Category.CLIENT
         && module.getCategory() != Category.COSMETICS
         && module.getCategory() != Category.VISUALS
         && !(module instanceof Friends)
         && !(module instanceof Tracers);
   }

   private static int gradient(float x, float y, float alpha) {
      return WaterMark.gradientAt((x - listLeft) / listW, (y - listTop) / listH, alpha);
   }

   private static int shadowColor(int color) {
      return (color & 16579836) >> 2 | color & 0xFF000000;
   }

   private static int themeColor(int index) {
      return ColorUtil.interpolateColorsBackAndForth(6, index * 20, ColorUtil.client(), ColorUtil.multBright(ColorUtil.client(), 0.75F), true);
   }

   @Environment(EnvType.CLIENT)
   private static final class Entry {
      private final Module module;
      private final Animation revealAnimation = new Animation();
      private final Animation rowAnimation = new Animation();
      private String text = "";
      private float width;
      private float backgroundWidth;
      private float targetRow;
      private boolean visible;
      private boolean started;
      private boolean shown;

      private Entry(Module module) {
         this.module = module;
      }

      private void measure() {
         String name = this.module.getBigName();
         if (!name.equals(this.text) || this.width <= 0.0F) {
            this.text = name;
            this.width = ArrayListHud.FONT.getWidth(this.text, 8.0F);
         }
      }

      private void update(int index) {
         if (this.shown) {
            this.visible = true;
            if (!this.started) {
               this.started = true;
               this.revealAnimation.setValue(0.0).setToValue(0.0).setDuration(0.0).setStart(0L);
               this.rowAnimation.setValue(index * 12.0F).setToValue(index * 12.0F).setDuration(0.0).setStart(0L);
            }
         }

         drive(this.revealAnimation, this.shown ? 1.0 : 0.0, 0.28, Easings.SINE_IN_OUT);
         if (!this.shown && this.revealAnimation.getValue() <= 0.0 && this.revealAnimation.isFinished()) {
            this.visible = false;
            this.started = false;
         }

         this.targetRow = index * 12.0F;
      }

      private void animate() {
         drive(this.rowAnimation, this.targetRow, 0.3, Easings.CUBIC_OUT);
      }

      private float visibility() {
         return Math.max(0.0F, Math.min(1.0F, (float)this.revealAnimation.getValue()));
      }

      private float slide() {
         return (this.backgroundWidth + 8.0F) * (1.0F - this.visibility());
      }

      private void render(int index, float scale, float right, float top, ArrayListHud.Entry next) {
         float opacity = this.visibility();
         if (!(opacity <= 0.0F)) {
            float slide = this.slide();
            int color = ColorUtil.applyOpacity(-1, opacity);
            float textX = right - (4.0F + this.width) * scale + slide * scale;
            float rowY = top + (float)this.rowAnimation.getValue() * scale;
            float backgroundX = right - (this.backgroundWidth + 8.0F) * scale + slide * scale;
            float backgroundW = (this.backgroundWidth + 8.0F) * scale;
            float backgroundH = 12.0F * scale;
            float corner = 4.0F * scale;
            if (next != null) {
               float nextY = top + (float)next.rowAnimation.getValue() * scale;
               if (Math.abs(nextY - rowY - backgroundH) <= 0.5F) {
                  float nextX = right - (next.backgroundWidth + 8.0F) * scale + next.slide() * scale;
                  if (Math.round(nextX * 2.0F) <= Math.round(backgroundX * 2.0F)) {
                     corner = 0.0F;
                  }
               }
            }

            float clipTop = Math.round(rowY * 2.0F) * 0.5F;
            float clipBottom = Math.round((rowY + backgroundH) * 2.0F) * 0.5F;
            int background = XmasTheme.hudPanel(WaterMark.backgroundColor());
            float bx = Math.round(backgroundX * 2.0F) * 0.5F;
            float bh = clipBottom - clipTop;
            if (InterFace.isBlurEnabled()) {
               Draw.blur(bx, clipTop, backgroundW, bh, opacity, 0.0F, 0.0F, 0.0F, corner, background);
            } else {
               Draw.rect(bx, clipTop, backgroundW, bh, ColorUtil.applyOpacity(background, opacity), 0.0F, 0.0F, 0.0F, corner);
            }

            int tl = ArrayListHud.gradient(bx, clipTop, opacity);
            if (tl != 0) {
               int[] colors = new int[]{
                  tl,
                  ArrayListHud.gradient(bx + backgroundW, clipTop, opacity),
                  ArrayListHud.gradient(bx + backgroundW, clipTop + bh, opacity),
                  ArrayListHud.gradient(bx, clipTop + bh, opacity)
               };
               RenderUtil.Render2D.gradientRect(bx, clipTop, backgroundW, bh, colors, 0.0F, 0.0F, 0.0F, corner);
            }

            float shadowOffset = 0.5F * scale;
            float textY = ArrayListHud.FONT.getCenteredY(this.text, rowY, backgroundH, 8.0F * scale);
            ArrayListHud.FONT.draw(this.text, textX + shadowOffset, textY + shadowOffset, 8.0F * scale, ArrayListHud.shadowColor(color));
            ArrayListHud.FONT.draw(this.text, textX, textY, 8.0F * scale, color);
         }
      }

      private static void drive(Animation animation, double target, double duration, Easing easing) {
         if (animation.getDuration() > 0.0) {
            animation.update();
         }

         if (animation.getToValue() != target || animation.isFinished() && animation.getValue() != target) {
            animation.run(target, duration, easing);
         }

         if (animation.getDuration() > 0.0) {
            animation.update();
         } else {
            animation.setValue(target);
         }
      }
   }
}
