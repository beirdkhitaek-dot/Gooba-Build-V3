package ru.avdeeeeeva.module.impl.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.TextFactoryEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.other.NameProtectText;

@ModuleInfo(
   name = "Name Protect",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT,
   desc = "Replaces your name and friend names in rendered text"
)
@Environment(EnvType.CLIENT)
public class NameProtect extends Module {
   public StringSetting protectedName = new StringSetting(this, "Protected Name", "goobaa");
   public BooleanSetting everyone = new BooleanSetting(this, "Everyone", false);
   public BooleanSetting friends = new BooleanSetting(this, "Hide Friend Names", true).setVisible(() -> !this.everyone.getValue());

   @EventHandler
   public void onEvent(TextFactoryEvent event) {
      event.setText(NameProtectText.protect(event.getText()));
   }

   public List<String[]> replacements() {
      List<String[]> pairs = new ArrayList<>();
      String own = mc.getSession() != null ? mc.getSession().getUsername() : null;
      if (own != null && !own.isBlank()) {
         pairs.add(new String[]{own, this.getProtectedName()});
      }

      if (this.everyone.getValue()) {
         if (mc.getNetworkHandler() != null) {
            mc.getNetworkHandler().getPlayerList().forEach(entry -> {
               String name = entry.getProfile().name();
               if (name != null && !name.isBlank() && !name.equalsIgnoreCase(own)) {
                  pairs.add(new String[]{name, this.getProtectedName()});
               }
            });
         }
      } else if (this.friends.getValue()) {
         for (String friend : this.friendNamesAsShown()) {
            if (!friend.equalsIgnoreCase(own)) {
               pairs.add(new String[]{friend, "Friend"});
            }
         }
      }

      pairs.sort((a, b) -> Integer.compare(b[0].length(), a[0].length()));
      return pairs;
   }

   public String getProtectedName() {
      String value = this.protectedName.getValue();
      return value != null && !value.isBlank() ? value : "goobaa";
   }

   private Set<String> friendNamesAsShown() {
      Set<String> names = new LinkedHashSet<>();
      if (mc.getNetworkHandler() != null) {
         mc.getNetworkHandler().getPlayerList().forEach(entry -> {
            String name = entry.getProfile().name();
            if (name != null && !name.isBlank() && Client.get().friendManager().isFriend(name)) {
               names.add(name);
            }
         });
      }

      for (String friend : Client.get().friendManager().getFriends()) {
         if (friend != null && !friend.isBlank()) {
            names.add(friend);
         }
      }

      return names;
   }
}
