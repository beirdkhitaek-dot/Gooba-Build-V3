package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Auto Tpahere",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Automatically sends /tpahere or /tpa to a specified player"
)
@Environment(EnvType.CLIENT)
public class AutoTpahere extends Module {
   public final StringSetting playerName = new StringSetting(this, "Player Name", "");
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Tpahere", "Tpa");
   public final SliderSetting interval = new SliderSetting(this, "Interval (s)", 15.5F, 1.0F, 60.0F, 0.5F);
   private int tickTimer = 0;

   @Override
   protected void onEnable() {
      this.tickTimer = 0;
      String name = this.playerName.getValue().trim();
      if (name.isEmpty()) {
         this.info("§cNo player name set — disabling.");
         this.setEnabled(false);
      } else {
         String cmd = this.mode.is("Tpahere") ? "/tpahere" : "/tpa";
         String sec = String.valueOf(this.interval.getValue());
         this.info("§aEnabled §7— sending §e" + cmd + " " + name + " §7every §e" + sec + "s§7.");
         this.sendTpa();
      }
   }

   @Override
   protected void onDisable() {
      this.tickTimer = 0;
      this.info("§cDisabled.");
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         this.tickTimer++;
         int intervalTicks = (int)(this.interval.getValue() * 20.0F);
         if (this.tickTimer >= intervalTicks) {
            this.tickTimer = 0;
            this.sendTpa();
         }
      }
   }

   private void sendTpa() {
      if (mc.player != null && mc.player.networkHandler != null) {
         String name = this.playerName.getValue().trim();
         if (!name.isEmpty()) {
            String command = this.mode.is("Tpahere") ? "tpahere" : "tpa";
            mc.player.networkHandler.sendChatCommand(command + " " + name);
         }
      }
   }

   private void info(String message) {
      NotificationManager.send(message, NotificationManager.Type.INFO);
   }
}
