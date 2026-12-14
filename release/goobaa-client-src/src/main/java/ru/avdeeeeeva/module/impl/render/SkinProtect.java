package ru.avdeeeeeva.module.impl.render;

import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;

@ModuleInfo(
   name = "Skin Protect",
   category = Category.RENDER,
   subcategory = Subcategory.SCREEN,
   desc = "Replaces player skins with an official Minecraft skin"
)
@Environment(EnvType.CLIENT)
public class SkinProtect extends Module {
   private static final long RETRY_MS = 5000L;
   public final ModeSetting target = new ModeSetting(this, "Target", "Urself", "Everyone");
   public final StringSetting playerName = new StringSetting(this, "Official Skin Name", "GoofyGoobaa").onAction(this::reloadSkin);
   private volatile SkinTextures skin;
   private volatile String loadingName = "";
   private volatile boolean loading;
   private volatile long lastAttempt;

   @Override
   protected void onEnable() {
      this.reloadSkin();
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.loadingName = "";
      this.skin = null;
      this.loading = false;
      this.lastAttempt = 0L;
      super.onDisable();
   }

   public SkinTextures skinFor(AbstractClientPlayerEntity player) {
      if (this.isEnabled() && mc.player != null) {
         if (this.skin == null) {
            this.ensureSkin();
         }

         if (this.skin == null) {
            return null;
         } else {
            return !this.target.is("Everyone") && !player.getUuid().equals(mc.player.getUuid()) ? null : this.skin;
         }
      } else {
         return null;
      }
   }

   private void ensureSkin() {
      String requested = this.requestedName();
      if (!requested.isEmpty() && !this.loading) {
         boolean sameName = requested.equalsIgnoreCase(this.loadingName);
         if (!sameName || System.currentTimeMillis() - this.lastAttempt >= 5000L) {
            this.reloadSkin();
         }
      }
   }

   private String requestedName() {
      return this.playerName.getValue() == null ? "" : this.playerName.getValue().trim();
   }

   public void reloadSkin() {
      String requested = this.requestedName();
      this.skin = null;
      this.loadingName = requested;
      this.lastAttempt = System.currentTimeMillis();
      if (!requested.isEmpty() && mc.getApiServices() != null && mc.getSkinProvider() != null) {
         this.loading = true;
         CompletableFuture.<Optional>supplyAsync(() -> mc.getApiServices().profileResolver().getProfileByName(requested))
            .thenCompose(profile -> this.fetch((Optional<GameProfile>)profile))
            .whenComplete((result, error) -> {
               if (requested.equalsIgnoreCase(this.loadingName)) {
                  this.skin = error == null && result != null ? result.orElse(null) : null;
                  this.loading = false;
                  this.lastAttempt = System.currentTimeMillis();
               }
            });
      } else {
         this.loading = false;
      }
   }

   private CompletableFuture<Optional<SkinTextures>> fetch(Optional<GameProfile> profile) {
      return profile.<CompletableFuture<Optional<SkinTextures>>>map(value -> mc.getSkinProvider().fetchSkinTextures(value))
         .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()));
   }
}
