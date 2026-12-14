package ru.avdeeeeeva.module.api.settings.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.utils.animation.satoshi.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;

@Environment(EnvType.CLIENT)
public class ModeSetting extends Setting<String> {
   public List<String> values;
   private String cachedValue;
   public Animation animation = new EaseInOutQuad(300, 1.0);
   public Animation animation2 = new EaseInOutQuad(300, 1.0);
   public Animation animation3 = new EaseInOutQuad(300, 1.0);
   public boolean opened;
   public final Map<String, String> aliases = new HashMap<>();

   public ModeSetting(Module parent, String name, String... values) {
      super(parent, name, values[0]);
      List<String> unique = new ArrayList<>(values.length);

      for (String value : values) {
         boolean seen = false;

         for (String kept : unique) {
            if (kept.equalsIgnoreCase(value)) {
               seen = true;
               break;
            }
         }

         if (!seen) {
            unique.add(value);
         }
      }

      this.values = List.copyOf(unique);
      this.set(values[0]);
      this.cachedValue = values[0];
   }

   public String resolve(String value) {
      if (value == null) {
         return null;
      } else {
         for (Entry<String, String> e : this.aliases.entrySet()) {
            if (e.getKey().equalsIgnoreCase(value)) {
               return e.getValue();
            }
         }

         return value;
      }
   }

   public int getIndex() {
      int index = 0;

      for (String value : this.values) {
         if (value.equalsIgnoreCase(this.getValue())) {
            return index;
         }

         index++;
      }

      return 0;
   }

   public boolean is(String value) {
      return this.getValue().equalsIgnoreCase(value) && this.getVisible().get();
   }

   public ModeSetting set(String value) {
      this.cachedValue = value;
      return (ModeSetting)super.set(value);
   }

   public ModeSetting setVisible(Supplier<Boolean> value) {
      return (ModeSetting)super.setVisible(value);
   }

   public ModeSetting onAction(Runnable action) {
      return (ModeSetting)super.onAction(() -> {
         action.run();
         this.cachedValue = (String)super.getValue();
      });
   }

   public ModeSetting onSetVisible(Runnable action) {
      return (ModeSetting)super.onSetVisible(action);
   }

   public String getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (String)super.getValue();
      }

      return this.cachedValue;
   }
}
