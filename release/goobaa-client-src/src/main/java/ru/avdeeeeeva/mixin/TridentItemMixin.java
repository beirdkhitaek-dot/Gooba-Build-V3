package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.TridentItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.donut.BetterTrident;

@Environment(EnvType.CLIENT)
@Mixin({TridentItem.class})
public class TridentItemMixin {
   private static BetterTrident goobaa$module() {
      return Client.get() != null && Client.get().moduleManager() != null ? Client.get().moduleManager().get(BetterTrident.class) : null;
   }

   private static boolean goobaa$instant() {
      BetterTrident module = goobaa$module();
      return module != null && module.instantChargeActive();
   }

   private static boolean goobaa$anywhere() {
      BetterTrident module = goobaa$module();
      return module != null && module.riptideAnywhereActive();
   }

   @ModifyExpressionValue(
      method = {"onStoppedUsing"},
      at = {@At(
         value = "CONSTANT",
         args = {"intValue=10"}
      )},
      require = 0
   )
   private int goobaa$instantCharge(int original) {
      return goobaa$instant() ? 0 : original;
   }

   @WrapOperation(
      method = {"onStoppedUsing"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/player/PlayerEntity;isTouchingWaterOrRain()Z"
      )},
      require = 0
   )
   private boolean goobaa$riptideAnywhereOnRelease(PlayerEntity player, Operation<Boolean> original) {
      return goobaa$anywhere() || (Boolean)original.call(new Object[]{player});
   }

   @WrapOperation(
      method = {"onStoppedUsing"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;isTouchingWaterOrRain()Z"
      )},
      require = 0
   )
   private boolean goobaa$riptideAnywhereOnReleaseLiving(LivingEntity entity, Operation<Boolean> original) {
      return goobaa$anywhere() || (Boolean)original.call(new Object[]{entity});
   }

   @WrapOperation(
      method = {"use"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/player/PlayerEntity;isTouchingWaterOrRain()Z"
      )},
      require = 0
   )
   private boolean goobaa$riptideAnywhereOnUse(PlayerEntity player, Operation<Boolean> original) {
      return goobaa$anywhere() || (Boolean)original.call(new Object[]{player});
   }
}
