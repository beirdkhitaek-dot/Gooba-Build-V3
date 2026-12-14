package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "China Hat",
   desc = "Renders a decorative conical hat above the player",
   category = Category.COSMETICS,
   subcategory = Subcategory.BASE
)
@Environment(EnvType.CLIENT)
public class ChinaHat extends Module {
   public static ChinaHat getInstance() {
      return Instance.get(ChinaHat.class);
   }
}
