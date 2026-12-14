package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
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
public class ColorGradePipeline {
   public static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/color_grade"))
         .withUniform("ColorGradeData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withVertexShader(Identifier.of("client", "core/color_grade"))
         .withFragmentShader(Identifier.of("client", "core/color_grade"))
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build()
   );
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int BUFFER_SIZE = 32;
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private GpuTexture sceneTexture;
   private GpuTextureView sceneTextureView;
   private ByteBuffer dataBuffer;
   private boolean initialized;

   public void render(GpuTextureView target, int w, int h, float saturation, float vibrance, float contrast, float brightness, float warmth, float vignette) {
      if (target != null && w > 0 && h > 0) {
         if (!this.initialized) {
            this.dataBuffer = MemoryUtil.memAlloc(32);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:color_grade_dummy_vertex", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:color_grade_uniform", 136, 32L);
            this.initialized = true;
         }

         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         if (this.sceneTexture == null || this.sceneTexture.isClosed() || this.sceneTexture.getWidth(0) != w || this.sceneTexture.getHeight(0) != h) {
            if (this.sceneTextureView != null) {
               this.sceneTextureView.close();
            }

            if (this.sceneTexture != null) {
               this.sceneTexture.close();
            }

            this.sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:color_grade_scene", 5, TextureFormat.RGBA8, w, h, 1, 1);
            this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
         }

         encoder.copyTextureToTexture(target.texture(), this.sceneTexture, 0, 0, 0, 0, 0, w, h);
         this.dataBuffer.clear();
         this.dataBuffer.putFloat(saturation);
         this.dataBuffer.putFloat(vibrance);
         this.dataBuffer.putFloat(contrast);
         this.dataBuffer.putFloat(brightness);
         this.dataBuffer.putFloat(warmth);
         this.dataBuffer.putFloat(vignette);
         this.dataBuffer.putFloat((float)w / h);
         this.dataBuffer.putFloat(0.0F);
         this.dataBuffer.flip();
         encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
         GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), MODEL_OFFSET, TEXTURE_MATRIX);
         GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         RenderPass renderPass = encoder.createRenderPass(() -> "client:color_grade_pass", target, OptionalInt.empty());

         try {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", this.sceneTextureView, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("ColorGradeData", this.uniformBuffer);
            renderPass.draw(0, 6);
         } catch (Throwable var17) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable var16) {
                  var17.addSuppressed(var16);
               }
            }

            throw var17;
         }

         if (renderPass != null) {
            renderPass.close();
         }
      }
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

      if (this.sceneTextureView != null) {
         this.sceneTextureView.close();
         this.sceneTextureView = null;
      }

      if (this.sceneTexture != null) {
         this.sceneTexture.close();
         this.sceneTexture = null;
      }

      this.initialized = false;
   }
}
