package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public class CircleProgressPipeline extends UniformArrayPipeline {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/circle_progress");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/circle_progress");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/circle_progress");
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("CircleData", UniformType.UNIFORM_BUFFER)
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final int MAX_CIRCLES = 64;
   private static final int CIRCLE_SIZE = 64;
   private static final int UNIFORM_RING = 32;

   public CircleProgressPipeline() {
      super("circle_progress", PIPELINE, "CircleData", 64, 64, 32);
   }

   @Override
   public int batchLayer() {
      return 0;
   }

   public void draw(float centerX, float centerY, float radius, float thickness, float progress, int color) {
      if (!(radius <= 0.0F) && !(thickness <= 0.0F)) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.getFramebuffer() != null) {
            ByteBuffer dataBuffer = this.beginItem();
            float padding = thickness * 0.75F + 1.0F;
            float size = (radius + padding) * 2.0F;
            float drawX = centerX - size / 2.0F;
            float drawY = centerY - size / 2.0F;
            dataBuffer.putFloat(drawX);
            dataBuffer.putFloat(drawY);
            dataBuffer.putFloat(size);
            dataBuffer.putFloat(size);
            dataBuffer.putFloat(radius + padding);
            dataBuffer.putFloat(radius);
            dataBuffer.putFloat(thickness);
            dataBuffer.putFloat(Math.max(0.0F, Math.min(1.0F, progress)));
            dataBuffer.putFloat((color >> 16 & 0xFF) / 255.0F);
            dataBuffer.putFloat((color >> 8 & 0xFF) / 255.0F);
            dataBuffer.putFloat((color & 0xFF) / 255.0F);
            dataBuffer.putFloat((color >> 24 & 0xFF) / 255.0F);
            dataBuffer.putFloat(0.0F);
            dataBuffer.putFloat(0.0F);
            dataBuffer.putFloat(0.0F);
            dataBuffer.putFloat(0.0F);
            this.endItem();
         }
      }
   }

   public void drawDisc(float centerX, float centerY, float radius, int color) {
      if (!(radius <= 0.0F)) {
         this.draw(centerX, centerY, 0.001F, radius * 2.0F, 0.5F, color);
      }
   }
}
