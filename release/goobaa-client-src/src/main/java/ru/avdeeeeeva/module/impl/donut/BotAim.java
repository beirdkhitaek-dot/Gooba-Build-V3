package ru.avdeeeeeva.module.impl.donut;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
final class BotAim {
   private static final MinecraftClient mc = MinecraftClient.getInstance();
   private static final float TURN_OVER = 12.0F;
   private final Random random = new Random();
   private float targetYaw;
   private float targetPitch;
   private float turnFromYaw;
   private float turnFromPitch;
   private float turnLength;
   private float turnGoalYaw;
   private float turnGoalPitch;
   private float turnSkew = 1.0F;
   private float lastSpan = -9.0F;
   private int turnPause;
   private int turnTick;
   private boolean turning;
   private float viewFromYaw;
   private float viewFromPitch;
   private float viewToYaw;
   private float viewToPitch;
   private long viewStart;
   private boolean viewMoving;

   private static float mouseCount() {
      float speed = ((Double)mc.options.getMouseSensitivity().getValue()).floatValue() * 0.6F + 0.2F;
      return speed * speed * speed * 8.0F * 0.15F;
   }

   boolean at(Vec3d point) {
      Vec3d to = point.subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
      return this.look(yaw, pitch);
   }

   boolean look(float yaw, float pitch) {
      this.targetYaw = yaw;
      this.targetPitch = pitch;
      float dy = MathHelper.wrapDegrees(yaw - mc.player.getYaw());
      float dp = pitch - mc.player.getPitch();
      if (this.turning && Math.abs(MathHelper.wrapDegrees(yaw - this.turnGoalYaw)) + Math.abs(pitch - this.turnGoalPitch) > 6.0F) {
         this.turning = false;
      }

      if (!this.turning && Math.max(Math.abs(dy), Math.abs(dp)) > 12.0F) {
         this.startTurn(Math.max(Math.abs(dy), Math.abs(dp)));
      }

      if (this.turning) {
         this.stepTurn();
         return false;
      } else {
         this.move(mc.player.getYaw() + dy * 0.38F, mc.player.getPitch() + dp * 0.38F);
         return Math.abs(dy) < 1.6F && Math.abs(dp) < 1.6F;
      }
   }

   private void startTurn(float angle) {
      float span;
      do {
         span = 4.0F + this.random.nextFloat() * 8.0F;
      } while (Math.abs(span - this.lastSpan) < 1.0F);

      this.lastSpan = span;
      this.settle();
      this.turnFromYaw = mc.player.getYaw();
      this.turnFromPitch = mc.player.getPitch();
      this.turnGoalYaw = this.targetYaw;
      this.turnGoalPitch = this.targetPitch;
      this.turnLength = Math.max(angle / 90.0F * span + 4.0F, angle / 11.0F);
      this.turnSkew = 0.8F + this.random.nextFloat() * 0.45F;
      this.turnPause = this.random.nextInt(3);
      this.turnTick = 0;
      this.turning = true;
   }

   private void stepTurn() {
      this.turnTick++;
      if (this.turnTick > this.turnPause) {
         float t = Math.min(1.0F, (this.turnTick - this.turnPause) / this.turnLength);
         float s = (float)Math.pow(t, this.turnSkew);
         float eased = s * s * s * (s * (6.0F * s - 15.0F) + 10.0F);
         float byYaw = MathHelper.wrapDegrees(this.targetYaw - this.turnFromYaw);
         this.move(this.turnFromYaw + byYaw * eased, this.turnFromPitch + (this.targetPitch - this.turnFromPitch) * eased);
         if (t >= 1.0F) {
            this.turning = false;
         }
      }
   }

   private void move(float yaw, float pitch) {
      this.settle();
      float count = mouseCount();
      float dy = Math.round(MathHelper.wrapDegrees(yaw - mc.player.getYaw()) / count) * count;
      float dp = Math.round((MathHelper.clamp(pitch, -90.0F, 90.0F) - mc.player.getPitch()) / count) * count;
      this.viewFromYaw = mc.player.getYaw();
      this.viewFromPitch = mc.player.getPitch();
      this.viewToYaw = this.viewFromYaw + dy;
      this.viewToPitch = MathHelper.clamp(this.viewFromPitch + dp, -90.0F, 90.0F);
      this.viewStart = System.nanoTime();
      this.viewMoving = true;
   }

   void settle() {
      if (this.viewMoving && mc.player != null) {
         this.viewMoving = false;
         mc.player.setYaw(this.viewToYaw);
         mc.player.setPitch(this.viewToPitch);
      }
   }

   void stop() {
      this.settle();
      this.turning = false;
   }

   void frame() {
      if (this.viewMoving && mc.player != null) {
         float t = Math.min(1.0F, (float)(System.nanoTime() - this.viewStart) / 5.0E7F);
         if (t >= 1.0F) {
            this.settle();
         } else {
            float count = mouseCount();
            mc.player.setYaw(this.viewFromYaw + Math.round((this.viewToYaw - this.viewFromYaw) * t / count) * count);
            mc.player.setPitch(this.viewFromPitch + Math.round((this.viewToPitch - this.viewFromPitch) * t / count) * count);
         }
      }
   }
}
