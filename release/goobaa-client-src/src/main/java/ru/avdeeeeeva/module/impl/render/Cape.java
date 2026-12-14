package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Cape",
   desc = "Shows the Goobaa cape on you and your friends",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD,
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class Cape extends Module {
   public static Cape get() {
      return Instance.get(Cape.class);
   }

   public static boolean shown() {
      Cape cape = get();
      return cape == null || cape.isEnabled();
   }
}
