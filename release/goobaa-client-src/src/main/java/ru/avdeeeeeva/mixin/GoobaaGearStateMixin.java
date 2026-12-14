package ru.avdeeeeeva.mixin;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.GearState;
import ru.avdeeeeeva.module.impl.render.GlintFx;

@Mixin({ItemRenderState.class})
public abstract class GoobaaGearStateMixin implements GearState {
   @Unique
   private int goobaa$gear;

   @Override
   public int goobaa$gear() {
      return this.goobaa$gear;
   }

   @Override
   public void goobaa$setGear(int mode) {
      this.goobaa$gear = mode;
   }

   @Inject(
      method = {"clear"},
      at = {@At("HEAD")}
   )
   private void goobaa$clear(CallbackInfo ci) {
      this.goobaa$gear = 0;
   }

   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void goobaa$scope(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int i, CallbackInfo ci) {
      GlintFx.itemScope = this.goobaa$gear;
   }

   @Inject(
      method = {"render"},
      at = {@At("RETURN")}
   )
   private void goobaa$scopeEnd(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int i, CallbackInfo ci) {
      GlintFx.itemScope = 0;
   }

   @Inject(
      method = {"isAnimated"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void goobaa$animated(CallbackInfoReturnable<Boolean> cir) {
      if (this.goobaa$gear != 0) {
         cir.setReturnValue(true);
      }
   }
}
