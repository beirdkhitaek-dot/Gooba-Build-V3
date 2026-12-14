package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.entity.ItemEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.ItemPhysics;
import ru.avdeeeeeva.utils.render.IItemEntityState;

@Environment(EnvType.CLIENT)
@Mixin({ItemEntityRenderer.class})
public class ItemEntityRendererMixin {
   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V"},
      at = {@At("TAIL")},
      require = 0
   )
   private void captureGroundState(ItemEntity itemEntity, ItemEntityRenderState state, float tickProgress, CallbackInfo ci) {
      ((IItemEntityState)state).goobaa$setOnGround(itemEntity.isOnGround());
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/Box;)V",
         shift = Shift.BEFORE
      )},
      require = 0
   )
   private void applyPhysics(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState, CallbackInfo ci) {
      ItemPhysics itemPhysics = ItemPhysics.getInstance();
      if (itemPhysics != null && itemPhysics.isEnabled()) {
         if (itemPhysics.smallSize.getValue()) {
            matrices.scale(0.5F, 0.5F, 0.5F);
         }

         if (((IItemEntityState)state).goobaa$isOnGround()) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
         } else {
            float spin = ItemEntity.getRotation(state.age, state.uniqueOffset) * 300.0F;
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(spin));
         }
      }
   }
}
