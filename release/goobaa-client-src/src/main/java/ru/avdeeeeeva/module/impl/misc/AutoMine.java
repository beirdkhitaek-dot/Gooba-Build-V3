package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Auto Mine",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER,
   desc = "Mines the block under the crosshair."
)
@Environment(EnvType.CLIENT)
public class AutoMine extends Module {
   @Override
   protected void onDisable() {
      if (mc.options != null) {
         mc.options.attackKey.setPressed(false);
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      mc.options.attackKey.setPressed(mc.player != null && mc.world != null && mc.currentScreen == null);
   }
}
