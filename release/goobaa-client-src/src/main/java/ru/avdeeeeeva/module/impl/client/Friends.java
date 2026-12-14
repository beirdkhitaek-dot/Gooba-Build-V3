package ru.avdeeeeeva.module.impl.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Add Friends",
   category = Category.FRIENDS,
   subcategory = Subcategory.CLIENT,
   desc = "Type a username and press Enter to add a friend",
   autoEnabled = true,
   allowDisable = false
)
@Environment(EnvType.CLIENT)
public class Friends extends Module {
   public boolean isFriend(String playerName) {
      return Client.get().friendManager().isFriend(playerName);
   }
}
