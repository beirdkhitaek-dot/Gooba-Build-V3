package ru.avdeeeeeva.utils.render.customsky;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.texture.NativeImage.Format;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CustomSkyRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("Custom Skies");
   public static final int SKY_COUNT = 9;
   private static final int UNIFORM_SIZE = 128;
   private static final RenderPipeline[] PIPELINES = new RenderPipeline[9];
   private final ByteBuffer data = BufferUtils.createByteBuffer(128);
   private GpuBuffer vertices;
   private GpuBuffer uniforms;
   private GpuTexture noiseTex;
   private GpuTextureView noiseView;
   private GpuSampler noiseSampler;
   private GpuTexture atlasTex;
   private GpuTextureView atlasView;
   private GpuSampler atlasSampler;
   private int[] pendingAtlas;

   public static void precompileAll() {
      GpuDevice device;
      try {
         device = RenderSystem.getDevice();
      } catch (Throwable var7) {
         return;
      }

      for (RenderPipeline pipeline : PIPELINES) {
         try {
            if (!device.precompilePipeline(pipeline).isValid()) {
               LOG.warn("Custom Sky: shader {} failed to compile", pipeline.getLocation());
            }
         } catch (Throwable var6) {
            LOG.warn("Custom Sky: couldn't precompile {}", pipeline.getLocation(), var6);
         }
      }
   }

   public synchronized void setAtlas(int[] argb) {
      this.pendingAtlas = argb;
   }

   private synchronized int[] takePendingAtlas() {
      int[] p = this.pendingAtlas;
      this.pendingAtlas = null;
      return p;
   }

   public void render(
      GpuTextureView target,
      Matrix4f invViewProj,
      float time,
      int sky,
      float alpha,
      float brightness,
      int octaves,
      boolean meteors,
      boolean ships,
      float starDensity,
      boolean comets,
      float rotation,
      float shipTime,
      float meteorTime,
      boolean satellites,
      boolean slimArms,
      boolean skinEvent,
      float rocketTime,
      float rocketHeading
   ) {
      GpuDevice device = RenderSystem.getDevice();
      CommandEncoder encoder = device.createCommandEncoder();
      if (this.vertices == null) {
         ByteBuffer tri = BufferUtils.createByteBuffer(36);
         tri.asFloatBuffer().put(new float[]{-1.0F, -1.0F, 0.0F, 3.0F, -1.0F, 0.0F, -1.0F, 3.0F, 0.0F});
         this.vertices = device.createBuffer(() -> "Custom Skies vertices", 32, tri);
      }

      if (this.uniforms == null) {
         this.uniforms = device.createBuffer(() -> "Custom Skies uniforms", 136, 128L);
      }

      if (this.noiseTex == null) {
         this.noiseTex = device.createTexture("Custom Skies noise", 15, TextureFormat.RGBA8, 256, 256, 1, 1);
         this.noiseView = device.createTextureView(this.noiseTex);
         this.noiseSampler = RenderSystem.getSamplerCache().get(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, false);
         upload(encoder, this.noiseTex, SkyAtlas.noise(), 256, 256);
      }

      if (this.atlasTex == null) {
         this.atlasTex = device.createTexture("Custom Skies atlas", 15, TextureFormat.RGBA8, 256, 128, 1, 1);
         this.atlasView = device.createTextureView(this.atlasTex);
         this.atlasSampler = RenderSystem.getSamplerCache()
            .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, false);
         if (this.pendingAtlas == null) {
            this.setAtlas(SkyAtlas.build(null, "", ""));
         }
      }

      int[] atlas = this.takePendingAtlas();
      if (atlas != null) {
         upload(encoder, this.atlasTex, atlas, 256, 128);
      }

      this.data.clear();
      invViewProj.get(0, this.data);
      this.data.putFloat(64, time).putFloat(68, alpha).putFloat(72, brightness).putFloat(76, octaves);
      this.data.putFloat(80, meteors ? 1.0F : 0.0F).putFloat(84, ships ? 1.0F : 0.0F).putFloat(88, starDensity).putFloat(92, comets ? 1.0F : 0.0F);
      this.data.putFloat(96, rotation).putFloat(100, shipTime).putFloat(104, meteorTime).putFloat(108, satellites ? 1.0F : 0.0F);
      this.data.putFloat(112, slimArms ? 1.0F : 0.0F).putFloat(116, skinEvent ? 1.0F : 0.0F).putFloat(120, rocketTime).putFloat(124, rocketHeading);
      this.data.position(0).limit(128);
      encoder.writeToBuffer(this.uniforms.slice(), this.data);
      RenderPass pass = encoder.createRenderPass(() -> "Custom Skies", target, OptionalInt.empty());

      try {
         pass.setPipeline(PIPELINES[Math.floorMod(sky, 9)]);
         pass.setUniform("SkyData", this.uniforms);
         pass.bindTexture("NoiseTex", this.noiseView, this.noiseSampler);
         pass.bindTexture("SkinAtlas", this.atlasView, this.atlasSampler);
         pass.setVertexBuffer(0, this.vertices);
         pass.draw(0, 3);
      } catch (Throwable var27) {
         if (pass != null) {
            try {
               pass.close();
            } catch (Throwable var26) {
               var27.addSuppressed(var26);
            }
         }

         throw var27;
      }

      if (pass != null) {
         pass.close();
      }
   }

   private static void upload(CommandEncoder encoder, GpuTexture texture, int[] argb, int width, int height) {
      NativeImage image = new NativeImage(Format.RGBA, width, height, false);

      try {
         for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
               image.setColorArgb(x, y, argb[y * width + x]);
            }
         }

         encoder.writeToTexture(texture, image);
      } catch (Throwable var91) {
         try {
            image.close();
         } catch (Throwable var81) {
            var91.addSuppressed(var81);
         }

         throw var91;
      }

      image.close();
   }

   static {
      for (int i = 0; i < 9; i++) {
         PIPELINES[i] = RenderPipeline.builder(new Snippet[0])
            .withLocation(Identifier.of("client", "pipeline/custom_sky_" + i))
            .withVertexShader(Identifier.of("client", "core/custom_sky"))
            .withFragmentShader(Identifier.of("client", "core/custom_sky"))
            .withShaderDefine("SKY", i)
            .withUniform("SkyData", UniformType.UNIFORM_BUFFER)
            .withSampler("NoiseTex")
            .withSampler("SkinAtlas")
            .withVertexFormat(VertexFormats.POSITION, DrawMode.TRIANGLES)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withCull(false)
            .build();
      }
   }
}
