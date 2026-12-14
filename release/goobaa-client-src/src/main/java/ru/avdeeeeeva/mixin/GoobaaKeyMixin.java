package ru.avdeeeeeva.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.goobaa.InputControl;

@Mixin({KeyBinding.class})
public class GoobaaKeyMixin {
   @Inject(
      method = {"setPressed"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$held(boolean pressed, CallbackInfo ci) {
      if (InputControl.controls((KeyBinding)(Object)this)) {
         ci.cancel();
      }
   }
}
