package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
final class HitGlow implements IMinecraft {
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "hit_glow"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LAYER = RenderLayer.of("goobaa_hit_glow", RenderSetup.builder(PIPELINE).expectedBufferSize(131072).build());
   private final HitEffect module;
   private final BufferAllocator allocator = new BufferAllocator(524288);
   private final List<HitGlow.Hit> hits = new CopyOnWriteArrayList<>();

   HitGlow(HitEffect module) {
      this.module = module;
   }

   void clear() {
      this.hits.clear();
   }

   void hit(LivingEntity entity, String style) {
      this.hits.removeIf(h -> h.entity == entity);
      this.hits.add(new HitGlow.Hit(entity, style, HitEffect.splashNow()));
   }

   void render(EventRender3D event) {
      double duration = this.module.glowDuration.getValue().floatValue() / 1000.0;
      long now = HitEffect.splashNow();
      this.hits.removeIf(h -> h.entity.isRemoved() || (now - h.start) / 1000.0 > duration);
      if (!this.hits.isEmpty() && mc.gameRenderer != null) {
         HitGlow.Draw d = new HitGlow.Draw();
         d.camera = mc.gameRenderer.getCamera().getCameraPos();
         d.m = event.getMatrixStack().peek().getPositionMatrix();
         d.rgb = (this.module.glowColorMode.is("Custom") ? this.module.glowColor.getValue() : ColorUtil.getClientColor1(0)) & 16777215;
         d.bright = this.module.glowBrightness.getValue();
         Immediate immediate = VertexConsumerProvider.immediate(this.allocator);
         d.b = immediate.getBuffer(LAYER);
         float tickDelta = event.getTickDelta();

         for (HitGlow.Hit hit : this.hits) {
            double p = MathHelper.clamp((now - hit.start) / 1000.0 / duration, 0.0, 1.0);
            String var13 = hit.style;
            byte var14 = -1;
            switch (var13.hashCode()) {
               case 119337911:
                  if (var13.equals("Scan Line")) {
                     var14 = 0;
                  }
               default:
                  switch (var14) {
                     case 0:
                        this.scan(d, hit, p, tickDelta);
                        break;
                     default:
                        this.wave(d, hit, p, tickDelta);
                  }
            }
         }

         immediate.draw(LAYER);
      }
   }

   private void wave(HitGlow.Draw d, HitGlow.Hit hit, double p, float tickDelta) {
      BodySilhouette s = BodySilhouette.of(hit.entity, d.camera, tickDelta);
      if (s != null) {
         double sweep = easeInOut(MathHelper.clamp((p - 0.12) / 0.88, 0.0, 1.0));
         double front = 1.12 - 1.24 * sweep;
         double soft = 0.1;
         float on = (float)Math.min(1.0, p / 0.04);
         s.fill(d, d.rgb, y -> on * 0.42F * (float)MathHelper.clamp((front - y) / soft + 0.5, 0.0, 1.0));
         int crest = HitGlow.Draw.whiter(d.rgb);
         s.fill(d, crest, y -> {
            double off = (y - front) / (soft * 0.8);
            return on * 0.38F * (float)Math.exp(-off * off) * (float)(1.0 - sweep * 0.3);
         });
      }
   }

   private void scan(HitGlow.Draw d, HitGlow.Hit hit, double p, float tickDelta) {
      LivingEntity entity = hit.entity;
      Vec3d feet = entity.getLerpedPos(tickDelta);
      double height = entity.getHeight();
      double radius = entity instanceof PlayerEntity ? 0.42 * height / 1.8 + 0.06 : entity.getWidth() * 0.6 + 0.05;
      double wobble = HitEffect.splashNow() % 100000L / 1000.0 * 4.0;
      double flashEnd = 0.16;
      if (p < flashEnd + 0.1) {
         double f = MathHelper.clamp(p / (flashEnd + 0.1), 0.0, 1.0);
         float flash = (float)(0.55 * (1.0 - f) * (1.0 - f));
         d.wave(feet, height * 0.5, radius + 0.01, height * 0.55, wobble, flash);
      }

      if (!(p < flashEnd * 0.6)) {
         double split = 0.55;
         double along;
         boolean goingDown;
         if (p < split) {
            along = 1.0 - easeInOut((p - flashEnd * 0.6) / (split - flashEnd * 0.6));
            goingDown = true;
         } else {
            along = easeInOut(Math.min(1.0, (p - split) / 0.33));
            goingDown = false;
         }

         float alpha = (float)(p < 0.88 ? Math.min(1.0, (p - flashEnd * 0.6) / 0.06) : 1.0 - (p - 0.88) / 0.12);
         double y = height * along;
         d.wave(feet, y, radius, 0.035, wobble, alpha);
         d.wave(feet, y, radius + 0.015, 0.14, wobble, alpha * 0.3F);
         double behind = height * MathHelper.clamp(goingDown ? along + 0.12 : along - 0.12, 0.0, 1.0);
         d.wave(feet, behind, radius, 0.09, wobble - 0.6, alpha * 0.18F);
      }
   }

   private static double easeInOut(double x) {
      x = MathHelper.clamp(x, 0.0, 1.0);
      return x * x * (3.0 - 2.0 * x);
   }

   private static final class Draw implements BodySilhouette.Pen {
      VertexConsumer b;
      Matrix4f m;
      Vec3d camera;
      int rgb;
      float bright;

      @Override
      public int argb(int color, float alpha) {
         return MathHelper.clamp(Math.round(alpha * this.bright * 255.0F), 0, 255) << 24 | color;
      }

      @Override
      public void v(Vec3d world, int c) {
         this.b
            .vertex(
               this.m,
               (float)(world.x - this.camera.x),
               (float)(world.y - this.camera.y),
               (float)(world.z - this.camera.z)
            )
            .color(c);
      }

      void ribbon(Vec3d a, Vec3d b, double width, float alpha) {
         this.ribbon(a, b, width, alpha, true);
      }

      void ribbon(Vec3d a, Vec3d b, double width, float alpha, boolean core) {
         this.ribbon(a, b, width, this.rgb, alpha, core);
      }

      @Override
      public void ribbon(Vec3d a, Vec3d b, double width, int rgb, float alpha, boolean core) {
         Vec3d dir = b.subtract(a);
         Vec3d side = dir.crossProduct(a.add(b).multiply(0.5).subtract(this.camera));
         double length = side.length();
         if (!(length < 1.0E-9)) {
            side = side.multiply(1.0 / length);
            this.strip(a, b, side, width, rgb, alpha);
            if (core) {
               this.strip(a, b, side, width * 0.28, whiter(rgb), alpha * 0.7F);
            }
         }
      }

      private void strip(Vec3d a, Vec3d b, Vec3d side, double width, int color, float alpha) {
         int mid = this.argb(color, alpha);
         Vec3d s = side.multiply(width);
         this.v(a.subtract(s), color);
         this.v(b.subtract(s), color);
         this.v(b, mid);
         this.v(a, mid);
         this.v(a, mid);
         this.v(b, mid);
         this.v(b.add(s), color);
         this.v(a.add(s), color);
      }

      void dot(Vec3d at, double size, float alpha) {
         Vec3d toCam = this.camera.subtract(at).normalize();
         Vec3d u = toCam.crossProduct(new Vec3d(0.0, 1.0, 0.0));
         if (u.lengthSquared() < 1.0E-6) {
            u = new Vec3d(1.0, 0.0, 0.0);
         }

         u = u.normalize();
         Vec3d w = toCam.crossProduct(u).normalize();
         int center = this.argb(this.rgb, alpha);
         int segments = 14;

         for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0 / segments;
            double a1 = (i + 1) * Math.PI * 2.0 / segments;
            this.v(at, center);
            this.v(at.add(u.multiply(Math.cos(a0) * size)).add(w.multiply(Math.sin(a0) * size)), this.rgb);
            this.v(at.add(u.multiply(Math.cos(a1) * size)).add(w.multiply(Math.sin(a1) * size)), this.rgb);
            this.v(at, center);
         }
      }

      void wave(Vec3d feet, double y, double radius, double half, double phase, float alpha) {
         if (!(alpha <= 0.01F)) {
            int mid = this.argb(this.rgb, alpha);
            int segments = 64;

            for (int i = 0; i < segments; i++) {
               double a0 = i * Math.PI * 2.0 / segments;
               double a1 = (i + 1) * Math.PI * 2.0 / segments;
               double y0 = feet.y + y + 0.05 * Math.sin(a0 * 2.0 + phase);
               double y1 = feet.y + y + 0.05 * Math.sin(a1 * 2.0 + phase);
               Vec3d p0 = new Vec3d(feet.x + Math.cos(a0) * radius, y0, feet.z + Math.sin(a0) * radius);
               Vec3d p1 = new Vec3d(feet.x + Math.cos(a1) * radius, y1, feet.z + Math.sin(a1) * radius);
               this.v(p0.add(0.0, -half, 0.0), this.rgb);
               this.v(p1.add(0.0, -half, 0.0), this.rgb);
               this.v(p1, mid);
               this.v(p0, mid);
               this.v(p0, mid);
               this.v(p1, mid);
               this.v(p1.add(0.0, half, 0.0), this.rgb);
               this.v(p0.add(0.0, half, 0.0), this.rgb);
            }
         }
      }

      static int whiter(int rgb) {
         int r = ((rgb >> 16 & 0xFF) * 2 + 255) / 3;
         int g = ((rgb >> 8 & 0xFF) * 2 + 255) / 3;
         int b = ((rgb & 0xFF) * 2 + 255) / 3;
         return r << 16 | g << 8 | b;
      }
   }

   private record Hit(LivingEntity entity, String style, long start) {
   }
}
