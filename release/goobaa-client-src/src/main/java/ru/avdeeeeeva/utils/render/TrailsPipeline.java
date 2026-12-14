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
public class TrailsPipeline {
   private static final Identifier PIPELINE_ID = Identifier.of("client", "pipeline/trails");
   private static final Identifier VERTEX_SHADER = Identifier.of("client", "core/trails");
   private static final Identifier FRAGMENT_SHADER = Identifier.of("client", "core/trails");
   private static final BlendFunction REPLACE_BLEND = new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(PIPELINE_ID)
         .withVertexShader(VERTEX_SHADER)
         .withFragmentShader(FRAGMENT_SHADER)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .withUniform("TrailsData", UniformType.UNIFORM_BUFFER)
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
   private static final int BUFFER_SIZE = 2048;
   private static final int MAX_POINTS = 64;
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
      List<? extends TrailsPipeline.PointData> points,
      float distortion,
      float glowIntensity,
      float trailHeight,
      float opacity,
      int colorStart,
      int colorEnd,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      if (target != null && scene != null && depth != null && w > 0 && h > 0 && points != null && points.size() >= 2 && this.var35()) {
         this.var36(w, h);
         if (this.copyTexture != null && this.copyView != null) {
            this.var37(w, h, time, points, distortion, glowIntensity, trailHeight, opacity, colorStart, colorEnd, proj, view, invProj, invView, camPos);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(scene.texture(), this.copyTexture, 0, 0, 0, 0, 0, w, h);
            this.var38(encoder);
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

            try {
               RenderPass renderPass = encoder.createRenderPass(() -> "client:trails_pass", target, OptionalInt.empty());

               try {
                  renderPass.setPipeline(PIPELINE);
                  renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
                  renderPass.bindTexture("SceneSampler", this.copyView, linearSampler);
                  renderPass.bindTexture("DepthSampler", depth, linearSampler);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                  renderPass.setUniform("TrailsData", this.uniformBuffer);
                  renderPass.draw(0, 6);
               } catch (Throwable var26) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var25) {
                        var26.addSuppressed(var25);
                     }
                  }

                  throw var26;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            } catch (Exception var27) {
            }
         }
      }
   }

   private boolean var35() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(2048);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:trails_dummy_vertex", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var36(int w, int h) {
      if (this.copyTexture == null || this.copyW != w || this.copyH != h) {
         if (this.copyView != null) {
            this.copyView.close();
            this.copyView = null;
         }

         if (this.copyTexture != null) {
            this.copyTexture.close();
            this.copyTexture = null;
         }

         this.copyTexture = RenderSystem.getDevice().createTexture(() -> "client:trails_scene_copy", 5, TextureFormat.RGBA8, w, h, 1, 1);
         this.copyView = RenderSystem.getDevice().createTextureView(this.copyTexture);
         this.copyW = w;
         this.copyH = h;
      }
   }

   private void var37(
      int w,
      int h,
      float time,
      List<? extends TrailsPipeline.PointData> points,
      float distortion,
      float glowIntensity,
      float trailHeight,
      float opacity,
      int colorStart,
      int colorEnd,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      this.dataBuffer.clear();
      int count = Math.min(points.size(), 64);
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
      this.dataBuffer.putFloat(glowIntensity);
      this.dataBuffer.putFloat(trailHeight);
      this.dataBuffer.putFloat(opacity);
      this.dataBuffer.putFloat(0.0F);
      this.var39(colorStart);
      this.var39(colorEnd);

      for (int i = 0; i < 64; i++) {
         if (i < count) {
            TrailsPipeline.PointData p = points.get(i);
            Vector3f pos = p.var33();
            this.dataBuffer.putFloat(pos.x());
            this.dataBuffer.putFloat(pos.y());
            this.dataBuffer.putFloat(pos.z());
            this.dataBuffer.putFloat(p.var34());
         } else {
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(0.0F);
            this.dataBuffer.putFloat(0.0F);
         }
      }

      this.dataBuffer.flip();
   }

   private void var39(int argb) {
      this.dataBuffer.putFloat((argb >> 16 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((argb >> 8 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((argb & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((argb >>> 24 & 0xFF) / 255.0F);
   }

   private void var38(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:trails_uniform", 136, size);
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
   public interface PointData {
      Vector3f var33();

      float var34();
   }
}
