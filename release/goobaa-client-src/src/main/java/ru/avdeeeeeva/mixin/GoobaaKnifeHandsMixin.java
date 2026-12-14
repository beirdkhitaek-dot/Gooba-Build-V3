package ru.avdeeeeeva.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.inspect.WeaponInspect;

@Mixin({HeldItemRenderer.class})
public abstract class GoobaaKnifeHandsMixin {
   @Inject(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = {@At("HEAD")}
   )
   private void goobaa$handsBegin(float tickProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, CallbackInfo ci) {
      WeaponInspect.handsBegin(matrices);
   }

   @Inject(
      method = {"renderFirstPersonItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$packKnife(
      AbstractClientPlayerEntity player,
      float tickProgress,
      float pitch,
      Hand hand,
      float swingProgress,
      ItemStack item,
      float equipProgress,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      CallbackInfo ci
   ) {
      if (WeaponInspect.renderPackHand(player, tickProgress, hand, item, matrices, queue, light)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"swingArm"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$swingArm(float swingProgress, MatrixStack matrices, int side, Arm arm, CallbackInfo ci) {
      if (WeaponInspect.ownsHand(arm)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"applyEquipOffset"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$equipOffset(MatrixStack matrices, Arm arm, float equipProgress, CallbackInfo ci) {
      if (WeaponInspect.ownsHand(arm)) {
         matrices.translate((arm == Arm.RIGHT ? 1 : -1) * 0.56F, -0.52F, -0.72F);
         ci.cancel();
      } else {
         float dip = WeaponInspect.offhandDip(arm);
         if (dip > 0.0F) {
            float s = dip * dip * (3.0F - 2.0F * dip);
            matrices.translate((arm == Arm.RIGHT ? 1 : -1) * 0.12F * s, -0.75F * s, 0.1F * s);
         }
      }
   }

   @Inject(
      method = {"renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$renderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
      if (context.isFirstPerson() && !stack.isEmpty()) {
         boolean mainHand = entity.getMainHandStack() == stack;
         if (WeaponInspect.renderItem(matrices, entity, stack, context, queue, light, mainHand)) {
            ci.cancel();
         }
      }
   }
}
