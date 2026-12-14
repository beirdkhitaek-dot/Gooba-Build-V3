package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.dimension.DimensionType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.model.ModelPart.Cuboid;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.avdeeeeeva.mixin.GoobaaModelPartAccessor;

@Environment(EnvType.CLIENT)
final class PixelDissolve {
   private static final RenderPipeline SOLID_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/pixel_dissolve_solid"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(true)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderPipeline FLY_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/pixel_dissolve_fly"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer SOLID = RenderLayer.of(
      "client_pixel_dissolve_solid", RenderSetup.builder(SOLID_PIPELINE).expectedBufferSize(131072).build()
   );
   private static final RenderLayer FLY = RenderLayer.of(
      "client_pixel_dissolve_fly", RenderSetup.builder(FLY_PIPELINE).expectedBufferSize(131072).build()
   );
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(1048576);
   private static final Map<Identifier, NativeImage> SKINS = new HashMap<>();
   private static final Vector3f LIGHT = new Vector3f(0.3F, 1.0F, 0.5F).normalize();

   private PixelDissolve() {
   }

   static PixelDissolve.Body capture(LivingEntity entity, float tickDelta, double length) {
      MinecraftClient mc = MinecraftClient.getInstance();

      try {
         EntityRenderer renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
         if (!(renderer instanceof LivingEntityRenderer living)) {
            return null;
         } else {
            LivingEntityRenderState state = (LivingEntityRenderState)renderer.getAndUpdateRenderState(entity, tickDelta);
            EntityModel model = living.getModel();
            model.setAngles(state);
            NativeImage skin = skin(living.getTexture(state));
            if (skin == null) {
               return null;
            } else {
               MatrixStack ms = new MatrixStack();
               ms.scale(state.baseScale, state.baseScale, state.baseScale);
               ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.bodyYaw));
               ms.scale(-1.0F, -1.0F, 1.0F);
               if (entity instanceof PlayerEntity) {
                  ms.scale(0.9375F, 0.9375F, 0.9375F);
               }

               ms.translate(0.0F, -1.501F, 0.0F);
               List<PixelDissolve.Px> pixels = new ArrayList<>();
               walk(model.getRootPart(), ms, skin, pixels);
               if (pixels.isEmpty()) {
                  return null;
               } else {
                  float lit = light(mc, state.light);

                  for (PixelDissolve.Px p : pixels) {
                     p.color = Math.round((p.color >> 16 & 0xFF) * lit) << 16
                        | Math.round((p.color >> 8 & 0xFF) * lit) << 8
                        | Math.round((p.color & 0xFF) * lit);
                  }

                  float top = 0.0F;
                  float bottom = Float.MAX_VALUE;

                  for (PixelDissolve.Px p : pixels) {
                     top = Math.max(top, p.y);
                     bottom = Math.min(bottom, p.y);
                  }

                  float height = Math.max(0.3F, top - bottom);
                  Random r = new Random(entity.getId() * 31L + entity.age);
                  float last = 0.0F;

                  for (PixelDissolve.Px p : pixels) {
                     float h = (p.y - bottom) / height;
                     p.delay = (float)((0.15 + (1.0F - h) * 0.9 + r.nextFloat() * 0.1) * length);
                     p.rise = 0.28F + r.nextFloat() * 0.4F;
                     p.out = 0.04F + r.nextFloat() * 0.14F;
                     p.life = (float)((0.7 + r.nextFloat() * 0.45) * length);
                     p.spin = (r.nextFloat() - 0.5F) * 4.0F;
                     p.phase = r.nextFloat() * 6.28F;
                     p.spinAxis = new Vector3f(r.nextFloat() - 0.5F, r.nextFloat() - 0.5F, r.nextFloat() - 0.5F).normalize();
                     last = Math.max(last, p.delay + p.life);
                  }

                  return new PixelDissolve.Body(entity.getLerpedPos(tickDelta), pixels, height, last);
               }
            }
         }
      } catch (Throwable var21) {
         return null;
      }
   }

   private static float light(MinecraftClient mc, int packed) {
      if (mc.world == null) {
         return 1.0F;
      } else {
         DimensionType dim = mc.world.getDimension();
         int sky = Math.max(0, LightmapTextureManager.getSkyLightCoordinates(packed) - mc.world.getAmbientDarkness());
         int block = LightmapTextureManager.getBlockLightCoordinates(packed);
         float v = Math.max(LightmapTextureManager.getBrightness(dim, sky), LightmapTextureManager.getBrightness(dim, block));
         float gamma = (float)Math.min(1.0, (Double)mc.options.getGamma().getValue());
         float inv = 1.0F - v;
         v += (1.0F - inv * inv * inv * inv - v) * gamma;
         return Math.max(0.12F, Math.min(1.0F, 0.04F + v * 0.96F));
      }
   }

   private static void walk(ModelPart part, MatrixStack ms, NativeImage skin, List<PixelDissolve.Px> out) {
      if (part.visible) {
         ms.push();
         part.applyTransform(ms);
         GoobaaModelPartAccessor acc = (GoobaaModelPartAccessor)(Object)part;
         if (!part.hidden) {
            Matrix4f m = ms.peek().getPositionMatrix();

            for (Cuboid cuboid : acc.goobaa$cuboids()) {
               for (Quad quad : cuboid.sides) {
                  face(quad, m, skin, out);
               }
            }
         }

         for (ModelPart child : acc.goobaa$children().values()) {
            walk(child, ms, skin, out);
         }

         ms.pop();
      }
   }

   private static void face(Quad quad, Matrix4f m, NativeImage skin, List<PixelDissolve.Px> out) {
      Vertex[] v = quad.vertices();
      if (v.length >= 4) {
         Vector3f p0 = m.transformPosition(v[0].worldX(), v[0].worldY(), v[0].worldZ(), new Vector3f());
         Vector3f p1 = m.transformPosition(v[1].worldX(), v[1].worldY(), v[1].worldZ(), new Vector3f());
         Vector3f p3 = m.transformPosition(v[3].worldX(), v[3].worldY(), v[3].worldZ(), new Vector3f());
         int w = skin.getWidth();
         int h = skin.getHeight();
         int ns = Math.round(Math.abs(v[1].u() - v[0].u()) * w);
         int nt = Math.round(Math.abs(v[3].v() - v[0].v()) * h);
         if (ns > 0 && nt > 0 && ns <= 64 && nt <= 64) {
            Vector3f ds = new Vector3f(p1).sub(p0).div(ns);
            Vector3f dt = new Vector3f(p3).sub(p0).div(nt);
            Vector3f n = new Vector3f(ds).cross(dt);
            if (!(n.lengthSquared() < 1.0E-12F)) {
               n.normalize();
               float shade = 0.62F + 0.38F * Math.max(0.0F, Math.abs(n.dot(LIGHT)));

               for (int j = 0; j < nt; j++) {
                  for (int i = 0; i < ns; i++) {
                     float s = (i + 0.5F) / ns;
                     float t = (j + 0.5F) / nt;
                     float u = v[0].u() + (v[1].u() - v[0].u()) * s + (v[3].u() - v[0].u()) * t;
                     float vv = v[0].v() + (v[1].v() - v[0].v()) * s + (v[3].v() - v[0].v()) * t;
                     int tx = Math.min(w - 1, Math.max(0, (int)Math.floor(u * w)));
                     int ty = Math.min(h - 1, Math.max(0, (int)Math.floor(vv * h)));
                     int argb = skin.getColorArgb(tx, ty);
                     if (argb >>> 24 >= 110) {
                        PixelDissolve.Px px = new PixelDissolve.Px();
                        px.x = p0.x + ds.x * (i + 0.5F) + dt.x * (j + 0.5F);
                        px.y = p0.y + ds.y * (i + 0.5F) + dt.y * (j + 0.5F);
                        px.z = p0.z + ds.z * (i + 0.5F) + dt.z * (j + 0.5F);
                        px.ax = ds.x * 0.5F;
                        px.ay = ds.y * 0.5F;
                        px.az = ds.z * 0.5F;
                        px.bx = dt.x * 0.5F;
                        px.by = dt.y * 0.5F;
                        px.bz = dt.z * 0.5F;
                        px.nx = n.x;
                        px.ny = n.y;
                        px.nz = n.z;
                        int r = Math.round((argb >> 16 & 0xFF) * shade);
                        int g = Math.round((argb >> 8 & 0xFF) * shade);
                        int b = Math.round((argb & 0xFF) * shade);
                        px.color = r << 16 | g << 8 | b;
                        out.add(px);
                     }
                  }
               }
            }
         }
      }
   }

   private static NativeImage skin(Identifier id) {
      if (id == null) {
         return null;
      } else if (SKINS.containsKey(id)) {
         return SKINS.get(id);
      } else {
         NativeImage image = null;
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.getTextureManager().getTexture(id) instanceof NativeImageBackedTexture backed && backed.getImage() != null) {
            NativeImage src = backed.getImage();
            image = new NativeImage(src.getWidth(), src.getHeight(), false);
            image.copyFrom(src);
         } else {
            try (InputStream in = mc.getResourceManager().getResourceOrThrow(id).getInputStream()) {
               image = NativeImage.read(in);
            } catch (Throwable var9) {
            }
         }

         if (SKINS.size() > 32) {
            SKINS.clear();
         }

         SKINS.put(id, image);
         return image;
      }
   }

   static void render(PixelDissolve.Body body, double t, Matrix4f view, Vec3d cam, int glow, float bright, PixelDissolve.Halo halo) {
      Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
      float ox = (float)(body.origin.x - cam.x);
      float oy = (float)(body.origin.y - cam.y);
      float oz = (float)(body.origin.z - cam.z);
      float flash = (float)Math.exp(-t / 0.08) * 0.5F;
      VertexConsumer solid = imm.getBuffer(SOLID);
      Quaternionf q = new Quaternionf();
      Vector3f a = new Vector3f();
      Vector3f b = new Vector3f();
      List<PixelDissolve.Px> flying = new ArrayList<>();

      for (PixelDissolve.Px p : body.pixels) {
         float tau = (float)(t - p.delay);
         if (tau >= 0.0F) {
            if (tau < p.life) {
               flying.add(p);
            }
         } else {
            float heat = Math.max(flash, smooth(-0.18F, 0.0F, tau));
            int c = mix(p.color, mix(glow, 16777215, 0.5F), heat * 0.6F);
            float pop = heat * 0.012F;
            quad(solid, view, ox + p.x + p.nx * pop, oy + p.y + p.ny * pop, oz + p.z + p.nz * pop, p.ax, p.ay, p.az, p.bx, p.by, p.bz, c, 1.0F);
         }
      }

      imm.draw(SOLID);
      VertexConsumer fly = imm.getBuffer(FLY);

      for (PixelDissolve.Px px : flying) {
         float tau = (float)(t - px.delay);
         float k = tau / px.life;
         float rx = px.x;
         float rz = px.z;
         float rl = (float)Math.sqrt(rx * rx + rz * rz);
         if (rl > 1.0E-4F) {
            rx /= rl;
            rz /= rl;
         }

         float swirl = 0.05F * (float)Math.sin(tau * 2.4F + px.phase);
         float x = px.x + px.nx * 0.03F + rx * px.out * tau + swirl * (float)Math.cos(px.phase);
         float y = px.y + px.ny * 0.03F + px.rise * tau + 0.25F * tau * tau;
         float z = px.z + px.nz * 0.03F + rz * px.out * tau + swirl * (float)Math.sin(px.phase);
         float size = (float)Math.pow(1.0F - k, 0.9F);
         q.identity().rotateAxis(px.spin * tau, px.spinAxis);
         q.transform(a.set(px.ax, px.ay, px.az).mul(size));
         q.transform(b.set(px.bx, px.by, px.bz).mul(size));
         float burn = smooth(0.05F, 0.45F, tau);
         int c = mix(px.color, mix(glow, 16777215, 0.45F), burn);
         float alpha = 1.0F - smooth(0.35F, 1.0F, k);
         quad(fly, view, ox + x, oy + y, oz + z, a.x, a.y, a.z, b.x, b.y, b.z, c, alpha);
         if (halo != null && (px.hashCode() & 7) == 0) {
            halo.glow(body.origin.add(x, y, z), 0.05 + 0.05 * size, glow, alpha * 0.35F * bright);
         }
      }

      imm.draw(FLY);
   }

   private static void quad(
      VertexConsumer out, Matrix4f m, float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, int rgb, float alpha
   ) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      int al = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      if (al != 0) {
         out.vertex(m, x - ax - bx, y - ay - by, z - az - bz).color(r, g, b, al);
         out.vertex(m, x + ax - bx, y + ay - by, z + az - bz).color(r, g, b, al);
         out.vertex(m, x + ax + bx, y + ay + by, z + az + bz).color(r, g, b, al);
         out.vertex(m, x - ax + bx, y - ay + by, z - az + bz).color(r, g, b, al);
      }
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = Math.round((a >> 16 & 0xFF) * (1.0F - t) + (b >> 16 & 0xFF) * t);
      int g = Math.round((a >> 8 & 0xFF) * (1.0F - t) + (b >> 8 & 0xFF) * t);
      int bl = Math.round((a & 0xFF) * (1.0F - t) + (b & 0xFF) * t);
      return r << 16 | g << 8 | bl;
   }

   record Body(Vec3d origin, List<PixelDissolve.Px> pixels, float height, float duration) {
   }

   interface Halo {
      void glow(Vec3d var1, double var2, int var4, float var5);
   }

   static final class Px {
      float x;
      float y;
      float z;
      float ax;
      float ay;
      float az;
      float bx;
      float by;
      float bz;
      float nx;
      float ny;
      float nz;
      int color;
      float delay;
      float rise;
      float out;
      float life;
      float spin;
      float phase;
      Vector3f spinAxis;
   }
}
