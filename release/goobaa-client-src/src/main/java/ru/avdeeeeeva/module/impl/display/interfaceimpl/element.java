package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public interface element extends IMinecraft {
   void onRender(DragSetting var1, InterFace var2);
}
