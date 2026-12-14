package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Auto RTP",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Press the activation key to start / stop running /rtp on a set delay"
)
@Environment(EnvType.CLIENT)
public class AutoRTP extends Module {
   public final BindSetting activationKey = new BindSetting(this, "Activation Key", -1);
   public final StringSetting region = new StringSetting(this, "Region", "");
   public final SliderSetting delay = new SliderSetting(this, "Delay", 0.8F, 0.1F, 2.0F, 0.05F);
   private static final long PRESS_DEBOUNCE_MS = 250L;
   private boolean running;
   private long nextAt;
   private long lastPress;

   @Override
   protected void onDisable() {
      this.running = false;
   }

   @EventHandler
   public void onKey(EventKey event) {
      int key = this.activationKey.get();
      if (mc.currentScreen == null && key > 7 && event.getKey() == key) {
         this.toggleRunning();
      }
   }

   @EventHandler
   public void onMousePress(MousePressEvent event) {
      int key = this.activationKey.get();
      if (event.getScreen() == null && key >= 0 && key <= 7 && event.getButton() == key && event.getAction() == 1) {
         this.toggleRunning();
      }
   }

   private void toggleRunning() {
      long now = System.currentTimeMillis();
      if (now - this.lastPress >= 250L) {
         this.lastPress = now;
         this.running = !this.running;
         this.nextAt = System.nanoTime();
         NotificationManager.send(
            this.running ? "Auto RTP started" : "Auto RTP stopped", NotificationManager.Type.INFO, new ItemStack(Items.ENDER_PEARL), 2000L
         );
      }
   }

   @EventHandler
   public void onFrame(EventDisplay event) {
      if (this.running) {
         if (mc.getNetworkHandler() == null) {
            this.running = false;
         } else if (mc.player != null) {
            long now = System.nanoTime();
            if (now >= this.nextAt) {
               this.nextAt = now + (long)(Math.max(0.05F, this.delay.getValue()) * 1.0E9F);
               String extra = this.region.getValue().trim();
               mc.getNetworkHandler().sendChatCommand(extra.isEmpty() ? "rtp" : "rtp " + extra);
            }
         }
      }
   }
}
