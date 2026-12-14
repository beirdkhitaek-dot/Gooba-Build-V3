package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.Ambience;
import ru.avdeeeeeva.module.impl.render.WorldLook;

@Environment(EnvType.CLIENT)
@Mixin({AtmosphericFogModifier.class})
public class AmbienceFogMixin {
   @Inject(
      method = {"getFogColor"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void client$fogColor(ClientWorld world, Camera camera, int viewDistance, float tickProgress, CallbackInfoReturnable<Integer> cir) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null && ambience.isEnabled() && ambience.useFog.getValue()) {
         cir.setReturnValue(ambience.applyNightMode(ambience.getActiveFogColor()));
      }
   }

   @Inject(
      method = {"applyStartEndModifier"},
      at = {@At("RETURN")},
      require = 0
   )
   private void client$fogDistance(FogData fogData, Camera camera, ClientWorld world, float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
      Ambience ambience = Ambience.getInstance();
      float w = WorldLook.ambienceFog();
      float[] range = w > 0.0F && ambience != null ? ambience.fogRange() : null;
      if (range != null) {
         float start = range[0];
         float end = range[1];
         fogData.environmentalStart = fogData.environmentalStart + (start - fogData.environmentalStart) * w;
         fogData.environmentalEnd = fogData.environmentalEnd + (end - fogData.environmentalEnd) * w;
         fogData.skyEnd = fogData.skyEnd + (Math.min(fogData.skyEnd, end) - fogData.skyEnd) * w;
         fogData.cloudEnd = fogData.cloudEnd + (Math.min(fogData.cloudEnd, end) - fogData.cloudEnd) * w;
      }
   }
}
