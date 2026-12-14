package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.combat.FakeLag;
import ru.avdeeeeeva.module.impl.combat.HitBoxes;
import ru.avdeeeeeva.module.impl.donut.BetterTrident;
import ru.avdeeeeeva.module.impl.render.ShaderEsp;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@Mixin({Entity.class})
public class EntityMixin implements IMinecraft {
   @Inject(
      method = {"pushAwayFrom"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cancelFakeLagPush(Entity entity, CallbackInfo ci) {
      Entity self = (Entity)(Object)this;
      if (FakeLag.isRenderGhost(self) || FakeLag.isRenderGhost(entity)) {
         ci.cancel();
      }
   }

   @ModifyExpressionValue(
      method = {"move"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/Entity;isLogicalSideForUpdatingMovement()Z",
         ordinal = 1
      )}
   )
   public boolean fixFalldistanceValue(boolean original) {
      return (Object)this == mc.player ? true : original;
   }

   @Inject(
      method = {"getTargetingMargin"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void client$getTargetingMargin(CallbackInfoReturnable<Float> cir) {
      Entity self = (Entity)(Object)this;
      if (self instanceof PlayerEntity
         && HitBoxes.get().isEnabled()
         && !(self instanceof PlayerEntity player && Client.get().friendManager().isFriend(player.getName().getString()))) {
         float base = (Float)cir.getReturnValue();
         float extra = HitBoxes.get().size.getValue();
         cir.setReturnValue(base + extra);
      }
   }

   @Inject(
      method = {"isGlowing"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void espMarkGlowing(CallbackInfoReturnable<Boolean> cir) {
      if (!(Boolean)cir.getReturnValue()) {
         ShaderEsp esp = ShaderEsp.getInstance();
         if (esp != null && esp.isEnabled() && ShaderEsp.isEspTarget((Entity)(Object)this)) {
            cir.setReturnValue(true);
         }
      }
   }

   @Inject(
      method = {"getTeamColorValue"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void espFriendTeamColor(CallbackInfoReturnable<Integer> cir) {
      ShaderEsp esp = ShaderEsp.getInstance();
      if (esp != null && esp.isEnabled()) {
         Entity self = (Entity)(Object)this;
         if (self instanceof PlayerEntity p && Client.get().friendManager().isFriend(p.getName().getString())) {
            cir.setReturnValue(5635925);
         }
      }
   }

   @Inject(
      method = {"isTouchingWaterOrRain"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void betterTridentWaterCheck(CallbackInfoReturnable<Boolean> cir) {
      if ((Object)this == mc.player && Client.get() != null && Client.get().moduleManager() != null) {
         BetterTrident bt = Client.get().moduleManager().get(BetterTrident.class);
         if (bt != null && bt.isEnabled()) {
            cir.setReturnValue(true);
         }
      }
   }
}
