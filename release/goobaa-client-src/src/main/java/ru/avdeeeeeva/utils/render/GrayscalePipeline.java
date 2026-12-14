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
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class GrayscalePipeline {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/grayscale");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/grayscale");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/grayscale");
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final float FIXED_GUI_SCALE = 2.0F;
   private static final int BUFFER_SIZE = 16;
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("GrayscaleData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private GpuTexture sceneTexture;
   private GpuTextureView sceneTextureView;
   private ByteBuffer dataBuffer;
   private int lastWidth;
   private int lastHeight;
   private boolean initialized;

   private void ensureInitialized() {
      if (!this.initialized) {
         this.dataBuffer = MemoryUtil.memAlloc(16);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:grayscale_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:grayscale_uniform", 136, 16L);
         this.initialized = true;
      }
   }

   private void ensureSceneTexture(int width, int height) {
      if (this.sceneTexture == null || width != this.lastWidth || height != this.lastHeight) {
         if (this.sceneTextureView != null) {
            this.sceneTextureView.close();
            this.sceneTextureView = null;
         }

         if (this.sceneTexture != null) {
            this.sceneTexture.close();
            this.sceneTexture = null;
         }

         this.sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:grayscale_scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
         this.sceneTextureView = RenderSystem.getDevice().createTextureView(this.sceneTexture);
         this.lastWidth = width;
         this.lastHeight = height;
      }
   }

   public void draw(float state) {
      if (!(state <= 0.01F)) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client != null && client.getFramebuffer() != null && client.getFramebuffer().getColorAttachment() != null) {
            this.ensureInitialized();
            int width = client.getFramebuffer().textureWidth;
            int height = client.getFramebuffer().textureHeight;
            if (width > 0 && height > 0) {
               this.ensureSceneTexture(width, height);
               DrawBatcher.flushPending();
               this.dataBuffer.clear();
               this.dataBuffer.putFloat(client.getWindow().getFramebufferWidth() / 2.0F);
               this.dataBuffer.putFloat(client.getWindow().getFramebufferHeight() / 2.0F);
               this.dataBuffer.putFloat(2.0F);
               this.dataBuffer.putFloat(Math.max(0.0F, Math.min(1.0F, state)));
               this.dataBuffer.flip();
               CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
               encoder.copyTextureToTexture(client.getFramebuffer().getColorAttachment(), this.sceneTexture, 0, 0, 0, 0, 0, width, height);
               encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
               GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                  .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
               GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               RenderPass renderPass = encoder.createRenderPass(
                  () -> "client:grayscale_pass",
                  client.getFramebuffer().getColorAttachmentView(),
                  OptionalInt.empty(),
                  client.getFramebuffer().getDepthAttachmentView(),
                  OptionalDouble.empty()
               );

               try {
                  renderPass.setPipeline(PIPELINE);
                  renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
                  renderPass.bindTexture("Sampler0", this.sceneTextureView, sampler);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                  renderPass.setUniform("GrayscaleData", this.uniformBuffer);
                  renderPass.draw(0, 6);
               } catch (Throwable var12) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var11) {
                        var12.addSuppressed(var11);
                     }
                  }

                  throw var12;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            }
         }
      }
   }

   public void close() {
      if (this.sceneTextureView != null) {
         this.sceneTextureView.close();
         this.sceneTextureView = null;
      }

      if (this.sceneTexture != null) {
         this.sceneTexture.close();
         this.sceneTexture = null;
      }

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

      this.lastWidth = 0;
      this.lastHeight = 0;
      this.initialized = false;
   }
}
