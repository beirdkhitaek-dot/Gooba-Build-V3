package ru.avdeeeeeva.module.impl.render.inspect;

import java.util.Arrays;
import java.util.BitSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class CsgoKnifeMesh {
   private static final float SHINE_WIDTH = 2.6F;
   private static final float SHINE_BOOST = 1.5F;
   private static final float WIPE_FRONT = 1.5F;
   private static final float GLOW_ALPHA = 0.85F;
   private static final float GLINT_UV = 0.09F;
   private final float[] pos;
   private final float[] normal;
   private final byte[] material;
   private final float[] tone;
   private final int quads;
   private final float shineFrom;
   private final float shineTo;
   private final float[] vertexNormal;
   private float[] ao;
   private static final float[][] AO_DIRS = aoDirections(32);
   private GpuMesh gpu;
   private long gpuKey;
   private int[] gpuPalette;
   private static final Vector3f KEY_LIGHT = new Vector3f(0.35F, 0.85F, 0.4F).normalize();
   private int[] cColor;
   private float[] cU;
   private float[] cV;
   private float[] cBase;
   private long cKey = Long.MIN_VALUE;
   private int[] cPalette;
   static volatile int finish;
   static volatile double designClock;
   static volatile int energyColor = 16747546;
   static final int ENERGY = 9;
   static final int GUNMETAL = 10;
   static final int CARBON = 11;
   static final int RED = 12;
   static final int RAYSKIN = 13;
   static final int SCRATCH = 14;
   private float detail = 0.5F;
   static final ThreadLocal<int[]> JOB_COLOUR = new ThreadLocal<>();
   private static final int[] DESIGN_COLOURS = new int[]{14685228, 16727450, 9055208, 2055167, 1362100, 1492053, 16742938, 15906079};
   static volatile int customColour;
   static volatile boolean wholeKnife;
   static volatile boolean chromeFinish;
   static final int CHROME = 13488857;
   static volatile int seed;
   private static final int HALO_SHELLS = 3;
   private static final float HALO_BEHIND = 0.12F;

   private CsgoKnifeMesh(float[] pos, float[] normal, byte[] material, float[] tone, int quads, float shineFrom, float shineTo) {
      this(pos, normal, null, material, tone, quads, shineFrom, shineTo);
   }

   private CsgoKnifeMesh(float[] pos, float[] normal, float[] vertexNormal, byte[] material, float[] tone, int quads, float shineFrom, float shineTo) {
      this.pos = pos;
      this.normal = normal;
      this.vertexNormal = vertexNormal;
      this.material = material;
      this.tone = tone;
      this.quads = quads;
      this.shineFrom = shineFrom;
      this.shineTo = shineTo;
   }

   static CsgoKnifeMesh smooth(float[] pos, float[] vertexNormal, byte[] material, float[] tone, int quads, float shineFrom, float shineTo) {
      float[] faceNormal = new float[quads * 3];

      for (int q = 0; q < quads; q++) {
         float x = 0.0F;
         float y = 0.0F;
         float z = 0.0F;

         for (int v = 0; v < 4; v++) {
            x += vertexNormal[q * 12 + v * 3];
            y += vertexNormal[q * 12 + v * 3 + 1];
            z += vertexNormal[q * 12 + v * 3 + 2];
         }

         float len = (float)Math.sqrt(x * x + y * y + z * z);
         if (len < 1.0E-6F) {
            len = 1.0F;
         }

         faceNormal[q * 3] = x / len;
         faceNormal[q * 3 + 1] = y / len;
         faceNormal[q * 3 + 2] = z / len;
      }

      CsgoKnifeMesh mesh = new CsgoKnifeMesh(pos, faceNormal, vertexNormal, material, tone, quads, shineFrom, shineTo);
      mesh.ao = ambientOcclusion(pos, vertexNormal, quads);
      return mesh;
   }

   private float gripShading(int q, int k, float x, float y, float z) {
      if (this.vertexNormal == null) {
         return 1.0F;
      } else {
         int i = k * 3;
         float nx = this.vertexNormal[i];
         float ny = this.vertexNormal[i + 1];
         float nz = this.vertexNormal[i + 2];
         float shade = 1.0F;
         if (this.ao != null) {
            float open = this.ao[k];
            shade *= 0.55F + 0.45F * open * open;
         }

         float fx = this.normal[q * 3];
         float fy = this.normal[q * 3 + 1];
         float fz = this.normal[q * 3 + 2];
         float edge = 1.0F - Math.abs(nx * fx + ny * fy + nz * fz);
         shade *= 1.0F + 0.35F * Math.min(1.0F, edge * 2.5F);
         float grain = valueNoise(x * 4.3F + z * 2.9F, y * 4.3F - z * 3.7F);
         shade *= 0.9F + 0.14F * grain;
         return shade * (0.92F + 0.1F * ny);
      }
   }

   private static float[][] aoDirections(int n) {
      float[][] d = new float[n][];
      double golden = Math.PI * (3.0 - Math.sqrt(5.0));

      for (int i = 0; i < n; i++) {
         double y = 1.0 - 2.0 * (i + 0.5) / n;
         double r = Math.sqrt(1.0 - y * y);
         d[i] = new float[]{(float)(Math.cos(golden * i) * r), (float)y, (float)(Math.sin(golden * i) * r)};
      }

      return d;
   }

   private static float[] ambientOcclusion(float[] pos, float[] vn, int quads) {
      int verts = quads * 4;
      float minX = Float.MAX_VALUE;
      float minY = Float.MAX_VALUE;
      float minZ = Float.MAX_VALUE;
      float maxX = -Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;
      float maxZ = -Float.MAX_VALUE;

      for (int v = 0; v < verts; v++) {
         float x = pos[v * 3];
         float y = pos[v * 3 + 1];
         float z = pos[v * 3 + 2];
         minX = Math.min(minX, x);
         maxX = Math.max(maxX, x);
         minY = Math.min(minY, y);
         maxY = Math.max(maxY, y);
         minZ = Math.min(minZ, z);
         maxZ = Math.max(maxZ, z);
      }

      float extent = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
      float cell = Math.max(extent / 120.0F, 0.05F);
      float pad = cell * 10.0F;
      minX -= pad;
      minY -= pad;
      minZ -= pad;
      int nx = (int)((maxX - minX + pad) / cell) + 2;
      int ny = (int)((maxY - minY + pad) / cell) + 2;
      int nz = (int)((maxZ - minZ + pad) / cell) + 2;
      BitSet grid = new BitSet(nx * ny * nz);

      for (int q = 0; q < quads; q++) {
         int o = q * 12;
         float ux = pos[o + 3] - pos[o];
         float uy = pos[o + 4] - pos[o + 1];
         float uz = pos[o + 5] - pos[o + 2];
         float wx = pos[o + 9] - pos[o];
         float wy = pos[o + 10] - pos[o + 1];
         float wz = pos[o + 11] - pos[o + 2];
         float lu = (float)Math.sqrt(ux * ux + uy * uy + uz * uz);
         float lw = (float)Math.sqrt(wx * wx + wy * wy + wz * wz);
         float cx = pos[o + 6] - pos[o + 9];
         float cy = pos[o + 7] - pos[o + 10];
         float cz = pos[o + 8] - pos[o + 11];
         lu = Math.max(lu, (float)Math.sqrt(cx * cx + cy * cy + cz * cz));
         int su = Math.min(64, (int)(lu / cell * 1.5F) + 1);
         int sw = Math.min(64, (int)(lw / cell * 1.5F) + 1);

         for (int a = 0; a <= su; a++) {
            float s = (float)a / su;

            for (int b = 0; b <= sw; b++) {
               float t = (float)b / sw;
               float px = 0.0F;
               float py = 0.0F;
               float pz = 0.0F;
               float[] wgt = new float[]{(1.0F - s) * (1.0F - t), s * (1.0F - t), s * t, (1.0F - s) * t};

               for (int c = 0; c < 4; c++) {
                  px += pos[o + c * 3] * wgt[c];
                  py += pos[o + c * 3 + 1] * wgt[c];
                  pz += pos[o + c * 3 + 2] * wgt[c];
               }

               int gx = (int)((px - minX) / cell);
               int gy = (int)((py - minY) / cell);
               int gz = (int)((pz - minZ) / cell);
               if (gx >= 0 && gy >= 0 && gz >= 0 && gx < nx && gy < ny && gz < nz) {
                  grid.set((gz * ny + gy) * nx + gx);
               }
            }
         }
      }

      float reach = cell * 9.0F;
      float[] ao = new float[verts];

      for (int v = 0; v < verts; v++) {
         float px = pos[v * 3];
         float py = pos[v * 3 + 1];
         float pz = pos[v * 3 + 2];
         float nxv = vn[v * 3];
         float nyv = vn[v * 3 + 1];
         float nzv = vn[v * 3 + 2];
         float total = 0.0F;
         float blocked = 0.0F;

         for (float[] d : AO_DIRS) {
            float facing = d[0] * nxv + d[1] * nyv + d[2] * nzv;
            if (!(facing < 0.2F)) {
               total += facing;
               float ox = px + nxv * cell * 1.8F;
               float oy = py + nyv * cell * 1.8F;
               float oz = pz + nzv * cell * 1.8F;

               for (float t = cell; t <= reach; t += cell * 0.9F) {
                  int gx = (int)((ox + d[0] * t - minX) / cell);
                  int gy = (int)((oy + d[1] * t - minY) / cell);
                  int gz = (int)((oz + d[2] * t - minZ) / cell);
                  if (gx < 0 || gy < 0 || gz < 0 || gx >= nx || gy >= ny || gz >= nz) {
                     break;
                  }

                  if (grid.get((gz * ny + gy) * nx + gx)) {
                     float near = 1.0F - t / reach;
                     blocked += facing * (0.35F + 0.65F * near);
                     break;
                  }
               }
            }
         }

         float occluded = total > 0.0F ? blocked / total : 0.0F;
         ao[v] = Math.max(0.42F, 1.0F - 0.75F * occluded);
      }

      return ao;
   }

   GpuMesh gpu(int[] palette) {
      if (this.vertexNormal != null) {
         this.prepare(palette);
      }

      long key = (long)finish << 48 ^ (long)seed << 24 ^ energyColor;
      if (this.gpu != null && this.gpuKey == key && this.gpuPalette == palette) {
         return this.gpu;
      } else {
         if (this.gpu != null) {
            this.gpu.close();
         }

         GpuMesh.Builder g = new GpuMesh.Builder(this.quads * 4, this.quads * 6);

         for (int q = 0; q < this.quads; q++) {
            int mat = this.material[q];
            boolean metal = CsgoKnifeMaterial.metallic(mat) || mat == 10 || mat == 14 || mat == 9;
            boolean blade = CsgoKnifeMaterial.blade(mat) || mat == 9;
            int metalByte = metal ? 255 : 0;
            int rough = blade ? 70 : (metal ? 110 : 150);
            int first = -1;

            for (int v = 0; v < 4; v++) {
               int i = q * 12 + v * 3;
               int k = q * 4 + v;
               float nx;
               float ny;
               float nz;
               if (this.vertexNormal != null) {
                  nx = this.vertexNormal[i];
                  ny = this.vertexNormal[i + 1];
                  nz = this.vertexNormal[i + 2];
               } else {
                  nx = this.normal[q * 3];
                  ny = this.normal[q * 3 + 1];
                  nz = this.normal[q * 3 + 2];
               }

               int argb;
               float u;
               float w;
               if (this.vertexNormal != null) {
                  argb = tint(this.cColor[k], Math.min(1.0F, this.cBase[k]));
                  u = this.cU[k];
                  w = this.cV[k];
               } else {
                  argb = tint(mat < palette.length ? palette[mat] : -16777216, this.tone[q]);
                  u = 0.5F;
                  w = 0.99230766F;
               }

               int at = g.vertex(this.pos[i], this.pos[i + 1], this.pos[i + 2], argb, u, w, metalByte, rough, 255, blade ? 1 : 0, nx, ny, nz);
               if (v == 0) {
                  first = at;
               }
            }

            g.triangle(first, first + 1, first + 2);
            g.triangle(first, first + 2, first + 3);
         }

         this.gpu = g.build(null, null, null, this.shineFrom, this.shineTo);
         this.gpuKey = key;
         this.gpuPalette = palette;
         return this.gpu;
      }
   }

   void emit(Entry pose, VertexConsumer out, int[] palette, int light, CsgoKnifeMesh.Shine shine) {
      if (this.vertexNormal != null) {
         this.emitSmooth(pose, out, palette, light, shine);
      } else {
         boolean shining = shine.gain() > 0.004F;

         for (int q = 0; q < this.quads; q++) {
            int mat = this.material[q];
            int argb = palette[mat];
            boolean lit = shining && (shine.tail() > 0.0F ? CsgoKnifeMaterial.blade(mat) : CsgoKnifeMaterial.metallic(mat));
            float nx = this.normal[q * 3];
            float ny = this.normal[q * 3 + 1];
            float nz = this.normal[q * 3 + 2];

            for (int v = 0; v < 4; v++) {
               int p = q * 12 + v * 3;
               float x = this.pos[p];
               float y = this.pos[p + 1];
               float z = this.pos[p + 2];
               float bright = this.tone[q];
               if (lit) {
                  bright += shine.gain() * 1.5F * this.profile(x, shine);
               }

               out.vertex(pose, x, y, z)
                  .color(tint(argb, bright))
                  .texture((x + z) * 0.09F, y * 0.09F)
                  .overlay(OverlayTexture.DEFAULT_UV)
                  .light(light)
                  .normal(pose, nx, ny, nz);
            }
         }
      }
   }

   void emitGlint(Entry pose, VertexConsumer out, int[] palette, int light) {
      float[] cu = null;
      float[] cv = null;
      if (this.vertexNormal != null) {
         this.prepare(palette);
         cu = this.cU;
         cv = this.cV;
      }

      float[] pos = this.pos;

      for (int q = 0; q < this.quads; q++) {
         float nx = this.normal[q * 3];
         float ny = this.normal[q * 3 + 1];
         float nz = this.normal[q * 3 + 2];

         for (int v = 0; v < 4; v++) {
            int i = q * 12 + v * 3;
            int k = q * 4 + v;
            float x = pos[i];
            float y = pos[i + 1];
            float z = pos[i + 2];
            out.vertex(pose, x, y, z)
               .color(-1)
               .texture(cu != null ? cu[k] : (x + z) * 0.09F, cv != null ? cv[k] : y * 0.09F)
               .overlay(OverlayTexture.DEFAULT_UV)
               .light(light)
               .normal(pose, nx, ny, nz);
         }
      }
   }

   private void prepare(int[] palette) {
      int look = finish;
      long key = (long)look << 48 ^ (long)seed << 24 ^ energyColor;
      if (this.cColor == null || key != this.cKey || palette != this.cPalette) {
         int count = this.quads * 4;
         if (this.cColor == null) {
            this.cColor = new int[count];
            this.cU = new float[count];
            this.cV = new float[count];
            this.cBase = new float[count];
         }

         float len = Math.max(1.0F, this.shineTo - this.shineFrom);
         boolean patternedLook = look > 0;
         if ((look < 1 || look > 8) && look < 16) {
            boolean var24 = false;
         } else {
            boolean q = true;
         }

         for (int q = 0; q < this.quads; q++) {
            int mat = this.material[q];
            int argb = mat < palette.length ? palette[mat] : -16777216;

            for (int v = 0; v < 4; v++) {
               int i = q * 12 + v * 3;
               int k = q * 4 + v;
               float x = this.pos[i];
               float y = this.pos[i + 1];
               float z = this.pos[i + 2];
               float pu = 0.06F + 0.88F * Math.max(0.0F, Math.min(1.0F, Math.abs(x - this.shineFrom) / len));
               float pv = (0.06F + 0.88F * Math.max(0.0F, Math.min(1.0F, 0.5F + y / len))) * 0.9826923F;
               float u = 0.5F;
               float w = 0.99230766F;
               float base = this.tone[q];
               if (this.ao != null) {
                  base *= this.ao[k];
               }

               int color;
               if (mat == 9) {
                  color = -2762015;
               } else if (CsgoKnifeMaterial.blade(mat)) {
                  float grain = look == 12 ? 0.012F : 0.04F;
                  base *= this.occlusion(mat, x, y) * (1.0F - grain * 0.6F + grain * valueNoise(x * 0.12F, y * 6.5F + z * 3.0F));
                  if (patternedLook) {
                     u = pu;
                     w = pv;
                     color = mat == 1 ? -3881788 : -1;
                     if (mat == 2) {
                        base *= 1.12F;
                     }
                  } else {
                     color = argb;
                  }
               } else {
                  color = this.hardware(mat, argb);
                  base *= this.gripShading(q, k, x, y, z);
               }

               this.cColor[k] = color;
               this.cU[k] = u;
               this.cV[k] = w;
               this.cBase[k] = base;
            }
         }

         this.cKey = key;
         this.cPalette = palette;
      }
   }

   private void emitSmooth(Entry pose, VertexConsumer out, int[] palette, int light, CsgoKnifeMesh.Shine shine) {
      this.prepare(palette);
      boolean shining = shine.gain() > 0.004F;
      Matrix4f position = pose.getPositionMatrix();
      Matrix3f normalMatrix = pose.getNormalMatrix();
      Vector3f cam = new Matrix4f(position).invert().transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());
      Matrix3f back = new Matrix3f(normalMatrix).transpose();
      Vector3f lm = back.transform(new Vector3f(KEY_LIGHT)).normalize();
      Vector3f um = back.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
      Vector3f rm = back.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
      float cx = cam.x;
      float cy = cam.y;
      float cz = cam.z;
      float lx = lm.x;
      float ly = lm.y;
      float lz = lm.z;
      float ux = um.x;
      float uy = um.y;
      float uz = um.z;
      float wx = rm.x;
      float wy = rm.y;
      float wz = rm.z;
      int look = finish;
      float du = 0.0F;
      float dv = 0.0F;
      if (look >= 1 && look <= 8 || look >= 16) {
         double t = designClock;
         du = 0.045F * (float)Math.sin(t * 0.31);
         dv = 0.05F * (float)Math.sin(t * 0.23 + 1.3) * 0.9826923F;
      }

      float whiteV = 0.9913077F;
      float[] pos = this.pos;
      float[] vn = this.vertexNormal;
      float[] base = this.cBase;
      float[] cu = this.cU;
      float[] cv = this.cV;
      int[] colors = this.cColor;

      for (int q = 0; q < this.quads; q++) {
         int mat = this.material[q];
         boolean energy = false;
         boolean metal = CsgoKnifeMaterial.metallic(mat) || mat == 10 || mat == 14 || mat == 9;
         boolean lit = shining && (shine.tail() > 0.0F ? CsgoKnifeMaterial.blade(mat) : metal);

         for (int v = 0; v < 4; v++) {
            int i = q * 12 + v * 3;
            int k = q * 4 + v;
            float x = pos[i];
            float y = pos[i + 1];
            float z = pos[i + 2];
            float nx = vn[i];
            float ny = vn[i + 1];
            float nz = vn[i + 2];
            float vx = cx - x;
            float vy = cy - y;
            float vz = cz - z;
            float vl = vx * vx + vy * vy + vz * vz;
            if (vl > 1.0E-12F) {
               float inv = 1.0F / (float)Math.sqrt(vl);
               vx *= inv;
               vy *= inv;
               vz *= inv;
            }

            float ndv = Math.max(0.0F, nx * vx + ny * vy + nz * vz);
            float rx = 2.0F * ndv * nx - vx;
            float ry = 2.0F * ndv * ny - vy;
            float rz = 2.0F * ndv * nz - vz;
            float up = rx * ux + ry * uy + rz * uz;
            float across = rx * wx + ry * wy + rz * wz;
            float strip = (across + 0.25F) * (across + 0.25F) * 28.0F;
            float env = 0.42F
               + 0.58F * smoothstep(-0.3F, 0.7F, up)
               + (strip < 8.0F ? 0.55F / (1.0F + strip + 0.5F * strip * strip) * smoothstep(-0.05F, 0.35F, up) : 0.0F);
            float hx = lx + vx;
            float hy = ly + vy;
            float hz = lz + vz;
            float hl = hx * hx + hy * hy + hz * hz;
            float nh = hl > 1.0E-12F ? Math.max(0.0F, (nx * hx + ny * hy + nz * hz) / (float)Math.sqrt(hl)) : 0.0F;
            float s2 = nh * nh;
            float s4 = s2 * s2;
            float s8 = s4 * s4;
            float s16 = s8 * s8;
            float s32 = s16 * s16;
            float s64 = s32 * s32;
            float fresnel = (1.0F - ndv) * (1.0F - ndv);
            fresnel *= fresnel;
            float lambert = Math.max(0.0F, nx * lx + ny * ly + nz * lz);
            float b = base[k];
            int vertexLight = light;
            float bright;
            if (energy) {
               bright = 1.05F + 0.25F * env + 0.9F * s32 * s8;
               vertexLight = 15728880;
            } else if (metal) {
               bright = b * (0.34F + 0.56F * env + 0.24F * lambert) + Math.min(1.0F, b) * (1.15F * s64 * s8 + 0.18F * s8 * s4) + 0.28F * fresnel;
            } else {
               bright = b * (0.55F + 0.55F * lambert + 0.12F * env) + 0.18F * s8 * s4 * s2 + 0.06F * fresnel;
            }

            if (lit) {
               bright += shine.gain() * 1.5F * this.profile(x, shine);
            }

            boolean patterned = cv[k] < whiteV;
            out.vertex(pose, x, y, z)
               .color(tint(colors[k], bright))
               .texture(patterned ? cu[k] + du : cu[k], patterned ? cv[k] + dv : cv[k])
               .overlay(OverlayTexture.DEFAULT_UV)
               .light(vertexLight)
               .normal(pose, nx, ny, nz);
         }
      }
   }

   CsgoKnifeMesh detail(float cell) {
      this.detail = cell;
      return this;
   }

   private int hardware(int mat, int argb) {
      switch (mat) {
         case 3:
            return -14013132;
         case 4:
            return -15395302;
         case 5:
            return -12894650;
         case 6:
            return -15263716;
         case 7:
            return -15395559;
         case 8:
         case 9:
         default:
            return argb;
         case 10:
            return -13552324;
         case 11:
            return -15461095;
         case 12:
            return -2087892;
         case 13:
            return -2501692;
         case 14:
            return -7696487;
      }
   }

   static int pattern(int look, int seed, float u, float x, float y) {
      int[] job = JOB_COLOUR.get();
      return job != null ? pattern(look, seed, u, x, y, job[0], job[1] != 0) : pattern(look, seed, u, x, y, customColour, wholeKnife);
   }

   static int[] colourNow() {
      return new int[]{customColour, wholeKnife ? 1 : 0};
   }

   static int pattern(int look, int seed, float u, float x, float y, int customColour, boolean wholeKnife) {
      x += seed * 7.31F;
      y += seed * 3.17F;
      float brushed = 0.955F + 0.09F * valueNoise(x * 0.6F, y * 42.0F);
      float flake = (hash((int)Math.floor(x * 22.0F), (int)Math.floor(y * 22.0F)) - 0.5F) * 0.05F;
      if (look >= 32) {
         if (wholeKnife && (customColour & 16777215) == 13488857) {
            return chrome(u, x, y);
         } else {
            return wholeKnife && customColour != 0
               ? shade(customColour & 16777215, 1.0F + flake * 0.4F)
               : shade(
                  design((look - 32) / 8, customColour != 0 ? customColour & 16777215 : DESIGN_COLOURS[Math.min(7, (look - 32) % 8)], x, y, u), 1.0F + flake
               );
         }
      } else {
         int c;
         switch (look) {
            case 1:
               c = ramp(
                  u * 0.92F + y * 0.012F + 0.04F,
                  new float[]{0.0F, 0.22F, 0.42F, 0.62F, 0.82F, 1.0F},
                  new int[]{3812351, 8008703, 12729343, 16731806, 16748373, 16768860}
               );
               break;
            case 2:
               c = smokyHQ(x, y, new int[]{1705526, 4068224, 8066448, 12851322, 15743630}, 16743620);
               break;
            case 3:
               c = smokyHQ(x + 40.0F, y, new int[]{71442, 412218, 951398, 1884304, 6025156}, 10944486);
               break;
            case 4:
               float n = smoke(x * 0.8F, y * 0.8F);
               float m = smoke(x * 0.5F + 9.0F, y * 0.5F - 4.0F);
               c = ramp(u * 0.8F + (n - 0.5F) * 0.7F, new float[]{0.0F, 0.2F, 0.32F, 0.46F, 1.0F}, new int[]{14164010, 15747616, 16762938, 3498472, 1385866});
               c = lerp(c, 16765514, veil(m, 0.04F) * smoothstep(0.35F, 0.85F, u) * 0.75F);
               c = lerp(c, 14689583, veil(smoke(x + 33.0F, y), 0.05F) * (1.0F - smoothstep(0.2F, 0.6F, u)) * 0.55F);
               break;
            case 5:
               float s = (x * 0.85F + y * 1.75F) * 1.35F + smoke(x * 0.9F, y * 0.9F) * 5.5F;
               float d = (1.0F - (float)Math.sin(s)) * 0.5F;
               float thick = 0.6F + 0.8F * fbm(x * 0.35F + 4.0F, y * 0.35F);
               int gold = lerp(ramp(u, new float[]{0.0F, 1.0F}, new int[]{15241738, 16761911}), 16769162, 0.12F * fbm(x * 0.2F, y * 0.4F));
               c = lerp(gold, 10110984, (1.0F - smoothstep(0.06F * thick, 0.24F * thick, d)) * 0.6F);
               c = lerp(c, 2756867, 1.0F - smoothstep(0.015F * thick, 0.07F * thick, d));
               break;
            case 6:
               float cx = 12.1F + seed * 7.31F;
               float cy = 0.4F + seed * 3.17F;
               float wx = x + (fbm(x * 0.3F, y * 0.3F) - 0.5F) * 1.2F;
               float wy = y + (fbm(x * 0.3F + 7.0F, y * 0.3F) - 0.5F) * 1.2F;
               float r = (float)Math.hypot(wx - cx, (wy - cy) * 1.25F);
               float th = (float)Math.atan2(wy - cy, wx - cx);
               float rd = Math.abs(fract(r * 0.42F + (fbm(th * 2.0F + 5.0F, r * 0.2F) - 0.5F) * 0.25F) - 0.5F);
               float ring = smoothstep(0.455F, 0.485F, rd);
               float sa = th * 8.0F / (float) (Math.PI * 2) + r * 0.025F;
               float sd = Math.abs(fract(sa + 0.5F) - 0.5F) * r * 0.8F;
               float spoke = 1.0F - smoothstep(0.035F, 0.075F, sd);
               int red = lerp(11538974, 6948882, smoothstep(-6.0F, 8.0F, y - seed * 3.17F) * 0.6F);
               c = lerp(red, 723723, Math.max(ring, spoke) * 0.95F);
               break;
            case 7:
               c = gem(x, y, new int[]{2752522, 9045024, 14684207, 16730730}, 16747166);
               break;
            case 8:
               c = gem(x + 13.0F, y, new int[]{133680, 731802, 2055167, 6987007}, 10273535);
               break;
            case 9:
               c = shade(ramp(u, new float[]{0.0F, 0.55F, 1.0F}, new int[]{3130560, 7335399, 13828091}), brushed);
               break;
            case 10:
               c = shade(
                  lerp(ramp(u, new float[]{0.0F, 1.0F}, new int[]{3814200, 5786196}), 8017000, smoothstep(0.55F, 0.8F, fbm(x * 0.18F, y * 0.3F)) * 0.55F),
                  brushed
               );
               break;
            case 11:
               c = shade(ramp(u, new float[]{0.0F, 1.0F}, new int[]{14262814, 16769146}), brushed);
               break;
            case 12:
               float faint = 0.985F + 0.03F * valueNoise(x * 0.5F, y * 36.0F);
               return shade(ramp(u, new float[]{0.0F, 0.6F, 1.0F}, new int[]{13883615, 15593716, 16251387}), faint);
            case 13:
               c = shade(ramp(u, new float[]{0.0F, 1.0F}, new int[]{11819574, 15769722}), brushed);
               break;
            case 14:
               c = lerp(
                  lerp(8290951, 10659499, fbm(x * 0.6F, y * 0.6F)),
                  6185574,
                  smoothstep(0.72F, 0.9F, hash((int)Math.floor(x * 9.0F), (int)Math.floor(y * 9.0F))) * 0.5F
               );
               break;
            case 15:
               float g = (float)Math.sin(y * 3.2F + fbm(x * 0.2F, y * 0.25F) * 4.5F);
               c = lerp(8015404, 10645058, 0.5F + 0.5F * g);
               c = lerp(c, 5123864, smoothstep(0.88F, 0.99F, Math.abs((float)Math.sin(y * 11.0F + fbm(x * 0.4F, y) * 3.0F))) * 0.35F);
               break;
            case 16:
               c = smokyHQ(x - 30.0F, y + 12.0F, new int[]{73480, 349212, 760372, 1626700, 8257427}, 13172690);
               break;
            case 17:
               c = smokyHQ(x + 55.0F, y - 20.0F, new int[]{1180970, 3017578, 5904312, 9055208, 12618751}, 15125759);
               break;
            case 18:
               c = gem(x - 21.0F, y + 4.0F, new int[]{73740, 551466, 1492053, 7143324}, 11861964);
               break;
            case 19:
               c = gem(x + 31.0F, y - 6.0F, new int[]{1442862, 4853398, 9055215, 13081599}, 14929151);
               break;
            default:
               c = 13225686;
         }

         return shade(c, 1.0F + flake);
      }
   }

   private static int chrome(float u, float x, float y) {
      float t = y * 0.09F + (fbm(x * 0.05F, y * 0.05F) - 0.5F) * 0.35F + u * 0.18F;
      float band = fract(t);
      int c = ramp(band, new float[]{0.0F, 0.2F, 0.4F, 0.47F, 0.53F, 0.72F, 1.0F}, new int[]{15659767, 11121342, 6976384, 1382171, 3817286, 9345189, 15659767});
      float streak = (float)Math.exp(-Math.pow((fract(t + 0.37F) - 0.5F) / 0.03F, 2.0));
      return lerp(c, 16777215, streak * 0.85F);
   }

   private static int smokyHQ(float x, float y, int[] ramp5, int wisp) {
      float big = fbm(x * 0.08F + 1.3F, y * 0.12F - 2.1F);
      float n = smoke(x, y);
      float t = n * 0.75F + big * 0.35F - 0.05F;
      int c = ramp(t, new float[]{0.1F, 0.32F, 0.5F, 0.68F, 0.9F}, ramp5);
      float w1 = veil(smoke(x * 1.6F + 21.0F, y * 1.6F - 13.0F), 0.06F);
      float w2 = veil(n, 0.05F);
      c = lerp(c, wisp, w1 * 0.28F + w2 * 0.15F);
      return shade(c, 0.9F + 0.18F * big);
   }

   static int designColour(int look) {
      return look >= 32 ? 0xFF000000 | (customColour != 0 ? customColour : DESIGN_COLOURS[Math.min(7, (look - 32) % 8)]) : -1;
   }

   private static int design(int design, int base, float x, float y, float u) {
      int deep = shadeRgb(base, 0.12F);
      int dark = shadeRgb(base, 0.38F);
      int mid = shadeRgb(base, 0.7F);
      int bright = lerp(base, 16777215, 0.38F);
      int glint = lerp(base, 16777215, 0.7F);
      switch (design) {
         case 1: {
            float light = smoothstep(0.35F, 0.65F, fbm(x * 0.33F + 7.0F, y * 0.33F));
            float shadow = smoothstep(0.55F, 0.72F, fbm(x * 0.29F - 11.0F, y * 0.29F + 5.0F));
            float spark = smoothstep(0.66F, 0.8F, fbm(x * 0.5F + 3.0F, y * 0.5F - 8.0F));
            int c = lerp(mid, bright, light);
            c = lerp(c, dark, shadow * 0.85F);
            c = lerp(c, deep, smoothstep(0.7F, 0.85F, fbm(x * 0.21F + 19.0F, y * 0.21F)) * 0.6F);
            return lerp(c, glint, spark * 0.55F);
         }
         case 2: {
            float v = veil(smoke(x * 0.7F, y * 0.7F), 0.06F);
            float w = veil(smoke(x * 0.45F + 13.0F, y * 0.45F - 3.0F), 0.04F);
            int c = lerp(dark, base, 0.55F + 0.45F * fbm(x * 0.3F, y * 0.3F));
            return lerp(lerp(c, bright, v * 0.8F), glint, w * 0.6F);
         }
         case 3: {
            float wx = x + 2.6F * fbm(x * 0.22F, y * 0.22F);
            float wy = y + 2.6F * fbm(x * 0.22F + 5.2F, y * 0.22F + 1.3F);
            wx += 0.9F * fbm(wx * 0.6F + 3.1F, wy * 0.6F);
            float cloud = fbm(x * 0.4F, y * 0.4F);
            int stone = lerp(855569, deep, 0.45F + 0.55F * cloud);
            stone = lerp(stone, dark, smoothstep(0.55F, 0.85F, fbm(x * 0.18F + 9.0F, y * 0.18F)) * 0.45F);
            float v1 = Math.abs((float)Math.sin((wx * 0.55F + wy * 1.25F) * 1.3F + fbm(wx * 0.6F, wy * 0.6F) * 4.0F));
            float width = 0.05F + 0.05F * fbm(wx * 0.9F + 7.0F, wy * 0.9F);
            float line1 = 1.0F - smoothstep(0.0F, width, v1);
            float glow1 = 1.0F - smoothstep(0.0F, 0.35F, v1);
            float v2 = Math.abs((float)Math.sin((wx * 1.4F - wy * 0.7F) * 2.3F + fbm(wx * 1.2F, wy * 1.2F) * 5.0F));
            float line2 = (1.0F - smoothstep(0.0F, 0.03F, v2)) * smoothstep(0.35F, 0.6F, fbm(x * 0.7F - 4.0F, y * 0.7F));
            int c = lerp(stone, mid, glow1 * 0.32F);
            c = lerp(c, base, line2 * 0.55F);
            c = lerp(c, bright, line1 * 0.9F);
            return lerp(c, glint, line1 * line1 * 0.5F);
         }
         case 4: {
            float t = Math.max(0.0F, Math.min(1.0F, u * 1.05F + y * 0.012F + (fbm(x * 0.15F, y * 0.15F) - 0.5F) * 0.08F));
            int c = ramp(t, new float[]{0.0F, 0.35F, 0.7F, 1.0F}, new int[]{deep, dark, base, bright});
            return lerp(c, glint, smoothstep(0.86F, 1.0F, t) * 0.45F);
         }
         case 5: {
            float warp = 2.4F * fbm(x * 0.12F, y * 0.12F) + 0.8F * fbm(x * 0.4F + 4.0F, y * 0.4F);
            float layers = (float)Math.sin((y * 1.6F + x * 0.18F + warp * 3.2F) * 2.2F);
            float fine = (float)Math.sin((y * 4.4F + x * 0.3F + warp * 5.0F) * 2.0F);
            int c = lerp(dark, mid, 0.5F + 0.5F * layers);
            c = lerp(c, bright, smoothstep(0.82F, 0.98F, layers) * 0.7F);
            c = lerp(c, deep, smoothstep(0.85F, 1.0F, -fine) * 0.35F);
            return lerp(c, glint, smoothstep(0.9F, 1.0F, fine) * 0.25F);
         }
         default:
            return gem(x, y, new int[]{deep, dark, base, bright}, glint);
      }
   }

   private static int shadeRgb(int c, float f) {
      return shade(c, f);
   }

   private static int gem(float x, float y, int[] ramp4, int glint) {
      float n = smoke(x * 0.9F, y * 0.9F);
      int c = ramp(n * 0.85F + 0.08F, new float[]{0.0F, 0.4F, 0.75F, 1.0F}, ramp4);
      return lerp(c, glint, veil(smoke(x * 1.4F + 5.0F, y * 1.4F), 0.07F) * 0.22F);
   }

   private static int shade(int c, float f) {
      int r = Math.min(255, Math.max(0, Math.round((c >> 16 & 0xFF) * f)));
      int g = Math.min(255, Math.max(0, Math.round((c >> 8 & 0xFF) * f)));
      int b = Math.min(255, Math.max(0, Math.round((c & 0xFF) * f)));
      return r << 16 | g << 8 | b;
   }

   private float occlusion(int mat, float x, float y) {
      if (!CsgoKnifeMaterial.blade(mat)) {
         return 1.0F;
      } else {
         float len = Math.max(1.0F, this.shineTo - this.shineFrom);
         float u = (float)Math.hypot(x - this.shineFrom, y * 0.6F) / len;
         return 0.6F + 0.4F * smoothstep(0.0F, 0.08F, u);
      }
   }

   private static float smoke(float x, float y) {
      float wx = fbm(x * 0.3F + 3.1F, y * 0.3F - 1.7F);
      float wy = fbm(x * 0.3F - 5.3F, y * 0.3F + 2.9F);
      return fbm(x * 0.2F + wx * 1.8F, y * 0.2F + wy * 1.8F);
   }

   private static float veil(float n, float width) {
      return 1.0F - smoothstep(0.0F, width, Math.abs(n - 0.5F));
   }

   private static int smoky(float x, float y, int[] ramp4, int veilColor) {
      float n = smoke(x, y);
      int c = ramp(n, new float[]{0.15F, 0.4F, 0.62F, 0.85F}, ramp4);
      c = lerp(c, veilColor, veil(smoke(x + 21.0F, y - 13.0F), 0.1F) * 0.32F);
      return lerp(c, veilColor, veil(n, 0.07F) * 0.18F);
   }

   private static float band(float n, float at, float width) {
      return 1.0F - smoothstep(0.0F, width, Math.abs(n - at));
   }

   private static float fract(float v) {
      return v - (float)Math.floor(v);
   }

   private static int ramp(float t, float[] at, int[] colors) {
      t = Math.max(0.0F, Math.min(1.0F, t));

      for (int i = 1; i < at.length; i++) {
         if (t <= at[i]) {
            float f = (t - at[i - 1]) / Math.max(1.0E-4F, at[i] - at[i - 1]);
            return lerp(colors[i - 1], colors[i], f * f * (3.0F - 2.0F * f));
         }
      }

      return colors[colors.length - 1];
   }

   private static int lerp(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
      int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
      int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
      return r << 16 | g << 8 | bl;
   }

   private static float hash(int x, int y) {
      int h = x * 374761393 + y * 668265263;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 65535) / 65535.0F;
   }

   private static float valueNoise(float x, float y) {
      int xi = (int)Math.floor(x);
      int yi = (int)Math.floor(y);
      float fx = x - xi;
      float fy = y - yi;
      fx = fx * fx * fx * (fx * (fx * 6.0F - 15.0F) + 10.0F);
      fy = fy * fy * fy * (fy * (fy * 6.0F - 15.0F) + 10.0F);
      float a = hash(xi, yi);
      float b = hash(xi + 1, yi);
      float c = hash(xi, yi + 1);
      float d = hash(xi + 1, yi + 1);
      return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
   }

   private static float fbm(float x, float y) {
      return valueNoise(x, y) * 0.55F
         + valueNoise(x * 1.6F + y * 1.0F + 5.2F, y * 1.6F - x * 1.0F + 1.3F) * 0.3F
         + valueNoise(x * 2.2F - y * 3.0F + 9.1F, y * 2.2F + x * 3.0F - 4.7F) * 0.15F;
   }

   private static float smoothstep(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   void emitAura(Entry pose, VertexConsumer out, int rgb, float strength) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      float[] grow = new float[]{this.detail * 0.35F, this.detail * 0.9F};
      float[] alpha = new float[]{0.5F * strength, 0.22F * strength};

      for (int shell = 0; shell < 2; shell++) {
         int a = Math.round(Math.min(1.0F, alpha[shell]) * 255.0F);
         if (a >= 3) {
            for (int q = 0; q < this.quads; q++) {
               int mat = this.material[q];
               if (CsgoKnifeMaterial.blade(mat) || mat == 9) {
                  for (int v = 0; v < 4; v++) {
                     int i = q * 12 + v * 3;
                     float nx = this.vertexNormal != null ? this.vertexNormal[i] : this.normal[q * 3];
                     float ny = this.vertexNormal != null ? this.vertexNormal[i + 1] : this.normal[q * 3 + 1];
                     float nz = this.vertexNormal != null ? this.vertexNormal[i + 2] : this.normal[q * 3 + 2];
                     out.vertex(pose, this.pos[i] + nx * grow[shell], this.pos[i + 1] + ny * grow[shell], this.pos[i + 2] + nz * grow[shell])
                        .color(r, g, b, a)
                        .texture(0.5F, 0.5F)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(15728880)
                        .normal(pose, nx, ny, nz);
                  }
               }
            }
         }
      }
   }

   void emitHalo(Entry pose, VertexConsumer out, int rgb, float strength) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      Matrix4f m = pose.getPositionMatrix();
      Matrix3f nm = pose.getNormalMatrix();
      Vector3f p = new Vector3f();
      Vector3f n = new Vector3f();
      float time = (float)(System.nanoTime() % 100000000000L) / 1.0E9F;

      for (int shell = 0; shell < 3; shell++) {
         float k = shell / 3.0F;
         float grow = this.detail * (0.7F + 3.4F * k);
         float fall = (1.0F - k) * (1.0F - k);
         float shellAlpha = strength * 0.75F * fall;
         if (!(shellAlpha < 0.01F)) {
            for (int q = 0; q < this.quads; q++) {
               int mat = this.material[q];
               if (CsgoKnifeMaterial.blade(mat) || mat == 9) {
                  for (int v = 0; v < 4; v++) {
                     int i = q * 12 + v * 3;
                     float nx = this.vertexNormal != null ? this.vertexNormal[i] : this.normal[q * 3];
                     float ny = this.vertexNormal != null ? this.vertexNormal[i + 1] : this.normal[q * 3 + 1];
                     float nz = this.vertexNormal != null ? this.vertexNormal[i + 2] : this.normal[q * 3 + 2];
                     float x = this.pos[i];
                     float y = this.pos[i + 1];
                     float z = this.pos[i + 2];
                     m.transformPosition(x + nx * grow, y + ny * grow, z + nz * grow, p);
                     nm.transform(nx, ny, nz, n);
                     float dist = p.length();
                     float facing = dist > 1.0E-4F ? Math.abs(n.dot(p) / (dist * Math.max(1.0E-4F, n.length()))) : 0.0F;
                     float rim = 1.0F - facing * facing;
                     float shimmer = 0.75F + 0.25F * MathHelper.sin(x * 0.3F - time * 6.0F + shell * 0.7F);
                     int a = Math.round(Math.min(1.0F, shellAlpha * rim * shimmer) * 255.0F);
                     if (dist > 1.0E-4F) {
                        p.mul(1.0F + 0.12F / dist);
                     }

                     out.vertex(p.x, p.y, p.z)
                        .color(r, g, b, a)
                        .texture(0.5F, 0.5F)
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(15728880)
                        .normal(0.0F, 0.0F, 1.0F);
                  }
               }
            }
         }
      }
   }

   void emitGlow(Entry pose, VertexConsumer out, int rgb, CsgoKnifeMesh.Shine shine) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      float[] alpha = new float[4];

      for (int q = 0; q < this.quads; q++) {
         if (CsgoKnifeMaterial.blade(this.material[q])) {
            float most = 0.0F;

            for (int v = 0; v < 4; v++) {
               alpha[v] = Math.min(1.0F, shine.gain() * 0.85F * this.profile(this.pos[q * 12 + v * 3], shine));
               most = Math.max(most, alpha[v]);
            }

            if (!(most < 0.01F)) {
               float nx = this.normal[q * 3];
               float ny = this.normal[q * 3 + 1];
               float nz = this.normal[q * 3 + 2];

               for (int v = 0; v < 4; v++) {
                  int p = q * 12 + v * 3;
                  out.vertex(pose, this.pos[p], this.pos[p + 1], this.pos[p + 2])
                     .color(r, g, b, Math.round(alpha[v] * 255.0F))
                     .texture(0.5F, 0.5F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(pose, nx, ny, nz);
               }
            }
         }
      }
   }

   private float profile(float x, CsgoKnifeMesh.Shine shine) {
      float d = x - (this.shineFrom + (this.shineTo - this.shineFrom) * shine.at());
      if (shine.tail() <= 0.0F) {
         float k = d / 2.6F;
         return (float)Math.exp(-k * k);
      } else if (d > 0.0F) {
         float k = d / 1.5F;
         return (float)Math.exp(-k * k);
      } else {
         return (float)Math.exp(d / shine.tail());
      }
   }

   private static int tint(int argb, float k) {
      int r = argb >> 16 & 0xFF;
      int g = argb >> 8 & 0xFF;
      int b = argb & 0xFF;
      if (k <= 1.0F) {
         r = (int)(r * k);
         g = (int)(g * k);
         b = (int)(b * k);
      } else {
         float w = Math.min(1.0F, k - 1.0F);
         r += (int)((255 - r) * w);
         g += (int)((255 - g) * w);
         b += (int)((255 - b) * w);
      }

      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   @Environment(EnvType.CLIENT)
   record Shine(float at, float gain, float tail) {
      static final CsgoKnifeMesh.Shine NONE = new CsgoKnifeMesh.Shine(0.0F, 0.0F, 0.0F);
   }

   @Environment(EnvType.CLIENT)
   static final class Voxels {
      private static final int SX = 128;
      private static final int SY = 128;
      private static final int SZ = 16;
      private static final int OX = 64;
      private static final int OY = 64;
      private static final int OZ = 8;
      private static final int CELLS = 262144;
      private static final int[][] FACES = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
      private final byte[] cells = new byte[262144];
      private final float[] shade = new float[262144];

      void set(int x, int y, int z, int material) {
         this.set(x, y, z, material, 1.0F);
      }

      void set(int x, int y, int z, int material, float tone) {
         if (inside(x, y, z)) {
            int i = index(x, y, z);
            this.cells[i] = (byte)(material + 1);
            this.shade[i] = tone;
         }
      }

      void clear(int x, int y, int z) {
         if (inside(x, y, z)) {
            this.cells[index(x, y, z)] = 0;
         }
      }

      boolean filled(int x, int y, int z) {
         return inside(x, y, z) && this.cells[index(x, y, z)] != 0;
      }

      private static boolean inside(int x, int y, int z) {
         int ix = x + 64;
         int iy = y + 64;
         int iz = z + 8;
         return ix >= 0 && iy >= 0 && iz >= 0 && ix < 128 && iy < 128 && iz < 16;
      }

      CsgoKnifeMesh mesh(float shineFrom, float shineTo) {
         int capacity = 256;
         float[] pos = new float[capacity * 12];
         float[] normal = new float[capacity * 3];
         byte[] material = new byte[capacity];
         float[] tone = new float[capacity];
         int quads = 0;

         for (int ix = 0; ix < 128; ix++) {
            for (int iy = 0; iy < 128; iy++) {
               for (int iz = 0; iz < 16; iz++) {
                  int cell = (ix * 128 + iy) * 16 + iz;
                  if (this.cells[cell] != 0) {
                     int x = ix - 64;
                     int y = iy - 64;
                     int z = iz - 8;

                     for (int[] f : FACES) {
                        if (!this.filled(x + f[0], y + f[1], z + f[2])) {
                           if (quads == capacity) {
                              capacity *= 2;
                              pos = Arrays.copyOf(pos, capacity * 12);
                              normal = Arrays.copyOf(normal, capacity * 3);
                              material = Arrays.copyOf(material, capacity);
                              tone = Arrays.copyOf(tone, capacity);
                           }

                           face(pos, quads * 12, x, y, z, f);
                           normal[quads * 3] = f[0];
                           normal[quads * 3 + 1] = f[1];
                           normal[quads * 3 + 2] = f[2];
                           material[quads] = (byte)(this.cells[cell] - 1);
                           tone[quads] = this.shade[cell];
                           quads++;
                        }
                     }
                  }
               }
            }
         }

         return new CsgoKnifeMesh(
            Arrays.copyOf(pos, quads * 12),
            Arrays.copyOf(normal, quads * 3),
            Arrays.copyOf(material, quads),
            Arrays.copyOf(tone, quads),
            quads,
            shineFrom,
            shineTo
         );
      }

      private static void face(float[] out, int at, int x, int y, int z, int[] f) {
         float x0 = x;
         float x1 = x + 1;
         float y0 = y;
         float y1 = y + 1;
         float z0 = z;
         float z1 = z + 1;
         float[] c;
         if (f[0] == 1) {
            c = new float[]{x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1};
         } else if (f[0] == -1) {
            c = new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0};
         } else if (f[1] == 1) {
            c = new float[]{x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0};
         } else if (f[1] == -1) {
            c = new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1};
         } else if (f[2] == 1) {
            c = new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1};
         } else {
            c = new float[]{x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0};
         }

         System.arraycopy(c, 0, out, at, 12);
      }

      private static int index(int x, int y, int z) {
         return ((x + 64) * 128 + y + 64) * 16 + z + 8;
      }
   }
}
