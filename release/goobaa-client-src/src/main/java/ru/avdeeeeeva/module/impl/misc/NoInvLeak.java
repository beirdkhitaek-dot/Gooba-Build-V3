package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "No Inv Leak",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT,
   desc = "Replaces all inventory item textures with Totem of Undying. Items held in-hand still show normally."
)
@Environment(EnvType.CLIENT)
public class NoInvLeak extends Module {
   private static NoInvLeak INSTANCE;

   public NoInvLeak() {
      INSTANCE = this;
   }

   public static NoInvLeak get() {
      return INSTANCE;
   }
}
