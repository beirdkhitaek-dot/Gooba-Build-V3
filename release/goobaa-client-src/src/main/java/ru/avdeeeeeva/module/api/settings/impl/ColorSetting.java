package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.utils.animation.satoshi.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class ColorSetting extends Setting<Integer> {
   private Integer cachedValue;
   public boolean pickerOpen = false;
   public Animation pickerAnim = new EaseInOutQuad(220, 1.0);

   public ColorSetting(String name, Integer value) {
      super(name, value);
      this.cachedValue = value;
   }

   public ColorSetting(Module parent, String name) {
      super(parent, name, ColorUtil.RED);
      this.cachedValue = ColorUtil.RED;
   }

   public ColorSetting(Module parent, String name, Integer value) {
      super(parent, name, value);
      this.cachedValue = value;
   }

   public ColorSetting set(Integer value) {
      this.cachedValue = value;
      return (ColorSetting)super.set(value);
   }

   public ColorSetting setVisible(Supplier<Boolean> value) {
      return (ColorSetting)super.setVisible(value);
   }

   public ColorSetting onAction(Runnable action) {
      return (ColorSetting)super.onAction(() -> {
         action.run();
         this.cachedValue = (Integer)super.getValue();
      });
   }

   public ColorSetting onSetVisible(Runnable action) {
      return (ColorSetting)super.onSetVisible(action);
   }

   public Integer getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (Integer)super.getValue();
      }

      return this.cachedValue;
   }
}
