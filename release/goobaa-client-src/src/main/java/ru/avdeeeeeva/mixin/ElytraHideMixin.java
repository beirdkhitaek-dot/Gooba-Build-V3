package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.cosmetic.WingFlight;
import ru.avdeeeeeva.module.impl.render.Wings;

@Environment(EnvType.CLIENT)
@Mixin({ElytraFeatureRenderer.class})
public class ElytraHideMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void goobaa$hideElytraForWings(
      MatrixStack matrices, OrderedRenderCommandQueue queue, int light, BipedEntityRenderState state, float limbAngle, float limbDistance, CallbackInfo ci
   ) {
      if (state instanceof PlayerEntityRenderState player) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world != null
            && mc.world.getEntityById(player.id) instanceof AbstractClientPlayerEntity clientPlayer
            && (Wings.replacesElytra(clientPlayer) || WingFlight.hasWings(clientPlayer))) {
            ci.cancel();
         }
      }
   }
}
