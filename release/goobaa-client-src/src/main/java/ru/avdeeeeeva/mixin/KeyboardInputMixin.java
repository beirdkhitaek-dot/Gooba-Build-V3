package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.input.Input;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.manager.event_impl.EventMoveInput;
import ru.avdeeeeeva.manager.event_impl.InputEvent;
import ru.avdeeeeeva.module.impl.combat.AutoInvTotem;
import ru.avdeeeeeva.module.impl.combat.AutoTotem;
import ru.avdeeeeeva.module.impl.misc.Freecam;

@Environment(EnvType.CLIENT)
@Mixin({KeyboardInput.class})
public abstract class KeyboardInputMixin extends Input {
   @Shadow
   @Final
   private GameOptions settings;

   @ModifyExpressionValue(
      method = {"tick"},
      at = {@At(
         value = "NEW",
         target = "(ZZZZZZZ)Lnet/minecraft/util/PlayerInput;"
      )}
   )
   private PlayerInput tickHook(PlayerInput original) {
      InputEvent event = new InputEvent(original);
      event.hook();
      return original;
   }

   @Unique
   private float abobaGetMovementMultiplier(boolean positive, boolean negative) {
      if (positive == negative) {
         return 0.0F;
      } else {
         return positive ? 1.0F : -1.0F;
      }
   }

   @Inject(
      method = {"tick"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/input/KeyboardInput;playerInput:Lnet/minecraft/util/PlayerInput;",
         ordinal = 0,
         shift = Shift.AFTER
      )},
      cancellable = true
   )
   public void injectInputEvent(CallbackInfo ci) {
      PlayerInput freecamBody = Freecam.heldBodyInput();
      if (freecamBody != null) {
         this.playerInput = freecamBody;
         this.movementVector = Freecam.heldBodyMovement();
         ci.cancel();
      } else {
         EventMoveInput event = new EventMoveInput(
            this.playerInput,
            this.abobaGetMovementMultiplier(this.playerInput.forward(), this.playerInput.backward()),
            this.abobaGetMovementMultiplier(this.playerInput.left(), this.playerInput.right())
         );
         event.hook();
         if (AutoTotem.isEquipping() || AutoInvTotem.isEquipping()) {
            this.movementVector = new Vec2f(0.0F, 0.0F);
            this.playerInput = new PlayerInput(false, false, false, false, false, false, false);
            ci.cancel();
         } else if (!event.isCancelled()) {
            float forward = event.getForward();
            float strafe = event.getStrafe();
            this.movementVector = new Vec2f(strafe, forward).normalize();
            this.playerInput = new PlayerInput(
               forward > 0.0F,
               forward < 0.0F,
               strafe > 0.0F,
               strafe < 0.0F,
               this.settings.jumpKey.isPressed(),
               this.settings.sneakKey.isPressed(),
               this.settings.sprintKey.isPressed()
            );
            ci.cancel();
         }
      }
   }
}
