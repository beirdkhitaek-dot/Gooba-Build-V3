package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;

@Environment(EnvType.CLIENT)
public final class BlockGlassLayer {
   public static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/block_glass"))
         .withVertexShader(Identifier.of("client", "core/block_glass"))
         .withFragmentShader(Identifier.of("client", "core/block_glass"))
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, DrawMode.QUADS)
         .build()
   );
   public static final RenderLayer LAYER = RenderLayer.of(
      "client_block_glass", RenderSetup.builder(PIPELINE).texture("Sampler0", BlockGlassScene.ID).translucent().expectedBufferSize(1536).build()
   );

   private BlockGlassLayer() {
   }

   public static void box(
      VertexConsumer vc,
      Entry entry,
      float x0,
      float y0,
      float z0,
      float x1,
      float y1,
      float z1,
      int[] cornerColors,
      float mirror,
      float glow,
      float thickness,
      float animationSpeed,
      boolean blur
   ) {
      float thick = Math.max(1, Math.min(15, Math.round(thickness * 2.0F))) * 8.0F;
      float anim = (Math.max(0, Math.min(15, Math.round(animationSpeed * 4.0F))) + (blur ? 16 : 0)) * 8.0F;
      int mirrorLevel = Math.max(0, Math.min(7, Math.round(mirror * 7.0F)));
      int glowLevel = Math.max(0, Math.min(7, Math.round(glow * 7.0F)));
      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;
      face(
         vc,
         entry,
         cornerColors,
         mirrorLevel,
         glowLevel,
         thick,
         anim,
         0.0F,
         1.0F,
         0.0F,
         dx,
         dz,
         x0,
         y1,
         z0,
         0.0F,
         0.0F,
         x0,
         y1,
         z1,
         0.0F,
         dz,
         x1,
         y1,
         z1,
         dx,
         dz,
         x1,
         y1,
         z0,
         dx,
         0.0F,
         2,
         6,
         7,
         3
      );
      face(
         vc,
         entry,
         cornerColors,
         mirrorLevel,
         glowLevel,
         thick,
         anim,
         0.0F,
         -1.0F,
         0.0F,
         dx,
         dz,
         x0,
         y0,
         z0,
         0.0F,
         0.0F,
         x1,
         y0,
         z0,
         dx,
         0.0F,
         x1,
         y0,
         z1,
         dx,
         dz,
         x0,
         y0,
         z1,
         0.0F,
         dz,
         0,
         1,
         5,
         4
      );
      face(
         vc,
         entry,
         cornerColors,
         mirrorLevel,
         glowLevel,
         thick,
         anim,
         1.0F,
         0.0F,
         0.0F,
         dz,
         dy,
         x1,
         y0,
         z0,
         0.0F,
         0.0F,
         x1,
         y1,
         z0,
         0.0F,
         dy,
         x1,
         y1,
         z1,
         dz,
         dy,
         x1,
         y0,
         z1,
         dz,
         0.0F,
         1,
         3,
         7,
         5
      );
      face(
         vc,
         entry,
         cornerColors,
         mirrorLevel,
         glowLevel,
         thick,
         anim,
         -1.0F,
         0.0F,
         0.0F,
         dz,
         dy,
         x0,
         y0,
         z0,
         0.0F,
         0.0F,
         x0,
         y0,
         z1,
         dz,
         0.0F,
         x0,
         y1,
         z1,
         dz,
         dy,
         x0,
         y1,
         z0,
         0.0F,
         dy,
         0,
         4,
         6,
         2
      );
      face(
         vc,
         entry,
         cornerColors,
         mirrorLevel,
         glowLevel,
         thick,
         anim,
         0.0F,
         0.0F,
         1.0F,
         dx,
         dy,
         x0,
         y0,
         z1,
         0.0F,
         0.0F,
         x1,
         y0,
         z1,
         dx,
         0.0F,
         x1,
         y1,
         z1,
         dx,
         dy,
         x0,
         y1,
         z1,
         0.0F,
         dy,
         4,
         5,
         7,
         6
      );
      face(
         vc,
         entry,
         cornerColors,
         mirrorLevel,
         glowLevel,
         thick,
         anim,
         0.0F,
         0.0F,
         -1.0F,
         dx,
         dy,
         x0,
         y0,
         z0,
         0.0F,
         0.0F,
         x0,
         y1,
         z0,
         0.0F,
         dy,
         x1,
         y1,
         z0,
         dx,
         dy,
         x1,
         y0,
         z0,
         dx,
         0.0F,
         0,
         2,
         3,
         1
      );
   }

   private static void face(
      VertexConsumer vc,
      Entry entry,
      int[] colors,
      int mirrorLevel,
      int glowLevel,
      float ou,
      float ov,
      float nx,
      float ny,
      float nz,
      float w,
      float h,
      float ax,
      float ay,
      float az,
      float au,
      float av,
      float bx,
      float by,
      float bz,
      float bu,
      float bv,
      float cx,
      float cy,
      float cz,
      float cu,
      float cv,
      float qx,
      float qy,
      float qz,
      float qu,
      float qv,
      int ca,
      int cb,
      int cc,
      int cq
   ) {
      float mx = (ax + bx + cx + qx) * 0.25F;
      float my = (ay + by + cy + qy) * 0.25F;
      float mz = (az + bz + cz + qz) * 0.25F;
      if (!(nx * mx + ny * my + nz * mz >= 0.0F)) {
         int sizeW = Math.min(4095, Math.round(w * 1000.0F)) | mirrorLevel << 12;
         int sizeH = Math.min(4095, Math.round(h * 1000.0F)) | glowLevel << 12;
         int size = sizeW | sizeH << 16;
         vc.vertex(entry, ax, ay, az).color(colors[ca]).texture(au + ou, av + ov).light(size).normal(entry, nx, ny, nz);
         vc.vertex(entry, bx, by, bz).color(colors[cb]).texture(bu + ou, bv + ov).light(size).normal(entry, nx, ny, nz);
         vc.vertex(entry, cx, cy, cz).color(colors[cc]).texture(cu + ou, cv + ov).light(size).normal(entry, nx, ny, nz);
         vc.vertex(entry, qx, qy, qz).color(colors[cq]).texture(qu + ou, qv + ov).light(size).normal(entry, nx, ny, nz);
      }
   }
}
