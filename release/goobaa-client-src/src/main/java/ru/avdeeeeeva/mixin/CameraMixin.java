package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.BlockPos.Mutable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.CameraPositionEvent;
import ru.avdeeeeeva.manager.event_impl.EventRotation;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.player.FreeLook;
import ru.avdeeeeeva.module.impl.render.NoRender;

@Environment(EnvType.CLIENT)
@Mixin({Camera.class})
public abstract class CameraMixin {
   @Unique
   private EventRotation goobaa$rotationEvent;
   @Unique
   private float goobaa$originalYaw;
   @Unique
   private float goobaa$originalPitch;
   @Unique
   private boolean goobaa$inverseView;
   @Shadow
   private Vec3d pos;
   @Shadow
   @Final
   private Mutable blockPos;
   @Shadow
   private boolean thirdPerson;
   @Unique
   private boolean goobaa$inClip;

   @Inject(
      method = {"update"},
      at = {@At("HEAD")}
   )
   private void onUpdateHead(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      this.goobaa$inverseView = thirdPerson && inverseView;
      if (focusedEntity != null) {
         this.goobaa$originalYaw = focusedEntity.getYaw(tickProgress);
         this.goobaa$originalPitch = focusedEntity.getPitch(tickProgress);
         this.goobaa$rotationEvent = new EventRotation(this.goobaa$originalYaw, this.goobaa$originalPitch, tickProgress);
         this.goobaa$rotationEvent.hook();
      } else {
         this.goobaa$rotationEvent = null;
      }
   }

   @Inject(
      method = {"update"},
      at = {@At("TAIL")}
   )
   private void onUpdateTail(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      FreeLook freeLook = FreeLook.getInstance();
      if (freeLook != null && freeLook.takeHandOverFrame()) {
         Freecam freecam = Freecam.get();
         if (freecam == null || !freecam.isActive()) {
            this.thirdPerson = false;
         }
      }
   }

   @Inject(
      method = {"clipToSpace"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void onClipToSpace(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
      if (!this.goobaa$inClip && Client.get() != null && Client.get().moduleManager() != null) {
         FreeLook freeLook = FreeLook.getInstance();
         boolean looking = freeLook != null && freeLook.zoomActive();
         float distance = looking ? desiredCameraDistance * freeLook.cameraZoom() : desiredCameraDistance;
         NoRender noRender = NoRender.getInstance();
         if (noRender != null && noRender.isEnabled() && noRender.noCameraClip.getValue()) {
            cir.setReturnValue(distance);
         } else if (looking && freeLook.isLooking() && freeLook.cameraClip.getValue()) {
            cir.setReturnValue(distance);
         } else if (distance != desiredCameraDistance) {
            this.goobaa$inClip = true;

            try {
               cir.setReturnValue(this.clipToSpace(distance));
            } finally {
               this.goobaa$inClip = false;
            }
         }
      }
   }

   @Shadow
   private float clipToSpace(float desiredCameraDistance) {
      throw new AssertionError();
   }

   @Shadow
   public abstract void setRotation(float var1, float var2);

   @Redirect(
      method = {"update"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"
      )
   )
   private void redirectSetRotation(Camera instance, float yaw, float pitch) {
      if (this.goobaa$rotationEvent != null
         && (this.goobaa$rotationEvent.getYaw() != this.goobaa$originalYaw || this.goobaa$rotationEvent.getPitch() != this.goobaa$originalPitch)) {
         if (this.goobaa$inverseView) {
            this.setRotation(this.goobaa$rotationEvent.getYaw() + 180.0F, -this.goobaa$rotationEvent.getPitch());
         } else {
            this.setRotation(this.goobaa$rotationEvent.getYaw(), this.goobaa$rotationEvent.getPitch());
         }
      } else {
         this.setRotation(yaw, pitch);
      }
   }

   @Inject(
      method = {"setPos(Lnet/minecraft/util/math/Vec3d;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void posHook(Vec3d pos, CallbackInfo ci) {
      CameraPositionEvent event = new CameraPositionEvent(pos);
      event.hook();
      this.pos = pos = event.getPos();
      this.blockPos.set(pos.x, pos.y, pos.z);
      ci.cancel();
   }
}
