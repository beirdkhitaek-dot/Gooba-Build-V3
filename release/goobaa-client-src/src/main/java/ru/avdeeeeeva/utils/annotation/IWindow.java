package ru.avdeeeeeva.utils.annotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.Window;

@Environment(EnvType.CLIENT)
public interface IWindow extends IMinecraft {
   Window mw = mc.getWindow();
}
