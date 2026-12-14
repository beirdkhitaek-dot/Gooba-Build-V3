package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.Entity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
final class HitSplashFx {
   private static final int CELL = 256;
   private static final int COLS = 4;
   private static final int ROWS = 2;
   private static final int VARIANTS = 8;
   private static final Identifier INK = Identifier.of("client", "textures/fx/hit_splash_ink");
   private static final Identifier GLOW = Identifier.of("client", "textures/fx/hit_splash_glow");
   private static final Identifier DOT = Identifier.of("client", "textures/fx/hit_splash_dot");
   private static final int MAX_SPLATS = 28;
   static final float SPLAT_SECONDS = 4.5F;
   private static final float STREAK_SECONDS = 0.5F;
   private static final RenderPipeline INK_PIPELINE = textured("hit_splash_ink", BlendFunction.TRANSLUCENT);
   private static final RenderPipeline GLOW_PIPELINE = textured("hit_splash_glow", BlendFunction.LIGHTNING);
   private static final RenderLayer INK_LAYER = layer("client_hit_splash_ink", INK_PIPELINE, INK);
   private static final RenderLayer GLOW_LAYER = layer("client_hit_splash_glow", GLOW_PIPELINE, GLOW);
   private static final RenderLayer DOT_LAYER = layer("client_hit_splash_dot", GLOW_PIPELINE, DOT);
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static final List<HitSplashFx.Splat> SPLATS = new CopyOnWriteArrayList<>();
   private static final List<HitSplashFx.Streak> STREAKS = new CopyOnWriteArrayList<>();
   private static final Random RANDOM = new Random();
   private static volatile int[][] pending;
   private static volatile boolean started;
   private static volatile boolean ready;

   private HitSplashFx() {
   }

   private static RenderPipeline textured(String name, BlendFunction blend) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
            .withLocation(Identifier.of("client", "pipeline/" + name))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withSampler("Sampler0")
            .withBlend(blend)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .build()
      );
   }

   private static RenderLayer layer(String name, RenderPipeline pipeline, Identifier texture) {
      return RenderLayer.of(
         name,
         RenderSetup.builder(pipeline)
            .texture("Sampler0", texture, () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
            .expectedBufferSize(4096)
            .build()
      );
   }

   static void hit(Entity target, long now) {
      prepare();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null) {
         Vec3d feet = target.getEntityPos();
         double centreY = target.getY() + target.getHeight() * 0.55;
         BlockHitResult ground = mc.world
            .raycast(
               new RaycastContext(feet.add(0.0, 0.3, 0.0), feet.add(0.0, -6.0, 0.0), ShapeType.COLLIDER, FluidHandling.ANY, target)
            );
         if (ground.getType() == Type.BLOCK) {
            Vec3d at = ground.getPos();
            double jx = (RANDOM.nextDouble() - 0.5) * 0.5;
            double jz = (RANDOM.nextDouble() - 0.5) * 0.5;
            float size = 2.2F + RANDOM.nextFloat() * 0.8F;
            SPLATS.add(
               new HitSplashFx.Splat(
                  at.x + jx,
                  at.y + 0.012 + SPLATS.size() * 6.0E-4,
                  at.z + jz,
                  RANDOM.nextFloat() * (float) (Math.PI * 2),
                  size,
                  RANDOM.nextInt(8),
                  now
               )
            );

            while (SPLATS.size() > 28) {
               SPLATS.remove(0);
            }
         }

         Vec3d centre = new Vec3d(target.getX(), centreY, target.getZ());
         int n = 7 + RANDOM.nextInt(4);

         for (int i = 0; i < n; i++) {
            double a = (i + RANDOM.nextDouble() * 0.7) / n * Math.PI * 2.0;
            double up = -0.25 + RANDOM.nextDouble() * 0.85;
            Vec3d dir = new Vec3d(Math.cos(a), up, Math.sin(a)).normalize();
            Vec3d from = centre.add(dir.multiply(0.25 + RANDOM.nextDouble() * 0.15))
               .add(0.0, (RANDOM.nextDouble() - 0.5) * target.getHeight() * 0.5, 0.0);
            STREAKS.add(new HitSplashFx.Streak(from, dir, 0.5F + RANDOM.nextFloat() * 0.45F, 0.8F + RANDOM.nextFloat() * 0.9F, now));
         }
      }
   }

   static void clear() {
      SPLATS.clear();
      STREAKS.clear();
   }

   static void render(Matrix4f view, Vec3d cam, long now, int ink, int glow, float brightness) {
      SPLATS.removeIf(sx -> (float)(now - sx.born) > 4500.0F);
      STREAKS.removeIf(sx -> (float)(now - sx.born) > 500.0F);
      if (!SPLATS.isEmpty() || !STREAKS.isEmpty()) {
         upload();
         Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
         if (ready && !SPLATS.isEmpty()) {
            VertexConsumer out = imm.getBuffer(INK_LAYER);

            for (HitSplashFx.Splat s : SPLATS) {
               splat(out, view, cam, s, now, ink, false, brightness);
            }

            imm.draw(INK_LAYER);
            out = imm.getBuffer(GLOW_LAYER);

            for (HitSplashFx.Splat s : SPLATS) {
               splat(out, view, cam, s, now, glow, true, brightness);
            }

            imm.draw(GLOW_LAYER);
            out = imm.getBuffer(DOT_LAYER);

            for (HitSplashFx.Splat s : SPLATS) {
               core(out, view, cam, s, now, brightness);
            }

            imm.draw(DOT_LAYER);
         }

         if (ready && !STREAKS.isEmpty()) {
            VertexConsumer out = imm.getBuffer(DOT_LAYER);

            for (HitSplashFx.Streak s : STREAKS) {
               streak(out, view, cam, s, now, glow, brightness);
            }

            imm.draw(DOT_LAYER);
         }
      }
   }

   private static float clamp01(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static float spread(float t) {
      float k = clamp01(t / 0.2F);
      float u = k - 1.0F;
      return 0.35F + 0.65F * (1.0F + 2.4F * u * u * u + 1.4F * u * u);
   }

   private static float fade(float t) {
      return 1.0F - clamp01((t - 2.9F) / 1.6F);
   }

   private static void splat(VertexConsumer out, Matrix4f view, Vec3d cam, HitSplashFx.Splat s, long now, int color, boolean glow, float brightness) {
      float t = (float)(now - s.born) / 1000.0F;
      float r = s.size * 0.5F * spread(t);
      float a = fade(t);
      if (glow) {
         a *= brightness * (0.75F + 1.1F * (float)Math.exp(-t / 0.18F));
      } else {
         a *= 0.86F;
      }

      int argb = withAlpha(color, a);
      int cell = s.variant;
      float u0 = cell % 4 / 4.0F;
      float v0 = cell / 4 / 2.0F;
      float u1 = u0 + 0.25F;
      float v1 = v0 + 0.5F;
      float c = (float)Math.cos(s.angle) * r;
      float sn = (float)Math.sin(s.angle) * r;
      float x = (float)(s.x - cam.x);
      float y = (float)(s.y - cam.y);
      float z = (float)(s.z - cam.z);
      out.vertex(view, x - c + sn, y, z - sn - c).texture(u0, v0).color(argb);
      out.vertex(view, x - c - sn, y, z - sn + c).texture(u0, v1).color(argb);
      out.vertex(view, x + c - sn, y, z + sn + c).texture(u1, v1).color(argb);
      out.vertex(view, x + c + sn, y, z + sn - c).texture(u1, v0).color(argb);
   }

   private static void core(VertexConsumer out, Matrix4f view, Vec3d cam, HitSplashFx.Splat s, long now, float brightness) {
      float t = (float)(now - s.born) / 1000.0F;
      float flash = (float)Math.exp(-t / 0.22F);
      float r = s.size * (0.2F + 0.16F * flash) * spread(t);
      int argb = withAlpha(-1, fade(t) * brightness * (0.45F + 0.9F * flash));
      float x = (float)(s.x - cam.x);
      float y = (float)(s.y - cam.y) + 0.002F;
      float z = (float)(s.z - cam.z);
      out.vertex(view, x - r, y, z - r).texture(0.0F, 0.0F).color(argb);
      out.vertex(view, x - r, y, z + r).texture(0.0F, 1.0F).color(argb);
      out.vertex(view, x + r, y, z + r).texture(1.0F, 1.0F).color(argb);
      out.vertex(view, x + r, y, z - r).texture(1.0F, 0.0F).color(argb);
   }

   private static void streak(VertexConsumer out, Matrix4f view, Vec3d cam, HitSplashFx.Streak s, long now, int color, float brightness) {
      float t = (float)(now - s.born) / 1000.0F / 0.5F;
      if (!(t >= 1.0F)) {
         float go = 1.0F - (1.0F - t) * (1.0F - t);
         float tail = s.reach * go;
         float len = s.length * (1.0F - t * 0.7F);
         Vec3d head = s.from.add(s.dir.multiply(tail + len));
         Vec3d back = s.from.add(s.dir.multiply(tail));
         float a = brightness * (t < 0.12F ? t / 0.12F : 1.0F - (t - 0.12F) / 0.88F);
         ribbon(out, view, cam, back, head, 0.11F, withAlpha(color, a * 0.6F));
         ribbon(out, view, cam, back, head, 0.035F, withAlpha(-1, a));
      }
   }

   private static void ribbon(VertexConsumer out, Matrix4f view, Vec3d cam, Vec3d a, Vec3d b, float width, int argb) {
      Vector3f p = new Vector3f((float)(a.x - cam.x), (float)(a.y - cam.y), (float)(a.z - cam.z));
      Vector3f q = new Vector3f((float)(b.x - cam.x), (float)(b.y - cam.y), (float)(b.z - cam.z));
      Vector3f along = new Vector3f(q).sub(p);
      Vector3f side = new Vector3f(along).cross(new Vector3f(p).add(q).mul(0.5F));
      if (!(side.lengthSquared() < 1.0E-10F)) {
         side.normalize(width);
         out.vertex(view, p.x - side.x, p.y - side.y, p.z - side.z).texture(0.0F, 0.0F).color(argb);
         out.vertex(view, p.x + side.x, p.y + side.y, p.z + side.z).texture(0.0F, 1.0F).color(argb);
         out.vertex(view, q.x + side.x, q.y + side.y, q.z + side.z).texture(1.0F, 1.0F).color(argb);
         out.vertex(view, q.x - side.x, q.y - side.y, q.z - side.z).texture(1.0F, 0.0F).color(argb);
      }
   }

   private static int withAlpha(int rgb, float a) {
      return Math.round(clamp01(a) * 255.0F) << 24 | rgb & 16777215;
   }

   static void prepare() {
      if (!started) {
         started = true;
         Thread t = new Thread(() -> {
            int w = 1024;
            int h = 512;
            int[] ink = new int[w * h];
            int[] glow = new int[w * h];

            for (int v = 0; v < 8; v++) {
               drawSplash(new Random(369061L * (v + 7)), ink, glow, w, v % 4 * 256, v / 4 * 256);
            }

            int[] dot = new int[4096];

            for (int y = 0; y < 64; y++) {
               for (int x = 0; x < 64; x++) {
                  float dx = (x + 0.5F) / 32.0F - 1.0F;
                  float dy = (y + 0.5F) / 32.0F - 1.0F;
                  float d = (float)Math.sqrt(dx * dx + dy * dy);
                  float g = d >= 1.0F ? 0.0F : (float)Math.exp(-d * d * 4.5F) * (1.0F - d * d);
                  int c = Math.round(clamp01(g) * 255.0F);
                  dot[y * 64 + x] = 0xFF000000 | c << 16 | c << 8 | c;
               }
            }

            pending = new int[][]{ink, glow, dot};
         }, "Goobaa-HitSplash");
         t.setDaemon(true);
         t.start();
      }
   }

   private static void upload() {
      int[][] p = pending;
      if (p != null && !ready) {
         pending = null;
         register(INK, p[0], 1024, 512);
         register(GLOW, p[1], 1024, 512);
         register(DOT, p[2], 64, 64);
         ready = true;
      }
   }

   private static void register(Identifier id, int[] argb, int w, int h) {
      NativeImage image = new NativeImage(w, h, false);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            image.setColorArgb(x, y, argb[y * w + x]);
         }
      }

      NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "goobaa " + id.getPath(), image);
      texture.upload();
      MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
   }

   private static float smin(float a, float b, float k) {
      float h = clamp01(0.5F + 0.5F * (b - a) / k);
      return b + (a - b) * h - k * h * (1.0F - h);
   }

   private static float stroke(float px, float py, float ax, float ay, float bx, float by, float ra, float rb) {
      float vx = bx - ax;
      float vy = by - ay;
      float t = clamp01(((px - ax) * vx + (py - ay) * vy) / (vx * vx + vy * vy));
      float dx = px - ax - vx * t;
      float dy = py - ay - vy * t;
      return (float)Math.sqrt(dx * dx + dy * dy) - (ra + (rb - ra) * t);
   }

   private static void drawSplash(Random rnd, int[] ink, int[] glow, int stride, int ox, int oy) {
      int arms = 8 + rnd.nextInt(4);
      float[][] arm = new float[arms][];
      float turn = rnd.nextFloat() * (float) (Math.PI * 2);

      for (int i = 0; i < arms; i++) {
         float a = turn + (i + (rnd.nextFloat() - 0.5F) * 0.6F) / arms * (float) (Math.PI * 2);
         boolean longArm = i % 2 == 0 || rnd.nextFloat() < 0.35F;
         float len = longArm ? 0.5F + rnd.nextFloat() * 0.36F : 0.3F + rnd.nextFloat() * 0.14F;
         float bend = (rnd.nextFloat() - 0.5F) * 0.35F;
         float mid = a + bend * 0.5F;
         float end = a + bend;
         float w0 = 0.07F + rnd.nextFloat() * 0.04F;
         float w1 = longArm ? 0.016F + rnd.nextFloat() * 0.012F : 0.008F;
         float drop = longArm ? 0.03F + rnd.nextFloat() * 0.03F : 0.0F;
         float gap = longArm && rnd.nextFloat() < 0.4F ? 0.05F + rnd.nextFloat() * 0.05F : 0.0F;
         arm[i] = new float[]{
            0.1F * (float)Math.cos(a),
            0.1F * (float)Math.sin(a),
            len * 0.55F * (float)Math.cos(mid),
            len * 0.55F * (float)Math.sin(mid),
            len * (float)Math.cos(end),
            len * (float)Math.sin(end),
            w0,
            w1,
            drop,
            (len + drop * 0.6F + gap) * (float)Math.cos(end),
            (len + drop * 0.6F + gap) * (float)Math.sin(end)
         };
      }

      int drops = 20 + rnd.nextInt(14);
      float[][] drop = new float[drops][];

      for (int i = 0; i < drops; i++) {
         float a = rnd.nextFloat() * (float) (Math.PI * 2);
         float d = 0.42F + rnd.nextFloat() * 0.5F;
         drop[i] = new float[]{
            d * (float)Math.cos(a), d * (float)Math.sin(a), 0.008F + rnd.nextFloat() * rnd.nextFloat() * 0.035F, a, 1.3F + rnd.nextFloat() * 1.2F
         };
      }

      float wob1 = rnd.nextFloat() * 6.28F;
      float wob2 = rnd.nextFloat() * 6.28F;
      float pixel = 0.0078125F;

      for (int y = 0; y < 256; y++) {
         for (int x = 0; x < 256; x++) {
            float px = (x + 0.5F) / 256.0F * 2.0F - 1.0F;
            float py = (y + 0.5F) / 256.0F * 2.0F - 1.0F;
            float r = (float)Math.sqrt(px * px + py * py);
            float th = (float)Math.atan2(py, px);
            float d = r - (0.19F + 0.025F * (float)Math.sin(5.0F * th + wob1) + 0.015F * (float)Math.sin(9.0F * th + wob2));
            float dropD = 10.0F;

            for (float[] m : arm) {
               float s = Math.min(
                  stroke(px, py, m[0], m[1], m[2], m[3], m[6], (m[6] + m[7]) * 0.5F), stroke(px, py, m[2], m[3], m[4], m[5], (m[6] + m[7]) * 0.5F, m[7])
               );
               d = smin(d, s, 0.045F);
               if (m[8] > 0.0F) {
                  float dx = px - m[9];
                  float dy = py - m[10];
                  float blob = (float)Math.sqrt(dx * dx + dy * dy) - m[8];
                  d = smin(d, blob, 0.025F);
               }
            }

            for (float[] mx : drop) {
               float dx = px - mx[0];
               float dy = py - mx[1];
               float c = (float)Math.cos(mx[3]);
               float s = (float)Math.sin(mx[3]);
               float along = (dx * c + dy * s) / mx[4];
               float across = -dx * s + dy * c;
               dropD = Math.min(dropD, (float)Math.sqrt(along * along + across * across) - mx[2]);
            }

            float shape = Math.min(d, dropD);
            float edge = clamp01((0.985F - r) / 0.03F);
            float alpha = clamp01(0.5F - shape / pixel) * edge;
            float outside = Math.max(shape, 0.0F);
            float g = 0.5F * (float)Math.exp(-outside / 0.05F) * edge
               + alpha * (0.3F + 0.45F * (float)Math.exp(Math.min(shape, 0.0F) / 0.018F))
               + (dropD < 0.0F ? 0.35F : 0.0F) * edge
               + 0.55F * (float)Math.exp(-(r * r) / 0.0484F);
            int ia = Math.round(alpha * 255.0F);
            int ig = Math.round(clamp01(g) * 255.0F);
            int i = (oy + y) * stride + ox + x;
            ink[i] = ia << 24 | 16777215;
            glow[i] = 0xFF000000 | ig << 16 | ig << 8 | ig;
         }
      }
   }

   record Splat(double x, double y, double z, float angle, float size, int variant, long born) {
   }

   record Streak(Vec3d from, Vec3d dir, float length, float reach, long born) {
   }
}
