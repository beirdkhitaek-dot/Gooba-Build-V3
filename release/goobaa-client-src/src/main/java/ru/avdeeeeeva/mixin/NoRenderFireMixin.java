package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.avdeeeeeva.module.impl.render.NoRender;

@Environment(EnvType.CLIENT)
@Mixin(
   value = {InGameOverlayRenderer.class},
   priority = 1500
)
public class NoRenderFireMixin {
   @Redirect(
      method = {"renderOverlays"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerEntity;isOnFire()Z"
      ),
      require = 0
   )
   private boolean goobaa$noFireOverlay(ClientPlayerEntity player) {
      return !NoRender.hidesFire() && player.isOnFire();
   }
}
