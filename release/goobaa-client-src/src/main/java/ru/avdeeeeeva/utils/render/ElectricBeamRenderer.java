package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.BlockPos;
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
public final class ElectricBeamRenderer implements IMinecraft {
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "electric_beam"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LAYER = RenderLayer.of(
      "goobaa_electric_beam", RenderSetup.builder(PIPELINE).translucent().expectedBufferSize(65536).build()
   );
   private static final int PULSES = 4;
   private static final int BOLTS = 3;
   private static final int BOLT_SEGMENTS = 14;
   private final BufferAllocator allocator = new BufferAllocator(262144);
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

   public void beam(BlockPos pos, int color, float speed, float height) {
      this.beam(pos, color, speed, height, false);
   }

   public void beam(BlockPos pos, int color, float speed, float height, boolean fromSky) {
      if (this.buf != null) {
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         float brightness = Math.max(0.15F, (color >>> 24) / 255.0F);
         if (color >>> 24 == 0) {
            brightness = 1.0F;
         }

         double t = System.currentTimeMillis() / 1000.0 * speed;
         double phase = (pos.asLong() & 1023L) / 1023.0 * 10.0;
         double cx = pos.getX() + 0.5;
         double cz = pos.getZ() + 0.5;
         double baseY = pos.getY() + 1.0;
         double topY = baseY + height;
         float flicker = 0.85F + 0.15F * (float)Math.sin((t + phase) * 23.0) * (float)Math.sin((t + phase) * 7.3);
         float breathe = 0.75F + 0.25F * (float)Math.sin((t + phase) * 3.0);
         double dist = Math.sqrt((cx - this.cam.x) * (cx - this.cam.x) + (cz - this.cam.z) * (cz - this.cam.z));
         double scale = 1.0 + Math.min(4.0, dist / 48.0);
         this.column(cx, cz, baseY, topY, 1.1 * breathe * scale, r, g, b, (int)(45.0F * brightness * flicker), (int)(12.0F * brightness));
         this.column(cx, cz, baseY, topY, (0.38 + 0.06 * breathe) * scale, r, g, b, (int)(130.0F * brightness * flicker), (int)(40.0F * brightness));
         int hr = Math.min(255, r + 120);
         int hg = Math.min(255, g + 90);
         int hb = Math.min(255, b + 90);
         this.column(cx, cz, baseY, topY, 0.11 * scale, hr, hg, hb, (int)(255.0F * brightness * flicker), (int)(120.0F * brightness));
         this.flare(cx, baseY - 0.5, cz, (1.4 + 0.4 * breathe) * Math.min(scale, 2.5), hr, hg, hb, r, g, b, (int)(200.0F * brightness * flicker));
         if (!fromSky && !(height > 60.0)) {
            double cycle = 2.2;

            for (int i = 0; i < 4; i++) {
               double p = ((t + phase) / cycle + i / 4.0) % 1.0;
               double eased = p * p * (1.6 - 0.6 * p);
               double y = baseY + eased * height;
               double len = 2.5 + 3.5 * p;
               float fade = (float)Math.sin(Math.PI * p);
               this.pulse(cx, cz, y, len, 0.32 * (1.0 - p * 0.5), hr, hg, hb, (int)(220.0F * brightness * fade));
            }
         } else {
            double spacing = 16.0;
            double travel = (t + phase) * 22.0;
            int count = (int)Math.ceil(height / spacing) + 1;
            double camY = this.cam.y;

            for (int i = 0; i < count; i++) {
               double along = ((i * spacing + (fromSky ? -travel : travel)) % height + height) % height;
               double y = baseY + along;
               if (!(Math.abs(y - camY) > 200.0)) {
                  float fade = (float)Math.min(1.0, Math.min(along / 3.0, (height - along) / 25.0));
                  this.pulse(cx, cz, y, 4.0, 0.3, hr, hg, hb, (int)(220.0F * brightness * fade));
               }
            }
         }

         long seedTick = (long)((t + phase) * 14.0);
         Random random = new Random(pos.asLong() * 31L + seedTick);
         double focus = Math.max(baseY, Math.min(topY - 10.0, this.cam.y));

         for (int ix = 0; ix < 3 + (height > 60.0 ? 2 : 0); ix++) {
            double boltLen = Math.min((double)height, 6.0 + random.nextDouble() * 16.0);
            double start = ix % 2 != 0 && !(height <= 60.0)
               ? Math.max(baseY, Math.min(topY - boltLen, focus - 25.0 + random.nextDouble() * 50.0))
               : baseY + random.nextDouble() * Math.max(0.0, Math.min((double)height, 40.0) - boltLen);
            this.bolt(random, cx, cz, start, start + boltLen, r, g, b, hr, hg, hb, brightness);
         }

         if (fromSky) {
            this.skyStrikes(pos, cx, cz, baseY, topY, t + phase, scale, r, g, b, hr, hg, hb, brightness);
         }

         for (int ix = 0; ix < 2; ix++) {
            double p = ((t + phase) * 0.8 + ix * 0.5) % 1.0;
            this.ring(cx, pos.getY() + 1.02, cz, 0.4 + p * 2.6, 0.12, r, g, b, (int)(170.0F * brightness * (1.0 - p)));
         }
      }
   }

   private void column(double cx, double cz, double y0, double y1, double halfWidth, int r, int g, int b, int alpha, int topAlpha) {
      double[] side = this.side(cx, cz);
      double sx = side[0] * halfWidth;
      double sz = side[1] * halfWidth;
      float x = (float)(cx - this.cam.x);
      float z = (float)(cz - this.cam.z);
      float by = (float)(y0 - this.cam.y);
      float ty = (float)(y1 - this.cam.y);
      int a = clamp(alpha);
      int ta = clamp(topAlpha);
      this.buf.vertex(this.matrix, x - (float)sx, by, z - (float)sz).color(r, g, b, 0);
      this.buf.vertex(this.matrix, x, by, z).color(r, g, b, a);
      this.buf.vertex(this.matrix, x, ty, z).color(r, g, b, ta);
      this.buf.vertex(this.matrix, x - (float)sx, ty, z - (float)sz).color(r, g, b, 0);
      this.buf.vertex(this.matrix, x, by, z).color(r, g, b, a);
      this.buf.vertex(this.matrix, x + (float)sx, by, z + (float)sz).color(r, g, b, 0);
      this.buf.vertex(this.matrix, x + (float)sx, ty, z + (float)sz).color(r, g, b, 0);
      this.buf.vertex(this.matrix, x, ty, z).color(r, g, b, ta);
   }

   private void pulse(double cx, double cz, double y, double len, double halfWidth, int r, int g, int b, int alpha) {
      if (alpha > 2) {
         double[] side = this.side(cx, cz);
         float x = (float)(cx - this.cam.x);
         float z = (float)(cz - this.cam.z);
         float sx = (float)(side[0] * halfWidth);
         float sz = (float)(side[1] * halfWidth);
         float lo = (float)(y - len * 0.5 - this.cam.y);
         float mid = (float)(y - this.cam.y);
         float hi = (float)(y + len * 0.5 - this.cam.y);
         int a = clamp(alpha);
         this.buf.vertex(this.matrix, x, lo, z).color(r, g, b, 0);
         this.buf.vertex(this.matrix, x + sx, mid, z + sz).color(r, g, b, 0);
         this.buf.vertex(this.matrix, x, hi, z).color(r, g, b, 0);
         this.buf.vertex(this.matrix, x, mid, z).color(r, g, b, a);
         this.buf.vertex(this.matrix, x, lo, z).color(r, g, b, 0);
         this.buf.vertex(this.matrix, x, mid, z).color(r, g, b, a);
         this.buf.vertex(this.matrix, x, hi, z).color(r, g, b, 0);
         this.buf.vertex(this.matrix, x - sx, mid, z - sz).color(r, g, b, 0);
      }
   }

   private void bolt(Random random, double cx, double cz, double y0, double y1, int r, int g, int b, int hr, int hg, int hb, float brightness) {
      double angle = random.nextDouble() * Math.PI * 2.0;
      double px = cx;
      double py = y0;
      double pz = cz;
      int alpha = (int)((120 + random.nextInt(110)) * brightness);

      for (int i = 1; i <= 14; i++) {
         double f = i / 14.0;
         double reach = Math.sin(f * Math.PI) * (0.35 + random.nextDouble() * 0.45);
         angle += (random.nextDouble() - 0.5) * 1.4;
         double nx = cx + Math.cos(angle) * reach;
         double nz = cz + Math.sin(angle) * reach;
         double ny = y0 + (y1 - y0) * f + (random.nextDouble() - 0.5) * 0.3;
         this.segment(px, py, pz, nx, ny, nz, 0.09, r, g, b, alpha / 3);
         this.segment(px, py, pz, nx, ny, nz, 0.025, hr, hg, hb, alpha);
         if (random.nextInt(5) == 0) {
            double fa = angle + (random.nextBoolean() ? 1.0 : -1.0) * (0.6 + random.nextDouble());
            double fl = 0.3 + random.nextDouble() * 0.5;
            this.segment(nx, ny, nz, nx + Math.cos(fa) * fl, ny + (random.nextDouble() - 0.3) * 0.8, nz + Math.sin(fa) * fl, 0.02, hr, hg, hb, alpha / 2);
         }

         px = nx;
         py = ny;
         pz = nz;
      }
   }

   private void segment(double x0, double y0, double z0, double x1, double y1, double z1, double halfWidth, int r, int g, int b, int alpha) {
      if (alpha > 2) {
         double dx = x1 - x0;
         double dy = y1 - y0;
         double dz = z1 - z0;
         double vx = this.cam.x - (x0 + x1) * 0.5;
         double vy = this.cam.y - (y0 + y1) * 0.5;
         double vz = this.cam.z - (z0 + z1) * 0.5;
         double sx = dy * vz - dz * vy;
         double sy = dz * vx - dx * vz;
         double sz = dx * vy - dy * vx;
         double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
         if (!(len < 1.0E-6)) {
            sx = sx / len * halfWidth;
            sy = sy / len * halfWidth;
            sz = sz / len * halfWidth;
            float ax = (float)(x0 - this.cam.x);
            float ay = (float)(y0 - this.cam.y);
            float az = (float)(z0 - this.cam.z);
            float bx = (float)(x1 - this.cam.x);
            float by = (float)(y1 - this.cam.y);
            float bz = (float)(z1 - this.cam.z);
            int a = clamp(alpha);
            this.buf.vertex(this.matrix, ax - (float)sx, ay - (float)sy, az - (float)sz).color(r, g, b, a);
            this.buf.vertex(this.matrix, ax + (float)sx, ay + (float)sy, az + (float)sz).color(r, g, b, a);
            this.buf.vertex(this.matrix, bx + (float)sx, by + (float)sy, bz + (float)sz).color(r, g, b, a);
            this.buf.vertex(this.matrix, bx - (float)sx, by - (float)sy, bz - (float)sz).color(r, g, b, a);
         }
      }
   }

   private void ring(double cx, double y, double cz, double radius, double thickness, int r, int g, int b, int alpha) {
      if (alpha > 2) {
         int segments = 40;
         float fy = (float)(y - this.cam.y);
         int a = clamp(alpha);

         for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2) * i / segments;
            double a1 = (Math.PI * 2) * (i + 1) / segments;
            double in = radius - thickness;
            double out = radius + thickness;
            float x0i = (float)(cx + Math.cos(a0) * in - this.cam.x);
            float z0i = (float)(cz + Math.sin(a0) * in - this.cam.z);
            float x0o = (float)(cx + Math.cos(a0) * out - this.cam.x);
            float z0o = (float)(cz + Math.sin(a0) * out - this.cam.z);
            float x1i = (float)(cx + Math.cos(a1) * in - this.cam.x);
            float z1i = (float)(cz + Math.sin(a1) * in - this.cam.z);
            float x1o = (float)(cx + Math.cos(a1) * out - this.cam.x);
            float z1o = (float)(cz + Math.sin(a1) * out - this.cam.z);
            this.buf.vertex(this.matrix, x0i, fy, z0i).color(r, g, b, 0);
            this.buf.vertex(this.matrix, x0o, fy, z0o).color(r, g, b, a);
            this.buf.vertex(this.matrix, x1o, fy, z1o).color(r, g, b, a);
            this.buf.vertex(this.matrix, x1i, fy, z1i).color(r, g, b, 0);
         }
      }
   }

   private void skyStrikes(
      BlockPos pos, double cx, double cz, double baseY, double topY, double time, double scale, int r, int g, int b, int hr, int hg, int hb, float brightness
   ) {
      double skyY = Math.min(topY, Math.max(baseY + 60.0, this.cam.y + 90.0));

      for (int channel = 0; channel < 2; channel++) {
         double period = channel == 0 ? 1.1 : 1.7;
         double local = (time + channel * 0.55) / period;
         long strike = (long)Math.floor(local);
         double age = (local - strike) * period;
         double life = 0.32;
         if (!(age > life)) {
            double flick = age < 0.06 ? 1.0 : (age < 0.1 ? 0.35 : (age < 0.16 ? 1.0 : 1.0 - (age - 0.16) / (life - 0.16)));
            float intensity = (float)Math.max(0.0, flick) * brightness;
            Random random = new Random(pos.asLong() * 92821L + strike * 7919L + channel * 104729L);
            double[] xs = new double[65];
            double[] ys = new double[65];
            double[] zs = new double[65];
            xs[0] = cx + (random.nextDouble() - 0.5) * 6.0;
            ys[0] = skyY;
            zs[0] = cz + (random.nextDouble() - 0.5) * 6.0;
            xs[64] = cx;
            ys[64] = baseY;
            zs[64] = cz;
            this.displace(random, xs, ys, zs, 0, 64, 0.22);
            double coreW = 0.05 * scale;
            double glowW = 0.32 * scale;

            for (int i = 0; i < 64; i++) {
               this.segment(xs[i], ys[i], zs[i], xs[i + 1], ys[i + 1], zs[i + 1], glowW, r, g, b, (int)(110.0F * intensity));
               this.segment(
                  xs[i], ys[i], zs[i], xs[i + 1], ys[i + 1], zs[i + 1], coreW, 255, Math.min(255, hg + 60), Math.min(255, hb + 60), (int)(255.0F * intensity)
               );
               if (i > 4 && i < 58 && random.nextInt(9) == 0) {
                  double bx = xs[i];
                  double by = ys[i];
                  double bz = zs[i];
                  double dir = random.nextDouble() * Math.PI * 2.0;
                  int steps = 3 + random.nextInt(5);

                  for (int s = 0; s < steps; s++) {
                     double fade = 1.0 - (double)s / steps;
                     double nx = bx + Math.cos(dir) * (0.6 + random.nextDouble());
                     double ny = by - (0.8 + random.nextDouble() * 1.6);
                     double nz = bz + Math.sin(dir) * (0.6 + random.nextDouble());
                     dir += (random.nextDouble() - 0.5) * 1.2;
                     this.segment(bx, by, bz, nx, ny, nz, glowW * 0.5, r, g, b, (int)(70.0F * intensity * fade));
                     this.segment(bx, by, bz, nx, ny, nz, coreW * 0.6, hr, hg, hb, (int)(200.0F * intensity * fade));
                     bx = nx;
                     by = ny;
                     bz = nz;
                  }
               }
            }

            this.flare(cx, baseY - 0.5, cz, 3.2 * Math.min(scale, 2.5), 255, Math.min(255, hg + 60), Math.min(255, hb + 60), r, g, b, (int)(255.0F * intensity));
         }
      }
   }

   private void displace(Random random, double[] xs, double[] ys, double[] zs, int a, int b, double rough) {
      if (b - a >= 2) {
         int m = (a + b) / 2;
         double len = Math.abs(ys[b] - ys[a]) + Math.hypot(xs[b] - xs[a], zs[b] - zs[a]);
         double off = len * rough;
         xs[m] = (xs[a] + xs[b]) * 0.5 + (random.nextDouble() - 0.5) * off;
         ys[m] = (ys[a] + ys[b]) * 0.5 + (random.nextDouble() - 0.5) * off * 0.3;
         zs[m] = (zs[a] + zs[b]) * 0.5 + (random.nextDouble() - 0.5) * off;
         this.displace(random, xs, ys, zs, a, m, rough);
         this.displace(random, xs, ys, zs, m, b, rough);
      }
   }

   private void flare(double cx, double cy, double cz, double radius, int r, int g, int b, int er, int eg, int eb, int alpha) {
      if (alpha > 2) {
         Vec3d look = new Vec3d(this.cam.x - cx, this.cam.y - cy, this.cam.z - cz);
         if (!(look.lengthSquared() < 1.0E-6)) {
            look = look.normalize();
            Vec3d up = Math.abs(look.y) > 0.95 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
            Vec3d right = up.crossProduct(look).normalize();
            Vec3d upv = look.crossProduct(right).normalize();
            float x = (float)(cx - this.cam.x);
            float y = (float)(cy - this.cam.y);
            float z = (float)(cz - this.cam.z);
            int a = clamp(alpha);
            int segments = 24;

            for (int i = 0; i < segments; i++) {
               double a0 = (Math.PI * 2) * i / segments;
               double a1 = (Math.PI * 2) * (i + 1) / segments;
               Vec3d p0 = right.multiply(Math.cos(a0) * radius).add(upv.multiply(Math.sin(a0) * radius));
               Vec3d p1 = right.multiply(Math.cos(a1) * radius).add(upv.multiply(Math.sin(a1) * radius));
               this.buf.vertex(this.matrix, x, y, z).color(r, g, b, a);
               this.buf.vertex(this.matrix, x + (float)p0.x, y + (float)p0.y, z + (float)p0.z).color(er, eg, eb, 0);
               this.buf.vertex(this.matrix, x + (float)p1.x, y + (float)p1.y, z + (float)p1.z).color(er, eg, eb, 0);
               this.buf.vertex(this.matrix, x, y, z).color(r, g, b, a);
            }
         }
      }
   }

   private double[] side(double cx, double cz) {
      double tx = this.cam.x - cx;
      double tz = this.cam.z - cz;
      double len = Math.sqrt(tx * tx + tz * tz);
      return len < 1.0E-4 ? new double[]{1.0, 0.0} : new double[]{-tz / len, tx / len};
   }

   private static int clamp(int v) {
      return Math.max(0, Math.min(255, v));
   }
}
