package ru.avdeeeeeva.module.impl.render;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
final class BodySilhouette {
   private static final double[][] PLAYER_PARTS = new double[][]{
      {-4.0, 0.0, 0.0, 12.0, -2.0, 2.0},
      {0.0, 4.0, 0.0, 12.0, -2.0, 2.0},
      {-4.0, 4.0, 12.0, 24.0, -2.0, 2.0},
      {-8.0, -4.0, 12.0, 24.0, -2.0, 2.0},
      {4.0, 8.0, 12.0, 24.0, -2.0, 2.0},
      {-4.0, 4.0, 24.0, 32.0, -4.0, 4.0}
   };
   private static final double PAD = 0.55;
   private static final double FRONT = 0.35;
   private Vec3d origin;
   private Vec3d right;
   private Vec3d up;
   private double cell;
   private double minU;
   private double minV;
   private int nx;
   private int ny;
   private double vFeet;
   private double vHead;
   private boolean[] inside;
   private float[] dist;
   private double[][][] hulls;
   private static final int BANDS = 160;
   private Vec3d normal;
   private Vec3d camera;

   static BodySilhouette of(LivingEntity entity, Vec3d camera, float tickDelta) {
      return of(
         entity.getLerpedPos(tickDelta),
         MathHelper.lerpAngleDegrees(tickDelta, entity.lastBodyYaw, entity.bodyYaw),
         MathHelper.lerpAngleDegrees(tickDelta, entity.lastHeadYaw, entity.headYaw),
         entity.getHeight(),
         entity.getWidth(),
         entity instanceof PlayerEntity,
         camera
      );
   }

   static BodySilhouette of(Vec3d feet, float bodyYaw, float headYaw, double height, double width, boolean player, Vec3d camera) {
      double px = height / 32.0;
      double w = width * 0.5 / px;
      double[][] parts = player ? PLAYER_PARTS : new double[][]{{-w, w, 0.0, 32.0, -w, w}};
      BodySilhouette s = new BodySilhouette();
      Vec3d center = feet.add(0.0, height * 0.5, 0.0);
      Vec3d toCam = camera.subtract(center);
      if (toCam.lengthSquared() < 1.0E-6) {
         return null;
      } else {
         double camDistance = toCam.length();
         toCam = toCam.normalize();
         Vec3d r = toCam.crossProduct(new Vec3d(0.0, 1.0, 0.0));
         s.right = r.lengthSquared() < 1.0E-6 ? new Vec3d(1.0, 0.0, 0.0) : r.normalize();
         s.up = s.right.crossProduct(toCam).normalize();
         double front = 0.35;

         for (int index = 0; index < parts.length; index++) {
            double[] part = parts[index];
            double rad = Math.toRadians(player && index == parts.length - 1 ? headYaw : bodyYaw);
            Vec3d ax = new Vec3d(-Math.cos(rad), 0.0, -Math.sin(rad));
            Vec3d az = new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));

            for (int i = 0; i < 8; i++) {
               Vec3d corner = feet.add(ax.multiply(((i & 1) == 0 ? part[0] : part[1]) * px))
                  .add(0.0, ((i & 2) == 0 ? part[2] : part[3]) * px, 0.0)
                  .add(az.multiply(((i & 4) == 0 ? part[4] : part[5]) * px));
               front = Math.max(front, corner.subtract(center).dotProduct(toCam) + 0.1);
            }
         }

         if (camDistance < front + 0.25) {
            return null;
         } else {
            s.origin = center.add(toCam.multiply(front));
            s.normal = toCam;
            s.camera = camera;
            s.vFeet = s.project(feet)[1];
            s.vHead = s.project(feet.add(0.0, height, 0.0))[1];
            double[][][] hulls = new double[parts.length][][];
            double lowU = Double.MAX_VALUE;
            double lowV = Double.MAX_VALUE;
            double highU = -Double.MAX_VALUE;
            double highV = -Double.MAX_VALUE;

            for (int index = 0; index < parts.length; index++) {
               double[] part = parts[index];
               double rad = Math.toRadians(player && index == parts.length - 1 ? headYaw : bodyYaw);
               double fx = -Math.sin(rad);
               double fz = Math.cos(rad);
               Vec3d ax = new Vec3d(-fz, 0.0, fx);
               Vec3d az = new Vec3d(fx, 0.0, fz);
               double[][] points = new double[8][];

               for (int i = 0; i < 8; i++) {
                  double x = ((i & 1) == 0 ? part[0] : part[1]) * px;
                  double y = ((i & 2) == 0 ? part[2] : part[3]) * px;
                  double z = ((i & 4) == 0 ? part[4] : part[5]) * px;
                  double[] uv = s.project(feet.add(ax.multiply(x)).add(0.0, y, 0.0).add(az.multiply(z)));
                  double u = uv[0];
                  double v = uv[1];
                  points[i] = new double[]{u, v};
                  lowU = Math.min(lowU, u);
                  lowV = Math.min(lowV, v);
                  highU = Math.max(highU, u);
                  highV = Math.max(highV, v);
               }

               hulls[index] = hull(points);
            }

            s.hulls = hulls;
            s.cell = Math.max(0.004, Math.abs(s.vHead - s.vFeet) / 72.0);
            s.minU = lowU - 0.55;
            s.minV = lowV - 0.55;
            s.nx = Math.min(180, (int)Math.ceil((highU - lowU + 1.1) / s.cell) + 1);
            s.ny = Math.min(220, (int)Math.ceil((highV - lowV + 1.1) / s.cell) + 1);
            s.inside = new boolean[s.nx * s.ny];

            for (int j = 0; j < s.ny; j++) {
               double v = s.minV + j * s.cell;

               for (int i = 0; i < s.nx; i++) {
                  double u = s.minU + i * s.cell;

                  for (double[][] h : hulls) {
                     if (contains(h, u, v)) {
                        s.inside[j * s.nx + i] = true;
                        break;
                     }
                  }
               }
            }

            s.distanceField();
            return s;
         }
      }
   }

   private void distanceField() {
      float big = 1000000.0F;
      float a = 1.0F;
      float b = (float)Math.sqrt(2.0);
      float c = (float)Math.sqrt(5.0);
      this.dist = new float[this.nx * this.ny];

      for (int k = 0; k < this.dist.length; k++) {
         this.dist[k] = this.inside[k] ? 0.0F : big;
      }

      int[][] forward = new int[][]{{-1, 0}, {-1, -1}, {0, -1}, {1, -1}, {-2, -1}, {-1, -2}, {1, -2}, {2, -1}};
      float[] weight = new float[]{a, b, a, b, c, c, c, c};

      for (int j = 0; j < this.ny; j++) {
         for (int i = 0; i < this.nx; i++) {
            this.relax(i, j, forward, weight, 1);
         }
      }

      for (int j = this.ny - 1; j >= 0; j--) {
         for (int i = this.nx - 1; i >= 0; i--) {
            this.relax(i, j, forward, weight, -1);
         }
      }
   }

   private void relax(int i, int j, int[][] offsets, float[] weight, int sign) {
      int k = j * this.nx + i;
      float best = this.dist[k];

      for (int n = 0; n < offsets.length; n++) {
         int x = i + offsets[n][0] * sign;
         int y = j + offsets[n][1] * sign;
         if (x >= 0 && y >= 0 && x < this.nx && y < this.ny) {
            float candidate = this.dist[y * this.nx + x] + weight[n];
            if (candidate < best) {
               best = candidate;
            }
         }
      }

      this.dist[k] = best;
   }

   private double[] project(Vec3d point) {
      Vec3d ray = point.subtract(this.camera);
      double along = ray.dotProduct(this.normal);
      double t = along < -1.0E-4 ? this.origin.subtract(this.camera).dotProduct(this.normal) / along : 1.0;
      Vec3d hit = this.camera.add(ray.multiply(t)).subtract(this.origin);
      return new double[]{hit.dotProduct(this.right), hit.dotProduct(this.up)};
   }

   private double heightAt(double v) {
      double span = this.vHead - this.vFeet;
      return Math.abs(span) < 1.0E-6 ? 0.0 : (v - this.vFeet) / span;
   }

   private Vec3d world(double u, double v) {
      return this.origin.add(this.right.multiply(u)).add(this.up.multiply(v));
   }

   void fill(BodySilhouette.Pen pen, int rgb, float alpha) {
      this.fill(pen, rgb, alpha, Double.MAX_VALUE);
   }

   void fill(BodySilhouette.Pen pen, int rgb, float alpha, double clipY) {
      if (!(alpha <= 0.01F)) {
         int c = pen.argb(rgb, alpha);
         this.bands((v0, v1, l0, r0, l1, r1) -> {
            if (clipY == Double.MAX_VALUE || !(this.heightAt((v0 + v1) * 0.5) > clipY)) {
               this.quad(pen, v0, v1, l0, r0, l1, r1, c);
            }
         });
      }
   }

   void fill(BodySilhouette.Pen pen, int rgb, DoubleUnaryOperator alphaAtY) {
      this.bands((v0, v1, l0, r0, l1, r1) -> {
         float alpha = (float)alphaAtY.applyAsDouble(this.heightAt((v0 + v1) * 0.5));
         if (alpha > 0.004F) {
            this.quad(pen, v0, v1, l0, r0, l1, r1, pen.argb(rgb, alpha));
         }
      });
   }

   private void quad(BodySilhouette.Pen pen, double v0, double v1, double l0, double r0, double l1, double r1, int c) {
      pen.v(this.world(l0, v0), c);
      pen.v(this.world(r0, v0), c);
      pen.v(this.world(r1, v1), c);
      pen.v(this.world(l1, v1), c);
   }

   private void bands(BodySilhouette.Band out) {
      double low = Double.MAX_VALUE;
      double high = -Double.MAX_VALUE;

      for (double[][] h : this.hulls) {
         for (double[] p : h) {
            low = Math.min(low, p[1]);
            high = Math.max(high, p[1]);
         }
      }

      if (high > low) {
         double step = (high - low) / 160.0;
         double[] prev = this.spans(low + step * 0.001);

         for (int b = 0; b < 160; b++) {
            double v0 = low + b * step;
            double v1 = b == 159 ? high - step * 0.001 : v0 + step;
            double[] next = this.spans(v1);
            if (prev.length == next.length) {
               for (int k = 0; k < prev.length; k += 2) {
                  out.span(v0, v1, prev[k], prev[k + 1], next[k], next[k + 1]);
               }
            } else {
               double[] mid = this.spans((v0 + v1) * 0.5);

               for (int k = 0; k < mid.length; k += 2) {
                  out.span(v0, v1, mid[k], mid[k + 1], mid[k], mid[k + 1]);
               }
            }

            prev = next;
         }
      }
   }

   private double[] spans(double v) {
      double[] raw = new double[this.hulls.length * 2];
      int n = 0;

      for (double[][] h : this.hulls) {
         double lo = Double.MAX_VALUE;
         double hi = -Double.MAX_VALUE;

         for (int i = 0; i < h.length; i++) {
            double[] a = h[i];
            double[] b = h[(i + 1) % h.length];
            if (!((a[1] - v) * (b[1] - v) > 0.0) && a[1] != b[1]) {
               double u = a[0] + (b[0] - a[0]) * (v - a[1]) / (b[1] - a[1]);
               lo = Math.min(lo, u);
               hi = Math.max(hi, u);
            } else if (a[1] == v) {
               lo = Math.min(lo, a[0]);
               hi = Math.max(hi, a[0]);
            }
         }

         if (hi > lo) {
            raw[n++] = lo;
            raw[n++] = hi;
         }
      }

      int count = n / 2;
      double[][] pairs = new double[count][];

      for (int ix = 0; ix < count; ix++) {
         pairs[ix] = new double[]{raw[ix * 2], raw[ix * 2 + 1]};
      }

      Arrays.sort(pairs, (x, y) -> Double.compare(x[0], y[0]));
      double[] merged = new double[count * 2];
      int m = 0;

      for (double[] p : pairs) {
         if (m > 0 && p[0] <= merged[m - 1]) {
            merged[m - 1] = Math.max(merged[m - 1], p[1]);
         } else {
            merged[m++] = p[0];
            merged[m++] = p[1];
         }
      }

      return Arrays.copyOf(merged, m);
   }

   private void exactOutline(BodySilhouette.Pen pen, int rgb, double distance, double width, float alpha, boolean core, double clipY) {
      int pieces = 24;

      for (int index = 0; index < this.hulls.length; index++) {
         double[][] h = this.hulls[index];
         int n = h.length;
         boolean[][] kept = new boolean[n][];

         for (int i = 0; i < n; i++) {
            double[] a = h[i];
            double[] b = h[(i + 1) % n];
            double du = b[0] - a[0];
            double dv = b[1] - a[1];
            double len = Math.sqrt(du * du + dv * dv);
            kept[i] = new boolean[24];
            if (!(len < 1.0E-6)) {
               double ou = dv / len;
               double ov = -du / len;

               for (int s = 0; s < 24; s++) {
                  double tm = (s + 0.5) / 24.0;
                  double mu = a[0] + du * tm;
                  double mv = a[1] + dv * tm;
                  kept[i][s] = !this.coveredByOther(index, mu + ou * (distance * 0.5 + 0.001), mv + ov * (distance * 0.5 + 0.001))
                     && (clipY == Double.MAX_VALUE || this.heightAt(mv) <= clipY);
               }
            }
         }

         for (int ix = 0; ix < n; ix++) {
            double[] a = h[ix];
            double[] b = h[(ix + 1) % n];
            double du = b[0] - a[0];
            double dv = b[1] - a[1];
            double len = Math.sqrt(du * du + dv * dv);
            if (!(len < 1.0E-6)) {
               double ou = dv / len;
               double ov = -du / len;
               double run = (distance + width) / len;
               int start = -1;

               for (int s = 0; s <= 24; s++) {
                  boolean keep = s < 24 && kept[ix][s];
                  if (keep && start < 0) {
                     start = s;
                  } else if (!keep && start >= 0) {
                     double e0 = start / 24.0;
                     double e1 = s / 24.0;
                     if (start > 0) {
                        e0 = Math.max(0.0, e0 - run);
                     }

                     if (s < 24) {
                        e1 = Math.min(1.0, e1 + run);
                     }

                     pen.ribbon(
                        this.world(a[0] + du * e0 + ou * distance, a[1] + dv * e0 + ov * distance),
                        this.world(a[0] + du * e1 + ou * distance, a[1] + dv * e1 + ov * distance),
                        width,
                        rgb,
                        alpha,
                        core
                     );
                     start = -1;
                  }
               }

               int next = (ix + 1) % n;
               if (distance > 1.0E-4 && kept[ix][23] && kept[next][0]) {
                  double[] c2 = h[(next + 1) % n];
                  double nu2 = c2[0] - b[0];
                  double nv2 = c2[1] - b[1];
                  double len2 = Math.sqrt(nu2 * nu2 + nv2 * nv2);
                  if (len2 > 1.0E-6) {
                     double from = Math.atan2(ov, ou);
                     double to = Math.atan2(-nu2 / len2, nv2 / len2);
                     double sweep = to - from;

                     while (sweep > Math.PI) {
                        sweep -= Math.PI * 2;
                     }

                     while (sweep < -Math.PI) {
                        sweep += Math.PI * 2;
                     }

                     int steps = Math.max(2, (int)Math.ceil(Math.abs(sweep) / Math.toRadians(12.0)));
                     Vec3d prev = this.world(b[0] + Math.cos(from) * distance, b[1] + Math.sin(from) * distance);

                     for (int k = 1; k <= steps; k++) {
                        double ang = from + sweep * k / steps;
                        Vec3d p = this.world(b[0] + Math.cos(ang) * distance, b[1] + Math.sin(ang) * distance);
                        pen.ribbon(prev, p, width, rgb, alpha, core);
                        prev = p;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean coveredByOther(int self, double u, double v) {
      for (int k = 0; k < this.hulls.length; k++) {
         if (k != self && contains(this.hulls[k], u, v)) {
            return true;
         }
      }

      return false;
   }

   void contour(BodySilhouette.Pen pen, int rgb, double distance, double width, float alpha, boolean core) {
      this.contour(pen, rgb, distance, width, alpha, core, Double.MAX_VALUE);
   }

   void contour(BodySilhouette.Pen pen, int rgb, double distance, double width, float alpha, boolean core, double clipY) {
      if (!(alpha <= 0.01F)) {
         if (distance <= 0.06) {
            this.exactOutline(pen, rgb, distance, width, alpha, core, clipY);
         } else {
            float level = (float)(distance / this.cell + 0.5);

            for (int j = 0; j < this.ny - 1; j++) {
               for (int i = 0; i < this.nx - 1; i++) {
                  float bl = this.dist[j * this.nx + i];
                  float br = this.dist[j * this.nx + i + 1];
                  float tr = this.dist[(j + 1) * this.nx + i + 1];
                  float tl = this.dist[(j + 1) * this.nx + i];
                  int state = (bl < level ? 1 : 0) | (br < level ? 2 : 0) | (tr < level ? 4 : 0) | (tl < level ? 8 : 0);
                  if (state != 0 && state != 15) {
                     int[] edges = switch (state) {
                        case 1, 14 -> new int[]{3, 0};
                        case 2, 13 -> new int[]{0, 1};
                        case 3, 12 -> new int[]{3, 1};
                        case 4, 11 -> new int[]{1, 2};
                        case 5 -> new int[]{3, 2, 0, 1};
                        case 6, 9 -> new int[]{0, 2};
                        case 7, 8 -> new int[]{3, 2};
                        default -> new int[]{0, 3, 1, 2};
                     };

                     for (int e = 0; e < edges.length; e += 2) {
                        Vec3d a = this.edgePoint(i, j, edges[e], bl, br, tr, tl, level);
                        Vec3d b = this.edgePoint(i, j, edges[e + 1], bl, br, tr, tl, level);
                        if (clipY == Double.MAX_VALUE || !(this.heightAt(this.sheetV(a, b)) > clipY)) {
                           pen.ribbon(a, b, width, rgb, alpha, core);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private double sheetV(Vec3d a, Vec3d b) {
      return a.add(b).multiply(0.5).subtract(this.origin).dotProduct(this.up);
   }

   private Vec3d edgePoint(int i, int j, int edge, float bl, float br, float tr, float tl, float level) {
      double u0 = this.minU + i * this.cell;
      double v0 = this.minV + j * this.cell;
      double s = this.cell;

      return switch (edge) {
         case 0 -> this.world(u0 + lerpAt(bl, br, level) * s, v0);
         case 1 -> this.world(u0 + s, v0 + lerpAt(br, tr, level) * s);
         case 2 -> this.world(u0 + lerpAt(tl, tr, level) * s, v0 + s);
         default -> this.world(u0, v0 + lerpAt(bl, tl, level) * s);
      };
   }

   private static double lerpAt(float a, float b, float level) {
      float diff = b - a;
      return Math.abs(diff) < 1.0E-6F ? 0.5 : MathHelper.clamp((level - a) / diff, 0.0F, 1.0F);
   }

   private static double[][] hull(double[][] pts) {
      double[][] p = (double[][])pts.clone();
      Arrays.sort(p, (x, y) -> x[0] != y[0] ? Double.compare(x[0], y[0]) : Double.compare(x[1], y[1]));
      double[][] h = new double[p.length * 2][];
      int k = 0;

      for (double[] q : p) {
         while (k >= 2 && cross(h[k - 2], h[k - 1], q) <= 0.0) {
            k--;
         }

         h[k++] = q;
      }

      int i = p.length - 2;

      for (int t = k + 1; i >= 0; i--) {
         while (k >= t && cross(h[k - 2], h[k - 1], p[i]) <= 0.0) {
            k--;
         }

         h[k++] = p[i];
      }

      return Arrays.copyOf(h, Math.max(1, k - 1));
   }

   private static double cross(double[] o, double[] a, double[] b) {
      return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
   }

   private static boolean contains(double[][] hull, double u, double v) {
      if (hull.length < 3) {
         return false;
      } else {
         for (int i = 0; i < hull.length; i++) {
            double[] a = hull[i];
            double[] b = hull[(i + 1) % hull.length];
            if ((b[0] - a[0]) * (v - a[1]) - (b[1] - a[1]) * (u - a[0]) < 0.0) {
               return false;
            }
         }

         return true;
      }
   }

   private interface Band {
      void span(double var1, double var3, double var5, double var7, double var9, double var11);
   }

   interface Pen {
      void v(Vec3d var1, int var2);

      int argb(int var1, float var2);

      void ribbon(Vec3d var1, Vec3d var2, double var3, int var5, float var6, boolean var7);
   }
}
