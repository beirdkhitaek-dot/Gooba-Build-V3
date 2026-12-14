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
public class EntityBunkPipeline {
   private static final BlendFunction REPLACE_BLEND = new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/entity_bunk"))
         .withUniform("EntityBunkData", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withVertexShader(Identifier.of("client", "core/hit_fullscreen"))
         .withFragmentShader(Identifier.of("client", "core/hit/entity_bunk"))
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
   private static final int BUFFER_SIZE = 2048;
   private static final int MAX_HITS = 16;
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
      List<? extends EntityBunkPipeline.BunkData> hits,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      if (target != null && scene != null && depth != null && w > 0 && h > 0 && hits != null && !hits.isEmpty() && this.var87()) {
         this.var88(w, h);
         if (this.copyTexture != null && this.copyView != null) {
            this.var89(w, h, time, hits, proj, view, invProj, invView, camPos);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(scene.texture(), this.copyTexture, 0, 0, 0, 0, 0, w, h);
            this.var90(encoder);
            GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

            try {
               RenderPass renderPass = encoder.createRenderPass(() -> "client:entity_bunk_pass", target, OptionalInt.empty());

               try {
                  renderPass.setPipeline(PIPELINE);
                  renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
                  renderPass.bindTexture("SceneSampler", this.copyView, linearSampler);
                  renderPass.bindTexture("DepthSampler", depth, linearSampler);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                  renderPass.setUniform("EntityBunkData", this.uniformBuffer);
                  renderPass.draw(0, 6);
               } catch (Throwable var20) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var19) {
                        var20.addSuppressed(var19);
                     }
                  }

                  throw var20;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            } catch (Exception var21) {
            }
         }
      }
   }

   private boolean var87() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(2048);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:entity_bunk_dummy", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var88(int w, int h) {
      if (this.copyTexture == null || this.copyW != w || this.copyH != h) {
         if (this.copyView != null) {
            this.copyView.close();
            this.copyView = null;
         }

         if (this.copyTexture != null) {
            this.copyTexture.close();
            this.copyTexture = null;
         }

         this.copyTexture = RenderSystem.getDevice().createTexture(() -> "client:entity_bunk_scene_copy", 5, TextureFormat.RGBA8, w, h, 1, 1);
         this.copyView = RenderSystem.getDevice().createTextureView(this.copyTexture);
         this.copyW = w;
         this.copyH = h;
      }
   }

   private void var89(
      int w,
      int h,
      float time,
      List<? extends EntityBunkPipeline.BunkData> hits,
      Matrix4f proj,
      Matrix4f view,
      Matrix4f invProj,
      Matrix4f invView,
      Vector3f camPos
   ) {
      this.dataBuffer.clear();
      int count = Math.min(hits.size(), 16);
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
      this.dataBuffer.putFloat(0.0F);

      for (int i = 0; i < 16; i++) {
         if (i < count) {
            EntityBunkPipeline.BunkData d = hits.get(i);
            Vec3d hp = d.var78();
            Vec3d ec = d.var79();
            int c = d.var85();
            this.dataBuffer.putFloat((float)hp.x);
            this.dataBuffer.putFloat((float)hp.y);
            this.dataBuffer.putFloat((float)hp.z);
            this.dataBuffer.putFloat(d.var81());
            this.dataBuffer.putFloat((float)ec.x);
            this.dataBuffer.putFloat((float)ec.y);
            this.dataBuffer.putFloat((float)ec.z);
            this.dataBuffer.putFloat(d.var80());
            this.dataBuffer.putFloat(d.var82());
            this.dataBuffer.putFloat(d.var83());
            this.dataBuffer.putFloat(d.var84());
            this.dataBuffer.putFloat(d.var86());
            this.dataBuffer.putFloat((c >> 16 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c >> 8 & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c & 0xFF) / 255.0F);
            this.dataBuffer.putFloat((c >>> 24 & 0xFF) / 255.0F);
         } else {
            for (int j = 0; j < 16; j++) {
               this.dataBuffer.putFloat(0.0F);
            }
         }
      }

      this.dataBuffer.flip();
   }

   private void var90(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:entity_bunk_uniform", 136, size);
      }

      encoder.writeToBuffer(this.uniformBuffer.slice(), this.dataBuffer);
   }

   @Environment(EnvType.CLIENT)
   public interface BunkData {
      Vec3d var78();

      Vec3d var79();

      float var80();

      float var81();

      float var82();

      float var83();

      float var84();

      int var85();

      float var86();
   }
}
