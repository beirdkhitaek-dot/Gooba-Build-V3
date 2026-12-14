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
public class HandFirePipeline {
   private static final BlendFunction REPLACE_BLEND = new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/hand_fire"))
         .withUniform("HandFireData", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("BlurSampler")
         .withSampler("MaskSampler")
         .withVertexShader(Identifier.of("client", "core/hand_fire"))
         .withFragmentShader(Identifier.of("client", "core/hand/hand_fire"))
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
   private static final int BUFFER_SIZE = 64;
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private boolean initialized;

   public void composite(
      GpuTextureView target,
      GpuTextureView scene,
      GpuTextureView smokeView,
      GpuTextureView mask,
      int w,
      int h,
      float time,
      float intensity,
      float r,
      float g,
      float b,
      float a,
      float radius,
      float speed,
      float flameHeight,
      float softness,
      float blurRadius,
      float smoke,
      float activity
   ) {
      if (target != null && scene != null && smokeView != null && mask != null && w > 0 && h > 0 && this.var111()) {
         this.var112(w, h, time, intensity, r, g, b, a, radius, speed, flameHeight, softness, blurRadius, smoke, activity);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         this.var113(encoder);
         GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
         GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

         try {
            RenderPass renderPass = encoder.createRenderPass(() -> "client:hand_fire", target, OptionalInt.empty());

            try {
               renderPass.setPipeline(PIPELINE);
               renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
               renderPass.bindTexture("SceneSampler", scene, linearSampler);
               renderPass.bindTexture("BlurSampler", smokeView, linearSampler);
               renderPass.bindTexture("MaskSampler", mask, linearSampler);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("DynamicTransforms", dynamicTransforms);
               renderPass.setUniform("HandFireData", this.uniformBuffer);
               renderPass.draw(0, 6);
            } catch (Throwable var27) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable var26) {
                     var27.addSuppressed(var26);
                  }
               }

               throw var27;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } catch (Exception var28) {
         }
      }
   }

   private boolean var111() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(64);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hand_fire_dummy_vertex", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var112(
      int w,
      int h,
      float time,
      float intensity,
      float r,
      float g,
      float b,
      float a,
      float radius,
      float speed,
      float flameHeight,
      float softness,
      float blurRadius,
      float smoke,
      float activity
   ) {
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(w);
      this.dataBuffer.putFloat(h);
      this.dataBuffer.putFloat(time);
      this.dataBuffer.putFloat(intensity);
      this.dataBuffer.putFloat(r);
      this.dataBuffer.putFloat(g);
      this.dataBuffer.putFloat(b);
      this.dataBuffer.putFloat(a);
      this.dataBuffer.putFloat(radius);
      this.dataBuffer.putFloat(speed);
      this.dataBuffer.putFloat(flameHeight);
      this.dataBuffer.putFloat(softness);
      this.dataBuffer.putFloat(blurRadius);
      this.dataBuffer.putFloat(smoke);
      this.dataBuffer.putFloat(activity);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.flip();
   }

   private void var113(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hand_fire_uniform", 136, size);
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
