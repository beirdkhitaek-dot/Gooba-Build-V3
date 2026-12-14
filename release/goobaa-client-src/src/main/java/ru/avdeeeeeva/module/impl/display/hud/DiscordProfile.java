package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Discord Profile",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows your Discord name and picture in the menu, or Anonymous with the Discord logo",
   autoEnabled = true,
   allowDisable = false
)
@Environment(EnvType.CLIENT)
public class DiscordProfile extends Module {
   private static final Identifier ANONYMOUS_PICTURE = Identifier.of("client", "textures/discord_anonymous.png");
   public final ModeSetting username = new ModeSetting(this, "Username", "Real User", "Anonymous");

   public static boolean anonymous() {
      DiscordProfile profile = Instance.get(DiscordProfile.class);
      return profile != null && profile.username.is("Anonymous");
   }

   public static String name() {
      return name(anonymous());
   }

   public static Identifier picture() {
      return picture(anonymous());
   }

   public static String name(boolean anonymous) {
      return anonymous ? "Anonymous" : Client.get().rpc().getProfileName();
   }

   public static Identifier picture(boolean anonymous) {
      return anonymous ? ANONYMOUS_PICTURE : Client.get().rpc().getProfileTexture();
   }
}
