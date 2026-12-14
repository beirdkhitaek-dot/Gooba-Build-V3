package ru.avdeeeeeva.module.impl.render.inspect;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack.Entry;

@Environment(EnvType.CLIENT)
final class GkmModel {
   static final int RECORD = 40;
   final GkmModel.Part[] parts;
   final Identifier base;
   final Identifier orm;
   final Identifier normal;
   private static final int BINS = 20;
   private static float[] RICASSO;
   private static float CUT = Float.NaN;
   private static float CLAW_END = Float.NaN;
   private static final boolean[] KARAMBIT_BINS = karambit();

   private GkmModel(GkmModel.Part[] parts, Identifier base, Identifier orm, Identifier normal) {
      this.parts = parts;
      this.base = base;
      this.orm = orm;
      this.normal = normal;
   }

   GkmModel.Part part(String name) {
      for (GkmModel.Part p : this.parts) {
         if (p.name.equals(name)) {
            return p;
         }
      }

      throw new IllegalArgumentException("no part " + name);
   }

   static GkmModel load(String name) {
      String path = "/assets/goobaa/models/knife/" + name + ".gkm";

      try {
         GkmModel var69;
         try (InputStream in = GkmModel.class.getResourceAsStream(path)) {
            if (in == null) {
               throw new IOException("missing " + path);
            }

            ByteBuffer b = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
            if (b.getInt() != 827149127) {
               throw new IOException("not a knife model: " + path);
            }

            int count = b.getInt();
            int flags = b.getInt();
            Identifier base = (flags & 1) != 0 ? Identifier.of("goobaa", "textures/knife/" + name + "_base.png") : null;
            Identifier orm = (flags & 2) != 0 ? Identifier.of("goobaa", "textures/knife/" + name + "_orm.png") : null;
            Identifier normal = (flags & 4) != 0 ? Identifier.of("goobaa", "textures/knife/" + name + "_normal.png") : null;
            GkmModel.Part[] parts = new GkmModel.Part[count];
            float bladeFrom = Float.MAX_VALUE;
            float bladeTo = -Float.MAX_VALUE;
            int[] start = new int[count];
            boolean[] hasBlade = new boolean[count];
            double plainSum = 0.0;
            int plainCount = 0;

            for (int p = 0; p < count; p++) {
               byte[] nb = new byte[b.get() & 255];
               b.get(nb);
               float px = b.getFloat();
               float py = b.getFloat();
               float pz = b.getFloat();
               int verts = b.getInt();
               int indices = b.getInt();
               start[p] = b.position();

               for (int v = 0; v < verts; v++) {
                  int at = start[p] + v * 40;
                  if ((b.get(at + 39) & 1) == 0) {
                     plainSum += b.getFloat(at);
                     plainCount++;
                  }

                  if ((b.get(at + 39) & 1) != 0) {
                     hasBlade[p] = true;
                     float x = b.getFloat(at);
                     bladeFrom = Math.min(bladeFrom, x);
                     bladeTo = Math.max(bladeTo, x);
                  }
               }

               b.position(start[p] + verts * 40 + indices * 4);
               parts[p] = new GkmModel.Part(new String(nb, StandardCharsets.UTF_8), px, py, pz, verts, indices);
            }

            if (bladeFrom == Float.MAX_VALUE) {
               bladeFrom = 0.0F;
               bladeTo = 1.0F;
            }

            int below = 0;
            int above = 0;

            for (int p = 0; p < count; p++) {
               int verts = parts[p].verts;

               for (int v = 0; v < verts; v++) {
                  int atx = start[p] + v * 40;
                  if ((b.get(atx + 39) & 1) == 0) {
                     float x = b.getFloat(atx);
                     if (x < bladeFrom) {
                        below++;
                     } else if (x > bladeTo) {
                        above++;
                     }
                  }
               }
            }

            boolean tipAtMax = below >= above;
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;

            for (int p = 0; p < count; p++) {
               for (int vx = 0; vx < parts[p].verts; vx++) {
                  float x = b.getFloat(start[p] + vx * 40);
                  lo = Math.min(lo, x);
                  hi = Math.max(hi, x);
               }
            }

            float cell = Math.max(1.0E-4F, (hi - lo) * 0.02F);
            boolean[] bladeBins = count == 1 ? (name.equals("pack_talon") ? KARAMBIT_BINS : bladeBins(b, start[0], parts[0].verts, lo, hi)) : null;
            Set<Long> bladeCells = new HashSet<>();

            for (int p = 0; p < count; p++) {
               for (int vx = 0; vx < parts[p].verts; vx++) {
                  int atx = start[p] + vx * 40;
                  if ((b.get(atx + 39) & 1) != 0) {
                     bladeCells.add(cellKey(b.getFloat(atx), b.getFloat(atx + 4), b.getFloat(atx + 8), cell));
                  }
               }
            }

            RICASSO = null;
            CUT = name.equals("pack_tactical") ? lo + (hi - lo) * 0.455F : Float.NaN;
            if (name.equals("pack_skeleton")) {
               CUT = -Float.MAX_VALUE;
            }

            CLAW_END = name.equals("pack_talon") ? lo + (hi - lo) * 0.4F : Float.NaN;
            if (bladeBins != null && !name.equals("pack_talon") && Float.isNaN(CUT)) {
               int edge = -1;
               int next = -1;

               for (int k = 0; k + 1 < 20; k++) {
                  if (bladeBins[k] && !bladeBins[k + 1]) {
                     edge = k;
                     next = k + 1;
                  } else if (!bladeBins[k] && bladeBins[k + 1] && edge < 0) {
                     edge = k + 1;
                     next = k;
                  }
               }

               if (edge >= 0) {
                  float[] box = new float[]{Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, next};

                  for (int vxx = 0; vxx < parts[0].verts; vxx++) {
                     int atx = start[0] + vxx * 40;
                     int kx = Math.min(19, Math.max(0, (int)((b.getFloat(atx) - lo) / Math.max(1.0E-5F, hi - lo) * 20.0F)));
                     int prev = edge + (edge > next ? 1 : -1);
                     if (kx == edge || kx == prev) {
                        float y = b.getFloat(atx + 4);
                        float z = b.getFloat(atx + 8);
                        box[0] = Math.min(box[0], y);
                        box[1] = Math.max(box[1], y);
                        box[2] = Math.min(box[2], z);
                        box[3] = Math.max(box[3], z);
                     }
                  }

                  if (box[0] <= box[1]) {
                     float my = (box[1] - box[0]) * 0.3F;
                     boolean bladeLow = edge < next;
                     float guard = bladeLow ? Float.MAX_VALUE : -Float.MAX_VALUE;

                     for (int vxxx = 0; vxxx < parts[0].verts; vxxx++) {
                        int atx = start[0] + vxxx * 40;
                        float x = b.getFloat(atx);
                        int kx = Math.min(19, Math.max(0, (int)((x - lo) / Math.max(1.0E-5F, hi - lo) * 20.0F)));
                        if (kx == next) {
                           float y = b.getFloat(atx + 4);
                           if (!(y > box[0] - my) || !(y < box[1] + my)) {
                              guard = bladeLow ? Math.min(guard, x) : Math.max(guard, x);
                           }
                        }
                     }

                     float[] full = Arrays.copyOf(box, 7);
                     full[5] = Math.abs(guard) == Float.MAX_VALUE ? Float.NaN : guard;
                     full[6] = bladeLow ? 1.0F : -1.0F;
                     RICASSO = full;
                  }
               }
            }

            for (int p = 0; p < count; p++) {
               parts[p].read(b, start[p], base, orm, normal, bladeFrom, bladeTo, hasBlade[p], count == 1, tipAtMax, bladeCells, cell, bladeBins, lo, hi);
            }

            double[] mid = new double[3];
            int all = 0;

            for (int p = 0; p < count; p++) {
               for (int vxxxx = 0; vxxxx < parts[p].verts; vxxxx++) {
                  int atx = start[p] + vxxxx * 40;

                  for (int kx = 0; kx < 3; kx++) {
                     mid[kx] += b.getFloat(atx + kx * 4);
                  }

                  all++;
               }
            }

            float shared = 0.0F;

            for (int p = 0; p < count; p++) {
               GpuMesh m = parts[p].mesh;
               if (m.faceAxis >= 0 && all != 0) {
                  if (shared == 0.0F) {
                     shared = m.faceMid >= mid[m.faceAxis] / all ? 1.0F : -1.0F;
                  }

                  m.outerSign = shared;
               }
            }

            var69 = new GkmModel(parts, base, orm, normal);
         }

         return var69;
      } catch (IOException var38) {
         throw new IllegalStateException(var38);
      }
   }

   private static boolean[] karambit() {
      boolean[] b = new boolean[20];

      for (int k = 0; k < 20; k++) {
         b[k] = k >= 19;
      }

      return b;
   }

   static boolean[] bladeBins(ByteBuffer b, int start, int verts, float lo, float hi) {
      int[] marked = new int[20];
      int[] plain = new int[20];

      for (int v = 0; v < verts; v++) {
         int at = start + v * 40;
         int k = Math.min(19, Math.max(0, (int)((b.getFloat(at) - lo) / Math.max(1.0E-5F, hi - lo) * 20.0F)));
         if ((b.get(at + 39) & 1) != 0) {
            marked[k]++;
         } else {
            plain[k]++;
         }
      }

      int bestFrom = -1;
      int bestTo = -1;
      int from = -1;

      for (int k = 0; k <= 20; k++) {
         boolean core = k < 20 && marked[k] > plain[k];
         if (core && from < 0) {
            from = k;
         }

         if (!core && from >= 0) {
            if (k - from > bestTo - bestFrom) {
               bestFrom = from;
               bestTo = k;
            }

            from = -1;
         }
      }

      if (bestFrom < 0) {
         return null;
      } else {
         int left = 0;
         int right = 0;

         for (int k = 0; k < bestFrom; k++) {
            left += plain[k];
         }

         for (int k = bestTo; k < 20; k++) {
            right += plain[k];
         }

         boolean[] blade = new boolean[20];
         if (right >= left) {
            for (int k = 0; k < bestTo; k++) {
               blade[k] = true;
            }
         } else {
            for (int k = bestFrom; k < 20; k++) {
               blade[k] = true;
            }
         }

         return blade;
      }
   }

   static long cellKey(float x, float y, float z, float cell) {
      long i = (long)Math.floor(x / cell) & 2097151L;
      long j = (long)Math.floor(y / cell) & 2097151L;
      long k = (long)Math.floor(z / cell) & 2097151L;
      return i << 42 | j << 21 | k;
   }

   static boolean nearBlade(Set<Long> cells, float x, float y, float z, float cell) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               if (cells.contains(cellKey(x + dx * cell, y + dy * cell, z + dz * cell, cell))) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   static final class Part {
      final String name;
      final float pivotX;
      final float pivotY;
      final float pivotZ;
      GpuMesh mesh;
      Identifier texture;
      private final int verts;
      private final int indices;
      private float[] pos;
      private float[] uv;
      private float[] nrm;
      private int[] color;
      private int[] idx;
      private boolean[] bladeV;
      private static final int TANG_SEGS = 64;
      private static final int TANG_VERTS = 258;
      private static final int TANG_INDICES = 768;
      private static final float TANG_R = 0.036F;

      Part(String name, float px, float py, float pz, int verts, int indices) {
         this.name = name;
         this.pivotX = px;
         this.pivotY = py;
         this.pivotZ = pz;
         this.verts = verts;
         this.indices = indices;
      }

      private void read(
         ByteBuffer b,
         int at,
         Identifier base,
         Identifier orm,
         Identifier normal,
         float bladeFrom,
         float bladeTo,
         boolean bladePart,
         boolean onePiece,
         boolean tipAtMax,
         Set<Long> bladeCells,
         float cell,
         boolean[] bladeBins,
         float lo,
         float hi
      ) {
         this.texture = base;
         GpuMesh.Builder g = new GpuMesh.Builder(this.verts + 258, this.indices + 768);
         this.pos = new float[this.verts * 3];
         this.uv = new float[this.verts * 2];
         this.nrm = new float[this.verts * 3];
         this.color = new int[this.verts];
         this.idx = new int[this.indices];
         this.bladeV = new boolean[this.verts];

         for (int v = 0; v < this.verts; v++) {
            int o = at + v * 40;
            float x = b.getFloat(o);
            float y = b.getFloat(o + 4);
            float z = b.getFloat(o + 8);
            float nx = b.getFloat(o + 12);
            float ny = b.getFloat(o + 16);
            float nz = b.getFloat(o + 20);
            float u = b.getFloat(o + 24);
            float w = b.getFloat(o + 28);
            int argb = (b.get(o + 35) & 255) << 24 | (b.get(o + 32) & 255) << 16 | (b.get(o + 33) & 255) << 8 | b.get(o + 34) & 255;
            int metal = b.get(o + 36) & 255;
            int rough = b.get(o + 37) & 255;
            int ao = b.get(o + 38) & 255;
            int flags = b.get(o + 39) & 255;
            float margin = (bladeTo - bladeFrom) * (onePiece ? 0.04F : 0.12F);
            if (tipAtMax) {
               boolean k = x >= bladeFrom + margin;
            } else {
               boolean var44 = x <= bladeTo - margin;
            }

            if (onePiece && bladeBins != null) {
               int k = Math.min(19, Math.max(0, (int)((x - lo) / Math.max(1.0E-5F, hi - lo) * 20.0F)));
               flags = bladeBins[k] ? flags | 1 : flags & -2;
               if (!Float.isNaN(GkmModel.CUT)) {
                  flags = x > GkmModel.CUT ? flags | 1 : flags & -2;
               }

               if (!Float.isNaN(GkmModel.CLAW_END)) {
                  boolean clawOrRing = x < GkmModel.CLAW_END || x > lo + (hi - lo) * 0.88F || Math.abs(nz) > 0.7F;
                  flags = clawOrRing && z >= -0.0075F && z <= 0.0085F ? flags | 1 : flags & -2;
               }

               float[] rc = GkmModel.RICASSO;
               if (rc != null && k == (int)rc[4]) {
                  float my = (rc[1] - rc[0]) * 0.04F;
                  float mz = (rc[3] - rc[2]) * 0.04F;
                  boolean beforeGuard = Float.isNaN(rc[5]) || (rc[6] > 0.0F ? x <= rc[5] + 0.004F : x >= rc[5] - 0.004F);
                  if (beforeGuard && Math.abs(nx) < 0.35F && y >= rc[0] - my && y <= rc[1] + my && z >= rc[2] - mz && z <= rc[3] + mz) {
                     flags |= 1;
                  }
               }
            } else if (onePiece) {
               if ((flags & 1) == 0 && GkmModel.nearBlade(bladeCells, x, y, z, cell)) {
                  flags |= 1;
               }
            } else if (bladePart) {
               flags |= 3;
            }

            this.pos[v * 3] = x;
            this.pos[v * 3 + 1] = y;
            this.pos[v * 3 + 2] = z;
            this.nrm[v * 3] = nx;
            this.nrm[v * 3 + 1] = ny;
            this.nrm[v * 3 + 2] = nz;
            this.uv[v * 2] = u;
            this.uv[v * 2 + 1] = w;
            this.color[v] = argb;
            this.bladeV[v] = (flags & 1) != 0;
            g.vertex(x, y, z, argb, u, w, metal, rough, ao, flags, nx, ny, nz);
         }

         int io = at + this.verts * 40;
         int kept = 0;

         for (int t = 0; t < this.indices; t += 3) {
            int a = b.getInt(io + t * 4);
            int c = b.getInt(io + t * 4 + 4);
            int d = b.getInt(io + t * 4 + 8);
            if (onePiece || !bladePart || !this.brokenBase(a, c, d)) {
               this.idx[kept] = a;
               this.idx[kept + 1] = c;
               this.idx[kept + 2] = d;
               kept += 3;
               g.triangle(a, c, d);
            }
         }

         if (kept < this.indices) {
            this.idx = Arrays.copyOf(this.idx, kept);
         }

         if (!onePiece && bladePart) {
            tang(g, this.pos);
         }

         this.mesh = g.build(base, orm, normal, bladeFrom, bladeTo);
      }

      private static void tang(GpuMesh.Builder g, float[] pos) {
         float zLo = Float.MAX_VALUE;
         float zHi = -Float.MAX_VALUE;

         for (int v = 0; v < pos.length / 3; v++) {
            float x = pos[v * 3];
            if (!(x < 0.06F) && !(x > 0.12F)) {
               zLo = Math.min(zLo, pos[v * 3 + 2]);
               zHi = Math.max(zHi, pos[v * 3 + 2]);
            }
         }

         if (!(zLo > zHi)) {
            int flags = 3;
            int white = -1;
            int top = g.vertex(0.0F, 0.0F, zHi, white, 0.5F, 0.5F, 140, 110, 255, flags, 0.0F, 0.0F, 1.0F);
            int bottom = g.vertex(0.0F, 0.0F, zLo, white, 0.5F, 0.5F, 140, 110, 255, flags, 0.0F, 0.0F, -1.0F);
            int[] ring = new int[256];

            for (int s = 0; s < 64; s++) {
               double a = s * 2.0 * Math.PI / 64.0;
               float c = (float)Math.cos(a);
               float sn = (float)Math.sin(a);
               float x = c * 0.036F;
               float y = sn * 0.036F;
               ring[s * 4] = g.vertex(x, y, zHi, white, 0.5F, 0.5F, 140, 110, 255, flags, 0.0F, 0.0F, 1.0F);
               ring[s * 4 + 1] = g.vertex(x, y, zLo, white, 0.5F, 0.5F, 140, 110, 255, flags, 0.0F, 0.0F, -1.0F);
               ring[s * 4 + 2] = g.vertex(x, y, zHi, white, 0.5F, 0.5F, 140, 110, 255, flags, c, sn, 0.0F);
               ring[s * 4 + 3] = g.vertex(x, y, zLo, white, 0.5F, 0.5F, 140, 110, 255, flags, c, sn, 0.0F);
            }

            for (int s = 0; s < 64; s++) {
               int n = (s + 1) % 64;
               g.triangle(top, ring[s * 4], ring[n * 4]);
               g.triangle(bottom, ring[n * 4 + 1], ring[s * 4 + 1]);
               g.triangle(ring[s * 4 + 2], ring[n * 4 + 3], ring[s * 4 + 3]);
               g.triangle(ring[s * 4 + 2], ring[n * 4 + 2], ring[n * 4 + 3]);
            }
         }
      }

      private boolean brokenBase(int a, int c, int d) {
         float[] p = this.pos;
         float maxX = Math.max(p[a * 3], Math.max(p[c * 3], p[d * 3]));
         if (maxX < 0.0F) {
            return true;
         } else if (maxX >= 0.04F) {
            return false;
         } else {
            float e0 = dist(p, a, c);
            float e1 = dist(p, c, d);
            float e2 = dist(p, d, a);
            float longest = Math.max(e0, Math.max(e1, e2));
            if (longest < 0.01F) {
               return false;
            } else {
               float ux = p[c * 3] - p[a * 3];
               float uy = p[c * 3 + 1] - p[a * 3 + 1];
               float uz = p[c * 3 + 2] - p[a * 3 + 2];
               float vx = p[d * 3] - p[a * 3];
               float vy = p[d * 3 + 1] - p[a * 3 + 1];
               float vz = p[d * 3 + 2] - p[a * 3 + 2];
               float cx = uy * vz - uz * vy;
               float cy = uz * vx - ux * vz;
               float cz = ux * vy - uy * vx;
               float twiceArea = (float)Math.sqrt(cx * cx + cy * cy + cz * cz);
               return twiceArea / longest / longest < 0.12F;
            }
         }
      }

      private static float dist(float[] p, int i, int j) {
         float dx = p[i * 3] - p[j * 3];
         float dy = p[i * 3 + 1] - p[j * 3 + 1];
         float dz = p[i * 3 + 2] - p[j * 3 + 2];
         return (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      }

      float[] positions() {
         return this.pos;
      }

      boolean[] bladeFlags() {
         return this.bladeV;
      }

      void emit(Entry pose, VertexConsumer out, int light) {
         for (int t = 0; t < this.idx.length; t += 3) {
            for (int k = 0; k < 4; k++) {
               int v = this.idx[t + Math.min(k, 2)];
               out.vertex(pose, this.pos[v * 3], this.pos[v * 3 + 1], this.pos[v * 3 + 2])
                  .color(this.color[v])
                  .texture(this.uv[v * 2], this.uv[v * 2 + 1])
                  .overlay(OverlayTexture.DEFAULT_UV)
                  .light(light)
                  .normal(pose, this.nrm[v * 3], this.nrm[v * 3 + 1], this.nrm[v * 3 + 2]);
            }
         }
      }
   }
}
