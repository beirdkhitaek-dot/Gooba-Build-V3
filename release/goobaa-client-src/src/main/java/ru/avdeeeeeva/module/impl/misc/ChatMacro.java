package ru.avdeeeeeva.module.impl.misc;

import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Chat Macro",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT,
   desc = "Sends chat messages/commands when activated. Separate lines with | symbol."
)
@Environment(EnvType.CLIENT)
public class ChatMacro extends Module {
   public final StringSetting messages = new StringSetting(this, "Messages", "");
   public final SliderSetting delay = new SliderSetting(this, "Delay Ticks", 20.0F, 1.0F, 100.0F, 1.0F);
   private int currentLine;
   private int timer;
   private boolean finished;
   private List<String> lines;

   @Override
   protected void onEnable() {
      this.finished = false;
      this.currentLine = 0;
      this.timer = 0;
      this.lines = null;
      String raw = this.messages.getValue().trim();
      if (raw.isEmpty()) {
         NotificationManager.send("No messages configured", NotificationManager.Type.WARNING);
         this.finished = true;
      } else {
         this.lines = Arrays.stream(raw.split("\\|")).map(String::trim).filter(s -> !s.isEmpty()).toList();
         if (this.lines.isEmpty()) {
            this.finished = true;
         }
      }
   }

   @Override
   protected void onDisable() {
      this.lines = null;
      this.currentLine = 0;
      this.timer = 0;
      this.finished = true;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.finished = true;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (this.finished || mc.player == null || this.lines == null || this.currentLine >= this.lines.size()) {
         this.stop();
      } else if (++this.timer >= Math.max(1, Math.round(this.delay.getValue()))) {
         this.timer = 0;
         String msg = this.lines.get(this.currentLine++);
         if (mc.player.networkHandler == null) {
            this.stop();
         } else {
            if (msg.startsWith("/")) {
               mc.player.networkHandler.sendChatCommand(msg.substring(1));
            } else {
               mc.player.networkHandler.sendChatMessage(msg);
            }

            if (this.currentLine >= this.lines.size()) {
               this.stop();
            }
         }
      }
   }

   private void stop() {
      this.finished = true;
      this.lines = null;
      mc.execute(() -> {
         if (this.isEnabled()) {
            this.setEnabled(false, false);
         }
      });
   }
}
