package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.MoonPhase;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.Ambience;

@Environment(EnvType.CLIENT)
@Mixin({SkyRendering.class})
public class AmbienceSkyMixin {
   @Inject(
      method = {"renderStars"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void client$cancelStars(float brightness, MatrixStack matrices, CallbackInfo ci) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null && ambience.isEnabled() && ambience.skyx.getValue()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"renderCelestialBodies"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void client$cancelCelestial(
      MatrixStack matrices, float rainGradient, float skyAngle, float sunSize, MoonPhase moonPhase, float moonSize, float starBrightness, CallbackInfo ci
   ) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null && ambience.isEnabled() && ambience.skyx.getValue()) {
         ci.cancel();
      }
   }
}
