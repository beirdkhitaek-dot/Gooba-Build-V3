package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.render.Tracers;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class EspRenderUtil implements IMinecraft {
   private static final BufferAllocator FILL_ALLOCATOR = new BufferAllocator(524288);
   private static final BufferAllocator LINE_ALLOCATOR = new BufferAllocator(524288);
   private static final List<EspRenderUtil.Entry> ENTRIES = new ArrayList<>();
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "esp_fill"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.TRANSLUCENT)
         .build()
   );
   private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "esp_lines"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.TRANSLUCENT)
         .build()
   );
   private static final RenderLayer FILL_LAYER = RenderLayer.of(
      "goobaa_esp_fill", RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(65536).build()
   );
   private static final RenderLayer LINE_LAYER = RenderLayer.of(
      "goobaa_esp_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(65536).build()
   );
   private static double headEye = Double.NaN;
   private static long headEyeTime;

   private EspRenderUtil() {
   }

   public static void begin() {
      ENTRIES.clear();
   }

   public static void add(Box box, int color, boolean tracer) {
      ENTRIES.add(new EspRenderUtil.Entry(box, color, -1, tracer));
   }

   public static void add(Box box, int color, int tracerAlpha, boolean tracer) {
      ENTRIES.add(new EspRenderUtil.Entry(box, color, tracerAlpha, tracer));
   }

   public static void draw(MatrixStack matrices) {
      if (!ENTRIES.isEmpty() && mc.gameRenderer != null) {
         Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
         Vec3d tracerStart = tracerOrigin(camera);
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         Immediate fillImmediate = VertexConsumerProvider.immediate(FILL_ALLOCATOR);
         VertexConsumer fills = fillImmediate.getBuffer(FILL_LAYER);
         Vec3d forward = Vec3d.fromPolar(mc.gameRenderer.getCamera().getPitch(), mc.gameRenderer.getCamera().getYaw());
         double fx = forward.x;
         double fy = forward.y;
         double fz = forward.z;

         for (EspRenderUtil.Entry entry : ENTRIES) {
            if (entry.color >>> 24 != 0) {
               Box b = entry.box;
               float x0 = (float)(b.minX - camera.x);
               float y0 = (float)(b.minY - camera.y);
               float z0 = (float)(b.minZ - camera.z);
               float x1 = (float)(b.maxX - camera.x);
               float y1 = (float)(b.maxY - camera.y);
               float z1 = (float)(b.maxZ - camera.z);
               double cx = (x0 + x1) * 0.5;
               double cy = (y0 + y1) * 0.5;
               double cz = (z0 + z1) * 0.5;
               double radius = 0.5 * Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
               if (!(cx * fx + cy * fy + cz * fz < -radius)) {
                  fillRaw(fills, matrix, x0, y0, z0, x1, y1, z1, entry.color);
               }
            }
         }

         fillImmediate.draw(FILL_LAYER);
         boolean hasTracers = false;

         for (EspRenderUtil.Entry entryx : ENTRIES) {
            if (entryx.tracer) {
               hasTracers = true;
               break;
            }
         }

         if (hasTracers) {
            Immediate lineImmediate = VertexConsumerProvider.immediate(LINE_ALLOCATOR);
            VertexConsumer lines = lineImmediate.getBuffer(LINE_LAYER);

            for (EspRenderUtil.Entry entryxx : ENTRIES) {
               if (entryxx.tracer) {
                  Box b = entryxx.box;
                  int tracerColor = entryxx.tracerAlpha >= 0 ? ColorUtil.replAlpha(entryxx.color, entryxx.tracerAlpha) : entryxx.color;
                  line(
                     lines,
                     matrix,
                     (float)tracerStart.x,
                     (float)tracerStart.y,
                     (float)tracerStart.z,
                     (float)((b.minX + b.maxX) * 0.5 - camera.x),
                     (float)((b.minY + b.maxY) * 0.5 - camera.y),
                     (float)((b.minZ + b.maxZ) * 0.5 - camera.z),
                     tracerColor
                  );
               }
            }

            lineImmediate.draw(LINE_LAYER);
         }

         ENTRIES.clear();
      }
   }

   public static Vec3d tracerOrigin(Vec3d camera) {
      Vec3d inFront = Vec3d.fromPolar(mc.gameRenderer.getCamera().getPitch(), mc.gameRenderer.getCamera().getYaw()).multiply(0.1);
      if (mc.player != null && Tracers.fromHead()) {
         Freecam freecam = Freecam.get();
         boolean freecamOn = freecam != null && freecam.isActive();
         if (!freecamOn && mc.options.getPerspective().isFirstPerson()) {
            headEye = Double.NaN;
            return inFront;
         } else {
            float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
            double targetEye = mc.player.getStandingEyeHeight();
            long now = System.nanoTime();
            if (Double.isNaN(headEye)) {
               headEye = targetEye;
            } else {
               double dt = Math.min(0.1, (now - headEyeTime) / 1.0E9);
               headEye = headEye + (targetEye - headEye) * (1.0 - Math.exp(-dt * 14.0));
            }

            headEyeTime = now;
            Vec3d feet = mc.player.getLerpedPos(tickDelta);
            return new Vec3d(feet.x - camera.x, feet.y + headEye - camera.y, feet.z - camera.z);
         }
      } else {
         return inFront;
      }
   }

   public static float pixelSize() {
      float fov = ((Integer)mc.options.getFov().getValue()).floatValue();

      try {
         fov = mc.gameRenderer.getFov(mc.gameRenderer.getCamera(), mc.getRenderTickCounter().getTickProgress(true), true);
      } catch (Throwable var2) {
      }

      int h = Math.max(1, mc.getWindow().getFramebufferHeight());
      return (float)(2.0 * Math.tan(Math.toRadians(fov) * 0.5) / h);
   }

   public static void tracer(VertexConsumer quads, Matrix4f m, Vec3d start, Vec3d end, int color, float pixel) {
      Vec3d dir = end.subtract(start);
      if (!(dir.lengthSquared() < 1.0E-8)) {
         int rgb = color & 16777215;
         float a = (color >>> 24) / 255.0F;
         float aStart = a;
         float aEnd = a;
         Vec3d sideS = side(dir, start);
         Vec3d sideE = side(dir, end);
         float ws = (float)Math.max(start.length(), 0.05) * pixel;
         float we = (float)Math.max(end.length(), 0.05) * pixel;
         float[] off = new float[]{-1.5F, -1.0F, 1.0F, 1.5F};
         float[] fac = new float[]{0.0F, 1.0F, 1.0F, 0.0F};

         for (int i = 0; i < off.length - 1; i++) {
            Vec3d s0 = start.add(sideS.multiply(off[i] * ws));
            Vec3d s1 = start.add(sideS.multiply(off[i + 1] * ws));
            Vec3d e0 = end.add(sideE.multiply(off[i] * we));
            Vec3d e1 = end.add(sideE.multiply(off[i + 1] * we));
            int cs0 = alpha(rgb, aStart * fac[i]);
            int cs1 = alpha(rgb, aStart * fac[i + 1]);
            int ce0 = alpha(rgb, aEnd * fac[i]);
            int ce1 = alpha(rgb, aEnd * fac[i + 1]);
            quads.vertex(m, (float)s0.x, (float)s0.y, (float)s0.z).color(cs0);
            quads.vertex(m, (float)e0.x, (float)e0.y, (float)e0.z).color(ce0);
            quads.vertex(m, (float)e1.x, (float)e1.y, (float)e1.z).color(ce1);
            quads.vertex(m, (float)s1.x, (float)s1.y, (float)s1.z).color(cs1);
         }
      }
   }

   private static Vec3d side(Vec3d dir, Vec3d at) {
      Vec3d s = dir.crossProduct(at);
      double len = s.length();
      if (len < 1.0E-9) {
         s = dir.crossProduct(new Vec3d(0.0, 1.0, 0.0));
         len = s.length();
         if (len < 1.0E-9) {
            return new Vec3d(1.0, 0.0, 0.0);
         }
      }

      return s.multiply(1.0 / len);
   }

   private static int alpha(int rgb, float a) {
      return Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24 | rgb;
   }

   public static void drawCustom(MatrixStack matrices, EspRenderUtil.Geometry geometry) {
      if (mc.gameRenderer != null) {
         Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         Immediate fillImmediate = VertexConsumerProvider.immediate(FILL_ALLOCATOR);
         Immediate lineImmediate = VertexConsumerProvider.immediate(LINE_ALLOCATOR);
         geometry.write(matrix, fillImmediate.getBuffer(FILL_LAYER), lineImmediate.getBuffer(LINE_LAYER), camera);
         fillImmediate.draw(FILL_LAYER);
         lineImmediate.draw(LINE_LAYER);
      }
   }

   public static void vertex(VertexConsumer b, Matrix4f m, float x, float y, float z, int c) {
      b.vertex(m, x, y, z).color(c);
   }

   private static void fillRaw(VertexConsumer b, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int color) {
      quad(b, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color);
      quad(b, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, color);
      quad(b, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color);
      quad(b, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, color);
      quad(b, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color);
      quad(b, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, color);
   }

   private static void fill(VertexConsumer b, Matrix4f m, Box box, int color) {
      float x0 = (float)box.minX;
      float y0 = (float)box.minY;
      float z0 = (float)box.minZ;
      float x1 = (float)box.maxX;
      float y1 = (float)box.maxY;
      float z1 = (float)box.maxZ;
      quad(b, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color);
      quad(b, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, color);
      quad(b, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color);
      quad(b, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, color);
      quad(b, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color);
      quad(b, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, color);
   }

   private static void outline(VertexConsumer b, Matrix4f m, Box q, int c) {
      float x0 = (float)q.minX;
      float y0 = (float)q.minY;
      float z0 = (float)q.minZ;
      float x1 = (float)q.maxX;
      float y1 = (float)q.maxY;
      float z1 = (float)q.maxZ;
      line(b, m, x0, y0, z0, x1, y0, z0, c);
      line(b, m, x1, y0, z0, x1, y0, z1, c);
      line(b, m, x1, y0, z1, x0, y0, z1, c);
      line(b, m, x0, y0, z1, x0, y0, z0, c);
      line(b, m, x0, y1, z0, x1, y1, z0, c);
      line(b, m, x1, y1, z0, x1, y1, z1, c);
      line(b, m, x1, y1, z1, x0, y1, z1, c);
      line(b, m, x0, y1, z1, x0, y1, z0, c);
      line(b, m, x0, y0, z0, x0, y1, z0, c);
      line(b, m, x1, y0, z0, x1, y1, z0, c);
      line(b, m, x1, y0, z1, x1, y1, z1, c);
      line(b, m, x0, y0, z1, x0, y1, z1, c);
   }

   private static void quad(
      VertexConsumer b, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int c
   ) {
      b.vertex(m, x0, y0, z0).color(c);
      b.vertex(m, x1, y1, z1).color(c);
      b.vertex(m, x2, y2, z2).color(c);
      b.vertex(m, x3, y3, z3).color(c);
   }

   private static void line(VertexConsumer b, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
      b.vertex(m, x0, y0, z0).color(c);
      b.vertex(m, x1, y1, z1).color(c);
   }

   @Environment(EnvType.CLIENT)
   private record Entry(Box box, int color, int tracerAlpha, boolean tracer) {
   }

   @FunctionalInterface
   @Environment(EnvType.CLIENT)
   public interface Geometry {
      void write(Matrix4f var1, VertexConsumer var2, VertexConsumer var3, Vec3d var4);
   }
}
