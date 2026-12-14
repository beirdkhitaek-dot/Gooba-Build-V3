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
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class ClickGuiDotsPipeline {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/clickgui_dots");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/clickgui_dots");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/clickgui_dots");
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final float FIXED_GUI_SCALE = 2.0F;
   private static final int BUFFER_SIZE = 80;
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("ClickGuiDotsData", UniformType.UNIFORM_BUFFER)
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private boolean initialized;

   private void ensureInitialized() {
      if (!this.initialized) {
         this.dataBuffer = MemoryUtil.memAlloc(80);
         ByteBuffer dummyData = MemoryUtil.memAlloc(4);
         dummyData.putInt(0);
         dummyData.flip();
         this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:clickgui_dots_dummy_vertex", 32, dummyData);
         MemoryUtil.memFree(dummyData);
         this.initialized = true;
      }
   }

   public void draw(float mouseX, float mouseY, float alpha, int primaryColor, int secondaryColor) {
      if (!(alpha <= 0.01F)) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.getFramebuffer() != null) {
            this.ensureInitialized();
            DrawBatcher.flushPending();
            int framebufferWidth = client.getWindow().getFramebufferWidth();
            int framebufferHeight = client.getWindow().getFramebufferHeight();
            float fixedScreenWidth = framebufferWidth / 2.0F;
            float fixedScreenHeight = framebufferHeight / 2.0F;
            this.dataBuffer.clear();
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(fixedScreenWidth);
            this.dataBuffer.putFloat(fixedScreenHeight);
            this.dataBuffer.putFloat(fixedScreenWidth);
            this.dataBuffer.putFloat(fixedScreenHeight);
            this.dataBuffer.putFloat(2.0F);
            this.dataBuffer.putFloat(alpha);
            this.dataBuffer.putFloat(mouseX);
            this.dataBuffer.putFloat(mouseY);
            this.dataBuffer.putFloat((float)(System.currentTimeMillis() % 100000L) / 1000.0F);
            this.dataBuffer.putFloat(0.0F);
            this.putColor(primaryColor, alpha);
            this.putColor(secondaryColor, alpha);
            this.dataBuffer.flip();
            this.uploadAndDraw(client);
         }
      }
   }

   private void putColor(int color, float alphaMul) {
      this.dataBuffer.putFloat((color >> 16 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((color >> 8 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((color & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((color >> 24 & 0xFF) / 255.0F * alphaMul);
   }

   private void uploadAndDraw(MinecraftClient client) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:clickgui_dots_uniform", 136, size);
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
      GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
         .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
      RenderPass renderPass = encoder.createRenderPass(
         () -> "client:clickgui_dots_pass",
         client.getFramebuffer().getColorAttachmentView(),
         OptionalInt.empty(),
         client.getFramebuffer().getDepthAttachmentView(),
         OptionalDouble.empty()
      );

      try {
         renderPass.setPipeline(PIPELINE);
         renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
         RenderSystem.bindDefaultUniforms(renderPass);
         renderPass.setUniform("DynamicTransforms", dynamicTransforms);
         renderPass.setUniform("ClickGuiDotsData", this.uniformBuffer);
         renderPass.draw(0, 6);
      } catch (Throwable var9) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable var8) {
               var9.addSuppressed(var8);
            }
         }

         throw var9;
      }

      if (renderPass != null) {
         renderPass.close();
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

      this.initialized = false;
   }
}
