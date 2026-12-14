package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class BooleanSettingHud extends Setting<Boolean> {
   private Boolean cachedValue;

   public BooleanSettingHud(String name, Boolean value) {
      super(name, value);
      this.cachedValue = value;
   }

   public BooleanSettingHud(Module parent, String name, Boolean value) {
      super(parent, name, value);
      this.cachedValue = value;
   }

   public static BooleanSettingHud of(String name, Boolean value) {
      return new BooleanSettingHud(name, value);
   }

   public BooleanSettingHud setVisible(Supplier<Boolean> value) {
      return (BooleanSettingHud)super.setVisible(value);
   }

   public BooleanSettingHud set(Boolean value) {
      this.cachedValue = value && this.getVisible().get();
      return (BooleanSettingHud)super.set(value);
   }

   public BooleanSettingHud onAction(Runnable action) {
      return (BooleanSettingHud)super.onAction(() -> {
         action.run();
         this.cachedValue = (Boolean)super.getValue() && this.getVisible().get();
      });
   }

   public BooleanSetting onSetVisible(Runnable action) {
      return (BooleanSetting)super.onSetVisible(action);
   }

   public Boolean getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (Boolean)super.getValue();
      }

      return this.cachedValue && this.getVisible().get();
   }
}
