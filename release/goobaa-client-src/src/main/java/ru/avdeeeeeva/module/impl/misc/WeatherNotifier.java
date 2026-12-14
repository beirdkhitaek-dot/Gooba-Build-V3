package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.world.ClientWorld;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Weather Notifier",
   category = Category.OTHER,
   subcategory = Subcategory.TRACKERS,
   desc = "Notifies when rain or a thunderstorm starts and when rain ends."
)
@Environment(EnvType.CLIENT)
public class WeatherNotifier extends Module {
   private boolean wasRaining;
   private boolean wasThundering;
   private ClientWorld lastWorld;

   @Override
   protected void onEnable() {
      this.resetState();
   }

   @Override
   protected void onDisable() {
      this.resetState();
   }

   @EventHandler
   public void onTick(EventTick event) {
      ClientWorld world = mc.world;
      if (world == null) {
         this.resetState();
      } else {
         if (world != this.lastWorld) {
            this.lastWorld = world;
            this.wasRaining = false;
            this.wasThundering = false;
         }

         boolean raining = world.isRaining();
         boolean thundering = world.isThundering();
         if (thundering && !this.wasThundering) {
            this.notifyHud("Weather Alert", "Thunderstorm started!", new ItemStack(Items.LIGHTNING_ROD));
         } else if (raining && !this.wasRaining) {
            this.notifyHud("Weather Alert", "It has started raining!", new ItemStack(Items.WATER_BUCKET));
         }

         if (!raining && this.wasRaining) {
            this.notifyHud("Weather Alert", "Rain ended!", new ItemStack(Items.SUNFLOWER));
         }

         this.wasRaining = raining;
         this.wasThundering = thundering;
      }
   }

   private void notifyHud(String title, String description, ItemStack icon) {
      NotificationManager.send(title + ": " + description, NotificationManager.Type.INFO, icon);
   }

   private void resetState() {
      this.lastWorld = null;
      this.wasRaining = false;
      this.wasThundering = false;
   }
}
