package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.misc.CustomFOV;
import ru.avdeeeeeva.module.impl.misc.Zoom;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public class CustomFOVMixin {
   @Inject(
      method = {"getFov"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void onGetFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         CustomFOV customFOV = Client.get().moduleManager().get(CustomFOV.class);
         if (customFOV != null && customFOV.isEnabled() && changingFov) {
            cir.setReturnValue(customFOV.fov.getValue());
         }

         Zoom zoom = Zoom.get();
         if (zoom != null && changingFov) {
            float factor = zoom.factor();
            if (factor > 1.0001F) {
               cir.setReturnValue((Float)cir.getReturnValue() / factor);
            }
         }
      }
   }
}
