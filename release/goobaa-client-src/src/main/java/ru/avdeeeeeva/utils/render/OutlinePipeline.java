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
public class OutlinePipeline extends UniformArrayPipeline {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/outline");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/outline");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/outline");
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final int MAX_OUTLINES = 64;
   private static final int OUTLINE_SIZE = 208;
   private static final int UNIFORM_RING = 32;

   public OutlinePipeline() {
      super("outline", PIPELINE, "OutlineData", 64, 208, 32);
   }

   @Override
   public int batchLayer() {
      return 1;
   }

   public void drawOutline(float x, float y, float width, float height, int[] colors, float[] thicknesses, float[] radii, float smoothness) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.getFramebuffer() != null) {
         ByteBuffer dataBuffer = this.beginItem();
         dataBuffer.putFloat(x);
         dataBuffer.putFloat(y);
         dataBuffer.putFloat(width);
         dataBuffer.putFloat(height);
         dataBuffer.putFloat(radii[0]);
         dataBuffer.putFloat(radii[1]);
         dataBuffer.putFloat(radii[2]);
         dataBuffer.putFloat(radii[3]);

         for (int i = 0; i < 8; i++) {
            int color = i < colors.length ? colors[i] : colors[colors.length - 1];
            float a = (color >> 24 & 0xFF) / 255.0F;
            float r = (color >> 16 & 0xFF) / 255.0F;
            float g = (color >> 8 & 0xFF) / 255.0F;
            float b = (color & 0xFF) / 255.0F;
            dataBuffer.putFloat(r);
            dataBuffer.putFloat(g);
            dataBuffer.putFloat(b);
            dataBuffer.putFloat(a);
         }

         for (int i = 0; i < 8; i++) {
            float t = i < thicknesses.length ? thicknesses[i] : thicknesses[thicknesses.length - 1];
            dataBuffer.putFloat(t);
         }

         dataBuffer.putFloat(smoothness);
         dataBuffer.putFloat(0.0F);
         dataBuffer.putFloat(0.0F);
         dataBuffer.putFloat(0.0F);
         this.endItem();
      }
   }
}
