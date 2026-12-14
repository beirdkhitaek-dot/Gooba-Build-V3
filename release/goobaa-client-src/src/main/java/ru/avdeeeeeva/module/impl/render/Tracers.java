package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Tracers",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Where every module's tracers start from (crosshair or your head)",
   autoEnabled = true,
   allowDisable = false
)
@Environment(EnvType.CLIENT)
public class Tracers extends Module {
   public final ModeSetting origin = new ModeSetting(this, "Tracer Origin", "Crosshair", "Crosshair", "Head");

   public static boolean fromHead() {
      Tracers tracers = Instance.get(Tracers.class);
      return tracers != null && tracers.origin.is("Head");
   }
}
