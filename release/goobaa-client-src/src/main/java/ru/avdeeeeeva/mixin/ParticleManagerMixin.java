package ru.avdeeeeeva.mixin;

import java.util.Set;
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
import ru.avdeeeeeva.module.impl.render.NoRender;

@Environment(EnvType.CLIENT)
@Mixin({ParticleManager.class})
public class ParticleManagerMixin {
   private static final Set<ParticleType<?>> EXPLOSION_PARTICLES = Set.of(
      ParticleTypes.EXPLOSION,
      ParticleTypes.EXPLOSION_EMITTER,
      ParticleTypes.FLAME,
      ParticleTypes.SMALL_FLAME,
      ParticleTypes.SOUL_FIRE_FLAME,
      ParticleTypes.LAVA,
      ParticleTypes.SMOKE,
      ParticleTypes.LARGE_SMOKE
   );

   @Inject(
      method = {"addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void noExplosionParticles(
      ParticleEffect effect, double x, double y, double z, double velocityX, double velocityY, double velocityZ, CallbackInfoReturnable<Particle> cir
   ) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.isEnabled() && noRender.noExplosions.getValue() && EXPLOSION_PARTICLES.contains(effect.getType())) {
         cir.setReturnValue(null);
      }
   }
}
