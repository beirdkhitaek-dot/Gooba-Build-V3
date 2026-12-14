package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class JumpCircleNewPipeline {
   private static final BlendFunction REPLACE_BLEND = new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/jump_circle_new"))
         .withUniform("WorldJumpCircleUniforms", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withVertexShader(Identifier.of("client", "core/jump_circle_new"))
         .withFragmentShader(Identifier.of("client", "core/jump_circle_new"))
         .withBlend(REPLACE_BLEND)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build()
   );
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int MAX_CIRCLES = 16;
   private static final int BUFFER_SIZE = 928;
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private GpuTexture copyTexture;
   private GpuTextureView copyView;
   private int copyW = 0;
   private int copyH = 0;
   private boolean initialized;

   public void render(
      GpuTextureView target,
      GpuTextureView scene,
      GpuTextureView depth,
      int w,
      int h,
      float time,
      List<? extends JumpCircleNewPipeline.RingData> circles,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      if (target != null && scene != null && depth != null && w > 0 && h > 0 && circles != null && !circles.isEmpty() && this.var137()) {
         this.var138(w, h);
         if (this.copyTexture != null && this.copyView != null) {
            this.var139(w, h, time, circles, invProj, invView, camPos);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(scene.texture(), this.copyTexture, 0, 0, 0, 0, 0, w, h);
            this.var140(encoder);
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            GpuSampler nearestSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

            try {
               RenderPass renderPass = encoder.createRenderPass(() -> "client:jump_circles_pass", target, OptionalInt.empty());

               try {
                  renderPass.setPipeline(PIPELINE);
                  renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
                  renderPass.bindTexture("SceneSampler", this.copyView, linearSampler);
                  renderPass.bindTexture("DepthSampler", depth, nearestSampler);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                  renderPass.setUniform("WorldJumpCircleUniforms", this.uniformBuffer);
                  renderPass.draw(0, 6);
               } catch (Throwable var19) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var18) {
                        var19.addSuppressed(var18);
                     }
                  }

                  throw var19;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            } catch (Exception var20) {
            }
         }
      }
   }

   private boolean var137() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(928);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:jump_circles_dummy", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var138(int w, int h) {
      if (this.copyTexture == null || this.copyW != w || this.copyH != h) {
         if (this.copyView != null) {
            this.copyView.close();
            this.copyView = null;
         }

         if (this.copyTexture != null) {
            this.copyTexture.close();
            this.copyTexture = null;
         }

         this.copyTexture = RenderSystem.getDevice().createTexture(() -> "client:jump_circles_scene_copy", 5, TextureFormat.RGBA8, w, h, 1, 1);
         this.copyView = RenderSystem.getDevice().createTextureView(this.copyTexture);
         this.copyW = w;
         this.copyH = h;
      }
   }

   private void var139(int w, int h, float time, List<? extends JumpCircleNewPipeline.RingData> circles, Matrix4f invProj, Matrix4f invView, Vector3f camPos) {
      this.dataBuffer.clear();
      int count = Math.min(circles.size(), 16);
      float[] arr = new float[16];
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
      this.dataBuffer.putFloat(1.0F / w);
      this.dataBuffer.putFloat(1.0F / h);
      this.dataBuffer.putFloat(time);
      this.dataBuffer.putFloat(count);

      for (int i = 0; i < 16; i++) {
         if (i < count) {
            JumpCircleNewPipeline.RingData c = circles.get(i);
            Vec3d origin = c.var130();
            int color = c.var132();
            this.dataBuffer.putFloat((float)origin.x);
            this.dataBuffer.putFloat((float)origin.y);
            this.dataBuffer.putFloat((float)origin.z);
            this.dataBuffer.putFloat(c.var131());
            this.dataBuffer.putFloat((color >> 16 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((color >> 8 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((color & 0xFF) / 255.0F);
            this.dataBuffer.putFloat(c.var133());
            this.dataBuffer.putFloat(c.var134());
            this.dataBuffer.putFloat(c.var135());
            this.dataBuffer.putFloat(c.var136());
            this.dataBuffer.putFloat(1.5F);
         } else {
            for (int j = 0; j < 12; j++) {
               this.dataBuffer.putFloat(0.0F);
            }
         }
      }

      this.dataBuffer.flip();
   }

   private void var140(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:jump_circles_uniform", 136, size);
      }

      encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
   }

   public void close() {
      if (this.uniformBuffer != null) {
         this.uniformBuffer.close();
      }

      if (this.dummyVertexBuffer != null) {
         this.dummyVertexBuffer.close();
      }

      if (this.dataBuffer != null) {
         MemoryUtil.memFree(this.dataBuffer);
      }

      if (this.copyView != null) {
         this.copyView.close();
      }

      if (this.copyTexture != null) {
         this.copyTexture.close();
      }

      this.initialized = false;
   }

   @Environment(EnvType.CLIENT)
   public interface RingData {
      Vec3d var130();

      float var131();

      int var132();

      float var133();

      float var134();

      float var135();

      float var136();
   }
}
