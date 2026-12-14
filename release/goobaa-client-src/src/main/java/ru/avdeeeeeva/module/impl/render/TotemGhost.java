package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;

@Environment(EnvType.CLIENT)
public class TotemGhost {
   private static final float[][] PARTS = new float[][]{
      {-0.25F, 1.5F, -0.25F, 0.25F, 2.0F, 0.25F},
      {-0.25F, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F},
      {0.25F, 0.75F, -0.125F, 0.5F, 1.5F, 0.125F},
      {-0.5F, 0.75F, -0.125F, -0.25F, 1.5F, 0.125F},
      {0.0F, 0.0F, -0.125F, 0.25F, 0.75F, 0.125F},
      {-0.25F, 0.0F, -0.125F, 0.0F, 0.75F, 0.125F}
   };
   private static final float[][] PIVOTS = new float[][]{
      {0.0F, 1.5F, 0.0F}, {0.0F, 0.75F, 0.0F}, {0.375F, 1.4F, 0.0F}, {-0.375F, 1.4F, 0.0F}, {0.125F, 0.75F, 0.0F}, {-0.125F, 0.75F, 0.0F}
   };
   private static final int PART_COUNT = PARTS.length;
   private static final int[][] FACES = new int[][]{{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
   private static final int[][] EDGES = new int[][]{{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
   private final List<TotemGhost.Ghost> ghosts = new ArrayList<>();
   private final BufferAllocator allocator = new BufferAllocator(16384);
   private static final Identifier GLOW_TEXTURE_BIG = Identifier.of("client", "textures/visuals/particles_1.png");
   private static final Identifier GLOW_TEXTURE_SMALL = Identifier.of("client", "textures/visuals/particles_2.png");
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "totem_ghost_fill"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer FILL_LAYER = RenderLayer.of(
      "totem_ghost_fill", RenderSetup.builder(FILL_PIPELINE).translucent().expectedBufferSize(4096).build()
   );
   private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "totem_ghost_lines"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LINE_LAYER = RenderLayer.of(
      "totem_ghost_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(4096).build()
   );
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_TEX_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "totem_ghost_glow"))
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer GLOW_LAYER_BIG = RenderLayer.of(
      "totem_ghost_glow_big",
      RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", GLOW_TEXTURE_BIG).translucent().expectedBufferSize(1024).build()
   );
   private static final RenderLayer GLOW_LAYER_SMALL = RenderLayer.of(
      "totem_ghost_glow_small",
      RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", GLOW_TEXTURE_SMALL).translucent().expectedBufferSize(1024).build()
   );
   private static final MinecraftClient mc = MinecraftClient.getInstance();

   public void clear() {
      this.ghosts.clear();
   }

   public void spawnGhost(Entity entity) {
      if (entity != null) {
         TotemGhost.Ghost g = new TotemGhost.Ghost(entity.getEntityPos(), entity.getYaw());
         if (entity instanceof LivingEntity le) {
            g.bodyYaw = le.getBodyYaw();
            g.headYawDeg = MathHelper.clamp(MathHelper.wrapDegrees(le.getHeadYaw() - le.getBodyYaw()), -75.0F, 75.0F);
            float limbAngle = le.limbAnimator.getAnimationProgress();
            float limbDist = Math.min(le.limbAnimator.getSpeed(), 1.0F);
            g.partPitchDeg[0] = le.getPitch();
            g.partPitchDeg[2] = (float)Math.toDegrees(MathHelper.cos(limbAngle * 0.6662F + (float) Math.PI) * 2.0F * limbDist * 0.5F);
            g.partPitchDeg[3] = (float)Math.toDegrees(MathHelper.cos(limbAngle * 0.6662F) * 2.0F * limbDist * 0.5F);
            g.partPitchDeg[4] = (float)Math.toDegrees(MathHelper.cos(limbAngle * 0.6662F) * 1.4F * limbDist);
            g.partPitchDeg[5] = (float)Math.toDegrees(MathHelper.cos(limbAngle * 0.6662F + (float) Math.PI) * 1.4F * limbDist);
         } else {
            g.bodyYaw = entity.getYaw();
         }

         this.ghosts.add(g);
      }
   }

   public void render(EventRender3D e, int baseColor, float riseH, float durationSeconds) {
      if (!this.ghosts.isEmpty() && mc.player != null && mc.world != null) {
         long now = System.currentTimeMillis();
         long durMs = (long)(durationSeconds * 1000.0F);
         int cr = baseColor >> 16 & 0xFF;
         int cg = baseColor >> 8 & 0xFF;
         int cb = baseColor & 0xFF;
         MatrixStack matrices = e.getMatrixStack();
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         Iterator<TotemGhost.Ghost> it = this.ghosts.iterator();

         while (it.hasNext()) {
            TotemGhost.Ghost g = it.next();
            float t = (float)(now - g.start) / (float)durMs;
            if (t >= 1.0F) {
               it.remove();
            } else {
               float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
               float fadeIn = Math.min(t * 8.0F, 1.0F);
               float fadeOut = t > 0.55F ? 1.0F - (t - 0.55F) / 0.45F : 1.0F;
               g.alphaValue = fadeIn * fadeOut;
               double gx = g.x - cam.x;
               double gy = g.y - cam.y + ease * riseH;
               double gz = g.z - cam.z;
               matrices.push();
               matrices.translate(gx, gy, gz);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-g.bodyYaw + t * 40.0F));

               for (int i = 0; i < PART_COUNT; i++) {
                  float pitch = g.partPitchDeg[i];
                  float yawOff = i == 0 ? g.headYawDeg : 0.0F;
                  if (pitch == 0.0F && yawOff == 0.0F) {
                     g.partMatrices[i].set(matrices.peek().getPositionMatrix());
                  } else {
                     float[] pv = PIVOTS[i];
                     matrices.push();
                     matrices.translate(pv[0], pv[1], pv[2]);
                     if (yawOff != 0.0F) {
                        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yawOff));
                     }

                     if (pitch != 0.0F) {
                        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
                     }

                     matrices.translate(-pv[0], -pv[1], -pv[2]);
                     g.partMatrices[i].set(matrices.peek().getPositionMatrix());
                     matrices.pop();
                  }
               }

               matrices.pop();
               matrices.push();
               matrices.translate(gx, gy + 1.1, gz);
               matrices.multiply(mc.gameRenderer.getCamera().getRotation());
               g.glowMatrix.set(matrices.peek().getPositionMatrix());
               matrices.pop();
            }
         }

         if (!this.ghosts.isEmpty()) {
            Immediate immediate = VertexConsumerProvider.immediate(this.allocator);
            VertexConsumer buf = immediate.getBuffer(FILL_LAYER);

            for (TotemGhost.Ghost g : this.ghosts) {
               int alpha = (int)(g.alphaValue * 0.25F * 255.0F);
               if (alpha > 0) {
                  for (int ix = 0; ix < PART_COUNT; ix++) {
                     drawBoxFill(buf, g.partMatrices[ix], PARTS[ix], cr, cg, cb, alpha);
                  }
               }
            }

            buf = immediate.getBuffer(LINE_LAYER);

            for (TotemGhost.Ghost gx : this.ghosts) {
               int alpha = (int)(gx.alphaValue * 0.45F * 255.0F);
               if (alpha > 0) {
                  for (int ix = 0; ix < PART_COUNT; ix++) {
                     drawBoxLines(buf, gx.partMatrices[ix], PARTS[ix], cr, cg, cb, alpha);
                  }
               }
            }

            buf = immediate.getBuffer(GLOW_LAYER_BIG);

            for (TotemGhost.Ghost gxx : this.ghosts) {
               drawGlow(buf, gxx.glowMatrix, cr, cg, cb, (int)(110.0F * gxx.alphaValue), 1.5F);
            }

            buf = immediate.getBuffer(GLOW_LAYER_SMALL);

            for (TotemGhost.Ghost gxx : this.ghosts) {
               drawGlow(buf, gxx.glowMatrix, cr, cg, cb, (int)(160.0F * gxx.alphaValue), 0.7F);
            }

            immediate.draw();
         }
      }
   }

   private static float corner(float[] p, int bit, int axis) {
      return (bit >> axis & 1) == 0 ? p[axis] : p[axis + 3];
   }

   private static void drawBoxFill(VertexConsumer buf, Matrix4f m, float[] p, int r, int g, int b, int alpha) {
      for (int[] face : FACES) {
         for (int idx : face) {
            buf.vertex(m, corner(p, idx, 0), corner(p, idx, 1), corner(p, idx, 2)).color(r, g, b, alpha);
         }
      }
   }

   private static void drawBoxLines(VertexConsumer buf, Matrix4f m, float[] p, int r, int g, int b, int alpha) {
      for (int[] edge : EDGES) {
         buf.vertex(m, corner(p, edge[0], 0), corner(p, edge[0], 1), corner(p, edge[0], 2)).color(r, g, b, alpha);
         buf.vertex(m, corner(p, edge[1], 0), corner(p, edge[1], 1), corner(p, edge[1], 2)).color(r, g, b, alpha);
      }
   }

   private static void drawGlow(VertexConsumer buf, Matrix4f m, int r, int g, int b, int alpha, float s) {
      if (alpha > 0) {
         buf.vertex(m, -s, -s, 0.0F)
            .color(r, g, b, alpha)
            .texture(0.0F, 1.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
         buf.vertex(m, s, -s, 0.0F)
            .color(r, g, b, alpha)
            .texture(1.0F, 1.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
         buf.vertex(m, s, s, 0.0F)
            .color(r, g, b, alpha)
            .texture(1.0F, 0.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
         buf.vertex(m, -s, s, 0.0F)
            .color(r, g, b, alpha)
            .texture(0.0F, 0.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
      }
   }

   @Environment(EnvType.CLIENT)
   private static class Ghost {
      final double x;
      final double y;
      final double z;
      final long start;
      float bodyYaw;
      float headYawDeg;
      final float[] partPitchDeg = new float[TotemGhost.PART_COUNT];
      float alphaValue;
      final Matrix4f[] partMatrices = new Matrix4f[TotemGhost.PART_COUNT];
      final Matrix4f glowMatrix = new Matrix4f();

      Ghost(Vec3d pos, float yaw) {
         this.x = pos.x;
         this.y = pos.y;
         this.z = pos.z;
         this.bodyYaw = yaw;
         this.start = System.currentTimeMillis();

         for (int i = 0; i < TotemGhost.PART_COUNT; i++) {
            this.partMatrices[i] = new Matrix4f();
         }
      }
   }
}
