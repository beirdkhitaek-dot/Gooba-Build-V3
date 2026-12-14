package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.mixin.GoobaaModelPartAccessor;

@Environment(EnvType.CLIENT)
public final class ArmFx {
   private static final Identifier WHITE = Identifier.of("goobaa", "textures/misc/white.png");
   private static final Set<String> OUTER = Set.of("left_sleeve", "right_sleeve");
   public static long testNow = -1L;
   private static ArmStyle current;
   private static int light;
   private static final int[][] FACES = new int[][]{{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};

   private ArmFx() {
   }

   public static void begin(int packedLight) {
      ArmStyle a = ArmStyle.get();
      current = a != null && a.isEnabled() ? a : null;
      light = packedLight;
   }

   public static void end() {
      current = null;
   }

   public static boolean takePart(ModelPart part, MatrixStack matrices, RenderCommandQueue queue) {
      ArmStyle a = current;
      if (a == null) {
         return false;
      } else {
         current = null;
         if (a.style.is("Hidden")) {
            return true;
         } else {
            List<ArmFx.Box> boxes = new ArrayList<>();
            MatrixStack ms = new MatrixStack();
            ms.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
            walk(part, "arm", ms, boxes);
            if (boxes.isEmpty()) {
               return false;
            } else {
               ArmFx.Box arm = boxes.get(0);
               int main = a.mainColor();
               int accent = a.accentColor();
               int lit = light;
               String style = a.style.getValue();
               boolean sleeve = style.equals("Sleeve") || style.equals("Sleeve & Glove");
               boolean glove = style.equals("Glove") || style.equals("Sleeve & Glove");
               if (sleeve || glove) {
                  boolean cuff = a.cuff.getValue();
                  float len = arm.y1 - arm.y0;
                  float handFrom = arm.y1 - len * 0.3F;
                  queue.submitCustom(new MatrixStack(), RenderLayers.entityCutoutNoCull(WHITE), (entry, vc) -> {
                     if (sleeve) {
                        float end = glove ? handFrom - 0.6F : handFrom;
                        box(vc, arm, arm.y0 - 0.5F, end, 0.55F, main, mix(main, 0, 0.25F), lit);
                        if (cuff) {
                           box(vc, arm, end - 0.9F, end, 0.68F, accent, accent, lit);
                        }
                     }

                     if (glove) {
                        box(vc, arm, handFrom, arm.y1 + 0.05F, 0.35F, mix(main, 0, 0.2F), mix(main, 0, 0.2F), lit);
                        if (cuff) {
                           box(vc, arm, handFrom - 0.6F, handFrom + 0.35F, 0.5F, accent, accent, lit);
                        }
                     }
                  });
                  return false;
               } else if (style.equals("Solid")) {
                  int hand = a.gradient.getValue() ? accent : main;
                  queue.submitCustom(new MatrixStack(), RenderLayers.entityCutoutNoCull(WHITE), (entry, vc) -> box(vc, arm, arm.y0, arm.y1, 0.0F, main, hand, lit));
                  return true;
               } else {
                  queue.submitCustom(new MatrixStack(), RenderLayers.entityTranslucent(WHITE), (entry, vc) -> hologram(vc, arm, main, accent, false));
                  queue.submitCustom(new MatrixStack(), GlassFx.GLOW, (entry, vc) -> hologram(vc, arm, main, accent, true));
                  return true;
               }
            }
         }
      }
   }

   private static void walk(ModelPart part, String name, MatrixStack ms, List<ArmFx.Box> out) {
      if (part.visible && !OUTER.contains(name)) {
         ms.push();
         part.applyTransform(ms);
         GoobaaModelPartAccessor acc = (GoobaaModelPartAccessor)(Object)part;
         if (!part.hidden) {
            Matrix4f m = new Matrix4f(ms.peek().getPositionMatrix());

            for (Cuboid c : acc.goobaa$cuboids()) {
               out.add(new ArmFx.Box(m, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ));
            }
         }

         for (Entry<String, ModelPart> child : acc.goobaa$children().entrySet()) {
            walk(child.getValue(), child.getKey(), ms, out);
         }

         ms.pop();
      }
   }

   private static void box(VertexConsumer vc, ArmFx.Box b, float from, float to, float grow, int top, int bottom, int light) {
      box(vc, b, from, to, grow, top, bottom, light, 1.0F);
   }

   private static void box(VertexConsumer vc, ArmFx.Box b, float from, float to, float grow, int top, int bottom, int light, float alpha) {
      float x0 = b.x0 - grow;
      float x1 = b.x1 + grow;
      float z0 = b.z0 - grow;
      float z1 = b.z1 + grow;
      Vector3f[] c = new Vector3f[8];
      int[] col = new int[8];
      int a = Math.round(alpha * 255.0F);

      for (int i = 0; i < 8; i++) {
         float y = (i & 2) == 0 ? from : to;
         c[i] = b.at((i & 1) == 0 ? x0 : x1, y, (i & 4) == 0 ? z0 : z1);
         float k = Math.max(0.0F, Math.min(1.0F, (y - b.y0) / Math.max(0.01F, b.y1 - b.y0)));
         col[i] = a << 24 | mix(top, bottom, k);
      }

      for (int[] f : FACES) {
         Vector3f n = new Vector3f(c[f[1]]).sub(c[f[0]]).cross(new Vector3f(c[f[3]]).sub(c[f[0]]));
         if (!(n.lengthSquared() < 1.0E-12F)) {
            n.normalize();

            for (int i : f) {
               vc.vertex(c[i].x, c[i].y, c[i].z, col[i], 0.5F, 0.5F, OverlayTexture.DEFAULT_UV, light, n.x, n.y, n.z);
            }
         }
      }
   }

   private static void hologram(VertexConsumer vc, ArmFx.Box b, int main, int accent, boolean light) {
      int rim = mix(accent, 16777215, 0.6F);
      long now = testNow >= 0L ? testNow : System.currentTimeMillis();
      float sweep = (float)(now % 2600L) / 2600.0F * 1.6F - 0.3F;
      int n = 10;
      float[] lo = new float[]{b.x0, b.y0, b.z0};
      float[] hi = new float[]{b.x1, b.y1, b.z1};

      for (int axis = 0; axis < 3; axis++) {
         for (int side = 0; side < 2; side++) {
            int ua = (axis + 1) % 3;
            int va = (axis + 2) % 3;
            float W = hi[ua] - lo[ua];
            float H = hi[va] - lo[va];
            float[] mid = new float[]{(lo[0] + hi[0]) * 0.5F, (lo[1] + hi[1]) * 0.5F, (lo[2] + hi[2]) * 0.5F};
            float[] out = (float[])mid.clone();
            mid[axis] = side == 0 ? lo[axis] : hi[axis];
            out[axis] = mid[axis] + (side == 0 ? -1.0F : 1.0F);
            Vector3f centre = b.at(mid[0], mid[1], mid[2]);
            Vector3f normal = b.at(out[0], out[1], out[2]).sub(centre);
            if (!(normal.dot(centre) > 0.0F)) {
               Vector3f[][] p = new Vector3f[n + 1][n + 1];
               int[][] c = new int[n + 1][n + 1];

               for (int i = 0; i <= n; i++) {
                  for (int j = 0; j <= n; j++) {
                     float u = (float)i / n;
                     float v = (float)j / n;
                     float[] m = new float[3];
                     m[axis] = side == 0 ? lo[axis] : hi[axis];
                     m[ua] = lo[ua] + u * W;
                     m[va] = lo[va] + v * H;
                     p[i][j] = b.at(m[0], m[1], m[2]);
                     float e = Math.min(Math.min(u * W, (1.0F - u) * W), Math.min(v * H, (1.0F - v) * H));
                     float line = (float)Math.exp(-e / 0.22F);
                     float glow = (float)Math.exp(-e / 1.1F);
                     float k = Math.max(0.0F, Math.min(1.0F, (m[1] - b.y0) / Math.max(0.01F, b.y1 - b.y0)));
                     float band = (float)Math.exp(-Math.pow((k - sweep) * 5.0F, 2.0));
                     float alpha = Math.min(1.0F, 0.12F + glow * 0.45F + line * 0.85F + band * 0.22F);
                     int body = mix(accent, main, 0.15F);
                     int rgb = mix(mix(body, rim, Math.min(1.0F, glow * 0.5F + line * 0.9F)), 16777215, band * 0.4F);
                     if (light) {
                        float add = Math.min(1.0F, line * 0.85F + glow * 0.3F + band * 0.2F);
                        c[i][j] = Math.round(add * 255.0F) << 24 | rim;
                     } else {
                        c[i][j] = Math.round(alpha * 255.0F) << 24 | rgb;
                     }
                  }
               }

               for (int i = 0; i < n; i++) {
                  for (int jx = 0; jx < n; jx++) {
                     if (light) {
                        glowQuad(vc, p[i][jx], c[i][jx], p[i + 1][jx], c[i + 1][jx], p[i + 1][jx + 1], c[i + 1][jx + 1], p[i][jx + 1], c[i][jx + 1]);
                     } else {
                        quad(vc, p[i][jx], c[i][jx], p[i + 1][jx], c[i + 1][jx], p[i + 1][jx + 1], c[i + 1][jx + 1], p[i][jx + 1], c[i][jx + 1]);
                     }
                  }
               }
            }
         }
      }
   }

   private static void glowQuad(VertexConsumer vc, Vector3f a, int ca, Vector3f b, int cb, Vector3f c, int cc, Vector3f d, int cd) {
      vc.vertex(a.x, a.y, a.z).color(ca);
      vc.vertex(b.x, b.y, b.z).color(cb);
      vc.vertex(c.x, c.y, c.z).color(cc);
      vc.vertex(d.x, d.y, d.z).color(cd);
   }

   private static void quad(VertexConsumer vc, Vector3f a, int ca, Vector3f b, int cb, Vector3f c, int cc, Vector3f d, int cd) {
      vc.vertex(a.x, a.y, a.z, ca, 0.5F, 0.5F, OverlayTexture.DEFAULT_UV, 15728880, 0.0F, 1.0F, 0.0F);
      vc.vertex(b.x, b.y, b.z, cb, 0.5F, 0.5F, OverlayTexture.DEFAULT_UV, 15728880, 0.0F, 1.0F, 0.0F);
      vc.vertex(c.x, c.y, c.z, cc, 0.5F, 0.5F, OverlayTexture.DEFAULT_UV, 15728880, 0.0F, 1.0F, 0.0F);
      vc.vertex(d.x, d.y, d.z, cd, 0.5F, 0.5F, OverlayTexture.DEFAULT_UV, 15728880, 0.0F, 1.0F, 0.0F);
   }

   private static int mix(int a, int b, float t) {
      int r = Math.round((a >> 16 & 0xFF) * (1.0F - t) + (b >> 16 & 0xFF) * t);
      int g = Math.round((a >> 8 & 0xFF) * (1.0F - t) + (b >> 8 & 0xFF) * t);
      int bl = Math.round((a & 0xFF) * (1.0F - t) + (b & 0xFF) * t);
      return r << 16 | g << 8 | bl;
   }

   private record Box(Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1) {
      Vector3f at(float x, float y, float z) {
         return this.m.transformPosition(x / 16.0F, y / 16.0F, z / 16.0F, new Vector3f());
      }
   }
}
