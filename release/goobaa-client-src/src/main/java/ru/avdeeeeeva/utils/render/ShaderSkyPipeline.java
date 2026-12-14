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
import com.mojang.blaze3d.textures.GpuTextureView;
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
public class ShaderSkyPipeline {
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final int BUFFER_SIZE = 64;
   private static final RenderPipeline DRAIN = var45("drain", "sky/drain");
   private static final RenderPipeline NEBULA = var45("nebula", "sky/nebula");
   private static final RenderPipeline PLASMA = var45("plasma", "sky/plasma");
   private static final RenderPipeline AMBIENCE_CAUSTIC = var45("ambience_caustic", "sky/ambience_caustic");
   private static final RenderPipeline RAZLOM = var45("razlom", "sky/razlom");
   private static final RenderPipeline BLOOM = var45("bloom", "sky/bloom");
   private static final RenderPipeline SUMMER = var45("summer_day", "sky/summer_day");
   private static final RenderPipeline BLACK_HOLE = var45("black_hole", "sky/black_hole");
   private static final RenderPipeline AURORA_VEIL = var45("aurora_veil", "sky/aurora_veil");
   private static final RenderPipeline SILK_WAVES = var45("silk_waves", "sky/silk_waves");
   private static final RenderPipeline NEON_PULSE = var45("neon_pulse", "sky/neon_pulse");
   private GpuBuffer uniformBuffer;
   private GpuBuffer dummyVertexBuffer;
   private ByteBuffer dataBuffer;
   private boolean initialized;

   private static RenderPipeline var45(String name, String fragment) {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
            .withLocation(Identifier.of("client", "pipeline/" + name))
            .withUniform("ShaderFogData", UniformType.UNIFORM_BUFFER)
            .withVertexShader(Identifier.of("client", "core/shader_fog"))
            .withFragmentShader(Identifier.of("client", "core/" + fragment))
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.EQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .build()
      );
   }

   public void render(
      GpuTextureView target,
      String mode,
      int w,
      int h,
      float yaw,
      float pitch,
      int color,
      float time,
      float alpha,
      float speed,
      float scale,
      float intensity,
      float fov
   ) {
      if (target != null && w > 0 && h > 0 && this.var46()) {
         RenderPipeline pipeline = switch (mode) {
            case "Nebula" -> NEBULA;
            case "Plasma" -> PLASMA;
            case "AMCS" -> AMBIENCE_CAUSTIC;
            case "Galacties" -> RAZLOM;
            case "Bloom" -> BLOOM;
            case "Summer" -> SUMMER;
            case "Black Hole" -> BLACK_HOLE;
            case "Aurora Veil" -> AURORA_VEIL;
            case "Silk Waves" -> SILK_WAVES;
            case "Neon Pulse" -> NEON_PULSE;
            default -> DRAIN;
         };
         this.var47(w, h, yaw, pitch, color, time, alpha, speed, scale, intensity, fov);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         this.var48(encoder);
         GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
            .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

         try {
            RenderPass renderPass = encoder.createRenderPass(() -> "client:shader_sky", target, OptionalInt.empty());

            try {
               renderPass.setPipeline(pipeline);
               renderPass.setVertexBuffer(0, this.dummyVertexBuffer);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("DynamicTransforms", dynamicTransforms);
               renderPass.setUniform("ShaderFogData", this.uniformBuffer);
               renderPass.draw(0, 6);
            } catch (Throwable var21) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable var20) {
                     var21.addSuppressed(var20);
                  }
               }

               throw var21;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } catch (Exception var22) {
         }
      }
   }

   private boolean var46() {
      if (this.initialized) {
         return true;
      } else {
         try {
            this.dataBuffer = MemoryUtil.memAlloc(64);
            ByteBuffer dummyData = MemoryUtil.memAlloc(4);
            dummyData.putInt(0);
            dummyData.flip();
            this.dummyVertexBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shader_sky_dummy_vertex", 32, dummyData);
            MemoryUtil.memFree(dummyData);
            this.initialized = true;
            return true;
         } catch (Exception var21) {
            return false;
         }
      }
   }

   private void var47(float w, float h, float yaw, float pitch, int color, float time, float alpha, float speed, float scale, float intensity, float fov) {
      this.dataBuffer.clear();
      this.dataBuffer.putFloat(w);
      this.dataBuffer.putFloat(h);
      this.dataBuffer.putFloat(yaw);
      this.dataBuffer.putFloat(pitch);
      this.dataBuffer.putFloat((color >> 16 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((color >> 8 & 0xFF) / 255.0F);
      this.dataBuffer.putFloat((color & 0xFF) / 255.0F);
      this.dataBuffer.putFloat(time);
      this.dataBuffer.putFloat(alpha);
      this.dataBuffer.putFloat(speed);
      this.dataBuffer.putFloat(scale);
      this.dataBuffer.putFloat(intensity);
      this.dataBuffer.putFloat(fov);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.putFloat(0.0F);
      this.dataBuffer.flip();
   }

   private void var48(CommandEncoder encoder) {
      int size = this.dataBuffer.remaining();
      if (this.uniformBuffer == null || this.uniformBuffer.size() < size) {
         if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
         }

         this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "client:shader_sky_uniform", 136, size);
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

      this.initialized = false;
   }
}
