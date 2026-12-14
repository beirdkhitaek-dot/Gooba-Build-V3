package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Keybinds",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows the modules you have keybinds for and which key each one uses",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class KeybindsHud extends Module {
}
