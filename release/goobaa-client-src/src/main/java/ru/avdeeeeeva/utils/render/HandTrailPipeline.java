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
public class HandTrailPipeline {
   private static final BlendFunction REPLACE_BLEND = new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/hand_trail"))
         .withUniform("HandTrailData", UniformType.UNIFORM_BUFFER)
         .withSampler("PrevTrailSampler")
         .withSampler("SceneSampler")
         .withSampler("MaskSampler")
         .withVertexShader(Identifier.of("client", "core/hand_trail"))
         .withFragmentShader(Identifier.of("client", "core/hand/hand_trail"))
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
   private static final int BUFFER_SIZE = 80;
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private GpuTexture[] textures;
   private GpuTextureView[] views;
   private int readIndex;
   private int width;
   private int height;
   private boolean initialized;

   public GpuTextureView update(
      GpuTextureView scene,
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
      float activity,
      float slash,
      float slashDirection,
      float trailFade
   ) {
      if (scene == null || mask == null || w <= 0 || h <= 0) {
         return null;
      } else if (!this.var117()) {
         return null;
      } else {
         this.var118(w, h);
         if (this.views[0] != null && this.views[1] != null) {
            int writeIndex = 1 - this.readIndex;
            this.var121(w, h, time, intensity, r, g, b, a, radius, speed, flameHeight, softness, blurRadius, smoke, activity, slash, slashDirection, trailFade);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            this.var122(encoder);
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

            try {
               RenderPass renderPass = encoder.createRenderPass(() -> "client:hand_trail", this.views[writeIndex], OptionalInt.of(0));

               try {
                  renderPass.setPipeline(PIPELINE);
                  renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
                  renderPass.bindTexture("PrevTrailSampler", this.views[this.readIndex], linearSampler);
                  renderPass.bindTexture("SceneSampler", scene, linearSampler);
                  renderPass.bindTexture("MaskSampler", mask, linearSampler);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                  renderPass.setUniform("HandTrailData", this.uniformBuffer);
                  renderPass.draw(0, 6);
               } catch (Throwable var29) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var28) {
                        var29.addSuppressed(var28);
                     }
                  }

                  throw var29;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            } catch (Exception var301) {
               return null;
            }

            this.readIndex = writeIndex;
            return this.views[this.readIndex];
         } else {
            return null;
         }
      }
   }

   private boolean var117() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(80);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hand_trail_dummy_vertex", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.textures = new GpuTexture[2];
            this.views = new GpuTextureView[2];
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var118(int w, int h) {
      if (this.width != w || this.height != h || this.textures[0] == null || this.textures[1] == null) {
         this.var123();

         for (int i = 0; i < 2; i++) {
            int index = i;
            this.textures[i] = RenderSystem.getDevice().createTexture(() -> "client:hand_trail_" + index, 13, TextureFormat.RGBA8, w, h, 1, 1);
            this.views[i] = RenderSystem.getDevice().createTextureView(this.textures[i]);
         }

         this.width = w;
         this.height = h;
         this.readIndex = 0;
         this.var120();
      }
   }

   public void clear() {
      if (this.views != null && this.views[0] != null && this.views[1] != null) {
         this.var120();
      }
   }

   private void var120() {
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

      for (int i = 0; i < 2; i++) {
         int index = i;
         RenderPass ignored = encoder.createRenderPass(() -> "client:hand_trail_clear_" + index, this.views[i], OptionalInt.of(0));
         if (ignored != null) {
            ignored.close();
         }
      }
   }

   private void var121(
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
      float activity,
      float slash,
      float slashDirection,
      float trailFade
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
      this.dataBuffer.putFloat(trailFade);
      this.dataBuffer.putFloat(slash);
      this.dataBuffer.putFloat(slashDirection);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.flip();
   }

   private void var122(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:hand_trail_uniform", 136, size);
      }

      encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
   }

   private void var123() {
      if (this.views != null) {
         for (int i = 0; i < this.views.length; i++) {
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

      this.width = 0;
      this.height = 0;
   }

   public GpuTexture texture() {
      return this.textures == null ? null : this.textures[this.readIndex];
   }

   public void close() {
      this.var123();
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
