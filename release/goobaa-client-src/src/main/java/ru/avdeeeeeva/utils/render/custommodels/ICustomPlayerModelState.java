package ru.avdeeeeeva.utils.render.custommodels;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface ICustomPlayerModelState {
   boolean goobaa$hasCustomModel();

   String goobaa$getCustomModel();

   void goobaa$setCustomModel(boolean var1, String var2);

   String goobaa$getEmote();

   float goobaa$getEmoteTime();

   void goobaa$setEmote(String var1, float var2);

   String goobaa$getEmoteFrom();

   float goobaa$getEmoteFromTime();

   float goobaa$getEmoteBlend();

   void goobaa$setEmoteBlend(String var1, float var2, float var3);
}
