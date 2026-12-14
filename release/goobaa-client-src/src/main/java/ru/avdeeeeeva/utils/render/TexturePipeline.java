package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class TexturePipeline implements DrawBatcher.Batched {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/texture");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/texture");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/texture_onetap");
   private static final Identifier ANTIALIASED_FRAGMENT_SHADER = Identifier.of("client", "core/texture_antialiased");
   private static final float FIXED_GUI_SCALE = 2.0F;
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/texture_glow"))
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final RenderPipeline ANTIALIASED_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/texture_antialiased"))
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(ANTIALIASED_FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final int BUFFER_SIZE = 256;
   private static final RenderPipeline LAYER_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/layer_blend"))
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(Identifier.of("client", "core/layer_blend"))
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withSampler("Sampler1")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final int UNIFORM_RING = 64;
   private GpuBuffer[] uniformBuffers;
   private int uniformRingIndex = 0;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private boolean initialized = false;
   private GpuTexture layerBackground;
   private GpuTextureView layerBackgroundView;
   private GpuTexture layerForeground;
   private GpuTextureView layerForegroundView;
   private int layerWidth;
   private int layerHeight;
   private final ArrayList<TexturePipeline.TexDraw> pendingDraws = new ArrayList<>();
   private final Map<GpuTexture, GpuTextureView> textureViewCache = new HashMap<>();

   private void ensureInitialized() {
      if (!this.initialized) {
         this.dataBuffer = MemoryUtil.memAlloc(256);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:texture_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.uniformBuffers = new GpuBuffer[64];
         this.initialized = true;
      }
   }

   private GpuBuffer nextUniformBuffer() {
      GpuBuffer buf = this.uniformBuffers[this.uniformRingIndex];
      if (buf == null) {
         int idx = this.uniformRingIndex;
         buf = RenderSystem.getDevice().createBuffer(() -> "minecraft:texture_uniform_" + idx, 136, 256L);
         this.uniformBuffers[this.uniformRingIndex] = buf;
      }

      this.uniformRingIndex = (this.uniformRingIndex + 1) % 64;
      return buf;
   }

   public void drawGlowTexture(
      Identifier textureId,
      float x,
      float y,
      float width,
      float height,
      float u0,
      float v0,
      float u1,
      float v1,
      int[] colors,
      float[] radii,
      float smoothness,
      float rotation
   ) {
      this.queueDraw(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, rotation, GLOW_PIPELINE, FilterMode.LINEAR);
   }

   public boolean captureLayerBackground() {
      MinecraftClient client = MinecraftClient.getInstance();
      Framebuffer framebuffer = client.getFramebuffer();
      if (framebuffer != null && framebuffer.getColorAttachment() != null) {
         DrawBatcher.flushPending();
         int width = framebuffer.textureWidth;
         int height = framebuffer.textureHeight;
         if (this.layerBackground == null || this.layerWidth != width || this.layerHeight != height) {
            this.closeLayerBackground();
            this.layerBackground = RenderSystem.getDevice().createTexture(() -> "client:layer_background", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.layerBackgroundView = RenderSystem.getDevice().createTextureView(this.layerBackground);
            this.layerForeground = RenderSystem.getDevice().createTexture(() -> "client:layer_foreground", 13, TextureFormat.RGBA8, width, height, 1, 1);
            this.layerForegroundView = RenderSystem.getDevice().createTextureView(this.layerForeground);
            this.layerWidth = width;
            this.layerHeight = height;
         }

         RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(framebuffer.getColorAttachment(), this.layerBackground, 0, 0, 0, 0, 0, width, height);
         return true;
      } else {
         return false;
      }
   }

   public void fadeLayer(float visibility) {
      if (this.layerBackgroundView != null && this.layerForegroundView != null) {
         DrawBatcher.flushPending();
         RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(MinecraftClient.getInstance().getFramebuffer().getColorAttachment(), this.layerForeground, 0, 0, 0, 0, 0, this.layerWidth, this.layerHeight);
         this.ensureInitialized();
         float width = this.layerWidth / 2.0F;
         float height = this.layerHeight / 2.0F;
         int alpha = Math.round((1.0F - Math.max(0.0F, Math.min(1.0F, visibility))) * 255.0F);
         if (alpha > 0) {
            int color = alpha << 24 | 16777215;
            this.prepareUniformData(
               0.0F,
               0.0F,
               width,
               height,
               0.0F,
               1.0F,
               1.0F,
               0.0F,
               width,
               height,
               2.0F,
               new int[]{color, color, color, color},
               new float[]{0.0F, 0.0F, 0.0F, 0.0F},
               0.0F,
               0.0F
            );
            GpuBuffer uniformBuffer = this.nextUniformBuffer();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniformBuffer.slice(0L, this.dataBuffer.remaining()), this.dataBuffer);
            this.pendingDraws.add(new TexturePipeline.TexDraw(LAYER_PIPELINE, this.layerBackgroundView, uniformBuffer, FilterMode.NEAREST));
            DrawBatcher.drawImmediate(this);
         }
      }
   }

   private void closeLayerBackground() {
      if (this.layerForegroundView != null) {
         this.layerForegroundView.close();
      }

      if (this.layerForeground != null) {
         this.layerForeground.close();
      }

      this.layerForegroundView = null;
      this.layerForeground = null;
      if (this.layerBackgroundView != null) {
         this.layerBackgroundView.close();
      }

      if (this.layerBackground != null) {
         this.layerBackground.close();
      }

      this.layerBackgroundView = null;
      this.layerBackground = null;
      this.layerWidth = 0;
      this.layerHeight = 0;
   }

   public void drawTexture(
      Identifier textureId, float x, float y, float width, float height, float u0, float v0, float u1, float v1, int[] colors, float[] radii, float smoothness
   ) {
      this.drawTexture(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, 0.0F);
   }

   public void drawTexture(
      Identifier textureId,
      float x,
      float y,
      float width,
      float height,
      float u0,
      float v0,
      float u1,
      float v1,
      int[] colors,
      float[] radii,
      float smoothness,
      float rotation
   ) {
      this.queueDraw(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, rotation, PIPELINE, FilterMode.LINEAR);
   }

   public void drawAntialiasedTexture(
      Identifier textureId, float x, float y, float width, float height, float u0, float v0, float u1, float v1, int[] colors, float[] radii, float smoothness
   ) {
      this.queueDraw(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, 0.0F, ANTIALIASED_PIPELINE, FilterMode.LINEAR);
   }

   public void drawSharpTexture(
      Identifier textureId, float x, float y, float width, float height, float u0, float v0, float u1, float v1, int[] colors, float[] radii, float smoothness
   ) {
      this.queueDraw(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, 0.0F, PIPELINE, FilterMode.NEAREST);
   }

   private void queueDraw(
      Identifier textureId,
      float x,
      float y,
      float width,
      float height,
      float u0,
      float v0,
      float u1,
      float v1,
      int[] colors,
      float[] radii,
      float smoothness,
      float rotation,
      RenderPipeline pipeline,
      FilterMode filterMode
   ) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.getFramebuffer() != null) {
         AbstractTexture texture = client.getTextureManager().getTexture(textureId);
         if (texture != null) {
            GpuTexture gpuTexture = texture.getGlTexture();
            if (gpuTexture != null) {
               this.ensureInitialized();
               float fixedScreenWidth = client.getWindow().getFramebufferWidth() / 2.0F;
               float fixedScreenHeight = client.getWindow().getFramebufferHeight() / 2.0F;
               this.prepareUniformData(x, y, width, height, u0, v0, u1, v1, fixedScreenWidth, fixedScreenHeight, 2.0F, colors, radii, smoothness, rotation);
               GpuBuffer uniformBuffer = this.nextUniformBuffer();
               RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniformBuffer.slice(0L, this.dataBuffer.remaining()), this.dataBuffer);
               this.pendingDraws.add(new TexturePipeline.TexDraw(pipeline, this.getCachedTextureView(gpuTexture), uniformBuffer, filterMode));
               if (DrawBatcher.isEnabled()) {
                  DrawBatcher.register(this);
                  if (this.pendingDraws.size() >= 64) {
                     DrawBatcher.drawImmediate(this);
                  }
               } else {
                  DrawBatcher.flushPending();
                  DrawBatcher.drawImmediate(this);
               }
            }
         }
      }
   }

   @Override
   public int batchLayer() {
      return 2;
   }

   @Override
   public void uploadBatch(CommandEncoder encoder) {
   }

   @Override
   public void drawBatch(RenderPass pass) {
      if (!this.pendingDraws.isEmpty()) {
         RenderPipeline currentPipeline = null;

         for (TexturePipeline.TexDraw draw : this.pendingDraws) {
            if (!draw.view().isClosed()) {
               if (draw.pipeline() != currentPipeline) {
                  pass.setPipeline(draw.pipeline());
                  pass.setVertexBuffer(0, this.dummyVertexBuffer);
                  currentPipeline = draw.pipeline();
               }

               GpuSampler sampler = RenderSystem.getSamplerCache().get(draw.filterMode());
               pass.bindTexture("Sampler0", draw.view(), sampler);
               if (draw.pipeline() == LAYER_PIPELINE) {
                  pass.bindTexture("Sampler1", this.layerForegroundView, sampler);
               }

               pass.setUniform("TextureData", draw.uniformBuffer());
               pass.draw(0, 6);
            }
         }

         this.pendingDraws.clear();
      }
   }

   @Override
   public void discardBatch() {
      this.pendingDraws.clear();
   }

   public void flush() {
      if (!this.pendingDraws.isEmpty()) {
         DrawBatcher.drawImmediate(this);
      }
   }

   private void prepareUniformData(
      float x,
      float y,
      float w,
      float h,
      float u0,
      float v0,
      float u1,
      float v1,
      float screenWidth,
      float screenHeight,
      float guiScale,
      int[] colors,
      float[] radii,
      float smoothness,
      float rotation
   ) {
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(screenWidth);
      this.dataBuffer.putFloat(screenHeight);
      this.dataBuffer.putFloat(smoothness);
      this.dataBuffer.putFloat(guiScale);
      this.dataBuffer.putFloat(x);
      this.dataBuffer.putFloat(y);
      this.dataBuffer.putFloat(w);
      this.dataBuffer.putFloat(h);
      this.dataBuffer.putFloat(u0);
      this.dataBuffer.putFloat(v0);
      this.dataBuffer.putFloat(u1);
      this.dataBuffer.putFloat(v1);
      this.dataBuffer.putFloat(radii[0]);
      this.dataBuffer.putFloat(radii[1]);
      this.dataBuffer.putFloat(radii[2]);
      this.dataBuffer.putFloat(radii[3]);
      float rotationRadians = (float)Math.toRadians(rotation);
      this.dataBuffer.putFloat(rotationRadians);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);

      for (int i = 0; i < 4; i++) {
         int color = i < colors.length ? colors[i] : colors[colors.length - 1];
         float a = (color >> 24 & 0xFF) / 255.0F;
         float r = (color >> 16 & 0xFF) / 255.0F;
         float g = (color >> 8 & 0xFF) / 255.0F;
         float b = (color & 0xFF) / 255.0F;
         this.dataBuffer.putFloat(r);
         this.dataBuffer.putFloat(g);
         this.dataBuffer.putFloat(b);
         this.dataBuffer.putFloat(a);
      }

      this.dataBuffer.flip();
   }

   private GpuTextureView getCachedTextureView(GpuTexture gpuTexture) {
      GpuTextureView view = this.textureViewCache.get(gpuTexture);
      if (view == null || view.isClosed()) {
         this.textureViewCache.entrySet().removeIf(e -> {
            if (!e.getKey().isClosed() && !e.getValue().isClosed()) {
               return false;
            } else {
               if (!e.getValue().isClosed()) {
                  e.getValue().close();
               }

               return true;
            }
         });
         view = RenderSystem.getDevice().createTextureView(gpuTexture);
         this.textureViewCache.put(gpuTexture, view);
      }

      return view;
   }

   public void close() {
      this.pendingDraws.clear();
      this.closeLayerBackground();

      for (GpuTextureView view : this.textureViewCache.values()) {
         if (!view.isClosed()) {
            view.close();
         }
      }

      this.textureViewCache.clear();
      if (this.uniformBuffers != null) {
         for (GpuBuffer buf : this.uniformBuffers) {
            if (buf != null) {
               buf.close();
            }
         }

         this.uniformBuffers = null;
      }

      this.uniformRingIndex = 0;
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

   @Environment(EnvType.CLIENT)
   private record TexDraw(RenderPipeline pipeline, GpuTextureView view, GpuBuffer uniformBuffer, FilterMode filterMode) {
   }
}
