package ru.avdeeeeeva.mixin;

import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.BlockFx;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class GoobaaPlaceMixin {
   @Inject(
      method = {"interactBlock"},
      at = {@At("HEAD")}
   )
   private void goobaa$placing(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
      BlockFx.placing(true);
   }

   @Inject(
      method = {"interactBlock"},
      at = {@At("RETURN")}
   )
   private void goobaa$placed(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
      BlockFx.placing(false);
   }
}
