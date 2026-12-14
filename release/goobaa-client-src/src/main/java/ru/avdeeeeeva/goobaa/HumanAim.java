package ru.avdeeeeeva.goobaa;

import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.ClientPlayerEntity;

public final class HumanAim {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   public static final HumanAim.Look CAMERA = new HumanAim.Look() {
      @Override
      public float yaw() {
         return MinecraftClient.getInstance().player.getYaw();
      }

      @Override
      public float pitch() {
         return MinecraftClient.getInstance().player.getPitch();
      }

      @Override
      public void turnSteps(long px, long py, double g) {
         MinecraftClient.getInstance().player.changeLookDirection(px * g, py * g);
      }
   };
   public HumanAim.Look look = CAMERA;
   private final Random rnd = new Random();
   private boolean moving;
   private double sYaw;
   private double sPitch;
   private double eYaw;
   private double ePitch;
   private double bend;
   private double t;
   private double dur;
   private double overYaw;
   private double overPitch;
   private double tremX;
   private double tremY;
   private double carryX;
   private double carryY;
   public double humanize = 0.6;
   public double speed = 1.0;
   public double minDuration = 0.0;
   private double goalYaw;
   private double goalPitch;
   private final double[] cy = new double[6];
   private final double[] cp = new double[6];

   public boolean isMoving() {
      return this.moving;
   }

   public void stop() {
      this.moving = false;
      this.overYaw = this.overPitch = 0.0;
   }

   public void aim(float yaw, float pitch) {
      this.aim(yaw, pitch, false);
   }

   public void aim(float yaw, float pitch, boolean absolute) {
      ClientPlayerEntity p = this.mc.player;
      if (p != null) {
         double cy = this.look.yaw();
         double cp = this.look.pitch();
         double ty = absolute ? yaw : cy + MathHelper.wrapDegrees(yaw - (float)cy);
         double tp = MathHelper.clamp(pitch, -90.0F, 90.0F);
         if (this.moving) {
            double endY = absolute ? this.goalYaw : cy + MathHelper.wrapDegrees((float)(this.goalYaw - cy));
            if (Math.hypot(ty - endY, tp - this.goalPitch) < 0.15) {
               return;
            }
         } else if (Math.hypot(ty - cy, tp - cp) < 0.2) {
            return;
         }

         this.plan(cy, cp, ty, tp);
      }
   }

   private void plan(double y0, double p0, double ty, double tp) {
      this.goalYaw = ty;
      this.goalPitch = tp;
      double vy = 0.0;
      double vp = 0.0;
      double ay = 0.0;
      double ap = 0.0;
      if (this.moving) {
         double tt = Math.max(0.0, Math.min(this.t, this.dur));
         vy = d1(this.cy, tt);
         vp = d1(this.cp, tt);
         ay = d2(this.cy, tt);
         ap = d2(this.cp, tt);
      }

      double dist = Math.hypot(ty - y0, tp - p0);
      double d = 0.045 + 0.03 * (Math.log(1.0 + dist / 1.5) / Math.log(2.0));
      d *= 1.0 + this.humanize * (this.rnd.nextGaussian() * 0.1);
      this.dur = Math.max(Math.max(0.04, d / Math.max(0.3, this.speed)), this.minDuration);
      this.overYaw = this.overPitch = 0.0;
      if (dist > 60.0 && this.humanize > 0.0 && !this.moving) {
         double k = this.humanize * (0.012 + this.rnd.nextDouble() * 0.02);
         this.overYaw = (ty - y0) * k;
         this.overPitch = (tp - p0) * k * 0.5;
         ty += this.overYaw;
         tp += this.overPitch;
         tp = Math.max(-90.0, Math.min(90.0, tp));
      }

      quintic(this.cy, y0, vy, ay, ty, this.dur);
      quintic(this.cp, p0, vp, ap, tp, this.dur);
      this.eYaw = ty;
      this.ePitch = tp;
      this.t = 0.0;
      this.moving = true;
   }

   private static void quintic(double[] c, double x0, double v0, double a0, double x1, double T) {
      double dx = x1 - x0;
      double T2 = T * T;
      double T3 = T2 * T;
      double T4 = T3 * T;
      double T5 = T4 * T;
      c[0] = x0;
      c[1] = v0;
      c[2] = a0 / 2.0;
      c[3] = (20.0 * dx - 12.0 * v0 * T - 3.0 * a0 * T2) / (2.0 * T3);
      c[4] = (-30.0 * dx + 16.0 * v0 * T + 3.0 * a0 * T2) / (2.0 * T4);
      c[5] = (12.0 * dx - 6.0 * v0 * T - a0 * T2) / (2.0 * T5);
   }

   private static double d0(double[] c, double t) {
      return c[0] + t * (c[1] + t * (c[2] + t * (c[3] + t * (c[4] + t * c[5]))));
   }

   private static double d1(double[] c, double t) {
      return c[1] + t * (2.0 * c[2] + t * (3.0 * c[3] + t * (4.0 * c[4] + t * 5.0 * c[5])));
   }

   private static double d2(double[] c, double t) {
      return 2.0 * c[2] + t * (6.0 * c[3] + t * (12.0 * c[4] + t * 20.0 * c[5]));
   }

   public void update(float dt) {
      ClientPlayerEntity p = this.mc.player;
      if (p != null && !(dt <= 0.0F) && this.moving) {
         if (this.t < 0.0) {
            this.t += dt;
         } else {
            this.t += dt;
            double tt = Math.min(this.t, this.dur);
            double wantY = d0(this.cy, tt);
            double wantP = d0(this.cp, tt);
            this.stepTremor(dt);
            double env = Math.sin(Math.PI * MathHelper.clamp(tt / this.dur, 0.0, 1.0));
            wantY += this.tremX * env;
            wantP += this.tremY * env;
            if (this.t >= this.dur) {
               this.moving = false;
               if (this.overYaw != 0.0 || this.overPitch != 0.0) {
                  double ty = this.eYaw - this.overYaw;
                  double tp = this.ePitch - this.overPitch;
                  this.overYaw = this.overPitch = 0.0;
                  quintic(this.cy, this.eYaw, 0.0, 0.0, ty, 0.07);
                  quintic(this.cp, this.ePitch, 0.0, 0.0, tp, 0.07);
                  this.goalYaw = ty;
                  this.goalPitch = tp;
                  this.eYaw = ty;
                  this.ePitch = tp;
                  this.dur = 0.07;
                  this.t = -0.02 - this.rnd.nextDouble() * 0.03 * this.humanize;
                  this.moving = true;
               }
            }

            double cy0 = this.look.yaw();
            double cp0 = this.look.pitch();
            this.turn(p, wantY - cy0, wantP - cp0);
         }
      }
   }

   private void stepTremor(double dt) {
      double a = Math.exp(-dt / 0.12);
      double sigma = 0.05 * this.humanize;
      double kick = sigma * Math.sqrt(1.0 - a * a);
      this.tremX = this.tremX * a + kick * this.rnd.nextGaussian();
      this.tremY = this.tremY * a + kick * 0.6 * this.rnd.nextGaussian();
   }

   private void turn(ClientPlayerEntity p, double degYaw, double degPitch) {
      double s = (Double)this.mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
      double g = s * s * s * 8.0;
      double stepDeg = g * 0.15;
      this.carryX += degYaw / stepDeg;
      this.carryY += degPitch / stepDeg;
      long px = Math.round(this.carryX);
      long py = Math.round(this.carryY);
      this.carryX -= px;
      this.carryY -= py;
      if (px != 0L || py != 0L) {
         this.look.turnSteps(px, py, g);
      }
   }

   public void nudge(float yaw, float pitch) {
      ClientPlayerEntity p = this.mc.player;
      if (p != null) {
         this.moving = false;
         this.overYaw = this.overPitch = 0.0;
         double dy = MathHelper.wrapDegrees(yaw - this.look.yaw());
         double dp = pitch - this.look.pitch();
         this.turn(p, dy, dp);
      }
   }

   public interface Look {
      float yaw();

      float pitch();

      void turnSteps(long var1, long var3, double var5);
   }

   public static final class Virtual implements HumanAim.Look {
      public float yaw;
      public float pitch;

      @Override
      public float yaw() {
         return this.yaw;
      }

      @Override
      public float pitch() {
         return this.pitch;
      }

      @Override
      public void turnSteps(long px, long py, double g) {
         this.yaw += (float)(px * g * 0.15);
         this.pitch = MathHelper.clamp(this.pitch + (float)(py * g * 0.15), -90.0F, 90.0F);
      }
   }
}
