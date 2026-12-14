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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public class JumpCirclePipeline {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/jump_circle");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/jump_circle");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/jump_circle");
   private static final BlendFunction REPLACE_BLEND = new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("JumpCircleData", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withBlend(REPLACE_BLEND)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .build()
   );
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int BUFFER_SIZE = 768;
   private static final int MAX_ENTRIES = 8;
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
      List<? extends JumpCirclePipeline.CircleData> circles,
      float distortion,
      boolean showStars,
      int shaderStyle,
      float edgeBrightness,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      if (target != null && scene != null && depth != null && w > 0 && h > 0 && circles != null && !circles.isEmpty() && this.var7()) {
         this.var8(w, h);
         if (this.copyTexture != null && this.copyView != null) {
            this.var9(w, h, time, circles, distortion, showStars, shaderStyle, edgeBrightness, proj, view, invProj, invView, camPos);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(scene.texture(), this.copyTexture, 0, 0, 0, 0, 0, w, h);
            this.var10(encoder);
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

            try {
               RenderPass renderPass = encoder.createRenderPass(() -> "client:jump_circle_pass", target, OptionalInt.empty());

               try {
                  renderPass.setPipeline(PIPELINE);
                  renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
                  renderPass.bindTexture("SceneSampler", this.copyView, linearSampler);
                  renderPass.bindTexture("DepthSampler", depth, linearSampler);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                  renderPass.setUniform("JumpCircleData", this.uniformBuffer);
                  renderPass.draw(0, 6);
               } catch (Throwable var24) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var23) {
                        var24.addSuppressed(var23);
                     }
                  }

                  throw var24;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            } catch (Exception var25) {
            }
         }
      }
   }

   private boolean var7() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(768);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:jump_circle_dummy_vertex", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var8(int w, int h) {
      if (this.copyTexture == null || this.copyW != w || this.copyH != h) {
         if (this.copyView != null) {
            this.copyView.close();
            this.copyView = null;
         }

         if (this.copyTexture != null) {
            this.copyTexture.close();
            this.copyTexture = null;
         }

         this.copyTexture = RenderSystem.getDevice().createTexture(() -> "client:jump_circle_scene_copy", 5, TextureFormat.RGBA8, w, h, 1, 1);
         this.copyView = RenderSystem.getDevice().createTextureView(this.copyTexture);
         this.copyW = w;
         this.copyH = h;
      }
   }

   private void var9(
      int w,
      int h,
      float time,
      List<? extends JumpCirclePipeline.CircleData> circles,
      float distortion,
      boolean showStars,
      int shaderStyle,
      float edgeBrightness,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      this.dataBuffer.clear();
      int count = Math.min(circles.size(), 8);
      this.dataBuffer.putFloat(w);
      this.dataBuffer.putFloat(h);
      this.dataBuffer.putFloat(time);
      this.dataBuffer.putFloat(count);
      float[] arr = new float[16];
      proj.get(arr);

      for (float f : arr) {
         this.dataBuffer.putFloat(f);
      }

      view.get(arr);

      for (float f : arr) {
         this.dataBuffer.putFloat(f);
      }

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
      this.dataBuffer.putFloat(distortion);
      this.dataBuffer.putFloat(showStars ? 1.0F : 0.0F);
      this.dataBuffer.putFloat(shaderStyle);
      this.dataBuffer.putFloat(edgeBrightness);
      this.dataBuffer.putFloat(0.0F);

      for (int i = 0; i < 8; i++) {
         if (i < count) {
            JumpCirclePipeline.CircleData c = circles.get(i);
            Vector3f pos = c.var1();
            int c1 = c.var3();
            int c2 = c.var4();
            this.dataBuffer.putFloat(pos.x());
            this.dataBuffer.putFloat(pos.y());
            this.dataBuffer.putFloat(pos.z());
            this.dataBuffer.putFloat(c.var2());
            this.dataBuffer.putFloat((c1 >> 16 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c1 >> 8 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c1 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat(c.var5());
            this.dataBuffer.putFloat((c2 >> 16 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c2 >> 8 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c2 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat(c.var6());
         } else {
            for (int j = 0; j < 12; j++) {
               this.dataBuffer.putFloat(0.0F);
            }
         }
      }

      this.dataBuffer.flip();
   }

   private void var10(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:jump_circle_uniform", 136, size);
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
   public interface CircleData {
      Vector3f var1();

      float var2();

      int var3();

      int var4();

      float var5();

      float var6();
   }
}
