package ru.avdeeeeeva.utils.render;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class ChunkReticleRenderer implements IMinecraft {
   private ChunkReticleRenderer() {
   }

   public static void render(MatrixStack matrices, List<ChunkPillarRenderer.Pillar> centres, int color, float half) {
      if (!centres.isEmpty() && mc.gameRenderer != null) {
         long now = System.currentTimeMillis();
         double t = now / 1000.0;
         float r = (color >> 16 & 0xFF) / 255.0F;
         float g = (color >> 8 & 0xFF) / 255.0F;
         float b = (color & 0xFF) / 255.0F;
         EspRenderUtil.drawCustom(matrices, (m, fills, lines, cam) -> {
            for (ChunkPillarRenderer.Pillar p : centres) {
               float lock = Math.min(1.0F, (float)(now - p.foundAt()) / 450.0F);
               lock = 1.0F - (1.0F - lock) * (1.0F - lock) * (1.0F - lock);
               float cx = (float)(p.cp().getStartX() + half - cam.x);
               float cz = (float)(p.cp().getStartZ() + half - cam.z);
               float y = (float)(p.y() + 0.06 - cam.y);
               float dist = (float)Math.sqrt(cx * cx + y * y + cz * cz);
               double seed = (p.cp().x * 31 + p.cp().z * 17 & 1023) * 0.37;
               float s = half / 8.0F;
               double phase = (t + seed) % 2.4 / 2.4;
               float flash = phase < 0.08 ? 1.0F : 0.0F;
               float a = 0.85F * lock + 0.15F * flash;
               float edge = half - 0.4F + (1.0F - lock) * 6.0F * s;
               float len = 3.6F * s;
               float w = 0.32F * s;

               for (int sx = -1; sx <= 1; sx += 2) {
                  for (int sz = -1; sz <= 1; sz += 2) {
                     float px = cx + sx * edge;
                     float pz = cz + sz * edge;
                     bar(fills, m, px, pz, px - sx * len, pz, w, y, r, g, b, a);
                     bar(fills, m, px, pz, px, pz - sz * len, w, y, r, g, b, a);
                  }
               }

               if (!(dist > 260.0F)) {
                  float gap = 1.6F * s;
                  float arm = 6.2F * s;
                  line(lines, m, cx + gap, y, cz, cx + arm, y, cz, 1.0F, 1.0F, 1.0F, 0.7F * lock);
                  line(lines, m, cx - gap, y, cz, cx - arm, y, cz, 1.0F, 1.0F, 1.0F, 0.7F * lock);
                  line(lines, m, cx, y, cz + gap, cx, y, cz + arm, 1.0F, 1.0F, 1.0F, 0.7F * lock);
                  line(lines, m, cx, y, cz - gap, cx, y, cz - arm, 1.0F, 1.0F, 1.0F, 0.7F * lock);
                  float ring = 6.8F * s;
                  double turn = t * 0.5 + seed;

                  for (int i = 0; i < 12; i++) {
                     double a0 = turn + i * Math.PI * 2.0 / 12.0;
                     double a1 = a0 + 0.2879793265790644;
                     arc(lines, m, cx, cz, y, ring, a0, a1, r, g, b, a);
                     if (i % 3 == 0) {
                        float c = (float)Math.cos(a0);
                        float sn = (float)Math.sin(a0);
                        line(lines, m, cx + c * ring, y, cz + sn * ring, cx + c * (ring - 1.2F * s), y, cz + sn * (ring - 1.2F * s), r, g, b, a);
                     }
                  }

                  double back = -t * 0.9 + seed;

                  for (int ix = 0; ix < 3; ix++) {
                     double ang = back + ix * Math.PI * 2.0 / 3.0;
                     chevron(fills, m, cx, cz, y, ang, 4.4F * s, 1.1F * s, r, g, b, 0.9F * lock);
                  }

                  double sweep = t * 1.6 + seed;

                  for (int k = 0; k < 6; k++) {
                     double a0 = sweep - k * 0.09;
                     double a1 = sweep - (k + 1) * 0.09;
                     float fa = 0.22F * (1.0F - k / 6.0F) * lock;
                     wedge(fills, m, cx, cz, y - 0.01F, ring - 0.3F * s, a0, a1, r, g, b, fa);
                  }

                  line(lines, m, cx, y, cz, cx + (float)Math.cos(sweep) * ring, y, cz + (float)Math.sin(sweep) * ring, 1.0F, 1.0F, 1.0F, 0.8F * lock);
                  diamond(fills, m, cx, cz, y + 0.01F, 0.9F * s, 1.0F, 1.0F, 1.0F, 0.95F * lock);
                  diamond(fills, m, cx, cz, y + 0.005F, 1.5F * s, r, g, b, 0.6F * lock);
               }
            }
         });
      }
   }

   private static void line(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
      if (!(a <= 0.002F)) {
         vc.vertex(m, x0, y0, z0).color(r, g, b, a);
         vc.vertex(m, x1, y1, z1).color(r, g, b, a);
      }
   }

   private static void quad(VertexConsumer vc, Matrix4f m, float[] x, float[] z, float y, float r, float g, float b, float a) {
      if (!(a <= 0.002F)) {
         for (int i = 0; i < 4; i++) {
            vc.vertex(m, x[i], y, z[i]).color(r, g, b, a);
         }

         for (int i = 3; i >= 0; i--) {
            vc.vertex(m, x[i], y, z[i]).color(r, g, b, a);
         }
      }
   }

   private static void bar(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1, float w, float y, float r, float g, float b, float a) {
      float dx = x1 - x0;
      float dz = z1 - z0;
      float len = (float)Math.sqrt(dx * dx + dz * dz);
      if (!(len < 1.0E-4F)) {
         float nx = -dz / len * w * 0.5F;
         float nz = dx / len * w * 0.5F;
         float ex = dx / len * w * 0.5F;
         float ez = dz / len * w * 0.5F;
         quad(
            vc,
            m,
            new float[]{x0 - ex + nx, x1 + ex + nx, x1 + ex - nx, x0 - ex - nx},
            new float[]{z0 - ez + nz, z1 + ez + nz, z1 + ez - nz, z0 - ez - nz},
            y,
            r,
            g,
            b,
            a
         );
      }
   }

   private static void arc(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float radius, double a0, double a1, float r, float g, float b, float a) {
      int steps = 4;

      for (int i = 0; i < steps; i++) {
         double p0 = a0 + (a1 - a0) * i / steps;
         double p1 = a0 + (a1 - a0) * (i + 1) / steps;
         line(
            vc,
            m,
            cx + (float)Math.cos(p0) * radius,
            y,
            cz + (float)Math.sin(p0) * radius,
            cx + (float)Math.cos(p1) * radius,
            y,
            cz + (float)Math.sin(p1) * radius,
            r,
            g,
            b,
            a
         );
      }
   }

   private static void chevron(
      VertexConsumer vc, Matrix4f m, float cx, float cz, float y, double angle, float radius, float size, float r, float g, float b, float a
   ) {
      float dx = (float)Math.cos(angle);
      float dz = (float)Math.sin(angle);
      float nx = -dz;
      float tipX = cx + dx * (radius - size);
      float tipZ = cz + dz * (radius - size);
      float baseX = cx + dx * radius;
      float baseZ = cz + dz * radius;
      float notchX = cx + dx * (radius - size * 0.45F);
      float notchZ = cz + dz * (radius - size * 0.45F);
      quad(
         vc, m, new float[]{tipX, baseX + nx * size, notchX, baseX - nx * size}, new float[]{tipZ, baseZ + dx * size, notchZ, baseZ - dx * size}, y, r, g, b, a
      );
   }

   private static void wedge(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float radius, double a0, double a1, float r, float g, float b, float a) {
      float x0 = cx + (float)Math.cos(a0) * radius;
      float z0 = cz + (float)Math.sin(a0) * radius;
      float x1 = cx + (float)Math.cos(a1) * radius;
      float z1 = cz + (float)Math.sin(a1) * radius;
      quad(vc, m, new float[]{cx, x0, x1, cx}, new float[]{cz, z0, z1, cz}, y, r, g, b, a);
   }

   private static void diamond(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float size, float r, float g, float b, float a) {
      quad(vc, m, new float[]{cx, cx + size, cx, cx - size}, new float[]{cz - size, cz, cz + size, cz}, y, r, g, b, a);
   }
}
