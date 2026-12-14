package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.EntityType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Model;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.ParrotEntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.model.ModelPart.Cuboid;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.mixin.GoobaaModelPartAccessor;
import ru.avdeeeeeva.screen.Menu;
import ru.avdeeeeeva.utils.render.GoobaaPetState;

@Environment(EnvType.CLIENT)
public final class XRayFx {
   private static final RenderLayer LAYER = RenderLayer.of(
      "client_xray", RenderSetup.builder(pipeline("xray", DepthTestFunction.LEQUAL_DEPTH_TEST)).expectedBufferSize(262144).build()
   );
   private static final RenderLayer LAYER_THROUGH = RenderLayer.of(
      "client_xray_through", RenderSetup.builder(pipeline("xray_through", DepthTestFunction.NO_DEPTH_TEST)).expectedBufferSize(262144).build()
   );
   private static final RenderLayer DEPTH = RenderLayer.of(
      "client_xray_depth",
      RenderSetup.builder(
            RenderPipelines.register(
               RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
                  .withLocation(Identifier.of("client", "pipeline/xray_depth"))
                  .withVertexShader("core/position_color")
                  .withFragmentShader("core/position_color")
                  .withColorWrite(false)
                  .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                  .withDepthWrite(true)
                  .withCull(false)
                  .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                  .build()
            )
         )
         .expectedBufferSize(16384)
         .build()
   );
   private static final Set<String> OUTER = Set.of("hat", "jacket", "left_sleeve", "right_sleeve", "left_pants", "right_pants");
   private static XRay current;
   private static int depth;
   private static boolean bodyDone;
   private static final List<XRayFx.Job> JOBS = new ArrayList<>();
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static boolean worldPass;
   private static final int RADIOGRAPH = 0;
   private static final int NEON = 1;
   private static final int SOLID = 2;
   private static final int[][] FACES = new int[][]{{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
   private static final int SIDES = 10;

   private XRayFx() {
   }

   private static RenderPipeline pipeline(String name, DepthTestFunction depth) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
            .withLocation(Identifier.of("client", "pipeline/" + name))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthTestFunction(depth)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .build()
      );
   }

   public static void worldPass(boolean on) {
      if (on) {
         JOBS.clear();
      }

      worldPass = on;
   }

   public static void flush() {
      if (!JOBS.isEmpty()) {
         try {
            JOBS.sort((a, bx) -> Float.compare(bx.distance, a.distance));
            Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);

            for (XRayFx.Job job : JOBS) {
               job.color.accept(imm.getBuffer(job.through ? LAYER_THROUGH : LAYER));
            }

            imm.draw();
            VertexConsumer vc = imm.getBuffer(DEPTH);

            for (XRayFx.Job job : JOBS) {
               for (XRayFx.Limb b : job.boxes) {
                  shell(vc, b, 0, 1.0F);
               }
            }

            imm.draw();
         } finally {
            JOBS.clear();
         }
      }
   }

   public static void begin(LivingEntityRenderState state) {
      depth++;
      if (depth <= 1) {
         current = null;
         bodyDone = false;
         XRay x = XRay.get();
         if (x != null && x.isEnabled() && !state.invisible && !Menu.isGuiPreview(state) && state.entityType != EntityType.ARMOR_STAND) {
            MinecraftClient mc = MinecraftClient.getInstance();
            boolean player = state.entityType == EntityType.PLAYER;
            boolean mine = player && state instanceof PlayerEntityRenderState p && mc.player != null && p.id == mc.player.getId();
            boolean pet = !player && state instanceof GoobaaPetState ps && ps.goobaa$isPet();
            boolean on = mine ? x.self.getValue() : (player ? x.players.getValue() : (pet ? x.pets.getValue() : x.mobs.getValue()));
            if (on) {
               current = x;
            }
         }
      }
   }

   public static void end() {
      depth = Math.max(0, depth - 1);
      if (depth == 0) {
         current = null;
      }
   }

   public static boolean takeModel(Model model, Object state, MatrixStack matrices, RenderCommandQueue queue) {
      XRay x = current;
      if (x == null) {
         return false;
      } else if (bodyDone) {
         if (model instanceof ParrotEntityModel) {
            if (!x.pets.getValue()) {
               return false;
            }

            try {
               model.setAngles(state);
            } catch (Throwable var6) {
               return false;
            }

            draw(x, model.getRootPart(), matrices, queue);
         }

         return true;
      } else {
         bodyDone = true;

         try {
            model.setAngles(state);
         } catch (Throwable var7) {
            return false;
         }

         draw(x, model.getRootPart(), matrices, queue);
         return true;
      }
   }

   public static boolean takePart(ModelPart part, MatrixStack matrices, RenderCommandQueue queue) {
      return current != null;
   }

   private static void walk(ModelPart part, String name, boolean inHead, MatrixStack ms, Map<String, XRayFx.Limb> limbs, List<XRayFx.Limb> boxes) {
      if (part.visible && !OUTER.contains(name)) {
         boolean head = inHead || name.contains("head");
         ms.push();
         part.applyTransform(ms);
         GoobaaModelPartAccessor acc = (GoobaaModelPartAccessor)(Object)part;
         if (!part.hidden) {
            Matrix4f m = new Matrix4f(ms.peek().getPositionMatrix());

            for (Cuboid c : acc.goobaa$cuboids()) {
               XRayFx.Limb limb = new XRayFx.Limb(m, c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ, name, head);
               boxes.add(limb);
               limbs.putIfAbsent(name, limb);
            }
         }

         for (Entry<String, ModelPart> child : acc.goobaa$children().entrySet()) {
            walk(child.getValue(), child.getKey(), head, ms, limbs, boxes);
         }

         ms.pop();
      }
   }

   private static void draw(XRay x, ModelPart root, MatrixStack matrices, RenderCommandQueue queue) {
      Map<String, XRayFx.Limb> limbs = new HashMap<>();
      List<XRayFx.Limb> boxes = new ArrayList<>();
      MatrixStack ms = new MatrixStack();
      ms.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
      walk(root, "root", false, ms, limbs, boxes);
      if (!boxes.isEmpty()) {
         int tint = x.tint();
         String look = x.look.getValue();
         float glow = x.glow.getValue();
         boolean radiograph = look.equals("Radiograph");
         boolean stick = look.equals("Stick Figure");
         int shell = radiograph ? 1708080 : (stick ? 788502 : 460044);
         float shellAlpha = radiograph ? 0.6F : (stick ? 0.8F : 0.88F);
         int edge = radiograph ? mix(tint, 16777215, 0.6F) : tint;
         float edgeGlow = radiograph ? 0.42F : (stick ? 0.12F : 0.18F);
         int bone = radiograph
            ? mix(mix(tint, 11832575, 0.5F), 16051967, 0.72F)
            : (stick ? mix(mix(tint, 11832575, 0.4F), 16777215, 0.6F) : mix(tint, 9391615, 0.5F));
         boolean humanoid = limbs.containsKey("head")
            && limbs.containsKey("body")
            && (limbs.containsKey("right_arm") || limbs.containsKey("left_arm"))
            && (limbs.containsKey("right_leg") || limbs.containsKey("left_leg"));
         Consumer<VertexConsumer> color = vc -> {
            for (XRayFx.Limb bxx : boxes) {
               shell(vc, bxx, shell, shellAlpha);
            }

            for (XRayFx.Limb bx : boxes) {
               edges(vc, bx, edge, edgeGlow);
            }

            XRayFx.Pen pen = new XRayFx.Pen();
            pen.out = vc;
            pen.r = (bone >> 16 & 0xFF) / 255.0F;
            pen.g = (bone >> 8 & 0xFF) / 255.0F;
            pen.b = (bone & 0xFF) / 255.0F;
            pen.glow = glow;
            if (stick) {
               pen.mode = 1;
               pen.base = 0.45F;
               pen.rim = 1.3F;
               if (humanoid) {
                  stickFigure(pen, limbs);
               } else {
                  creature(pen, boxes, true);
               }
            } else {
               pen.mode = 0;
               pen.base = radiograph ? 0.13F : 0.2F;
               pen.rim = radiograph ? 1.25F : 1.05F;
               if (humanoid) {
                  skeleton(pen, limbs);
               } else {
                  creature(pen, boxes, false);
               }
            }
         };
         if (worldPass) {
            Vector3f mid = new Vector3f();

            for (XRayFx.Limb b : boxes) {
               mid.add(b.at(b.cx(), b.cy(), b.cz()));
            }

            mid.div(boxes.size());
            JOBS.add(new XRayFx.Job(mid.length(), x.throughWalls.getValue(), color, boxes));
         } else {
            queue.submitCustom(new MatrixStack(), LAYER, (entry, vc) -> color.accept(vc));
         }
      }
   }

   private static Vector3f corner(XRayFx.Limb b, int i) {
      return b.at((i & 1) == 0 ? b.x0 : b.x1, (i & 2) == 0 ? b.y0 : b.y1, (i & 4) == 0 ? b.z0 : b.z1);
   }

   private static void shell(VertexConsumer vc, XRayFx.Limb b, int rgb, float alpha) {
      Vector3f[] c = new Vector3f[8];

      for (int i = 0; i < 8; i++) {
         c[i] = corner(b, i);
      }

      for (int[] f : FACES) {
         Vector3f n = new Vector3f(c[f[1]]).sub(c[f[0]]).cross(new Vector3f(c[f[3]]).sub(c[f[0]]));
         Vector3f mid = new Vector3f(c[f[0]]).add(c[f[2]]).mul(0.5F);
         float ndv = n.lengthSquared() > 0.0F && mid.lengthSquared() > 0.0F ? Math.abs(n.normalize().dot(new Vector3f(mid).normalize())) : 1.0F;
         float a = alpha * (0.8F + 0.2F * ndv);
         float lift = 0.35F * (1.0F - ndv);
         int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * (1.0F + lift) * a));
         int g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * (1.0F + lift) * a));
         int bl = Math.min(255, Math.round((rgb & 0xFF) * (1.0F + lift) * a));
         int ia = Math.round(a * 255.0F);

         for (int i : f) {
            vc.vertex(c[i].x, c[i].y, c[i].z).color(r, g, bl, ia);
         }
      }
   }

   private static void edges(VertexConsumer vc, XRayFx.Limb b, int rgb, float glow) {
      if (!(glow <= 0.01F)) {
         Vector3f[] c = new Vector3f[8];

         for (int i = 0; i < 8; i++) {
            c[i] = corner(b, i);
         }

         int r = Math.round((rgb >> 16 & 0xFF) * glow);
         int g = Math.round((rgb >> 8 & 0xFF) * glow);
         int bl = Math.round((rgb & 0xFF) * glow);

         for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
               if ((i & bit) == 0) {
                  strip(vc, c[i], c[i | bit], 0.006F, r, g, bl);
               }
            }
         }
      }
   }

   private static void strip(VertexConsumer vc, Vector3f a, Vector3f b, float width, int r, int g, int bl) {
      Vector3f mid = new Vector3f(a).add(b).mul(0.5F);
      Vector3f side = new Vector3f(b).sub(a).cross(mid);
      if (!(side.lengthSquared() < 1.0E-12F)) {
         side.normalize(width);
         vc.vertex(a.x - side.x, a.y - side.y, a.z - side.z).color(r, g, bl, 1);
         vc.vertex(a.x + side.x, a.y + side.y, a.z + side.z).color(r, g, bl, 1);
         vc.vertex(b.x + side.x, b.y + side.y, b.z + side.z).color(r, g, bl, 1);
         vc.vertex(b.x - side.x, b.y - side.y, b.z - side.z).color(r, g, bl, 1);
      }
   }

   private static void tube(XRayFx.Pen pen, XRayFx.Limb l, float ax, float ay, float az, float bx, float by, float bz, float ra, float rb) {
      Vector3f axis = new Vector3f(bx - ax, by - ay, bz - az);
      if (!(axis.lengthSquared() < 1.0E-8F)) {
         axis.normalize();
         Vector3f u = Math.abs(axis.y) < 0.9F ? new Vector3f(axis).cross(0.0F, 1.0F, 0.0F).normalize() : new Vector3f(axis).cross(1.0F, 0.0F, 0.0F).normalize();
         Vector3f v = new Vector3f(axis).cross(u).normalize();
         Vector3f[] pa = new Vector3f[11];
         Vector3f[] pb = new Vector3f[11];
         Vector3f[] na = new Vector3f[11];

         for (int i = 0; i <= 10; i++) {
            double t = i / 10.0 * Math.PI * 2.0;
            float cs = (float)Math.cos(t);
            float sn = (float)Math.sin(t);
            float nx = u.x * cs + v.x * sn;
            float ny = u.y * cs + v.y * sn;
            float nz = u.z * cs + v.z * sn;
            pa[i] = l.at(ax + nx * ra, ay + ny * ra, az + nz * ra);
            pb[i] = l.at(bx + nx * rb, by + ny * rb, bz + nz * rb);
            na[i] = l.dir(nx, ny, nz);
         }

         for (int i = 0; i < 10; i++) {
            pen.vertex(pa[i], na[i]);
            pen.vertex(pb[i], na[i]);
            pen.vertex(pb[i + 1], na[i + 1]);
            pen.vertex(pa[i + 1], na[i + 1]);
         }
      }
   }

   private static void ball(XRayFx.Pen pen, XRayFx.Limb l, float cx, float cy, float cz, float rx, float ry, float rz) {
      int lon = 12;
      int lat = 8;
      Vector3f[][] p = new Vector3f[lat + 1][lon + 1];
      Vector3f[][] n = new Vector3f[lat + 1][lon + 1];

      for (int j = 0; j <= lat; j++) {
         double phi = (double)j / lat * Math.PI - (Math.PI / 2);

         for (int i = 0; i <= lon; i++) {
            double th = (double)i / lon * Math.PI * 2.0;
            float x = (float)(Math.cos(phi) * Math.cos(th));
            float y = (float)Math.sin(phi);
            float z = (float)(Math.cos(phi) * Math.sin(th));
            p[j][i] = l.at(cx + x * rx, cy + y * ry, cz + z * rz);
            n[j][i] = l.dir(x / rx, y / ry, z / rz);
         }
      }

      grid(pen, p, n, null);
   }

   private static void grid(XRayFx.Pen pen, Vector3f[][] p, Vector3f[][] n, float[][] paint) {
      for (int j = 0; j < p.length - 1; j++) {
         for (int i = 0; i < p[j].length - 1; i++) {
            corner(pen, p, n, paint, j, i);
            corner(pen, p, n, paint, j + 1, i);
            corner(pen, p, n, paint, j + 1, i + 1);
            corner(pen, p, n, paint, j, i + 1);
         }
      }

      pen.paint = 1.0F;
   }

   private static void corner(XRayFx.Pen pen, Vector3f[][] p, Vector3f[][] n, float[][] paint, int j, int i) {
      if (paint != null) {
         pen.paint = paint[j][i];
      }

      pen.vertex(p[j][i], n[j][i]);
   }

   private static void ring(XRayFx.Pen pen, XRayFx.Limb l, float cx, float cy, float cz, int axis, float ra, float rb, float small) {
      int segs = 20;
      int sides = 8;
      Vector3f[][] p = new Vector3f[segs + 1][sides + 1];
      Vector3f[][] n = new Vector3f[segs + 1][sides + 1];

      for (int i = 0; i <= segs; i++) {
         double a = (double)i / segs * Math.PI * 2.0;
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);

         for (int j = 0; j <= sides; j++) {
            double b = (double)j / sides * Math.PI * 2.0;
            float cb = (float)Math.cos(b);
            float sb = (float)Math.sin(b);
            float rx = ca * (ra + small * cb);
            float ry = sa * (rb + small * cb);
            float h = small * sb;
            float nx = ca * cb;
            float ny = sa * cb;
            float[] q = axis == 0 ? new float[]{h, rx, ry, sb, nx, ny} : (axis == 1 ? new float[]{rx, h, ry, nx, sb, ny} : new float[]{rx, ry, h, nx, ny, sb});
            p[i][j] = l.at(cx + q[0], cy + q[1], cz + q[2]);
            n[i][j] = l.dir(q[3], q[4], q[5]);
         }
      }

      grid(pen, p, n, null);
   }

   private static void ring(XRayFx.Pen pen, XRayFx.Limb l, float cx, float cy, float cz, int axis, float big, float small) {
      ring(pen, l, cx, cy, cz, axis, big, big, small);
   }

   private static void skeleton(XRayFx.Pen pen, Map<String, XRayFx.Limb> limbs) {
      XRayFx.Limb head = limbs.get("head");
      XRayFx.Limb body = limbs.get("body");
      if (head != null) {
         skull(pen, head);
      }

      if (body != null) {
         torso(pen, body);
      }

      arm(pen, limbs.get("right_arm"));
      arm(pen, limbs.get("left_arm"));
      leg(pen, limbs.get("right_leg"));
      leg(pen, limbs.get("left_leg"));
   }

   private static void skull(XRayFx.Pen pen, XRayFx.Limb h) {
      float w = h.size(0);
      float ht = h.size(1);
      float d = h.size(2);
      float cx = h.cx();
      float cy = h.y0 + ht * 0.46F;
      float cz = h.cz() + d * 0.02F;
      float rx = w * 0.43F;
      float ry = ht * 0.43F;
      float rz = d * 0.44F;
      int lon = 72;
      int lat = 44;
      Vector3f[][] local = new Vector3f[lat + 1][lon + 1];
      float[][] paint = new float[lat + 1][lon + 1];

      for (int j = 0; j <= lat; j++) {
         double phi = (double)j / lat * Math.PI - (Math.PI / 2);
         float dy = (float)Math.sin(phi);
         float ring = (float)Math.cos(phi);

         for (int i = 0; i <= lon; i++) {
            double th = (double)i / lon * Math.PI * 2.0;
            float dx = ring * (float)Math.sin(th);
            float dz = -ring * (float)Math.cos(th);
            local[j][i] = skullPoint(dx, dy, dz, cx, cy, cz, rx, ry, rz);
            paint[j][i] = face(dx, dy, dz);
         }
      }

      Vector3f[][] p = new Vector3f[lat + 1][lon + 1];
      Vector3f[][] n = new Vector3f[lat + 1][lon + 1];
      Vector3f centre = new Vector3f(cx, cy, cz);

      for (int j = 0; j <= lat; j++) {
         for (int i = 0; i <= lon; i++) {
            Vector3f q = local[j][i];
            Vector3f a = local[j][(i + 1) % lon];
            Vector3f b = local[j][(i - 1 + lon) % lon];
            Vector3f c = local[Math.min(lat, j + 1)][i];
            Vector3f e = local[Math.max(0, j - 1)][i];
            Vector3f nn = new Vector3f(a).sub(b).cross(new Vector3f(c).sub(e));
            Vector3f out = new Vector3f(q).sub(centre);
            if (nn.lengthSquared() < 1.0E-10F) {
               nn.set(out);
            } else if (nn.dot(out) < 0.0F) {
               nn.negate();
            }

            p[j][i] = h.at(q.x, q.y, q.z);
            n[j][i] = h.dir(nn.x, nn.y, nn.z);
         }
      }

      grid(pen, p, n, paint);
      int mode = pen.mode;
      if (mode != 1) {
         pen.mode = 2;
      }

      float s = Math.min(w, ht) / 8.0F;

      for (int k = -3; k <= 3; k++) {
         float ax = k * 0.165F;
         float ay = 0.74F;
         float dx = (float)(Math.cos(ay) * Math.sin(ax));
         float dy = (float)Math.sin(ay);
         float dz = (float)(-Math.cos(ay) * Math.cos(ax));
         Vector3f t = skullPoint(dx * 1.02F, dy * 1.02F, dz * 1.02F, cx, cy, cz, rx, ry, rz);
         ball(pen, h, t.x, t.y, t.z, 0.17F * s, 0.34F * s, 0.12F * s);
      }

      pen.mode = mode;
      ball(pen, h, cx, h.y0 + ht * 0.95F, cz + d * 0.1F, 0.5F * s, 0.22F * s, 0.45F * s);
   }

   private static Vector3f skullPoint(float dx, float dy, float dz, float cx, float cy, float cz, float rx, float ry, float rz) {
      float lower = smooth(0.12F, 0.95F, dy);
      float sx = 1.0F - 0.3F * lower;
      float sz = dz > 0.0F ? (1.0F - 0.5F * lower) * (1.0F + 0.06F * (1.0F - lower)) : 1.0F - 0.06F * lower;
      return new Vector3f(cx + dx * rx * sx, cy + dy * ry, cz + dz * rz * sz);
   }

   private static float face(float dx, float dy, float dz) {
      if (dz > -0.08F) {
         return 1.0F;
      } else {
         float ax = (float)Math.atan2(dx, -dz);
         float ay = (float)Math.asin(Math.max(-1.0F, Math.min(1.0F, dy)));
         float p = 1.0F;

         for (int side = -1; side <= 1; side += 2) {
            float ex = (ax - side * 0.4F) / 0.29F;
            float ey = (ay - 0.1F) / 0.24F;
            float e = (float)Math.sqrt(ex * ex + ey * ey);
            p *= 0.08F + 0.92F * smooth(0.7F, 1.0F, e);
            float rimD = (e - 1.1F) / 0.16F;
            p += 0.6F * (float)Math.exp(-rimD * rimD);
            float cx = (ax - side * 0.68F) / 0.2F;
            float cy = (ay - 0.4F) / 0.14F;
            p += 0.3F * (float)Math.exp(-(cx * cx + cy * cy));
         }

         float ny = (ay - 0.33F) / 0.2F;
         if (ny > -0.2F && ny < 1.2F) {
            float half = 0.04F + 0.1F * smooth(-0.2F, 0.8F, ny);
            float inX = 1.0F - smooth(half * 0.7F, half, Math.abs(ax));
            float inY = smooth(-0.2F, 0.1F, ny) * (1.0F - smooth(0.9F, 1.2F, ny));
            p *= 1.0F - 0.88F * inX * inY;
         }

         float gy = (ay - 0.88F) / 0.05F;
         return p * (1.0F - 0.5F * (float)Math.exp(-gy * gy) * (1.0F - smooth(0.4F, 0.6F, Math.abs(ax))));
      }
   }

   private static void torso(XRayFx.Pen pen, XRayFx.Limb b) {
      float s = (b.x1 - b.x0) / 8.0F;
      float cx = b.cx();
      float cz = b.cz();
      float top = b.y0;
      float hgt = b.y1 - b.y0;
      float k = hgt / 12.0F;
      float halfD = (b.z1 - b.z0) * 0.5F;
      float back = cz + halfD * 0.55F;
      float front = b.z0 + 0.4F * k;
      float depthScale = Math.max(0.6F, halfD / 2.0F);
      tube(pen, b, cx, top + 0.2F * k, back, cx, top + 10.6F * k, back, 0.16F * s, 0.16F * s);

      for (int i = 0; i < 13; i++) {
         float y = top + (0.3F + i * 0.8F) * k;
         ball(pen, b, cx, y, back, 0.58F * s, 0.3F * k, 0.48F * s);
      }

      for (int i = 0; i < 9; i++) {
         float y = top + (1.4F + i * 0.75F) * k;
         float wide = (2.2F + 1.25F * (float)Math.sin(Math.PI * (i + 0.6) / 9.6)) * s;
         float deep = (1.55F + 0.15F * (float)Math.sin(Math.PI * (i + 0.5) / 9.0)) * depthScale;

         for (int side = -1; side <= 1; side += 2) {
            rib(pen, b, cx, y, cz, wide, deep, side, k);
         }
      }

      tube(pen, b, cx, top + 1.2F * k, front + 0.2F * k, cx, top + 6.9F * k, front + 0.35F * k, 0.32F * s, 0.24F * s);

      for (int side = -1; side <= 1; side += 2) {
         tube(pen, b, cx + side * 0.4F * s, top + 0.9F * k, front + 0.45F * k, cx + side * 3.5F * s, top + 0.45F * k, cz, 0.26F * s, 0.24F * s);
      }

      for (int side = -1; side <= 1; side += 2) {
         ball(pen, b, cx + side * 1.9F * s, top + 10.0F * k, cz, 1.45F * s, 1.15F * k, 0.7F * depthScale);
      }

      ball(pen, b, cx, top + 10.5F * k, back, 0.8F * s, 1.0F * k, 0.45F * s);
      ring(pen, b, cx, top + 11.3F * k, cz - 0.2F * k, 1, 1.45F * s, 0.22F * s);
   }

   private static void rib(XRayFx.Pen pen, XRayFx.Limb b, float cx, float y, float cz, float wide, float deep, int side, float k) {
      int n = 12;
      float from = (float)Math.toRadians(98.0);
      float to = (float)Math.toRadians(-72.0);
      float px = 0.0F;
      float py = 0.0F;
      float pz = 0.0F;

      for (int i = 0; i <= n; i++) {
         float t = from + (to - from) * i / n;
         float sin = (float)Math.sin(t);
         float x = cx + side * wide * (float)Math.cos(t);
         float z = cz + deep * sin;
         float yy = y + (1.0F - sin) * 0.42F * k;
         if (i > 0) {
            float r0 = 0.24F - 0.08F * (i - 1) / n;
            float r1 = 0.24F - 0.08F * i / n;
            tube(pen, b, px, py, pz, x, yy, z, r0 * k, r1 * k);
         }

         px = x;
         py = yy;
         pz = z;
      }
   }

   private static void arm(XRayFx.Pen pen, XRayFx.Limb l) {
      if (l != null) {
         float w = (l.x1 - l.x0) / 4.0F;
         float cx = l.cx();
         float cz = l.cz();
         float top = l.y0;
         float bottom = l.y1;
         float k = (l.y1 - l.y0) / 12.0F;
         ball(pen, l, cx, top + 1.3F * k, cz, 0.95F * w, 0.85F * k, 0.95F * w);
         tube(pen, l, cx, top + 1.6F * k, cz, cx, top + 6.0F * k, cz, 0.44F * w, 0.38F * w);
         ring(pen, l, cx, top + 6.3F * k, cz, 1, 0.5F * w, 0.2F * w);
         ball(pen, l, cx, top + 6.3F * k, cz, 0.5F * w, 0.42F * k, 0.5F * w);
         tube(pen, l, cx - 0.36F * w, top + 6.6F * k, cz, cx - 0.3F * w, bottom - 1.7F * k, cz, 0.24F * w, 0.2F * w);
         tube(pen, l, cx + 0.36F * w, top + 6.6F * k, cz, cx + 0.32F * w, bottom - 1.7F * k, cz, 0.2F * w, 0.18F * w);
         ball(pen, l, cx, bottom - 1.4F * k, cz, 0.45F * w, 0.32F * k, 0.42F * w);
         ball(pen, l, cx, bottom - 0.65F * k, cz, 0.72F * w, 0.5F * k, 0.4F * w);
      }
   }

   private static void leg(XRayFx.Pen pen, XRayFx.Limb l) {
      if (l != null) {
         float w = (l.x1 - l.x0) / 4.0F;
         float cx = l.cx();
         float cz = l.cz();
         float top = l.y0;
         float bottom = l.y1;
         float k = (l.y1 - l.y0) / 12.0F;
         ball(pen, l, cx, top + 0.7F * k, cz, 0.85F * w, 0.75F * k, 0.85F * w);
         tube(pen, l, cx, top + 0.9F * k, cz, cx, top + 5.6F * k, cz, 0.5F * w, 0.44F * w);
         ring(pen, l, cx, top + 6.0F * k, cz, 1, 0.72F * w, 0.25F * w);
         ball(pen, l, cx, top + 6.0F * k, l.z0 + 0.65F * w, 0.5F * w, 0.55F * k, 0.26F * w);
         tube(pen, l, cx - 0.2F * w, top + 6.4F * k, cz, cx - 0.18F * w, bottom - 1.3F * k, cz, 0.42F * w, 0.34F * w);
         tube(pen, l, cx + 0.55F * w, top + 6.6F * k, cz, cx + 0.5F * w, bottom - 1.4F * k, cz, 0.2F * w, 0.18F * w);
         ball(pen, l, cx, bottom - 1.0F * k, cz, 0.45F * w, 0.38F * k, 0.45F * w);
         ball(pen, l, cx, bottom - 0.42F * k, cz - 0.55F * w, 0.68F * w, 0.32F * k, 1.05F * w);
      }
   }

   private static boolean bodyName(String name) {
      return name.contains("body") || name.contains("torso") || name.contains("chest");
   }

   private static void creature(XRayFx.Pen pen, List<XRayFx.Limb> boxes, boolean stick) {
      XRayFx.Limb head = null;

      for (XRayFx.Limb b : boxes) {
         if (b.head && (b.name.equals("head") || b.name.equals("real_head")) && (head == null || b.volume() > head.volume())) {
            head = b;
         }
      }

      if (head == null) {
         for (XRayFx.Limb bx : boxes) {
            if (bx.head && (head == null || bx.volume() > head.volume())) {
               head = bx;
            }
         }
      }

      XRayFx.Limb body = null;

      for (XRayFx.Limb bxx : boxes) {
         if (!bxx.head && bodyName(bxx.name) && (body == null || bxx.volume() > body.volume())) {
            body = bxx;
         }
      }

      if (body == null) {
         for (XRayFx.Limb bxxx : boxes) {
            if (bxxx != head && !bxxx.head && (body == null || bxxx.volume() > body.volume())) {
               body = bxxx;
            }
         }
      }

      for (XRayFx.Limb bxxxx : boxes) {
         if (bxxxx == head) {
            if (stick) {
               headRing(
                  pen,
                  bxxxx,
                  bxxxx.cx(),
                  bxxxx.cy(),
                  bxxxx.cz(),
                  Math.min(bxxxx.size(0), bxxxx.size(1)) * 0.42F,
                  Math.min(bxxxx.size(0), bxxxx.size(1)) * 0.06F
               );
            } else {
               skull(pen, bxxxx);
            }
         } else if (bxxxx.head) {
            if (head != null && bxxxx.volume() >= 0.2F * head.volume() && bxxxx.longest() >= 2.0F) {
               bone(pen, bxxxx, 0.8F, stick);
            }
         } else if (bxxxx == body || body != null && bodyName(bxxxx.name) && bxxxx.volume() >= 0.35F * body.volume()) {
            int axis = bxxxx == body ? longestAxis(bxxxx) : alignedAxis(bxxxx, body);
            if (stick) {
               bone(pen, bxxxx, 1.4F, true);
            } else {
               barrel(pen, bxxxx, axis);
            }
         } else if (bxxxx.longest() >= 1.5F && bxxxx.volume() >= 1.0F) {
            bone(pen, bxxxx, 1.0F, stick);
         }
      }
   }

   private static int longestAxis(XRayFx.Limb b) {
      float x = b.size(0);
      float y = b.size(1);
      float z = b.size(2);
      return x >= y && x >= z ? 0 : (y >= z ? 1 : 2);
   }

   private static int alignedAxis(XRayFx.Limb b, XRayFx.Limb other) {
      int oa = longestAxis(other);
      Vector3f want = other.at(oa == 0 ? 1.0F : 0.0F, oa == 1 ? 1.0F : 0.0F, oa == 2 ? 1.0F : 0.0F).sub(other.at(0.0F, 0.0F, 0.0F)).normalize();
      int best = longestAxis(b);
      float bestDot = -1.0F;

      for (int a = 0; a < 3; a++) {
         Vector3f d = b.at(a == 0 ? 1.0F : 0.0F, a == 1 ? 1.0F : 0.0F, a == 2 ? 1.0F : 0.0F).sub(b.at(0.0F, 0.0F, 0.0F)).normalize();
         float dot = Math.abs(d.dot(want));
         if (dot > bestDot) {
            bestDot = dot;
            best = a;
         }
      }

      return best;
   }

   private static float[] along(XRayFx.Limb b, int axis, float t) {
      float[] p = new float[]{b.cx(), b.cy(), b.cz()};
      p[axis] += b.size(axis) * t;
      return p;
   }

   private static void bone(XRayFx.Pen pen, XRayFx.Limb b, float thick, boolean stick) {
      int axis = longestAxis(b);
      float len = b.size(axis);
      float cross = Math.min(b.size((axis + 1) % 3), b.size((axis + 2) % 3));
      if (len < 1.45F * cross) {
         ball(pen, b, b.cx(), b.cy(), b.cz(), b.size(0) * 0.32F, b.size(1) * 0.32F, b.size(2) * 0.32F);
      } else {
         float r = Math.max(0.12F, Math.min(1.1F, cross * (stick ? 0.16F : 0.2F) * thick));
         float[] a = along(b, axis, -0.38F);
         float[] e = along(b, axis, 0.38F);
         tube(pen, b, a[0], a[1], a[2], e[0], e[1], e[2], r, r * 0.85F);
         float ja = r * 1.55F;
         float je = r * 1.4F;
         ball(pen, b, a[0], a[1], a[2], ja, ja, ja);
         ball(pen, b, e[0], e[1], e[2], je, je, je);
      }
   }

   private static void barrel(XRayFx.Pen pen, XRayFx.Limb b, int axis) {
      int u = (axis + 1) % 3;
      int v = (axis + 2) % 3;
      float len = b.size(axis);
      float du = b.size(u);
      float dv = b.size(v);
      float cross = Math.min(du, dv);
      float[] a = along(b, axis, -0.46F);
      float[] e = along(b, axis, 0.46F);
      tube(pen, b, a[0], a[1], a[2], e[0], e[1], e[2], 0.07F * cross, 0.07F * cross);
      int count = Math.max(4, Math.min(14, Math.round(len / 0.9F)));

      for (int i = 0; i < count; i++) {
         float[] c = along(b, axis, -0.44F + 0.88F * i / (count - 1));
         float[] rad = new float[3];
         rad[axis] = 0.32F * len / count;
         rad[u] = 0.13F * cross;
         rad[v] = 0.13F * cross;
         ball(pen, b, c[0], c[1], c[2], rad[0], rad[1], rad[2]);
      }

      int ribs = Math.max(3, Math.min(6, Math.round(len / 1.9F)));
      float small = Math.max(0.08F, Math.min(0.24F, 0.035F * cross));

      for (int i = 0; i < ribs; i++) {
         float t = -0.34F + 0.56F * i / (ribs - 1);
         float[] c = along(b, axis, t);
         float swell = 0.82F + 0.18F * (float)Math.sin(Math.PI * (i + 0.5) / ribs);
         ring(
            pen,
            b,
            c[0],
            c[1],
            c[2],
            axis,
            0.4F * swell * (axis == 0 ? du : (axis == 1 ? dv : du)),
            0.4F * swell * (axis == 0 ? dv : (axis == 1 ? du : dv)),
            small
         );
      }

      float[] hip = along(b, axis, 0.36F);
      float[] rad = new float[3];
      rad[axis] = 0.12F * len;
      rad[u] = 0.3F * du;
      rad[v] = 0.3F * dv;
      ball(pen, b, hip[0], hip[1], hip[2], rad[0], rad[1], rad[2]);
   }

   private static void stickFigure(XRayFx.Pen pen, Map<String, XRayFx.Limb> limbs) {
      XRayFx.Limb body = limbs.get("body");
      XRayFx.Limb head = limbs.get("head");
      float tube = 0.42F;
      if (body != null) {
         float cx = body.cx();
         float cz = body.cz();
         float s = (body.x1 - body.x0) / 8.0F;
         tube(pen, body, cx, body.y0 + 0.2F, cz, cx, body.y1 - 0.4F, cz, tube * s, tube * s);
         ball(pen, body, cx, body.y0 + 0.2F, cz, 0.75F * s, 0.75F * s, 0.75F * s);
         ball(pen, body, cx, body.y1 - 0.4F, cz, 0.75F * s, 0.75F * s, 0.75F * s);
      }

      if (head != null) {
         float cx = head.cx();
         float cz = head.cz();
         float s = (head.x1 - head.x0) / 8.0F;
         headRing(pen, head, cx, (head.y0 + head.y1) * 0.5F, cz, 3.3F * s, tube * s);
         tube(pen, head, cx, (head.y0 + head.y1) * 0.5F + 3.3F * s, cz, cx, head.y1 + 0.2F, cz, tube * s, tube * s);
      }

      for (String name : new String[]{"right_arm", "left_arm", "right_leg", "left_leg"}) {
         XRayFx.Limb l = limbs.get(name);
         if (l != null) {
            boolean arm = name.endsWith("arm");
            float cx = l.cx();
            float cz = l.cz();
            float w = (l.x1 - l.x0) / 4.0F;
            float top = l.y0 + (arm ? 1.0F : 0.2F);
            float mid = l.y0 + (l.y1 - l.y0) * 0.52F;
            float end = l.y1 - 0.5F;
            tube(pen, l, cx, top, cz, cx, mid, cz, tube * w, tube * w);
            tube(pen, l, cx, mid, cz, cx, end, cz, tube * w, tube * w);
            ball(pen, l, cx, top, cz, 0.7F * w, 0.7F * w, 0.7F * w);
            ball(pen, l, cx, mid, cz, 0.7F * w, 0.7F * w, 0.7F * w);
            ball(pen, l, cx, end, cz, 0.75F * w, 0.75F * w, 0.75F * w);
         }
      }
   }

   private static void headRing(XRayFx.Pen pen, XRayFx.Limb l, float cx, float cy, float cz, float big, float small) {
      Vector3f centre = l.at(cx, cy, cz);
      Vector3f view = new Vector3f(centre).normalize();
      Vector3f x = new Vector3f(view).cross(0.0F, 1.0F, 0.0F);
      if (x.lengthSquared() < 1.0E-6F) {
         x.set(1.0F, 0.0F, 0.0F);
      }

      x.normalize();
      Vector3f y = new Vector3f(x).cross(view).normalize();
      float scale = l.at(cx + 1.0F, cy, cz).sub(centre).length();
      int segs = 28;
      int sides = 8;
      Vector3f[][] p = new Vector3f[segs + 1][sides + 1];
      Vector3f[][] n = new Vector3f[segs + 1][sides + 1];

      for (int i = 0; i <= segs; i++) {
         double a = (double)i / segs * Math.PI * 2.0;
         Vector3f radial = new Vector3f(x).mul((float)Math.cos(a)).add(new Vector3f(y).mul((float)Math.sin(a)));

         for (int j = 0; j <= sides; j++) {
            double b = (double)j / sides * Math.PI * 2.0;
            Vector3f nn = new Vector3f(radial).mul((float)Math.cos(b)).add(new Vector3f(view).mul((float)Math.sin(b)));
            n[i][j] = nn;
            p[i][j] = new Vector3f(centre).add(new Vector3f(radial).mul(big * scale)).add(new Vector3f(nn).mul(small * scale));
         }
      }

      grid(pen, p, n, null);
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static int mix(int a, int b, float t) {
      int r = Math.round((a >> 16 & 0xFF) * (1.0F - t) + (b >> 16 & 0xFF) * t);
      int g = Math.round((a >> 8 & 0xFF) * (1.0F - t) + (b >> 8 & 0xFF) * t);
      int bl = Math.round((a & 0xFF) * (1.0F - t) + (b & 0xFF) * t);
      return r << 16 | g << 8 | bl;
   }

   private record Job(float distance, boolean through, Consumer<VertexConsumer> color, List<XRayFx.Limb> boxes) {
   }

   private static final class Limb {
      final Matrix4f m;
      final Matrix3f n;
      final float x0;
      final float y0;
      final float z0;
      final float x1;
      final float y1;
      final float z1;
      final String name;
      final boolean head;

      Limb(Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, String name, boolean head) {
         this.m = m;
         this.n = new Matrix3f(m).invert().transpose();
         this.x0 = x0;
         this.y0 = y0;
         this.z0 = z0;
         this.x1 = x1;
         this.y1 = y1;
         this.z1 = z1;
         this.name = name;
         this.head = head;
      }

      Vector3f at(float x, float y, float z) {
         return this.m.transformPosition(x / 16.0F, y / 16.0F, z / 16.0F, new Vector3f());
      }

      Vector3f dir(float x, float y, float z) {
         return this.n.transform(new Vector3f(x, y, z)).normalize();
      }

      float cx() {
         return (this.x0 + this.x1) * 0.5F;
      }

      float cy() {
         return (this.y0 + this.y1) * 0.5F;
      }

      float cz() {
         return (this.z0 + this.z1) * 0.5F;
      }

      float size(int axis) {
         return axis == 0 ? this.x1 - this.x0 : (axis == 1 ? this.y1 - this.y0 : this.z1 - this.z0);
      }

      float volume() {
         return Math.max(0.0F, this.size(0) * this.size(1) * this.size(2));
      }

      float longest() {
         return Math.max(this.size(0), Math.max(this.size(1), this.size(2)));
      }
   }

   private static final class Pen {
      VertexConsumer out;
      float r;
      float g;
      float b;
      float glow;
      int mode;
      float base;
      float rim;
      float paint = 1.0F;

      void vertex(Vector3f p, Vector3f n) {
         float vl = p.length();
         float ndv = vl > 1.0E-6F ? Math.abs(n.dot(p) / vl) : 1.0F;
         float k;
         if (this.mode == 1) {
            k = this.base + this.rim * (float)Math.pow(ndv, 1.6);
         } else if (this.mode == 2) {
            k = 0.3F + 0.32F * ndv;
         } else {
            float f = 1.0F - ndv;
            k = this.base + this.rim * f * f;
         }

         k *= this.glow * this.paint;
         this.out.vertex(p.x, p.y, p.z).color(c(this.r * k), c(this.g * k), c(this.b * k), 1);
      }

      private static int c(float v) {
         return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
      }
   }
}
