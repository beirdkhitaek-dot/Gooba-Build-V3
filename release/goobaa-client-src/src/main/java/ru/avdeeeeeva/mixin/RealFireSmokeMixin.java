package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.RainFx;

@Environment(EnvType.CLIENT)
@Mixin({ClientWorld.class})
public abstract class RealFireSmokeMixin {
   @Inject(
      method = {"addParticleClient(Lnet/minecraft/particle/ParticleEffect;ZZDDDDDD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$smoke(
      ParticleEffect effect, boolean force, boolean decreased, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci
   ) {
      if (goobaa$take(effect, x, y, z)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$smokePlain(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
      if (goobaa$take(effect, x, y, z)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"addImportantParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$smokeImportantPlain(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
      if (goobaa$take(effect, x, y, z)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"addImportantParticleClient(Lnet/minecraft/particle/ParticleEffect;ZDDDDDD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$smokeImportant(ParticleEffect effect, boolean force, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
      if (goobaa$take(effect, x, y, z)) {
         ci.cancel();
      }
   }

   @Unique
   private static boolean goobaa$take(ParticleEffect effect, double x, double y, double z) {
      if (!RainFx.realFireActive()) {
         return false;
      } else {
         ParticleType<?> type = effect.getType();
         if (type == ParticleTypes.LAVA) {
            RainFx.ember(x, y, z);
            return true;
         } else if (type != ParticleTypes.FLAME && type != ParticleTypes.SMALL_FLAME && type != ParticleTypes.SOUL_FIRE_FLAME) {
            int kind = type == ParticleTypes.CAMPFIRE_COSY_SMOKE
               ? 1
               : (type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE ? 2 : (type == ParticleTypes.LARGE_SMOKE ? 3 : (type == ParticleTypes.SMOKE ? 4 : 0)));
            if (kind == 0) {
               return false;
            } else {
               RainFx.smokePuff(x, y, z, kind);
               return true;
            }
         } else {
            RainFx.flameParticle(x, y, z, type == ParticleTypes.SOUL_FIRE_FLAME, type == ParticleTypes.SMALL_FLAME);
            return true;
         }
      }
   }
}
