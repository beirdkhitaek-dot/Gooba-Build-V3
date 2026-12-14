package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class VolumetricFogPipeline {
   public static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/volumetric_fog"))
         .withUniform("FogData", UniformType.UNIFORM_BUFFER)
         .withSampler("DepthSampler")
         .withVertexShader(Identifier.of("client", "core/volumetric_fog"))
         .withFragmentShader(Identifier.of("client", "core/ambience/volumetric_fog"))
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build()
   );
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int BUFFER_SIZE = 320;
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private boolean initialized;

   public void render(
      GpuTextureView target,
      GpuTextureView depth,
      int w,
      int h,
      float time,
      int fogColor,
      float density,
      float fogHeight,
      float thickness,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      if (target != null && depth != null && w > 0 && h > 0 && this.var162()) {
         this.var163(w, h, time, fogColor, density, fogHeight, thickness, proj, view, invProj, invView, camPos);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         this.var164(encoder);
         GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), MODEL_OFFSET, TEXTURE_MATRIX);
         GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         RenderPass renderPass = encoder.createRenderPass(() -> "client:volumetric_fog_pass", target, OptionalInt.empty());

         try {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
            renderPass.bindTexture("DepthSampler", depth, linearSampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("FogData", this.uniformBuffer);
            renderPass.draw(0, 6);
         } catch (Throwable var22) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable var21) {
                  var22.addSuppressed(var21);
               }
            }

            throw var22;
         }

         if (renderPass != null) {
            renderPass.close();
         }
      }
   }

   private boolean var162() {
      if (this.initialized) {
         return true;
      } else {
         this.dataBuffer = MemoryUtil.memAlloc(320);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:volumetric_fog_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.initialized = true;
         return true;
      }
   }

   private void var163(
      int w,
      int h,
      float time,
      int fogColor,
      float density,
      float fogHeight,
      float thickness,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(w);
      this.dataBuffer.putFloat(h);
      this.dataBuffer.putFloat(time);
      this.dataBuffer.putFloat(density);
      this.dataBuffer.putFloat((fogColor >> 16 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((fogColor >> 8 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((fogColor & 0xFF) / 255.0F);
      this.dataBuffer.putFloat(fogHeight);
      this.dataBuffer.putFloat(thickness);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      float[] arr = new float[16];
      proj.get(arr);

      for (float f : arr) {
         this.dataBuffer.putFloat(f);
      }

      view.get(arr);

      for (float f : arr) {
         this.dataBuffer.putFloat(f);
      }

      invProj.get(arr);

      for (float f : arr) {
         this.dataBuffer.putFloat(f);
      }

      invView.get(arr);

      for (float f : arr) {
         this.dataBuffer.putFloat(f);
      }

      this.dataBuffer.putFloat(camPos.x());
      this.dataBuffer.putFloat(camPos.y());
      this.dataBuffer.putFloat(camPos.z());
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.flip();
   }

   private void var164(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:volumetric_fog_uniform", 136, size);
      }

      encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
   }

   public void close() {
      if (this.uniformBuffer != null) {
         this.uniformBuffer.close();
         this.uniformBuffer = null;
      }

      if (this.dummyVertexBuffer != null) {
         this.dummyVertexBuffer.close();
         this.dummyVertexBuffer = null;
      }

      if (this.dataBuffer != null) {
         MemoryUtil.memFree(this.dataBuffer);
         this.dataBuffer = null;
      }

      this.initialized = false;
   }
}
