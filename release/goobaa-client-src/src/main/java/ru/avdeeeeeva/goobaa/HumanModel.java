package ru.avdeeeeeva.goobaa;

import java.util.ArrayDeque;
import java.util.Random;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;

public final class HumanModel {
   private HumanModel() {
   }

   public static double now() {
      return System.nanoTime() * 1.0E-9;
   }

   public static double logNormal(Random r, double median, double sigma) {
      return median * Math.exp(sigma * r.nextGaussian());
   }

   public static final class Attention {
      private final HumanModel.Ou slow = new HumanModel.Ou();
      private final HumanModel.Ou wave = new HumanModel.Ou();
      public double quality = 1.0;
      private double nextLapse = -1.0;
      private double lapseUntil;
      private double lapseStart;
      public double lapseYaw;
      public double lapsePitch;
      private double blend;

      public void reset() {
         this.nextLapse = -1.0;
         this.lapseUntil = 0.0;
         this.blend = 0.0;
      }

      public void update(Random r, double now, double dt, double strength, double lapsesPerMinute, boolean inFight) {
         dt = Math.min(dt, 0.2);
         double q = 1.0 + strength * (0.07 * this.slow.step(r, dt, 180.0, 1.0) + 0.04 * this.wave.step(r, dt, 30.0, 1.0));
         this.quality = MathHelper.clamp(q, 0.82, 1.1);
         if (inFight && !(lapsesPerMinute <= 0.0)) {
            if (this.nextLapse < 0.0) {
               this.nextLapse = now + HumanModel.logNormal(r, 60.0 / lapsesPerMinute, 0.6);
            }

            if (now >= this.nextLapse && now >= this.lapseUntil) {
               this.lapseStart = now;
               this.lapseUntil = now + MathHelper.clamp(HumanModel.logNormal(r, 0.28, 0.45), 0.12, 0.9);
               this.lapseYaw = (r.nextBoolean() ? 1 : -1) * (6.0 + r.nextDouble() * 16.0);
               this.lapsePitch = (r.nextBoolean() ? 1 : -1) * (2.0 + r.nextDouble() * 7.0);
               this.nextLapse = this.lapseUntil + HumanModel.logNormal(r, 60.0 / lapsesPerMinute, 0.6);
            }
         } else {
            this.nextLapse = -1.0;
         }
      }

      public boolean lapsing(double now) {
         return now < this.lapseUntil;
      }

      public double blend(double now, double dt) {
         double goal = this.lapsing(now) ? 1.0 : 0.0;
         this.blend = this.blend + (goal - this.blend) * Math.min(1.0, dt * 9.0);
         return this.blend;
      }
   }

   public static final class Fight {
      public double reaction;
      public double latency;
      public double tau;
      public double vmax;
      public double amax;
      public double leadFrac;
      public double wander;
      public double wanderTau;
      public double flickErr;
      public double clickMedian;
      public double clickSigma;
      public double reachReact;
      public double reachBias;
      public double mistake;

      public static HumanModel.Fight roll(Random r, double skill, double humanize, double reactionMs) {
         HumanModel.Fight f = new HumanModel.Fight();
         f.reaction = MathHelper.clamp(HumanModel.logNormal(r, reactionMs / 1000.0 * (1.3 - 0.45 * skill), 0.14 + 0.12 * humanize), 0.13, 1.0);
         f.latency = MathHelper.clamp(HumanModel.logNormal(r, 0.085 * (1.4 - 0.55 * skill), 0.18), 0.045, 0.22);
         f.tau = MathHelper.clamp(HumanModel.logNormal(r, 0.085 * (1.5 - 0.7 * skill), 0.15), 0.05, 0.28);
         f.vmax = Math.min(900.0, 700.0 * (0.5 + 0.7 * skill) * HumanModel.logNormal(r, 1.0, 0.1));
         f.amax = Math.min(7500.0, 6000.0 * (0.6 + 0.6 * skill) * HumanModel.logNormal(r, 1.0, 0.1));
         f.leadFrac = MathHelper.clamp(0.5 + 0.4 * skill + r.nextGaussian() * 0.1 * (0.4 + humanize), 0.3, 0.97);
         f.wander = Math.max(0.1, (0.1 + 0.35 * humanize) * (1.3 - 0.6 * skill) * HumanModel.logNormal(r, 1.0, 0.2));
         f.wanderTau = 0.9 + r.nextDouble() * 1.4;
         f.flickErr = Math.max(0.012, (0.02 + 0.05 * (1.0 - skill)) * (0.5 + humanize) * HumanModel.logNormal(r, 1.0, 0.25));
         f.clickMedian = 0.025 * (1.5 - 0.7 * skill);
         f.clickSigma = 0.9;
         f.reachReact = Math.max(0.03, HumanModel.logNormal(r, 0.075 * (1.4 - 0.5 * skill), 0.3));
         f.reachBias = r.nextGaussian() * 0.03 * (0.3 + humanize);
         f.mistake = Math.max(0.01, 0.06 * (1.2 - skill) * (0.4 + humanize));
         return f;
      }
   }

   public static final class Ou {
      public double x;

      public double step(Random r, double dt, double tau, double sigma) {
         double a = Math.exp(-dt / tau);
         this.x = this.x * a + sigma * Math.sqrt(1.0 - a * a) * r.nextGaussian();
         return this.x;
      }
   }

   public static final class Pursuit {
      public double yaw;
      public double pitch;
      public double vy;
      public double vp;

      public void reset(double y, double p) {
         this.yaw = y;
         this.pitch = p;
         this.vy = this.vp = 0.0;
      }

      public void step(double goalYaw, double goalPitch, double dt, double tau, double vmax, double amax) {
         dt = Math.min(dt, 0.05);
         double ey = MathHelper.wrapDegrees((float)(goalYaw - this.yaw));
         double ep = goalPitch - this.pitch;
         double tvy = ey / tau;
         double tvp = ep / tau;
         double sp = Math.hypot(tvy, tvp);
         if (sp > vmax) {
            tvy *= vmax / sp;
            tvp *= vmax / sp;
         }

         double dvy = tvy - this.vy;
         double dvp = tvp - this.vp;
         double dm = Math.hypot(dvy, dvp);
         double lim = amax * dt;
         if (dm > lim) {
            dvy *= lim / dm;
            dvp *= lim / dm;
         }

         this.vy += dvy;
         this.vp += dvp;
         this.yaw = this.yaw + this.vy * dt;
         this.pitch = MathHelper.clamp(this.pitch + this.vp * dt, -90.0, 90.0);
      }

      public double error(double goalYaw, double goalPitch) {
         return Math.hypot(MathHelper.wrapDegrees((float)(goalYaw - this.yaw)), goalPitch - this.pitch);
      }
   }

   public static final class Track {
      private final ArrayDeque<double[]> h = new ArrayDeque<>();

      public void clear() {
         this.h.clear();
      }

      public boolean isEmpty() {
         return this.h.isEmpty();
      }

      public void record(double t, Vec3d p) {
         if (this.h.isEmpty() || !(t - this.h.peekLast()[0] < 0.01)) {
            this.h.addLast(new double[]{t, p.x, p.y, p.z});

            while (this.h.size() > 2 && ((double[])this.h.peekFirst())[0] < t - 1.2) {
               this.h.removeFirst();
            }
         }
      }

      public Vec3d at(double t) {
         double[] prev = null;

         for (double[] s : this.h) {
            if (s[0] >= t) {
               if (prev == null) {
                  return new Vec3d(s[1], s[2], s[3]);
               }

               double k = (t - prev[0]) / Math.max(1.0E-6, s[0] - prev[0]);
               return new Vec3d(prev[1] + (s[1] - prev[1]) * k, prev[2] + (s[2] - prev[2]) * k, prev[3] + (s[3] - prev[3]) * k);
            }

            prev = s;
         }

         return prev == null ? Vec3d.ZERO : new Vec3d(prev[1], prev[2], prev[3]);
      }

      public Vec3d velocity(double t, double span) {
         return this.h.size() < 2 ? Vec3d.ZERO : this.at(t).subtract(this.at(t - span)).multiply(1.0 / span);
      }
   }
}
