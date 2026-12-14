package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Cooldowns",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows items on cooldown (like ender pearls) and how long until you can use them again",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class CooldownsHud extends Module {
}
