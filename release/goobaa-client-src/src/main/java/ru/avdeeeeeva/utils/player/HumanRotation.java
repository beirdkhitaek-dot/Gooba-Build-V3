package ru.avdeeeeeva.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class HumanRotation implements IMinecraft {
   private boolean active;
   private float yaw;
   private float pitch;
   private double speed = 5.0;
   private double velYaw;
   private double velPitch;
   private double carryYaw;
   private double carryPitch;
   private long lastFrame;
   private float clock;

   public void target(float yaw, float pitch, double speed) {
      this.yaw = yaw;
      this.pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
      this.speed = speed;
      this.active = true;
   }

   public void stop() {
      this.active = false;
      this.velYaw = this.velPitch = 0.0;
      this.carryYaw = this.carryPitch = 0.0;
      this.lastFrame = 0L;
   }

   public boolean isActive() {
      return this.active;
   }

   public double error() {
      return mc.player == null
         ? 0.0
         : Math.hypot(MathHelper.wrapDegrees(this.yaw - mc.player.getYaw()), this.pitch - mc.player.getPitch());
   }

   public void update() {
      long now = System.nanoTime();
      double dt = this.lastFrame == 0L ? 0.0 : Math.min(0.05, (now - this.lastFrame) / 1.0E9);
      this.lastFrame = now;
      if (this.active && mc.player != null && !(dt <= 0.0)) {
         double errYaw = MathHelper.wrapDegrees(this.yaw - mc.player.getYaw());
         double errPitch = this.pitch - mc.player.getPitch();
         this.clock += (float)dt;
         double wobble = 1.0 + 0.07 * Math.sin(this.clock * 6.1) + 0.04 * Math.sin(this.clock * 13.3 + 0.7);
         double wantYaw = errYaw * this.speed * 2.2 * wobble;
         double wantPitch = errPitch * this.speed * 2.2 * wobble;
         double maxSpeed = 70.0 * this.speed;
         double length = Math.hypot(wantYaw, wantPitch);
         if (length > maxSpeed) {
            wantYaw *= maxSpeed / length;
            wantPitch *= maxSpeed / length;
         }

         double accel = 1.0 - Math.exp(-dt * (6.0 + this.speed * 2.0));
         this.velYaw = this.velYaw + (wantYaw - this.velYaw) * accel;
         this.velPitch = this.velPitch + (wantPitch - this.velPitch) * accel;
         double stepYaw = this.velYaw * dt + this.carryYaw;
         double stepPitch = this.velPitch * dt + this.carryPitch;
         double sens = (Double)mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
         double unit = sens * sens * sens * 8.0 * 0.15;
         long stepsYaw = Math.round(stepYaw / unit);
         long stepsPitch = Math.round(stepPitch / unit);
         this.carryYaw = stepYaw - stepsYaw * unit;
         this.carryPitch = stepPitch - stepsPitch * unit;
         if (stepsYaw != 0L || stepsPitch != 0L) {
            mc.player.changeLookDirection(stepsYaw * unit / 0.15, stepsPitch * unit / 0.15);
         }
      }
   }
}
