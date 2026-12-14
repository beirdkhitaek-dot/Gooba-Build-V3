package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class AtmosphereFx {
   private static final RenderPipeline PASS = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/atmosphere"))
         .withVertexShader(Identifier.ofVanilla("core/screenquad"))
         .withFragmentShader(Identifier.of("client", "core/atmosphere"))
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withSampler("MapSampler")
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build()
   );
   private static final Matrix4f VIEW = new Matrix4f();
   private static final Matrix4f PROJECTION = new Matrix4f();
   private static Vec3d camera = Vec3d.ZERO;
   private static boolean captured;
   public static volatile int frames;
   private static long enabledAt;
   private static final RenderPipeline PREFILTER = screenPass("cinema_prefilter", null, "InSampler");
   private static final RenderPipeline DOWN = screenPass("cinema_down", null, "InSampler");
   private static final RenderPipeline UP = screenPass("cinema_up", BlendFunction.ADDITIVE, "InSampler");
   private static final RenderPipeline FINAL = screenPass("cinema_final", null, "SceneSampler", "BloomSampler");
   private static final int LEVELS = 6;
   private static final GpuTexture[] BLOOM = new GpuTexture[6];
   private static final GpuTextureView[] BLOOM_VIEW = new GpuTextureView[6];
   private static final int[][] BLOOM_SIZE = new int[6][2];
   private static GpuTexture blackTexture;
   private static GpuTextureView blackView;
   private static GpuTexture sceneTexture;
   private static GpuTextureView sceneView;
   private static int sceneW;
   private static int sceneH;
   private static String lastWorldMode = "";
   private static long cyberFrom;
   private static final Vector4f MOD = new Vector4f();
   private static final RenderPipeline SKY = screenPass("atmosphere_sky", null);
   private static final RenderPipeline SKY_OVERLAY = screenPass("atmosphere_sky", BlendFunction.ADDITIVE);
   private static final int MAP = 256;
   private static final long[] REVEAL = new long[65536];
   private static int mapX = Integer.MIN_VALUE;
   private static int mapZ;
   private static ClientWorld mapWorld;
   private static NativeImageBackedTexture mapTexture;
   private static final Identifier MAP_ID = Identifier.of("client", "textures/fx/atmosphere_chroma");
   private static boolean mapDirty = true;
   private static final float GROW_MS = 520.0F;
   private static final Identifier CUBE_FACE_ID = Identifier.of("client", "textures/fx/atmosphere_cube_face");
   private static final RenderLayer CUBE_LAYER = RenderLayer.of(
      "client_atmosphere_cubes",
      RenderSetup.builder(cubePipeline())
         .texture("Sampler0", CUBE_FACE_ID, () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
         .expectedBufferSize(16384)
         .build()
   );
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(131072);
   private static boolean cubeTexture;
   private static final List<AtmosphereFx.Cube> CUBES = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static long lastCubes;
   private static final int[][] FACES = new int[][]{{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
   private static final float[][] FACE_UV = new float[][]{{0.0F, 0.0F}, {1.0F, 0.0F}, {1.0F, 1.0F}, {0.0F, 1.0F}};

   private AtmosphereFx() {
   }

   public static void capture(Matrix4f view, Matrix4f projection, Vec3d cameraPos) {
      frames++;
      VIEW.set(view);
      PROJECTION.set(projection);
      camera = cameraPos;
      captured = true;
   }

   static Matrix4f view() {
      return VIEW;
   }

   static Matrix4f projection() {
      return PROJECTION;
   }

   static Vec3d cameraPos() {
      return camera;
   }

   static Matrix4f screenToWorld() {
      return new Matrix4f(new Matrix4d(PROJECTION).mul(new Matrix4d(VIEW)).invert());
   }

   static boolean captured() {
      return captured;
   }

   static void enabled(long now) {
      enabledAt = now;
      cyberFrom = now;
   }

   static boolean shaderSkyActive() {
      ShaderSky s = ShaderSky.getInstance();
      return s != null && s.shouldRender();
   }

   public static boolean auroraShown() {
      Atmosphere m = Atmosphere.get();
      return m != null && m.isEnabled() && m.sky.is("Violet Aurora") && !shaderSkyActive();
   }

   public static boolean hidesClouds() {
      Atmosphere m = Atmosphere.get();
      return m != null && m.isEnabled() && !shaderSkyActive() ? m.world.is("Cyberspace") && m.darkSky.getValue() || m.sky.is("Violet Aurora") : false;
   }

   public static Vector4f fogColor(Vector4f original) {
      if (ownSky() && !shaderSkyActive()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.gameRenderer != null && mc.gameRenderer.getCamera().getSubmersionType() == CameraSubmersionType.NONE) {
            Atmosphere m = Atmosphere.get();
            int tint = m.tint();
            float r = (tint >> 16 & 0xFF) / 255.0F;
            float g = (tint >> 8 & 0xFF) / 255.0F;
            float b = (tint & 0xFF) / 255.0F;
            Vector4f aurora = new Vector4f(r * 0.42F + 0.06F, g * 0.36F + 0.045F, b * 0.5F + 0.1F, original.w);
            float dark = skyDarkness(m);
            if (dark <= 0.0F) {
               return aurora;
            } else {
               Vector4f space = new Vector4f(0.02F + r * 0.1F, 0.012F + g * 0.1F, 0.04F + b * 0.12F, original.w);
               return dark >= 1.0F ? space : aurora.lerp(space, dark);
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static float skyDarkness(Atmosphere m) {
      if (m.world.is("Cyberspace") && m.darkSky.getValue()) {
         return !m.sky.is("Violet Aurora") ? 1.0F : Math.max(0.0F, Math.min(1.0F, (float)(Atmosphere.now() - cyberFrom) / 1000.0F / 1.2F));
      } else {
         return 0.0F;
      }
   }

   private static RenderPipeline screenPass(String name, BlendFunction blend, String... samplers) {
      Builder b = RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/" + name))
         .withVertexShader(Identifier.ofVanilla("core/screenquad"))
         .withFragmentShader(Identifier.of("client", "core/" + name))
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);

      for (String sampler : samplers) {
         b.withSampler(sampler);
      }

      if (blend != null) {
         b.withBlend(blend);
      }

      return RenderPipelines.register(b.build());
   }

   public static void finish() {
      Atmosphere m = Atmosphere.get();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (m != null && m.isEnabled() && mc.world != null) {
         boolean bloom = m.bloom.getValue();
         boolean grade = m.grade.getValue();
         float vignette = m.vignette.getValue();
         if (bloom || grade || !(vignette <= 0.0F)) {
            Framebuffer fb = mc.getFramebuffer();
            if (fb != null && fb.getColorAttachment() != null) {
               CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
               int w = fb.textureWidth;
               int h = fb.textureHeight;
               GpuTextureView colorView = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : fb.getColorAttachmentView();
               GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               Vector3f zero = new Vector3f();
               Vector4f white = new Vector4f(1.0F);
               GpuTextureView bloomResult;
               if (!bloom) {
                  if (blackTexture == null) {
                     blackTexture = RenderSystem.getDevice().createTexture(() -> "client:bloom_black", 13, TextureFormat.RGBA8, 1, 1, 1, 1);
                     blackView = RenderSystem.getDevice().createTextureView(blackTexture);
                     encoder.clearColorTexture(blackTexture, 0);
                  }

                  bloomResult = blackView;
               } else {
                  ensureBloom(w, h);
                  float size = m.bloomSize.getValue();
                  float skyGlow = auroraShown() ? 1.0F : 0.2F;
                  screen(
                     encoder,
                     PREFILTER,
                     BLOOM_VIEW[0],
                     "InSampler",
                     colorView,
                     linear,
                     new Matrix4f(
                        0.5F / w, 0.5F / h, m.bloomThreshold.getValue(), 0.3F, skyGlow, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F
                     ),
                     zero,
                     white
                  );

                  for (int i = 1; i < 6; i++) {
                     screen(
                        encoder,
                        DOWN,
                        BLOOM_VIEW[i],
                        "InSampler",
                        BLOOM_VIEW[i - 1],
                        linear,
                        new Matrix4f(
                           1.0F / BLOOM_SIZE[i - 1][0],
                           1.0F / BLOOM_SIZE[i - 1][1],
                           size,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F,
                           0.0F
                        ),
                        zero,
                        white
                     );
                  }

                  for (int i = 5; i >= 1; i--) {
                     screen(
                        encoder,
                        UP,
                        BLOOM_VIEW[i - 1],
                        "InSampler",
                        BLOOM_VIEW[i],
                        linear,
                        new Matrix4f(
                           1.0F / BLOOM_SIZE[i][0], 1.0F / BLOOM_SIZE[i][1], size, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F
                        ),
                        zero,
                        white
                     );
                  }

                  bloomResult = BLOOM_VIEW[0];
               }

               ensureScene(w, h);
               encoder.copyTextureToTexture(fb.getColorAttachment(), sceneTexture, 0, 0, 0, 0, 0, w, h);
               int tint = m.tint();
               int shadow = ShockwaveFx.mix(tint | 0xFF000000, -14022054, 0.5F);
               int light = ShockwaveFx.mix(tint | 0xFF000000, -6406, 0.75F);
               float seconds = (float)(Atmosphere.now() % 100000L / 1000.0);
               float strength = bloom ? m.bloomStrength.getValue() / 2.2F : 0.0F;
               Matrix4f params = new Matrix4f(
                  strength,
                  grade ? m.gradeStrength.getValue() : 0.0F,
                  vignette,
                  (float)w / h,
                  r(shadow) * 2.0F,
                  g(shadow) * 2.0F,
                  b(shadow) * 2.0F,
                  0.0F,
                  r(light) * 1.1F + 0.05F,
                  g(light) * 1.1F + 0.05F,
                  b(light) * 1.1F + 0.05F,
                  seconds,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F
               );
               GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), white, zero, params);
               RenderPass pass = encoder.createRenderPass(() -> "Goobaa cinema", colorView, OptionalInt.empty());

               try {
                  pass.setPipeline(FINAL);
                  RenderSystem.bindDefaultUniforms(pass);
                  pass.setUniform("DynamicTransforms", uniforms);
                  pass.bindTexture("SceneSampler", sceneView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                  pass.bindTexture("BloomSampler", bloomResult, linear);
                  pass.draw(0, 3);
               } catch (Throwable var25) {
                  if (pass != null) {
                     try {
                        pass.close();
                     } catch (Throwable var24) {
                        var25.addSuppressed(var24);
                     }
                  }

                  throw var25;
               }

               if (pass != null) {
                  pass.close();
               }
            }
         }
      }
   }

   private static void screen(
      CommandEncoder encoder,
      RenderPipeline pipeline,
      GpuTextureView target,
      String sampler,
      GpuTextureView source,
      GpuSampler filter,
      Matrix4f params,
      Vector3f offset,
      Vector4f color
   ) {
      GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), color, offset, params);
      RenderPass pass = encoder.createRenderPass(() -> "Goobaa bloom", target, OptionalInt.empty());

      try {
         pass.setPipeline(pipeline);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("DynamicTransforms", uniforms);
         pass.bindTexture(sampler, source, filter);
         pass.draw(0, 3);
      } catch (Throwable var14) {
         if (pass != null) {
            try {
               pass.close();
            } catch (Throwable var13) {
               var14.addSuppressed(var13);
            }
         }

         throw var14;
      }

      if (pass != null) {
         pass.close();
      }
   }

   static void reset() {
      Arrays.fill(REVEAL, 0L);
      mapWorld = null;
      CUBES.clear();
   }

   public static void apply() {
      Atmosphere m = Atmosphere.get();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (m != null && m.isEnabled() && captured && mc.world != null && mc.player != null) {
         captured = false;
         String mode = m.world.getValue();
         boolean chroma = mode.equals("Chroma");
         boolean cyber = mode.equals("Cyberspace");
         boolean grid = m.skyGrid.getValue();
         boolean stars = m.shootingStars.getValue();
         boolean aurora = auroraShown();
         boolean mark = m.bloom.getValue();
         boolean lit = aurora && m.skyLight.getValue();
         if (chroma || cyber || lit || mark) {
            long now = Atmosphere.now();
            if (!mode.equals(lastWorldMode)) {
               if (cyber) {
                  cyberFrom = now;
               }

               lastWorldMode = mode;
            }

            Framebuffer fb = mc.getFramebuffer();
            if (fb != null && fb.getColorAttachment() != null && fb.getDepthAttachment() != null) {
               CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
               int w = fb.textureWidth;
               int h = fb.textureHeight;
               if (sceneTexture == null || w != sceneW || h != sceneH) {
                  if (sceneView != null) {
                     sceneView.close();
                  }

                  if (sceneTexture != null) {
                     sceneTexture.close();
                  }

                  sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:atmosphere_scene", 5, TextureFormat.RGBA8, w, h, 1, 1);
                  sceneView = RenderSystem.getDevice().createTextureView(sceneTexture);
                  sceneW = w;
                  sceneH = h;
               }

               encoder.copyTextureToTexture(fb.getColorAttachment(), sceneTexture, 0, 0, 0, 0, 0, w, h);
               boolean trail = chroma && m.chroma.is("Where You Go");
               if (trail) {
                  updateMap(mc, now, m.radius.getValue());
               }

               GpuTextureView map = mapView();
               Matrix4f inverse = screenToWorld();
               Vector3f fromMap = new Vector3f((float)(camera.x - mapX), (float)camera.y, (float)(camera.z - mapZ));
               Vector3f mod = new Vector3f(
                  (float)(camera.x - 256.0 * Math.floor(camera.x / 256.0)),
                  (float)(camera.y - 256.0 * Math.floor(camera.y / 256.0)),
                  (float)(camera.z - 256.0 * Math.floor(camera.z / 256.0))
               );
               float seconds = (float)(now % 3600000L / 1000.0);
               float spread = (float)(now - cyberFrom) / 1000.0F;
               float front = cyber ? spread * 40.0F + spread * spread * 55.0F : -1.0F;
               float around = m.radius.getValue() * Math.min(1.0F, (float)(now - enabledAt) / 900.0F);
               int tint = m.tint();
               int line = ShockwaveFx.mix(tint | 0xFF000000, -1, 0.35F);
               MOD.set(chroma ? (trail ? 1.0F : 2.0F) : 0.0F, front, seconds, grid ? (cyber ? 1.0F : 0.85F) : 0.0F);
               Matrix4f params = new Matrix4f(
                  mod.x,
                  mod.y,
                  mod.z,
                  256.0F,
                  r(tint),
                  g(tint),
                  b(tint),
                  around,
                  r(line),
                  g(line),
                  b(line),
                  stars ? m.starAmount.getValue() : 0.0F,
                  m.darkSky.getValue() ? 1.0F : 0.0F,
                  mark ? 1.0F : 0.0F,
                  aurora ? (m.skyLight.getValue() ? 2.0F : 1.0F) : 0.0F,
                  m.planet.getValue() ? 1.0F : 0.0F
               );
               GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().write(inverse, MOD, fromMap, params);
               GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
               GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : fb.getColorAttachmentView();
               RenderPass pass = encoder.createRenderPass(() -> "Goobaa atmosphere", color, OptionalInt.empty());

               try {
                  pass.setPipeline(PASS);
                  RenderSystem.bindDefaultUniforms(pass);
                  pass.setUniform("DynamicTransforms", uniforms);
                  pass.bindTexture("SceneSampler", sceneView, nearest);
                  pass.bindTexture("DepthSampler", fb.getDepthAttachmentView(), nearest);
                  pass.bindTexture("MapSampler", map, linear);
                  pass.draw(0, 3);
               } catch (Throwable var36) {
                  if (pass != null) {
                     try {
                        pass.close();
                     } catch (Throwable var35) {
                        var36.addSuppressed(var35);
                     }
                  }

                  throw var36;
               }

               if (pass != null) {
                  pass.close();
               }
            }
         }
      } else {
         captured = false;
      }
   }

   private static Framebuffer fb(MinecraftClient mc) {
      return mc.getFramebuffer();
   }

   public static boolean ownSky() {
      Atmosphere m = Atmosphere.get();
      return m != null && m.isEnabled() && (m.sky.is("Violet Aurora") || m.world.is("Cyberspace") && m.darkSky.getValue());
   }

   public static boolean skyOverlay() {
      Atmosphere m = Atmosphere.get();
      return m != null && m.isEnabled() && !ownSky() && (m.skyGrid.getValue() || m.shootingStars.getValue());
   }

   public static void drawSky(boolean overlay) {
      Atmosphere m = Atmosphere.get();
      MinecraftClient mc = MinecraftClient.getInstance();
      Framebuffer fb = mc.getFramebuffer();
      if (m != null && fb != null && fb.getColorAttachment() != null) {
         boolean cyber = m.world.is("Cyberspace");
         long now = Atmosphere.now();
         float dark = skyDarkness(m);
         float seconds = (float)(now % 3600000L / 1000.0);
         int tint = m.tint();
         int line = ShockwaveFx.mix(tint | 0xFF000000, -1, 0.35F);
         boolean grid = m.skyGrid.getValue();
         Matrix4f inverse = new Matrix4f(PROJECTION).mul(VIEW).invert();
         Matrix4f params = new Matrix4f(
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            r(tint),
            g(tint),
            b(tint),
            0.0F,
            r(line),
            g(line),
            b(line),
            m.shootingStars.getValue() ? m.starAmount.getValue() : 0.0F,
            0.0F,
            0.0F,
            m.sky.is("Violet Aurora") ? 1.0F : 0.0F,
            m.planet.getValue() ? 1.0F : 0.0F
         );
         Vector4f mod = new Vector4f(overlay ? 1.0F : 0.0F, dark, seconds, grid ? (cyber ? 1.0F : 0.85F) : 0.0F);
         GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().write(inverse, mod, new Vector3f(), params);
         GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : fb.getColorAttachmentView();
         RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Goobaa sky", color, OptionalInt.empty());

         try {
            pass.setPipeline(overlay ? SKY_OVERLAY : SKY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.draw(0, 3);
         } catch (Throwable var21) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable var20) {
                  var21.addSuppressed(var20);
               }
            }

            throw var21;
         }

         if (pass != null) {
            pass.close();
         }
      }
   }

   private static void ensureScene(int w, int h) {
      if (sceneTexture == null || w != sceneW || h != sceneH) {
         if (sceneView != null) {
            sceneView.close();
         }

         if (sceneTexture != null) {
            sceneTexture.close();
         }

         sceneTexture = RenderSystem.getDevice().createTexture(() -> "client:atmosphere_scene", 5, TextureFormat.RGBA8, w, h, 1, 1);
         sceneView = RenderSystem.getDevice().createTextureView(sceneTexture);
         sceneW = w;
         sceneH = h;
      }
   }

   private static void ensureBloom(int w, int h) {
      for (int i = 0; i < 6; i++) {
         int lw = Math.max(1, w >> i + 1);
         int lh = Math.max(1, h >> i + 1);
         if (BLOOM[i] == null || BLOOM_SIZE[i][0] != lw || BLOOM_SIZE[i][1] != lh) {
            if (BLOOM_VIEW[i] != null) {
               BLOOM_VIEW[i].close();
            }

            if (BLOOM[i] != null) {
               BLOOM[i].close();
            }

            int n = i;
            BLOOM[i] = RenderSystem.getDevice().createTexture(() -> "client:bloom_" + n, 13, TextureFormat.RGBA8, lw, lh, 1, 1);
            BLOOM_VIEW[i] = RenderSystem.getDevice().createTextureView(BLOOM[i]);
            BLOOM_SIZE[i][0] = lw;
            BLOOM_SIZE[i][1] = lh;
         }
      }
   }

   private static float r(int rgb) {
      return (rgb >> 16 & 0xFF) / 255.0F;
   }

   private static float g(int rgb) {
      return (rgb >> 8 & 0xFF) / 255.0F;
   }

   private static float b(int rgb) {
      return (rgb & 0xFF) / 255.0F;
   }

   private static void updateMap(MinecraftClient mc, long now, float radius) {
      int px = mc.player.getBlockX();
      int pz = mc.player.getBlockZ();
      if (mapWorld == mc.world && mapX != Integer.MIN_VALUE) {
         if (px - mapX < 40 || px - mapX > 216 || pz - mapZ < 40 || pz - mapZ > 216) {
            int nx = px - 128;
            int nz = pz - 128;
            long[] old = (long[])REVEAL.clone();
            Arrays.fill(REVEAL, 0L);

            for (int z = 0; z < 256; z++) {
               for (int x = 0; x < 256; x++) {
                  int ox = x + nx - mapX;
                  int oz = z + nz - mapZ;
                  if (ox >= 0 && oz >= 0 && ox < 256 && oz < 256) {
                     REVEAL[z * 256 + x] = old[oz * 256 + ox];
                  }
               }
            }

            mapX = nx;
            mapZ = nz;
            mapDirty = true;
         }
      } else {
         Arrays.fill(REVEAL, 0L);
         mapWorld = mc.world;
         mapX = px - 128;
         mapZ = pz - 128;
         mapDirty = true;
      }

      int reach = (int)Math.ceil(radius) + 2;
      double fx = mc.player.getX();
      double fz = mc.player.getZ();

      for (int dz = -reach; dz <= reach; dz++) {
         for (int dx = -reach; dx <= reach; dx++) {
            int xx = px + dx - mapX;
            int z = pz + dz - mapZ;
            if (xx >= 0 && z >= 0 && xx < 256 && z < 256) {
               int i = z * 256 + xx;
               if (REVEAL[i] == 0L) {
                  double cx = px + dx + 0.5 - fx;
                  double cz = pz + dz + 0.5 - fz;
                  double d = Math.sqrt(cx * cx + cz * cz);
                  double wobble = 0.9 * Math.sin((px + dx) * 0.7 + (pz + dz) * 0.3) + 0.6 * Math.cos((pz + dz) * 0.9 - (px + dx) * 0.4);
                  if (!(d + wobble > radius)) {
                     REVEAL[i] = now + (long)(d * 60.0);
                     mapDirty = true;
                  }
               }
            }
         }
      }

      if (!mapDirty) {
         for (long t : REVEAL) {
            if (t != 0L && (float)(now - t) < 520.0F) {
               mapDirty = true;
               break;
            }
         }
      }

      if (mapDirty) {
         NativeImage image = mapImage();

         for (int z = 0; z < 256; z++) {
            for (int xx = 0; xx < 256; xx++) {
               long tx = REVEAL[z * 256 + xx];
               float p = tx != 0L && now >= tx ? Math.min(1.0F, (float)(now - tx) / 520.0F) : 0.0F;
               int v = Math.round(p * p * (3.0F - 2.0F * p) * 255.0F);
               image.setColorArgb(xx, z, 0xFF000000 | v << 16 | v << 8 | v);
            }
         }

         mapTexture.upload();
         mapDirty = false;
      }
   }

   private static NativeImage mapImage() {
      if (mapTexture == null) {
         mapTexture = new NativeImageBackedTexture(() -> "goobaa atmosphere chroma", 256, 256, false);
         MinecraftClient.getInstance().getTextureManager().registerTexture(MAP_ID, mapTexture);
      }

      return mapTexture.getImage();
   }

   private static GpuTextureView mapView() {
      mapImage();
      return mapTexture.getGlTextureView();
   }

   private static RenderPipeline cubePipeline() {
      return RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
            .withLocation(Identifier.of("client", "pipeline/atmosphere_cubes"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .build()
      );
   }

   static void cubes(Matrix4f view, Vec3d cam, long now, float amount, int tint) {
      if (!cubeTexture) {
         makeCubeTexture();
      }

      float dt = lastCubes == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastCubes) / 1000.0F);
      lastCubes = now;
      int want = Math.round(34.0F * amount);
      int[] palette = new int[]{
         16777215, tint, ShockwaveFx.mix(tint | 0xFF000000, -1, 0.5F) & 16777215, ShockwaveFx.mix(tint | 0xFF000000, -29456, 0.4F) & 16777215
      };

      while (CUBES.size() < want) {
         CUBES.add(spawn(cam, palette, true));
      }

      while (CUBES.size() > want) {
         CUBES.remove(CUBES.size() - 1);
      }

      Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
      VertexConsumer out = imm.getBuffer(CUBE_LAYER);
      Vector3f[] corner = new Vector3f[8];

      for (int k = 0; k < 8; k++) {
         corner[k] = new Vector3f();
      }

      Quaternionf turn = new Quaternionf();

      for (int i = 0; i < CUBES.size(); i++) {
         AtmosphereFx.Cube c = CUBES.get(i);
         c.age += dt;
         c.x = c.x + c.vx * dt;
         c.y = c.y + c.vy * dt;
         c.z = c.z + c.vz * dt;
         c.angle = c.angle + c.spin * dt;
         double dx = c.x - cam.x;
         double dy = c.y - cam.y;
         double dz = c.z - cam.z;
         double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (!(c.age > c.life) && !(d > 18.0)) {
            float fade = smooth(0.0F, 1.4F, c.age) * smooth(0.0F, 1.8F, c.life - c.age);
            float breathe = 0.8F + 0.2F * (float)Math.sin(now / 1000.0 * 1.1 + c.phase);
            float near = smooth(1.1F, 2.4F, (float)d);
            float far = 1.0F - smooth(14.0F, 17.5F, (float)d);
            float a = fade * breathe * near * far * 0.85F;
            if (!(a <= 0.004F)) {
               int argb = Math.round(Math.max(0.0F, Math.min(1.0F, a)) * 255.0F) << 24 | c.color;
               float bob = (float)Math.sin(now / 1000.0 * 0.9 + c.phase * 2.0) * 0.06F;
               float h = c.size * 0.5F;
               turn.identity().rotateAxis(c.angle, c.axis);

               for (int k = 0; k < 8; k++) {
                  corner[k].set((k & 1) != 0 ? h : -h, (k & 2) != 0 ? h : -h, (k & 4) != 0 ? h : -h).rotate(turn).add((float)dx, (float)dy + bob, (float)dz);
               }

               for (int[] face : FACES) {
                  for (int v = 0; v < 4; v++) {
                     Vector3f p = corner[face[v]];
                     out.vertex(view, p.x, p.y, p.z).texture(FACE_UV[v][0], FACE_UV[v][1]).color(argb);
                  }
               }
            }
         } else {
            CUBES.set(i, spawn(cam, palette, false));
         }
      }

      imm.draw(CUBE_LAYER);
   }

   private static AtmosphereFx.Cube spawn(Vec3d cam, int[] palette, boolean anyAge) {
      AtmosphereFx.Cube c = new AtmosphereFx.Cube();
      double a = RANDOM.nextDouble() * Math.PI * 2.0;
      double d = 2.5 + RANDOM.nextDouble() * 12.0;
      c.x = cam.x + Math.cos(a) * d;
      c.z = cam.z + Math.sin(a) * d;
      c.y = cam.y - 1.2 + RANDOM.nextDouble() * 5.0;
      c.vx = (RANDOM.nextFloat() - 0.5F) * 0.25F;
      c.vz = (RANDOM.nextFloat() - 0.5F) * 0.25F;
      c.vy = 0.06F + RANDOM.nextFloat() * 0.16F;
      c.size = 0.11F + RANDOM.nextFloat() * RANDOM.nextFloat() * 0.3F;
      c.phase = RANDOM.nextFloat() * 6.28F;
      c.life = 7.0F + RANDOM.nextFloat() * 8.0F;
      c.age = anyAge ? RANDOM.nextFloat() * c.life * 0.6F : 0.0F;
      c.axis.set(RANDOM.nextFloat() - 0.5F, RANDOM.nextFloat() - 0.5F, RANDOM.nextFloat() - 0.5F).normalize();
      c.angle = RANDOM.nextFloat() * 6.28F;
      c.spin = (0.35F + RANDOM.nextFloat() * 0.6F) * (RANDOM.nextBoolean() ? 1.0F : -1.0F);
      c.color = palette[RANDOM.nextInt(palette.length)] & 16777215;
      return c;
   }

   private static void makeCubeTexture() {
      cubeTexture = true;
      int n = 64;
      NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "goobaa atmosphere cube face", n, n, false);
      NativeImage image = tex.getImage();

      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            float u = (x + 0.5F) / n;
            float v = (y + 0.5F) / n;
            float edge = Math.min(Math.min(u, 1.0F - u), Math.min(v, 1.0F - v));
            float line = 1.0F - smooth(0.02F, 0.07F, edge);
            float glow = (float)Math.exp(-edge / 0.06F) * 0.35F;
            float sheen = (float)Math.exp(-Math.pow((u + v - 0.75F) / 0.18F, 2.0)) * 0.12F;
            float value = Math.max(0.0F, Math.min(1.0F, 0.17F + sheen * 1.4F + glow + line * 0.95F));
            int c = Math.round(value * 255.0F);
            image.setColorArgb(x, y, 0xFF000000 | c << 16 | c << 8 | c);
         }
      }

      tex.upload();
      MinecraftClient.getInstance().getTextureManager().registerTexture(CUBE_FACE_ID, tex);
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Cube {
      double x;
      double y;
      double z;
      float vx;
      float vy;
      float vz;
      float size;
      float phase;
      float life;
      float age;
      float spin;
      float angle;
      final Vector3f axis = new Vector3f();
      int color;
   }
}
