package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.sound.KeySoundEngine;
import ru.avdeeeeeva.utils.sound.KeySoundPack;

@ModuleInfo(
   name = "Creamy Keys",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN,
   desc = "Satisfying keyboard and mouse sounds when you type, click and scroll"
)
@Environment(EnvType.CLIENT)
public class CreamyKeys extends Module {
   public final ModeSetting keyboard = new ModeSetting(this, "Keyboard", "Creamy", "Thocky", "Clicky", "Linear", "Typewriter", "Bubble");
   public final SliderSetting volume = new SliderSetting(this, "Volume", 60.0F, 0.0F, 100.0F, 1.0F);
   public final BooleanSetting keys = new BooleanSetting(this, "Keyboard Sounds", true);
   public final BooleanSetting keyRelease = new BooleanSetting(this, "Key Release", true).setVisible(() -> this.keys.getValue());
   public final BooleanSetting mouse = new BooleanSetting(this, "Mouse Clicks", true);
   public final SliderSetting mouseVolume = new SliderSetting(this, "Mouse Volume", 70.0F, 0.0F, 100.0F, 1.0F).setVisible(() -> this.mouse.getValue());
   public final BooleanSetting scroll = new BooleanSetting(this, "Scroll", true);

   public static CreamyKeys get() {
      return Instance.get(CreamyKeys.class);
   }

   public CreamyKeys() {
      this.keyboard.onAction(this::prewarmSelected);
   }

   @Override
   protected void onEnable() {
      KeySoundEngine.get().start();
      this.prewarmSelected();

      for (String style : this.keyboard.values) {
         KeySoundEngine.get().prewarm(KeySoundEngine.Style.of(style));
         String folder = packFor(style);
         if (folder != null) {
            KeySoundPack.get(folder);
         }
      }
   }

   private void prewarmSelected() {
      KeySoundEngine.get().prewarm(this.style());
      String folder = packFor(this.keyboard.getValue());
      if (folder != null) {
         KeySoundPack.get(folder);
      }
   }

   @Override
   protected void onDisable() {
      KeySoundEngine.get().stop();
   }

   private float master() {
      return this.volume.getValue() / 100.0F;
   }

   private KeySoundEngine.Style style() {
      return KeySoundEngine.Style.of(this.keyboard.getValue());
   }

   private static String packFor(String style) {
      return switch (style) {
         case "Creamy" -> "nk-cream";
         case "Thocky" -> "eg-oreo";
         case "Clicky" -> "cherrymx-blue-abs";
         case "Linear" -> "cherrymx-red-abs";
         default -> null;
      };
   }

   public void onKey(int key, int scancode, int action) {
      if (this.isEnabled() && this.keys.getValue() && action != 2) {
         KeySoundEngine.get().start();
         String folder = packFor(this.keyboard.getValue());
         if (folder != null) {
            KeySoundPack pack = KeySoundPack.get(folder);
            if (pack != null && action != 0) {
               KeySoundEngine.get().playData(pack.sample(scancode), this.master() * (action == 2 ? 0.6F : 1.0F));
               return;
            }

            if (pack != null) {
               return;
            }
         }

         if (action == 0) {
            if (this.keyRelease.getValue()) {
               KeySoundEngine.get().play(this.style(), KeySoundEngine.Sound.KEY_UP, this.master());
            }
         } else {
            KeySoundEngine.Sound sound = switch (key) {
               case 32 -> KeySoundEngine.Sound.SPACE;
               case 257, 335 -> KeySoundEngine.Sound.ENTER;
               case 259, 261 -> KeySoundEngine.Sound.BACKSPACE;
               default -> KeySoundEngine.Sound.KEY;
            };
            KeySoundEngine.get().play(this.style(), sound, this.master() * (action == 2 ? 0.6F : 1.0F));
         }
      }
   }

   public void onMouse(int action, int button) {
      if (button >= 3) {
         if (this.isEnabled() && this.mouse.getValue()) {
            KeySoundEngine.get().start();
            float v = this.master() * this.mouseVolume.getValue() / 100.0F;
            KeySoundEngine.get().play(this.style(), action == 1 ? KeySoundEngine.Sound.MOUSE_SIDE_DOWN : KeySoundEngine.Sound.MOUSE_SIDE_UP, v);
         }
      } else {
         this.onMouse(action);
      }
   }

   public void onMouse(int action) {
      if (this.isEnabled() && this.mouse.getValue()) {
         KeySoundEngine.get().start();
         float v = this.master() * this.mouseVolume.getValue() / 100.0F;
         KeySoundEngine.get().play(this.style(), action == 1 ? KeySoundEngine.Sound.MOUSE_DOWN : KeySoundEngine.Sound.MOUSE_UP, v);
      }
   }

   public void onScroll() {
      if (this.isEnabled() && this.scroll.getValue()) {
         KeySoundEngine.get().start();
         KeySoundEngine.get().play(this.style(), KeySoundEngine.Sound.SCROLL, this.master() * this.mouseVolume.getValue() / 100.0F);
      }
   }
}
