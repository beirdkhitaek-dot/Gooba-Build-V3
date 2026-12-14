package ru.avdeeeeeva.utils.render;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class ChunkBloomRenderer implements IMinecraft {
   private static final BufferAllocator BLOOM_ALLOCATOR = new BufferAllocator(262144);
   private static final double BREATH = 5.0;
   private static final int DISC_SEG = 20;
   private static final int RING_SEG = 40;
   private static final int PETAL_STEPS = 10;
   private static final float[] DISC_COS = new float[21];
   private static final float[] DISC_SIN = new float[21];
   private static final float[] RING_COS = new float[41];
   private static final float[] RING_SIN = new float[41];
   private static final float[] PETAL_W = new float[11];
   private static final float[] PETAL_A = new float[11];

   private ChunkBloomRenderer() {
   }

   public static void render(MatrixStack matrices, List<ChunkPillarRenderer.Pillar> centres, int color, float half) {
      float SIZE = half / 16.0F;
      if (!centres.isEmpty() && mc.gameRenderer != null) {
         long now = System.currentTimeMillis();
         double t = now / 1000.0;
         Camera camera = mc.gameRenderer.getCamera();
         Vec3d cam = camera.getCameraPos();
         Vector3fc look = camera.getHorizontalPlane();
         Matrix4f m = matrices.peek().getPositionMatrix();
         Immediate immediate = VertexConsumerProvider.immediate(BLOOM_ALLOCATOR);
         VertexConsumer b = immediate.getBuffer(ClientLayers.GLOW);
         int rgb = color & 16777215;
         int bright = ColorUtil.interpolateColor(color, 16777215, 0.45F) & 16777215;

         for (ChunkPillarRenderer.Pillar p : centres) {
            float grow = (float)Math.min(1.0, (now - p.foundAt()) / 900.0);
            grow = 1.0F - (1.0F - grow) * (1.0F - grow) * (1.0F - grow);
            if (!(grow <= 0.01F)) {
               float cx = (float)(p.cp().getStartX() + half - cam.x);
               float cz = (float)(p.cp().getStartZ() + half - cam.z);
               float y = (float)(p.y() + 0.08 - cam.y);
               float dist = (float)Math.sqrt(cx * cx + y * y + cz * cz);
               if (!(dist > half * 2.0F) || !(cx * look.x() + cz * look.z() < -half)) {
                  double seed = (p.cp().x * 31 + p.cp().z * 17 & 1023) * 0.37;
                  float breath = (float)(0.5 - 0.5 * Math.cos(t / 5.0 * Math.PI * 2.0 + seed));
                  float glow = (0.1F + 0.9F * breath) * grow;
                  float scale = grow * (0.86F + 0.14F * breath) * SIZE;
                  softDisc(b, m, cx, cz, y - 0.01F, 21.0F * scale, rgb, 0.22F * breath * grow);
                  softDisc(b, m, cx, cz, y, 15.0F * scale, rgb, 0.16F * glow);
                  softRing(b, m, cx, cz, y + 0.015F, 14.0F * scale, 1.6F * scale, rgb, 0.24F * glow);
                  if (dist < 220.0F) {
                     double turn = t * 0.12 + seed;

                     for (int i = 0; i < 6; i++) {
                        double a = turn + i * Math.PI / 3.0;
                        petal(b, m, cx, cz, y + 0.01F, a, 1.4F * scale, 12.5F * scale, 3.0F * scale, rgb, 0.42F * glow);
                        petal(b, m, cx, cz, y + 0.02F, a + (Math.PI / 6), 1.0F * scale, 6.5F * scale, 1.6F * scale, bright, 0.55F * glow);
                     }
                  }

                  softDisc(b, m, cx, cz, y + 0.03F, 3.2F * scale, bright, 0.9F * glow);
               }
            }
         }

         immediate.draw(ClientLayers.GLOW);
      }
   }

   private static int argb(int rgb, float alpha) {
      int a = (int)(alpha * 255.0F + 0.5F);
      return (a < 0 ? 0 : (a > 255 ? 255 : a)) << 24 | rgb;
   }

   private static void petal(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, double angle, float r0, float r1, float width, int rgb, float alpha) {
      float dx = (float)Math.cos(angle);
      float dz = (float)Math.sin(angle);
      float nx = -dz;
      float nz = dx;
      int clear = rgb;
      float len = r1 - r0;

      for (int i = 0; i < 10; i++) {
         float d0 = r0 + len * i / 10.0F;
         float d1 = r0 + len * (i + 1) / 10.0F;
         float w0 = width * PETAL_W[i];
         float w1 = width * PETAL_W[i + 1];
         int c0 = argb(rgb, alpha * PETAL_A[i]);
         int c1 = argb(rgb, alpha * PETAL_A[i + 1]);
         float x0 = cx + dx * d0;
         float z0 = cz + dz * d0;
         float x1 = cx + dx * d1;
         float z1 = cz + dz * d1;
         EspRenderUtil.vertex(vc, m, x0, y, z0, c0);
         EspRenderUtil.vertex(vc, m, x0 + nx * w0, y, z0 + nz * w0, clear);
         EspRenderUtil.vertex(vc, m, x1 + nx * w1, y, z1 + nz * w1, clear);
         EspRenderUtil.vertex(vc, m, x1, y, z1, c1);
         EspRenderUtil.vertex(vc, m, x0, y, z0, c0);
         EspRenderUtil.vertex(vc, m, x1, y, z1, c1);
         EspRenderUtil.vertex(vc, m, x1 - nx * w1, y, z1 - nz * w1, clear);
         EspRenderUtil.vertex(vc, m, x0 - nx * w0, y, z0 - nz * w0, clear);
      }
   }

   private static void softRing(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float radius, float width, int rgb, float alpha) {
      if (!(radius <= width)) {
         float in = radius - width;
         float out = radius + width;
         int c = argb(rgb, alpha);
         int clear = rgb;

         for (int i = 0; i < 40; i++) {
            float c0 = RING_COS[i];
            float s0 = RING_SIN[i];
            float c1 = RING_COS[i + 1];
            float s1 = RING_SIN[i + 1];
            EspRenderUtil.vertex(vc, m, cx + c0 * in, y, cz + s0 * in, clear);
            EspRenderUtil.vertex(vc, m, cx + c0 * radius, y, cz + s0 * radius, c);
            EspRenderUtil.vertex(vc, m, cx + c1 * radius, y, cz + s1 * radius, c);
            EspRenderUtil.vertex(vc, m, cx + c1 * in, y, cz + s1 * in, clear);
            EspRenderUtil.vertex(vc, m, cx + c0 * radius, y, cz + s0 * radius, c);
            EspRenderUtil.vertex(vc, m, cx + c0 * out, y, cz + s0 * out, clear);
            EspRenderUtil.vertex(vc, m, cx + c1 * out, y, cz + s1 * out, clear);
            EspRenderUtil.vertex(vc, m, cx + c1 * radius, y, cz + s1 * radius, c);
         }
      }
   }

   private static void softDisc(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float radius, int rgb, float alpha) {
      int c = argb(rgb, alpha);
      int clear = rgb;

      for (int i = 0; i < 20; i++) {
         EspRenderUtil.vertex(vc, m, cx, y, cz, c);
         EspRenderUtil.vertex(vc, m, cx + DISC_COS[i] * radius, y, cz + DISC_SIN[i] * radius, clear);
         EspRenderUtil.vertex(vc, m, cx + DISC_COS[i + 1] * radius, y, cz + DISC_SIN[i + 1] * radius, clear);
         EspRenderUtil.vertex(vc, m, cx, y, cz, c);
      }
   }

   static {
      for (int i = 0; i <= 20; i++) {
         double a = (Math.PI * 2) * i / 20.0;
         DISC_COS[i] = (float)Math.cos(a);
         DISC_SIN[i] = (float)Math.sin(a);
      }

      for (int i = 0; i <= 40; i++) {
         double a = (Math.PI * 2) * i / 40.0;
         RING_COS[i] = (float)Math.cos(a);
         RING_SIN[i] = (float)Math.sin(a);
      }

      for (int i = 0; i <= 10; i++) {
         double f = i / 10.0;
         PETAL_W[i] = (float)Math.sin(Math.PI * f);
         PETAL_A[i] = (float)Math.sin(Math.PI * Math.min(1.0, f * 1.15));
      }
   }
}
