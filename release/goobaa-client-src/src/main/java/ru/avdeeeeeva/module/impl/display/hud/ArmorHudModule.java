package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Armor HUD",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows your armor pieces and how much durability each has left",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class ArmorHudModule extends Module {
}
