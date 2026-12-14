package ru.avdeeeeeva.module.impl.render.inspect;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class CsgoKnifeModels {
   static final int KARAMBIT_DETAIL = 2;
   static final float KARAMBIT_RING_X = -16.0F;
   static final float KARAMBIT_RING_Y = -1.0F;
   static final float KARAMBIT_BLADE_LENGTH = 21.0F;
   static final float[] KARAMBIT_TIP = karambitTip();
   private static final float KATANA_BOW = 0.0016F;
   static final float KATANA_BOW_FROM = 3.0F;
   static final float KATANA_BOW_RADIUS = 312.5F;
   private static final int BLADE = 0;
   private static final int BLADE_DARK = 1;
   private static final int EDGE = 2;
   private static final int HANDLE = 3;
   private static final int HANDLE_DARK = 4;
   private static final int METAL = 5;
   private static final int ACCENT = 6;
   private static final int WRAP = 7;
   private static final int GOLD = 8;
   static final int ENERGY = 9;
   static final int GUNMETAL = 10;
   static final int CARBON = 11;
   static final int RED = 12;
   static final int RAYSKIN = 13;
   static final int SCRATCH = 14;
   static final float BUTTERFLY_HANDLE_OFFSET = 1.35F;
   static final float M9_TIP_X = 27.2F;
   static final float M9_TIP_Y = 0.35F;

   private CsgoKnifeModels() {
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static CsgoKnifeShape.Paint bands(int flat, int ridge, int bevel) {
      return (i, j) -> {
         return switch (j) {
            case 0 -> flat;
            case 1 -> ridge;
            case 2 -> bevel;
            case 3 -> 2;
            default -> 1;
         };
      };
   }

   static CsgoKnifeMesh butterflyBlade() {
      CsgoKnifeShape s = new CsgoKnifeShape();
      s.blade(8, 0.5F, t -> {
         float x = -3.0F + 4.0F * t;
         return new float[]{x, 0.0F, 0.0F, 1.0F, 3.0F, 3.0F, -2.0F, -2.0F, 0.34F, 0.34F, 0.34F, 0.34F};
      }, (i, j) -> j == 4 ? 1 : 0, null, new float[]{-1.0F, 0.0F, 0.0F}, 0);
      int bStations = 56;
      s.blade(56, 0.5F, t -> {
         float x = 1.0F + 22.2F * t;
         float top = 1.9F + 1.25F * smooth(7.0F, 8.6F, x) - 0.6F * smooth(9.0F, 15.0F, x) + 2.0F * (float)Math.pow(clamp01((x - 15.0F) / 8.9F), 1.9);
         float choil = x < 3.2F ? 0.45F * (float)Math.sin(Math.PI * clamp01((x - 1.0F) / 2.2F)) : 0.0F;
         float belly = (float)Math.sin(Math.PI * clamp01((x - 3.0F) / 11.0F));
         float sweep = (float)Math.pow(clamp01((x - 12.0F) / 11.9F), 2.0) * 6.2F;
         float edge = -2.0F + choil - 0.35F * belly + sweep * 1.05F;
         float h = Math.max(0.05F, top - edge);
         float thick = 0.36F * (1.0F - 0.6F * smooth(10.0F, 23.2F, x));
         return new float[]{x, 0.0F, 0.0F, 1.0F, top, top - h * 0.44F, top - h * 0.52F, edge, thick * 0.7F, thick, thick, 0.025F};
      }, (i, j) -> {
         float x = 1.0F + 22.2F * (i + 0.5F) / 56.0F;

         return switch (j) {
            case 1 -> x > 4.0F && x < 16.5F ? 1 : 0;
            default -> 0;
            case 3 -> 2;
            case 4 -> 1;
         };
      }, new float[]{23.9F, 4.55F}, null, 0);
      float kcx = 0.3F;
      float kcy = -1.6F;
      float kr = 1.25F;
      double k0 = 0.45;
      double k1 = -2.5;
      s.blade(24, 0.5F, t -> {
         double th = 0.45 + -2.95 * t;
         float ox = 0.3F + 1.25F * (float)Math.cos(th);
         float oy = -1.6F + 1.25F * (float)Math.sin(th);
         float w = 0.42F * (1.0F - 0.5F * t);
         return new float[]{ox, oy, (float)Math.cos(th), (float)Math.sin(th), w, w, -w, -w, 0.22F, 0.22F, 0.22F, 0.22F};
      }, (i, j) -> 0, new float[]{0.3F + 1.25F * (float)Math.cos(-2.5) - 0.25F, -1.6F + 1.25F * (float)Math.sin(-2.5) + 0.3F}, null, 0);
      return s.build(0.0F, 23.5F).detail(0.55F);
   }

   private static float gripRidge(float x, float period) {
      return 0.5F + 0.5F * (float)Math.cos((Math.PI * 2) * x / period);
   }

   private static float clamp01(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static float handleDrop(float x) {
      float d = clamp01((-x - 2.0F) / 25.0F);
      return 0.5F - 7.0F * (float)Math.pow(d, 1.7);
   }

   static CsgoKnifeMesh butterflyHandle(int side) {
      CsgoKnifeShape s = new CsgoKnifeShape();
      boolean front = side > 0;
      float off = front ? -1.35F : 1.35F;
      float cz = front ? 1.75F : -0.75F;
      float innerSide = front ? -1.0F : 1.0F;
      int segments = 16;
      int stations = 52;
      s.tube(52, 16, 5.0F, 0.5F, t -> {
         float x = -27.0F + 28.0F * t;
         float flare = Math.max(0.0F, -x - 3.0F) / 24.0F;
         float boss = smooth(-4.6F, -1.8F, x) * 0.3F;
         return new float[]{x, handleDrop(x) + off * (1.0F + 0.3F * flare), cz, 1.22F + 0.4F * flare + boss, 0.8F};
      }, (i, j) -> {
         double a = (Math.PI * 2) * (j + 0.5) / 16.0;
         float facing = (float)Math.sin(a);
         float up = (float)Math.cos(a);
         float x = -27.0F + 28.0F * (i + 0.5F) / 52.0F;
         float across = Math.abs(up);
         if (across > 0.86F) {
            return 3;
         } else if (Math.abs(facing) < 0.5F) {
            return 10;
         } else if (x > -7.4F && x < -3.4F && across < 0.45F && i % 2 == 0) {
            return 4;
         } else {
            float inEnd = Math.min(x + 21.0F, -9.5F - x);
            return inEnd > 0.0F && across < 0.34F * Math.min(1.0F, inEnd / 0.6F) ? 0 : 10;
         }
      });

      for (float dir : new float[]{-1.0F, 1.0F}) {
         float face = cz + dir * 0.8F;
         s.rivet(-1.5F, 0.5F + off, face, dir, 0.7F, 0.32F, 5);

         for (float sx : new float[]{-4.4F, -21.6F, -26.0F}) {
            s.rivet(sx, handleDrop(sx) + off * (1.0F + 0.3F * Math.max(0.0F, -sx - 3.0F) / 24.0F), face, dir, 0.36F, 0.16F, 5);
         }
      }

      for (int k = 0; k < 4; k++) {
         float hx = -25.8F + 1.15F * k;
         float flare = Math.max(0.0F, -hx - 3.0F) / 24.0F;
         float half = 1.22F + 0.4F * flare;
         float hy = handleDrop(hx) + off * (1.0F + 0.3F * flare) + (front ? -1.0F : 1.0F) * half * 0.58F;
         s.hole(hx, hy, cz + 0.8F, 1.0F, 0.27F);
         s.hole(hx, hy, cz - 0.8F, -1.0F, 0.27F);
      }

      s.hole(-8.4F, handleDrop(-8.4F) + off * 1.0675F, cz + 0.8F, 1.0F, 0.3F);
      s.hole(-8.4F, handleDrop(-8.4F) + off * 1.0675F, cz - 0.8F, -1.0F, 0.3F);
      if (front) {
         s.tube(26, 8, 4.0F, 0.5F, t -> {
            float x = -26.4F + 24.6F * t;
            return new float[]{x, handleDrop(x), 0.5F, 0.9F, 0.3F};
         }, (i, j) -> 10);
      } else {
         s.tube(8, 12, 3.0F, 0.3F, t -> new float[]{-29.2F + 2.4F * t, handleDrop(-27.5F) + off * 1.3F, 0.5F, 0.6F, 0.45F}, (i, j) -> 5);
      }

      return s.build(-29.0F, 0.0F).detail(0.7F);
   }

   private static float[] karambitCurve(float s) {
      float x = 5.5F;
      float y = 0.5F;
      float step = 0.05F;

      for (float t = 0.0F; t < s; t += step) {
         float heading = -(0.04F * t + 0.0026F * t * t);
         x += (float)Math.cos(heading) * step;
         y += (float)Math.sin(heading) * step;
      }

      float heading = -(0.04F * s + 0.0026F * s * s);
      return new float[]{x, y, (float)Math.cos(heading), (float)Math.sin(heading)};
   }

   private static float[] karambitTip() {
      float[] c = karambitCurve(21.0F);
      return new float[]{c[0] * 2.0F, c[1] * 2.0F};
   }

   private static float karambitMiddle(float voxelX) {
      float px = voxelX / 2.0F;
      return 0.5F - (float)Math.pow((5.0F - px) / 11.0F, 2.0);
   }

   private static float gripMid(float x) {
      return karambitMiddle(x) * 2.0F;
   }

   private static float gripTop(float x) {
      return gripMid(x) + 3.2F + 1.7F * smooth(3.0F, 11.0F, x) + 0.7F * (1.0F - smooth(-12.4F, -8.5F, x));
   }

   private static float grooves(float x) {
      float g = clamp01((x + 8.6F) / 15.8F);
      return g > 0.0F && g < 1.0F ? 1.9F * (float)Math.pow(Math.abs(Math.sin((Math.PI * 3) * g)), 0.6) : 0.0F;
   }

   private static float gripBaseBottom(float x) {
      return gripMid(x) - 3.2F - 2.0F * smooth(5.0F, 11.0F, x) - 1.2F * (1.0F - smooth(-12.4F, -9.0F, x));
   }

   private static float gripBottom(float x) {
      float stop = 1.7F * (float)Math.exp(-((x - 10.3F) * (x - 10.3F)) / 1.1F);
      return gripBaseBottom(x) + grooves(x) - stop;
   }

   private static float gripContour(float x) {
      return gripBaseBottom(x) + 2.4F + grooves(x) * 0.55F;
   }

   static CsgoKnifeMesh karambit() {
      CsgoKnifeShape s = new CsgoKnifeShape();
      int k = 2;
      float ringX = -16.0F / k;
      float ringY = -1.0F / k;
      int seg = 20;
      int hStations = 60;
      float hx0 = -12.4F;
      float hx1 = 12.4F;
      float ex = 3.0F;
      s.tube(60, 20, 3.0F, 1.2F, t -> {
         float x = -12.4F + 24.8F * t;
         float top = gripTop(x);
         float bottom = gripBottom(x);
         float grip = x > -10.5F && x < 10.5F ? 0.93F + 0.07F * gripRidge(x, 1.24F) : 1.0F;
         return new float[]{x, (top + bottom) * 0.5F, 0.5F, (top - bottom) * 0.5F, 1.5F * grip};
      }, (i, j) -> {
         float x = -12.4F + 24.8F * (i + 0.5F) / 60.0F;
         double a = (Math.PI * 2) * (j + 0.5) / 20.0;
         float c = (float)Math.cos(a);
         float sn = (float)Math.sin(a);
         if (Math.abs(c) > 0.9F) {
            return 4;
         } else {
            float top = gripTop(x);
            float bottom = gripBottom(x);
            float y = (top + bottom) * 0.5F + (top - bottom) * 0.5F * Math.signum(c) * (float)Math.pow(Math.abs(c), 0.6666666666666666);
            float contour = gripContour(x);
            if (y < contour - 0.2F) {
               return 4;
            } else if (x > 4.5F && Math.abs(sn) > 0.45F && y > contour + 0.6F) {
               return 6;
            } else {
               return (i + j) % 3 != 0 && (i - j + 600) % 3 != 0 ? 3 : 4;
            }
         }
      });

      for (float face : new float[]{-1.0F, 1.0F}) {
         float fz = 0.5F + face * 1.42F;
         s.tube(28, 5, 2.4F, 0.6F, t -> {
            float x = -9.4F + 18.6F * t;
            return new float[]{x, gripContour(x), fz, 0.26F, 0.16F};
         }, (i, j) -> 5);
         s.rivet(10.0F, gripTop(10.0F) - 1.5F, 0.5F + face * 1.52F, face, 0.36F, 0.12F, 12);
         s.rivet(-6.4F, gripMid(-6.4F) + 1.4F, 0.5F + face * 1.52F, face, 0.42F, 0.1F, 5);
         s.rivet(1.6F, gripMid(1.6F) + 1.6F, 0.5F + face * 1.52F, face, 0.42F, 0.1F, 5);
      }

      for (int r = 0; r < 7; r++) {
         float rx = -11.2F + r * 0.95F;
         float top = gripTop(rx);
         s.tube(3, 8, 3.0F, 0.2F, t -> new float[]{rx - 0.26F + 0.52F * t, top, 0.5F, 0.42F, 1.38F}, (i, j) -> 4);
      }

      for (int r = 0; r < 6; r++) {
         float rx = 3.6F + r * 0.85F;
         float top = gripTop(rx);
         s.tube(3, 8, 3.0F, 0.2F, t -> new float[]{rx - 0.22F + 0.44F * t, top, 0.5F, 0.34F, 1.36F}, (i, j) -> 4);
      }

      s.tube(6, 20, 4.0F, 0.15F, t -> {
         float x = 11.7F + 1.0F * t;
         float top = gripTop(12.0F);
         float bottom = gripBottom(12.0F);
         return new float[]{x, (top + bottom) * 0.5F, 0.5F, (top - bottom) * 0.5F + 0.12F, 1.62F};
      }, (i, j) -> 4);
      s.torus(ringX * k, ringY * k, 0.5F, 5.0F, 1.35F, 1.55F, 3.2F, 32, 10, 0);
      float sdx = -0.62F;
      float sdy = -0.78F;
      float sbx = ringX * k + -3.472F;
      float sby = ringY * k + -4.3679996F;
      s.blade(8, 0.5F, t -> {
         float w = 1.5F * (1.0F - t);
         return new float[]{sbx + -1.488F * t, sby + -1.872F * t, 0.78F, -0.62F, w, w * 0.7F, -w * 0.7F, -w, 0.6F, 0.75F, 0.75F, 0.6F};
      }, (i, j) -> 0, new float[]{sbx + -1.7980001F, sby + -2.262F}, null, 0);
      int stations = 54;
      s.blade(
         54,
         0.5F,
         t -> {
            float sp = 21.0F * t;
            float[] c = karambitCurve(sp);
            float left = 1.0F - t;
            float spine = (2.55F * (float)Math.pow(left, 0.72) + 0.08F) * k;
            float edge = -(2.75F * (float)Math.pow(left, 1.25) + 0.05F) * k;
            float bevel = edge + (spine - edge) * 0.48F;
            float thick = 0.4F * (1.0F - 0.7F * t);
            float swedge = 0.06F + 0.22F * smooth(0.5F, 0.95F, t);
            return new float[]{
               c[0] * k,
               c[1] * k,
               -c[3],
               c[2],
               spine,
               spine - (spine - edge) * swedge,
               bevel,
               edge,
               thick * (0.65F - 0.45F * smooth(0.5F, 0.95F, t)),
               thick,
               thick,
               0.025F
            };
         },
         bands(0, 0, 2),
         new float[]{KARAMBIT_TIP[0] - 0.5F, KARAMBIT_TIP[1] - 1.1F},
         null,
         0
      );
      return s.build(5.0F * k, 27.0F * k).detail(1.4F);
   }

   static float katanaCentre(float x) {
      return 0.0016F * (x - 3.0F) * (x - 3.0F);
   }

   static int katanaBow(int x) {
      return Math.round(0.0016F * (x - 3.0F) * (x - 3.0F));
   }

   static CsgoKnifeMesh katanaScabbard() {
      CsgoKnifeShape s = new CsgoKnifeShape();
      int seg = 12;
      s.tube(36, seg, 2.8F, 1.2F, t -> {
         float x = 1.0F + 50.5F * t;
         float bow = katanaCentre(Math.min(x, 48.0F));
         float mouth = 1.0F - smooth(1.5F, 3.0F, x);
         return new float[]{x, bow, 0.5F, 3.0F + 0.45F * mouth, 1.3F + 0.4F * mouth};
      }, (i, j) -> {
         float x = 1.0F + 50.5F * (i + 0.5F) / 36.0F;
         double a = (Math.PI * 2) * (j + 0.5) / seg;
         if (!(x < 2.6F) && !(x > 49.6F)) {
            if (Math.cos(a) < -0.94) {
               return 9;
            } else {
               return x >= 12.0F && x <= 15.0F ? 11 : 10;
            }
         } else {
            return 5;
         }
      });
      float knob = katanaCentre(16.5F);
      s.tube(10, 14, 3.0F, 0.5F, t -> new float[]{15.6F + 2.0F * t, knob + 3.05F, 0.5F, 0.8F, 0.6F}, (i, j) -> 5);
      return s.build(1.0F, 51.0F).detail(0.45F);
   }

   private static float bow(float x) {
      return x < 3.0F ? 0.0F : katanaCentre(x);
   }

   static CsgoKnifeMesh katana() {
      CsgoKnifeShape s = new CsgoKnifeShape();
      s.blade(60, 0.5F, t -> {
         float x = -0.6F + 48.2F * t;
         float b = bow(x);
         float top = b + 2.2F - 2.3F * smooth(44.5F, 47.6F, x);
         float bottom = b - 0.95F;
         return new float[]{x, 0.0F, 0.0F, 1.0F, top, top - 0.35F, bottom + 0.25F, bottom, 0.16F, 0.28F, 0.28F, 0.26F};
      }, (i, j) -> j != 1 && j != 2 ? 1 : 0, new float[]{47.9F, bow(47.6F) - 0.7F}, new float[]{-1.0F, 0.0F, 0.0F}, 1);
      float slopeEnd = (float)Math.atan(0.1424F);
      float radius = 3.4F;
      s.blade(50, 0.5F, t -> {
         float ox;
         float oy;
         float ang;
         if (t < 0.86F) {
            float x = 3.0F + 44.5F * (t / 0.86F);
            ox = x;
            oy = bow(x) - 1.5F;
            ang = (float)Math.atan(0.0032F * (x - 3.0F));
         } else {
            float sx = 47.5F;
            float sy = bow(47.5F) - 1.5F;
            float a = slopeEnd + 1.15F * ((t - 0.86F) / 0.14F);
            float cx = sx - 3.4F * (float)Math.sin(slopeEnd);
            float cy = sy + 3.4F * (float)Math.cos(slopeEnd);
            ox = cx + 3.4F * (float)Math.sin(a);
            oy = cy - 3.4F * (float)Math.cos(a);
            ang = a;
         }

         float ux = -((float)Math.sin(ang));
         float uy = (float)Math.cos(ang);
         return new float[]{ox, oy, ux, uy, 0.5F, 0.5F, -0.15F, -0.5F, 0.14F, 0.14F, 0.1F, 0.02F};
      }, (i, j) -> 9, stripTip(slopeEnd, 3.4F), new float[]{-1.0F, 0.0F, 0.0F}, 9);

      for (float cx : new float[]{14.0F, 28.0F, 41.0F}) {
         s.tube(4, 12, 4.0F, 0.15F, t -> new float[]{cx - 0.7F + 1.4F * t, bow(cx) - 1.0F, 0.5F, 0.45F, 0.42F}, (i, j) -> 10);
      }

      for (float[] sc : new float[][]{{1.4F, 0.4F}, {2.6F, 1.1F}}) {
         s.rivet(sc[0], sc[1], 0.78F, 1.0F, 0.32F, 0.12F, 5);
         s.rivet(sc[0], sc[1], 0.22F, -1.0F, 0.32F, 0.12F, 5);
      }

      for (int rail = 0; rail < 2; rail++) {
         boolean upper = rail == 0;
         s.tube(30, 12, 4.0F, 0.3F, t -> {
            float x = -17.2F + 17.2F * t;
            float taper = 1.0F - t;
            float cy = upper ? 1.55F - 0.3F * taper : -1.15F + 0.25F * taper;
            float grip = 0.88F + 0.12F * gripRidge(x, 1.7F);
            return new float[]{x, cy, 0.5F, 0.42F, 0.48F * grip};
         }, (i, j) -> Math.abs(Math.sin((Math.PI * 2) * (j + 0.5) / 16.0)) > 0.6 ? (i % 3 == 0 ? 4 : 11) : 10);
      }

      for (float rx : new float[]{-16.9F, -13.2F, -10.0F, -6.8F, -3.8F}) {
         float ribX = rx;
         float w = rx < -16.5F ? 0.45F : 0.32F;
         s.tube(2, 12, 5.0F, 0.0F, t -> {
            float x = ribX - w + 2.0F * w * t;
            float taper = Math.max(0.0F, -x / 17.2F);
            float top = 1.55F - 0.3F * taper + 0.3F;
            float bottom = -1.15F + 0.25F * taper - 0.3F;
            return new float[]{x, (top + bottom) * 0.5F, 0.5F, (top - bottom) * 0.5F, 0.46F};
         }, (i, j) -> Math.abs(Math.sin((Math.PI * 2) * (j + 0.5) / 16.0)) > 0.6 ? (i % 3 == 0 ? 4 : 11) : 10);
      }

      s.tube(
         4,
         12,
         5.0F,
         0.0F,
         t -> new float[]{-2.9F + 2.9F * t, 0.25F, 0.5F, 1.75F, 0.47F},
         (i, j) -> Math.abs(Math.sin((Math.PI * 2) * (j + 0.5) / 16.0)) > 0.6 ? 11 : 10
      );

      for (float[] sc : new float[][]{{-1.0F, 0.9F}, {-1.9F, -0.5F}, {-13.2F, 0.2F}, {-10.0F, 0.2F}, {-6.8F, 0.2F}, {-3.8F, 0.2F}, {-16.9F, 0.2F}}) {
         s.rivet(sc[0], sc[1], 0.97F, 1.0F, 0.3F, 0.12F, 5);
         s.rivet(sc[0], sc[1], 0.03F, -1.0F, 0.3F, 0.12F, 5);
      }

      float gx0 = 0.4F;
      float gy0 = -0.9F;
      float gx1 = -1.5F;
      float gy1 = -5.2F;
      float gl = (float)Math.hypot(-1.9F, -4.2999997F);
      float dx = -1.9F / gl;
      float dy = -4.2999997F / gl;
      s.blade(
         8,
         0.5F,
         t -> new float[]{0.4F + -1.9F * t, -0.9F + -4.2999997F * t, -dy, dx, 0.32F, 0.32F, -0.32F, -0.32F, 0.15F, 0.15F, 0.15F, 0.15F},
         (i, j) -> 10,
         new float[]{-1.5F + dx * 0.35F, -5.2F + dy * 0.35F},
         new float[]{-dx, -dy, 0.0F},
         10
      );
      return s.build(3.0F, 49.0F).detail(0.45F);
   }

   private static float m9Spine(float x) {
      float clip = smooth(16.5F, 27.2F, x);
      return 2.15F - 1.8F * clip * (0.6F + 0.4F * clip);
   }

   private static float m9Edge(float x) {
      float belly = (float)Math.pow(clamp01((x - 15.0F) / 12.2F), 2.1);
      return -2.05F + 2.4F * belly;
   }

   private static float m9Rib(float x) {
      float p = (x + 18.0F) / 1.9F;
      float f = p - (float)Math.floor(p);
      float d = Math.abs(f - 0.5F) * 2.0F;
      return (float)Math.sqrt(Math.max(0.0F, 1.0F - d * d * d * d));
   }

   static CsgoKnifeMesh m9() {
      CsgoKnifeShape s = new CsgoKnifeShape();
      int stations = 56;
      s.blade(56, 0.5F, t -> {
         float x = 0.4F + 26.2F * t;
         float top = m9Spine(x);
         float edge = m9Edge(x);
         float h = Math.max(0.05F, top - edge);
         float thick = 0.42F * (1.0F - 0.55F * smooth(14.0F, 27.0F, x));
         return new float[]{x, 0.0F, 0.0F, 1.0F, top, top - h * 0.22F, edge + h * 0.34F, edge, thick * 0.8F, thick, thick * 0.92F, 0.025F};
      }, (i, j) -> {
         float x = 0.4F + 26.2F * (i + 0.5F) / 56.0F;
         if (j == 0 && x > 5.6F && x < 8.4F) {
            return 4;
         } else {
            return switch (j) {
               case 0 -> 0;
               case 1 -> 0;
               case 2 -> 2;
               case 3 -> 2;
               default -> 1;
            };
         }
      }, new float[]{27.2F, 0.35F}, new float[]{-1.0F, 0.0F, 0.0F}, 1);

      for (int r = 0; r < 9; r++) {
         float tx = 8.8F + r * 0.95F;
         float base = m9Spine(tx);
         s.blade(2, 0.5F, t -> {
            float x = tx + 0.8F * t;
            float h = 0.75F * (1.0F - t) + 0.02F;
            return new float[]{x, base - 0.25F, 0.0F, 1.0F, 0.25F + h, 0.25F + h * 0.6F, 0.1F, 0.0F, 0.14F, 0.2F, 0.22F, 0.22F};
         }, (i, j) -> 1, null, new float[]{-1.0F, 0.0F, 0.0F}, 1);
      }

      s.tube(2, 16, 6.0F, 0.0F, t -> new float[]{-0.7F + 1.1F * t, 0.55F, 0.5F, 3.0F, 0.55F}, (i, j) -> 0);
      s.torus(-0.15F, 4.75F, 0.5F, 1.15F, 0.32F, 0.32F, 28, 8, 0);
      s.tube(3, 16, 2.6F, 0.15F, t -> new float[]{-1.6F + 0.95F * t, 0.15F, 0.5F, 1.75F, 1.45F}, (i, j) -> 3);
      int gStations = 64;
      int seg = 14;
      float gx0 = -18.2F;
      float gx1 = -1.6F;
      s.tube(64, 14, 3.0F, 0.4F, t -> {
         float x = -18.2F + 16.6F * t;
         float belly = 1.0F + 0.06F * (float)Math.sin(Math.PI * t);
         float rib = 0.82F + 0.18F * m9Rib(x);
         return new float[]{x, 0.15F, 0.5F, 1.55F * belly * rib, 1.25F * belly * rib};
      }, (i, j) -> {
         float x = -18.2F + 16.6F * (i + 0.5F) / 64.0F;
         return m9Rib(x) < 0.5F ? 4 : 3;
      });
      s.tube(8, 16, 2.8F, 0.9F, t -> new float[]{-20.0F + 1.9F * t, 0.15F, 0.5F, 1.65F + 0.15F * (1.0F - t), 1.35F + 0.12F * (1.0F - t)}, (i, j) -> 3);
      s.rivet(-19.1F, 0.15F, 1.8F, 1.0F, 0.42F, 0.12F, 4);
      s.rivet(-19.1F, 0.15F, -0.79999995F, -1.0F, 0.42F, 0.12F, 4);
      return s.build(0.4F, 27.2F).detail(0.5F);
   }

   private static boolean katanaWrap(float x, float around) {
      float period = 2.3F;
      float u = x / period + around * 2.0F;
      float v = x / period - around * 2.0F;
      float du = Math.abs(u - (float)Math.floor(u) - 0.5F);
      float dv = Math.abs(v - (float)Math.floor(v) - 0.5F);
      return du > 0.27F || dv > 0.27F;
   }

   private static float[] stripTip(float slopeEnd, float radius) {
      float a = slopeEnd + 1.15F;
      float sx = 47.5F;
      float sy = bow(47.5F) - 1.5F;
      float cx = sx - radius * (float)Math.sin(slopeEnd);
      float cy = sy + radius * (float)Math.cos(slopeEnd);
      float ex = cx + radius * (float)Math.sin(a);
      float ey = cy - radius * (float)Math.cos(a);
      return new float[]{ex + (float)Math.cos(a) * 1.7F, ey + (float)Math.sin(a) * 1.7F};
   }
}
