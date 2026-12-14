package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.CreamyKeys;

@Environment(EnvType.CLIENT)
@Mixin({Mouse.class})
public class CreamyMouseMixin {
   @Inject(
      method = {"onMouseButton"},
      at = {@At("HEAD")},
      require = 0
   )
   private void goobaa$clickSound(long window, MouseInput input, int action, CallbackInfo ci) {
      CreamyKeys keys = CreamyKeys.get();
      if (keys != null) {
         keys.onMouse(action, input.button());
      }
   }
}
