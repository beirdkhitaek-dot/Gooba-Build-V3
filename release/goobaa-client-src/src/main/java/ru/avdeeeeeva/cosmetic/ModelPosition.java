package ru.avdeeeeeva.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum ModelPosition {
   FREE,
   BODY,
   HEAD,
   ABOVE_HEAD,
   RIGHT_ARM,
   LEFT_ARM,
   RIGHT_LEG,
   LEFT_LEG;

   public static ModelPosition getById(int id) {
      return id >= 0 && id < values().length ? values()[id] : BODY;
   }
}
