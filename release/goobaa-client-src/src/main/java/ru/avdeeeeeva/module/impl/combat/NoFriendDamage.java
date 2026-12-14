package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.AttackEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "No Friend Damage",
   desc = "Prevents you from attacking players on your friend list",
   category = Category.FRIENDS,
   subcategory = Subcategory.CLIENT
)
@Environment(EnvType.CLIENT)
public class NoFriendDamage extends Module {
   @EventHandler
   public void onEvent(AttackEvent event) {
      if (Client.get().friendManager().isFriend(event.getTarget().getName().getString())) {
         event.cancel();
      }
   }
}
