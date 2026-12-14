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
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.system.MemoryUtil;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class BlurPipeline implements DrawBatcher.Batched {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/blur");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/blur");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/blur");
   private static final float FIXED_GUI_SCALE = 2.0F;
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final int BUFFER_SIZE = 128;
   private static final int UNIFORM_RING = 64;
   private GpuBuffer[] uniformBuffers;
   private GpuBuffer sweepUniformBuffer;
   private int uniformRingIndex = 0;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private boolean initialized = false;
   private final ArrayList<GpuBuffer> pendingDraws = new ArrayList<>();
   private final ArrayList<GpuBuffer> pendingSweepDraws = new ArrayList<>();
   private final DrawBatcher.Batched sweepBatch = new DrawBatcher.Batched() {
      @Override
      public int batchLayer() {
         return 1;
      }

      @Override
      public void uploadBatch(CommandEncoder encoder) {
      }

      @Override
      public void drawBatch(RenderPass pass) {
         BlurPipeline.this.drawPending(pass, BlurPipeline.this.pendingSweepDraws);
      }

      @Override
      public void discardBatch() {
         BlurPipeline.this.pendingSweepDraws.clear();
      }
   };

   private int getFixedScaledWidth() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client != null && client.getWindow() != null ? (int)Math.ceil(client.getWindow().getFramebufferWidth() / 2.0) : 960;
   }

   private int getFixedScaledHeight() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client != null && client.getWindow() != null ? (int)Math.ceil(client.getWindow().getFramebufferHeight() / 2.0) : 540;
   }

   private void ensureInitialized() {
      if (!this.initialized) {
         this.dataBuffer = MemoryUtil.memAlloc(128);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:blur_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.uniformBuffers = new GpuBuffer[64];
         this.initialized = true;
      }
   }

   private GpuBuffer nextUniformBuffer() {
      GpuBuffer buf = this.uniformBuffers[this.uniformRingIndex];
      if (buf == null) {
         int idx = this.uniformRingIndex;
         buf = RenderSystem.getDevice().createBuffer(() -> "client:blur_uniform_" + idx, 136, 128L);
         this.uniformBuffers[this.uniformRingIndex] = buf;
      }

      this.uniformRingIndex = (this.uniformRingIndex + 1) % 64;
      return buf;
   }

   public void drawBlur(float x, float y, float width, float height, float radius, float[] radii, int color) {
      this.drawBlur(x, y, width, height, radius, radii, color, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F);
   }

   public void drawBlur(float x, float y, float width, float height, float radius, float[] radii, int color, float lightSweep) {
      this.drawBlur(x, y, width, height, radius, radii, color, 0.0F, 0.0F, 0.0F, 0.0F, lightSweep, 0.0F);
   }

   public void drawGlassBlur(
      float x, float y, float width, float height, float alpha, float[] radii, int tintColor, float distortion, float waveSize, float edgeLight, float shine
   ) {
      this.drawBlur(x, y, width, height, alpha, radii, tintColor, distortion, waveSize, edgeLight, shine, -1.0F, 0.0F);
   }

   public void drawGlassBlur(
      float x,
      float y,
      float width,
      float height,
      float alpha,
      float[] radii,
      int tintColor,
      float distortion,
      float waveSize,
      float edgeLight,
      float shine,
      float lightSweep
   ) {
      this.drawBlur(x, y, width, height, alpha, radii, tintColor, distortion, waveSize, edgeLight, shine, lightSweep, 0.0F);
   }

   public void drawLightSweep(float x, float y, float width, float height, float alpha, float[] radii, float lightSweep) {
      this.drawBlur(x, y, width, height, alpha, radii, 0, 0.0F, 0.0F, 0.0F, 0.0F, lightSweep, 1.0F);
   }

   public void drawTintedBlur(float x, float y, float width, float height, float alpha, float[] radii, int color, float tintMix) {
      if (!(width <= 0.0F) && !(height <= 0.0F) && !(alpha <= 0.0F) && color >>> 24 != 0) {
         if (!ScreenBlur.isReady()) {
            Client.get().render2D().getRectPipeline().drawRect(x, y, width, height, ColorUtil.solid(ColorUtil.applyOpacity(color, alpha)), radii);
         } else {
            this.drawBlur(x, y, width, height, alpha, radii, color, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, Math.max(0.0F, Math.min(1.0F, tintMix)));
         }
      }
   }

   private void drawBlur(
      float x,
      float y,
      float width,
      float height,
      float radius,
      float[] radii,
      int color,
      float distortion,
      float waveSize,
      float edgeLight,
      float shine,
      float lightSweep,
      float lightSweepOnly
   ) {
      this.drawBlur(x, y, width, height, radius, radii, color, distortion, waveSize, edgeLight, shine, lightSweep, lightSweepOnly, -1.0F);
   }

   private void drawBlur(
      float x,
      float y,
      float width,
      float height,
      float radius,
      float[] radii,
      int color,
      float distortion,
      float waveSize,
      float edgeLight,
      float shine,
      float lightSweep,
      float lightSweepOnly,
      float tintMix
   ) {
      ScreenBlur.markUsed();
      if (ScreenBlur.isReady()) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.getFramebuffer() != null) {
            this.ensureInitialized();
            int fbWidth = ScreenBlur.getCachedWidth();
            int fbHeight = ScreenBlur.getCachedHeight();
            int fixedScreenWidth = this.getFixedScaledWidth();
            int fixedScreenHeight = this.getFixedScaledHeight();
            this.prepareUniformData(
               x,
               y,
               width,
               height,
               fixedScreenWidth,
               fixedScreenHeight,
               fbWidth,
               fbHeight,
               2.0F,
               radius,
               radii,
               color,
               distortion,
               waveSize,
               edgeLight,
               shine,
               lightSweep,
               lightSweepOnly,
               tintMix
            );
            GpuBuffer uniformBuffer;
            if (lightSweepOnly > 0.5F) {
               if (this.sweepUniformBuffer == null) {
                  this.sweepUniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:blur_sweep_uniform", 136, 128L);
               }

               uniformBuffer = this.sweepUniformBuffer;
            } else {
               uniformBuffer = this.nextUniformBuffer();
            }

            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniformBuffer.slice(0L, this.dataBuffer.remaining()), this.dataBuffer);
            if (lightSweepOnly > 0.5F) {
               this.pendingSweepDraws.add(uniformBuffer);
               if (DrawBatcher.isEnabled()) {
                  DrawBatcher.register(this.sweepBatch);
               } else {
                  DrawBatcher.flushPending();
                  DrawBatcher.drawImmediate(this.sweepBatch);
               }
            } else {
               this.pendingDraws.add(uniformBuffer);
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
      return -1;
   }

   @Override
   public void uploadBatch(CommandEncoder encoder) {
   }

   @Override
   public void drawBatch(RenderPass pass) {
      this.drawPending(pass, this.pendingDraws);
   }

   private void drawPending(RenderPass pass, ArrayList<GpuBuffer> draws) {
      if (!draws.isEmpty()) {
         if (!ScreenBlur.isReady()) {
            draws.clear();
         } else {
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, this.dummyVertexBuffer);
            pass.bindTexture("Sampler0", ScreenBlur.getBlurredView(), sampler);

            for (GpuBuffer uniformBuffer : draws) {
               pass.setUniform("BlurData", uniformBuffer);
               pass.draw(0, 6);
            }

            draws.clear();
         }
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

      if (!this.pendingSweepDraws.isEmpty()) {
         DrawBatcher.drawImmediate(this.sweepBatch);
      }
   }

   private void prepareUniformData(
      float x,
      float y,
      float width,
      float height,
      float screenWidth,
      float screenHeight,
      int fbWidth,
      int fbHeight,
      float guiScale,
      float blurRadius,
      float[] radii,
      int color,
      float distortion,
      float waveSize,
      float edgeLight,
      float shine,
      float lightSweep,
      float lightSweepOnly,
      float tintMix
   ) {
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(x);
      this.dataBuffer.putFloat(y);
      this.dataBuffer.putFloat(width);
      this.dataBuffer.putFloat(height);
      this.dataBuffer.putFloat(screenWidth);
      this.dataBuffer.putFloat(screenHeight);
      this.dataBuffer.putFloat(guiScale);
      this.dataBuffer.putFloat(blurRadius);
      this.dataBuffer.putFloat(fbWidth);
      this.dataBuffer.putFloat(fbHeight);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(radii[0]);
      this.dataBuffer.putFloat(radii[1]);
      this.dataBuffer.putFloat(radii[2]);
      this.dataBuffer.putFloat(radii[3]);
      float a = (color >> 24 & 0xFF) / 255.0F;
      float r = (color >> 16 & 0xFF) / 255.0F;
      float g = (color >> 8 & 0xFF) / 255.0F;
      float b = (color & 0xFF) / 255.0F;
      this.dataBuffer.putFloat(r);
      this.dataBuffer.putFloat(g);
      this.dataBuffer.putFloat(b);
      this.dataBuffer.putFloat(a);
      this.dataBuffer.putFloat(Math.max(0.0F, distortion));
      this.dataBuffer.putFloat(Math.max(0.0F, waveSize));
      this.dataBuffer.putFloat(Math.max(0.0F, edgeLight));
      this.dataBuffer.putFloat(Math.max(0.0F, shine));
      this.dataBuffer.putFloat(lightSweep);
      this.dataBuffer.putFloat(0.5F);
      this.dataBuffer.putFloat(lightSweepOnly);
      this.dataBuffer.putFloat(tintMix);
      this.dataBuffer.flip();
   }

   public void close() {
      this.pendingDraws.clear();
      this.pendingSweepDraws.clear();
      if (this.uniformBuffers != null) {
         for (GpuBuffer buf : this.uniformBuffers) {
            if (buf != null) {
               buf.close();
            }
         }

         this.uniformBuffers = null;
      }

      if (this.sweepUniformBuffer != null) {
         this.sweepUniformBuffer.close();
         this.sweepUniformBuffer = null;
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
}
