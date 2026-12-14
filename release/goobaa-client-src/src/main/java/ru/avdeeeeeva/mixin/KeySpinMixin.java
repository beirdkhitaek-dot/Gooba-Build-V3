package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.util.Hand;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.avdeeeeeva.module.impl.render.KeySpin;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemRenderer.class})
public class KeySpinMixin {
   @WrapOperation(
      method = {"renderFirstPersonItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"
      )},
      require = 0
   )
   private void goobaa$keySpin(
      HeldItemRenderer instance,
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext context,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      Operation<Void> original,
      @Local(argsOnly = true) Hand hand
   ) {
      KeySpin spin = hand == Hand.MAIN_HAND ? KeySpin.get() : null;
      if (spin != null) {
         matrices.push();
         if (spin.apply(matrices)) {
            original.call(new Object[]{instance, entity, stack, context, matrices, queue, light});
            matrices.pop();
            return;
         }

         matrices.pop();
      }

      original.call(new Object[]{instance, entity, stack, context, matrices, queue, light});
   }
}
