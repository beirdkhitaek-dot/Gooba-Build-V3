package ru.avdeeeeeva.utils.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface IItemEntityState {
   boolean goobaa$isOnGround();

   void goobaa$setOnGround(boolean var1);
}
