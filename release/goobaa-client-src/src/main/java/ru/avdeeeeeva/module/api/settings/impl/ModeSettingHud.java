package ru.avdeeeeeva.module.api.settings.impl;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.utils.animation.satoshi.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;

@Environment(EnvType.CLIENT)
public class ModeSettingHud extends Setting<String> {
   public List<String> values;
   private String cachedValue;
   public Animation animation = new EaseInOutQuad(300, 1.0);
   public boolean opened;

   public ModeSettingHud(Module parent, String name, String... values) {
      super(parent, name, values[0]);
      this.values = List.of(values);
      this.set(values[0]);
      this.cachedValue = values[0];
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

   public ModeSettingHud set(String value) {
      this.cachedValue = value;
      return (ModeSettingHud)super.set(value);
   }

   public ModeSettingHud setVisible(Supplier<Boolean> value) {
      return (ModeSettingHud)super.setVisible(value);
   }

   public ModeSettingHud onAction(Runnable action) {
      return (ModeSettingHud)super.onAction(() -> {
         action.run();
         this.cachedValue = (String)super.getValue();
      });
   }

   public ModeSettingHud onSetVisible(Runnable action) {
      return (ModeSettingHud)super.onSetVisible(action);
   }

   public String getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (String)super.getValue();
      }

      return this.cachedValue;
   }
}
