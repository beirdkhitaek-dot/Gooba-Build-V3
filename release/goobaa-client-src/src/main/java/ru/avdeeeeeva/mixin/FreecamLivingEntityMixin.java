package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.misc.Freecam;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntity.class})
public class FreecamLivingEntityMixin {
   @Inject(
      method = {"jump"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void preventJump(CallbackInfo ci) {
      if ((Object)this instanceof ClientPlayerEntity && Client.get() != null && Client.get().moduleManager() != null) {
         Freecam f = Client.get().moduleManager().get(Freecam.class);
         if (f != null && f.isActive() && !Freecam.isHoldingJump()) {
            ci.cancel();
         }
      }
   }

   @ModifyVariable(
      method = {"travel"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private Vec3d removeMovement(Vec3d movement) {
      if (!((Object)this instanceof ClientPlayerEntity)) {
         return movement;
      } else if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam f = Client.get().moduleManager().get(Freecam.class);
         return f != null && f.isActive() && !Freecam.isHoldingMovement() && !Freecam.isAirborneFlying((ClientPlayerEntity)(Object)this)
            ? new Vec3d(0.0, movement.y, 0.0)
            : movement;
      } else {
         return movement;
      }
   }
}
