package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.client.network.ClientPlayerEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.manager.event_impl.EventJump;
import ru.avdeeeeeva.manager.event_impl.SwingDurationEvent;
import ru.avdeeeeeva.module.impl.player.NoDelay;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.math.MathUtil;

@Environment(EnvType.CLIENT)
@Mixin({LivingEntity.class})
public abstract class LivingEntityMixin implements IMinecraft {
   @Shadow
   public abstract boolean hasStatusEffect(RegistryEntry<StatusEffect> var1);

   @Shadow
   @Nullable
   public abstract StatusEffectInstance getStatusEffect(RegistryEntry<StatusEffect> var1);

   @ModifyConstant(
      method = {"tickMovement"},
      constant = {@Constant(
         intValue = 10
      )}
   )
   private int modifyJumpTicks(int original) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (self instanceof ClientPlayerEntity) {
         NoDelay noDelay = NoDelay.get();
         if (noDelay != null && noDelay.isEnabled() && noDelay.jump.getValue()) {
            return MathUtil.randomInt(0, 3);
         }
      }

      return original;
   }

   @Inject(
      method = {"getHandSwingDuration"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void swingProgressHook(CallbackInfoReturnable<Integer> cir) {
      if ((Object)this == mc.player) {
         SwingDurationEvent event = new SwingDurationEvent();
         event.hook();
         if (event.isCancelled()) {
            float animation = event.getAnimation();
            if (StatusEffectUtil.hasHaste(mc.player)) {
               animation *= 6 - (1 + StatusEffectUtil.getHasteAmplifier(mc.player));
            } else {
               animation *= this.hasStatusEffect(StatusEffects.MINING_FATIGUE) ? 6 + (1 + this.getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) * 2 : 6.0F;
            }

            cir.setReturnValue((int)animation);
         }
      }
   }

   @Inject(
      method = {"jump"},
      at = {@At("HEAD")}
   )
   public void jumpYo(CallbackInfo ci) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (self instanceof PlayerEntity playerEntity) {
         new EventJump(playerEntity).hook();
      }
   }
}
