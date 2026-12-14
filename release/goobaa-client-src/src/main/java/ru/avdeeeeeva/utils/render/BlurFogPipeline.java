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
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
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
public class BlurFogPipeline {
   public static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/blur_fog"))
         .withUniform("BlurFogData", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withVertexShader(Identifier.of("client", "core/volumetric_fog"))
         .withFragmentShader(Identifier.of("client", "core/ambience/blur_fog"))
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
   private GpuTexture scratchTexture;
   private GpuTextureView scratchTextureView;
   private ByteBuffer dataBuffer;
   private boolean initialized;

   public void render(
      GpuTextureView target,
      GpuTextureView scene,
      GpuTextureView depth,
      int w,
      int h,
      float time,
      float blurIntensity,
      boolean useTint,
      int tintColor,
      float startDist,
      float endDist,
      float alpha,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      if (target != null && scene != null && depth != null && w > 0 && h > 0 && this.var169()) {
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         if (this.scratchTexture == null || this.scratchTexture.getWidth(0) != w || this.scratchTexture.getHeight(0) != h || this.scratchTexture.isClosed()) {
            if (this.scratchTextureView != null) {
               this.scratchTextureView.close();
            }

            if (this.scratchTexture != null) {
               this.scratchTexture.close();
            }

            this.scratchTexture = RenderSystem.getDevice().createTexture(() -> "client:blur_fog_scratch", 5, TextureFormat.RGBA8, w, h, 1, 1);
            this.scratchTextureView = RenderSystem.getDevice().createTextureView(this.scratchTexture);
         }

         encoder.copyTextureToTexture(scene.texture(), this.scratchTexture, 0, 0, 0, 0, 0, w, h);
         this.var170(w, h, time, blurIntensity, useTint, tintColor, startDist, endDist, alpha, proj, view, invProj, invView, camPos);
         this.var171(encoder);
         GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), MODEL_OFFSET, TEXTURE_MATRIX);
         GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         RenderPass renderPass = encoder.createRenderPass(() -> "client:blur_fog_pass", target, OptionalInt.empty());

         try {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
            renderPass.bindTexture("SceneSampler", this.scratchTextureView, linearSampler);
            renderPass.bindTexture("DepthSampler", depth, linearSampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("BlurFogData", this.uniformBuffer);
            renderPass.draw(0, 6);
         } catch (Throwable var25) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable var24) {
                  var25.addSuppressed(var24);
               }
            }

            throw var25;
         }

         if (renderPass != null) {
            renderPass.close();
         }
      }
   }

   private boolean var169() {
      if (this.initialized) {
         return true;
      } else {
         this.dataBuffer = MemoryUtil.memAlloc(320);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:blur_fog_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.initialized = true;
         return true;
      }
   }

   private void var170(
      int w,
      int h,
      float time,
      float blurIntensity,
      boolean useTint,
      int tintColor,
      float startDist,
      float endDist,
      float alpha,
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
      this.dataBuffer.putFloat(blurIntensity);
      this.dataBuffer.putFloat((tintColor >> 16 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((tintColor >> 8 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((tintColor & 0xFF) / 255.0F);
      this.dataBuffer.putFloat(useTint ? 1.0F : 0.0F);
      this.dataBuffer.putFloat(startDist);
      this.dataBuffer.putFloat(endDist);
      this.dataBuffer.putFloat(alpha);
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

   private void var171(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:blur_fog_uniform", 136, size);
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

      if (this.scratchTextureView != null) {
         this.scratchTextureView.close();
         this.scratchTextureView = null;
      }

      if (this.scratchTexture != null) {
         this.scratchTexture.close();
         this.scratchTexture = null;
      }

      this.initialized = false;
   }
}
