package ru.avdeeeeeva.mixin;

import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.BetterMinecraft;

@Environment(EnvType.CLIENT)
@Mixin({BossBarHud.class})
public class BetterMinecraftBossBarMixin {
   @Shadow
   @Final
   public Map<UUID, ClientBossBar> bossBars;

   @Inject(
      method = {"render"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void client$renderBossBars(DrawContext context, CallbackInfo ci) {
      BetterMinecraft mod = BetterMinecraft.getInstance();
      if (mod != null && mod.isEnabled() && mod.modes.getValue("BossBar")) {
         ci.cancel();
         if (!this.bossBars.isEmpty()) {
            mod.renderBossBars(this.bossBars);
         }
      }
   }
}
