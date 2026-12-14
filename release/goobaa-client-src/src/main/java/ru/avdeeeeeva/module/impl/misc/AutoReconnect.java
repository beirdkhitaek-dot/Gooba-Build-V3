package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Auto Reconnect",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT,
   desc = "Automatically reconnects when disconnected from a server."
)
@Environment(EnvType.CLIENT)
public class AutoReconnect extends Module {
   public final SliderSetting delay = new SliderSetting(this, "Delay", 3.5F, 0.0F, 60.0F, 0.1F);
   public ServerAddress lastServerAddress;
   public ServerInfo lastServerInfo;
   private long disconnectedAt = -1L;
   private boolean reconnecting;
   private Screen observedScreen;
   private boolean skipNext;

   public void skipNext() {
      this.skipNext = true;
   }

   @Override
   protected void onDisable() {
      this.disconnectedAt = -1L;
      this.reconnecting = false;
      this.observedScreen = null;
      this.skipNext = false;
   }

   public void rememberConnection(ServerAddress address, ServerInfo info) {
      if (address != null && info != null) {
         this.lastServerAddress = address;
         this.lastServerInfo = info;
      }
   }

   public boolean hasLastServer() {
      return this.lastServerAddress != null && this.lastServerInfo != null;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.currentScreen != this.observedScreen) {
         this.observedScreen = mc.currentScreen;
         if (mc.currentScreen instanceof ConnectScreen && !this.reconnecting) {
            this.skipNext = false;
         }

         if (mc.currentScreen instanceof DisconnectedScreen) {
            this.disconnectedAt = -1L;
            this.reconnecting = false;
         }
      }

      ServerInfo current = mc.getCurrentServerEntry();
      if (current != null && mc.getNetworkHandler() != null) {
         this.rememberConnection(ServerAddress.parse(current.address), current);
         this.disconnectedAt = -1L;
         this.reconnecting = false;
      }

      if (mc.currentScreen instanceof DisconnectedScreen && this.hasLastServer() && !this.reconnecting && !this.skipNext) {
         if (this.disconnectedAt < 0L) {
            this.disconnectedAt = System.currentTimeMillis();
         }

         long waitMs = (long)(this.delay.getValue() * 1000.0F);
         if (System.currentTimeMillis() - this.disconnectedAt >= waitMs) {
            this.reconnecting = true;
            ConnectScreen.connect(mc.currentScreen, mc, this.lastServerAddress, this.lastServerInfo, false, null);
         }
      }
   }
}
