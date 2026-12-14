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
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.entity.model.PlayerCapeModel;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.model.ModelPart.Cuboid;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.mixin.GoobaaModelPartAccessor;
import ru.avdeeeeeva.screen.Menu;
import ru.avdeeeeeva.utils.render.BlockGlassScene;

@Environment(EnvType.CLIENT)
public final class GlassFx {
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/entity_glass"))
         .withVertexShader(Identifier.of("client", "core/entity_glass"))
         .withFragmentShader(Identifier.of("client", "core/entity_glass"))
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer FILL = RenderLayer.of(
      "client_entity_glass",
      RenderSetup.builder(FILL_PIPELINE).texture("Sampler0", BlockGlassScene.ID).expectedBufferSize(65536).translucent().build()
   );
   private static final RenderLayer FILL_THROUGH = RenderLayer.of(
      "client_entity_glass_through",
      RenderSetup.builder(
            RenderPipelines.register(
               RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
                  .withLocation(Identifier.of("client", "pipeline/entity_glass_through"))
                  .withVertexShader(Identifier.of("client", "core/entity_glass"))
                  .withFragmentShader(Identifier.of("client", "core/entity_glass"))
                  .withSampler("Sampler0")
                  .withBlend(BlendFunction.TRANSLUCENT)
                  .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                  .withDepthWrite(false)
                  .withCull(false)
                  .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, DrawMode.QUADS)
                  .build()
            )
         )
         .texture("Sampler0", BlockGlassScene.ID)
         .expectedBufferSize(65536)
         .translucent()
         .build()
   );
   private static final RenderPipeline FILL_HAND_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/entity_glass_hand"))
         .withVertexShader(Identifier.of("client", "core/entity_glass"))
         .withFragmentShader(Identifier.of("client", "core/entity_glass"))
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(true)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer FILL_HAND = RenderLayer.of(
      "client_entity_glass_hand",
      RenderSetup.builder(FILL_HAND_PIPELINE).texture("Sampler0", BlockGlassScene.ID).expectedBufferSize(65536).translucent().build()
   );
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_PROJECTION_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/glass_glow"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   static final RenderLayer GLOW = RenderLayer.of(
      "client_glass_glow", RenderSetup.builder(GLOW_PIPELINE).expectedBufferSize(65536).translucent().build()
   );
   private static final RenderLayer GLOW_THROUGH = RenderLayer.of(
      "client_glass_glow_through",
      RenderSetup.builder(
            RenderPipelines.register(
               RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_PROJECTION_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
                  .withLocation(Identifier.of("client", "pipeline/glass_glow_through"))
                  .withVertexShader("core/position_color")
                  .withFragmentShader("core/position_color")
                  .withBlend(BlendFunction.LIGHTNING)
                  .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                  .withDepthWrite(false)
                  .withCull(false)
                  .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
                  .build()
            )
         )
         .expectedBufferSize(65536)
         .build()
   );
   private static final RenderLayer DEPTH = RenderLayer.of(
      "client_glass_depth",
      RenderSetup.builder(
            RenderPipelines.register(
               RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
                  .withLocation(Identifier.of("client", "pipeline/glass_depth"))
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
   private static Glass current;
   private static int depth;
   private static boolean bodyDone;
   private static boolean hand;
   private static final List<GlassFx.Job> JOBS = new ArrayList<>();
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(262144);
   private static boolean worldPass;
   private static int owner;
   public static Runnable testAtFlush;
   private static final int[][] FACES = new int[][]{{0, 2, 6, 4}, {1, 5, 7, 3}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 6, 7, 5}};
   private static final float WALL = 0.04F;
   private static final int[][] EDGES = new int[][]{{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

   private GlassFx() {
   }

   public static void begin(LivingEntityRenderState state) {
      depth++;
      if (depth <= 1) {
         owner++;
         current = null;
         bodyDone = false;
         Glass g = Glass.get();
         if (g != null && g.isEnabled() && !state.invisible && !Menu.isGuiPreview(state)) {
            MinecraftClient mc = MinecraftClient.getInstance();
            boolean player = state.entityType == EntityType.PLAYER;
            boolean mine = player && state instanceof PlayerEntityRenderState p && mc.player != null && p.id == mc.player.getId();
            boolean on = mine ? g.self.getValue() : (player ? g.players.getValue() : g.mobs.getValue());
            if (on) {
               current = g;
            }
         }
      }
   }

   public static void beginHand() {
      depth++;
      if (depth <= 1) {
         current = null;
         bodyDone = false;
         Glass g = Glass.get();
         if (g != null && g.isEnabled() && g.hand.getValue()) {
            current = g;
            hand = true;
         }
      }
   }

   public static void endHand() {
      hand = false;
      end();
   }

   public static void end() {
      depth = Math.max(0, depth - 1);
      if (depth == 0) {
         current = null;
      }
   }

   public static boolean takeModel(Model model, Object state, MatrixStack matrices, RenderCommandQueue queue) {
      Glass g = current;
      if (g == null) {
         return false;
      } else {
         boolean cape = model instanceof PlayerCapeModel;
         boolean body = !bodyDone || cape;
         if (!cape) {
            bodyDone = true;
         }

         if (!body && !g.armor.getValue()) {
            return false;
         } else {
            try {
               model.setAngles(state);
            } catch (Throwable var8) {
               return false;
            }

            submit(g, model.getRootPart(), matrices, queue, body && !g.layers.getValue(), !body);
            return true;
         }
      }
   }

   public static boolean takePart(ModelPart part, MatrixStack matrices, RenderCommandQueue queue) {
      Glass g = current;
      if (g == null) {
         return false;
      } else if (hand) {
         submit(g, part, matrices, queue, !g.layers.getValue(), false);
         return true;
      } else {
         boolean body = !bodyDone;
         bodyDone = true;
         if (!body && !g.armor.getValue()) {
            return false;
         } else {
            submit(g, part, matrices, queue, false, !body);
            return true;
         }
      }
   }

   private static void walk(ModelPart part, String name, MatrixStack ms, List<float[]> out, boolean skipOuter) {
      if (part.visible && (!skipOuter || !OUTER.contains(name))) {
         ms.push();
         part.applyTransform(ms);
         GoobaaModelPartAccessor acc = (GoobaaModelPartAccessor)(Object)part;
         if (!part.hidden) {
            Matrix4f m = ms.peek().getPositionMatrix();

            for (Cuboid c : acc.goobaa$cuboids()) {
               float[] box = new float[24];
               Vector3f v = new Vector3f();

               for (int i = 0; i < 8; i++) {
                  v.set(
                     ((i & 1) == 0 ? c.minX : c.maxX) / 16.0F,
                     ((i & 2) == 0 ? c.minY : c.maxY) / 16.0F,
                     ((i & 4) == 0 ? c.minZ : c.maxZ) / 16.0F
                  );
                  m.transformPosition(v);
                  box[i * 3] = v.x;
                  box[i * 3 + 1] = v.y;
                  box[i * 3 + 2] = v.z;
               }

               out.add(box);
            }
         }

         for (Entry<String, ModelPart> e : acc.goobaa$children().entrySet()) {
            walk(e.getValue(), e.getKey(), ms, out, skipOuter);
         }

         ms.pop();
      }
   }

   private static void submit(Glass g, ModelPart root, MatrixStack matrices, RenderCommandQueue queue, boolean skipOuter, boolean armor) {
      List<float[]> boxes = new ArrayList<>();
      MatrixStack ms = new MatrixStack();
      ms.peek().getPositionMatrix().set(matrices.peek().getPositionMatrix());
      ms.peek().getNormalMatrix().set(matrices.peek().getNormalMatrix());
      walk(root, "root", ms, boxes, skipOuter);
      if (!boxes.isEmpty()) {
         GlassFx.Look look = new GlassFx.Look(g, boxes, armor);
         if (worldPass && !hand) {
            float sx = 0.0F;
            float sy = 0.0F;
            float sz = 0.0F;

            for (float[] b : boxes) {
               for (int i = 0; i < 8; i++) {
                  sx += b[i * 3];
                  sy += b[i * 3 + 1];
                  sz += b[i * 3 + 2];
               }
            }

            float n = boxes.size() * 8.0F;
            JOBS.add(new GlassFx.Job((float)Math.sqrt(sx * sx + sy * sy + sz * sz) / n, owner, boxes, look, g.throughWalls.getValue()));
         } else {
            BlockGlassScene.update(false);
            queue.submitCustom(new MatrixStack(), hand ? FILL_HAND : FILL, (entry, vc) -> {
               BlockGlassScene.update(true);
               drawFaces(vc, boxes, look);
            });
            if (!hand) {
               queue.submitCustom(new MatrixStack(), GLOW, (entry, vc) -> drawEdges(vc, boxes, look));
            }
         }
      }
   }

   public static void worldPass(boolean on) {
      if (on) {
         JOBS.clear();
      }

      worldPass = on;
   }

   public static void flush() {
      if (!JOBS.isEmpty()) {
         if (testAtFlush != null) {
            Runnable r = testAtFlush;
            testAtFlush = null;
            r.run();
         }

         try {
            Map<Integer, Float> far = new HashMap<>();

            for (GlassFx.Job j : JOBS) {
               far.merge(j.owner, j.distance, Math::max);
            }

            JOBS.sort((a, bx) -> a.owner != bx.owner ? Float.compare(far.get(bx.owner), far.get(a.owner)) : Boolean.compare(a.look.armor, bx.look.armor));
            Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);

            for (GlassFx.Job job : JOBS) {
               BlockGlassScene.update(true);
               drawFaces(imm.getBuffer(job.through ? FILL_THROUGH : FILL), job.boxes, job.look);
               imm.draw();
               drawEdges(imm.getBuffer(job.through ? GLOW_THROUGH : GLOW), job.boxes, job.look);
               imm.draw();
            }

            VertexConsumer vc = imm.getBuffer(DEPTH);

            for (GlassFx.Job job : JOBS) {
               for (float[] b : job.boxes) {
                  for (int[] f : FACES) {
                     for (int i : f) {
                        vc.vertex(b[i * 3], b[i * 3 + 1], b[i * 3 + 2]).color(0, 0, 0, 0);
                     }
                  }
               }
            }

            imm.draw();
         } finally {
            JOBS.clear();
         }
      }
   }

   private static void drawFaces(VertexConsumer vc, List<float[]> boxes, GlassFx.Look look) {
      for (float[] b : boxes) {
         if (look.armor) {
            float[] in = inset(b, 0.04F);
            if (in != null) {
               faces(vc, in, look, 2);
            }

            faces(vc, b, look, 1);
         } else {
            faces(vc, b, look, 0);
         }
      }
   }

   private static float[] inset(float[] b, float t) {
      float[] len = new float[3];
      int[] axisCorner = new int[]{1, 2, 4};

      for (int a = 0; a < 3; a++) {
         float dx = b[axisCorner[a] * 3] - b[0];
         float dy = b[axisCorner[a] * 3 + 1] - b[1];
         float dz = b[axisCorner[a] * 3 + 2] - b[2];
         len[a] = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (len[a] < t * 3.0F) {
            return null;
         }
      }

      float[] out = new float[24];

      for (int i = 0; i < 8; i++) {
         for (int k = 0; k < 3; k++) {
            float v = b[i * 3 + k];

            for (int ax = 0; ax < 3; ax++) {
               float axis = (b[axisCorner[ax] * 3 + k] - b[k]) / len[ax];
               v += ((i & axisCorner[ax]) == 0 ? t : -t) * axis;
            }

            out[i * 3 + k] = v;
         }
      }

      return out;
   }

   private static void faces(VertexConsumer vc, float[] b, GlassFx.Look look, int kind) {
      float[] a = new float[3];
      float[] u = new float[3];
      float[] w = new float[3];
      int frost = Math.max(0, Math.min(7, Math.round(look.frost * 7.0F)));
      int edge = Math.max(0, Math.min(7, Math.round(look.edge * 3.5F)));
      float bx = 0.0F;
      float by = 0.0F;
      float bz = 0.0F;

      for (int i = 0; i < 8; i++) {
         bx += b[i * 3] / 8.0F;
         by += b[i * 3 + 1] / 8.0F;
         bz += b[i * 3 + 2] / 8.0F;
      }

      for (int[] f : FACES) {
         for (int k = 0; k < 3; k++) {
            a[k] = b[f[0] * 3 + k];
            u[k] = b[f[1] * 3 + k] - a[k];
            w[k] = b[f[3] * 3 + k] - a[k];
         }

         float lu = len(u);
         float lw = len(w);
         if (!(lu < 1.0E-4F) && !(lw < 1.0E-4F)) {
            float mx = a[0] + (u[0] + w[0]) / 2.0F;
            float my = a[1] + (u[1] + w[1]) / 2.0F;
            float mz = a[2] + (u[2] + w[2]) / 2.0F;
            float nx = u[1] * w[2] - u[2] * w[1];
            float ny = u[2] * w[0] - u[0] * w[2];
            float nz = u[0] * w[1] - u[1] * w[0];
            if (nx * (mx - bx) + ny * (my - by) + nz * (mz - bz) < 0.0F) {
               nx = -nx;
               ny = -ny;
               nz = -nz;
            }

            float nl = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx /= nl;
            ny /= nl;
            nz /= nl;
            boolean towards = nx * mx + ny * my + nz * mz < 0.0F;
            if (towards != (kind == 2)) {
               if (kind == 2) {
                  nx = -nx;
                  ny = -ny;
                  nz = -nz;
               }

               int size = Math.min(4095, Math.round(lu * 1000.0F))
                  | frost << 12
                  | (kind & 1) << 15
                  | (Math.min(4095, Math.round(lw * 1000.0F)) | edge << 12 | (kind >> 1 & 1) << 15) << 16;
               int nu = Math.max(1, Math.min(8, (int)Math.ceil(lu * 9.0F)));
               int nv = Math.max(1, Math.min(8, (int)Math.ceil(lw * 9.0F)));

               for (int i = 0; i < nu; i++) {
                  for (int j = 0; j < nv; j++) {
                     faceVertex(vc, a, u, w, lu, lw, (float)i / nu, (float)j / nv, size, nx, ny, nz, look);
                     faceVertex(vc, a, u, w, lu, lw, (float)(i + 1) / nu, (float)j / nv, size, nx, ny, nz, look);
                     faceVertex(vc, a, u, w, lu, lw, (float)(i + 1) / nu, (float)(j + 1) / nv, size, nx, ny, nz, look);
                     faceVertex(vc, a, u, w, lu, lw, (float)i / nu, (float)(j + 1) / nv, size, nx, ny, nz, look);
                  }
               }
            }
         }
      }
   }

   private static void faceVertex(
      VertexConsumer vc, float[] a, float[] u, float[] w, float lu, float lw, float s, float t, int size, float nx, float ny, float nz, GlassFx.Look look
   ) {
      float x = a[0] + u[0] * s + w[0] * t;
      float y = a[1] + u[1] * s + w[1] * t;
      float z = a[2] + u[2] * s + w[2] * t;
      int sweep = Math.max(0, Math.min(255, Math.round(look.sweep(x, y, z) * 255.0F)));
      int c = look.faceTint;
      vc.vertex(x, y, z)
         .color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, sweep)
         .texture(s * lu, t * lw)
         .light(size)
         .normal(nx, ny, nz);
   }

   private static void drawEdges(VertexConsumer vc, List<float[]> boxes, GlassFx.Look look) {
      if (!(look.edge <= 0.0F)) {
         for (float[] b : boxes) {
            boxEdges(vc, b, look, 1.0F, look.outline);
            if (look.armor) {
               float[] in = inset(b, 0.04F);
               if (in != null) {
                  boxEdges(vc, in, look, 0.32F, false);
               }
            }
         }
      }
   }

   private static void boxEdges(VertexConsumer vc, float[] b, GlassFx.Look look, float gain, boolean outline) {
      int halo = look.tint;
      int core = ShockwaveFx.mix(look.tint | 0xFF000000, -1, 0.35F);

      for (int[] e : EDGES) {
         float ax = b[e[0] * 3];
         float ay = b[e[0] * 3 + 1];
         float az = b[e[0] * 3 + 2];
         float bx = b[e[1] * 3];
         float by = b[e[1] * 3 + 1];
         float bz = b[e[1] * 3 + 2];
         float dx = bx - ax;
         float dy = by - ay;
         float dz = bz - az;
         if (!(dx * dx + dy * dy + dz * dz < 1.0E-8F)) {
            float mx = (ax + bx) / 2.0F;
            float my = (ay + by) / 2.0F;
            float mz = (az + bz) / 2.0F;
            float px = dy * mz - dz * my;
            float py = dz * mx - dx * mz;
            float pz = dx * my - dy * mx;
            float pl = (float)Math.sqrt(px * px + py * py + pz * pz);
            if (!(pl < 1.0E-7F)) {
               px /= pl;
               py /= pl;
               pz /= pl;
               float s0 = look.sweep(ax, ay, az);
               float s1 = look.sweep(bx, by, bz);
               float a0 = Math.min(1.0F, look.edge * (0.7F + 0.5F * s0)) * gain;
               float a1 = Math.min(1.0F, look.edge * (0.7F + 0.5F * s1)) * gain;
               float cw = outline ? 0.005F : 0.0035F;
               float hw = outline ? 0.03F : (gain < 1.0F ? 0.012F : 0.024F);
               float ca = outline ? 0.8F : 0.55F;
               float ha = outline ? 0.16F : 0.12F;
               int coreCol = outline ? ShockwaveFx.mix(halo | 0xFF000000, -1, 0.45F) : core;
               strip(vc, ax, ay, az, bx, by, bz, px, py, pz, 0.0F, cw, coreCol, a0 * ca, a1 * ca, a0 * ca, a1 * ca);
               strip(vc, ax, ay, az, bx, by, bz, px, py, pz, 0.0F, -cw, coreCol, a0 * ca, a1 * ca, a0 * ca, a1 * ca);
               strip(vc, ax, ay, az, bx, by, bz, px, py, pz, cw, hw, halo, a0 * ha, a1 * ha, 0.0F, 0.0F);
               strip(vc, ax, ay, az, bx, by, bz, px, py, pz, -cw, -hw, halo, a0 * ha, a1 * ha, 0.0F, 0.0F);
            }
         }
      }
   }

   private static void strip(
      VertexConsumer vc,
      float ax,
      float ay,
      float az,
      float bx,
      float by,
      float bz,
      float px,
      float py,
      float pz,
      float o0,
      float o1,
      int col,
      float aStart,
      float aEnd,
      float cStart,
      float cEnd
   ) {
      v(vc, ax + px * o0, ay + py * o0, az + pz * o0, col, aStart);
      v(vc, bx + px * o0, by + py * o0, bz + pz * o0, col, aEnd);
      v(vc, bx + px * o1, by + py * o1, bz + pz * o1, col, cEnd);
      v(vc, ax + px * o1, ay + py * o1, az + pz * o1, col, cStart);
   }

   private static float len(float[] a) {
      return (float)Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
   }

   private static void v(VertexConsumer vc, float x, float y, float z, int c, float a) {
      int al = Math.max(0, Math.min(255, (int)(a * 255.0F)));
      vc.vertex(x, y, z).color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, al);
   }

   private record Job(float distance, int owner, List<float[]> boxes, GlassFx.Look look, boolean through) {
   }

   private static final class Look {
      final int tint;
      final int faceTint;
      final float frost;
      final float edge;
      final boolean armor;
      final boolean outline;
      final boolean sweep;
      final float sweepAt;
      final float cx;
      final float cy;
      final float cz;
      final float rx;
      final float rz;
      final float height;

      Look(Glass g, List<float[]> boxes, boolean armor) {
         this.tint = g.tintColor();
         this.faceTint = ShockwaveFx.mix(-1, this.tint | 0xFF000000, 0.12F + 0.88F * g.tintStrength.getValue()) & 16777215;
         this.armor = armor;
         this.outline = armor && g.armorOutline.getValue();
         this.frost = g.clarity.getValue();
         this.edge = g.edges.getValue();
         this.sweep = g.sheen.getValue();
         float minY = Float.MAX_VALUE;
         float maxY = -Float.MAX_VALUE;
         float sx = 0.0F;
         float sz = 0.0F;
         int n = 0;

         for (float[] b : boxes) {
            for (int i = 0; i < 8; i++) {
               sx += b[i * 3];
               sz += b[i * 3 + 2];
               minY = Math.min(minY, b[i * 3 + 1]);
               maxY = Math.max(maxY, b[i * 3 + 1]);
               n++;
            }
         }

         this.cx = sx / n;
         this.cz = sz / n;
         this.cy = (minY + maxY) / 2.0F;
         this.height = Math.max(0.5F, maxY - minY);
         float len = (float)Math.sqrt(this.cx * this.cx + this.cz * this.cz);
         this.rx = len < 1.0E-4F ? 1.0F : -this.cz / len;
         this.rz = len < 1.0E-4F ? 0.0F : this.cx / len;
         float speed = g.sheenSpeed.getValue();
         float cycle = 3200.0F / speed;
         float t = (float)(Glass.now() % (long)cycle) / (900.0F / speed);
         this.sweepAt = t <= 1.0F ? -1.3F + 2.6F * t : 99.0F;
      }

      float sweep(float x, float y, float z) {
         if (this.sweep && !(this.sweepAt > 50.0F)) {
            float s = (y - this.cy) / this.height * 1.6F + ((x - this.cx) * this.rx + (z - this.cz) * this.rz) * 1.1F;
            float d = (s - this.sweepAt) / 0.16F;
            return (float)Math.exp(-d * d);
         } else {
            return 0.0F;
         }
      }
   }
}
