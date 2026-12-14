package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;

@Environment(EnvType.CLIENT)
public class AreaPanelSetting extends StringSetting {
   public AreaPanelSetting(Module parent, String name) {
      super(parent, name, "");
   }

   public AreaPanelSetting setVisible(Supplier<Boolean> value) {
      return (AreaPanelSetting)super.setVisible(value);
   }
}
