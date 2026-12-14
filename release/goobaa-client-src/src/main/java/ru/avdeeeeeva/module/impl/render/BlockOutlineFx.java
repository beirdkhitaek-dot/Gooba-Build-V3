package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.mixin.GoobaaMiningAccessor;
import ru.avdeeeeeva.module.impl.misc.CustomFOV;
import ru.avdeeeeeva.utils.render.BlockGlassLayer;
import ru.avdeeeeeva.utils.render.BlockGlassScene;

@Environment(EnvType.CLIENT)
public final class BlockOutlineFx {
   private static final RenderLayer BLEND = layer(
      "client_outline_blend", pipeline("outline_blend", BlendFunction.TRANSLUCENT, DepthTestFunction.LEQUAL_DEPTH_TEST)
   );
   private static final RenderLayer ADD = layer("client_outline_add", pipeline("outline_add", BlendFunction.LIGHTNING, DepthTestFunction.LEQUAL_DEPTH_TEST));
   private static final RenderLayer BLEND_HIDDEN = layer(
      "client_outline_blend_hidden", pipeline("outline_blend_hidden", BlendFunction.TRANSLUCENT, DepthTestFunction.GREATER_DEPTH_TEST)
   );
   private static final RenderLayer ADD_HIDDEN = layer(
      "client_outline_add_hidden", pipeline("outline_add_hidden", BlendFunction.LIGHTNING, DepthTestFunction.GREATER_DEPTH_TEST)
   );
   private static final RenderLayer BLEND_XRAY = layer(
      "client_outline_blend_xray", pipeline("outline_blend_xray", BlendFunction.TRANSLUCENT, DepthTestFunction.NO_DEPTH_TEST)
   );
   private static final RenderLayer ADD_XRAY = layer(
      "client_outline_add_xray", pipeline("outline_add_xray", BlendFunction.LIGHTNING, DepthTestFunction.NO_DEPTH_TEST)
   );
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(131072);
   private static final double[] CUR = new double[6];
   private static boolean hasTarget;
   private static BlockPos lastPos;
   private static VoxelShape lastShape;
   private static Box lastTargetBox;
   private static float fade;
   private static float mining;
   private static long lastFrame;
   private static boolean[] covered;
   private static final int[][] FACES = new int[][]{{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};

   private BlockOutlineFx() {
   }

   private static RenderPipeline pipeline(String name, BlendFunction blend, DepthTestFunction depth) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
            .withLocation(Identifier.of("client", "pipeline/" + name))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBlend(blend)
            .withDepthTestFunction(depth)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .build()
      );
   }

   private static RenderLayer layer(String name, RenderPipeline pipeline) {
      return RenderLayer.of(name, RenderSetup.builder(pipeline).expectedBufferSize(32768).build());
   }

   public static void reset() {
      hasTarget = false;
      lastPos = null;
      lastShape = null;
      lastTargetBox = null;
      fade = 0.0F;
      mining = 0.0F;
      lastFrame = 0L;
   }

   private static float smoothstep(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return t * t * (3.0F - 2.0F * t);
   }

   public static void render(Immediate worldImmediate, MatrixStack matrices, WorldRenderState state, BlockOutlines m) {
      long now = System.nanoTime();
      float dt = lastFrame == 0L ? 0.0F : (float)(now - lastFrame) / 1.0E9F;
      lastFrame = now;
      dt = Math.max(0.0F, Math.min(0.1F, dt));
      OutlineRenderState outline = state.outlineRenderState;
      Box target;
      if (outline != null) {
         BlockPos pos = outline.pos();
         VoxelShape shape = outline.shape();
         Box b = shape.isEmpty() ? new Box(0.0, 0.0, 0.0, 1.0, 1.0, 1.0) : shape.getBoundingBox();
         target = b.offset(pos);
         if (!hasTarget) {
            set(CUR, target);
            fade = m.fadeIn.getValue() ? 0.0F : 1.0F;
            mining = 0.0F;
         } else if (lastPos != null && !lastPos.equals(pos)) {
            if (m.fadeIn.getValue() && m.fadeOnChange.getValue()) {
               fade = Math.min(fade, 0.45F);
            }

            mining = 0.0F;
         }

         hasTarget = true;
         lastPos = pos.toImmutable();
         lastShape = shape;
         lastTargetBox = target;
         fade = m.fadeIn.getValue() ? Math.min(1.0F, fade + dt * 5.0F) : 1.0F;
      } else {
         if (!hasTarget || !m.fadeIn.getValue() || lastTargetBox == null) {
            hasTarget = false;
            return;
         }

         fade -= dt * 7.0F;
         if (fade <= 0.0F) {
            hasTarget = false;
            return;
         }

         target = lastTargetBox;
      }

      if (m.smoothTransitions.getValue()) {
         double k = 1.0 - Math.exp(-m.transitionSpeed.getValue() * dt);
         double dx = target.minX - CUR[0];
         double dy = target.minY - CUR[1];
         double dz = target.minZ - CUR[2];
         if (dx * dx + dy * dy + dz * dz > 1600.0) {
            set(CUR, target);
         } else {
            double[] t = new double[]{target.minX, target.minY, target.minZ, target.maxX, target.maxY, target.maxZ};

            for (int a = 0; a < 3; a++) {
               double c0 = (CUR[a] + CUR[a + 3]) * 0.5;
               double s0 = CUR[a + 3] - CUR[a];
               double c1 = (t[a] + t[a + 3]) * 0.5;
               double s1 = t[a + 3] - t[a];
               double c = c0 + (c1 - c0) * k;
               double s = s0 + (s1 - s0) * k;
               CUR[a] = c - s * 0.5;
               CUR[a + 3] = c + s * 0.5;
            }
         }
      } else {
         set(CUR, target);
      }

      float want = 0.0F;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (outline != null && mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
         GoobaaMiningAccessor acc = (GoobaaMiningAccessor)mc.interactionManager;
         if (outline.pos().equals(acc.goobaa$breakingPos())) {
            want = Math.max(0.0F, Math.min(1.0F, acc.goobaa$breakingProgress()));
         }
      }

      if (BlockFx.testMining >= 0.0F) {
         want = BlockFx.testMining;
      }

      if (!(BlockFx.testMining >= 0.0F) && !(want < mining - 0.25F)) {
         mining = mining + (want - mining) * (1.0F - (float)Math.exp(-(want > mining ? 16.0F : 10.0F) * dt));
      } else {
         mining = want;
      }

      if (m.breakProgress.is("Off")) {
         mining = 0.0F;
      }

      float alpha = m.opacity.getValue() * smoothstep(fade) * m.pulseFactor();
      if (!(alpha <= 0.003F)) {
         Vec3d cam = state.cameraRenderState != null && state.cameraRenderState.pos != null ? state.cameraRenderState.pos : Vec3d.ZERO;
         draw(worldImmediate, matrices.peek(), cam, m, alpha, mining);
      }
   }

   private static void set(double[] cur, Box b) {
      cur[0] = b.minX;
      cur[1] = b.minY;
      cur[2] = b.minZ;
      cur[3] = b.maxX;
      cur[4] = b.maxY;
      cur[5] = b.maxZ;
   }

   private static void draw(Immediate worldImmediate, Entry entry, Vec3d cam, BlockOutlines m, float alpha, float mine) {
      double x0 = CUR[0];
      double y0 = CUR[1];
      double z0 = CUR[2];
      double x1 = CUR[3];
      double y1 = CUR[4];
      double z1 = CUR[5];
      int[] colors = new int[8];

      for (int i = 0; i < 8; i++) {
         double px = (i & 1) != 0 ? x1 : x0;
         double py = (i & 2) != 0 ? y1 : y0;
         double pz = (i & 4) != 0 ? z1 : z0;
         colors[i] = m.colorAt(px + py + pz);
      }

      float glow = m.glow.getValue() * (0.75F + 0.25F * m.pulseFactor());
      boolean fill = m.breakProgress.is("Fill");
      boolean grow = m.breakProgress.is("Grow");
      if (!m.style.is("Glass")) {
         if (m.style.is("3D")) {
            double g = 0.002;
            float fx0 = (float)(x0 - 0.002 - cam.x);
            float fy0 = (float)(y0 - 0.002 - cam.y);
            float fz0 = (float)(z0 - 0.002 - cam.z);
            float fx1 = (float)(x1 + 0.002 - cam.x);
            float fy1 = (float)(y1 + 0.002 - cam.y);
            float fz1 = (float)(z1 + 0.002 - cam.z);
            if (m.seeThrough.getValue()) {
               BlockFx.outline3d(
                  entry, fx0, fy0, fz0, fx1, fy1, fz1, colors, m.thickness.getValue(), alpha * m.hiddenOpacity.getValue(), glow * 0.6F, 0.0F, true
               );
            }

            BlockFx.outline3d(entry, fx0, fy0, fz0, fx1, fy1, fz1, colors, m.thickness.getValue(), alpha, glow, fill ? mine : 0.0F, false);
            if (grow && mine > 0.0F) {
               progress(entry, cam, m, colors, alpha, mine, true, m.seeThrough.getValue());
            }
         } else {
            Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
            if (m.seeThrough.getValue()) {
               lineStyles(imm, BLEND_HIDDEN, ADD_HIDDEN, entry, cam, m, colors, alpha * m.hiddenOpacity.getValue(), glow * 0.6F);
            }

            lineStyles(imm, BLEND, ADD, entry, cam, m, colors, alpha, glow);
            if (mine > 0.0F) {
               progress(entry, cam, m, colors, alpha, mine, grow, m.seeThrough.getValue());
            }
         }
      } else {
         double gx = 0.0025;
         int a = Math.round(alpha * 255.0F) << 24;
         int[] argb = new int[8];

         for (int i = 0; i < 8; i++) {
            argb[i] = colors[i] | a;
         }

         boolean blur = m.surface.is("Blur");
         BlockGlassScene.update(blur);
         VertexConsumer glass = worldImmediate.getBuffer(BlockGlassLayer.LAYER);
         BlockGlassLayer.box(
            glass,
            entry,
            (float)(x0 - 0.0025 - cam.x),
            (float)(y0 - 0.0025 - cam.y),
            (float)(z0 - 0.0025 - cam.z),
            (float)(x1 + 0.0025 - cam.x),
            (float)(y1 + 0.0025 - cam.y),
            (float)(z1 + 0.0025 - cam.z),
            argb,
            m.mirror.getValue(),
            m.glow.getValue(),
            m.thickness.getValue(),
            m.animation.getValue() ? m.animationSpeed.getValue() : 0.0F,
            blur
         );
         worldImmediate.draw(BlockGlassLayer.LAYER);
         if (mine > 0.0F) {
            progress(entry, cam, m, colors, alpha, mine, grow, false);
         }
      }
   }

   private static float pixelAngle() {
      MinecraftClient mc = MinecraftClient.getInstance();
      float fov = mc.options != null ? ((Integer)mc.options.getFov().getValue()).floatValue() : 70.0F;
      CustomFOV custom = CustomFOV.get();
      if (custom != null && custom.isEnabled()) {
         fov = custom.fov.getValue();
      }

      int h = mc.getWindow() != null ? Math.max(1, mc.getWindow().getFramebufferHeight()) : 1080;
      return (float)(2.0 * Math.tan(Math.toRadians(fov) * 0.5) / h);
   }

   private static void lineStyles(
      Immediate imm, RenderLayer blendLayer, RenderLayer addLayer, Entry entry, Vec3d cam, BlockOutlines m, int[] colors, float alpha, float glow
   ) {
      Matrix4f mat = entry.getPositionMatrix();
      Vector3f eye = new Matrix4f(mat).invert().transformPosition(new Vector3f());
      double g = 0.002;
      Vector3f[] c = corners(
         (float)(CUR[0] - 0.002 - cam.x),
         (float)(CUR[1] - 0.002 - cam.y),
         (float)(CUR[2] - 0.002 - cam.z),
         (float)(CUR[3] + 0.002 - cam.x),
         (float)(CUR[4] + 0.002 - cam.y),
         (float)(CUR[5] + 0.002 - cam.z)
      );
      BlockOutlineFx.Lines l = new BlockOutlineFx.Lines(mat, eye, pixelAngle());
      float px = 0.6F + m.thickness.getValue() * 0.75F;
      boolean glowStyle = m.style.is("Glow");
      boolean corners = m.style.is("Corners");
      boolean filled = m.style.is("Filled");
      if (corners) {
         px *= 1.5F;
      }

      float faceAlpha = alpha * m.fillOpacity.getValue() * (filled ? 1.0F : 0.35F);
      if (faceAlpha > 0.002F && !corners) {
         VertexConsumer f = imm.getBuffer(blendLayer);
         if (exact(m)) {
            lastShape.forEachBox(
               (ax, ay, az, bx, by, bz) -> faces(
                  f, mat, eye, corners(mapX(c, ax), mapY(c, ay), mapZ(c, az), mapX(c, bx), mapY(c, by), mapZ(c, bz)), colors, faceAlpha
               )
            );
         } else {
            faces(f, mat, eye, c, colors, faceAlpha);
         }

         imm.draw(blendLayer);
      }

      float haloPx = glowStyle ? 10.0F + 22.0F * glow + m.thickness.getValue() * 2.0F : 4.0F + 6.0F * glow;
      float haloA = alpha * glow * (glowStyle ? 1.0F : 0.28F);
      if (haloA > 0.003F) {
         VertexConsumer a = imm.getBuffer(addLayer);
         covered = coveredFaces();
         edges(l, a, c, colors, haloA, haloPx, m, true);
         covered = null;
         imm.draw(addLayer);
      }

      VertexConsumer b = imm.getBuffer(blendLayer);
      if (glowStyle) {
         edges(l, b, c, colors, alpha, px + 1.0F, m, false);
         int[] hot = new int[8];

         for (int i = 0; i < 8; i++) {
            hot[i] = mix(colors[i], 16777215, 0.65F);
         }

         edges(l, b, c, hot, alpha, Math.max(0.8F, px * 0.45F), m, false);
      } else {
         edges(l, b, c, colors, alpha, px, m, false);
      }

      imm.draw(blendLayer);
   }

   private static void edges(BlockOutlineFx.Lines l, VertexConsumer out, Vector3f[] c, int[] colors, float alpha, float px, BlockOutlines m, boolean halo) {
      if (m.style.is("Corners")) {
         float len = m.cornerLength.getValue();

         for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
               Vector3f a = c[i];
               Vector3f far = c[i ^ bit];
               Vector3f b = new Vector3f(far).sub(a).mul(len).add(a);
               int cb = mix(colors[i], colors[i ^ bit], len);
               if (!halo || !buried(i, bit)) {
                  l.segment(out, a, b, colors[i], cb, alpha, px, halo, true, false);
               }
            }
         }
      } else if (exact(m)) {
         BlockPos p = lastPos;
         lastShape.forEachEdge((axx, ay, az, bxx, by, bz) -> {
            Vector3f ax = new Vector3f(mapX(c, axx), mapY(c, ay), mapZ(c, az));
            Vector3f bx = new Vector3f(mapX(c, bxx), mapY(c, by), mapZ(c, bz));
            int ca = m.colorAt(p.getX() + axx + p.getY() + ay + p.getZ() + az);
            int cbx = m.colorAt(p.getX() + bxx + p.getY() + by + p.getZ() + bz);
            l.segment(out, ax, bx, ca, cbx, alpha, px, halo, true, true);
         });
      } else {
         for (int i = 0; i < 8; i++) {
            for (int bitx = 1; bitx <= 4; bitx <<= 1) {
               if ((i & bitx) == 0 && (!halo || !buried(i, bitx))) {
                  l.segment(out, c[i], c[i | bitx], colors[i], colors[i | bitx], alpha, px, halo, true, true);
               }
            }
         }
      }
   }

   private static boolean[] coveredFaces() {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null && lastPos != null) {
         boolean[] out = new boolean[6];

         for (int axis = 0; axis < 3; axis++) {
            for (int s = 0; s < 2; s++) {
               int d = s == 0 ? -1 : 1;
               BlockPos n = lastPos.add(axis == 0 ? d : 0, axis == 1 ? d : 0, axis == 2 ? d : 0);

               try {
                  out[axis * 2 + s] = mc.world.getBlockState(n).isOpaqueFullCube();
               } catch (Throwable var7) {
                  out[axis * 2 + s] = false;
               }
            }
         }

         return out;
      } else {
         return null;
      }
   }

   private static boolean buried(int i, int bit) {
      if (covered == null) {
         return false;
      } else {
         for (int other = 1; other <= 4; other <<= 1) {
            if (other != bit) {
               int axis = other == 1 ? 0 : (other == 2 ? 1 : 2);
               if (!covered[axis * 2 + ((i & other) != 0 ? 1 : 0)]) {
                  return false;
               }
            }
         }

         return true;
      }
   }

   private static boolean buried(int i) {
      if (covered == null) {
         return false;
      } else {
         for (int axis = 0; axis < 3; axis++) {
            if (!covered[axis * 2 + ((i >> axis & 1) != 0 ? 1 : 0)]) {
               return false;
            }
         }

         return true;
      }
   }

   private static boolean exact(BlockOutlines m) {
      return m.exactShape.getValue()
         && lastShape != null
         && lastTargetBox != null
         && lastPos != null
         && !lastShape.isEmpty()
         && lastShape.getBoundingBoxes().size() > 1;
   }

   private static float mapX(Vector3f[] c, double v) {
      Box t = lastTargetBox;
      return c[0].x + (float)((lastPos.getX() + v - t.minX) / Math.max(1.0E-4, t.getLengthX())) * (c[7].x - c[0].x);
   }

   private static float mapY(Vector3f[] c, double v) {
      Box t = lastTargetBox;
      return c[0].y + (float)((lastPos.getY() + v - t.minY) / Math.max(1.0E-4, t.getLengthY())) * (c[7].y - c[0].y);
   }

   private static float mapZ(Vector3f[] c, double v) {
      Box t = lastTargetBox;
      return c[0].z + (float)((lastPos.getZ() + v - t.minZ) / Math.max(1.0E-4, t.getLengthZ())) * (c[7].z - c[0].z);
   }

   private static void faces(VertexConsumer out, Matrix4f mat, Vector3f eye, Vector3f[] c, int[] colors, float alpha) {
      int a = Math.round(Math.min(1.0F, alpha) * 255.0F);

      for (int[] f : FACES) {
         for (int v : f) {
            Vector3f p = pull(c[v], eye, 0.001953125F);
            out.vertex(mat, p.x, p.y, p.z).color(colors[v] >> 16 & 0xFF, colors[v] >> 8 & 0xFF, colors[v] & 0xFF, a);
         }
      }
   }

   private static void progress(Entry entry, Vec3d cam, BlockOutlines m, int[] colors, float alpha, float mine, boolean grow, boolean seeThrough) {
      Matrix4f mat = entry.getPositionMatrix();
      Vector3f eye = new Matrix4f(mat).invert().transformPosition(new Vector3f());
      float x0 = (float)(CUR[0] - cam.x);
      float y0 = (float)(CUR[1] - cam.y);
      float z0 = (float)(CUR[2] - cam.z);
      float x1 = (float)(CUR[3] - cam.x);
      float y1 = (float)(CUR[4] - cam.y);
      float z1 = (float)(CUR[5] - cam.z);
      float e = 1.0F - (1.0F - mine) * (1.0F - mine);
      Vector3f[] c;
      if (grow) {
         float k = 0.5F * (0.08F + 0.92F * e);
         float cx = (x0 + x1) * 0.5F;
         float cy = (y0 + y1) * 0.5F;
         float cz = (z0 + z1) * 0.5F;
         float hx = (x1 - x0) * k;
         float hy = (y1 - y0) * k;
         float hz = (z1 - z0) * k;
         c = corners(cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz);
      } else {
         float out = 0.003F;
         c = corners(x0 - 0.003F, y0 - 0.003F, z0 - 0.003F, x1 + 0.003F, y0 - 0.003F + (y1 - y0 + 0.006F) * mine, z1 + 0.003F);
      }

      int[] col = new int[8];

      for (int i = 0; i < 8; i++) {
         col[i] = mix(colors[i], 16777215, 0.15F + 0.35F * mine);
      }

      Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
      BlockOutlineFx.Lines l = new BlockOutlineFx.Lines(mat, eye, pixelAngle());

      for (int pass = seeThrough && !grow ? 0 : 1; pass < 2; pass++) {
         boolean hidden = pass == 0;
         RenderLayer blend = grow ? BLEND_XRAY : (hidden ? BLEND_HIDDEN : BLEND);
         RenderLayer add = grow ? ADD_XRAY : (hidden ? ADD_HIDDEN : ADD);
         float a = alpha * (hidden ? m.hiddenOpacity.getValue() : 1.0F);
         VertexConsumer f = imm.getBuffer(blend);
         faces(f, mat, eye, c, col, a * (0.16F + 0.22F * mine));
         imm.draw(blend);
         VertexConsumer h = imm.getBuffer(add);

         for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
               if ((i & bit) == 0) {
                  l.segment(h, c[i], c[i | bit], col[i], col[i | bit], a * (0.25F + 0.4F * mine), 4.0F + 5.0F * mine, true, true, true);
               }
            }
         }

         imm.draw(add);
         VertexConsumer b = imm.getBuffer(blend);

         for (int i = 0; i < 8; i++) {
            for (int bitx = 1; bitx <= 4; bitx <<= 1) {
               if ((i & bitx) == 0) {
                  l.segment(b, c[i], c[i | bitx], col[i], col[i | bitx], a * (0.55F + 0.45F * mine), 1.2F + m.thickness.getValue() * 0.4F, false, true, true);
               }
            }
         }

         imm.draw(blend);
      }
   }

   private static Vector3f[] corners(float x0, float y0, float z0, float x1, float y1, float z1) {
      Vector3f[] c = new Vector3f[8];

      for (int i = 0; i < 8; i++) {
         c[i] = new Vector3f((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
      }

      return c;
   }

   private static Vector3f pull(Vector3f p, Vector3f eye, float k) {
      return new Vector3f(p).sub(eye).mul(1.0F - k).add(eye);
   }

   static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
      int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
      int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
      return r << 16 | g << 8 | bl;
   }

   private static final class Lines {
      private final Matrix4f mat;
      private final Vector3f eye;
      private final float pixel;

      Lines(Matrix4f mat, Vector3f eye, float pixel) {
         this.mat = mat;
         this.eye = eye;
         this.pixel = pixel;
      }

      void segment(VertexConsumer out, Vector3f a0, Vector3f b0, int ca, int cb, float alpha, float px, boolean halo, boolean capA, boolean capB) {
         Vector3f dir = new Vector3f(b0).sub(a0);
         float len = dir.length();
         if (!(len < 1.0E-5F)) {
            dir.div(len);
            float da = new Vector3f(a0).sub(this.eye).length();
            float db = new Vector3f(b0).sub(this.eye).length();
            float pa = Math.max(1.0E-4F, da * this.pixel);
            float pb = Math.max(1.0E-4F, db * this.pixel);
            float half = px * 0.5F;
            Vector3f a = new Vector3f(a0);
            Vector3f b = new Vector3f(b0);
            if (!halo) {
               if (capA) {
                  a.fma(-half * pa, dir);
               }

               if (capB) {
                  b.fma(half * pb, dir);
               }
            }

            Vector3f sa = this.side(dir, a);
            Vector3f sb = this.side(dir, b);
            if (sa != null && sb != null) {
               float pullK = halo ? 0.015625F : 0.00625F;
               a = BlockOutlineFx.pull(a, this.eye, pullK);
               b = BlockOutlineFx.pull(b, this.eye, pullK);
               int aa = Math.round(Math.min(1.0F, alpha) * 255.0F);
               if (halo) {
                  float[] at = new float[]{0.0F, 0.18F, 0.45F, 1.0F};
                  float[] w = new float[]{1.0F, 0.55F, 0.18F, 0.0F};

                  for (int s = -1; s <= 1; s += 2) {
                     for (int k = 0; k < 3; k++) {
                        this.quad(
                           out,
                           a,
                           b,
                           sa,
                           sb,
                           s * half * at[k] * pa,
                           s * half * at[k] * pb,
                           s * half * at[k + 1] * pa,
                           s * half * at[k + 1] * pb,
                           ca,
                           cb,
                           Math.round(aa * w[k]),
                           Math.round(aa * w[k + 1])
                        );
                     }
                  }

                  if (capA) {
                     this.haloEnd(out, a, sa, new Vector3f(dir).negate(), half * pa, ca, aa, at, w);
                  }

                  if (capB) {
                     this.haloEnd(out, b, sb, dir, half * pb, cb, aa, at, w);
                  }
               } else {
                  float core = Math.max(0.0F, half - 0.5F);
                  float rim = half + 0.75F;

                  for (int s = -1; s <= 1; s += 2) {
                     this.quad(out, a, b, sa, sb, 0.0F, 0.0F, s * core * pa, s * core * pb, ca, cb, aa, aa);
                     this.quad(out, a, b, sa, sb, s * core * pa, s * core * pb, s * rim * pa, s * rim * pb, ca, cb, aa, 0);
                  }
               }
            }
         }
      }

      private void haloEnd(VertexConsumer buf, Vector3f p, Vector3f s, Vector3f along, float half, int c, int aa, float[] at, float[] w) {
         int r = c >> 16 & 0xFF;
         int g = c >> 8 & 0xFF;
         int bl = c & 0xFF;

         for (int j = 0; j < 3; j++) {
            float l0 = half * at[j];
            float l1 = half * at[j + 1];

            for (int sd = -1; sd <= 1; sd += 2) {
               for (int k = 0; k < 3; k++) {
                  float o0 = sd * half * at[k];
                  float o1 = sd * half * at[k + 1];
                  int a00 = Math.round(aa * w[k] * w[j]);
                  int a10 = Math.round(aa * w[k + 1] * w[j]);
                  int a01 = Math.round(aa * w[k] * w[j + 1]);
                  int a11 = Math.round(aa * w[k + 1] * w[j + 1]);
                  this.vtx(buf, p, s, along, o0, l0, r, g, bl, a00);
                  this.vtx(buf, p, s, along, o0, l1, r, g, bl, a01);
                  this.vtx(buf, p, s, along, o1, l1, r, g, bl, a11);
                  this.vtx(buf, p, s, along, o1, l0, r, g, bl, a10);
               }
            }
         }
      }

      private void vtx(VertexConsumer buf, Vector3f p, Vector3f s, Vector3f along, float o, float l, int r, int g, int bl, int a) {
         buf.vertex(this.mat, p.x + s.x * o + along.x * l, p.y + s.y * o + along.y * l, p.z + s.z * o + along.z * l).color(r, g, bl, a);
      }

      private Vector3f side(Vector3f dir, Vector3f p) {
         Vector3f s = new Vector3f(dir).cross(new Vector3f(p).sub(this.eye));
         return s.lengthSquared() < 1.0E-12F ? null : s.normalize();
      }

      void disc(VertexConsumer out, Vector3f p0, int c, float alpha, float px) {
         Vector3f view = new Vector3f(p0).sub(this.eye);
         float dist = view.length();
         if (!(dist < 1.0E-4F)) {
            view.div(dist);
            Vector3f up = Math.abs(view.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
            Vector3f r1 = new Vector3f(view).cross(up).normalize();
            Vector3f r2 = new Vector3f(r1).cross(view).normalize();
            Vector3f p = BlockOutlineFx.pull(new Vector3f(p0), this.eye, 0.015625F);
            float rad = px * 0.5F * Math.max(1.0E-4F, dist * this.pixel);
            int aa = Math.round(Math.min(1.0F, alpha) * 255.0F * 0.6F);
            float[] at = new float[]{0.0F, 0.18F, 0.45F, 1.0F};
            float[] w = new float[]{1.0F, 0.55F, 0.18F, 0.0F};
            int n = 20;
            int r = c >> 16 & 0xFF;
            int g = c >> 8 & 0xFF;
            int bl = c & 0xFF;

            for (int i = 0; i < n; i++) {
               double a0 = (Math.PI * 2) * i / n;
               double a1 = (Math.PI * 2) * (i + 1) / n;
               float c0 = (float)Math.cos(a0);
               float s0 = (float)Math.sin(a0);
               float c1 = (float)Math.cos(a1);
               float s1 = (float)Math.sin(a1);

               for (int k = 0; k < 3; k++) {
                  float ri = rad * at[k];
                  float ro = rad * at[k + 1];
                  int ai = Math.round(aa * w[k]);
                  int ao = Math.round(aa * w[k + 1]);
                  out.vertex(this.mat, p.x + (r1.x * c0 + r2.x * s0) * ri, p.y + (r1.y * c0 + r2.y * s0) * ri, p.z + (r1.z * c0 + r2.z * s0) * ri)
                     .color(r, g, bl, ai);
                  out.vertex(this.mat, p.x + (r1.x * c0 + r2.x * s0) * ro, p.y + (r1.y * c0 + r2.y * s0) * ro, p.z + (r1.z * c0 + r2.z * s0) * ro)
                     .color(r, g, bl, ao);
                  out.vertex(this.mat, p.x + (r1.x * c1 + r2.x * s1) * ro, p.y + (r1.y * c1 + r2.y * s1) * ro, p.z + (r1.z * c1 + r2.z * s1) * ro)
                     .color(r, g, bl, ao);
                  out.vertex(this.mat, p.x + (r1.x * c1 + r2.x * s1) * ri, p.y + (r1.y * c1 + r2.y * s1) * ri, p.z + (r1.z * c1 + r2.z * s1) * ri)
                     .color(r, g, bl, ai);
               }
            }
         }
      }

      private void cap(VertexConsumer out, Vector3f p, Vector3f q, Vector3f s, float o0, float o1, int c, int alpha0, int alpha1) {
         int r = c >> 16 & 0xFF;
         int g = c >> 8 & 0xFF;
         int bl = c & 0xFF;
         out.vertex(this.mat, p.x + s.x * o0, p.y + s.y * o0, p.z + s.z * o0).color(r, g, bl, alpha0);
         out.vertex(this.mat, p.x + s.x * o1, p.y + s.y * o1, p.z + s.z * o1).color(r, g, bl, alpha1);
         out.vertex(this.mat, q.x + s.x * o1 * 0.5F, q.y + s.y * o1 * 0.5F, q.z + s.z * o1 * 0.5F).color(r, g, bl, 0);
         out.vertex(this.mat, q.x + s.x * o0 * 0.5F, q.y + s.y * o0 * 0.5F, q.z + s.z * o0 * 0.5F).color(r, g, bl, 0);
      }

      private void quad(
         VertexConsumer out,
         Vector3f a,
         Vector3f b,
         Vector3f sa,
         Vector3f sb,
         float o0a,
         float o0b,
         float o1a,
         float o1b,
         int ca,
         int cb,
         int alphaIn,
         int alphaOut
      ) {
         out.vertex(this.mat, a.x + sa.x * o0a, a.y + sa.y * o0a, a.z + sa.z * o0a).color(ca >> 16 & 0xFF, ca >> 8 & 0xFF, ca & 0xFF, alphaIn);
         out.vertex(this.mat, b.x + sb.x * o0b, b.y + sb.y * o0b, b.z + sb.z * o0b).color(cb >> 16 & 0xFF, cb >> 8 & 0xFF, cb & 0xFF, alphaIn);
         out.vertex(this.mat, b.x + sb.x * o1b, b.y + sb.y * o1b, b.z + sb.z * o1b).color(cb >> 16 & 0xFF, cb >> 8 & 0xFF, cb & 0xFF, alphaOut);
         out.vertex(this.mat, a.x + sa.x * o1a, a.y + sa.y * o1a, a.z + sa.z * o1a).color(ca >> 16 & 0xFF, ca >> 8 & 0xFF, ca & 0xFF, alphaOut);
      }
   }
}
