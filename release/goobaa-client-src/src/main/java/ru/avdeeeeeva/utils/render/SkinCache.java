package ru.avdeeeeeva.utils.render;

import com.mojang.authlib.GameProfile;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;

@Environment(EnvType.CLIENT)
public final class SkinCache {
   private static final long RETRY_MS = 10000L;
   private static final Map<String, SkinCache.Entry> ENTRIES = new ConcurrentHashMap<>();

   private SkinCache() {
   }

   public static Identifier texture(String name) {
      PlayerListEntry online = online(name);
      if (online != null) {
         return online.getSkinTextures().body().texturePath();
      } else {
         SkinCache.Entry entry = fetch(name);
         SkinTextures skin = entry.skin;
         return skin != null ? skin.body().texturePath() : DefaultSkinHelper.getSteve().body().texturePath();
      }
   }

   public static String displayName(String name) {
      PlayerListEntry online = online(name);
      if (online != null) {
         return online.getProfile().name();
      } else {
         String known = fetch(name).displayName;
         return known != null ? known : name;
      }
   }

   public static boolean isOnline(String name) {
      return online(name) != null;
   }

   private static PlayerListEntry online(String name) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.getNetworkHandler() != null && name != null) {
         for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            if (name.equalsIgnoreCase(entry.getProfile().name())) {
               return entry;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static SkinCache.Entry fetch(String name) {
      SkinCache.Entry entry = ENTRIES.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> new SkinCache.Entry());
      MinecraftClient mc = MinecraftClient.getInstance();
      if (entry.skin != null || entry.loading || System.currentTimeMillis() - entry.lastAttempt < 10000L) {
         return entry;
      } else if (mc.getApiServices() != null && mc.getSkinProvider() != null) {
         entry.loading = true;
         entry.lastAttempt = System.currentTimeMillis();
         CompletableFuture.<Optional<GameProfile>>supplyAsync(() -> mc.getApiServices().profileResolver().getProfileByName(name))
            .thenCompose(
               profile -> {
                  profile.ifPresent(p -> entry.displayName = p.name());
                  return profile
                     .map(p -> mc.getSkinProvider().fetchSkinTextures(p))
                     .orElseGet(() -> CompletableFuture.completedFuture(Optional.<SkinTextures>empty()));
               }
            )
            .whenComplete((result, error) -> {
               if (error == null && result != null) {
                  result.ifPresent(s -> entry.skin = s);
               }

               entry.loading = false;
            });
         return entry;
      } else {
         return entry;
      }
   }

   private static final class Entry {
      volatile SkinTextures skin;
      volatile String displayName;
      volatile boolean loading;
      volatile long lastAttempt;
   }
}
