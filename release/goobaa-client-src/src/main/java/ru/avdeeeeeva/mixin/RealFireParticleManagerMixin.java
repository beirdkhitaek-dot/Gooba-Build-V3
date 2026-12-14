package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.RainFx;

@Environment(EnvType.CLIENT)
@Mixin({ParticleManager.class})
public abstract class RealFireParticleManagerMixin {
   @Inject(
      method = {"addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$replace(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
      if (RainFx.realFireActive()) {
         ParticleType<?> type = effect.getType();
         if (type == ParticleTypes.LAVA) {
            RainFx.ember(x, y, z);
         } else if (type != ParticleTypes.FLAME && type != ParticleTypes.SMALL_FLAME && type != ParticleTypes.SOUL_FIRE_FLAME) {
            if (type != ParticleTypes.CAMPFIRE_COSY_SMOKE && type != ParticleTypes.CAMPFIRE_SIGNAL_SMOKE && type != ParticleTypes.LARGE_SMOKE && type != ParticleTypes.SMOKE) {
               return;
            }

            RainFx.smokePuff(x, y, z, type == ParticleTypes.CAMPFIRE_COSY_SMOKE ? 1 : (type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE ? 2 : (type == ParticleTypes.LARGE_SMOKE ? 3 : 4)));
         } else {
            RainFx.flameParticle(x, y, z, type == ParticleTypes.SOUL_FIRE_FLAME, type == ParticleTypes.SMALL_FLAME);
         }

         cir.setReturnValue(null);
      }
   }
}
