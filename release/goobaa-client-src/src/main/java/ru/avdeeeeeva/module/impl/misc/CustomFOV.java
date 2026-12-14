package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Custom FOV",
   category = Category.OTHER,
   subcategory = Subcategory.BASE,
   desc = "Changes your field of view."
)
@Environment(EnvType.CLIENT)
public class CustomFOV extends Module {
   private static CustomFOV INSTANCE;
   public final SliderSetting fov = new SliderSetting(this, "FOV", 110.0F, 30.0F, 160.0F, 1.0F);

   public CustomFOV() {
      INSTANCE = this;
   }

   public static CustomFOV get() {
      return INSTANCE;
   }
}
