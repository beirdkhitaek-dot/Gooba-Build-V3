package ru.avdeeeeeva.goobaa.port;

import java.util.function.BooleanSupplier;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

public final class Setting {
   private Setting() {
   }

   private static Module parent() {
      if (GModule.building == null) {
         throw new IllegalStateException("a Goobaa setting made outside a module");
      } else {
         return GModule.building;
      }
   }

   public static final class Bool extends BooleanSetting {
      public boolean value;
      public final String description;

      public Bool(String name, String description, boolean value) {
         super(Setting.parent(), name, value);
         this.description = description;
         this.value = value;
      }

      public Setting.Bool set(Boolean v) {
         this.value = v != null && v;
         super.set(this.value);
         return this;
      }

      @Override
      public Boolean getValue() {
         return this.value;
      }

      public Setting.Bool visibleWhen(BooleanSupplier s) {
         this.setVisible(s::getAsBoolean);
         return this;
      }
   }

   public static final class Key extends BindSetting {
      public int code;
      public final String description;

      public Key(String name, String description, int code) {
         super(Setting.parent(), name, toMenu(code));
         this.description = description;
         this.code = code;
      }

      private static int toMenu(int code) {
         return code <= -100 ? -100 - code : code;
      }

      public Setting.Key set(Integer v) {
         int c = v == null ? -1 : v;
         this.code = c >= 1 && c <= 7 ? -100 - c : c;
         super.set(c);
         return this;
      }

      @Override
      public Integer get() {
         return toMenu(this.code);
      }

      @Override
      public Integer getValue() {
         return toMenu(this.code);
      }

      public Setting.Key visibleWhen(BooleanSupplier s) {
         this.setVisible(s::getAsBoolean);
         return this;
      }
   }

   public static final class Mode extends ModeSetting {
      public final String[] modes;
      public int index;
      public final String description;

      public Mode(String name, String description, int index, String... modes) {
         super(Setting.parent(), name, modes);
         this.description = description;
         this.modes = modes;
         this.index = Math.max(0, Math.min(modes.length - 1, index));
         super.set(modes[this.index]);
      }

      public String get() {
         return this.modes[this.index];
      }

      @Override
      public boolean is(String m) {
         return this.modes != null && this.modes[this.index].equalsIgnoreCase(m);
      }

      public Setting.Mode set(String v) {
         v = this.resolve(v);
         if (this.modes != null && v != null) {
            for (int i = 0; i < this.modes.length; i++) {
               if (this.modes[i].equalsIgnoreCase(v)) {
                  this.index = i;
               }
            }
         }

         super.set(this.modes != null ? this.modes[this.index] : v);
         return this;
      }

      @Override
      public String getValue() {
         return this.modes != null ? this.modes[this.index] : super.getValue();
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      public Setting.Mode visibleWhen(BooleanSupplier s) {
         this.setVisible(s::getAsBoolean);
         return this;
      }
   }

   public static final class Slider extends SliderSetting {
      public double value;
      public final double step;
      public final String unit;
      public final String description;

      public Slider(String name, String description, double value, double min, double max, double step, String unit) {
         super(Setting.parent(), name, (float)value, (float)min, (float)max, (float)(step > 0.0 ? step : 0.01));
         this.description = description;
         this.step = step;
         this.unit = unit;
         this.set(value);
      }

      public void set(double v) {
         v = Math.max((double)this.min, Math.min((double)this.max, v));
         if (this.step > 0.0) {
            v = Math.round((v - this.min) / this.step) * this.step + this.min;
         }

         this.value = Math.max((double)this.min, Math.min((double)this.max, v));
         super.set((float)this.value);
      }

      public Setting.Slider set(Float v) {
         if (v == null) {
            return this;
         } else {
            double d = Math.max(this.min, Math.min(this.max, v));
            if (this.step > 0.0) {
               d = Math.round((d - this.min) / this.step) * this.step + this.min;
            }

            this.value = d;
            super.set((float)d);
            return this;
         }
      }

      @Override
      public Float getValue() {
         return (float)this.value;
      }

      public int intValue() {
         return (int)Math.round(this.value);
      }

      public Setting.Slider visibleWhen(BooleanSupplier s) {
         this.setVisible(s::getAsBoolean);
         return this;
      }
   }
}
