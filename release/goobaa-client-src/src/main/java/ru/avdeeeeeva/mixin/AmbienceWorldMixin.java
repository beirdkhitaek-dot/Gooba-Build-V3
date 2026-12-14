package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.Ambience;

@Environment(EnvType.CLIENT)
@Mixin({World.class})
public class AmbienceWorldMixin {
   @Inject(
      method = {"getRainGradient"},
      cancellable = true,
      at = {@At("HEAD")},
      require = 0
   )
   private void client$rainGradient(float delta, CallbackInfoReturnable<Float> cir) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null) {
         float gradient = ambience.getRainGradient();
         if (gradient != -1.0F) {
            cir.setReturnValue(gradient);
         }
      }
   }

   @Inject(
      method = {"getThunderGradient"},
      cancellable = true,
      at = {@At("HEAD")},
      require = 0
   )
   private void client$thunderGradient(float delta, CallbackInfoReturnable<Float> cir) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null) {
         float gradient = ambience.getThunderGradient();
         if (gradient != -1.0F) {
            cir.setReturnValue(gradient);
         }
      }
   }
}
