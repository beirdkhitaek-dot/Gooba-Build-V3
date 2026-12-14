package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.cosmetic.WingFlight;

@Environment(EnvType.CLIENT)
@Mixin({ArmedEntityRenderState.class})
public class WingFireworkHandMixin {
   @Inject(
      method = {"updateRenderState"},
      at = {@At("TAIL")},
      require = 0
   )
   private static void goobaa$noRocketInHand(LivingEntity entity, ArmedEntityRenderState state, ItemModelManager models, float tickProgress, CallbackInfo ci) {
      if (WingFlight.flying(entity)) {
         if (state.rightHandItem != null && state.rightHandItem.isOf(Items.FIREWORK_ROCKET)) {
            state.rightHandItemState.clear();
         }

         if (state.leftHandItem != null && state.leftHandItem.isOf(Items.FIREWORK_ROCKET)) {
            state.leftHandItemState.clear();
         }
      }
   }
}
