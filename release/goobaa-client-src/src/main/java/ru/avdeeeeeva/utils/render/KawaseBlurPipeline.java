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
public class KawaseBlurPipeline {
   private static final Identifier DOWN_PIPELINE_ID = Identifier.of("client", "pipeline/kawase_down");
   private static final Identifier DOWN_VERTEX_SHADER = Identifier.of("client", "core/kawase_down");
   private static final Identifier DOWN_FRAGMENT_SHADER = Identifier.of("client", "core/kawase_down");
   private static final Identifier UP_PIPELINE_ID = Identifier.of("client", "pipeline/kawase_up");
   private static final Identifier UP_VERTEX_SHADER = Identifier.of("client", "core/kawase_up");
   private static final Identifier UP_FRAGMENT_SHADER = Identifier.of("client", "core/kawase_up");
   private static final RenderPipeline DOWN_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(DOWN_PIPELINE_ID)
         .withVertexShader(DOWN_VERTEX_SHADER)
         .withFragmentShader(DOWN_FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("KawaseData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final RenderPipeline UP_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(UP_PIPELINE_ID)
         .withVertexShader(UP_VERTEX_SHADER)
         .withFragmentShader(UP_FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("KawaseData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int MAX_ITERATIONS = 8;
   private static final int MAX_PASSES = 17;
   private static final int UNIFORM_DATA_SIZE = 16;
   private GpuBuffer[] passUniformBuffers;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private GpuTexture[] downTextures;
   private GpuTextureView[] downTextureViews;
   private GpuTexture[] upTextures;
   private GpuTextureView[] upTextureViews;
   private int[] downWidths;
   private int[] downHeights;
   private int[] upWidths;
   private int[] upHeights;
   private GpuTexture finalTexture;
   private GpuTextureView finalTextureView;
   private int lastWidth = 0;
   private int lastHeight = 0;
   private boolean initialized = false;

   private void ensureInitialized() {
      if (!this.initialized) {
         this.dataBuffer = MemoryUtil.memAlloc(16);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:kawase_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.passUniformBuffers = new GpuBuffer[17];

         for (int i = 0; i < 17; i++) {
            int idx = i;
            this.passUniformBuffers[i] = RenderSystem.getDevice().createBuffer(() -> "minecraft:kawase_uniform_" + idx, 136, 16L);
         }

         this.downTextures = new GpuTexture[8];
         this.downTextureViews = new GpuTextureView[8];
         this.upTextures = new GpuTexture[8];
         this.upTextureViews = new GpuTextureView[8];
         this.downWidths = new int[8];
         this.downHeights = new int[8];
         this.upWidths = new int[8];
         this.upHeights = new int[8];
         this.initialized = true;
      }
   }

   private void ensureFramebuffers(int width, int height) {
      if (width != this.lastWidth || height != this.lastHeight) {
         this.cleanupFramebuffers();
         this.finalTexture = RenderSystem.getDevice().createTexture(() -> "minecraft:kawase_final", 13, TextureFormat.RGBA8, width, height, 1, 1);
         this.finalTextureView = RenderSystem.getDevice().createTextureView(this.finalTexture);
         int w = width;
         int h = height;

         for (int i = 0; i < 8; i++) {
            w = Math.max(1, w / 2);
            h = Math.max(1, h / 2);
            int index = i;
            this.downWidths[i] = w;
            this.downHeights[i] = h;
            this.upWidths[i] = w;
            this.upHeights[i] = h;
            this.downTextures[i] = RenderSystem.getDevice().createTexture(() -> "minecraft:kawase_down_" + index, 13, TextureFormat.RGBA8, w, h, 1, 1);
            this.downTextureViews[i] = RenderSystem.getDevice().createTextureView(this.downTextures[i]);
            this.upTextures[i] = RenderSystem.getDevice().createTexture(() -> "minecraft:kawase_up_" + index, 13, TextureFormat.RGBA8, w, h, 1, 1);
            this.upTextureViews[i] = RenderSystem.getDevice().createTextureView(this.upTextures[i]);
         }

         this.lastWidth = width;
         this.lastHeight = height;
      }
   }

   private void cleanupFramebuffers() {
      if (this.finalTextureView != null) {
         this.finalTextureView.close();
         this.finalTextureView = null;
      }

      if (this.finalTexture != null) {
         this.finalTexture.close();
         this.finalTexture = null;
      }

      if (this.downTextureViews != null) {
         for (int i = 0; i < 8; i++) {
            if (this.downTextureViews[i] != null) {
               this.downTextureViews[i].close();
               this.downTextureViews[i] = null;
            }

            if (this.downTextures[i] != null) {
               this.downTextures[i].close();
               this.downTextures[i] = null;
            }

            if (this.upTextureViews[i] != null) {
               this.upTextureViews[i].close();
               this.upTextureViews[i] = null;
            }

            if (this.upTextures[i] != null) {
               this.upTextures[i].close();
               this.upTextures[i] = null;
            }
         }
      }
   }

   public GpuTextureView blur(GpuTexture sourceTexture, GpuTextureView sourceView, int width, int height, int iterations, float offset) {
      return this.blur(sourceTexture, sourceView, width, height, iterations, offset, false);
   }

   public GpuTextureView blur(
      GpuTexture sourceTexture, GpuTextureView sourceView, int width, int height, int iterations, float offset, boolean screenSpaceOffsets
   ) {
      if (sourceTexture == null || sourceView == null) {
         return null;
      } else if (!sourceTexture.isClosed() && !sourceView.isClosed()) {
         this.ensureInitialized();
         this.ensureFramebuffers(width, height);
         iterations = Math.min(Math.max(iterations, 1), 8);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         GpuBufferSlice dynTransforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
         GpuTextureView currentSource = sourceView;
         int currentWidth = width;
         int currentHeight = height;
         int passIdx = 0;

         for (int i = 0; i < iterations; i++) {
            GpuBuffer passBuf = this.passUniformBuffers[passIdx++];
            float passOffset = screenSpaceOffsets ? offset * i / Math.max(1.0F, iterations - 1.0F) * currentWidth / width : offset;
            this.writeUniform(encoder, passBuf, currentWidth, currentHeight, passOffset);
            int idx = i;
            RenderPass rp = encoder.createRenderPass(() -> "minecraft:kawase_down_" + idx, this.downTextureViews[idx], OptionalInt.empty());

            try {
               rp.setPipeline(DOWN_PIPELINE);
               rp.setVertexBuffer(0, this.dummyVertexBuffer);
               rp.bindTexture("Sampler0", currentSource, sampler);
               RenderSystem.bindDefaultUniforms(rp);
               rp.setUniform("DynamicTransforms", dynTransforms);
               rp.setUniform("KawaseData", passBuf);
               rp.draw(0, 6);
            } catch (Throwable var27) {
               if (rp != null) {
                  try {
                     rp.close();
                  } catch (Throwable var24) {
                     var27.addSuppressed(var24);
                  }
               }

               throw var27;
            }

            if (rp != null) {
               rp.close();
            }

            currentSource = this.downTextureViews[i];
            currentWidth = this.downWidths[i];
            currentHeight = this.downHeights[i];
         }

         for (int i = iterations - 1; i >= 0; i--) {
            GpuBuffer passBuf = this.passUniformBuffers[passIdx++];
            float passOffset = screenSpaceOffsets ? offset * i / Math.max(1.0F, iterations - 1.0F) * currentWidth / width : offset;
            this.writeUniform(encoder, passBuf, currentWidth, currentHeight, passOffset);
            int fi = i;
            RenderPass rp = encoder.createRenderPass(() -> "minecraft:kawase_up_" + fi, this.upTextureViews[fi], OptionalInt.empty());

            try {
               rp.setPipeline(UP_PIPELINE);
               rp.setVertexBuffer(0, this.dummyVertexBuffer);
               rp.bindTexture("Sampler0", currentSource, sampler);
               RenderSystem.bindDefaultUniforms(rp);
               rp.setUniform("DynamicTransforms", dynTransforms);
               rp.setUniform("KawaseData", passBuf);
               rp.draw(0, 6);
            } catch (Throwable var26) {
               if (rp != null) {
                  try {
                     rp.close();
                  } catch (Throwable var23) {
                     var26.addSuppressed(var23);
                  }
               }

               throw var26;
            }

            if (rp != null) {
               rp.close();
            }

            currentSource = this.upTextureViews[i];
            currentWidth = this.upWidths[i];
            currentHeight = this.upHeights[i];
         }

         GpuBuffer passBuf = this.passUniformBuffers[passIdx];
         this.writeUniform(encoder, passBuf, currentWidth, currentHeight, screenSpaceOffsets ? 0.0F : offset);
         RenderPass rp = encoder.createRenderPass(() -> "minecraft:kawase_final", this.finalTextureView, OptionalInt.empty());

         try {
            rp.setPipeline(UP_PIPELINE);
            rp.setVertexBuffer(0, this.dummyVertexBuffer);
            rp.bindTexture("Sampler0", currentSource, sampler);
            RenderSystem.bindDefaultUniforms(rp);
            rp.setUniform("DynamicTransforms", dynTransforms);
            rp.setUniform("KawaseData", passBuf);
            rp.draw(0, 6);
         } catch (Throwable var251) {
            if (rp != null) {
               try {
                  rp.close();
               } catch (Throwable var221) {
                  var251.addSuppressed(var221);
               }
            }

            throw var251;
         }

         if (rp != null) {
            rp.close();
         }

         return this.finalTextureView;
      } else {
         return null;
      }
   }

   private void writeUniform(CommandEncoder encoder, GpuBuffer buf, int width, int height, float offset) {
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(width);
      this.dataBuffer.putFloat(height);
      this.dataBuffer.putFloat(offset);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.flip();
      encoder.writeToBuffer(buf.slice(), this.dataBuffer);
   }

   public void close() {
      this.cleanupFramebuffers();
      if (this.passUniformBuffers != null) {
         for (GpuBuffer buf : this.passUniformBuffers) {
            if (buf != null) {
               buf.close();
            }
         }

         this.passUniformBuffers = null;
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
