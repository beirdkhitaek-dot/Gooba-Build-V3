package ru.avdeeeeeva.utils.math;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public final class SmoothLook {
   private static final float SETTLE = 0.001F;
   public float yaw;
   public float pitch;
   private long lastFrame;

   public void reset(float yaw, float pitch) {
      this.yaw = yaw;
      this.pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
      this.lastFrame = 0L;
   }

   private float frameDt() {
      long now = System.nanoTime();
      float dt = this.lastFrame == 0L ? 0.0F : (float)(now - this.lastFrame) / 1.0E9F;
      this.lastFrame = now;
      return Math.max(0.0F, dt);
   }

   public void step(float wantYaw, float wantPitch, float tau) {
      float dt = this.frameDt();
      wantPitch = MathHelper.clamp(wantPitch, -90.0F, 90.0F);
      if (tau <= 1.0E-4F) {
         this.yaw = wantYaw;
         this.pitch = wantPitch;
      } else {
         if (Math.abs(wantYaw - this.yaw) > 720.0F) {
            this.yaw = wantYaw - MathHelper.wrapDegrees(wantYaw - this.yaw);
         }

         float a = 1.0F - (float)Math.exp(-dt / tau);
         this.yaw = follow(this.yaw, wantYaw, a);
         this.pitch = MathHelper.clamp(follow(this.pitch, wantPitch, a), -90.0F, 90.0F);
      }
   }

   private static float follow(float current, float target, float a) {
      float next = current + (target - current) * a;
      return Math.abs(target - next) < 0.001F ? target : next;
   }

   public float remaining(float wantYaw, float wantPitch) {
      return Math.abs(MathHelper.wrapDegrees(wantYaw - this.yaw)) + Math.abs(wantPitch - this.pitch);
   }
}
