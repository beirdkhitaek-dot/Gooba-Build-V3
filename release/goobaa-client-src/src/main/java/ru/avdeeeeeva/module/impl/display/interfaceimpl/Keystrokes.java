package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.hud.HudElements;
import ru.avdeeeeeva.module.impl.display.hud.KeystrokesHud;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.render.Draw;
import ru.avdeeeeeva.utils.render.font.FontPipeline;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Keystrokes implements element {
   private static final float KEY = 40.0F;
   private static final float GAP = 4.0F;
   private static final float SPACE_H = 22.0F;
   private final Map<String, Float> glow = new HashMap<>();

   @Override
   public void onRender(DragSetting drag, InterFace interFace) {
      KeystrokesHud hud = HudElements.get(KeystrokesHud.class);
      if (hud != null) {
         float scale = 0.5F * interFace.sizeHud.getValue();
         float key = 40.0F * scale;
         float gap = 4.0F * scale;
         float full = key * 3.0F + gap * 2.0F;
         float x = drag.position.x;
         float y = drag.position.y;
         float cursor = y;
         boolean w = hud.keys.getValue("W");
         boolean a = hud.keys.getValue("A");
         boolean s = hud.keys.getValue("S");
         boolean d = hud.keys.getValue("D");
         boolean space = hud.keys.getValue("Space");
         boolean lmb = hud.keys.getValue("LMB");
         boolean rmb = hud.keys.getValue("RMB");
         if (w) {
            this.key(interFace, "W", x + key + gap, y, key, key, held(mc.options.forwardKey), null, scale);
            cursor = y + (key + gap);
         }

         if (a || s || d) {
            if (a) {
               this.key(interFace, "A", x, cursor, key, key, held(mc.options.leftKey), null, scale);
            }

            if (s) {
               this.key(interFace, "S", x + key + gap, cursor, key, key, held(mc.options.backKey), null, scale);
            }

            if (d) {
               this.key(interFace, "D", x + (key + gap) * 2.0F, cursor, key, key, held(mc.options.rightKey), null, scale);
            }

            cursor += key + gap;
         }

         if (lmb || rmb) {
            float half = (full - gap) / 2.0F;
            boolean both = lmb && rmb;
            float width = both ? half : full;
            boolean cps = hud.showCps.getValue();
            if (lmb) {
               this.key(interFace, "LMB", x, cursor, width, key, CombatUtil.mouseDown(0), cps ? hud.leftCps() + " CPS" : null, scale);
            }

            if (rmb) {
               this.key(interFace, "RMB", both ? x + half + gap : x, cursor, width, key, CombatUtil.mouseDown(1), cps ? hud.rightCps() + " CPS" : null, scale);
            }

            cursor += key + gap;
         }

         if (space) {
            float h = 22.0F * scale;
            this.key(interFace, "", x, cursor, full, h, held(mc.options.jumpKey), null, scale);
            float barW = full * 0.4F;
            Draw.rect(x + (full - barW) * 0.5F, cursor + h * 0.5F - 1.0F * scale, barW, 2.0F * scale, ColorUtil.applyOpacity(-1907994, 0.9F), 1.0F * scale);
            cursor += h + gap;
         }

         drag.active = true;
         drag.size.set(full, Math.max(key, cursor - y - gap));
      }
   }

   private void key(InterFace interFace, String label, float x, float y, float w, float h, boolean pressed, String sub, float scale) {
      String id = label.isEmpty() ? "space" : label;
      float target = pressed ? 1.0F : 0.0F;
      float current = this.glow.getOrDefault(id, 0.0F);
      current += (target - current) * 0.35F;
      this.glow.put(id, current);
      if (current < 0.98F) {
         WaterMark.drawPill(x, y, w, h, scale, 1.0F - current);
      }

      if (current > 0.01F) {
         int accent = interFace.getClientColor(1.0F);
         Draw.rect(x, y, w, h, ColorUtil.applyOpacity(accent, current), 6.0F * scale);
      }

      if (!label.isEmpty()) {
         int text = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(FontPipeline.textTheme(-1), -1, current), 0.95F);
         int subText = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(FontPipeline.textTheme(-3223598), -1, current), 0.85F);
         FontPipeline.keepColor = true;
         float size = 15.0F * scale;
         float labelW = Fonts.inter_medium.getWidth(label, size);
         if (sub == null) {
            Fonts.inter_medium.draw(label, x + (w - labelW) * 0.5F, y + (h - size) * 0.5F, size, text);
         } else {
            float subSize = 10.0F * scale;
            float subW = Fonts.inter_medium.getWidth(sub, subSize);
            Fonts.inter_medium.draw(label, x + (w - labelW) * 0.5F, y + h * 0.5F - size + 1.0F * scale, size, text);
            Fonts.inter_medium.draw(sub, x + (w - subW) * 0.5F, y + h * 0.5F + 2.0F * scale, subSize, subText);
         }

         FontPipeline.keepColor = false;
      }
   }

   private static boolean held(KeyBinding binding) {
      if (binding.isPressed()) {
         return true;
      } else {
         return binding.isUnbound() ? false : CombatUtil.isPressed(InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey()).getCode());
      }
   }
}
