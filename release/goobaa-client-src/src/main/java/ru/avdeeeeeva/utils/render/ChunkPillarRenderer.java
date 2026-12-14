package ru.avdeeeeeva.utils.render;

import java.util.Collection;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class ChunkPillarRenderer implements IMinecraft {
   private static final float CORNER = 2.0F;
   private static final int CORNER_STEPS = 6;
   private static final float[][] OUTLINE = roundedSquare(16.0F, 2.0F, 6, 0.0F);
   private static final float[][] INNER = roundedSquare(16.0F, 2.0F, 6, -1.2F);
   private static final float[][] HALO = roundedSquare(16.0F, 2.0F, 6, 0.9F);
   private static final BufferAllocator GLOW_ALLOCATOR = new BufferAllocator(262144);
   private static final long GROW_MS = 700L;

   private ChunkPillarRenderer() {
   }

   private static float[][] roundedSquare(float size, float r, int steps, float grow) {
      float s = size + grow * 2.0F;
      float rr = Math.max(0.01F, r + grow);
      float[][] centers = new float[][]{{s - rr, rr}, {s - rr, s - rr}, {rr, s - rr}, {rr, rr}};
      float[][] pts = new float[4 * (steps + 1) + 1][];
      int n = 0;

      for (int c = 0; c < 4; c++) {
         double start = (-Math.PI / 2) + c * Math.PI / 2.0;

         for (int i = 0; i <= steps; i++) {
            double a = start + (Math.PI / 2) * i / steps;
            pts[n++] = new float[]{centers[c][0] + (float)Math.cos(a) * rr - grow, centers[c][1] + (float)Math.sin(a) * rr - grow};
         }
      }

      pts[n] = pts[0];
      return pts;
   }

   private static double seed(ChunkPos cp) {
      return (cp.x * 31 + cp.z * 17) * 0.1;
   }

   private static float ease(float x) {
      x = Math.max(0.0F, Math.min(1.0F, x));
      return 1.0F - (float)Math.pow(1.0F - x, 3.0);
   }

   private static float flicker(ChunkPos cp, double t) {
      double sd = seed(cp) * 3.7;
      double wave = Math.sin(t * 0.4 + sd) * 0.55 + Math.sin(t * 0.95 + sd * 1.7) * 0.3 + Math.sin(t * 2.1 + sd * 0.6) * 0.15;
      return (float)(0.55 + 0.45 * wave);
   }

   public static void render(MatrixStack matrices, Collection<ChunkPillarRenderer.Pillar> pillars, int color, boolean tracers, int tracerAlpha) {
      if (mc.world != null && mc.gameRenderer != null && !pillars.isEmpty()) {
         long now = System.currentTimeMillis();
         double t = now / 1000.0;
         drawGlow(matrices, pillars, color, t, now);
         EspRenderUtil.drawCustom(matrices, (m, fills, lines, cam) -> {
            Vec3d origin = tracers ? EspRenderUtil.tracerOrigin(cam) : null;

            for (ChunkPillarRenderer.Pillar p : pillars) {
               float grow = ease((float)(now - p.foundAt) / 700.0F);
               float f = flicker(p.cp, t);
               float cx = (float)(p.cp.getStartX() + 8.0 - cam.x);
               float cz = (float)(p.cp.getStartZ() + 8.0 - cam.z);
               float y = (float)(p.y - cam.y);
               int outer = ColorUtil.replAlpha(ColorUtil.interpolateColor(color, 16777215, 0.25F), (int)((150.0F + 100.0F * f) * grow));
               int inner = ColorUtil.replAlpha(color, (int)((50.0F + 50.0F * f) * grow));
               loopLines(lines, m, OUTLINE, cx, cz, y + 0.02F, grow, outer);
               loopLines(lines, m, INNER, cx, cz, y + 0.02F, grow, inner);
               if (origin != null && tracerAlpha > 0) {
                  int tc = ColorUtil.replAlpha(color, (int)(tracerAlpha * grow));
                  EspRenderUtil.vertex(lines, m, (float)origin.x, (float)origin.y, (float)origin.z, tc);
                  EspRenderUtil.vertex(lines, m, cx, y, cz, tc);
               }
            }
         });
      }
   }

   public static void renderVortex(MatrixStack matrices, Collection<ChunkPillarRenderer.Pillar> pillars, int color) {
      renderVortex(matrices, pillars, color, 8.0F);
   }

   public static void renderVortex(MatrixStack matrices, Collection<ChunkPillarRenderer.Pillar> pillars, int color, float half) {
      if (mc.world != null && mc.gameRenderer != null && !pillars.isEmpty()) {
         long now = System.currentTimeMillis();
         double t = now / 1000.0;
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         Matrix4f m = matrices.peek().getPositionMatrix();
         Immediate immediate = VertexConsumerProvider.immediate(GLOW_ALLOCATOR);
         VertexConsumer b = immediate.getBuffer(ClientLayers.GLOW);

         for (ChunkPillarRenderer.Pillar p : pillars) {
            float grow = ease((float)(now - p.foundAt) / 700.0F);
            float f = flicker(p.cp, t) * grow * 1.6F;
            if (!(f <= 0.01F)) {
               float cx = (float)(p.cp.getStartX() + half - cam.x);
               float cz = (float)(p.cp.getStartZ() + half - cam.z);
               float y = (float)(p.y + 0.08 - cam.y);
               disc(b, m, cx, cz, y - 0.02F, half * 1.05F * grow, color, (int)(70.0F * f));
               vortex(b, m, cx, cz, y, color, t, seed(p.cp), f, grow * (half / 8.0F));
            }
         }

         immediate.draw(ClientLayers.GLOW);
      }
   }

   private static void loopLines(VertexConsumer b, Matrix4f m, float[][] o, float cx, float cz, float y, float scale, int color) {
      if (color >>> 24 != 0) {
         for (int i = 0; i < o.length - 1; i++) {
            EspRenderUtil.vertex(b, m, cx + (o[i][0] - 8.0F) * scale, y, cz + (o[i][1] - 8.0F) * scale, color);
            EspRenderUtil.vertex(b, m, cx + (o[i + 1][0] - 8.0F) * scale, y, cz + (o[i + 1][1] - 8.0F) * scale, color);
         }
      }
   }

   private static void drawGlow(MatrixStack matrices, Collection<ChunkPillarRenderer.Pillar> pillars, int color, double t, long now) {
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      Matrix4f m = matrices.peek().getPositionMatrix();
      Immediate immediate = VertexConsumerProvider.immediate(GLOW_ALLOCATOR);
      VertexConsumer b = immediate.getBuffer(ClientLayers.GLOW);
      int clear = ColorUtil.replAlpha(color, 0);

      for (ChunkPillarRenderer.Pillar p : pillars) {
         float grow = ease((float)(now - p.foundAt) / 700.0F);
         float f = flicker(p.cp, t) * grow;
         if (!(f <= 0.01F)) {
            float cx = (float)(p.cp.getStartX() + 8.0 - cam.x);
            float cz = (float)(p.cp.getStartZ() + 8.0 - cam.z);
            float y = (float)(p.y - cam.y);
            int mid = ColorUtil.replAlpha(color, (int)(75.0F * f));
            int rim = ColorUtil.replAlpha(color, (int)(30.0F * f));
            int edge = ColorUtil.replAlpha(color, (int)(150.0F * f));

            for (int i = 0; i < OUTLINE.length - 1; i++) {
               float ax = cx + (OUTLINE[i][0] - 8.0F) * grow;
               float az = cz + (OUTLINE[i][1] - 8.0F) * grow;
               float bx = cx + (OUTLINE[i + 1][0] - 8.0F) * grow;
               float bz = cz + (OUTLINE[i + 1][1] - 8.0F) * grow;
               float ix = cx + (INNER[i][0] - 8.0F) * grow;
               float iz = cz + (INNER[i][1] - 8.0F) * grow;
               float jx = cx + (INNER[i + 1][0] - 8.0F) * grow;
               float jz = cz + (INNER[i + 1][1] - 8.0F) * grow;
               float hx = cx + (HALO[i][0] - 8.0F) * grow;
               float hz = cz + (HALO[i][1] - 8.0F) * grow;
               float kx = cx + (HALO[i + 1][0] - 8.0F) * grow;
               float kz = cz + (HALO[i + 1][1] - 8.0F) * grow;
               EspRenderUtil.vertex(b, m, cx, y, cz, mid);
               EspRenderUtil.vertex(b, m, ix, y, iz, rim);
               EspRenderUtil.vertex(b, m, jx, y, jz, rim);
               EspRenderUtil.vertex(b, m, cx, y, cz, mid);
               EspRenderUtil.vertex(b, m, ix, y, iz, rim);
               EspRenderUtil.vertex(b, m, ax, y, az, edge);
               EspRenderUtil.vertex(b, m, bx, y, bz, edge);
               EspRenderUtil.vertex(b, m, jx, y, jz, rim);
               EspRenderUtil.vertex(b, m, ax, y, az, edge);
               EspRenderUtil.vertex(b, m, hx, y, hz, clear);
               EspRenderUtil.vertex(b, m, kx, y, kz, clear);
               EspRenderUtil.vertex(b, m, bx, y, bz, edge);
            }

            vortex(b, m, cx, cz, y + 0.04F, color, t, seed(p.cp), f, grow);
         }
      }

      immediate.draw(ClientLayers.GLOW);
   }

   private static void vortex(VertexConsumer b, Matrix4f m, float cx, float cz, float y, int color, double t, double seed, float flicker, float scale) {
      int bright = ColorUtil.interpolateColor(color, 16777215, 0.45F);
      double[][] rings = new double[][]{{2.1, 3.0, 1.25, 0.9, 0.16}, {3.7, 4.0, 0.85, -0.55, 0.13}, {5.4, 2.0, 2.0, 0.32, 0.11}};

      for (double[] r : rings) {
         int arcs = (int)r[1];
         float radius = (float)r[0] * scale;

         for (int i = 0; i < arcs; i++) {
            double start = t * r[3] + seed + i * Math.PI * 2.0 / arcs;
            float width = (float)r[4] * Math.max(1.0F, scale);
            arc(b, m, cx, cz, y, radius, start, start + r[2], width * 2.6F, color, (int)(60.0F * flicker));
            arc(b, m, cx, cz, y, radius, start, start + r[2], width, bright, (int)(200.0F * flicker));
         }
      }

      int sparks = 12;

      for (int k = 0; k < sparks; k++) {
         double life = (t * 0.16 + (double)k / sparks + seed * 0.05) % 1.0;
         double radius = (0.35 + 6.4 * Math.pow(1.0 - life, 0.85)) * scale;
         double angle = k * 2.399 + life * 5.5 + seed;
         float sx = cx + (float)(Math.cos(angle) * radius);
         float sz = cz + (float)(Math.sin(angle) * radius);
         disc(b, m, sx, sz, y, (float)(0.22 + 0.14 * life) * Math.max(1.0F, scale), bright, (int)(220.0 * Math.sin(life * Math.PI) * flicker));
      }

      float core = (float)(0.9 + 0.3 * Math.sin(t * 1.1 + seed)) * scale;
      disc(b, m, cx, cz, y, core * 1.9F, color, (int)(90.0F * flicker));
      disc(b, m, cx, cz, y, core, bright, (int)(230.0F * flicker));
   }

   private static void arc(VertexConsumer b, Matrix4f m, float cx, float cz, float y, float radius, double a0, double a1, float half, int color, int alpha) {
      if (alpha > 2) {
         int top = Math.min(255, alpha);
         int clear = ColorUtil.replAlpha(color, 0);
         int steps = Math.max(4, (int)((a1 - a0) * 14.0));
         float in = radius - half;
         float out = radius + half;

         for (int i = 0; i < steps; i++) {
            double p0 = a0 + (a1 - a0) * i / steps;
            double p1 = a0 + (a1 - a0) * (i + 1) / steps;
            int c0 = ColorUtil.replAlpha(color, (int)(top * Math.sin(Math.PI * i / steps)));
            int c1 = ColorUtil.replAlpha(color, (int)(top * Math.sin(Math.PI * (i + 1) / steps)));
            float cos0 = (float)Math.cos(p0);
            float sin0 = (float)Math.sin(p0);
            float cos1 = (float)Math.cos(p1);
            float sin1 = (float)Math.sin(p1);
            EspRenderUtil.vertex(b, m, cx + cos0 * in, y, cz + sin0 * in, clear);
            EspRenderUtil.vertex(b, m, cx + cos0 * radius, y, cz + sin0 * radius, c0);
            EspRenderUtil.vertex(b, m, cx + cos1 * radius, y, cz + sin1 * radius, c1);
            EspRenderUtil.vertex(b, m, cx + cos1 * in, y, cz + sin1 * in, clear);
            EspRenderUtil.vertex(b, m, cx + cos0 * radius, y, cz + sin0 * radius, c0);
            EspRenderUtil.vertex(b, m, cx + cos0 * out, y, cz + sin0 * out, clear);
            EspRenderUtil.vertex(b, m, cx + cos1 * out, y, cz + sin1 * out, clear);
            EspRenderUtil.vertex(b, m, cx + cos1 * radius, y, cz + sin1 * radius, c1);
         }
      }
   }

   private static void disc(VertexConsumer b, Matrix4f m, float cx, float cz, float y, float radius, int color, int alpha) {
      if (alpha > 2) {
         int c = ColorUtil.replAlpha(color, Math.min(255, alpha));
         int clear = ColorUtil.replAlpha(color, 0);
         int segments = 20;

         for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2) * i / segments;
            double a1 = (Math.PI * 2) * (i + 1) / segments;
            EspRenderUtil.vertex(b, m, cx, y, cz, c);
            EspRenderUtil.vertex(b, m, cx + (float)Math.cos(a0) * radius, y, cz + (float)Math.sin(a0) * radius, clear);
            EspRenderUtil.vertex(b, m, cx + (float)Math.cos(a1) * radius, y, cz + (float)Math.sin(a1) * radius, clear);
            EspRenderUtil.vertex(b, m, cx, y, cz, c);
         }
      }
   }

   public record Pillar(ChunkPos cp, int y, long foundAt) {
   }
}
