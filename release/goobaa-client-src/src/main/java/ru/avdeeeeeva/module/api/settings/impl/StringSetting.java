package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class StringSetting extends Setting<String> {
   private final boolean onlyNumber;
   private String cachedValue;

   public StringSetting(String name, String value) {
      super(name, value);
      this.onlyNumber = false;
      this.cachedValue = value;
   }

   public StringSetting(Module parent, String name, String value) {
      super(parent, name, value);
      this.onlyNumber = false;
      this.cachedValue = value;
   }

   public StringSetting(Module parent, String name, String value, boolean onlyNumber) {
      super(parent, name, value);
      this.onlyNumber = onlyNumber;
      this.cachedValue = value;
   }

   public StringSetting set(String value) {
      this.cachedValue = value;
      return (StringSetting)super.set(value);
   }

   public StringSetting setVisible(Supplier<Boolean> value) {
      return (StringSetting)super.setVisible(value);
   }

   public StringSetting onAction(Runnable action) {
      return (StringSetting)super.onAction(() -> {
         action.run();
         this.cachedValue = (String)super.getValue();
      });
   }

   public StringSetting onSetVisible(Runnable action) {
      return (StringSetting)super.onSetVisible(action);
   }

   public String getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (String)super.getValue();
      }

      return this.cachedValue;
   }

   public boolean isOnlyNumber() {
      return this.onlyNumber;
   }

   public String getCachedValue() {
      return this.cachedValue;
   }
}
