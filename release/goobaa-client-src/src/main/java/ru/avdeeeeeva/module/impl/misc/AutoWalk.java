package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;

@ModuleInfo(
   name = "Auto Walk",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER,
   desc = "Automatically walks in a selected direction."
)
@Environment(EnvType.CLIENT)
public class AutoWalk extends Module {
   public final ModeSetting direction = new ModeSetting(this, "Direction", "Forwards", "Backwards", "Left", "Right");
   public final BooleanSetting sprint = new BooleanSetting(this, "Sprint", false);

   @Override
   protected void onDisable() {
      this.releaseKeys();
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.currentScreen == null) {
         this.releaseKeys();
         String var2 = this.direction.getValue();
         switch (var2) {
            case "Backwards":
               mc.options.backKey.setPressed(true);
               break;
            case "Left":
               mc.options.leftKey.setPressed(true);
               break;
            case "Right":
               mc.options.rightKey.setPressed(true);
               break;
            default:
               mc.options.forwardKey.setPressed(true);
         }

         mc.options.sprintKey.setPressed(this.sprint.getValue());
      }
   }

   private void releaseKeys() {
      mc.options.forwardKey.setPressed(false);
      mc.options.backKey.setPressed(false);
      mc.options.leftKey.setPressed(false);
      mc.options.rightKey.setPressed(false);
      mc.options.sprintKey.setPressed(false);
   }
}
