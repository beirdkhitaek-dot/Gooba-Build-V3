package ru.avdeeeeeva.module.impl.display;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Discord Presence",
   desc = "Shows your game activity on Discord",
   category = Category.CLIENT,
   subcategory = Subcategory.CLIENT,
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class DiscordPresence extends Module {
   public final BooleanSetting showServer = new BooleanSetting(this, "Show Server", true);
   public final BooleanSetting showTime = new BooleanSetting(this, "Show Play Time", true);
   public final BooleanSetting showButtons = new BooleanSetting(this, "Show Buttons", true);
   public final BooleanSetting showVersion = new BooleanSetting(this, "Show Client Version", true);
   public static final String BUTTON_1_LABEL = "Web";
   public static final String BUTTON_1_URL = "";
   public static final String BUTTON_2_LABEL = "Discord";
   public static final String BUTTON_2_URL = "";

   @Override
   public void setEnabled(boolean enabled, boolean notification) {
      boolean oldEnabled = this.isEnabled();
      super.setEnabled(enabled, notification);
      if (oldEnabled != this.isEnabled()) {
         if (this.isEnabled()) {
            Client.get().rpc().startRpc();
         } else {
            Client.get().rpc().stopRpc();
         }
      }
   }
}
