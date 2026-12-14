package ru.avdeeeeeva.module.api.settings.impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface ListInputSetting {
   String getInput();

   void setInput(String var1);

   boolean submitInput();

   String inputHint();
}
