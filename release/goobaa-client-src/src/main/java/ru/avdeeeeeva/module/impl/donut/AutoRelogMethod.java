package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Formatting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Auto Relog Method",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Relogs once at Y -5 and tells you to fly up, then waits 30 seconds and for you to leave and return to Y -5"
)
@Environment(EnvType.CLIENT)
public class AutoRelogMethod extends Module {
   private static final int TARGET_Y = -5;
   private static final long COOLDOWN_MS = 30000L;
   public final SliderSetting relogDelay = new SliderSetting(this, "Relog Delay", 1.5F, 0.5F, 10.0F, 0.1F);
   private AutoRelogMethod.State state = AutoRelogMethod.State.IDLE;
   private ServerAddress address;
   private ServerInfo info;
   private long stateSince;
   private boolean needsLeave;
   private long cooldownStarted = -30000L;
   private static final int MAX_ATTEMPTS = 5;
   private int attempts;

   @Override
   protected void onDisable() {
      this.state = AutoRelogMethod.State.IDLE;
   }

   @EventHandler
   public void onTick(EventTick event) {
      this.tick();
   }

   public void tick() {
      long now = System.currentTimeMillis();
      switch (this.state) {
         case IDLE:
            if (mc.player == null || mc.getNetworkHandler() == null) {
               return;
            }

            if (mc.player.getBlockY() != -5) {
               this.needsLeave = false;
               return;
            }

            ServerInfo current = mc.getCurrentServerEntry();
            if (this.needsLeave || now - this.cooldownStarted < 30000L || current == null) {
               return;
            }

            this.info = current;
            this.address = ServerAddress.parse(current.address);
            this.setState(AutoRelogMethod.State.DISCONNECTING, now);
            mc.getNetworkHandler().getConnection().disconnect(Text.literal("Goobaa Auto Relog"));
            break;
         case DISCONNECTING:
            if (mc.player == null && mc.world == null) {
               if (now - this.stateSince >= (long)(this.relogDelay.getValue() * 1000.0F)) {
                  this.attempts = 0;
                  this.reconnect(now);
               }
            } else if (now - this.stateSince > 10000L) {
               this.setState(AutoRelogMethod.State.IDLE, now);
            }
            break;
         case RECONNECTING:
            if (mc.player != null && mc.getNetworkHandler() != null) {
               this.setState(AutoRelogMethod.State.JOINING, now);
            } else if (mc.currentScreen instanceof DisconnectedScreen && now - this.stateSince > 1000L) {
               if (this.attempts >= 5) {
                  this.finish(now);
               } else if (now - this.stateSince > 4000L) {
                  this.reconnect(now);
               }
            } else if (now - this.stateSince > 30000L) {
               this.finish(now);
            }
            break;
         case JOINING:
            if (now - this.stateSince >= 1500L) {
               flyUp();
               this.finish(now);
            }
      }
   }

   private void reconnect(long now) {
      this.attempts++;
      this.setState(AutoRelogMethod.State.RECONNECTING, now);
      ServerAddress target = this.address;
      ServerInfo server = this.info;
      mc.execute(() -> ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), mc, target, server, false, null));
   }

   private void setState(AutoRelogMethod.State state, long now) {
      this.state = state;
      this.stateSince = now;
   }

   private void finish(long now) {
      this.state = AutoRelogMethod.State.IDLE;
      this.needsLeave = true;
      this.cooldownStarted = now;
   }

   public static void flyUp() {
      if (mc.inGameHud != null) {
         mc.inGameHud.getChatHud().addMessage(Text.literal("FLY UP!").formatted(new Formatting[]{Formatting.LIGHT_PURPLE, Formatting.BOLD}));
      }

      NotificationManager.send("FLY UP!", NotificationManager.Type.WARNING, new ItemStack(Items.ELYTRA), 5000L);
   }

   private static enum State {
      IDLE,
      DISCONNECTING,
      RECONNECTING,
      JOINING;
   }
}
