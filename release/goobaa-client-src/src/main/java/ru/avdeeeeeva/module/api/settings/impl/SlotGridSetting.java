package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;

@Environment(EnvType.CLIENT)
public class SlotGridSetting extends StringSetting {
   public static final int SIZE = 3;
   public static final int SLOTS = 9;

   public SlotGridSetting(Module parent, String name) {
      super(parent, name, "0".repeat(9));
   }

   public SlotGridSetting setVisible(Supplier<Boolean> value) {
      return (SlotGridSetting)super.setVisible(value);
   }

   public boolean get(int slot) {
      String s = this.getValue();
      return slot >= 0 && slot < 9 && s != null && slot < s.length() && s.charAt(slot) == '1';
   }

   public void put(int slot, boolean on) {
      if (slot >= 0 && slot < 9 && this.get(slot) != on) {
         StringBuilder sb = new StringBuilder(9);

         for (int i = 0; i < 9; i++) {
            sb.append((char)(i == slot ? (on ? '1' : '0') : (this.get(i) ? '1' : '0')));
         }

         this.set(sb.toString());
      }
   }

   public void clear() {
      this.set("0".repeat(9));
   }

   public int count() {
      int n = 0;

      for (int i = 0; i < 9; i++) {
         if (this.get(i)) {
            n++;
         }
      }

      return n;
   }
}
