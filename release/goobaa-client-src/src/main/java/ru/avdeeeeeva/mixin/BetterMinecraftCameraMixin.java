package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.option.Perspective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.render.BetterMinecraft;

@Environment(EnvType.CLIENT)
@Mixin({Camera.class})
public abstract class BetterMinecraftCameraMixin {
   @Shadow
   private Vec3d pos;
   @Shadow
   private float yaw;
   @Shadow
   private float pitch;
   @Shadow
   private boolean thirdPerson;
   @Unique
   private double client$smoothX;
   @Unique
   private double client$smoothY;
   @Unique
   private double client$smoothZ;
   @Unique
   private float client$smoothYaw;
   @Unique
   private float client$smoothPitch;
   @Unique
   private double client$startOffsetX;
   @Unique
   private double client$startOffsetY;
   @Unique
   private double client$startOffsetZ;
   @Unique
   private float client$startOffsetYaw;
   @Unique
   private float client$startOffsetPitch;
   @Unique
   private boolean client$isTransitioning;
   @Unique
   private boolean client$cameraInitialized;
   @Unique
   private float client$transitionProgress;
   @Unique
   private float client$currentDuration = 0.4F;
   @Unique
   private Perspective client$lastPerspective;
   @Unique
   private long client$lastTimeMs = System.currentTimeMillis();

   @Shadow
   protected abstract void setPos(double var1, double var3, double var5);

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @Inject(
      method = {"update"},
      at = {@At("TAIL")},
      require = 0
   )
   private void client$smoothCamera(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null) {
         long now = System.currentTimeMillis();
         float deltaTime = Math.min(0.1F, Math.max(0.001F, (float)(now - this.client$lastTimeMs) / 1000.0F));
         this.client$lastTimeMs = now;
         BetterMinecraft mod = BetterMinecraft.getInstance();
         Freecam freecam = Freecam.get();
         if (freecam != null && freecam.isActive()) {
            this.client$isTransitioning = false;
            this.client$cameraInitialized = false;
         } else {
            double targetX = this.pos.x;
            double targetY = this.pos.y;
            double targetZ = this.pos.z;
            float targetYaw = this.yaw;
            float targetPitch = this.pitch;
            if (mod != null && mod.isEnabled() && mod.modes.getValue("Camera")) {
               Perspective currentType = mc.options.getPerspective();
               if (!this.client$cameraInitialized) {
                  this.client$smoothX = targetX;
                  this.client$smoothY = targetY;
                  this.client$smoothZ = targetZ;
                  this.client$smoothYaw = targetYaw;
                  this.client$smoothPitch = targetPitch;
                  this.client$cameraInitialized = true;
               }

               if (this.client$lastPerspective != null && currentType != this.client$lastPerspective && !this.client$isTransitioning) {
                  this.client$startOffsetX = this.client$smoothX - targetX;
                  this.client$startOffsetY = this.client$smoothY - targetY;
                  this.client$startOffsetZ = this.client$smoothZ - targetZ;
                  this.client$startOffsetYaw = MathHelper.wrapDegrees(this.client$smoothYaw - targetYaw);
                  this.client$startOffsetPitch = this.client$smoothPitch - targetPitch;
                  this.client$isTransitioning = true;
                  this.client$transitionProgress = 0.0F;
                  this.client$currentDuration = MathHelper.clamp(0.4F - mod.animSpeed.getValue() / 1000.0F * 0.3F, 0.15F, 0.5F);
               }

               this.client$lastPerspective = currentType;
               boolean isKinematicInF5 = this.thirdPerson && mod.kinematicCamera.getValue();
               if (this.client$isTransitioning) {
                  this.client$transitionProgress = this.client$transitionProgress + deltaTime / this.client$currentDuration;
                  if (this.client$transitionProgress >= 1.0F) {
                     this.client$transitionProgress = 1.0F;
                     this.client$isTransitioning = false;
                  }

                  float t = this.client$transitionProgress;
                  float ease = t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
                  float remaining = 1.0F - ease;
                  this.client$smoothX = targetX + this.client$startOffsetX * remaining;
                  this.client$smoothY = targetY + this.client$startOffsetY * remaining;
                  this.client$smoothZ = targetZ + this.client$startOffsetZ * remaining;
                  this.client$smoothYaw = targetYaw + this.client$startOffsetYaw * remaining;
                  this.client$smoothPitch = targetPitch + this.client$startOffsetPitch * remaining;
                  this.setPos(this.client$smoothX, this.client$smoothY, this.client$smoothZ);
                  this.setRotation(this.client$smoothYaw, this.client$smoothPitch);
               } else if (isKinematicInF5) {
                  float factor = 1.0F - (float)Math.exp(-6.0F * deltaTime);
                  factor = MathHelper.clamp(factor, 0.001F, 1.0F);
                  this.client$smoothX = MathHelper.lerp(factor, this.client$smoothX, targetX);
                  this.client$smoothY = MathHelper.lerp(factor, this.client$smoothY, targetY);
                  this.client$smoothZ = MathHelper.lerp(factor, this.client$smoothZ, targetZ);
                  float yawDelta = MathHelper.wrapDegrees(targetYaw - this.client$smoothYaw);
                  this.client$smoothYaw = MathHelper.wrapDegrees(this.client$smoothYaw + yawDelta * factor);
                  this.client$smoothPitch = MathHelper.lerp(factor, this.client$smoothPitch, targetPitch);
                  this.setPos(this.client$smoothX, this.client$smoothY, this.client$smoothZ);
                  this.setRotation(this.client$smoothYaw, this.client$smoothPitch);
               } else {
                  this.client$smoothX = targetX;
                  this.client$smoothY = targetY;
                  this.client$smoothZ = targetZ;
                  this.client$smoothYaw = targetYaw;
                  this.client$smoothPitch = targetPitch;
               }
            } else {
               this.client$isTransitioning = false;
               this.client$cameraInitialized = false;
               this.client$lastPerspective = null;
            }
         }
      }
   }
}
