package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.World;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.cosmetic.WingFlight;
import ru.avdeeeeeva.cosmetic.WingRocket;

@Environment(EnvType.CLIENT)
@Mixin({FireworkRocketEntity.class})
public abstract class WingFireworkHideMixin implements WingRocket {
   @Shadow
   private LivingEntity shooter;

   @Override
   public boolean goobaa$hiddenByWings() {
      return this.shooter != null && WingFlight.flying(this.shooter);
   }

   @Redirect(
      method = {"tick"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
      ),
      require = 0
   )
   private void goobaa$noTrail(World world, ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz) {
      if (!this.goobaa$hiddenByWings()) {
         world.addParticleClient(effect, x, y, z, vx, vy, vz);
      }
   }

   @Inject(
      method = {"handleStatus"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void goobaa$noBurst(byte status, CallbackInfo ci) {
      if (status == 17 && this.goobaa$hiddenByWings()) {
         ci.cancel();
      }
   }
}
