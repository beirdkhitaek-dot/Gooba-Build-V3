package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.utils.animation.satoshi.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;

@Environment(EnvType.CLIENT)
public class SliderSetting extends Setting<Float> {
   public float min;
   public float max;
   public float increment;
   private Float cachedValue;
   public Animation animation = new EaseInOutQuad(300, 1.0);
   public Animation animation2 = new EaseInOutQuad(300, 1.0);
   public Animation animation3 = new EaseInOutQuad(300, 1.0);

   public SliderSetting(Module parent, String name, float value, float min, float max, float increment) {
      super(parent, name, value);
      this.min = min;
      this.max = max;
      this.increment = increment;
      this.cachedValue = value;
   }

   public SliderSetting set(Float value) {
      this.cachedValue = value;
      return (SliderSetting)super.set(value);
   }

   public SliderSetting setVisible(Supplier<Boolean> value) {
      return (SliderSetting)super.setVisible(value);
   }

   public SliderSetting onAction(Runnable action) {
      return (SliderSetting)super.onAction(() -> {
         action.run();
         this.cachedValue = (Float)super.getValue();
      });
   }

   public SliderSetting onSetVisible(Runnable action) {
      return (SliderSetting)super.onSetVisible(action);
   }

   public Float getValue() {
      if (this.cachedValue == null) {
         this.cachedValue = (Float)super.getValue();
      }

      return this.cachedValue;
   }
}
