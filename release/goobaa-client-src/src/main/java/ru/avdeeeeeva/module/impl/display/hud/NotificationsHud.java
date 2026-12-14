package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Notifications",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Pop-up messages when modules toggle, your armor is low or a potion effect ends",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class NotificationsHud extends Module {
   public final BooleanSetting effects = new BooleanSetting(this, "Effects", true);
   public final BooleanSetting modules = new BooleanSetting(this, "Modules", true);
   public final BooleanSetting armor = new BooleanSetting(this, "Armor", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
}
