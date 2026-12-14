package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.network.CookieStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.misc.AutoReconnect;

@Environment(EnvType.CLIENT)
@Mixin({ConnectScreen.class})
public class AutoReconnectMixin {
   @Inject(
      method = {"connect(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/network/ServerAddress;Lnet/minecraft/client/network/ServerInfo;ZLnet/minecraft/client/network/CookieStorage;)V"},
      at = {@At("HEAD")},
      require = 0
   )
   private static void rememberConnection(
      Screen parent, MinecraftClient client, ServerAddress address, ServerInfo info, boolean quickPlay, CookieStorage cookies, CallbackInfo ci
   ) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         AutoReconnect ar = Client.get().moduleManager().get(AutoReconnect.class);
         if (ar != null) {
            ar.rememberConnection(address, info);
         }
      }
   }
}
