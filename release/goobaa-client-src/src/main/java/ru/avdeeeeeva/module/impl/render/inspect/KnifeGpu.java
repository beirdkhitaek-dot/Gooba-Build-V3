package ru.avdeeeeeva.module.impl.render.inspect;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class KnifeGpu {
   static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("goobaa", "pipeline/knife"))
         .withVertexShader(Identifier.of("goobaa", "core/knife"))
         .withFragmentShader(Identifier.of("goobaa", "core/knife"))
         .withSampler("Sampler0")
         .withSampler("Sampler1")
         .withSampler("Sampler2")
         .withSampler("Sampler3")
         .withSampler("Sampler4")
         .withSampler("Sampler5")
         .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.TRIANGLES)
         .withCull(false)
         .build()
   );
   private static final Identifier WHITE = Identifier.of("goobaa", "textures/misc/white.png");
   private static final Identifier FLAT_NORMAL = Identifier.of("goobaa", "textures/misc/flat_normal.png");
   private static final Identifier GLINT = Identifier.of("minecraft", "textures/misc/enchanted_glint_item.png");
   private static final List<KnifeGpu.Draw> QUEUE = new ArrayList<>();
   private static final Matrix4f MODEL_VIEW = new Matrix4f();
   private static final Matrix4f PARAMS = new Matrix4f();
   private static final Vector4f COLOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f OFFSET = new Vector3f();
   private static final long START = System.nanoTime();
   static boolean inFront;
   public static long drawn;
   private static boolean hideBlade;
   private static boolean keepQueue;
   public static long flushNanos;
   public static long passNanos;

   private KnifeGpu() {
   }

   static void queue(KnifeGpu.Draw draw) {
      draw.pose.mulLocal(RenderSystem.getModelViewMatrix());
      QUEUE.add(draw);
   }

   static boolean hasQueued() {
      return !QUEUE.isEmpty();
   }

   public static void flush() {
      if (!QUEUE.isEmpty()) {
         long t0 = System.nanoTime();

         try {
            flushQueue();
         } finally {
            flushNanos = flushNanos + (System.nanoTime() - t0);
         }
      }
   }

   static void flushWithoutBlades() {
      if (!QUEUE.isEmpty()) {
         hideBlade = true;
         keepQueue = true;

         try {
            flushQueue();
         } finally {
            hideBlade = false;
            keepQueue = false;
         }
      }
   }

   private static void flushQueue() {
      MinecraftClient mc = MinecraftClient.getInstance();
      Framebuffer framebuffer = mc.getFramebuffer();
      GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : framebuffer.getColorAttachmentView();
      GpuTextureView depth = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : framebuffer.getDepthAttachmentView();
      TextureManager textures = mc.getTextureManager();
      GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      GpuSampler repeat = RenderSystem.getSamplerCache().get(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, false);
      AbstractTexture white = textures.getTexture(WHITE);
      AbstractTexture flat = textures.getTexture(FLAT_NORMAL);
      AbstractTexture glint = textures.getTexture(GLINT);
      AbstractTexture pattern = textures.getTexture(CsgoKnifePattern.ID);
      GpuTextureView lightmap = mc.gameRenderer.getLightmapTextureManager().getGlTextureView();
      float time = (float)(System.nanoTime() - START) / 1.0E9F;
      int n = QUEUE.size();
      AbstractTexture[] bases = new AbstractTexture[n];
      AbstractTexture[] orms = new AbstractTexture[n];
      AbstractTexture[] normals = new AbstractTexture[n];

      for (int i = 0; i < n; i++) {
         GpuMesh m = QUEUE.get(i).mesh;
         bases[i] = m.base != null ? textures.getTexture(m.base) : pattern;
         orms[i] = m.orm != null ? textures.getTexture(m.orm) : white;
         normals[i] = m.normal != null ? textures.getTexture(m.normal) : flat;
         m.vbo();
         m.ibo();
      }

      GpuBufferSlice[] slices = new GpuBufferSlice[n];

      for (int i = 0; i < n; i++) {
         KnifeGpu.Draw d = QUEUE.get(i);
         GpuMesh m = d.mesh;
         MODEL_VIEW.set(d.pose);
         int block = d.light & 65535;
         int sky = d.light >>> 16 & 65535;
         float len = Math.max(1.0F, m.shineTo - m.shineFrom);
         boolean inlay = d.inlay && m.gripCode > 0.0F && d.gripColor != 0 && !Float.isNaN(m.stripeA0);
         float bA0 = m.screwL;
         float bA1 = m.screwW;
         boolean rings = !inlay && m.ringCode > 0.0F && d.gripColor != 0 && (d.inlay || d.gripStyle > 0);
         PARAMS.set(
            inlay ? m.stripeA0 : d.shineAt,
            d.shineGain,
            inlay ? m.stripeA1 : d.shineTail,
            m.shineFrom,
            inlay ? m.faceMid : len,
            inlay ? bA0 : d.halo,
            (d.glint ? 1.0F : 0.0F) + (hideBlade ? 10.0F : 0.0F),
            time,
            (d.glowColor >> 16 & 0xFF) / 255.0F,
            (d.glowColor >> 8 & 0xFF) / 255.0F,
            (d.glowColor & 0xFF) / 255.0F,
            m.orm != null ? 1.0F : 0.0F,
            m.normal != null ? 1.0F : 0.0F,
            block / 16.0F,
            sky / 16.0F,
            d.finish ? (CsgoKnifeMesh.chromeFinish ? 3.0F : 1.0F) : (m.base == null ? 2.0F : 0.0F)
         );
         int gc = d.gripColor;
         COLOR.set((gc >> 16 & 0xFF) / 255.0F, (gc >> 8 & 0xFF) / 255.0F, (gc & 0xFF) / 255.0F, gc == 0 ? 0.0F : 1.0F);
         if (inlay) {
            COLOR.set((gc >> 16 & 0xFF) / 255.0F, m.curve2, m.gripHalf, 1.0F);
         }

         if (inlay) {
            OFFSET.set(m.gripCode * 10.0F + bA1 + 2.0F + (m.outerSign < 0.0F ? 4.0F : 0.0F), m.curve0, m.curve1);
         } else if (rings) {
            int style = d.inlay ? 0 : d.gripStyle;
            OFFSET.set(
               style * 1000.0F + (style > 0 ? m.ringW * 200.0F : 0.0F) + (m.ringCode + 12.0F) * 10.0F + (m.pommelAtMax ? 1.0F : 0.0F) + 2.0F,
               m.gripFrom,
               m.gripTo
            );
            float grey = ((gc >> 16 & 0xFF) * 0.299F + (gc >> 8 & 0xFF) * 0.587F + (gc & 0xFF) * 0.114F) / 255.0F;
            COLOR.set((float)Math.floor(Math.min(m.gripHalf, 0.4F) * 2000.0F) + Math.min(grey, 0.999F), m.curve0, m.curve1, 1000.0F + m.curve2);
         } else {
            OFFSET.set(0.0F, 0.0F, 0.0F);
         }

         slices[i] = RenderSystem.getDynamicUniforms().write(MODEL_VIEW, COLOR, OFFSET, PARAMS);
      }

      long tPass = System.nanoTime();

      try {
         RenderPass pass = RenderSystem.getDevice()
            .createCommandEncoder()
            .createRenderPass(() -> "Goobaa knives", color, OptionalInt.empty(), depth, inFront ? OptionalDouble.of(1.0) : OptionalDouble.empty());

         try {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler2", lightmap, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("Sampler4", pattern.getGlTextureView(), linear);
            pass.bindTexture("Sampler5", glint.getGlTextureView(), repeat);

            for (int i = 0; i < n; i++) {
               KnifeGpu.Draw dx = QUEUE.get(i);
               GpuMesh mx = dx.mesh;
               pass.bindTexture("Sampler0", bases[i].getGlTextureView(), linear);
               pass.bindTexture("Sampler1", orms[i].getGlTextureView(), linear);
               pass.bindTexture("Sampler3", normals[i].getGlTextureView(), linear);
               GpuBufferSlice slice = slices[i];
               pass.setUniform("DynamicTransforms", slice);
               pass.setVertexBuffer(0, mx.vbo());
               pass.setIndexBuffer(mx.ibo(), IndexType.INT);
               pass.drawIndexed(0, 0, mx.indexCount, 1);
               drawn++;
            }
         } catch (Throwable var361) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable var351) {
                  var361.addSuppressed(var351);
               }
            }

            throw var361;
         }

         if (pass != null) {
            pass.close();
         }
      } finally {
         if (!keepQueue) {
            QUEUE.clear();
         }

         passNanos = passNanos + (System.nanoTime() - tPass);
      }
   }

   public static void discard() {
      QUEUE.clear();
   }

   record Draw(
      GpuMesh mesh,
      Matrix4f pose,
      float shineAt,
      float shineGain,
      float shineTail,
      float halo,
      int glowColor,
      boolean glint,
      boolean finish,
      int light,
      int gripColor,
      boolean inlay,
      int gripStyle
   ) {
      Draw(
         GpuMesh mesh,
         Matrix4f pose,
         float shineAt,
         float shineGain,
         float shineTail,
         float halo,
         int glowColor,
         boolean glint,
         boolean finish,
         int light,
         int gripColor
      ) {
         this(mesh, pose, shineAt, shineGain, shineTail, halo, glowColor, glint, finish, light, gripColor, false, 0);
      }
   }
}
