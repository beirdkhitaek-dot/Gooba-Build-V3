package ru.avdeeeeeva.mixin;

import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.util.Arm;
import net.minecraft.item.ItemStack;
import net.minecraft.client.render.entity.model.ModelWithArms;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.inspect.WeaponInspect;

@Mixin({HeldItemFeatureRenderer.class})
public abstract class GoobaaKnifeThirdPersonMixin {
   @Inject(
      method = {"renderItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$renderItem(
      ArmedEntityRenderState state, ItemRenderState itemState, ItemStack stack, Arm arm, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci
   ) {
      if (!itemState.isEmpty() && WeaponInspect.active() != null) {
         matrices.push();
         ((ModelWithArms)((FeatureRenderer)(Object)this).getContextModel()).setArmAngle(state, arm, matrices);
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
         matrices.translate((arm == Arm.LEFT ? -1 : 1) / 16.0F, 0.125F, -0.625F);
         boolean drawn = WeaponInspect.renderThirdPerson(matrices, state, stack, arm, queue, light);
         matrices.pop();
         if (drawn) {
            ci.cancel();
         }
      }
   }
}
