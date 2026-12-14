package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.SwingDurationEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Swing Speed",
   category = Category.OTHER,
   subcategory = Subcategory.TRACKERS,
   desc = "Changes mainhand swing animation speed."
)
@Environment(EnvType.CLIENT)
public class SwingSpeed extends Module {
   public static SwingSpeed INSTANCE;
   public final SliderSetting speed = new SliderSetting(this, "Speed", 6.0F, 0.0F, 20.0F, 1.0F);

   public SwingSpeed() {
      INSTANCE = this;
   }

   public int getSwingSpeed() {
      return Math.round(this.speed.getValue());
   }

   @EventHandler
   public void onSwingDuration(SwingDurationEvent event) {
      if (this.getSwingSpeed() <= 0) {
         event.setAnimation(0.0F);
         event.cancel();
      } else {
         event.setAnimation(this.getSwingSpeed() / 6.0F);
         event.cancel();
      }
   }
}
