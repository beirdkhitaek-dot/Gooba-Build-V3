package ru.avdeeeeeva.module.impl.render.inspect;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
final class GpuMesh {
   static final int STRIDE = 36;
   static final int BLADE = 1;
   final int vertexCount;
   final int indexCount;
   final Identifier base;
   final Identifier orm;
   final Identifier normal;
   final float shineFrom;
   final float shineTo;
   float gripCode;
   float gripCentre;
   float gripHalf;
   float gripFrom;
   float gripTo;
   float stripeA0 = Float.NaN;
   float stripeA1;
   float stripeB0 = Float.NaN;
   float stripeB1;
   float curve0;
   float curve1;
   float curve2;
   float ringCode;
   final float[] gripMid = new float[3];
   int ringW;
   float screwL;
   float screwW;
   float screwR;
   int faceAxis = -1;
   float faceMid;
   float outerSign = 1.0F;
   boolean pommelAtMax;
   private ByteBuffer vertices;
   private ByteBuffer indices;
   private GpuBuffer vbo;
   private GpuBuffer ibo;

   GpuMesh(
      ByteBuffer vertices,
      int vertexCount,
      ByteBuffer indices,
      int indexCount,
      Identifier base,
      Identifier orm,
      Identifier normal,
      float shineFrom,
      float shineTo
   ) {
      this.vertices = vertices;
      this.vertexCount = vertexCount;
      this.indices = indices;
      this.indexCount = indexCount;
      this.base = base;
      this.orm = orm;
      this.normal = normal;
      this.shineFrom = shineFrom;
      this.shineTo = shineTo;
   }

   GpuBuffer vbo() {
      if (this.vbo == null) {
         this.upload();
      }

      return this.vbo;
   }

   GpuBuffer ibo() {
      if (this.ibo == null) {
         this.upload();
      }

      return this.ibo;
   }

   private void upload() {
      GpuDevice device = RenderSystem.getDevice();
      this.vbo = device.createBuffer(() -> "Goobaa knife vertices", 32, this.vertices);
      this.ibo = device.createBuffer(() -> "Goobaa knife indices", 64, this.indices);
      MemoryUtil.memFree(this.vertices);
      MemoryUtil.memFree(this.indices);
      this.vertices = null;
      this.indices = null;
   }

   void close() {
      if (this.vbo != null) {
         this.vbo.close();
      }

      if (this.ibo != null) {
         this.ibo.close();
      }

      if (this.vertices != null) {
         MemoryUtil.memFree(this.vertices);
      }

      if (this.indices != null) {
         MemoryUtil.memFree(this.indices);
      }

      this.vbo = this.ibo = null;
      this.vertices = this.indices = null;
   }

   static final class Builder {
      private ByteBuffer v;
      private ByteBuffer i;
      private int vertices;
      private int indices;
      private final float[] gripMin = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
      private final float[] gripMax = new float[]{-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
      private boolean anyBlade;
      private final double[] bladeSum = new double[3];
      private final double[] gripSum = new double[3];
      private int bladeN;
      private int gripN;

      Builder(int vertexCapacity, int indexCapacity) {
         this.v = MemoryUtil.memAlloc(vertexCapacity * 36).order(ByteOrder.LITTLE_ENDIAN);
         this.i = MemoryUtil.memAlloc(indexCapacity * 4).order(ByteOrder.LITTLE_ENDIAN);
      }

      int vertex(float x, float y, float z, int argb, float u, float w, int metal, int rough, int ao, int flags, float nx, float ny, float nz) {
         ByteBuffer b = this.v;
         if ((flags & 1) != 0) {
            this.anyBlade = true;
            this.bladeSum[0] = this.bladeSum[0] + x;
            this.bladeSum[1] = this.bladeSum[1] + y;
            this.bladeSum[2] = this.bladeSum[2] + z;
            this.bladeN++;
         } else {
            this.gripSum[0] = this.gripSum[0] + x;
            this.gripSum[1] = this.gripSum[1] + y;
            this.gripSum[2] = this.gripSum[2] + z;
            this.gripN++;
         }

         if ((flags & 1) == 0) {
            float[] p = new float[]{x, y, z};

            for (int k = 0; k < 3; k++) {
               this.gripMin[k] = Math.min(this.gripMin[k], p[k]);
               this.gripMax[k] = Math.max(this.gripMax[k], p[k]);
            }
         }

         b.putFloat(x).putFloat(y).putFloat(z);
         b.put((byte)(argb >> 16)).put((byte)(argb >> 8)).put((byte)argb).put((byte)(argb >>> 24));
         b.putFloat(u).putFloat(w);
         b.putShort((short)metal).putShort((short)rough);
         b.putShort((short)ao).putShort((short)flags);
         b.put(normalByte(nx)).put(normalByte(ny)).put(normalByte(nz)).put((byte)0);
         return this.vertices++;
      }

      void triangle(int a, int b, int c) {
         this.i.putInt(a).putInt(b).putInt(c);
         this.indices += 3;
      }

      GpuMesh build(Identifier base, Identifier orm, Identifier normal, float shineFrom, float shineTo) {
         this.v.flip();
         this.i.flip();
         GpuMesh mesh = new GpuMesh(this.v, this.vertices, this.i, this.indices, base, orm, normal, shineFrom, shineTo);
         if (!this.anyBlade && this.gripMin[0] <= this.gripMax[0]) {
            float[] ext = new float[3];

            for (int k = 0; k < 3; k++) {
               ext[k] = this.gripMax[k] - this.gripMin[k];
            }

            Integer[] order = new Integer[]{0, 1, 2};
            Arrays.sort(order, (ax, cx) -> Float.compare(ext[cx], ext[ax]));
            int l = order[0];
            float[] facing = this.facing();
            int a = order[1];
            int c = order[2];
            int t = facing[a] >= facing[c] ? a : c;
            mesh.faceAxis = t;
            mesh.faceMid = (float)(this.gripSum[t] / Math.max(1, this.gripN));
            int w = t == a ? c : a;
            mesh.gripCode = 1 + l + 4 * w;
            this.fitCurve(mesh, l, w);
            mesh.gripFrom = this.gripMin[l];
            mesh.gripTo = this.gripMax[l];
            this.findStripes(mesh, l, w);
            this.findBoss(mesh, l, w);
            this.markAcross(l, w);
         }

         if (this.anyBlade && this.gripN > 0 && this.bladeN > 0) {
            int rl = 0;

            for (int q = 1; q < 3; q++) {
               if (this.gripMax[q] - this.gripMin[q] > this.gripMax[rl] - this.gripMin[rl]) {
                  rl = q;
               }
            }

            mesh.ringCode = 1 + rl;
            mesh.gripFrom = this.gripMin[rl];
            mesh.gripTo = this.gripMax[rl];
            mesh.pommelAtMax = this.gripSum[rl] / this.gripN > this.bladeSum[rl] / this.bladeN;

            for (int qx = 0; qx < 3; qx++) {
               mesh.gripMid[qx] = (this.gripMin[qx] + this.gripMax[qx]) * 0.5F;
            }

            float[] facing = this.facing();
            int a = (rl + 1) % 3;
            int c = (rl + 2) % 3;
            int t = facing[a] >= facing[c] ? a : c;
            mesh.ringW = t == a ? c : a;
            this.fitCurve(mesh, rl, mesh.ringW);
         }

         return mesh;
      }

      private void findStripes(GpuMesh mesh, int l, int w) {
         int bins = 40;
         float from = this.gripMin[l];
         float span = Math.max(1.0E-5F, this.gripMax[l] - from);
         float half = mesh.gripHalf;
         int[] inner = new int[bins];
         ByteBuffer b = this.v;

         for (int n = 0; n < this.vertices; n++) {
            int o = n * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               float lp = b.getFloat(o + l * 4);
               float centre = mesh.curve0 + mesh.curve1 * lp + mesh.curve2 * lp * lp;
               if (!(Math.abs(b.getFloat(o + w * 4) - centre) / half >= 0.45F)) {
                  int k = Math.min(bins - 1, Math.max(0, (int)((b.getFloat(o + l * 4) - from) / span * bins)));
                  inner[k]++;
               }
            }
         }

         List<int[]> runs = new ArrayList<>();
         int start = -1;

         for (int k = 0; k <= bins; k++) {
            boolean clean = k < bins && inner[k] < 100;
            if (clean && start < 0) {
               start = k;
            }

            if (!clean && start >= 0) {
               int a = start;
               int e = k - 1;
               if (start == 0) {
                  a = start + 2;
               }

               if (e == bins - 1) {
                  e -= 2;
               }

               if (e - a + 1 >= 2) {
                  runs.add(new int[]{a, e});
               }

               start = -1;
            }
         }

         runs.sort((x, y) -> y[1] - y[0] - (x[1] - x[0]));
         float bin = span / bins;
         if (runs.size() > 0) {
            mesh.stripeA0 = from + (runs.get(0)[0] + 0.3F) * bin;
            mesh.stripeA1 = from + (runs.get(0)[1] + 0.7F) * bin;
         }

         if (runs.size() > 1) {
            mesh.stripeB0 = from + (runs.get(1)[0] + 0.3F) * bin;
            mesh.stripeB1 = from + (runs.get(1)[1] + 0.7F) * bin;
         }
      }

      private float[] facing() {
         float[] s = new float[3];
         int n = 0;
         ByteBuffer b = this.v;

         for (int k = 0; k < this.vertices; k++) {
            int o = k * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               for (int ax = 0; ax < 3; ax++) {
                  s[ax] += Math.abs(b.get(o + 32 + ax) / 127.0F);
               }

               n++;
            }
         }

         if (n > 0) {
            for (int ax = 0; ax < 3; ax++) {
               s[ax] /= n;
            }
         }

         return s;
      }

      private void fitCurve(GpuMesh mesh, int l, int w) {
         int bins = 24;
         float from = this.gripMin[l];
         float span = Math.max(1.0E-5F, this.gripMax[l] - from);
         float[] lo = new float[bins];
         float[] hi = new float[bins];
         Arrays.fill(lo, Float.MAX_VALUE);
         Arrays.fill(hi, -Float.MAX_VALUE);
         ByteBuffer b = this.v;

         for (int n = 0; n < this.vertices; n++) {
            int o = n * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               int k = Math.min(bins - 1, Math.max(0, (int)((b.getFloat(o + l * 4) - from) / span * bins)));
               float c = b.getFloat(o + w * 4);
               lo[k] = Math.min(lo[k], c);
               hi[k] = Math.max(hi[k], c);
            }
         }

         double s0 = 0.0;
         double s1 = 0.0;
         double s2 = 0.0;
         double s3 = 0.0;
         double s4 = 0.0;
         double t0 = 0.0;
         double t1 = 0.0;
         double t2 = 0.0;
         double halfSum = 0.0;
         int used = 0;

         for (int k = 0; k < bins; k++) {
            if (!(lo[k] > hi[k])) {
               double x = from + (k + 0.5) * span / bins;
               double y = (lo[k] + hi[k]) * 0.5;
               s0++;
               s1 += x;
               s2 += x * x;
               s3 += x * x * x;
               s4 += x * x * x * x;
               t0 += y;
               t1 += x * y;
               t2 += x * x * y;
               halfSum += (hi[k] - lo[k]) * 0.5;
               used++;
            }
         }

         if (used < 3) {
            mesh.curve0 = (this.gripMin[w] + this.gripMax[w]) * 0.5F;
            mesh.gripHalf = Math.max(1.0E-4F, (this.gripMax[w] - this.gripMin[w]) * 0.5F);
         } else {
            double[][] m = new double[][]{{s0, s1, s2, t0}, {s1, s2, s3, t1}, {s2, s3, s4, t2}};

            for (int i = 0; i < 3; i++) {
               int p = i;

               for (int r = i + 1; r < 3; r++) {
                  if (Math.abs(m[r][i]) > Math.abs(m[p][i])) {
                     p = r;
                  }
               }

               double[] tmp = m[i];
               m[i] = m[p];
               m[p] = tmp;

               for (int rx = 0; rx < 3; rx++) {
                  if (rx != i && m[i][i] != 0.0) {
                     double f = m[rx][i] / m[i][i];

                     for (int c = i; c < 4; c++) {
                        m[rx][c] = m[rx][c] - f * m[i][c];
                     }
                  }
               }
            }

            mesh.curve0 = (float)(m[0][3] / m[0][0]);
            mesh.curve1 = (float)(m[1][3] / m[1][1]);
            mesh.curve2 = (float)(m[2][3] / m[2][2]);
            mesh.gripHalf = (float)Math.max(1.0E-4, halfSum / used);
         }
      }

      private void findBoss(GpuMesh mesh, int l, int w) {
         float r = mesh.gripHalf;
         float lo = Float.MAX_VALUE;
         float hi = -Float.MAX_VALUE;
         ByteBuffer b = this.v;

         for (int n = 0; n < this.vertices; n++) {
            int o = n * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               float lp = b.getFloat(o + l * 4);
               if (!(lp < this.gripMax[l] - 2.0F * r)) {
                  float c = b.getFloat(o + w * 4);
                  lo = Math.min(lo, c);
                  hi = Math.max(hi, c);
               }
            }
         }

         mesh.screwL = this.gripMax[l] - r;
         mesh.screwW = lo <= hi ? (lo + hi) * 0.5F : mesh.curve0 + mesh.curve1 * mesh.screwL + mesh.curve2 * mesh.screwL * mesh.screwL;
         mesh.screwR = lo <= hi ? Math.min(r, (hi - lo) * 0.5F) : r;
      }

      private float sliceWidth(int l, int axis) {
         int bins = 24;
         float from = this.gripMin[l];
         float span = Math.max(1.0E-5F, this.gripMax[l] - from);
         float[] lo = new float[bins];
         float[] hi = new float[bins];
         Arrays.fill(lo, Float.MAX_VALUE);
         Arrays.fill(hi, -Float.MAX_VALUE);
         ByteBuffer b = this.v;

         for (int n = 0; n < this.vertices; n++) {
            int o = n * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               int k = Math.min(bins - 1, Math.max(0, (int)((b.getFloat(o + l * 4) - from) / span * bins)));
               float c = b.getFloat(o + axis * 4);
               lo[k] = Math.min(lo[k], c);
               hi[k] = Math.max(hi[k], c);
            }
         }

         float sum = 0.0F;
         int used = 0;

         for (int k = 0; k < bins; k++) {
            if (lo[k] <= hi[k]) {
               sum += hi[k] - lo[k];
               used++;
            }
         }

         return used == 0 ? 0.0F : sum / used;
      }

      private void markAcross(int l, int w) {
         int bins = 24;
         float from = this.gripMin[l];
         float span = Math.max(1.0E-5F, this.gripMax[l] - from);
         float[] lo = new float[bins];
         float[] hi = new float[bins];
         Arrays.fill(lo, Float.MAX_VALUE);
         Arrays.fill(hi, -Float.MAX_VALUE);
         ByteBuffer b = this.v;

         for (int n = 0; n < this.vertices; n++) {
            int o = n * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               int k = Math.min(bins - 1, Math.max(0, (int)((b.getFloat(o + l * 4) - from) / span * bins)));
               float c = b.getFloat(o + w * 4);
               lo[k] = Math.min(lo[k], c);
               hi[k] = Math.max(hi[k], c);
            }
         }

         for (int nx = 0; nx < this.vertices; nx++) {
            int o = nx * 36;
            if ((b.getShort(o + 30) & 1) == 0) {
               int k = Math.min(bins - 1, Math.max(0, (int)((b.getFloat(o + l * 4) - from) / span * bins)));
               if (!(lo[k] > hi[k])) {
                  float mid = (lo[k] + hi[k]) * 0.5F;
                  float half = Math.max(1.0E-5F, (hi[k] - lo[k]) * 0.5F);
                  float d = Math.min(1.0F, Math.abs(b.getFloat(o + w * 4) - mid) / half);
                  b.put(o + 15, (byte)Math.round(26.0F + d * 229.0F));
               }
            }
         }
      }

      private static byte normalByte(float n) {
         return (byte)Math.round(Math.max(-1.0F, Math.min(1.0F, n)) * 127.0F);
      }
   }
}
