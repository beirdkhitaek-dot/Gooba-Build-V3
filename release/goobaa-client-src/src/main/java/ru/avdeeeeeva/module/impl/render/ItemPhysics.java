package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Item Physics",
   desc = "Lays dropped items flat on the ground and spins them while falling",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class ItemPhysics extends Module {
   public final BooleanSetting smallSize = new BooleanSetting(this, "Small Items", false);
   private static ItemPhysics instance;

   public ItemPhysics() {
      instance = this;
   }

   public static ItemPhysics getInstance() {
      return instance;
   }
}
