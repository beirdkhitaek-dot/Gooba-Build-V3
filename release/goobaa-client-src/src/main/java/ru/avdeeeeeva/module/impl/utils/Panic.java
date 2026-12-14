package ru.avdeeeeeva.module.impl.utils;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Panic",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT,
   desc = "Immediately disables every enabled module"
)
@Environment(EnvType.CLIENT)
public class Panic extends Module {
   public final BooleanSetting reset = new BooleanSetting(this, "Reset", false);
   private boolean pending;

   @Override
   protected void onEnable() {
      this.pending = true;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (this.pending) {
         this.pending = false;
         if (this.reset.getValue()) {
            resetAll();
         } else {
            disableAll();
         }
      }
   }

   public static void resetAll() {
      Client.get().configManager().resetToDefaults();
      disableAll();
      Client.get().configManager().autoSave();
   }

   private static void disableAll() {
      for (Module module : List.copyOf(Client.get().moduleManager().values())) {
         if (module.isEnabled()) {
            module.setEnabled(false, false);
         }
      }
   }

   @Override
   protected void onDisable() {
      this.pending = false;
   }
}
