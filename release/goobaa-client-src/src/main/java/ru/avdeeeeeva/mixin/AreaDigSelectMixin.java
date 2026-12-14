package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.donut.AreaDig;
import ru.avdeeeeeva.module.impl.donut.AutoAreaDigger;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public class AreaDigSelectMixin {
   @Inject(
      method = {"doAttack"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$areaDigCorner1(CallbackInfoReturnable<Boolean> cir) {
      if (AreaDig.onSelectClick(true) || AutoAreaDigger.onSelectClick(true)) {
         cir.setReturnValue(false);
      }
   }

   @Inject(
      method = {"doItemUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$areaDigCorner2(CallbackInfo ci) {
      if (AreaDig.onSelectClick(false) || AutoAreaDigger.onSelectClick(false)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"handleBlockBreaking"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$areaDigNoBreak(boolean breaking, CallbackInfo ci) {
      if (AreaDig.blocksBreaking() || AutoAreaDigger.blocksBreaking()) {
         ci.cancel();
      }
   }
}
