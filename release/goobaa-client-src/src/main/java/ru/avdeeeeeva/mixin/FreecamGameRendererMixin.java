package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.combat.AimAssist;
import ru.avdeeeeeva.module.impl.misc.CustomFOV;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.render.BlockOutlines;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public class FreecamGameRendererMixin {
   @Inject(
      method = {"bobView", "tiltViewWhenHurt"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void freecamStableView(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
      Freecam freecam = Freecam.get();
      if (freecam != null && freecam.isActive()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"getFov"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void freecamStableFov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
      Freecam freecam = Freecam.get();
      if (freecam != null && freecam.isActive() && changingFov) {
         CustomFOV customFov = CustomFOV.get();
         float fov = customFov != null && customFov.isEnabled()
            ? customFov.fov.getValue()
            : ((Integer)MinecraftClient.getInstance().options.getFov().getValue()).floatValue();
         cir.setReturnValue(fov);
      }
   }

   @Inject(
      method = {"shouldRenderBlockOutline"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void hideFreecamBlockOutline(CallbackInfoReturnable<Boolean> cir) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam f = Client.get().moduleManager().get(Freecam.class);
         if (f != null && f.isActive()) {
            BlockOutlines bo = BlockOutlines.get();
            if (bo == null || !bo.isEnabled() || !bo.freecamTarget.getValue()) {
               cir.setReturnValue(false);
            }
         }
      }
   }

   @Inject(
      method = {"updateCrosshairTarget"},
      at = {@At("TAIL")},
      require = 0
   )
   private void aimAssistThroughWalls(float tickProgress, CallbackInfo ci) {
      AimAssist aim = AimAssist.get();
      if (aim != null) {
         aim.applyThroughWalls();
      }
   }

   @Inject(
      method = {"renderHand"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void freecamHands(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam f = Client.get().moduleManager().get(Freecam.class);
         if (f != null && !f.renderHands()) {
            ci.cancel();
         }
      }
   }

   @Redirect(
      method = {"renderHand"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"
      ),
      require = 0
   )
   private boolean freecamRenderHandInFirstPerson(Perspective perspective) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam f = Client.get().moduleManager().get(Freecam.class);
         return f != null && f.isActive() ? f.renderHands() : perspective.isFirstPerson();
      } else {
         return perspective.isFirstPerson();
      }
   }

   @ModifyArgs(
      method = {"bobView"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"
      ),
      require = 0
   )
   private void scaleBobTranslation(Args args) {
      args.set(0, (Float)args.get(0) * 0.25F);
      args.set(1, (Float)args.get(1) * 0.25F);
      args.set(2, (Float)args.get(2) * 0.25F);
   }

   @ModifyArg(
      method = {"bobView"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V"
      ),
      require = 0
   )
   private Quaternionfc scaleBobRotation(Quaternionfc q) {
      return new Quaternionf().slerp(q, 0.25F);
   }
}
