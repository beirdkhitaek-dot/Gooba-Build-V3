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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class ShaderEspOutlinePipeline {
   private static final int SHADOW_SIZE = 288;
   private static final RenderPipeline SHADOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/shader_esp_shadow"))
         .withVertexShader(Identifier.of("client", "core/shader_esp_glow"))
         .withFragmentShader(Identifier.of("client", "core/shader_esp_shadow"))
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("EspShadowData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withSampler("Sampler1")
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final RenderPipeline GRADIENT_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/shader_esp_gradient"))
         .withVertexShader(Identifier.of("client", "core/shader_esp_glow"))
         .withFragmentShader(Identifier.of("client", "core/shader_esp_gradient"))
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("EspGradientData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final Vector4f WHITE = new Vector4f(1.0F);
   private static final Vector3f OFFSET = new Vector3f();
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private final GpuTexture[] textures = new GpuTexture[2];
   private final GpuTextureView[] views = new GpuTextureView[2];
   private final GpuBuffer[] shadowBuffers = new GpuBuffer[4];
   private GpuBuffer gradientBuffer;
   private GpuBuffer vertexBuffer;
   private ByteBuffer shadowData;
   private ByteBuffer gradientData;
   private int textureWidth;
   private int textureHeight;

   private void ensureBuffers(int width, int height) {
      if (this.vertexBuffer == null) {
         this.shadowData = MemoryUtil.memAlloc(288);
         this.gradientData = MemoryUtil.memAlloc(48);
         ByteBuffer dummy = MemoryUtil.memAlloc(4);
         dummy.putInt(0).flip();
         this.vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:esp_vertex", 32, dummy);
         MemoryUtil.memFree(dummy);

         for (int i = 0; i < this.shadowBuffers.length; i++) {
            this.shadowBuffers[i] = RenderSystem.getDevice().createBuffer(() -> "client:esp_shadow", 136, 288L);
         }

         this.gradientBuffer = RenderSystem.getDevice().createBuffer(() -> "client:esp_gradient", 136, 48L);
      }

      if (this.textureWidth != width || this.textureHeight != height || this.views[0] == null) {
         this.closeTextures();

         for (int i = 0; i < this.textures.length; i++) {
            this.textures[i] = RenderSystem.getDevice().createTexture(() -> "client:esp_effect", 12, TextureFormat.RGBA8, width, height, 1, 1);
            this.views[i] = RenderSystem.getDevice().createTextureView(this.textures[i]);
         }

         this.textureWidth = width;
         this.textureHeight = height;
      }
   }

   private void writeShadow(CommandEncoder encoder, int index, float radius, float x, float y) {
      radius = Math.min(radius, 63.0F);
      float sigma = radius * 0.5F;
      this.shadowData.clear();
      this.shadowData.putFloat(1.0F / this.textureWidth).putFloat(1.0F / this.textureHeight).putFloat(x).putFloat(y);
      this.shadowData.putFloat(radius).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);

      for (int i = 0; i < 64; i++) {
         float weight = i <= (int)radius ? (float)(Math.exp(-(i * i) / (2.0 * sigma * sigma)) / (Math.sqrt(Math.PI * 2) * sigma)) : 0.0F;
         this.shadowData.putFloat(weight);
      }

      this.shadowData.flip();
      encoder.writeToBuffer(this.shadowBuffers[index].slice(), this.shadowData);
   }

   private void blur(CommandEncoder encoder, GpuTextureView mask, float radius, int bufferOffset, GpuBufferSlice transforms) {
      for (int i = 0; i < 2; i++) {
         this.writeShadow(encoder, bufferOffset + i, radius, i == 0 ? 1.0F : 0.0F, i == 0 ? 0.0F : 1.0F);
         RenderPass pass = encoder.createRenderPass(() -> "client:esp_shadow", this.views[i], OptionalInt.of(0));

         try {
            this.configure(pass, SHADOW_PIPELINE, transforms);
            pass.setUniform("EspShadowData", this.shadowBuffers[bufferOffset + i]);
            pass.bindTexture("Sampler0", i == 0 ? mask : this.views[0], RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("Sampler1", mask, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.draw(0, 6);
         } catch (Throwable var11) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable var10) {
                  var11.addSuppressed(var10);
               }
            }

            throw var11;
         }

         if (pass != null) {
            pass.close();
         }
      }
   }

   private void configure(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice transforms) {
      pass.setPipeline(pipeline);
      pass.setVertexBuffer(0, this.vertexBuffer);
      RenderSystem.bindDefaultUniforms(pass);
      pass.setUniform("DynamicTransforms", transforms);
   }

   private void drawGradient(CommandEncoder encoder, GpuTextureView mask, GpuTextureView target, GpuBufferSlice transforms) {
      RenderPass pass = encoder.createRenderPass(() -> "client:esp_gradient", target, OptionalInt.empty());

      try {
         this.configure(pass, GRADIENT_PIPELINE, transforms);
         pass.setUniform("EspGradientData", this.gradientBuffer);
         pass.bindTexture("Sampler0", mask, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
         pass.draw(0, 6);
      } catch (Throwable var9) {
         if (pass != null) {
            try {
               pass.close();
            } catch (Throwable var8) {
               var9.addSuppressed(var8);
            }
         }

         throw var9;
      }

      if (pass != null) {
         pass.close();
      }
   }

   public void render(GpuTextureView mask, GpuTextureView target, int width, int height, ShaderEspOutlinePipeline.Params params) {
      if (width >= 1 && height >= 1 && (params.glowEnabled || params.fillEnabled || params.outlineEnabled)) {
         this.ensureBuffers(width, height);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         this.gradientData.clear();
         float red = (params.color >> 16 & 0xFF) / 255.0F;
         float green = (params.color >> 8 & 0xFF) / 255.0F;
         float blue = (params.color & 0xFF) / 255.0F;
         this.gradientData.putFloat(red).putFloat(green).putFloat(blue).putFloat(1.0F);
         this.gradientData.putFloat(red * params.darkness).putFloat(green * params.darkness).putFloat(blue * params.darkness).putFloat(1.0F);
         this.gradientData.putFloat(width).putFloat(height).putFloat(0.0F).putFloat(0.0F).flip();
         encoder.writeToBuffer(this.gradientBuffer.slice(), this.gradientData);
         GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), WHITE, OFFSET, TEXTURE_MATRIX);
         if (params.glowEnabled) {
            this.blur(encoder, mask, Math.max(params.glowRadius, 2.0F), 0, transforms);
            this.drawGradient(encoder, this.views[1], target, transforms);
         }

         if (params.fillEnabled) {
            this.drawGradient(encoder, mask, target, transforms);
         }

         if (params.outlineEnabled) {
            this.blur(encoder, mask, Math.max(params.outlineWidth, 1.0F), 2, transforms);
            this.drawGradient(encoder, this.views[1], target, transforms);
         }
      }
   }

   private void closeTextures() {
      for (int i = 0; i < this.textures.length; i++) {
         if (this.views[i] != null) {
            this.views[i].close();
            this.views[i] = null;
         }

         if (this.textures[i] != null) {
            this.textures[i].close();
            this.textures[i] = null;
         }
      }
   }

   public void close() {
      this.closeTextures();

      for (int i = 0; i < this.shadowBuffers.length; i++) {
         if (this.shadowBuffers[i] != null) {
            this.shadowBuffers[i].close();
            this.shadowBuffers[i] = null;
         }
      }

      if (this.gradientBuffer != null) {
         this.gradientBuffer.close();
         this.gradientBuffer = null;
      }

      if (this.vertexBuffer != null) {
         this.vertexBuffer.close();
         this.vertexBuffer = null;
      }

      if (this.shadowData != null) {
         MemoryUtil.memFree(this.shadowData);
         this.shadowData = null;
      }

      if (this.gradientData != null) {
         MemoryUtil.memFree(this.gradientData);
         this.gradientData = null;
      }

      this.textureWidth = 0;
      this.textureHeight = 0;
   }

   public static final class Params {
      public int color = -1;
      public float darkness = 0.55F;
      public boolean glowEnabled = true;
      public float glowRadius = 6.0F;
      public boolean fillEnabled = true;
      public boolean outlineEnabled = true;
      public float outlineWidth = 2.0F;
   }
}
