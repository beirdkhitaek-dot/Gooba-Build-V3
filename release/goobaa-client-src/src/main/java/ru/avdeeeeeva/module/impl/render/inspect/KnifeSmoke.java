package ru.avdeeeeeva.module.impl.render.inspect;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.avdeeeeeva.module.impl.render.HandShader;

@Environment(EnvType.CLIENT)
final class KnifeSmoke {
   static boolean enabled;
   static float intensity = 1.0F;
   static float size = 1.0F;
   static float length = 0.55F;
   static int colour = -4670268;
   private static final int MAX_WISPS = 800;
   private static final List<KnifeSmoke.Wisp> WISPS = new ArrayList<>();
   private static final KnifeSmoke.Trail[] TRAILS = new KnifeSmoke.Trail[]{new KnifeSmoke.Trail(), new KnifeSmoke.Trail()};
   private static long lastNanos;
   private static float dt;
   private static Quaternionf lastCam;
   private static float camCalm = 1.0F;
   private static final float MAX_TRAIL = 1.1F;
   private static float time;
   private static Identifier puffTex;
   private static Identifier flameTex;
   private static Identifier hazeTex;
   private static float flameCarry;
   private static Identifier lickTex;
   private static boolean deferred;
   private static final Matrix4f handView = new Matrix4f();

   private KnifeSmoke() {
   }

   private static Identifier hazeTex() {
      if (hazeTex != null) {
         return hazeTex;
      } else {
         int n = 64;
         float[] g = noise(31, 16);
         NativeImage img = new NativeImage(n, n, false);

         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float v = (y + 0.5F) / n;
               float hump = (float)Math.pow(Math.sin(Math.PI * v), 2.0);
               float a = hump * (0.8F + 0.2F * smooth(g, 16, x / 6.0F, y / 6.0F));
               img.setColorArgb(x, y, Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24 | 16777215);
            }
         }

         hazeTex = Identifier.of("goobaa", "textures/misc/knife_haze");
         MinecraftClient.getInstance().getTextureManager().registerTexture(hazeTex, new NativeImageBackedTexture(() -> "goobaa knife haze", img));
         return hazeTex;
      }
   }

   private static Identifier lickTex() {
      if (lickTex != null) {
         return lickTex;
      } else {
         int n = 64;
         float[] g = noise(23, 16);
         NativeImage img = new NativeImage(n, n, false);

         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float u = (x + 0.5F) / n * 2.0F - 1.0F;
               float v = 1.0F - (y + 0.5F) / n;
               float sway = (smooth(g, 16, v * 4.0F, 2.0F) - 0.5F) * 0.5F * v;
               float width = 0.95F * (float)Math.pow(Math.max(0.0F, 1.0F - v), 0.65F) * smoothstep(0.0F, 0.22F, v + 0.05F);
               float d = Math.abs(u - sway) / Math.max(width, 0.001F);
               float body = 1.0F - smoothstep(0.35F, 1.0F, d);
               float a = body * (1.0F - smoothstep(0.55F, 1.0F, v)) * (0.75F + 0.25F * smooth(g, 16, x / 5.0F, y / 5.0F));
               img.setColorArgb(x, y, Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24 | 16777215);
            }
         }

         lickTex = Identifier.of("goobaa", "textures/misc/knife_lick");
         MinecraftClient.getInstance().getTextureManager().registerTexture(lickTex, new NativeImageBackedTexture(() -> "goobaa knife lick", img));
         return lickTex;
      }
   }

   private static float sweepLife() {
      return 0.12F + 0.32F * length;
   }

   static void beginFrame() {
      long now = System.nanoTime();
      dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastNanos) / 1.0E9F);
      lastNanos = now;
      time = time + dt;
      Quaternionf cam = new Quaternionf(MinecraftClient.getInstance().gameRenderer.getCamera().getRotation());
      float camRate = 0.0F;
      if (lastCam != null && dt > 0.0F) {
         float dot = Math.min(1.0F, Math.abs(cam.dot(lastCam)));
         camRate = 2.0F * (float)Math.acos(dot) / dt;
      }

      lastCam = cam;
      float calmNow = 1.0F - smoothstep(0.6F, 2.5F, camRate);
      camCalm = camCalm + (calmNow - camCalm) * (1.0F - (float)Math.exp(-dt * (calmNow < camCalm ? 30.0F : 6.0F)));
      float life = sweepLife();

      for (KnifeSmoke.Trail tr : TRAILS) {
         tr.seen = false;

         for (int i = tr.sweep.size() - 1; i >= 0; i--) {
            KnifeSmoke.Edge e = tr.sweep.get(i);
            e.age = e.age + dt;
            if (e.age >= life) {
               tr.sweep.remove(i);
            }
         }
      }

      for (int ix = WISPS.size() - 1; ix >= 0; ix--) {
         KnifeSmoke.Wisp w = WISPS.get(ix);
         w.age = w.age + dt;
         if (w.age >= w.life) {
            WISPS.remove(ix);
         } else {
            w.p.fma(dt, w.v);
            w.v.mul((float)Math.exp(-dt * 2.5F));
            w.v.y = w.v.y + dt * (w.age < w.life * 0.4F ? 0.35F : 0.12F);
            w.v.x = w.v.x + (float)Math.sin(time * 3.0F + w.rot * 5.0F) * dt * 0.03F;
            w.rot = w.rot + w.spin * dt;
         }
      }
   }

   static void endFrame() {
      for (KnifeSmoke.Trail tr : TRAILS) {
         if (!tr.seen) {
            tr.prevTip = null;
         }
      }
   }

   static void track(int which, List<Vector3f> samples, Vector3f fist, Vector3f[] bladeEnds) {
      KnifeSmoke.Trail tr = TRAILS[which];
      if (enabled && fist != null) {
         Vector3f base;
         Vector3f tip;
         if (bladeEnds != null) {
            base = new Vector3f(bladeEnds[0]);
            tip = new Vector3f(bladeEnds[1]);
         } else {
            if (samples == null || samples.isEmpty()) {
               tr.prevTip = null;
               return;
            }

            Vector3f far = samples.get(0);
            Vector3f near = samples.get(0);
            float df = -1.0F;
            float dn = Float.MAX_VALUE;

            for (Vector3f s : samples) {
               float d = s.distanceSquared(fist);
               if (d > df) {
                  df = d;
                  far = s;
               }

               if (d < dn) {
                  dn = d;
               }
            }

            tip = new Vector3f(far);
            float k = df > 1.0E-8F ? (float)Math.sqrt(dn / df) : 0.35F;
            base = new Vector3f(fist).lerp(tip, Math.max(0.05F, Math.min(0.5F, k)));
         }

         tr.seen = true;
         float tipSpeed = tr.prevTip != null && !(dt <= 0.0F) ? tr.prevTip.distance(tip) / dt : 0.0F;
         float reach = tip.distance(fist);
         tipSpeed *= Math.min(2.2F, 0.45F / Math.max(0.12F, reach));
         float sx = Math.max(0.0F, Math.min(1.0F, (tipSpeed - 0.5F) / 1.5F));
         float target = sx * sx * (3.0F - 2.0F * sx) * camCalm;
         tr.motion = tr.motion + (target - tr.motion) * (1.0F - (float)Math.exp(-dt * (target > tr.motion ? 25.0F : 8.0F)));
         KnifeSmoke.Edge last = tr.sweep.isEmpty() ? null : tr.sweep.get(0);
         if (last != null) {
            Vector3f was = new Vector3f(last.tip).sub(last.base);
            Vector3f now2 = new Vector3f(tip).sub(base);
            if (was.dot(now2) < 0.0F) {
               tr.sweep.clear();
            }
         }

         KnifeSmoke.Edge edge = new KnifeSmoke.Edge(base, new Vector3f(tip));
         edge.power = tr.motion;
         tr.sweep.add(0, edge);
         float run = 0.0F;

         for (int i = 1; i < tr.sweep.size(); i++) {
            run += tr.sweep.get(i).tip.distance(tr.sweep.get(i - 1).tip);
            if (run > 1.1F) {
               while (tr.sweep.size() > i + 1) {
                  tr.sweep.remove(tr.sweep.size() - 1);
               }
               break;
            }
         }

         if (tr.prevTip != null && dt > 0.0F) {
            float dist = tr.prevTip.distance(tip);
            if (dist > 1.0E-4F && dist < 1.5F) {
               tr.carry = tr.carry + tr.motion * 45.0F * intensity * dt;
               ThreadLocalRandom r = ThreadLocalRandom.current();
               Vector3f prevBase = last != null ? last.base : base;

               while (tr.carry >= 1.0F && WISPS.size() < 800) {
                  tr.carry--;
                  KnifeSmoke.Wisp w = new KnifeSmoke.Wisp();
                  float along = 0.5F + 0.5F * r.nextFloat();
                  Vector3f at = new Vector3f(base).lerp(tip, along);
                  Vector3f was = new Vector3f(prevBase).lerp(tr.prevTip, along);
                  was.lerp(at, r.nextFloat(), w.p);
                  w.v.set((r.nextFloat() - 0.5F) * 0.05F, r.nextFloat() * 0.04F, (r.nextFloat() - 0.5F) * 0.05F);
                  w.life = (0.16F + 0.4F * length) * (0.7F + 0.6F * r.nextFloat());
                  w.size = 0.024F * size * (0.7F + 0.6F * r.nextFloat());
                  w.spin = (r.nextFloat() - 0.5F) * 2.0F;
                  w.rot = r.nextFloat() * 6.283F;
                  WISPS.add(w);
               }
            }
         }

         tr.prevTip = new Vector3f(tip);
      } else {
         tr.prevTip = null;
      }
   }

   static void renderInHand(OrderedRenderCommandQueue queue, int light) {
      HandShader hs = HandShader.getInstance();
      if (hs != null && hs.isEnabled()) {
         deferred = true;
         handView.set(RenderSystem.getModelViewMatrix());
      } else {
         render(queue, light);
      }
   }

   public static boolean renderDeferred(OrderedRenderCommandQueue queue) {
      if (!deferred) {
         return false;
      } else {
         deferred = false;
         render(queue, 15728880);
         return true;
      }
   }

   static void render(OrderedRenderCommandQueue queue, int light) {
      render((layer, body) -> queue.submitCustom(new MatrixStack(), layer, (entry, out) -> body.accept(out)));
   }

   public static boolean drawDeferredNow(Immediate buffers) {
      if (!deferred) {
         return false;
      } else {
         deferred = false;
         if (!active()) {
            return false;
         } else {
            Matrix4fStack modelView = RenderSystem.getModelViewStack();
            modelView.pushMatrix();
            modelView.set(handView);

            try {
               render((layer, body) -> {
                  body.accept(buffers.getBuffer(layer));
                  buffers.draw(layer);
               });
            } finally {
               modelView.popMatrix();
            }

            return true;
         }
      }
   }

   private static void render(KnifeSmoke.Sink sink) {
      if (active()) {
         int full = 15728880;
         float cr = (colour >> 16 & 0xFF) / 255.0F;
         float cg = (colour >> 8 & 0xFF) / 255.0F;
         float cb = (colour & 0xFF) / 255.0F;
         float life = sweepLife();
         float glow = 1.15F + 0.65F * intensity;
         List<List<KnifeSmoke.Edge>> sweeps = new ArrayList<>();

         for (KnifeSmoke.Trail tr : TRAILS) {
            if (tr.sweep.size() >= 2) {
               sweeps.add(new ArrayList<>(tr.sweep));
            }
         }

         if (!sweeps.isEmpty()) {
            sink.draw(RenderLayers.entityTranslucentEmissive(flameTex()), out -> {
               for (List<KnifeSmoke.Edge> sweep : sweeps) {
                  int n = sweep.size();
                  float[] arc = new float[n];
                  int end = 0;

                  for (int i = 1; i < n; i++) {
                     arc[i] = arc[i - 1] + sweep.get(i).tip.distance(sweep.get(i - 1).tip);
                     if (sweep.get(i).power >= 0.01F) {
                        end = i;
                     }
                  }

                  float total = Math.max(1.0E-4F, arc[end]);

                  for (int ix = 0; ix + 1 < n; ix++) {
                     KnifeSmoke.Edge a = sweep.get(ix);
                     KnifeSmoke.Edge b = sweep.get(ix + 1);
                     if (!(a.power < 0.01F) || !(b.power < 0.01F)) {
                        float ta = a.age / life;
                        float tb = b.age / life;
                        float tailA = 1.0F - smoothstep(total * 0.3F, total, arc[ix]);
                        float tailB = 1.0F - smoothstep(total * 0.3F, total, arc[ix + 1]);
                        tailA *= tailA;
                        tailB *= tailB;
                        float fa = (float)Math.pow(1.0F - smoothstep(0.0F, 1.0F, ta), 1.4F) * a.power * tailA;
                        float fb = (float)Math.pow(1.0F - smoothstep(0.0F, 1.0F, tb), 1.4F) * b.power * tailB;
                        float flA = 0.94F + 0.06F * (float)Math.sin(time * 23.0F + ix * 1.7F);
                        float flB = 0.94F + 0.06F * (float)Math.sin(time * 23.0F + (ix + 1) * 1.7F);
                        float sa = smoothstep(0.15F, 0.85F, ta);
                        float sb = smoothstep(0.15F, 0.85F, tb);
                        float ra = lerp(cr, 0.42F, sa);
                        float ga = lerp(cg, 0.4F, sa);
                        float ba = lerp(cb, 0.44F, sa);
                        float rb = lerp(cr, 0.42F, sb);
                        float gb = lerp(cg, 0.4F, sb);
                        float bb = lerp(cb, 0.44F, sb);
                        int tipA = col(ra, ga, ba, 0.55F * (1.0F - sa), Math.min(1.0F, fa * glow * flA));
                        int tipB = col(rb, gb, bb, 0.55F * (1.0F - sb), Math.min(1.0F, fb * glow * flB));
                        int midA = col(ra, ga, ba, 0.15F * (1.0F - sa), Math.min(1.0F, fa * glow * 0.9F * flA));
                        int midB = col(rb, gb, bb, 0.15F * (1.0F - sb), Math.min(1.0F, fb * glow * 0.9F * flB));
                        int baseA = col(ra * 0.7F, ga * 0.7F, ba * 0.7F, 0.0F, Math.min(1.0F, fa * glow * 0.55F));
                        int baseB = col(rb * 0.7F, gb * 0.7F, bb * 0.7F, 0.0F, Math.min(1.0F, fb * glow * 0.55F));
                        Vector3f ma = new Vector3f(a.base).lerp(a.tip, 0.6F);
                        Vector3f mb = new Vector3f(b.base).lerp(b.tip, 0.6F);
                        out.vertex(a.base.x, a.base.y, a.base.z, baseA, ta, 0.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(ma.x, ma.y, ma.z, midA, ta, 0.6F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(mb.x, mb.y, mb.z, midB, tb, 0.6F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(b.base.x, b.base.y, b.base.z, baseB, tb, 0.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(ma.x, ma.y, ma.z, midA, ta, 0.6F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(a.tip.x, a.tip.y, a.tip.z, tipA, ta, 1.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(b.tip.x, b.tip.y, b.tip.z, tipB, tb, 1.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(mb.x, mb.y, mb.z, midB, tb, 0.6F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                     }
                  }
               }
            });
            sink.draw(RenderLayers.entityTranslucentEmissive(hazeTex()), out -> {
               for (List<KnifeSmoke.Edge> sweep : sweeps) {
                  int n = sweep.size();
                  float[] arc = new float[n];
                  int end = 0;

                  for (int i = 1; i < n; i++) {
                     arc[i] = arc[i - 1] + sweep.get(i).tip.distance(sweep.get(i - 1).tip);
                     if (sweep.get(i).power >= 0.01F) {
                        end = i;
                     }
                  }

                  float total = Math.max(1.0E-4F, arc[end]);

                  for (int ix = 0; ix + 1 < n; ix++) {
                     KnifeSmoke.Edge a = sweep.get(ix);
                     KnifeSmoke.Edge b = sweep.get(ix + 1);
                     if (!(a.power < 0.01F) || !(b.power < 0.01F)) {
                        float ta = a.age / life;
                        float tb = b.age / life;
                        float tailA = 1.0F - smoothstep(0.0F, total, arc[ix]);
                        float tailB = 1.0F - smoothstep(0.0F, total, arc[ix + 1]);
                        float fa = (1.0F - smoothstep(0.0F, 1.0F, ta)) * a.power * tailA * 0.42F * glow;
                        float fb = (1.0F - smoothstep(0.0F, 1.0F, tb)) * b.power * tailB * 0.42F * glow;
                        float sa = smoothstep(0.1F, 0.9F, ta);
                        float sb = smoothstep(0.1F, 0.9F, tb);
                        int ca = col(lerp(cr, 0.45F, sa), lerp(cg, 0.43F, sa), lerp(cb, 0.47F, sa), 0.0F, Math.min(1.0F, fa));
                        int cb2 = col(lerp(cr, 0.45F, sb), lerp(cg, 0.43F, sb), lerp(cb, 0.47F, sb), 0.0F, Math.min(1.0F, fb));
                        Vector3f da = new Vector3f(a.tip).sub(a.base);
                        Vector3f db = new Vector3f(b.tip).sub(b.base);
                        Vector3f a0 = new Vector3f(a.base).fma(0.1F, da);
                        Vector3f a1 = new Vector3f(a.tip).fma(0.22F, da);
                        Vector3f b0 = new Vector3f(b.base).fma(0.1F, db);
                        Vector3f b1 = new Vector3f(b.tip).fma(0.22F, db);
                        out.vertex(a0.x, a0.y, a0.z, ca, 0.5F, 0.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(a1.x, a1.y, a1.z, ca, 0.5F, 1.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(b1.x, b1.y, b1.z, cb2, 0.5F, 1.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                        out.vertex(b0.x, b0.y, b0.z, cb2, 0.5F, 0.0F, OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F);
                     }
                  }
               }
            });
         }

         if (!WISPS.isEmpty()) {
            List<KnifeSmoke.Wisp> draw = new ArrayList<>(WISPS);
            draw.sort((x, y) -> Float.compare(x.p.z, y.p.z));
            sink.draw(
               RenderLayers.entityTranslucentEmissive(puffTex()),
               out -> {
                  for (KnifeSmoke.Wisp w : draw) {
                     float t = w.age / w.life;
                     float alpha = Math.min(1.0F, t * 10.0F) * (1.0F - t) * (1.0F - t) * Math.min(0.7F, 0.35F + 0.35F * intensity);
                     float cool = smoothstep(0.0F, 0.7F, t);
                     float r = lerp(lerp(cr, 1.0F, 0.15F), 0.4F, cool);
                     float g = lerp(lerp(cg, 1.0F, 0.15F), 0.4F, cool);
                     float b = lerp(lerp(cb, 1.0F, 0.15F), 0.43F, cool);
                     int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
                     if (a != 0) {
                        int c = a << 24 | Math.round(r * 255.0F) << 16 | Math.round(g * 255.0F) << 8 | Math.round(b * 255.0F);
                        float s = w.size * (1.0F + 2.5F * t);
                        float co = (float)Math.cos(w.rot) * s;
                        float sn = (float)Math.sin(w.rot) * s;
                        float[][] corner = new float[][]{{-co + sn, -sn - co}, {co + sn, sn - co}, {co - sn, sn + co}, {-co - sn, -sn + co}};
                        float[][] uv = new float[][]{{0.0F, 1.0F}, {1.0F, 1.0F}, {1.0F, 0.0F}, {0.0F, 0.0F}};

                        for (int k = 0; k < 4; k++) {
                           out.vertex(
                              w.p.x + corner[k][0], w.p.y + corner[k][1], w.p.z, c, uv[k][0], uv[k][1], OverlayTexture.DEFAULT_UV, full, 0.0F, 0.0F, 1.0F
                           );
                        }
                     }
                  }
               }
            );
         }
      }
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private static int col(float r, float g, float b, float hot, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      return a << 24 | Math.round(lerp(r, 1.0F, hot) * 255.0F) << 16 | Math.round(lerp(g, 1.0F, hot) * 255.0F) << 8 | Math.round(lerp(b, 1.0F, hot) * 255.0F);
   }

   static boolean active() {
      if (!WISPS.isEmpty()) {
         return true;
      } else {
         for (KnifeSmoke.Trail tr : TRAILS) {
            if (tr.sweep.size() > 1) {
               return true;
            }
         }

         return false;
      }
   }

   static void clear() {
      WISPS.clear();

      for (KnifeSmoke.Trail tr : TRAILS) {
         tr.sweep.clear();
         tr.prevTip = null;
         tr.motion = 0.0F;
         tr.carry = 0.0F;
      }

      lastNanos = 0L;
      lastCam = null;
      camCalm = 1.0F;
   }

   private static float[] noise(int seed, int n) {
      Random r = new Random(seed);
      float[] v = new float[n * n];

      for (int i = 0; i < v.length; i++) {
         v[i] = r.nextFloat();
      }

      return v;
   }

   private static float smooth(float[] g, int n, float x, float y) {
      int ix = (int)Math.floor(x);
      int iy = (int)Math.floor(y);
      float fx = x - ix;
      float fy = y - iy;
      fx = fx * fx * (3.0F - 2.0F * fx);
      fy = fy * fy * (3.0F - 2.0F * fy);
      int x0 = Math.floorMod(ix, n);
      int x1 = Math.floorMod(ix + 1, n);
      int y0 = Math.floorMod(iy, n);
      int y1 = Math.floorMod(iy + 1, n);
      float a = g[y0 * n + x0];
      float b = g[y0 * n + x1];
      float c = g[y1 * n + x0];
      float d = g[y1 * n + x1];
      return (a * (1.0F - fx) + b * fx) * (1.0F - fy) + (c * (1.0F - fx) + d * fx) * fy;
   }

   private static Identifier puffTex() {
      if (puffTex != null) {
         return puffTex;
      } else {
         int n = 64;
         float[] g = noise(7, 16);
         NativeImage img = new NativeImage(n, n, false);

         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float dx = (x + 0.5F) / n * 2.0F - 1.0F;
               float dy = (y + 0.5F) / n * 2.0F - 1.0F;
               float d = (float)Math.sqrt(dx * dx + dy * dy);
               float nz = 0.6F * smooth(g, 16, x / 6.0F, y / 6.0F) + 0.4F * smooth(g, 16, x / 2.5F + 5.0F, y / 2.5F + 3.0F);
               float fall = Math.max(0.0F, 1.0F - d);
               float a = fall * fall * (0.35F + 0.65F * nz);
               img.setColorArgb(x, y, Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24 | 16777215);
            }
         }

         puffTex = Identifier.of("goobaa", "textures/misc/knife_smoke");
         MinecraftClient.getInstance().getTextureManager().registerTexture(puffTex, new NativeImageBackedTexture(() -> "goobaa knife smoke", img));
         return puffTex;
      }
   }

   private static Identifier flameTex() {
      if (flameTex != null) {
         return flameTex;
      } else {
         int n = 128;
         float[] g = noise(11, 32);
         NativeImage img = new NativeImage(n, n, false);

         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               float u = (x + 0.5F) / n;
               float v = (y + 0.5F) / n;
               float across = smoothstep(0.0F, 0.3F, v) * (1.0F - smoothstep(0.82F, 1.0F, v));
               float cloud = 0.5F * smooth(g, 32, u * 5.0F, v * 5.0F)
                  + 0.3F * smooth(g, 32, u * 11.0F + 7.0F, v * 11.0F + 3.0F)
                  + 0.2F * smooth(g, 32, u * 23.0F + 13.0F, v * 23.0F + 9.0F);
               float broken = smoothstep(0.1F + 0.45F * u, 0.6F + 0.35F * u, cloud + 0.2F);
               float a = Math.min(1.0F, 1.35F * across * (0.75F + 0.25F * broken) * (1.0F - 0.3F * u));
               img.setColorArgb(x, y, Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24 | 16777215);
            }
         }

         flameTex = Identifier.of("goobaa", "textures/misc/knife_flame");
         MinecraftClient.getInstance().getTextureManager().registerTexture(flameTex, new NativeImageBackedTexture(() -> "goobaa knife flame", img));
         return flameTex;
      }
   }

   private static float smoothstep(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Edge {
      final Vector3f base;
      final Vector3f tip;
      float age;
      float power;

      Edge(Vector3f base, Vector3f tip) {
         this.base = base;
         this.tip = tip;
      }
   }

   private interface Sink {
      void draw(RenderLayer var1, Consumer<VertexConsumer> var2);
   }

   private static final class Trail {
      final List<KnifeSmoke.Edge> sweep = new ArrayList<>();
      Vector3f prevTip;
      float motion;
      float carry;
      boolean seen;
   }

   private static final class Wisp {
      final Vector3f p = new Vector3f();
      final Vector3f v = new Vector3f();
      float age;
      float life;
      float size;
      float spin;
      float rot;
      boolean flame;
   }
}
