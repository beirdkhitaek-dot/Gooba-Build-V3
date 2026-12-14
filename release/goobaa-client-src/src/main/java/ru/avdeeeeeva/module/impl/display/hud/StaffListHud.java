package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Staff List",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows server staff that are online right now",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class StaffListHud extends Module {
}
