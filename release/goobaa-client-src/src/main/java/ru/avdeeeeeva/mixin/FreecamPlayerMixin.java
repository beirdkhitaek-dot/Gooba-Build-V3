package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.misc.Freecam;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayerEntity.class})
public class FreecamPlayerMixin {
   @Inject(
      method = {"tick"},
      at = {@At("HEAD")}
   )
   private void onTick(CallbackInfo ci) {
      this.apply();
   }

   @Inject(
      method = {"tickMovement"},
      at = {@At("HEAD")}
   )
   private void onTickMovementHead(CallbackInfo ci) {
      this.apply();
   }

   @Inject(
      method = {"tickMovement"},
      at = {@At("TAIL")}
   )
   private void onTickMovementTail(CallbackInfo ci) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam freecam = Client.get().moduleManager().get(Freecam.class);
         if (freecam != null && freecam.isActive()) {
            ClientPlayerEntity player = (ClientPlayerEntity)(Object)this;
            freecam.lockPlayerInput(player);
            player.sidewaysSpeed = 0.0F;
            player.forwardSpeed = 0.0F;
         }
      }
   }

   private void apply() {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam freecam = Client.get().moduleManager().get(Freecam.class);
         if (freecam != null && freecam.isActive()) {
            freecam.lockPlayerInput((ClientPlayerEntity)(Object)this);
         }
      }
   }
}
