package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class ChunkSwirlRenderer implements IMinecraft {
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "chunk_swirl"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LAYER = RenderLayer.of(
      "goobaa_chunk_swirl", RenderSetup.builder(PIPELINE).translucent().expectedBufferSize(32768).build()
   );
   private static final int ARMS = 3;
   private static final int ARM_STEPS = 28;
   private final BufferAllocator allocator = new BufferAllocator(131072);
   private Immediate immediate;
   private VertexConsumer buf;
   private Matrix4f matrix;
   private Vec3d cam;

   public void begin(MatrixStack matrices) {
      this.immediate = VertexConsumerProvider.immediate(this.allocator);
      this.buf = this.immediate.getBuffer(LAYER);
      this.matrix = matrices.peek().getPositionMatrix();
      this.cam = mc.gameRenderer.getCamera().getCameraPos();
   }

   public void draw() {
      if (this.immediate != null) {
         this.immediate.draw();
         this.immediate = null;
         this.buf = null;
      }
   }

   public void swirl(ChunkPos cp, double y, int color) {
      if (this.buf != null) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         int hr = Math.min(255, r + 110);
         int hg = Math.min(255, g + 110);
         int hb = Math.min(255, b + 110);
         double t = System.currentTimeMillis() / 1000.0;
         double phase = (cp.x * 31L + cp.z * 17L & 255L) / 255.0 * Math.PI * 2.0;
         double cx = cp.getStartX() + 8.0;
         double cz = cp.getStartZ() + 8.0;
         float fy = (float)(y + 0.08 - this.cam.y);
         double spin = t * 1.6 + phase;
         float pulse = 0.75F + 0.25F * (float)Math.sin(t * 3.2 + phase);

         for (int arm = 0; arm < 3; arm++) {
            double armOffset = arm * Math.PI * 2.0 / 3.0;
            double px = 0.0;
            double pz = 0.0;
            boolean first = true;

            for (int i = 0; i <= 28; i++) {
               double f = i / 28.0;
               double radius = 0.4 + f * 6.6;
               double angle = spin + armOffset + f * 3.4;
               double x = cx + Math.cos(angle) * radius;
               double z = cz + Math.sin(angle) * radius;
               if (!first) {
                  double fade = Math.pow(1.0 - f, 1.3);
                  double width = 0.55 * (1.0 - f) + 0.08;
                  this.ribbon(px, pz, x, z, fy, width * 1.9, r, g, b, (int)(70.0 * fade * pulse));
                  this.ribbon(px, pz, x, z, fy, width * 0.55, hr, hg, hb, (int)(210.0 * fade * pulse));
               }

               px = x;
               pz = z;
               first = false;
            }
         }

         this.disc(cx, cz, fy, 0.9 + 0.25 * pulse, hr, hg, hb, (int)(200.0F * pulse), r, g, b);

         for (int i = 0; i < 2; i++) {
            double p = (t * 0.6 + phase / (Math.PI * 2) + i * 0.5) % 1.0;
            this.ring(cx, cz, fy, 0.8 + p * 6.4, 0.14 + 0.1 * (1.0 - p), r, g, b, (int)(150.0 * (1.0 - p)));
         }
      }
   }

   private void ribbon(double x0, double z0, double x1, double z1, float fy, double halfWidth, int r, int g, int b, int alpha) {
      if (alpha > 2) {
         double dx = x1 - x0;
         double dz = z1 - z0;
         double len = Math.sqrt(dx * dx + dz * dz);
         if (!(len < 1.0E-5)) {
            double nx = -dz / len * halfWidth;
            double nz = dx / len * halfWidth;
            int a = Math.min(255, alpha);
            float ax = (float)(x0 - this.cam.x);
            float az = (float)(z0 - this.cam.z);
            float bx = (float)(x1 - this.cam.x);
            float bz = (float)(z1 - this.cam.z);
            this.buf.vertex(this.matrix, ax - (float)nx, fy, az - (float)nz).color(r, g, b, 0);
            this.buf.vertex(this.matrix, ax, fy, az).color(r, g, b, a);
            this.buf.vertex(this.matrix, bx, fy, bz).color(r, g, b, a);
            this.buf.vertex(this.matrix, bx - (float)nx, fy, bz - (float)nz).color(r, g, b, 0);
            this.buf.vertex(this.matrix, ax, fy, az).color(r, g, b, a);
            this.buf.vertex(this.matrix, ax + (float)nx, fy, az + (float)nz).color(r, g, b, 0);
            this.buf.vertex(this.matrix, bx + (float)nx, fy, bz + (float)nz).color(r, g, b, 0);
            this.buf.vertex(this.matrix, bx, fy, bz).color(r, g, b, a);
         }
      }
   }

   private void disc(double cx, double cz, float fy, double radius, int r, int g, int b, int alpha, int er, int eg, int eb) {
      int segments = 24;
      float x = (float)(cx - this.cam.x);
      float z = (float)(cz - this.cam.z);
      int a = Math.min(255, Math.max(0, alpha));

      for (int i = 0; i < segments; i++) {
         double a0 = (Math.PI * 2) * i / segments;
         double a1 = (Math.PI * 2) * (i + 1) / segments;
         float x0 = (float)(Math.cos(a0) * radius);
         float z0 = (float)(Math.sin(a0) * radius);
         float x1 = (float)(Math.cos(a1) * radius);
         float z1 = (float)(Math.sin(a1) * radius);
         this.buf.vertex(this.matrix, x, fy, z).color(r, g, b, a);
         this.buf.vertex(this.matrix, x + x0, fy, z + z0).color(er, eg, eb, 0);
         this.buf.vertex(this.matrix, x + x1, fy, z + z1).color(er, eg, eb, 0);
         this.buf.vertex(this.matrix, x, fy, z).color(r, g, b, a);
      }
   }

   private void ring(double cx, double cz, float fy, double radius, double thickness, int r, int g, int b, int alpha) {
      if (alpha > 2) {
         int segments = 48;
         int a = Math.min(255, alpha);

         for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2) * i / segments;
            double a1 = (Math.PI * 2) * (i + 1) / segments;
            double in = radius - thickness;
            double out = radius + thickness;
            this.buf
               .vertex(this.matrix, (float)(cx + Math.cos(a0) * in - this.cam.x), fy, (float)(cz + Math.sin(a0) * in - this.cam.z))
               .color(r, g, b, 0);
            this.buf
               .vertex(
                  this.matrix, (float)(cx + Math.cos(a0) * radius - this.cam.x), fy, (float)(cz + Math.sin(a0) * radius - this.cam.z)
               )
               .color(r, g, b, a);
            this.buf
               .vertex(
                  this.matrix, (float)(cx + Math.cos(a1) * radius - this.cam.x), fy, (float)(cz + Math.sin(a1) * radius - this.cam.z)
               )
               .color(r, g, b, a);
            this.buf
               .vertex(this.matrix, (float)(cx + Math.cos(a1) * in - this.cam.x), fy, (float)(cz + Math.sin(a1) * in - this.cam.z))
               .color(r, g, b, 0);
            this.buf
               .vertex(
                  this.matrix, (float)(cx + Math.cos(a0) * radius - this.cam.x), fy, (float)(cz + Math.sin(a0) * radius - this.cam.z)
               )
               .color(r, g, b, a);
            this.buf
               .vertex(this.matrix, (float)(cx + Math.cos(a0) * out - this.cam.x), fy, (float)(cz + Math.sin(a0) * out - this.cam.z))
               .color(r, g, b, 0);
            this.buf
               .vertex(this.matrix, (float)(cx + Math.cos(a1) * out - this.cam.x), fy, (float)(cz + Math.sin(a1) * out - this.cam.z))
               .color(r, g, b, 0);
            this.buf
               .vertex(
                  this.matrix, (float)(cx + Math.cos(a1) * radius - this.cam.x), fy, (float)(cz + Math.sin(a1) * radius - this.cam.z)
               )
               .color(r, g, b, a);
         }
      }
   }
}
