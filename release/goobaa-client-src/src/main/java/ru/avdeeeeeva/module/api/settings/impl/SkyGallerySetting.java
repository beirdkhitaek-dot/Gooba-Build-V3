package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;

@Environment(EnvType.CLIENT)
public class SkyGallerySetting extends StringSetting {
   public final ModeSetting target;

   public SkyGallerySetting(Module parent, String name, ModeSetting target) {
      super(parent, name, "");
      this.target = target;
   }

   public SkyGallerySetting setVisible(Supplier<Boolean> value) {
      return (SkyGallerySetting)super.setVisible(value);
   }
}
