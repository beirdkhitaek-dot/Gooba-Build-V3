package ru.avdeeeeeva.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Freecam",
   desc = "test",
   category = Category.RENDER,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class FreeCamera extends Module {
}
