package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.client.gui.screen.ChatScreen;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Potions implements IMinecraft {
   public static final String INFINITE_DURATION = "**:**";
   public static final float ROW_HEIGHT = 13.5F;
   public static final float HORIZONTAL_PADDING = 3.0F;
   public static final float VERTICAL_GAP = 2.0F;
   public static final float ICON_SIZE = 8.0F;
   public static final float RADIUS = 4.0F;
   public static final float ROW_TEXT_SIZE = 7.2F;
   public static final float TEXT_Y_OFFSET = 0.45F;
   public static final String TEXT_VERTICAL_REFERENCE = "Ag09:";
   public static final float ROW_IN_DURATION = 0.25F;
   public static final float ROW_OUT_DURATION = 0.35F;
   public static final int TEXT_COLOR = -657931;
   public static final int BRACKET_COLOR = -4934476;
   public static final String HEADER_SEPARATOR = "|";
   public static final Font FONT = Fonts.interSemibold;
   private static final long BLINK_SPEED_MS = 600L;
   private static final float BLINK_MIN_ALPHA = 0.5F;
   private static final String ICON_POTIONS = "\uea0b";
   private final HudPanel panel = new HudPanel();
   private final Map<String, HudPanel.Row> effects = new LinkedHashMap<>();
   private final HudPanel.Row placeholder = new HudPanel.Row();
   private final List<HudPanel.Row> ordered = new ArrayList<>();
   private static final HudPanel.Lead LEAD = new HudPanel.Lead() {
      @Override
      public float width(HudPanel.Row row) {
         return PotionsPanel.width(row);
      }

      @Override
      public void draw(HudPanel.Row row, float x, float y, float rowHeight, float scale, float alpha) {
         PotionsPanel.draw(row, x, y, rowHeight, scale, alpha);
      }
   };

   public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
      if (mc.player != null) {
         boolean chat = mc.currentScreen instanceof ChatScreen;
         this.effects.values().forEach(rowx -> rowx.active = false);
         boolean any = false;

         for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
            String key = ((StatusEffect)effect.getEffectType().value()).getName().getString();
            HudPanel.Row row = this.effects.computeIfAbsent(key, value -> new HudPanel.Row());
            row.payload = effect.getEffectType();
            row.name = fullName(effectName(effect), effectLevel(effect));
            row.value = duration(effect);
            row.active = true;
            any = true;
         }

         this.placeholder.active = !any && chat;
         this.placeholder.payload = StatusEffects.SPEED;
         this.placeholder.name = "Speed 2";
         this.placeholder.value = "0:41";
         this.ordered.clear();
         this.ordered.add(this.placeholder);
         List<HudPanel.Row> live = new ArrayList<>(this.effects.values());
         live.sort(Comparator.comparing(rowx -> rowx.name, String.CASE_INSENSITIVE_ORDER));
         this.ordered.addAll(live);
         this.panel.render(dragSetting, interFace, "\uea0b", this.ordered, LEAD);
         this.effects.entrySet().removeIf(entry -> !entry.getValue().active && entry.getValue().animation.get() <= 0.01F);
      }
   }

   private static String fullName(String name, String level) {
      return level.isEmpty() ? name : name + " " + level;
   }

   static float rowWidth(String name, String timer, float space, float scale) {
      return (14.0F + space * 2.0F + FONT.getWidth(name, 7.2F) + FONT.getWidth("[" + timer + "]", 7.2F)) * scale;
   }

   static float bindRowWidth(String name, String bind, float gap, float minBind, float scale) {
      return bindRowWidth(name, bind, gap, minBind, 0.0F, scale);
   }

   static float bindRowWidth(String name, String bind, float gap, float minBind, float icon, float scale) {
      return (6.0F + icon + FONT.getWidth(name, 7.2F) + gap + Math.max(minBind, FONT.getWidth(bind, 7.2F))) * scale;
   }

   static float headerWidth(String icon, String title, float space) {
      return 6.0F + Fonts.goobaa_2.getWidth(icon, 8.0F) + space * 2.0F + FONT.getWidth("|", 7.2F) + space + FONT.getWidth(title, 7.2F);
   }

   static void drawHeader(InterFace interFace, String icon, String title, float x, float y, float scale, float alpha) {
      float space = FONT.getWidth(" ", 7.2F);
      float rowH = 13.5F * scale;
      float textSize = 7.2F * scale;
      float iconSize = 8.0F * scale;
      interFace.drawHudSurface(x, y, headerWidth(icon, title, space) * scale, rowH, 4.0F * scale, alpha);
      float cursor = x + 3.0F * scale;
      Fonts.goobaa_2.draw(icon, cursor, Fonts.goobaa_2.getCenteredY(icon, y, rowH, iconSize), iconSize, interFace.getClientColor(alpha));
      cursor += Fonts.goobaa_2.getWidth(icon, iconSize) + space * scale;
      float textY = centeredTextY(y, rowH, textSize);
      FONT.draw("|", cursor, textY, textSize, ColorUtil.applyOpacity(-4934476, alpha));
      cursor += FONT.getWidth("|", textSize) + space * scale;
      FONT.draw(title, cursor, textY, textSize, ColorUtil.applyOpacity(-657931, alpha));
   }

   static void drawBracketed(String value, int color, float x, float y, float size, float alpha) {
      FONT.draw("[", x, y, size, ColorUtil.applyOpacity(-4934476, alpha));
      x += FONT.getWidth("[", size);
      FONT.draw(value, x, y, size, ColorUtil.applyOpacity(color, alpha));
      x += FONT.getWidth(value, size);
      FONT.draw("]", x, y, size, ColorUtil.applyOpacity(-4934476, alpha));
   }

   static float rowProgress(Animation animation, boolean active) {
      float target = active ? 1.0F : 0.0F;
      if (animation.getToValue() != target) {
         if (active) {
            animation.run(1.0, 0.25, Easings.EXPO_OUT, false);
         } else {
            animation.run(0.0, 0.35F, Easings.BACK_IN_OUT, false);
         }
      }

      animation.update();
      return animation.get();
   }

   static void drawTimer(InterFace interFace, String timer, float x, float y, float size, float alpha) {
      FONT.draw("[", x, y, size, ColorUtil.applyOpacity(-4934476, alpha));
      x += FONT.getWidth("[", size);
      FONT.draw(timer, x, y, size, interFace.getClientColor(alpha));
      x += FONT.getWidth(timer, size);
      FONT.draw("]", x, y, size, ColorUtil.applyOpacity(-4934476, alpha));
   }

   static void anchor(DragSetting dragSetting, float height) {
      float previous = dragSetting.size.y;
      if (!(previous <= 0.0F)) {
         float delta = height - previous;
         if (!(Math.abs(delta) < 0.01F)) {
            float screenHeight = mc.getWindow().getScaledHeight() / (2.0F / mc.getWindow().getScaleFactor());
            if (!(dragSetting.position.y + previous * 0.5F < screenHeight * 0.5F)) {
               dragSetting.position.y -= delta;
               dragSetting.targetPosition.y -= delta;
            }
         }
      }
   }

   static float centeredTextY(float y, float height, float size) {
      return FONT.getCenteredY("Ag09:", y, height, size) + 0.45F * size / 7.2F;
   }

   private static String effectName(StatusEffectInstance effect) {
      return ((StatusEffect)effect.getEffectType().value()).getName().getString();
   }

   private static String effectLevel(StatusEffectInstance effect) {
      int level = effect.getAmplifier() + 1;
      return level <= 1 ? "" : Integer.toString(level);
   }

   private static String duration(StatusEffectInstance effect) {
      if (effect.isInfinite()) {
         return "**:**";
      } else {
         int seconds = Math.max(0, effect.getDuration() / 20);
         return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
      }
   }

   static Animation animation(float value) {
      return new Animation().setValue(value).setFromValue(value).setToValue(value).setDuration(1.0);
   }

   static float animateVisibility(Animation animation, float target) {
      if (animation.getToValue() != target) {
         animation.run(target, 0.3F, Easings.EXPO_OUT, false);
      }

      animation.update();
      return animation.get();
   }
}
