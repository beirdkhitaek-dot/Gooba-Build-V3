package ru.avdeeeeeva.module.impl.display;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.screen.Menu;

@ModuleInfo(
   name = "ClickGUI",
   category = Category.CLIENT,
   subcategory = Subcategory.CLIENT,
   key = 344,
   desc = "Controls the ClickGUI scale",
   autoEnabled = true,
   allowDisable = false
)
@Environment(EnvType.CLIENT)
public class ClickGui extends Module {
   private static final long OVERRIDE_WINDOW_MS = 400L;
   private static volatile long overrideUntil;
   public SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.5F, 1.5F, 0.05F).setVisible(() -> false);
   public BooleanSetting anticheatOff = new BooleanSetting(this, "Anti-Cheat Off", false).setVisible(() -> false);
   public BooleanSetting sounds = new BooleanSetting(this, "Sounds", false);
   public SliderSetting soundVolume = new SliderSetting(this, "Sound Volume", 100.0F, 0.0F, 100.0F, 1.0F).setVisible(() -> this.sounds.getValue());
   private static final int DEFAULT_KEY = 344;

   @Override
   public int getKey() {
      int key = super.getKey();
      return key > 0 ? key : 344;
   }

   public static boolean isGuiKey(int key) {
      if (key > 0 && Client.get() != null && Client.get().moduleManager() != null) {
         ClickGui module = Client.get().moduleManager().get(ClickGui.class);
         return module != null && module.getKey() == key;
      } else {
         return false;
      }
   }

   public static boolean shouldBlockForeignScreen(Screen current, Screen incoming) {
      if (incoming != null && !(incoming instanceof Menu)) {
         return !(current instanceof Menu) ? false : System.currentTimeMillis() < overrideUntil;
      } else {
         return false;
      }
   }

   public static void releaseOverride() {
      overrideUntil = 0L;
   }

   public static void openGui() {
      openClassicToggle();
   }

   public static void openClassic(Screen returnTo) {
      openClassicToggle();
   }

   private static void openClassicToggle() {
      Menu menu = Client.get() == null ? null : Client.get().clickGuiScreen();
      if (menu != null) {
         if (mc.currentScreen instanceof Menu open) {
            open.close();
         } else {
            menu.setReturnScreen(mc.world == null ? mc.currentScreen : null);
            overrideUntil = System.currentTimeMillis() + 400L;
            mc.execute(() -> {
               overrideUntil = System.currentTimeMillis() + 400L;
               mc.setScreen(menu);
            });
         }
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      if (event.getKey() == this.getKey()) {
         openGui();
      }
   }
}
