package ru.avdeeeeeva.utils.other;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.display.ClickGui;

@Environment(EnvType.CLIENT)
public class GuiSounds {
   private static long lastTick;
   private static long lastType;

   private static boolean pass(long last, long delay) {
      return System.currentTimeMillis() - last >= delay;
   }

   private static boolean enabled() {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         ClickGui module = Client.get().moduleManager().get(ClickGui.class);
         return module != null && module.sounds.getValue();
      } else {
         return false;
      }
   }

   private static float guiVolume() {
      ClickGui module = Client.get().moduleManager().get(ClickGui.class);
      return module == null ? 1.0F : module.soundVolume.getValue() / 100.0F;
   }

   private static void play(String name, float volume) {
      play(name, volume, 1.0F);
   }

   private static void play(String name, float volume, float pitch) {
      if (enabled()) {
         float base = Math.max(0.65F, Math.min(2.0F, volume));
         SoundUtil.playSound_wav(name, base * guiVolume(), pitch, true);
      }
   }

   public static void christmas() {
      play("xmas_bells", 0.7F);
   }

   public static void open() {
      play("guiopen", 0.45F);
   }

   public static void close() {
      play("guiclose", 0.45F);
   }

   public static void editor() {
      play("guiopen", 0.4F);
   }

   public static void expand(boolean opened) {
      play("expand_module", 0.45F, opened ? 1.0F : 0.88F);
   }

   public static void toggle(boolean value) {
      play("boolean_value", 0.4F, value ? 1.08F : 0.92F);
   }

   public static void chip(int index, int total) {
      float t = total <= 1 ? 0.0F : (float)index / (total - 1);
      play("boolean_value", 0.45F, 0.95F + 0.15F * t);
   }

   public static void chipMulti(boolean value) {
      play("boolean_value", 0.4F, value ? 1.08F : 0.92F);
   }

   public static void sliderGrab() {
      play("gui/gui_click", 0.35F);
   }

   public static void sliderTick(float percent) {
      if (pass(lastTick, 22L)) {
         lastTick = System.currentTimeMillis();
         play("gui/gui_slider", 0.35F, 0.9F + 0.35F * Math.max(0.0F, Math.min(1.0F, percent)));
      }
   }

   public static void sliderRelease() {
      play("gui/gui_slider", 0.3F, 1.25F);
   }

   public static void bindStart() {
      play("boolean_value", 0.45F);
   }

   public static void bindSet() {
      play("bind_success", 0.4F);
   }

   public static void bindReset() {
      play("bind_remove", 0.4F);
   }

   public static void editStart() {
      play("boolean_value", 0.4F);
   }

   public static void editCommit() {
      play("bind_success", 0.35F);
   }

   public static void editCancel() {
      play("bind_remove", 0.35F);
   }

   public static void type() {
      if (pass(lastType, 25L)) {
         lastType = System.currentTimeMillis();
         play("type_click", 1.0F, 1.0F + (float)(Math.random() * 0.12F - 0.06F));
      }
   }

   public static void erase() {
      if (pass(lastType, 25L)) {
         lastType = System.currentTimeMillis();
         play("type_click", 1.0F, 0.88F);
      }
   }

   public static void picker(boolean opened) {
      play("expand_module", 0.4F, opened ? 1.0F : 0.88F);
   }

   public static void colorTick(float percent) {
      if (pass(lastTick, 28L)) {
         lastTick = System.currentTimeMillis();
         play("gui/gui_slider", 0.3F, 0.9F + 0.35F * Math.max(0.0F, Math.min(1.0F, percent)));
      }
   }

   public static void scroll() {
      if (pass(lastTick, 55L)) {
         lastTick = System.currentTimeMillis();
         play("gui/gui_scroll", 0.35F);
      }
   }
}
