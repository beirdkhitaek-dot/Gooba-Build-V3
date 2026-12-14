package ru.avdeeeeeva.module.impl.render.inspect;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class CsgoKnifeShape {
   private float[] pos = new float[12288];
   private float[] nrm = new float[12288];
   private byte[] mat = new byte[1024];
   private float[] tone = new float[1024];
   private int quads;
   private float loftShade = 1.0F;
   private static final int FLAT_SPLITS = 0;
   private static final int BEVEL_SPLITS = 0;
   private static final int HAMON = 2;

   CsgoKnifeMesh build(float shineFrom, float shineTo) {
      return CsgoKnifeMesh.smooth(
         Arrays.copyOf(this.pos, this.quads * 12),
         Arrays.copyOf(this.nrm, this.quads * 12),
         Arrays.copyOf(this.mat, this.quads),
         Arrays.copyOf(this.tone, this.quads),
         this.quads,
         shineFrom,
         shineTo
      );
   }

   private void quad(float[] a, float[] b, float[] c, float[] d, float[] na, float[] nb, float[] nc, float[] nd, int material, float shade) {
      if (this.quads == this.mat.length) {
         int cap = this.mat.length * 2;
         this.pos = Arrays.copyOf(this.pos, cap * 12);
         this.nrm = Arrays.copyOf(this.nrm, cap * 12);
         this.mat = Arrays.copyOf(this.mat, cap);
         this.tone = Arrays.copyOf(this.tone, cap);
      }

      int o = this.quads * 12;
      float[][] vs = new float[][]{a, b, c, d};
      float[][] ns = new float[][]{na, nb, nc, nd};

      for (int v = 0; v < 4; v++) {
         System.arraycopy(vs[v], 0, this.pos, o + v * 3, 3);
         System.arraycopy(ns[v], 0, this.nrm, o + v * 3, 3);
      }

      this.mat[this.quads] = (byte)material;
      this.tone[this.quads] = shade;
      this.quads++;
   }

   void loft(float[][][] rings, boolean[] hardAt, boolean[] hardStation, CsgoKnifeShape.Paint paint) {
      int n = rings.length;
      int m = rings[0].length;
      int strips = m;
      float[][][] face = new float[n - 1][m][];

      for (int i = 0; i < n - 1; i++) {
         float[] centre = centroid(rings[i], rings[i + 1]);

         for (int j = 0; j < strips; j++) {
            int k = (j + 1) % m;
            face[i][j] = faceNormal(rings[i][j], rings[i + 1][j], rings[i + 1][k], rings[i][k], centre);
         }
      }

      for (int i = 0; i < n - 1; i++) {
         for (int j = 0; j < strips; j++) {
            int k = (j + 1) % m;
            float[] a = rings[i][j];
            float[] b = rings[i + 1][j];
            float[] c = rings[i + 1][k];
            float[] d = rings[i][k];
            float[] na = vertexNormal(face, i, j, j, true, hardAt, hardStation, strips);
            float[] nb = vertexNormal(face, i + 1, j, j, true, hardAt, hardStation, strips);
            float[] nc = vertexNormal(face, i + 1, j, k, false, hardAt, hardStation, strips);
            float[] nd = vertexNormal(face, i, j, k, false, hardAt, hardStation, strips);
            this.quad(a, b, c, d, na, nb, nc, nd, paint.at(i, j), this.loftShade);
         }
      }
   }

   private static float[] vertexNormal(float[][][] face, int si, int strip, int point, boolean left, boolean[] hardAt, boolean[] hardStation, int strips) {
      float x = 0.0F;
      float y = 0.0F;
      float z = 0.0F;
      int rows = face.length;

      for (int r = si - 1; r <= si; r++) {
         if (r >= 0 && r < rows) {
            float[] f = face[r][strip];
            x += f[0];
            y += f[1];
            z += f[2];
            boolean hard = hardAt != null && hardAt[point];
            if (!hard) {
               int other = left ? (strip - 1 + strips) % strips : (strip + 1) % strips;
               float[] g = face[r][other];
               x += g[0];
               y += g[1];
               z += g[2];
            }
         }
      }

      float len = (float)Math.sqrt(x * x + y * y + z * z);
      return len < 1.0E-6F ? new float[]{0.0F, 1.0F, 0.0F} : new float[]{x / len, y / len, z / len};
   }

   private static float[] centroid(float[][] a, float[][] b) {
      float x = 0.0F;
      float y = 0.0F;
      float z = 0.0F;

      for (float[] p : a) {
         x += p[0];
         y += p[1];
         z += p[2];
      }

      for (float[] p : b) {
         x += p[0];
         y += p[1];
         z += p[2];
      }

      int count = a.length + b.length;
      return new float[]{x / count, y / count, z / count};
   }

   private static float[] faceNormal(float[] a, float[] b, float[] c, float[] d, float[] centre) {
      float ux = c[0] - a[0];
      float uy = c[1] - a[1];
      float uz = c[2] - a[2];
      float vx = d[0] - b[0];
      float vy = d[1] - b[1];
      float vz = d[2] - b[2];
      float nx = uy * vz - uz * vy;
      float ny = uz * vx - ux * vz;
      float nz = ux * vy - uy * vx;
      float mx = (a[0] + b[0] + c[0] + d[0]) * 0.25F - centre[0];
      float my = (a[1] + b[1] + c[1] + d[1]) * 0.25F - centre[1];
      float mz = (a[2] + b[2] + c[2] + d[2]) * 0.25F - centre[2];
      float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (len < 1.0E-7F) {
         nx = mx;
         ny = my;
         nz = mz;
         len = (float)Math.sqrt(mx * mx + my * my + mz * mz);
         if (len < 1.0E-7F) {
            return new float[]{0.0F, 1.0F, 0.0F};
         }
      } else if (nx * mx + ny * my + nz * mz < 0.0F) {
         nx = -nx;
         ny = -ny;
         nz = -nz;
      }

      return new float[]{nx / len, ny / len, nz / len};
   }

   void cap(float[][] ring, float[] normal, int material) {
      float[] c = new float[3];

      for (float[] p : ring) {
         c[0] += p[0];
         c[1] += p[1];
         c[2] += p[2];
      }

      c[0] /= ring.length;
      c[1] /= ring.length;
      c[2] /= ring.length;

      for (int j = 0; j < ring.length; j++) {
         float[] a = ring[j];
         float[] b = ring[(j + 1) % ring.length];
         this.quad(c, a, b, c, normal, normal, normal, normal, material, 1.0F);
      }
   }

   static float[] superellipse(float angle, float ry, float rz, float exponent) {
      float c = (float)Math.cos(angle);
      float s = (float)Math.sin(angle);
      float e = 2.0F / exponent;
      return new float[]{Math.signum(c) * (float)Math.pow(Math.abs(c), e) * ry, Math.signum(s) * (float)Math.pow(Math.abs(s), e) * rz};
   }

   void tube(int stations, int segments, float exponent, float endRound, CsgoKnifeShape.TubeStation shape, CsgoKnifeShape.Paint paint) {
      float[][][] rings = new float[stations + 1][segments][];
      float x0 = shape.at(0.0F)[0];
      float x1 = shape.at(1.0F)[0];

      for (int i = 0; i <= stations; i++) {
         float t = (float)i / stations;
         float[] s = shape.at(t);
         float scale = 1.0F;
         if (endRound > 0.0F) {
            float fromEnd = Math.min(s[0] - x0, x1 - s[0]);
            if (fromEnd < endRound) {
               float u = 1.0F - fromEnd / endRound;
               scale = (float)Math.sqrt(Math.max(0.0F, 1.0F - u * u));
               scale = Math.max(scale, 0.18F);
            }
         }

         for (int j = 0; j < segments; j++) {
            float[] e = superellipse((float)((Math.PI * 2) * j / segments), s[3] * scale, s[4] * scale, exponent);
            rings[i][j] = new float[]{s[0], s[1] + e[0], s[2] + e[1]};
         }
      }

      this.loft(rings, null, null, paint);
      this.cap(rings[0], new float[]{-1.0F, 0.0F, 0.0F}, paint.at(0, 0));
      this.cap(rings[stations], new float[]{1.0F, 0.0F, 0.0F}, paint.at(stations - 1, 0));
   }

   void torus(float cx, float cy, float cz, float major, float minor, float minorZ, float exponent, int around, int segments, int material) {
      float[][][] rings = new float[around + 1][segments][];

      for (int i = 0; i <= around; i++) {
         double phi = (Math.PI * 2) * i / around;
         float dx = (float)Math.cos(phi);
         float dy = (float)Math.sin(phi);

         for (int j = 0; j < segments; j++) {
            float[] e = superellipse((float)((Math.PI * 2) * j / segments), minor, minorZ, exponent);
            rings[i][j] = new float[]{cx + dx * (major + e[0]), cy + dy * (major + e[0]), cz + e[1]};
         }
      }

      this.loft(rings, null, null, (ix, jx) -> material);
   }

   void torus(float cx, float cy, float cz, float major, float minor, float minorZ, int around, int segments, int material) {
      float[][][] rings = new float[around + 1][segments][];

      for (int i = 0; i <= around; i++) {
         double phi = (Math.PI * 2) * i / around;
         float dx = (float)Math.cos(phi);
         float dy = (float)Math.sin(phi);

         for (int j = 0; j < segments; j++) {
            double th = (Math.PI * 2) * j / segments;
            float r = (float)Math.cos(th) * minor;
            float zz = (float)Math.sin(th) * minorZ;
            rings[i][j] = new float[]{cx + dx * (major + r), cy + dy * (major + r), cz + zz};
         }
      }

      this.loft(rings, null, null, (ix, jx) -> material);
   }

   void rivet(float x, float y, float zFace, float dir, float radius, float height, int material) {
      int seg = radius >= 0.6F ? 24 : 12;
      float top = height * 0.85F;
      float depth = height * 0.55F + radius * 0.1F;
      float[][][] rings = new float[8][seg][];

      for (int j = 0; j < seg; j++) {
         double a = (Math.PI * 2) * j / seg;
         float c = (float)Math.cos(a);
         float s = (float)Math.sin(a);
         float lobe = (float)Math.cos(6.0 * a);
         float star = radius * (0.31F + 0.06F * Math.signum(lobe) * (float)Math.pow(Math.abs(lobe), 0.35));
         float[][] profile = new float[][]{
            {0.0F, radius},
            {height * 0.45F, radius * 0.93F},
            {top, radius * 0.68F},
            {top, radius * 0.56F},
            {top, radius * 0.46F},
            {top, star},
            {top - depth, star * 0.9F},
            {top - depth * 1.05F, 0.0F}
         };

         for (int i = 0; i < 8; i++) {
            rings[i][j] = new float[]{x + c * profile[i][1], y + s * profile[i][1], zFace + dir * profile[i][0]};
         }
      }

      this.loftShade = 0.72F;
      this.loft(new float[][][]{rings[0], rings[1]}, null, null, (ix, j) -> material);
      this.loftShade = 1.0F;
      this.loft(new float[][][]{rings[1], rings[2]}, null, null, (ix, j) -> material);
      this.loft(new float[][][]{rings[2], rings[3]}, null, null, (ix, j) -> material);
      this.loftShade = 0.94F;
      this.loft(new float[][][]{rings[3], rings[4], rings[5]}, null, null, (ix, j) -> material);
      this.loftShade = 0.78F;
      this.loft(new float[][][]{rings[5], rings[6]}, null, null, (ix, j) -> 5);
      this.loftShade = 0.55F;
      this.loft(new float[][][]{rings[6], rings[7]}, null, null, (ix, j) -> 10);
      this.loftShade = 1.0F;
      int seed = Math.floorMod(Math.round(x * 97.0F) * 31 + Math.round(y * 89.0F) * 17 + Math.round(zFace * 13.0F), 9973);
      float[] up = new float[]{0.0F, 0.0F, dir};
      float lift = top + Math.max(0.002F, height * 0.012F);
      int count = 2 + seed % 2;
      long rng = seed * 6364136223846793005L + 1442695040888963407L;

      for (int k = 0; k < count; k++) {
         long var41 = rng * 6364136223846793005L + 1442695040888963407L;
         float u1 = (float)(var41 >>> 33 & 65535L) / 65535.0F;
         long var42 = var41 * 6364136223846793005L + 1442695040888963407L;
         float u2 = (float)(var42 >>> 33 & 65535L) / 65535.0F;
         rng = var42 * 6364136223846793005L + 1442695040888963407L;
         float u3 = (float)(rng >>> 33 & 65535L) / 65535.0F;
         float a0 = (float)((Math.PI * 2) * (u1 + (float)k / count));
         float span = (0.3F + 0.6F * u2) * (u3 > 0.5F ? 1.0F : -1.0F);
         float r0 = radius * (0.5F + 0.12F * u3);
         float r1 = radius * (0.62F - 0.14F * u2);
         float ax = x + (float)Math.cos(a0) * r0;
         float ay = y + (float)Math.sin(a0) * r0;
         float bx = x + (float)Math.cos(a0 + span) * r1;
         float by = y + (float)Math.sin(a0 + span) * r1;
         float dx = bx - ax;
         float dy = by - ay;
         float len = (float)Math.sqrt(dx * dx + dy * dy);
         if (!(len < 1.0E-5F)) {
            float w = radius * 0.012F;
            float px = -dy / len * w;
            float py = dx / len * w;
            float zz = zFace + dir * lift;
            this.quad(
               new float[]{ax + px, ay + py, zz},
               new float[]{bx + px * 0.3F, by + py * 0.3F, zz},
               new float[]{bx - px * 0.3F, by - py * 0.3F, zz},
               new float[]{ax - px, ay - py, zz},
               up,
               up,
               up,
               up,
               14,
               1.15F
            );
         }
      }
   }

   void hole(float x, float y, float zFace, float dir, float radius) {
      int seg = 12;
      float[][] ring = new float[seg][];

      for (int j = 0; j < seg; j++) {
         double a = (Math.PI * 2) * j / seg;
         ring[j] = new float[]{x + (float)Math.cos(a) * radius, y + (float)Math.sin(a) * radius, zFace + dir * 0.012F};
      }

      this.cap(ring, new float[]{0.0F, 0.0F, dir}, 4);
   }

   void disc(float x0, float x1, float cy, float cz, float ry, float rz, float exponent, int segments, int rimMaterial, int faceMaterial) {
      float[][] a = new float[segments][];
      float[][] b = new float[segments][];
      float[][] ai = new float[segments][];
      float[][] bi = new float[segments][];

      for (int j = 0; j < segments; j++) {
         float[] e = superellipse((float)((Math.PI * 2) * j / segments), ry, rz, exponent);
         a[j] = new float[]{x0, cy + e[0], cz + e[1]};
         b[j] = new float[]{x1, cy + e[0], cz + e[1]};
         float[] f = superellipse((float)((Math.PI * 2) * j / segments), ry * 0.8F, rz * 0.8F, exponent);
         ai[j] = new float[]{x0, cy + f[0], cz + f[1]};
         bi[j] = new float[]{x1, cy + f[0], cz + f[1]};
      }

      this.loft(new float[][][]{a, b}, null, null, (i, jx) -> rimMaterial);
      float[] back = new float[]{-1.0F, 0.0F, 0.0F};
      float[] front = new float[]{1.0F, 0.0F, 0.0F};

      for (int j = 0; j < segments; j++) {
         int k = (j + 1) % segments;
         this.quad(a[j], ai[j], ai[k], a[k], back, back, back, back, rimMaterial, 1.0F);
         this.quad(b[j], bi[j], bi[k], b[k], front, front, front, front, rimMaterial, 1.0F);
      }

      this.cap(ai, back, faceMaterial);
      this.cap(bi, front, faceMaterial);
   }

   void blade(int stations, float centreZ, CsgoKnifeShape.BladeStation shape, CsgoKnifeShape.Paint bands, float[] tip, float[] baseNormal, int baseMaterial) {
      int side = 4;
      int m = side * 2;
      float[][][] rings = new float[stations + (tip != null ? 2 : 1)][m][];

      for (int i = 0; i <= stations; i++) {
         float[] s = shape.at((float)i / stations);
         float[] hs = new float[side];
         float[] hz = new float[side];
         hs[0] = s[4];
         hz[0] = s[8];
         hs[1] = s[5];
         hz[1] = s[9];

         for (int q = 1; q <= 0; q++) {
            float f = q / 1.0F;
            hs[1 + q] = s[5] + (s[6] - s[5]) * f;
            hz[1 + q] = s[9] + (s[10] - s[9]) * f;
         }

         hs[2] = s[6];
         hz[2] = s[10];

         for (int q = 1; q <= 0; q++) {
            float f = q / 1.0F;
            hs[2 + q] = s[6] + (s[7] - s[6]) * f;
            hz[2 + q] = s[10] + (s[11] - s[10]) * f;
         }

         hs[side - 1] = s[7];
         hz[side - 1] = s[11];

         for (int q = 0; q < side; q++) {
            float px = s[0] + s[2] * hs[q];
            float py = s[1] + s[3] * hs[q];
            rings[i][q] = new float[]{px, py, centreZ + hz[q]};
            rings[i][m - 1 - q] = new float[]{px, py, centreZ - hz[q]};
         }
      }

      if (tip != null) {
         for (int j = 0; j < m; j++) {
            rings[stations + 1][j] = new float[]{tip[0], tip[1], centreZ};
         }
      }

      boolean[] hard = new boolean[m];

      for (int q : new int[]{0, 1, 2, side - 1}) {
         hard[q] = true;
         hard[m - 1 - q] = true;
      }

      this.loft(rings, hard, null, (i, j) -> bands.at(i, bandOf(j, side)));
      if (baseNormal != null) {
         this.cap(rings[0], baseNormal, baseMaterial);
      }
   }

   private static int bandOf(int strip, int side) {
      int m = side * 2;
      if (strip == side - 1) {
         return 3;
      } else if (strip == m - 1) {
         return 4;
      } else {
         int s = strip < side - 1 ? strip : m - 2 - strip;
         return s == 0 ? 0 : (s >= 2 ? 2 : 1);
      }
   }

   interface BladeStation {
      float[] at(float var1);
   }

   interface Paint {
      int at(int var1, int var2);
   }

   interface TubeStation {
      float[] at(float var1);
   }
}
