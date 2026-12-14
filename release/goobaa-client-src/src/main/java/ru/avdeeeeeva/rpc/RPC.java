package ru.avdeeeeeva.rpc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.display.DiscordPresence;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.math.ServerUtil;
import ru.avdeeeeeva.utils.render.UrlImageTexture;

@Environment(EnvType.CLIENT)
public class RPC implements IMinecraft {
   public static DiscordRichPresence presence = new DiscordRichPresence();
   public static volatile boolean started;
   private static volatile long startedAt;
   private static Thread thread;
   private static final Identifier PROFILE_PLACEHOLDER = Identifier.of("client", "textures/discord_anonymous.png");
   private volatile String avatarUrl;
   private volatile String profileName;
   private DiscordEventHandlers handlers;

   public String getProfileName() {
      String name = this.profileName;
      return name != null && !name.isBlank() ? name : "User";
   }

   private void clearProfile() {
      this.profileName = null;
      this.avatarUrl = null;
   }

   public Identifier getProfileTexture() {
      String url = this.avatarUrl;
      if (url == null) {
         return PROFILE_PLACEHOLDER;
      } else {
         Identifier texture = UrlImageTexture.getIdentifier(url);
         return texture == null ? PROFILE_PLACEHOLDER : texture;
      }
   }

   private void updateProfile(DiscordUser user) {
      if (user != null && user.userId != null && user.userId.matches("[0-9]{1,20}")) {
         this.profileName = user.username;
         if (user.avatar != null && user.avatar.matches("(?:a_)?[a-fA-F0-9]+")) {
            this.avatarUrl = "https://cdn.discordapp.com/avatars/" + user.userId + "/" + user.avatar + ".png?size=128";
         } else {
            try {
               int index = user.discriminator != null && user.discriminator.matches("[0-9]{1,4}") && !user.discriminator.equals("0")
                  ? Integer.parseInt(user.discriminator) % 5
                  : (int)((Long.parseUnsignedLong(user.userId) >>> 22) % 6L);
               this.avatarUrl = "https://cdn.discordapp.com/embed/avatars/" + index + ".png";
            } catch (NumberFormatException var3) {
               this.avatarUrl = null;
            }
         }
      } else {
         this.clearProfile();
      }
   }

   private static DiscordPresence getModuleSafe() {
      try {
         if (Client.get == null) {
            return null;
         } else {
            return Client.get().moduleManager() == null ? null : Client.get().moduleManager().get(DiscordPresence.class);
         }
      } catch (Throwable var1) {
         return null;
      }
   }

   private static void updatePresenceText() {
      String server = ServerUtil.server;
      boolean inServer = server != null && !server.isBlank() && !server.equalsIgnoreCase("Vanilla") && !server.equalsIgnoreCase("Local");
      DiscordPresence mod = getModuleSafe();
      boolean showServer = mod == null || mod.showServer.getValue();
      if (inServer && showServer) {
         presence.details = server;
      } else if (inServer) {
         presence.details = "Playing Minecraft";
      } else {
         presence.details = "Lobby";
      }

      presence.state = null;
      presence.startTimestamp = mod != null && !mod.showTime.getValue() ? 0L : startedAt;
      presence.largeImageText = mod != null && !mod.showVersion.getValue() ? "Goobaa" : "Goobaa - 1.21.11";
   }

   private static void applyButtons() {
      DiscordPresence mod = getModuleSafe();
      if (mod != null && mod.showButtons.getValue()) {
         String l1 = "Web";
         String u1 = "";
         String l2 = "Discord";
         String u2 = "";
         boolean b1 = l1 != null && !l1.isBlank() && u1 != null && !u1.isBlank();
         boolean b2 = l2 != null && !l2.isBlank() && u2 != null && !u2.isBlank();
         presence.button_label_1 = b1 ? l1.substring(0, Math.min(l1.length(), 31)) : null;
         presence.button_url_1 = b1 ? u1 : null;
         presence.button_label_2 = b2 ? l2.substring(0, Math.min(l2.length(), 31)) : null;
         presence.button_url_2 = b2 ? u2 : null;
      } else {
         presence.button_label_1 = null;
         presence.button_url_1 = null;
         presence.button_label_2 = null;
         presence.button_url_2 = null;
      }
   }

   public void startRpc() {
      if (DiscordRPC.Loader.isAvailable()) {
         DiscordRPC rpc = DiscordRPC.Loader.getInstance();
         if (!started) {
            try {
               this.clearProfile();
               this.handlers = new DiscordEventHandlers();
               this.handlers.ready = this::updateProfile;
               this.handlers.disconnected = (code, message) -> this.clearProfile();
               this.handlers.errored = (code, message) -> this.clearProfile();
               rpc.Discord_Initialize("1535976126726275094", this.handlers, true, "");
               startedAt = System.currentTimeMillis() / 1000L;
               presence.startTimestamp = startedAt;
               updatePresenceText();
               presence.largeImageKey = "https://i.ibb.co/Cs3x5YTL/4d1f7f9b-63ee-4b4f-9faf-d67fb5ed11db.png";
               applyButtons();
               rpc.Discord_UpdatePresence(presence);
               started = true;
            } catch (Throwable var3) {
               started = false;
               this.clearProfile();
               return;
            }

            thread = new Thread(() -> {
               while (!Thread.currentThread().isInterrupted()) {
                  try {
                     rpc.Discord_RunCallbacks();
                     updatePresenceText();
                     presence.largeImageKey = "https://i.ibb.co/Cs3x5YTL/4d1f7f9b-63ee-4b4f-9faf-d67fb5ed11db.png";
                     applyButtons();
                     rpc.Discord_UpdatePresence(presence);
                  } catch (Throwable var4) {
                     started = false;
                     this.clearProfile();
                     break;
                  }

                  try {
                     Thread.sleep(2000L);
                  } catch (InterruptedException var3x) {
                     Thread.currentThread().interrupt();
                     break;
                  }
               }
            }, "TH-RPC-Handler");
            thread.setDaemon(true);
            thread.start();
         }
      }
   }

   public void stopRpc() {
      this.clearProfile();
      if (started || this.handlers != null) {
         started = false;
         if (thread != null) {
            thread.interrupt();

            try {
               thread.join(2500L);
            } catch (InterruptedException var3) {
            }

            thread = null;
         }

         try {
            DiscordRPC rpc = DiscordRPC.Loader.getInstance();
            if (rpc != null) {
               rpc.Discord_ClearPresence();
               rpc.Discord_Shutdown();
            }
         } catch (Throwable var2) {
         }

         this.handlers = null;
         this.clearProfile();
      }
   }
}
