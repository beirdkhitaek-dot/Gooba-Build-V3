package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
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
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.CropBlock;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.FlowerBlock;
import net.minecraft.util.math.Box;
import net.minecraft.block.LeavesBlock;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.SaplingBlock;
import net.minecraft.block.StemBlock;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.fluid.FluidState;
import net.minecraft.block.CampfireBlock;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.block.AbstractCandleBlock;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.block.AbstractTorchBlock;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

@Environment(EnvType.CLIENT)
public final class RainFx {
   public static long testNow = -1L;
   public static boolean testInstant;
   public static boolean testDebug;
   private static final Random RANDOM = new Random();
   private static float rainK;
   private static float snowK;
   private static float rippleK;
   private static float wetness;
   private static float snowLying;
   private static float soak;
   private static long tickAt;
   private static ClientWorld effectsWorld;
   private static final int MAP = 256;
   private static final char[] SURF = new char[65536];
   private static final byte[] MAT = new byte[65536];
   private static final float[] DRIP = new float[65536];
   private static final float[] LAND = new float[65536];
   private static final byte[] LAND_MAT = new byte[65536];
   private static final byte[] PLANT = new byte[65536];
   private static final boolean[] HOT = new boolean[65536];
   private static final byte[] HEAT = new byte[65536];
   private static final byte[] FIREK = new byte[65536];
   private static final int[] FIREY = new int[65536];
   private static final float[] FORM = new float[65536];
   private static final byte[] WDEPTH = new byte[65536];
   private static final float[] HEATS = new float[65536];
   private static NativeImageBackedTexture animTexture;
   private static final Identifier ANIM_ID = Identifier.of("client", "textures/fx/rain_anim");
   private static long animAt;
   private static boolean animDirty = true;
   static final byte M_NONE = 0;
   static final byte M_ROUGH = 1;
   static final byte M_MEDIUM = 2;
   static final byte M_SMOOTH = 3;
   static final byte M_LEAVES = 4;
   static final byte M_WATER = 5;
   static final byte M_LAVA = 6;
   static final byte M_SNOW = 7;
   private static int mapX = Integer.MIN_VALUE;
   private static int mapZ;
   private static int mapRow;
   private static int mapFrames;
   private static boolean mapDirty;
   private static NativeImageBackedTexture mapTexture;
   private static final Identifier MAP_ID = Identifier.of("client", "textures/fx/rain_shelter");
   private static final Map<BlockState, Byte> MATS = new IdentityHashMap<>();
   private static final Map<BlockState, Float> TOPS = new IdentityHashMap<>();
   private static final Mutable MPOS = new Mutable();
   private static final Map<BlockState, Boolean> THIN = new ConcurrentHashMap<>();
   private static volatile boolean realFire;
   private static volatile boolean hidePlants;
   private static final RenderPipeline WET = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/wet_world"))
         .withVertexShader(Identifier.ofVanilla("core/screenquad"))
         .withFragmentShader(Identifier.of("client", "core/wet_world"))
         .withUniform("RainData", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withSampler("MeltSampler")
         .withSampler("MapSampler")
         .withSampler("AnimSampler")
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build()
   );
   private static GpuTexture scene;
   private static GpuTextureView sceneView;
   private static int sceneW;
   private static int sceneH;
   private static GpuBuffer rainData;
   private static float waterR = 0.25F;
   private static float waterG = 0.46F;
   private static float waterB = 0.89F;
   private static long waterColAt;
   private static ByteBuffer rainBytes;
   private static final int MELT = 256;
   private static final float[] MELTED = new float[65536];
   private static final boolean[] FREEZING = new boolean[65536];
   private static double meltX = Double.NaN;
   private static double meltZ;
   private static NativeImageBackedTexture meltTexture;
   private static final Identifier MELT_ID = Identifier.of("client", "textures/fx/snow_melt");
   private static long meltAt;
   private static ClientWorld meltWorld;
   private static boolean anyMelt;
   private static final RenderPipeline STREAK_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/rain_streaks"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer STREAKS = RenderLayer.of(
      "client_rain_streaks", RenderSetup.builder(STREAK_PIPELINE).expectedBufferSize(65536).build()
   );
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(1048576);
   private static final float RAIN_R = 14.0F;
   private static final float TOP = 16.0F;
   private static final Identifier FLAKE = Identifier.of("client", "textures/fx/snowflake");
   private static final RenderPipeline FLAKE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/snowflakes"))
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer FLAKES = RenderLayer.of(
      "client_snowflakes",
      RenderSetup.builder(FLAKE_PIPELINE)
         .texture("Sampler0", FLAKE, () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
         .expectedBufferSize(65536)
         .build()
   );
   private static boolean flakeTexture;
   private static final int IMPACTS = 384;
   private static final double[] IMPACT_X = new double[384];
   private static final double[] IMPACT_Z = new double[384];
   private static final long[] IMPACT_AT = new long[384];
   private static final float[] IMPACT_SIZE = new float[384];
   private static int impactNext;
   public static int testLandings;
   private static final Map<Integer, Integer> LANDING = new HashMap<>();
   private static boolean wasOnGround = true;
   private static double airTop;
   private static double stepDist;
   private static double lastFx;
   private static double lastFz;
   private static final List<RainFx.Drop> RAIN = new ArrayList<>();
   private static final List<RainFx.Drop> SNOW = new ArrayList<>();
   private static final List<RainFx.Splash> SPLASHES = new ArrayList<>();
   private static final List<RainFx.Drip> DRIPS = new ArrayList<>();
   private static long last;
   private static float dripCarry;
   private static final List<RainFx.Puff> SMOKE = new ArrayList<>();
   private static final List<RainFx.Spark> SPARKS = new ArrayList<>();
   private static final List<RainFx.Ember> EMBERS = new ArrayList<>();
   private static final Map<Long, RainFx.Torch> TORCHES = new HashMap<>();
   private static final Identifier FIRE_TEX = Identifier.of("client", "textures/fx/real_fire");
   private static final RenderPipeline FIRE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/real_fire"))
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
   private static final RenderLayer FIRE = RenderLayer.of(
      "client_real_fire",
      RenderSetup.builder(FIRE_PIPELINE)
         .texture("Sampler0", FIRE_TEX, () -> RenderSystem.getSamplerCache().get(FilterMode.LINEAR))
         .expectedBufferSize(32768)
         .build()
   );
   private static boolean fireTexture;
   private static final RenderPipeline FLAME_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/real_flame"))
         .withVertexShader("core/position_tex_color")
         .withFragmentShader(Identifier.of("client", "core/real_flame"))
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer FLAMES = RenderLayer.of(
      "client_real_flames", RenderSetup.builder(FLAME_PIPELINE).expectedBufferSize(32768).build()
   );
   private static final List<float[]> BURNING = new ArrayList<>();
   private static final RenderPipeline BODY_FIRE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/body_fire"))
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
   private static final RenderLayer BODY_FIRE = RenderLayer.of(
      "client_body_fire",
      RenderSetup.builder(BODY_FIRE_PIPELINE)
         .texture("Sampler0", SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE, () -> RenderSystem.getSamplerCache().get(FilterMode.NEAREST))
         .expectedBufferSize(16384)
         .build()
   );
   private static double cam0x;
   private static double cam0y;
   private static double cam0z;

   private RainFx() {
   }

   static long now() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }

   private static float toward(float v, float target, float step) {
      return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
   }

   private static float quality(Ambience r) {
      return r.quality.is("Low") ? 0.45F : (r.quality.is("High") ? 1.0F : 0.7F);
   }

   private static void tick(MinecraftClient mc, Ambience r, long now) {
      if (effectsWorld != mc.world) {
         clear();
         clearMelt();
         effectsWorld = mc.world;
         tickAt = 0L;
      }

      float dt = tickAt == 0L ? 0.0F : Math.min(0.25F, (float)(now - tickAt) / 1000.0F);
      boolean first = tickAt == 0L;
      tickAt = now;
      boolean fallRain = r.isEnabled() && r.falling.is("Rain");
      boolean fallSnow = r.isEnabled() && r.falling.is("Snow");
      boolean raining = fallRain || !fallSnow && mc.world.getRainGradient(1.0F) > 0.2F;
      boolean wetOn = r.isEnabled() && r.wetGround.getValue() && !fallSnow;
      float wetWant = wetOn && (raining || !r.dryWhenClear.getValue()) ? 1.0F : 0.0F;
      float snowWant = fallSnow && r.snowCover.getRawValue() ? 1.0F : 0.0F;
      if (first || testInstant) {
         wetness = wetWant;
         snowLying = snowWant;
         rippleK = raining ? 1.0F : 0.0F;
      }

      rainK = toward(rainK, fallRain ? 1.0F : 0.0F, dt / 1.2F);
      snowK = toward(snowK, fallSnow ? 1.0F : 0.0F, dt / 1.5F);
      rippleK = toward(rippleK, raining ? 1.0F : 0.0F, dt / 2.5F);
      soak = toward(soak, raining && wetOn ? 1.0F : 0.0F, dt / (raining && wetOn ? 60.0F : 40.0F));
      wetness = toward(wetness, wetWant, dt / (wetWant > wetness ? 1.5F : (r.wetGround.getRawValue() ? 25.0F : 3.0F)));
      snowLying = snowWant;
      if (!fallSnow) {
         snowK = 0.0F;
         SNOW.clear();
      }
   }

   private static GpuTextureView animView() {
      if (animTexture == null) {
         animTexture = new NativeImageBackedTexture(() -> "goobaa rain anim", 256, 256, false);
         MinecraftClient.getInstance().getTextureManager().registerTexture(ANIM_ID, animTexture);
         animDirty = true;
      }

      return animTexture.getGlTextureView();
   }

   private static void stepAnim(long now) {
      float dt = animAt == 0L ? 0.0F : Math.min(0.1F, (float)(now - animAt) / 1000.0F);
      animAt = now;
      boolean any = false;
      float form = dt / 1.4F;
      float warm = dt / 1.5F;

      for (int i = 0; i < FORM.length; i++) {
         float f = FORM[i];
         if (f < 1.0F) {
            FORM[i] = Math.min(1.0F, f + form);
            any = true;
         }

         float target = HEAT[i] / 15.0F;
         float h = HEATS[i];
         if (h != target) {
            HEATS[i] = toward(h, target, warm);
            any = true;
         }
      }

      if (any || animDirty) {
         animView();
         NativeImage image = animTexture.getImage();
         if (image != null) {
            for (int z = 0; z < 256; z++) {
               for (int x = 0; x < 256; x++) {
                  int i = z * 256 + x;
                  image.setColorArgb(x, z, 0xFF000000 | Math.round(FORM[i] * 255.0F) << 16 | Math.round(HEATS[i] * 255.0F) << 8 | Math.min(255, WDEPTH[i] * 16));
               }
            }

            animTexture.upload();
            animDirty = false;
         }
      }
   }

   private static GpuTextureView mapView() {
      if (mapTexture == null) {
         mapTexture = new NativeImageBackedTexture(() -> "goobaa rain shelter", 256, 256, false);
         MinecraftClient.getInstance().getTextureManager().registerTexture(MAP_ID, mapTexture);
      }

      return mapTexture.getGlTextureView();
   }

   private static void updateMap(MinecraftClient mc, Ambience r) {
      int px = (int)Math.floor(mc.player.getX());
      int pz = (int)Math.floor(mc.player.getZ());
      if (mapX == Integer.MIN_VALUE || Math.abs(px - (mapX + 128)) > 32 || Math.abs(pz - (mapZ + 128)) > 32) {
         int nx = px - 128;
         int nz = pz - 128;
         if (mapX != Integer.MIN_VALUE && Math.abs(nx - mapX) < 256 && Math.abs(nz - mapZ) < 256) {
            shift(nx - mapX, nz - mapZ);
         } else {
            Arrays.fill(SURF, '\u0000');
            Arrays.fill(FORM, 1.0F);
            Arrays.fill(HEATS, 0.0F);
            Arrays.fill(DRIP, Float.NaN);
         }

         mapX = nx;
         mapZ = nz;
         mapDirty = true;
         uploadMap();
         animDirty = true;
         stepAnim(now());
      }

      int rows = r.quality.is("Low") ? 7 : (r.quality.is("High") ? 18 : 12);
      ClientWorld world = mc.world;

      for (int k = 0; k < rows; k++) {
         int z = mapRow;
         mapRow = (mapRow + 1) % 256;

         for (int x = 0; x < 256; x++) {
            sample(world, z * 256 + x, mapX + x, mapZ + z);
         }
      }

      for (int z = 122 + (pz - mapZ - 128); z < 134 + (pz - mapZ - 128); z++) {
         for (int x = 122 + (px - mapX - 128); x < 134 + (px - mapX - 128); x++) {
            if (x >= 0 && z >= 0 && x < 256 && z < 256) {
               sample(world, z * 256 + x, mapX + x, mapZ + z);
            }
         }
      }

      mapDirty = true;
      if (++mapFrames % 4 == 0 && mapDirty) {
         uploadMap();
      }

      stepAnim(now());
   }

   private static void shift(int dx, int dz) {
      char[] s = (char[])SURF.clone();
      byte[] m = (byte[])MAT.clone();
      float[] d = (float[])DRIP.clone();
      float[] l = (float[])LAND.clone();
      byte[] lm = (byte[])LAND_MAT.clone();
      byte[] pl = (byte[])PLANT.clone();
      boolean[] hot = (boolean[])HOT.clone();
      byte[] fk = (byte[])FIREK.clone();
      int[] fy = (int[])FIREY.clone();
      Arrays.fill(FIREK, (byte)0);
      float[] fm = (float[])FORM.clone();
      float[] hs = (float[])HEATS.clone();
      byte[] wd = (byte[])WDEPTH.clone();
      Arrays.fill(WDEPTH, (byte)0);
      Arrays.fill(FORM, 1.0F);
      Arrays.fill(HEATS, 0.0F);
      Arrays.fill(HOT, false);
      Arrays.fill(PLANT, (byte)0);
      Arrays.fill(SURF, '\u0000');
      Arrays.fill(DRIP, Float.NaN);

      for (int z = 0; z < 256; z++) {
         int oz = z + dz;
         if (oz >= 0 && oz < 256) {
            for (int x = 0; x < 256; x++) {
               int ox = x + dx;
               if (ox >= 0 && ox < 256) {
                  int i = z * 256 + x;
                  int o = oz * 256 + ox;
                  SURF[i] = s[o];
                  MAT[i] = m[o];
                  DRIP[i] = d[o];
                  LAND[i] = l[o];
                  LAND_MAT[i] = lm[o];
                  PLANT[i] = pl[o];
                  HOT[i] = hot[o];
                  FIREK[i] = fk[o];
                  FIREY[i] = fy[o];
                  FORM[i] = fm[o];
                  WDEPTH[i] = wd[o];
                  HEATS[i] = hs[o];
               }
            }
         }
      }
   }

   private static void sample(ClientWorld world, int i, int wx, int wz) {
      int top = world.getTopY(Type.MOTION_BLOCKING, wx, wz);

      for (int k = 0; k < 8 && top > world.getBottomY(); k++) {
         MPOS.set(wx, top - 1, wz);
         BlockState below = world.getBlockState(MPOS);
         if (!below.isAir() && !THIN.computeIfAbsent(below, RainFx::isThin)) {
            break;
         }

         top--;
      }

      DRIP[i] = Float.NaN;
      if (top <= world.getBottomY()) {
         PLANT[i] = 0;
         HOT[i] = false;
         FIREK[i] = 0;
         SURF[i] = 0;
      } else {
         MPOS.set(wx, top - 1, wz);
         BlockState state = world.getBlockState(MPOS);
         float[] surf = new float[1];
         byte mat = surfaceOf(world, state, MPOS, surf);
         MAT[i] = mat;
         char was = SURF[i];
         SURF[i] = (char)Math.max(1, Math.min(65535, Math.round((top - 1 + surf[0] + 1024.0F) * 16.0F)));
         if (was != 0 && was != SURF[i]) {
            FORM[i] = 0.0F;
         }

         float plant = 0.0F;
         boolean hotHere = mat == 6 || isHot(state);
         FIREK[i] = fireKind(state);
         FIREY[i] = top - 1;

         for (int k = 0; k < 3; k++) {
            MPOS.setY(top + k);
            BlockState above = world.getBlockState(MPOS);
            if (isHot(above)) {
               hotHere = true;
               byte fkAbove = fireKind(above);
               if (fkAbove != 0) {
                  FIREK[i] = fkAbove;
                  FIREY[i] = top + k;
               }
               break;
            }

            if (above.isAir() || !above.getFluidState().isEmpty() || !above.getCollisionShape(world, MPOS).isEmpty()) {
               break;
            }

            plant = k + Math.min(1.0F, TOPS.computeIfAbsent(above, RainFx::shapeTop));
         }

         PLANT[i] = hidePlants ? 0 : (byte)Math.round(Math.min(4.2F, plant) * 60.0F);
         HOT[i] = hotHere;
         byte depth = 0;
         if (mat == 5) {
            for (int y = top - 1; depth < 15; y--) {
               MPOS.set(wx, y - 1, wz);
               if (!world.getBlockState(MPOS).getFluidState().isIn(FluidTags.WATER)) {
                  break;
               }

               depth++;
            }

            depth++;
         }

         if (WDEPTH[i] != depth) {
            WDEPTH[i] = depth;
            animDirty = true;
         }

         if (mat == 4) {
            int y = top - 1;

            for (int k = 0; k < 8; k++) {
               MPOS.setY(y - 1);
               BlockState below = world.getBlockState(MPOS);
               if (!(below.getBlock() instanceof LeavesBlock)) {
                  if (below.getCollisionShape(world, MPOS).isEmpty() && below.getFluidState().isEmpty()) {
                     DRIP[i] = y;
                     LAND[i] = y - 30;
                     LAND_MAT[i] = 0;

                     for (int d = 2; d < 30; d++) {
                        MPOS.setY(y - d);
                        BlockState s = world.getBlockState(MPOS);
                        if (!s.getCollisionShape(world, MPOS).isEmpty() || !s.getFluidState().isEmpty()) {
                           float[] h = new float[1];
                           LAND_MAT[i] = surfaceOf(world, s, MPOS, h);
                           LAND[i] = y - d + h[0];
                           return;
                        }
                     }
                  }
                  break;
               }

               y--;
            }
         }
      }
   }

   private static byte surfaceOf(ClientWorld world, BlockState state, BlockPos pos, float[] height) {
      FluidState fluid = state.getFluidState();
      if (!fluid.isEmpty()) {
         float top = TOPS.computeIfAbsent(state, RainFx::shapeTop);
         if (fluid.isIn(FluidTags.LAVA)) {
            height[0] = fluid.getHeight(world, pos);
            return 6;
         }

         if (fluid.isIn(FluidTags.WATER) && (state.isOf(Blocks.WATER) || top < 0.6F)) {
            height[0] = fluid.getHeight(world, pos);
            return 5;
         }
      }

      height[0] = TOPS.computeIfAbsent(state, RainFx::shapeTop);
      return MATS.computeIfAbsent(state, RainFx::classify);
   }

   private static boolean isThin(BlockState state) {
      if (state.getBlock() instanceof LeavesBlock || !state.getFluidState().isEmpty()) {
         return false;
      } else if (state.isOf(Blocks.CACTUS)) {
         return true;
      } else {
         try {
            VoxelShape shape = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
            if (shape.isEmpty()) {
               return true;
            } else {
               double wx = shape.getMax(Axis.X) - shape.getMin(Axis.X);
               double wz = shape.getMax(Axis.Z) - shape.getMin(Axis.Z);
               return wx < 0.8 || wz < 0.8;
            }
         } catch (RuntimeException var6) {
            return false;
         }
      }
   }

   private static float shapeTop(BlockState state) {
      try {
         VoxelShape shape = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
         return shape.isEmpty() ? 1.0F : (float)Math.max(0.0625, Math.min(1.5, shape.getMax(Axis.Y)));
      } catch (RuntimeException var2) {
         return 1.0F;
      }
   }

   private static byte classify(BlockState state) {
      if (state.getBlock() instanceof LeavesBlock) {
         return 4;
      } else {
         String id = Registries.BLOCK.getId(state.getBlock()).getPath();
         if (!id.equals("snow") && !id.equals("snow_block") && !id.equals("powder_snow")) {
            for (String k : new String[]{
               "polished",
               "smooth",
               "concrete",
               "glazed",
               "quartz",
               "ice",
               "glass",
               "iron",
               "gold",
               "copper",
               "prismarine",
               "obsidian",
               "terracotta",
               "tiles",
               "diamond",
               "emerald",
               "netherite",
               "amethyst",
               "purpur",
               "calcite"
            }) {
               if (id.contains(k)) {
                  return 3;
               }
            }

            for (String kx : new String[]{
               "dirt",
               "grass",
               "sand",
               "gravel",
               "mud",
               "moss",
               "farmland",
               "path",
               "podzol",
               "mycelium",
               "wool",
               "carpet",
               "snow",
               "soul",
               "clay",
               "nylium",
               "wart",
               "hay",
               "roots",
               "rooted"
            }) {
               if (id.contains(kx)) {
                  return 1;
               }
            }

            return 2;
         } else {
            return 7;
         }
      }
   }

   private static byte fireKind(BlockState s) {
      if (s.isOf(Blocks.FIRE)) {
         return 1;
      } else if (s.isOf(Blocks.SOUL_FIRE)) {
         return 4;
      } else {
         return s.getBlock() instanceof CampfireBlock && s.get(CampfireBlock.LIT) ? (byte)(s.isOf(Blocks.SOUL_CAMPFIRE) ? 3 : 2) : 0;
      }
   }

   public static boolean realFireActive() {
      return realFire;
   }

   public static void syncRealFire(boolean want) {
      if (want != realFire) {
         realFire = want;
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.worldRenderer != null && mc.world != null) {
            mc.worldRenderer.reload();
         }
      }
   }

   public static void syncWater(boolean want) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.getOverlay() == null) {
         ResourcePackManager manager = mc.getResourcePackManager();
         String id = null;

         for (String p : manager.getIds()) {
            if (p.contains("clear_water")) {
               id = p;
            }
         }

         if (id != null) {
            boolean on = manager.getEnabledIds().contains(id);
            if (on != want) {
               if (want) {
                  manager.enable(id);
               } else {
                  manager.disable(id);
               }

               mc.options.refreshResourcePacks(manager);
            }
         }
      }
   }

   public static boolean hidePlantsActive() {
      return hidePlants;
   }

   public static void syncHidePlants(boolean want) {
      if (want != hidePlants) {
         hidePlants = want;
         mapX = Integer.MIN_VALUE;
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.worldRenderer != null && mc.world != null) {
            mc.worldRenderer.reload();
         }
      }
   }

   public static boolean isDecorativePlant(BlockState s) {
      Block b = s.getBlock();
      if (b instanceof CropBlock || b instanceof SaplingBlock || b instanceof StemBlock) {
         return false;
      } else if (b instanceof FlowerBlock || b instanceof TallPlantBlock) {
         return true;
      } else if (!(b instanceof PlantBlock)) {
         return false;
      } else {
         String id = Registries.BLOCK.getId(b).getPath();
         return id.contains("grass")
            || id.contains("fern")
            || id.contains("bush")
            || id.contains("flower")
            || id.contains("tulip")
            || id.contains("daisy")
            || id.contains("poppy")
            || id.contains("orchid")
            || id.contains("allium")
            || id.contains("bluet")
            || id.contains("lily")
            || id.contains("cornflower")
            || id.contains("dandelion")
            || id.contains("sprouts")
            || id.contains("roots");
      }
   }

   private static boolean isHot(BlockState s) {
      if (!s.isOf(Blocks.FIRE)
         && !s.isOf(Blocks.SOUL_FIRE)
         && !s.isOf(Blocks.MAGMA_BLOCK)
         && !s.isOf(Blocks.LAVA_CAULDRON)) {
         return s.getBlock() instanceof CampfireBlock
            ? (Boolean)s.get(CampfireBlock.LIT)
            : s.getFluidState().isIn(FluidTags.LAVA);
      } else {
         return true;
      }
   }

   private static void uploadMap() {
      mapView();
      NativeImage image = mapTexture.getImage();
      if (image != null) {
         Arrays.fill(HEAT, (byte)0);

         for (int z = 0; z < 256; z++) {
            for (int x = 0; x < 256; x++) {
               if (HOT[z * 256 + x]) {
                  for (int dz = -4; dz <= 4; dz++) {
                     for (int dx = -4; dx <= 4; dx++) {
                        int hx = x + dx;
                        int hz = z + dz;
                        if (hx >= 0 && hz >= 0 && hx < 256 && hz < 256) {
                           float d = (float)Math.sqrt(dx * dx + dz * dz);
                           int h = Math.round(15.0F * Math.max(0.0F, 1.0F - d / 4.0F));
                           int j = hz * 256 + hx;
                           if (h > HEAT[j]) {
                              HEAT[j] = (byte)h;
                           }
                        }
                     }
                  }
               }
            }
         }

         for (int z = 0; z < 256; z++) {
            for (int xx = 0; xx < 256; xx++) {
               int i = z * 256 + xx;
               int v = SURF[i];
               image.setColorArgb(xx, z, (PLANT[i] & 255) << 24 | (v >> 8 & 0xFF) << 16 | (v & 0xFF) << 8 | MAT[i] & 15 | HEAT[i] << 4);
            }
         }

         mapTexture.upload();
         mapDirty = false;
      }
   }

   private static int cell(double x, double z) {
      if (mapX == Integer.MIN_VALUE) {
         return -1;
      } else {
         int cx = (int)Math.floor(x) - mapX;
         int cz = (int)Math.floor(z) - mapZ;
         return cx >= 0 && cz >= 0 && cx < 256 && cz < 256 ? cz * 256 + cx : -1;
      }
   }

   private static double groundAt(MinecraftClient mc, double x, double z) {
      int i = cell(x, z);
      return i >= 0 && SURF[i] != 0 ? SURF[i] / 16.0 - 1024.0 : mc.world.getTopY(Type.MOTION_BLOCKING, (int)Math.floor(x), (int)Math.floor(z));
   }

   public static String debugColumn(double x, double z) {
      int i = cell(x, z);
      return i < 0
         ? "outside (map at " + mapX + "," + mapZ + ")"
         : "surf="
            + (SURF[i] == 0 ? "?" : String.valueOf(SURF[i] / 16.0 - 1024.0))
            + " mat="
            + MAT[i]
            + " drip="
            + DRIP[i]
            + " wet="
            + wetness
            + " snowLying="
            + snowLying
            + " snowK="
            + snowK
            + " rain="
            + rainK
            + " rip="
            + rippleK;
   }

   private static byte matAt(double x, double z) {
      int i = cell(x, z);
      return i >= 0 && SURF[i] != 0 ? MAT[i] : 2;
   }

   public static void wetGround() {
      Ambience r = Ambience.get();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (r != null
         && r.isEnabled()
         && mc.world != null
         && mc.player != null
         && AtmosphereFx.captured()
         && effectsWorld == mc.world
         && mapX != Integer.MIN_VALUE
         && (
            !(wetness <= 0.002F)
               || !(snowLying <= 0.002F)
               || rippleK > 0.0F && r.ripples.getRawValue()
               || realFire
               || r.realWater.getRawValue()
               || r.leafSway.getRawValue()
         )) {
         Framebuffer fb = mc.getFramebuffer();
         if (fb != null && fb.getColorAttachment() != null && fb.getDepthAttachment() != null) {
            int w = fb.textureWidth;
            int h = fb.textureHeight;
            if (scene == null || w != sceneW || h != sceneH) {
               if (sceneView != null) {
                  sceneView.close();
               }

               if (scene != null) {
                  scene.close();
               }

               scene = RenderSystem.getDevice().createTexture(() -> "client:wet_world_scene", 5, TextureFormat.RGBA8, w, h, 1, 1);
               sceneView = RenderSystem.getDevice().createTextureView(scene);
               sceneW = w;
               sceneH = h;
            }

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(fb.getColorAttachment(), scene, 0, 0, 0, 0, 0, w, h);
            Matrix4f forward = new Matrix4f(AtmosphereFx.projection()).mul(AtmosphereFx.view());
            Matrix4f inverse = AtmosphereFx.screenToWorld();
            Vec3d cam = AtmosphereFx.cameraPos();
            double wrapX = 4096.0 * Math.floor(cam.x / 4096.0);
            double wrapZ = 4096.0 * Math.floor(cam.z / 4096.0);
            Vector3f camWrapped = new Vector3f((float)(cam.x - wrapX), (float)cam.y, (float)(cam.z - wrapZ));
            float seconds = (float)(now() % 3600000L / 1000.0);
            if (snowLying > 0.002F) {
               updateMelt(mc, r);
            }

            float meltOX = Double.isNaN(meltX) ? -1000000.0F : (float)(meltX - wrapX);
            float meltOZ = Double.isNaN(meltX) ? -1000000.0F : (float)(meltZ - wrapZ);
            int steps = r.quality.is("Low") ? 22 : (r.quality.is("High") ? 46 : 34);
            float day = 1.0F - mc.world.getAmbientDarkness() / 11.0F;
            if (rainBytes == null) {
               rainBytes = MemoryUtil.memAlloc(6240);
            }

            rainBytes.clear();
            rainBytes.putFloat(seconds).putFloat(r.reflections.getValue()).putFloat(r.puddles.getValue()).putFloat(r.ripples.getRawValue() ? rippleK : 0.0F);
            rainBytes.putFloat(wetness).putFloat(snowLying).putFloat((float)(mapX - wrapX)).putFloat((float)(mapZ - wrapZ));
            rainBytes.putFloat(meltOX).putFloat(meltOZ).putFloat(256.0F).putFloat(steps);
            rainBytes.putFloat(day)
               .putFloat(testDebug ? 1.0F : 0.0F)
               .putFloat((float)(mc.player.getX() - wrapX))
               .putFloat((float)(mc.player.getZ() - wrapZ));
            rainBytes.putFloat(r.meltRadius.getValue())
               .putFloat(soak)
               .putFloat((realFire ? 1.0F : 0.0F) + (r.realWater.getRawValue() ? 2.0F : 0.0F))
               .putFloat(r.leafSway.getRawValue() ? 0.05F + r.fallingWind.getValue() : 0.0F);
            boolean under = mc.gameRenderer.getCamera().getSubmersionType() == CameraSubmersionType.WATER;
            int wcol = BiomeColors.getWaterColor(mc.world, mc.player.getBlockPos());
            float k = waterColAt == 0L ? 1.0F : Math.min(1.0F, (float)(now() - waterColAt) / 1500.0F);
            waterColAt = now();
            waterR = waterR + ((wcol >> 16 & 0xFF) / 255.0F - waterR) * k;
            waterG = waterG + ((wcol >> 8 & 0xFF) / 255.0F - waterG) * k;
            waterB = waterB + ((wcol & 0xFF) / 255.0F - waterB) * k;
            rainBytes.putFloat(under && r.realWater.getRawValue() ? 1.0F : 0.0F).putFloat(waterR).putFloat(waterG).putFloat(waterB);
            long nowMs = now();

            for (int i = 0; i < 384; i++) {
               float age = (float)(nowMs - IMPACT_AT[i]) / 1000.0F;
               boolean live = IMPACT_SIZE[i] > 0.0F && age >= 0.0F && age < (IMPACT_SIZE[i] > 1.0F ? 0.9F : 0.6F) && rippleK > 0.0F;
               rainBytes.putFloat(live ? (float)(IMPACT_X[i] - wrapX) : 0.0F)
                  .putFloat(live ? (float)(IMPACT_Z[i] - wrapZ) : 0.0F)
                  .putFloat(live ? age : 0.0F)
                  .putFloat(live ? IMPACT_SIZE[i] : 0.0F);
            }

            rainBytes.flip();
            if (rainData == null) {
               rainData = RenderSystem.getDevice().createBuffer(() -> "client:rain_data", 136, 6240L);
            }

            encoder.writeToBuffer(rainData.slice(), rainBytes);
            GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().write(inverse, new Vector4f(seconds, 0.0F, 0.0F, 0.0F), camWrapped, forward);
            GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : fb.getColorAttachmentView();
            GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            RenderPass pass = encoder.createRenderPass(() -> "Goobaa wet ground", color, OptionalInt.empty());

            try {
               pass.setPipeline(WET);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("DynamicTransforms", uniforms);
               pass.setUniform("RainData", rainData);
               pass.bindTexture("SceneSampler", sceneView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
               pass.bindTexture("DepthSampler", fb.getDepthAttachmentView(), nearest);
               pass.bindTexture("MeltSampler", meltView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
               pass.bindTexture("MapSampler", mapView(), nearest);
               pass.bindTexture("AnimSampler", animView(), nearest);
               pass.draw(0, 3);
            } catch (Throwable var31) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var30) {
                     var31.addSuppressed(var30);
                  }
               }

               throw var31;
            }

            if (pass != null) {
               pass.close();
            }
         }
      }
   }

   private static GpuTextureView meltView() {
      if (meltTexture == null) {
         meltTexture = new NativeImageBackedTexture(() -> "goobaa snow melt", 256, 256, false);
         MinecraftClient.getInstance().getTextureManager().registerTexture(MELT_ID, meltTexture);
      }

      return meltTexture.getGlTextureView();
   }

   private static void updateMelt(MinecraftClient mc, Ambience r) {
      if (mc.player != null) {
         long now = now();
         if (meltAt == 0L || now - meltAt >= 25L || meltWorld != mc.world) {
            float dt = meltAt == 0L ? 0.0F : Math.min(0.25F, (float)(now - meltAt) / 1000.0F);
            meltAt = now;
            double px = mc.player.getX();
            double pz = mc.player.getZ();
            if (meltWorld == mc.world && !Double.isNaN(meltX)) {
               if (px - meltX < 20.0 || px - meltX > 108.0 || pz - meltZ < 20.0 || pz - meltZ > 108.0) {
                  double nx = Math.floor(px) - 64.0;
                  double nz = Math.floor(pz) - 64.0;
                  int sx = (int)Math.round((nx - meltX) * 2.0);
                  int sz = (int)Math.round((nz - meltZ) * 2.0);
                  float[] old = (float[])MELTED.clone();
                  Arrays.fill(MELTED, 0.0F);
                  Arrays.fill(FREEZING, false);

                  for (int z = 0; z < 256; z++) {
                     for (int x = 0; x < 256; x++) {
                        int ox = x + sx;
                        int oz = z + sz;
                        if (ox >= 0 && oz >= 0 && ox < 256 && oz < 256) {
                           MELTED[z * 256 + x] = old[oz * 256 + ox];
                        }
                     }
                  }

                  meltX = nx;
                  meltZ = nz;
                  anyMelt = true;
               }
            } else {
               Arrays.fill(MELTED, 0.0F);
               Arrays.fill(FREEZING, false);
               meltWorld = mc.world;
               meltX = Math.floor(px) - 64.0;
               meltZ = Math.floor(pz) - 64.0;
               anyMelt = true;
            }

            float radius = r.meltRadius.getValue();
            float speed = r.meltSpeed.getValue();
            if (!(radius <= 0.0F) || anyMelt) {
               boolean refreeze = r.refreeze.getRawValue();
               int cx = (int)Math.floor((px - meltX) * 2.0);
               int cz = (int)Math.floor((pz - meltZ) * 2.0);
               int reach = (int)Math.ceil(radius * 2.0) + 2;
               float thaw = dt * 0.4F * speed;
               float back = dt / 9.0F;
               boolean some = false;

               for (int i = 0; i < MELTED.length; i++) {
                  float m = MELTED[i];
                  if (!(m <= 0.0F)) {
                     some = true;
                     if (!FREEZING[i]) {
                        m = Math.min(1.0F, m + thaw);
                        if (m >= 1.0F && refreeze) {
                           FREEZING[i] = true;
                        }
                     } else {
                        m = Math.max(0.0F, m - back);
                        if (m <= 0.0F) {
                           FREEZING[i] = false;
                        }
                     }

                     MELTED[i] = m;
                  }
               }

               if (radius > 0.0F) {
                  for (int dz = -reach; dz <= reach; dz++) {
                     for (int dx = -reach; dx <= reach; dx++) {
                        int xx = cx + dx;
                        int z = cz + dz;
                        if (xx >= 0 && z >= 0 && xx < 256 && z < 256) {
                           double wx = meltX + (xx + 0.5) / 2.0 - px;
                           double wz = meltZ + (z + 0.5) / 2.0 - pz;
                           double d = Math.sqrt(wx * wx + wz * wz);
                           if (!(d > radius)) {
                              float k = (float)(1.0 - d / radius);
                              int ix = z * 256 + xx;
                              MELTED[ix] = Math.min(1.0F, MELTED[ix] + dt * speed * 0.6F * (0.35F + 0.65F * k));
                              FREEZING[ix] = false;
                              some = true;
                           }
                        }
                     }
                  }
               }

               boolean upload = some || anyMelt;
               anyMelt = some;
               if (upload) {
                  meltView();
                  NativeImage image = meltTexture.getImage();
                  if (image != null) {
                     for (int z = 0; z < 256; z++) {
                        for (int xx = 0; xx < 256; xx++) {
                           int v = Math.round(MELTED[z * 256 + xx] * 255.0F);
                           image.setColorArgb(xx, z, 0xFF000000 | v << 16 | v << 8 | v);
                        }
                     }

                     meltTexture.upload();
                  }
               }
            }
         }
      }
   }

   static void clearMelt() {
      Arrays.fill(MELTED, 0.0F);
      Arrays.fill(FREEZING, false);
      meltX = Double.NaN;
      meltAt = 0L;
      anyMelt = true;
   }

   private static void impactSized(double x, double z, long now, boolean water, float size) {
      impact(x, z, now, water);
      IMPACT_SIZE[(impactNext + 384 - 1) % 384] = water ? 1.0F + size : size;
   }

   private static void landings(MinecraftClient mc, Ambience r, long now) {
      if (!(wetness < 0.25F) && r.splashes.getRawValue()) {
         Set<Integer> seen = new HashSet<>();
         Box box = mc.player.getBoundingBox().expand(16.0);

         for (Entity e : mc.world.getEntitiesByClass(Entity.class, box, en -> en instanceof ItemEntity || en instanceof FallingBlockEntity)) {
            int id = e.getId();
            seen.add(id);
            int state = e.isTouchingWater() ? 2 : (e.isOnGround() ? 1 : 0);
            Integer was = LANDING.put(id, state);
            if (was != null && was == 0 && state != 0) {
               boolean big = e instanceof FallingBlockEntity;
               int i = cell(e.getX(), e.getZ());
               if (i >= 0 && SURF[i] != 0) {
                  byte mat = MAT[i];
                  double ground = SURF[i] / 16.0 - 1024.0;
                  if (mat != 6 && mat != 4 && mat != 7 && !(Math.abs(e.getY() - ground) > 0.4)) {
                     testLandings++;
                     if (state != 2 && mat != 5) {
                        splash(e.getX(), ground + 0.01, e.getZ(), now, big ? 5 : 6);
                        if (mat != 1 && r.ripples.getRawValue()) {
                           impactSized(e.getX(), e.getZ(), now, false, big ? 0.36F : 0.2F);
                        }
                     } else {
                        splash(e.getX(), ground + 0.01, e.getZ(), now, 1);
                        if (r.ripples.getRawValue()) {
                           impactSized(e.getX(), e.getZ(), now, true, big ? 0.5F : 0.36F);
                        }
                     }
                  }
               }
            }
         }

         LANDING.keySet().retainAll(seen);
      } else {
         LANDING.clear();
      }
   }

   private static void feet(MinecraftClient mc, Ambience r, long now) {
      ClientPlayerEntity p = mc.player;
      boolean on = p.isOnGround();
      if (!on) {
         airTop = wasOnGround ? p.getY() : Math.max(airTop, p.getY());
      }

      boolean landed = on && !wasOnGround && airTop - p.getY() > 0.3;
      wasOnGround = on;
      double fx = p.getX();
      double fz = p.getZ();
      double moved = Math.hypot(fx - lastFx, fz - lastFz);
      lastFx = fx;
      lastFz = fz;
      if (!(wetness < 0.25F) && !p.isTouchingWater() && r.splashes.getRawValue() && on) {
         int i = cell(fx, fz);
         if (i >= 0 && SURF[i] != 0) {
            byte mat = MAT[i];
            double ground = SURF[i] / 16.0 - 1024.0;
            if (mat != 6 && mat != 4 && mat != 7 && !(Math.abs(p.getY() - ground) > 0.2)) {
               boolean ripples = mat != 1 && r.ripples.getRawValue();
               if (landed) {
                  splash(fx, ground + 0.01, fz, now, 5);

                  for (int k = 0; k < 4; k++) {
                     double a = RANDOM.nextDouble() * Math.PI * 2.0;
                     double d = 0.1 + RANDOM.nextDouble() * 0.25;
                     splash(fx + Math.cos(a) * d, ground + 0.01, fz + Math.sin(a) * d, now, 6);
                  }

                  if (ripples) {
                     impactSized(fx, fz, now, false, 0.34F + RANDOM.nextFloat() * 0.08F);

                     for (int k = 0; k < 3; k++) {
                        double a = RANDOM.nextDouble() * Math.PI * 2.0;
                        double d = 0.15 + RANDOM.nextDouble() * 0.2;
                        impactSized(fx + Math.cos(a) * d, fz + Math.sin(a) * d, now, false, 0.16F + RANDOM.nextFloat() * 0.08F);
                     }
                  }

                  stepDist = 0.0;
               } else if (moved < 1.0) {
                  stepDist += moved;
                  if (stepDist > 0.6 && (rainK > 0.0F || wetness > 0.6F)) {
                     stepDist = 0.0;
                     double ox = (RANDOM.nextDouble() - 0.5) * 0.3;
                     double oz = (RANDOM.nextDouble() - 0.5) * 0.3;
                     splash(fx + ox, ground + 0.01, fz + oz, now, 6);
                     if (ripples) {
                        impactSized(fx + ox, fz + oz, now, false, 0.14F + RANDOM.nextFloat() * 0.06F);
                     }
                  }
               }
            }
         }
      }
   }

   private static void impact(double x, double z, long now, boolean water) {
      int i = impactNext;
      impactNext = (impactNext + 1) % 384;
      IMPACT_X[i] = x;
      IMPACT_Z[i] = z;
      IMPACT_AT[i] = now;
      float s = RANDOM.nextFloat();
      IMPACT_SIZE[i] = water ? 1.12F + s * 0.34F : 0.07F + s * s * 0.17F;
   }

   static void clear() {
      RAIN.clear();
      SNOW.clear();
      SPLASHES.clear();
      DRIPS.clear();
      SMOKE.clear();
      SPARKS.clear();
      TORCHES.clear();
      EMBERS.clear();
      Arrays.fill(IMPACT_SIZE, 0.0F);
      last = 0L;
      rippleK = 0.0F;
      snowK = 0.0F;
      rainK = 0.0F;
      mapX = Integer.MIN_VALUE;
      Arrays.fill(SURF, '\u0000');
      Arrays.fill(DRIP, Float.NaN);
      Arrays.fill(FORM, 1.0F);
      Arrays.fill(HEATS, 0.0F);
      Arrays.fill(FIREK, (byte)0);
      mapDirty = true;
      animDirty = true;
   }

   private static double wrap(double v, double c, double r) {
      double d = v - c;
      return d >= -r && d < r ? v : c + (d + r - 2.0 * r * Math.floor((d + r) / (2.0 * r))) - r;
   }

   static void fall(Matrix4f view, Vec3d cam, long now, Ambience r) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null && mc.player != null) {
         tick(mc, r, now);
         updateMap(mc, r);
         float dt = last == 0L ? 0.0F : Math.min(0.1F, (float)(now - last) / 1000.0F);
         last = now;
         if (rainK <= 0.0F
            && snowK <= 0.0F
            && DRIPS.isEmpty()
            && SPLASHES.isEmpty()
            && wetness <= 0.0F
            && snowLying <= 0.0F
            && !realFire
            && SMOKE.isEmpty()
            && SPARKS.isEmpty()
            && EMBERS.isEmpty()) {
            RAIN.clear();
            SNOW.clear();
         } else {
            if (!flakeTexture) {
               makeFlake();
            }

            float q = quality(r);
            float day = 1.0F - mc.world.getAmbientDarkness() / 11.0F;
            float light = 0.3F + 0.7F * day;
            Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
            VertexConsumer lines = imm.getBuffer(STREAKS);
            if (rainK > 0.0F) {
               rain(mc, lines, view, cam, now, dt, r, q, light);
            } else {
               RAIN.clear();
            }

            SPLASHES.removeIf(s -> now - s.born > (s.kind != 3 && s.kind != 5 ? 450L : 900L));
            feet(mc, r, now);
            landings(mc, r, now);
            imm.draw(STREAKS);
            VertexConsumer soft = imm.getBuffer(FLAKES);
            Matrix4f inv = new Matrix4f(view).invert();
            Vector3f right = inv.transformDirection(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
            Vector3f up = inv.transformDirection(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
            if (snowK > 0.0F) {
               snow(mc, soft, view, cam, now, dt, r, q, light, right, up);
            } else {
               SNOW.clear();
            }

            drips(mc, soft, view, cam, now, dt, r, q, light);
            drawDroplets(soft, view, cam, now, light, right, up);
            if (!SMOKE.isEmpty()) {
               drawSmoke(soft, view, cam, now, light, right, up, r);
            }

            imm.draw(FLAKES);
            if (realFire) {
               if (!fireTexture) {
                  makeFire();
               }

               VertexConsumer fire = imm.getBuffer(FIRE);
               fireFx(mc, fire, view, cam, now);
               imm.draw(FIRE);
               BURNING.clear();
               VertexConsumer flames = imm.getBuffer(FLAMES);
               flames(mc, flames, view, cam);
               imm.draw(FLAMES);
               if (!BURNING.isEmpty()) {
                  VertexConsumer glow = imm.getBuffer(FIRE);
                  Vector3f upG = new Vector3f(0.0F, 1.0F, 0.0F);

                  for (float[] bf : BURNING) {
                     quadFire(glow, view, bf[0], bf[1] + bf[4] * 0.3F, bf[2], cam, upG, bf[3] * 1.8F, bf[4] * 0.42F, 1, 255, 130, 40, 40);
                  }

                  imm.draw(FIRE);
               }
            }
         }
      }
   }

   private static void rain(MinecraftClient mc, VertexConsumer out, Matrix4f view, Vec3d cam, long now, float dt, Ambience r, float q, float light) {
      int want = Math.round(890.0F * r.fallingIntensity.getValue() * q);

      while (RAIN.size() < want) {
         RAIN.add(rainDrop(mc, cam, true));
      }

      while (RAIN.size() > want) {
         RAIN.remove(RAIN.size() - 1);
      }

      float wind = r.fallingWind.getValue() * 4.0F;
      boolean splashes = r.splashes.getValue();
      int splashCap = Math.round(900.0F * q);

      for (int i = 0; i < RAIN.size(); i++) {
         RainFx.Drop d = RAIN.get(i);
         boolean inLeaves = d.through && d.y > d.canopyBottom;
         float stutter = inLeaves ? (hash(i, (int)(now / 180L)) < 0.4F ? 0.0F : 0.28F) : 1.0F;
         d.y = d.y - d.speed * dt * stutter;
         d.x = wrap(d.x + wind * dt * (inLeaves ? 0.2F : 1.0F), cam.x, 14.0);
         d.z = wrap(d.z, cam.z, 14.0);
         double ground = d.through ? d.under : groundAt(mc, d.x, d.z);
         if (!d.through && d.y <= ground && matAt(d.x, d.z) == 4) {
            int ci = cell(d.x, d.z);
            float roll = RANDOM.nextFloat();
            boolean hasUnder = ci >= 0 && !Float.isNaN(DRIP[ci]);
            float thick = hasUnder ? (float)Math.max(1.0, (ground - DRIP[ci]) / 1.5) : 9.0F;
            if (roll < 0.5F) {
               if (splashes && SPLASHES.size() < splashCap && Math.abs(ground - cam.y) < 14.0) {
                  splash(d.x, ground + 0.01, d.z, now, 2);
               }

               RAIN.set(i, rainDrop(mc, cam, false));
            } else if (roll < 0.5F + 0.3F / thick && hasUnder && DRIPS.size() < 160) {
               RainFx.Drip dp = new RainFx.Drip();
               dp.x = d.x;
               dp.z = d.z;
               dp.y = DRIP[ci] - 0.005;
               dp.land = LAND[ci];
               dp.landMat = LAND_MAT[ci];
               dp.born = now;
               dp.grow = 0.3F + RANDOM.nextFloat() * 0.9F;
               dp.size = 0.012F + RANDOM.nextFloat() * 0.006F;
               DRIPS.add(dp);
               RAIN.set(i, rainDrop(mc, cam, false));
            } else if (roll < 0.5F + 0.5F / thick && hasUnder) {
               d.through = true;
               d.under = LAND[ci];
               d.canopyBottom = DRIP[ci];
               d.size *= 0.5F;
               d.alpha *= 0.8F;
            } else {
               RAIN.set(i, rainDrop(mc, cam, false));
            }
         } else if (d.y <= ground) {
            byte mat = d.through ? 2 : matAt(d.x, d.z);
            if (splashes && SPLASHES.size() < splashCap && mat != 4 && mat != 6 && mat != 7 && Math.abs(ground - cam.y) < 14.0) {
               splash(d.x, ground + 0.01, d.z, now, mat == 5 ? 1 : (mat == 1 ? 4 : 0));
            }

            double ix = d.x - cam.x;
            double iz = d.z - cam.z;
            double reach = r.quality.is("Low") ? 6.0 : (r.quality.is("High") ? 11.0 : 8.5);
            if (ix * ix + iz * iz < reach * reach && mat != 4 && mat != 6 && mat != 7 && Math.abs(ground - cam.y) < 12.0) {
               impact(d.x, d.z, now, mat == 5);
            }

            RAIN.set(i, rainDrop(mc, cam, false));
         } else if (d.y < cam.y - 10.0) {
            RAIN.set(i, rainDrop(mc, cam, false));
         }
      }

      Vector3f dir = new Vector3f(wind, -15.0F, 0.0F).normalize();
      int cr = Math.round(232.0F * light);
      int cg = Math.round(238.0F * light);
      int cb = Math.round(250.0F * light);

      for (RainFx.Drop d : RAIN) {
         float x = (float)(d.x - cam.x);
         float y = (float)(d.y - cam.y);
         float z = (float)(d.z - cam.z);
         Vector3f head = new Vector3f(x, y, z);
         Vector3f tail = new Vector3f(dir).mul(-d.size).add(head);
         float dist = head.length();
         float hd = (float)Math.sqrt(x * x + z * z);
         float fade = rainK * d.alpha * Math.min(1.0F, dist / 1.5F) * smooth(14.0F, 9.099999F, hd);
         Vector3f side = new Vector3f(dir).cross(head);
         if (!(side.lengthSquared() < 1.0E-8F) && !(fade <= 0.004F)) {
            side.normalize(0.0055F + dist * 6.0E-4F);
            int a = Math.round(fade * 255.0F);
            out.vertex(view, head.x - side.x, head.y - side.y, head.z - side.z).color(cr, cg, cb, a);
            out.vertex(view, head.x + side.x, head.y + side.y, head.z + side.z).color(cr, cg, cb, a);
            out.vertex(view, tail.x + side.x, tail.y + side.y, tail.z + side.z).color(cr, cg, cb, 0);
            out.vertex(view, tail.x - side.x, tail.y - side.y, tail.z - side.z).color(cr, cg, cb, 0);
         }
      }
   }

   private static RainFx.Drop rainDrop(MinecraftClient mc, Vec3d cam, boolean anywhere) {
      RainFx.Drop d = new RainFx.Drop();
      d.x = cam.x + (RANDOM.nextDouble() * 2.0 - 1.0) * 14.0;
      d.z = cam.z + (RANDOM.nextDouble() * 2.0 - 1.0) * 14.0;
      d.y = cam.y + (anywhere ? -4.0 + RANDOM.nextDouble() * 20.0 : 16.0 * (0.75 + RANDOM.nextDouble() * 0.25));
      d.speed = 13.0F + RANDOM.nextFloat() * 6.0F;
      d.size = 0.6F + RANDOM.nextFloat() * 0.5F;
      d.alpha = 0.22F + RANDOM.nextFloat() * 0.3F;
      return d;
   }

   private static void splash(double x, double y, double z, long now, int kind) {
      RainFx.Splash s = new RainFx.Splash();
      s.x = x;
      s.y = y;
      s.z = z;
      s.born = now;
      s.seed = RANDOM.nextInt();
      s.kind = kind;
      SPLASHES.add(s);
   }

   private static float hash(int seed, int k) {
      int h = seed * -1640531535 + k * -2048144777;
      h ^= h >>> 15;
      h *= 739982445;
      h ^= h >>> 12;
      return (h & 16777215) / 1.6777216E7F;
   }

   private static float smooth(float e0, float e1, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static void drawRings(VertexConsumer out, Matrix4f view, Vec3d cam, long now, float light) {
      SPLASHES.removeIf(sx -> now - sx.born > (sx.kind == 3 ? 900L : (sx.kind == 1 ? 1100L : (sx.kind == 4 ? 450L : 800L))));
      int lr = Math.round(215.0F * light);
      int lg = Math.round(225.0F * light);
      int lb = Math.round(238.0F * light);

      for (RainFx.Splash s : SPLASHES) {
         if (s.kind != 3 && s.kind != 4) {
            boolean water = s.kind == 1;
            float life = water ? 1100.0F : 600.0F;
            float k = (float)(now - s.born) / life;
            if (!(k >= 1.0F)) {
               float x = (float)(s.x - cam.x);
               float y = (float)(s.y - cam.y);
               float z = (float)(s.z - cam.z);
               float camDist = (float)Math.sqrt(x * x + y * y + z * z);
               float near = smooth(18.0F, 10.0F, camDist);
               if (!(near <= 0.0F)) {
                  float grow = 1.0F - (1.0F - k) * (1.0F - k);
                  float maxR = (water ? 0.34F : 0.13F) * (0.75F + 0.5F * hash(s.seed, 77));
                  float front = 0.015F + grow * maxR;
                  float gap = 0.022F + grow * (water ? 0.03F : 0.02F);
                  int crests = water ? 4 : 2;
                  float fade = (float)Math.pow(1.0F - k, 1.5) * near;
                  int seg = camDist < 6.0F ? 20 : 14;

                  for (int ci = 0; ci < crests; ci++) {
                     float rad = front - ci * gap;
                     if (rad <= 0.004F) {
                        break;
                     }

                     float strength = fade * (1.0F - ci * 0.22F) * Math.min(1.0F, rad / 0.03F);
                     int a = Math.round(strength * (water ? 120.0F : 60.0F));
                     int sh = Math.round(strength * (water ? 55.0F : 40.0F));
                     float th = 0.006F + grow * 0.006F;

                     for (int i = 0; i < seg; i++) {
                        double a0 = (double)i / seg * Math.PI * 2.0;
                        double a1 = (double)(i + 1) / seg * Math.PI * 2.0;
                        float c0 = (float)Math.cos(a0);
                        float s0 = (float)Math.sin(a0);
                        float c1 = (float)Math.cos(a1);
                        float s1 = (float)Math.sin(a1);
                        out.vertex(view, x + c0 * (rad - th), y, z + s0 * (rad - th)).color(lr, lg, lb, 0);
                        out.vertex(view, x + c1 * (rad - th), y, z + s1 * (rad - th)).color(lr, lg, lb, 0);
                        out.vertex(view, x + c1 * rad, y, z + s1 * rad).color(lr, lg, lb, a);
                        out.vertex(view, x + c0 * rad, y, z + s0 * rad).color(lr, lg, lb, a);
                        out.vertex(view, x + c0 * rad, y, z + s0 * rad).color(lr, lg, lb, a);
                        out.vertex(view, x + c1 * rad, y, z + s1 * rad).color(lr, lg, lb, a);
                        out.vertex(view, x + c1 * (rad + th), y, z + s1 * (rad + th)).color(lr, lg, lb, 0);
                        out.vertex(view, x + c0 * (rad + th), y, z + s0 * (rad + th)).color(lr, lg, lb, 0);
                        float r2 = rad - th * 2.2F;
                        if (r2 > th) {
                           out.vertex(view, x + c0 * (r2 - th), y, z + s0 * (r2 - th)).color(10, 18, 28, 0);
                           out.vertex(view, x + c1 * (r2 - th), y, z + s1 * (r2 - th)).color(10, 18, 28, 0);
                           out.vertex(view, x + c1 * r2, y, z + s1 * r2).color(10, 18, 28, sh);
                           out.vertex(view, x + c0 * r2, y, z + s0 * r2).color(10, 18, 28, sh);
                           out.vertex(view, x + c0 * r2, y, z + s0 * r2).color(10, 18, 28, sh);
                           out.vertex(view, x + c1 * r2, y, z + s1 * r2).color(10, 18, 28, sh);
                           out.vertex(view, x + c1 * (r2 + th), y, z + s1 * (r2 + th)).color(10, 18, 28, 0);
                           out.vertex(view, x + c0 * (r2 + th), y, z + s0 * (r2 + th)).color(10, 18, 28, 0);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void drawDroplets(VertexConsumer out, Matrix4f view, Vec3d cam, long now, float light, Vector3f right, Vector3f up) {
      Vector3f upW = new Vector3f(0.0F, 1.0F, 0.0F);

      for (RainFx.Splash s : SPLASHES) {
         float t = (float)(now - s.born) / 1000.0F;
         boolean puff = s.kind == 3;
         float sx = (float)(s.x - cam.x);
         float sy = (float)(s.y - cam.y);
         float sz = (float)(s.z - cam.z);
         float camDist = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
         if (!(camDist > 18.0F)) {
            float near = smooth(18.0F, 12.0F, camDist);
            if (!puff) {
               boolean soil = s.kind == 4;
               boolean onWater = s.kind == 1;
               boolean land = s.kind == 5;
               boolean step = s.kind == 6;
               float life = land ? 0.34F : (step ? 0.2F : (soil ? 0.14F : 0.22F));
               if (t < life) {
                  float k = t / life;
                  float scale = (land ? 2.8F : (step ? 1.4F : (soil ? 0.6F : 1.0F))) * (0.8F + 0.4F * hash(s.seed, 90));
                  float rc = (0.015F + 0.09F * (float)Math.sqrt(k)) * scale;
                  float hgt = 0.07F * scale * (float)Math.sin(Math.PI * Math.min(1.0F, k * 1.15F));
                  int beads = land ? 18 : (step ? 11 : 9);
                  int cc = Math.round(232.0F * light);
                  int cb = Math.round(248.0F * light);

                  for (int j = 0; j < beads; j++) {
                     float ang = (j + hash(s.seed, 100 + j) * 0.6F) / beads * 6.2832F;
                     float bx = sx + (float)Math.cos(ang) * rc;
                     float bz = sz + (float)Math.sin(ang) * rc;
                     float bh = hgt * (0.7F + 0.6F * hash(s.seed, 120 + j));
                     Vector3f side = new Vector3f(bx, sy, bz).cross(upW);
                     if (!(side.lengthSquared() < 1.0E-6F)) {
                        side.normalize();
                        int ba = Math.round((1.0F - k * k) * 210.0F * near);
                        quad(out, view, bx, sy + bh * 0.5F, bz, side, upW, 0.005F * scale, bh * 0.5F + 0.002F, cc, cc, cb, Math.round(ba * 0.55F));
                        quad(out, view, bx, sy + bh, bz, side, upW, 0.009F * scale, 0.011F * scale, cc, cc, cb, ba);
                     }
                  }
               }

               if (onWater && t > 0.07F && t < 0.32F) {
                  float k = (t - 0.07F) / 0.25F;
                  float jh = 0.07F * (float)Math.sin(Math.PI * k) * (0.8F + 0.4F * hash(s.seed, 91));
                  Vector3f side = new Vector3f(sx, sy, sz).cross(upW);
                  if (side.lengthSquared() > 1.0E-6F && jh > 0.003F) {
                     side.normalize();
                     int c = Math.round(232.0F * light);
                     int ja = Math.round((1.0F - k) * 190.0F * near);
                     quad(out, view, sx, sy + jh * 0.5F, sz, side, upW, 0.004F, jh * 0.5F, c, c, Math.round(248.0F * light), Math.round(ja * 0.6F));
                     quad(out, view, sx, sy + jh + 0.005F, sz, side, upW, 0.007F, 0.009F, c, c, Math.round(248.0F * light), ja);
                  }
               }
            }

            boolean big = s.kind == 5;
            boolean stepK = s.kind == 6;
            int n = puff ? 5 : (big ? 12 : (stepK ? 4 : 2 + (int)(hash(s.seed, 0) * 2.5F)));
            float spray = big ? 2.4F : (stepK ? 1.3F : 1.0F);

            for (int jx = 0; jx < n; jx++) {
               float ang = hash(s.seed, jx * 3 + 1) * 6.2832F;
               float out1 = puff ? 0.25F + hash(s.seed, jx * 3 + 2) * 0.3F : (0.25F + hash(s.seed, jx * 3 + 2) * 0.35F) * spray;
               float upV = puff ? 0.35F + hash(s.seed, jx * 3 + 3) * 0.3F : (0.5F + hash(s.seed, jx * 3 + 3) * 0.55F) * (big ? 1.9F : (stepK ? 1.2F : 1.0F));
               float g = puff ? 1.2F : 9.8F;
               float dy = upV * t - 0.5F * g * t * t;
               if (!(dy < -0.005F)) {
                  float lifex = puff ? 0.9F : 2.0F * upV / g;
                  float k = Math.min(1.0F, t / lifex);
                  float x = sx + (float)Math.cos(ang) * out1 * t;
                  float y = sy + dy;
                  float z = sz + (float)Math.sin(ang) * out1 * t;
                  float alpha = (puff ? 0.7F * (1.0F - k) : 0.9F * (1.0F - k * k)) * near;
                  if (puff) {
                     float size = 0.03F * (1.0F - k * 0.5F);
                     int c = Math.round(250.0F * light);
                     quad(out, view, x, y, z, right, up, size, size, c, c, Math.round(255.0F * light), Math.round(alpha * 255.0F));
                  } else {
                     float vy = upV - g * t;
                     float size = (0.008F + hash(s.seed, jx + 40) * 0.005F) * (big ? 1.5F : 1.0F);
                     float stretch = 1.0F + Math.min(2.2F, (float)Math.sqrt(vy * vy + out1 * out1) * 0.9F);
                     Vector3f side = new Vector3f(x, y, z).cross(upW);
                     if (!(side.lengthSquared() < 1.0E-6F)) {
                        side.normalize();
                        int c = Math.round(236.0F * light);
                        quad(
                           out,
                           view,
                           x,
                           y,
                           z,
                           side,
                           upW,
                           size,
                           size * stretch,
                           c,
                           Math.round(242.0F * light),
                           Math.round(252.0F * light),
                           Math.round(alpha * 255.0F)
                        );
                     }
                  }
               }
            }
         }
      }
   }

   private static void quad(
      VertexConsumer out, Matrix4f view, float x, float y, float z, Vector3f right, Vector3f up, float sw, float sh, int r, int g, int b, int a
   ) {
      quadCell(out, view, x, y, z, right, up, sw, sh, 0, r, g, b, a);
   }

   private static void quadCell(
      VertexConsumer out, Matrix4f view, float x, float y, float z, Vector3f right, Vector3f up, float sw, float sh, int cell, int r, int g, int b, int a
   ) {
      if (a > 0) {
         float u0 = (cell & 1) * 0.5F;
         float v0 = (cell >> 1) * 0.5F;
         float u1 = u0 + 0.5F;
         float v1 = v0 + 0.5F;
         float rx = right.x * sw;
         float ry = right.y * sw;
         float rz = right.z * sw;
         float ux = up.x * sh;
         float uy = up.y * sh;
         float uz = up.z * sh;
         out.vertex(view, x - rx - ux, y - ry - uy, z - rz - uz).texture(u0, v1).color(r, g, b, a);
         out.vertex(view, x + rx - ux, y + ry - uy, z + rz - uz).texture(u1, v1).color(r, g, b, a);
         out.vertex(view, x + rx + ux, y + ry + uy, z + rz + uz).texture(u1, v0).color(r, g, b, a);
         out.vertex(view, x - rx + ux, y - ry + uy, z - rz + uz).texture(u0, v0).color(r, g, b, a);
      }
   }

   private static void drips(MinecraftClient mc, VertexConsumer out, Matrix4f view, Vec3d cam, long now, float dt, Ambience r, float q, float light) {
      boolean on = r.leafDrips.getRawValue();
      float rainRate = on ? (rainK + (1.0F - rainK) * wetness * 0.35F) * 26.0F * q : 0.0F;
      float snowRate = on ? snowK * snowLying * 1.6F * q : 0.0F;
      if (snowK > 0.0F) {
         rainRate *= 1.0F - snowK;
      }

      dripCarry += (rainRate + snowRate) * dt;
      int tries = 0;

      while (dripCarry >= 1.0F && tries++ < 12 && DRIPS.size() < 160) {
         boolean snow = RANDOM.nextFloat() * (rainRate + snowRate) < snowRate;
         double x = cam.x + (RANDOM.nextDouble() * 2.0 - 1.0) * 18.0;
         double z = cam.z + (RANDOM.nextDouble() * 2.0 - 1.0) * 18.0;
         int i = cell(x, z);
         if (i < 0 || Float.isNaN(DRIP[i]) || !(Math.abs(DRIP[i] - cam.y) < 20.0)) {
            dripCarry = Math.min(dripCarry, 3.0F);
            break;
         }

         dripCarry--;
         RainFx.Drip d = new RainFx.Drip();
         d.x = Math.floor(x) + 0.08 + RANDOM.nextDouble() * 0.84;
         d.z = Math.floor(z) + 0.08 + RANDOM.nextDouble() * 0.84;
         d.y = DRIP[i] - 0.005;
         d.land = LAND[i];
         d.landMat = LAND_MAT[i];
         d.snow = snow;
         d.born = now;
         d.grow = snow ? 0.0F : 0.6F + RANDOM.nextFloat() * 1.2F;
         d.size = snow ? 0.045F + RANDOM.nextFloat() * 0.04F : 0.016F + RANDOM.nextFloat() * 0.008F;
         DRIPS.add(d);
      }

      dripCarry = Math.min(dripCarry, 6.0F);

      for (int k = DRIPS.size() - 1; k >= 0; k--) {
         RainFx.Drip d = DRIPS.get(k);
         float age = (float)(now - d.born) / 1000.0F;
         if (age > d.grow) {
            if (d.snow) {
               d.vy = Math.max(-3.2F, d.vy - 9.0F * dt);
            } else {
               d.vy = Math.max(-14.0F, d.vy - 20.0F * dt);
            }

            d.y = d.y + d.vy * dt;
            if (d.snow) {
               d.x = d.x + Math.sin(age * 3.0 + d.size * 90.0) * 0.12 * dt;
            }
         }

         if (d.y <= d.land) {
            if (d.landMat != 6 && d.landMat != 4 && Math.abs(d.land - cam.y) < 16.0 && SPLASHES.size() < 320) {
               splash(d.x, d.land + 0.01, d.z, now, d.snow ? 3 : (d.landMat == 5 ? 1 : (d.landMat == 1 ? 4 : 2)));
               if (!d.snow && d.landMat != 1 && d.landMat != 7) {
                  impact(d.x, d.z, now, d.landMat == 5);
               }
            }

            DRIPS.remove(k);
         }
      }

      Vector3f upW = new Vector3f(0.0F, 1.0F, 0.0F);

      for (RainFx.Drip dx : DRIPS) {
         float x = (float)(dx.x - cam.x);
         float y = (float)(dx.y - cam.y);
         float z = (float)(dx.z - cam.z);
         Vector3f side = new Vector3f(x, y, z).cross(upW);
         if (!(side.lengthSquared() < 1.0E-6F)) {
            side.normalize();
            float agex = (float)(now - dx.born) / 1000.0F;
            float grow = dx.grow <= 0.0F ? 1.0F : Math.min(1.0F, agex / dx.grow);
            float w = dx.size * (0.35F + 0.65F * grow);
            float h = w * (dx.snow ? 1.0F : 1.25F + Math.min(2.5F, -dx.vy * 0.18F));
            float dist = (float)Math.sqrt(x * x + y * y + z * z);
            float fade = smooth(20.0F, 14.0F, dist) * Math.min(1.0F, dist / 0.8F);
            int a = Math.round((dx.snow ? 0.9F : 0.7F) * fade * 255.0F);
            int c = Math.round((dx.snow ? 250 : 222) * light);
            int b = Math.round((dx.snow ? 255 : 240) * light);
            if (dx.snow) {
               Vector3f camR = new Vector3f(side);
               Vector3f camU = new Vector3f(x, y, z).cross(side).normalize();
               int seed = (int)(dx.born * 31L + (long)(dx.x * 977.0));
               float spread = 0.02F + Math.min(0.12F, agex * 0.09F);

               for (int j = 0; j < 7; j++) {
                  float ang = hash(seed, j) * 6.2832F + agex * (0.6F + hash(seed, j + 9));
                  float rad = spread * (0.3F + 0.7F * hash(seed, j + 20));
                  float ox = (float)Math.cos(ang) * rad;
                  float oy = (hash(seed, j + 30) - 0.5F) * spread * 1.6F;
                  float oz = (float)Math.sin(ang) * rad;
                  float fs = dx.size * (0.35F + 0.4F * hash(seed, j + 40)) * (j == 0 ? 1.4F : 1.0F);
                  int fa = Math.round(a * (j == 0 ? 1.0F : 0.75F) * (1.0F - Math.min(0.6F, agex * 0.25F)));
                  quad(out, view, x + ox, y + oy, z + oz, camR, camU, fs, fs, c, c, b, fa);
               }
            } else {
               quad(out, view, x, y - (agex < dx.grow ? h * 0.6F : 0.0F), z, side, upW, w, h, c, c, b, a);
            }
         }
      }
   }

   public static void ember(double x, double y, double z) {
      if (EMBERS.size() < 120) {
         RainFx.Ember e = new RainFx.Ember();
         e.x = x;
         e.y = y;
         e.z = z;
         e.born = now();
         e.vx = (RANDOM.nextFloat() - 0.5F) * 1.2F;
         e.vz = (RANDOM.nextFloat() - 0.5F) * 1.2F;
         e.vy = 2.2F + RANDOM.nextFloat() * 1.8F;
         e.life = 0.9F + RANDOM.nextFloat() * 0.6F;
         EMBERS.add(e);
      }
   }

   public static void flameParticle(double x, double y, double z, boolean soul, boolean small) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null) {
         BlockPos bp = BlockPos.ofFloored(x, y, z);
         BlockState bs = mc.world.getBlockState(bp);
         boolean torch = bs.getBlock() instanceof AbstractTorchBlock;
         boolean var12 = bs.getBlock() instanceof AbstractCandleBlock;
      }

      if (SPARKS.size() < 220) {
         RainFx.Spark s = new RainFx.Spark();
         s.x = x;
         s.y = y;
         s.z = z;
         s.born = now();
         s.life = 0.5F + RANDOM.nextFloat() * 0.35F;
         s.size = small ? 0.07F : 0.1F;
         s.seed = RANDOM.nextInt(100000);
         s.soul = soul;
         SPARKS.add(s);
      }
   }

   public static void smokePuff(double x, double y, double z, int kind) {
      if (SMOKE.size() < 260) {
         RainFx.Puff p = new RainFx.Puff();
         p.x = x;
         p.y = y;
         p.z = z;
         p.born = now();
         p.seed = RANDOM.nextInt();
         p.vx = (RANDOM.nextFloat() - 0.5F) * 0.08F;
         p.vz = (RANDOM.nextFloat() - 0.5F) * 0.08F;
         p.size = kind == 4 ? 0.11F : (kind == 3 ? 0.24F : 0.32F);
         p.life = kind == 2 ? 11.0F : (kind == 1 ? 6.5F : (kind == 4 ? 1.4F : 2.6F));
         SMOKE.add(p);
      }
   }

   private static void drawSmoke(VertexConsumer out, Matrix4f view, Vec3d cam, long now, float light, Vector3f right, Vector3f up, Ambience r) {
      float wind = r.fallingWind.getValue();
      SMOKE.removeIf(px -> (float)(now - px.born) / 1000.0F > px.life);
      int g = Math.round(118.0F * light);
      int b = Math.round(124.0F * light);

      for (RainFx.Puff p : SMOKE) {
         float age = (float)(now - p.born) / 1000.0F;
         float k = age / p.life;
         float rise = 1.1F * age - 0.035F * age * age;
         float swirl = (float)Math.sin(age * 1.3F + (p.seed & 63)) * 0.18F * k;
         float x = (float)(p.x - cam.x) + p.vx * age + wind * 0.6F * age + swirl;
         float y = (float)(p.y - cam.y) + Math.max(0.0F, rise);
         float z = (float)(p.z - cam.z) + p.vz * age + (float)Math.cos(age * 1.1F + (p.seed & 31)) * 0.14F * k;
         float size = p.size * (1.0F + 3.2F * k);
         float alpha = smooth(0.0F, 0.06F, k) * (1.0F - k) * (1.0F - k * 0.6F) * 0.62F;
         float dist = (float)Math.sqrt(x * x + y * y + z * z);
         alpha *= smooth(48.0F, 36.0F, dist) * Math.min(1.0F, dist / 1.2F);
         quad(out, view, x, y, z, right, up, size, size, g, g, b, Math.round(alpha * 255.0F));
      }
   }

   private static void flame(VertexConsumer out, Matrix4f view, float cx, float by, float cz, float hw, float h, int seed, int r, int g, int b, int a) {
      for (int k = 0; k < 3; k++) {
         double ang = k * Math.PI / 3.0 + (seed & 7) * 0.2;
         float dx = (float)Math.cos(ang) * hw;
         float dz = (float)Math.sin(ang) * hw;
         float u = Math.floorMod(seed * 3 + k * 17, 997);
         out.vertex(view, cx - dx, by, cz - dz).texture(u, 0.0F).color(r, g, b, a);
         out.vertex(view, cx + dx, by, cz + dz).texture(u + 1.0F, 0.0F).color(r, g, b, a);
         out.vertex(view, cx + dx, by + h, cz + dz).texture(u + 1.0F, 1.0F).color(r, g, b, a);
         out.vertex(view, cx - dx, by + h, cz - dz).texture(u, 1.0F).color(r, g, b, a);
      }
   }

   private static void fireFx(MinecraftClient mc, VertexConsumer out, Matrix4f view, Vec3d cam, long now) {
      float t = (float)(now % 3600000L) / 1000.0F;
      Vector3f upW = new Vector3f(0.0F, 1.0F, 0.0F);
      int pcx = (int)Math.floor(cam.x) - mapX;
      int pcz = (int)Math.floor(cam.z) - mapZ;
      int reach = 28;

      for (int dz = -reach; dz <= reach; dz++) {
         int z = pcz + dz;
         if (z >= 0 && z < 256) {
            for (int dx = -reach; dx <= reach; dx++) {
               int x = pcx + dx;
               if (x >= 0 && x < 256) {
                  int i = z * 256 + x;
                  byte k = FIREK[i];
                  if (k != 0) {
                     double bx = mapX + x;
                     double bz = mapZ + z;
                     double by = FIREY[i];
                     boolean camp = k == 2 || k == 3;
                     boolean soul = k == 3 || k == 4;
                     double base = by + (camp ? 0.42 : 0.0);
                     int seed = x * 73856093 ^ z * 19349663;
                     float fx = (float)(bx + 0.5 - cam.x);
                     float fz = (float)(bz + 0.5 - cam.z);
                     float fy = (float)(base - cam.y);
                     float dist = (float)Math.sqrt(fx * fx + fy * fy + fz * fz);
                     float fade = smooth(30.0F, 22.0F, dist);
                     if (!(fade <= 0.0F)) {
                        int gr = soul ? 60 : 255;
                        int gg = soul ? 170 : 130;
                        int gb = soul ? 255 : 40;
                        float flick = 0.85F + 0.1F * (float)Math.sin(t * 9.0F + (seed & 0xFF)) + 0.05F * (float)Math.sin(t * 23.0F + (seed & 127));
                        quadFire(out, view, fx, fy + (camp ? 0.2F : 0.3F), fz, cam, upW, 0.8F, 0.6F, 1, gr, gg, gb, Math.round(42.0F * fade * flick));
                     }
                  }
               }
            }
         }
      }

      long nowE = now;
      EMBERS.removeIf(emx -> (float)(now - emx.born) / 1000.0F > emx.life);
      Vector3f upE = new Vector3f(0.0F, 1.0F, 0.0F);

      for (RainFx.Ember em : EMBERS) {
         float at = (float)(nowE - em.born) / 1000.0F;
         float k = at / em.life;
         float ex = (float)(em.x - cam.x) + em.vx * at;
         float ez = (float)(em.z - cam.z) + em.vz * at;
         float ey = (float)(em.y - cam.y) + em.vy * at - 4.9F * at * at;
         float vy = em.vy - 9.8F * at;
         float len = Math.min(0.12F, 0.02F + Math.abs(vy) * 0.02F);
         int a = Math.round(255.0F * (1.0F - k * k));
         int g = Math.round(200.0F - 120.0F * k);
         quadFire(out, view, ex, ey, ez, cam, upE, 0.022F, len, 1, 255, g, 60, a);
      }

      boolean firstPerson = mc.options.getPerspective().isFirstPerson();

      for (Entity e : mc.world.getEntities()) {
         if (e.doesRenderOnFire() && !e.isInvisible() && (e != mc.getCameraEntity() || !firstPerson)) {
            float tick = mc.getRenderTickCounter().getTickProgress(true);
            double ex = MathHelper.lerp(tick, e.lastRenderX, e.getX());
            double ey = MathHelper.lerp(tick, e.lastRenderY, e.getY());
            double ez = MathHelper.lerp(tick, e.lastRenderZ, e.getZ());
            float rx = (float)(ex - cam.x);
            float ry = (float)(ey - cam.y);
            float rz = (float)(ez - cam.z);
            float dist = (float)Math.sqrt(rx * rx + ry * ry + rz * rz);
            if (!(dist > 40.0F)) {
               float bw = e.getWidth() * 0.5F;
               float bh = e.getHeight();
               quadFire(out, view, rx, ry + bh * 0.35F, rz, cam, upW, bw * 2.2F, bh * 0.45F, 1, 255, 130, 40, 26);
            }
         }
      }
   }

   private static void bodyFire(VertexConsumer out, Matrix4f view, float[] b) {
      Sprite sp = MinecraftClient.getInstance().getBlockRenderManager().getModels().getModelParticleSprite(Blocks.FIRE.getDefaultState());
      float u0 = sp.getMinU();
      float u1 = sp.getMaxU();
      float v0 = sp.getMinV();
      float v1 = sp.getMaxV();
      float x = b[0];
      float y = b[1];
      float z = b[2];
      float bw = b[3];
      float bh = b[4];

      for (int layer = 0; layer < 2; layer++) {
         float r = bw * (layer == 0 ? 0.68F : 0.56F);
         float h = bh * (layer == 0 ? 0.55F : 0.46F);
         double rot = layer == 0 ? 0.0 : Math.PI / 4;
         int a = layer == 0 ? 235 : 200;

         for (int side = 0; side < 4; side++) {
            double a0 = rot + side * Math.PI / 2.0 - (Math.PI / 4);
            double a1 = a0 + (Math.PI / 2);
            float x0 = x + (float)Math.cos(a0) * r * 1.414F;
            float z0 = z + (float)Math.sin(a0) * r * 1.414F;
            float x1 = x + (float)Math.cos(a1) * r * 1.414F;
            float z1 = z + (float)Math.sin(a1) * r * 1.414F;
            float ua = (side + layer) % 2 == 0 ? u0 : u1;
            float ub = (side + layer) % 2 == 0 ? u1 : u0;
            out.vertex(view, x0, y, z0).texture(ua, v1).color(255, 255, 255, a);
            out.vertex(view, x1, y, z1).texture(ub, v1).color(255, 255, 255, a);
            out.vertex(view, x1, y + h, z1).texture(ub, v0).color(255, 255, 255, a);
            out.vertex(view, x0, y + h, z0).texture(ua, v0).color(255, 255, 255, a);
         }
      }
   }

   private static void bodyFlames(VertexConsumer out, Matrix4f view, float x, float y, float z, float bw, float bh, int seed) {
      for (int layer = 0; layer < 2; layer++) {
         float r = bw * (layer == 0 ? 0.62F : 0.5F);
         double rot = layer == 0 ? 0.0 : Math.PI / 4;

         for (int side = 0; side < 4; side++) {
            double a0 = rot + side * Math.PI / 2.0 - (Math.PI / 4);
            double a1 = a0 + (Math.PI / 2);
            float x0 = x + (float)Math.cos(a0) * r * 1.414F;
            float z0 = z + (float)Math.sin(a0) * r * 1.414F;
            float x1 = x + (float)Math.cos(a1) * r * 1.414F;
            float z1 = z + (float)Math.sin(a1) * r * 1.414F;

            for (int half = 0; half < 2; half++) {
               float ta = half * 0.5F;
               float tb = ta + 0.5F;
               float px0 = x0 + (x1 - x0) * (ta - 0.12F);
               float pz0 = z0 + (z1 - z0) * (ta - 0.12F);
               float px1 = x0 + (x1 - x0) * (tb + 0.12F);
               float pz1 = z0 + (z1 - z0) * (tb + 0.12F);
               int s = seed + layer * 101 + side * 17 + half * 7;
               float h = bh * ((layer == 0 ? 0.5F : 0.42F) + 0.12F * hash(s, 3));
               float u = Math.floorMod(s, 997);
               int a = layer == 0 ? 230 : 200;
               out.vertex(view, px0, y, pz0).texture(u, 0.0F).color(255, 200, 120, a);
               out.vertex(view, px1, y, pz1).texture(u + 1.0F, 0.0F).color(255, 200, 120, a);
               out.vertex(view, px1, y + h, pz1).texture(u + 1.0F, 1.0F).color(255, 200, 120, a);
               out.vertex(view, px0, y + h, pz0).texture(u, 1.0F).color(255, 200, 120, a);
            }
         }
      }
   }

   private static void burningBody(VertexConsumer out, Matrix4f view, Entity e, float x, float y, float z, float tick, int seed) {
      float bw = e.getWidth();
      float bh = e.getHeight();
      float yaw = e instanceof LivingEntity le ? MathHelper.lerpAngleDegrees(tick, le.lastBodyYaw, le.bodyYaw) : e.getYaw();
      double ry = Math.toRadians(-yaw);
      float fx = (float)Math.sin(ry);
      float fz = (float)Math.cos(ry);
      float sx = fz;
      float sz = -fx;
      float swing = 0.0F;
      if (e instanceof LivingEntity lex) {
         float pos = lex.limbAnimator.getAnimationProgress(tick);
         float amp = Math.min(1.0F, lex.limbAnimator.getAmplitude(tick));
         swing = (float)Math.sin(pos * 0.6662F) * amp;
      }

      float s = bw / 0.6F;
      float[][] parts = new float[][]{
         {-0.15F, 0.2F, 0.46F, 0.17F, 0.4F, 1.0F, 0.0F},
         {0.0F, 0.21F, 0.55F, 0.18F, 0.44F, 1.0F, 0.0F},
         {0.15F, 0.2F, 0.48F, 0.17F, 0.38F, 1.0F, 0.0F},
         {-0.15F, -0.2F, 0.5F, 0.17F, 0.4F, 0.95F, 0.0F},
         {0.0F, -0.21F, 0.45F, 0.18F, 0.42F, 0.95F, 0.0F},
         {0.15F, -0.2F, 0.53F, 0.17F, 0.38F, 0.95F, 0.0F},
         {-0.32F, 0.0F, 0.5F, 0.14F, 0.36F, 0.95F, 0.0F},
         {0.32F, 0.0F, 0.52F, 0.14F, 0.34F, 0.95F, 0.0F},
         {-0.22F, 0.05F, 0.71F, 0.15F, 0.34F, 1.0F, 0.0F},
         {0.22F, -0.05F, 0.72F, 0.15F, 0.32F, 1.0F, 0.0F},
         {-0.06F, 0.16F, 0.8F, 0.12F, 0.5F, 0.8F, 0.0F},
         {0.07F, -0.16F, 0.82F, 0.11F, 0.44F, 0.75F, 0.0F},
         {0.18F, 0.0F, 0.83F, 0.09F, 0.36F, 0.7F, 0.0F},
         {-0.4F, 0.02F, 0.45F, 0.09F, 0.22F, 0.75F, 1.0F},
         {0.4F, -0.02F, 0.5F, 0.09F, 0.2F, 0.75F, -1.0F},
         {-0.12F, 0.17F, 0.26F, 0.09F, 0.2F, 0.65F, -1.0F},
         {0.12F, 0.17F, 0.18F, 0.08F, 0.17F, 0.6F, 1.0F},
         {-0.12F, -0.17F, 0.12F, 0.08F, 0.16F, 0.55F, -1.0F},
         {0.12F, -0.17F, 0.3F, 0.09F, 0.19F, 0.6F, 1.0F}
      };

      for (int j = 0; j < parts.length; j++) {
         float[] p = parts[j];
         float fwd = p[1] * s + p[6] * swing * 0.2F * s;
         float side = p[0] * s;
         float hy = p[2] * bh;
         float px = x + sx * side + fx * fwd;
         float pz = z + sz * side + fz * fwd;
         float h = p[4] * s * (0.85F + 0.3F * hash(seed, j));
         int a = Math.round(245.0F * p[5]);
         flame(out, view, px, y + hy - h * 0.3F, pz, p[3] * s, h, seed + j * 29, 255, 210, 140, a);
      }

      if (RANDOM.nextFloat() < 0.04F) {
         ember(x + cam0x + (RANDOM.nextFloat() - 0.5F) * bw, y + cam0y + bh * 0.6F, z + cam0z + (RANDOM.nextFloat() - 0.5F) * bw);
      }

      if (RANDOM.nextFloat() < 0.03F) {
         smokePuff(x + cam0x, y + cam0y + bh * 0.95F, z + cam0z, 4);
      }
   }

   private static void flames(MinecraftClient mc, VertexConsumer out, Matrix4f view, Vec3d cam) {
      cam0x = cam.x;
      cam0y = cam.y;
      cam0z = cam.z;
      int pcx = (int)Math.floor(cam.x) - mapX;
      int pcz = (int)Math.floor(cam.z) - mapZ;
      int reach = 28;

      for (int dz = -reach; dz <= reach; dz++) {
         int z = pcz + dz;
         if (z >= 0 && z < 256) {
            for (int dx = -reach; dx <= reach; dx++) {
               int x = pcx + dx;
               if (x >= 0 && x < 256) {
                  int i = z * 256 + x;
                  byte k = FIREK[i];
                  if (k != 0) {
                     boolean camp = k == 2 || k == 3;
                     boolean soul = k == 3 || k == 4;
                     float fx = (float)(mapX + x + 0.5 - cam.x);
                     float fz = (float)(mapZ + z + 0.5 - cam.z);
                     float fy = (float)(FIREY[i] + (camp ? 0.3 : 0.0) - cam.y);
                     float dist = (float)Math.sqrt(fx * fx + fy * fy + fz * fz);
                     float fade = smooth(30.0F, 22.0F, dist);
                     if (!(fade <= 0.0F)) {
                        int seed = (mapX + x) * 7919 + (mapZ + z) * 104729;
                        int r = soul ? 40 : 255;
                        int g = soul ? 160 : 200;
                        int b = soul ? 255 : 120;
                        float spread = camp ? 0.26F : 0.3F;
                        flame(out, view, fx, fy, fz, camp ? 0.42F : 0.5F, camp ? 0.6F : 0.72F, seed, r, g, b, Math.round(225.0F * fade));

                        for (int j = 0; j < 4; j++) {
                           float ox = (j & 1) == 0 ? -spread : spread;
                           float oz = (j & 2) == 0 ? -spread : spread;
                           float hj = (camp ? 0.36F : 0.44F) + 0.12F * hash(seed, j + 5);
                           flame(out, view, fx + ox, fy, fz + oz, camp ? 0.2F : 0.24F, hj, seed + 31 * (j + 1), r, g, b, Math.round(205.0F * fade));
                        }
                     }
                  }
               }
            }
         }
      }

      long now = now();
      SPARKS.removeIf(s -> (float)(now - s.born) / 1000.0F > s.life);

      for (RainFx.Spark s : SPARKS) {
         float k = (float)(now - s.born) / 1000.0F / s.life;
         float sx = (float)(s.x - cam.x);
         float sz = (float)(s.z - cam.z);
         float sy = (float)(s.y - cam.y) + k * 0.06F;
         if (!(sx * sx + sy * sy + sz * sz > 1600.0F)) {
            float grow = (float)Math.sin(Math.PI * Math.min(1.0F, k * 1.1F));
            int a = Math.round(230.0F * grow);
            flame(
               out,
               view,
               sx,
               sy - s.size * 0.4F,
               sz,
               s.size * 0.55F,
               s.size * 1.6F * (0.7F + 0.3F * grow),
               s.seed,
               s.soul ? 40 : 255,
               s.soul ? 160 : 200,
               s.soul ? 255 : 120,
               a
            );
         }
      }

      TORCHES.values().removeIf(tc -> now - tc.seen > 9000L || mc.world.getBlockState(BlockPos.ofFloored(tc.x, tc.y, tc.z)).isAir());

      for (RainFx.Torch tc : TORCHES.values()) {
         float tx = (float)(tc.x - cam.x);
         float ty = (float)(tc.y - cam.y);
         float tz = (float)(tc.z - cam.z);
         if (!(tx * tx + ty * ty + tz * tz > 1600.0F)) {
            int seed = (int)(Double.doubleToLongBits(tc.x * 31.0 + tc.z) & 65535L);
            float sx = tc.candle ? 0.6F : 1.0F;
            int r = tc.soul ? 40 : 255;
            int g = tc.soul ? 160 : 200;
            int b = tc.soul ? 255 : 120;
            flame(out, view, tx, ty - 0.07F * sx, tz, 0.07F * sx, 0.24F * sx, seed, r, g, b, 235);
         }
      }

      boolean firstPerson = mc.options.getPerspective().isFirstPerson();
      float tick = mc.getRenderTickCounter().getTickProgress(true);

      for (Entity e : mc.world.getEntities()) {
         if (e.doesRenderOnFire() && !e.isInvisible() && (e != mc.getCameraEntity() || !firstPerson)) {
            float rx = (float)(MathHelper.lerp(tick, e.lastRenderX, e.getX()) - cam.x);
            float ry = (float)(MathHelper.lerp(tick, e.lastRenderY, e.getY()) - cam.y);
            float rz = (float)(MathHelper.lerp(tick, e.lastRenderZ, e.getZ()) - cam.z);
            if (!(rx * rx + ry * ry + rz * rz > 1600.0F)) {
               float bw = e.getWidth();
               float bh = e.getHeight();
               int seed = e.getId() * 6151;
               BURNING.add(new float[]{rx, ry, rz, bw, bh, seed});
               burningBody(out, view, e, rx, ry, rz, tick, seed);
            }
         }
      }
   }

   private static void quadFire(
      VertexConsumer out, Matrix4f view, float x, float y, float z, Vec3d cam, Vector3f upW, float hw, float hh, int cell, int r, int g, int b, int a
   ) {
      if (a > 0) {
         Vector3f side = new Vector3f(x, 0.0F, z).cross(upW);
         if (side.lengthSquared() < 1.0E-6F) {
            side.set(1.0F, 0.0F, 0.0F);
         }

         side.normalize();
         float u0 = cell * 0.5F;
         float u1 = u0 + 0.5F;
         float sx = side.x * hw;
         float sz = side.z * hw;
         out.vertex(view, x - sx, y - hh, z - sz).texture(u0, 1.0F).color(r, g, b, a);
         out.vertex(view, x + sx, y - hh, z + sz).texture(u1, 1.0F).color(r, g, b, a);
         out.vertex(view, x + sx, y + hh, z + sz).texture(u1, 0.0F).color(r, g, b, a);
         out.vertex(view, x - sx, y + hh, z - sz).texture(u0, 0.0F).color(r, g, b, a);
      }
   }

   private static void makeFire() {
      fireTexture = true;
      int w = 128;
      int h = 128;
      int half = 64;
      NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "goobaa real fire", w, h, false);
      NativeImage img = tex.getImage();

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < half; x++) {
            float u = (x + 0.5F) / half * 2.0F - 1.0F;
            float v = 1.0F - (y + 0.5F) / h;
            float width = 0.62F * (float)Math.pow(Math.max(0.0F, 1.0F - v), 0.75) * smooth(0.0F, 0.16F, v);
            width *= 1.0F + 0.08F * (float)Math.sin(v * 17.0F);
            float d = width <= 0.001F ? 9.0F : Math.abs(u) / width;
            float body = 1.0F - smooth(0.55F, 1.0F, d);
            float heat = (1.0F - smooth(0.0F, 0.9F, d)) * (1.0F - smooth(0.1F, 0.85F, v));
            float rr = 1.0F;
            float gg = 0.25F + 0.55F * heat + 0.2F * (1.0F - v);
            float bb = 0.05F + 0.6F * heat * heat;
            float alpha = body * (1.0F - smooth(0.55F, 1.0F, v));
            int ia = Math.round(Math.min(1.0F, alpha) * 255.0F);
            img.setColorArgb(
               x, y, ia << 24 | Math.round(rr * 255.0F) << 16 | Math.round(Math.min(1.0F, gg) * 255.0F) << 8 | Math.round(Math.min(1.0F, bb) * 255.0F)
            );
         }

         for (int x = half; x < w; x++) {
            float u = (x - half + 0.5F) / half * 2.0F - 1.0F;
            float v = (y + 0.5F) / h * 2.0F - 1.0F;
            float r = (float)Math.sqrt(u * u + v * v);
            float g = r >= 1.0F ? 0.0F : (float)Math.exp(-r * r * 3.0) * (1.0F - r * r);
            img.setColorArgb(x, y, Math.round(g * 255.0F) << 24 | 16777215);
         }
      }

      tex.upload();
      MinecraftClient.getInstance().getTextureManager().registerTexture(FIRE_TEX, tex);
   }

   private static void snow(
      MinecraftClient mc, VertexConsumer out, Matrix4f view, Vec3d cam, long now, float dt, Ambience r, float q, float light, Vector3f right, Vector3f up
   ) {
      float radius = r.snowAroundOnly.getRawValue() ? r.snowRadius.getValue() : 22.0F;
      int want = Math.min(7000, Math.round(8.4F * radius * radius * r.fallingIntensity.getValue() * q));

      while (SNOW.size() < want) {
         SNOW.add(flake(mc, cam, radius, true));
      }

      while (SNOW.size() > want) {
         SNOW.remove(SNOW.size() - 1);
      }

      float wind = r.fallingWind.getValue() * 2.0F;
      float t = (float)(now % 3600000L) / 1000.0F;

      for (int i = 0; i < SNOW.size(); i++) {
         RainFx.Drop d = SNOW.get(i);
         if (d.landed != 0L) {
            if (now - d.landed > d.stay) {
               SNOW.set(i, flake(mc, cam, radius, false));
            }
         } else {
            d.y = d.y - d.speed * dt;
            d.x = wrap(d.x + (wind + (float)Math.sin(t * (0.9F + d.phase * 0.6F) + d.phase * 40.0F) * 0.4F) * dt, cam.x, radius);
            d.z = wrap(d.z + (float)Math.cos(t * (0.7F + d.phase * 0.5F) + d.phase * 31.0F) * 0.32F * dt, cam.z, radius);
            double ground = d.through ? d.under : groundAt(mc, d.x, d.z);
            if (d.through && d.y > d.canopyBottom) {
               d.y = d.y + d.speed * dt * (hash(i, (int)(now / 400L)) < 0.35F ? 1.0F : 0.55F);
               d.x = wrap(d.x + (float)Math.sin(t * 2.0F + d.phase * 30.0F) * 0.5F * dt, cam.x, radius);
            }

            if (!d.through && d.y <= ground && matAt(d.x, d.z) == 4) {
               int ci = cell(d.x, d.z);
               boolean hasUnder = ci >= 0 && !Float.isNaN(DRIP[ci]);
               float thick = hasUnder ? (float)Math.max(1.0, (ground - DRIP[ci]) / 1.5) : 9.0F;
               if (hasUnder && RANDOM.nextFloat() < 0.35F / thick) {
                  d.through = true;
                  d.under = LAND[ci];
                  d.canopyBottom = DRIP[ci];
                  continue;
               }
            }

            if (d.y <= ground) {
               byte mat = d.through ? 2 : matAt(d.x, d.z);
               if (mat != 5 && mat != 6) {
                  d.y = ground + 0.004;
                  d.landed = now;
                  d.stay = 2500 + RANDOM.nextInt(3500);
               } else {
                  SNOW.set(i, flake(mc, cam, radius, false));
               }
            } else if (d.y < cam.y - 10.0) {
               SNOW.set(i, flake(mc, cam, radius, false));
            }
         }
      }

      int cr = Math.round(255.0F * light);
      int cb = Math.round(255.0F * Math.min(1.0F, light * 1.06F + 0.04F));

      for (RainFx.Drop d : SNOW) {
         float x = (float)(d.x - cam.x);
         float y = (float)(d.y - cam.y);
         float z = (float)(d.z - cam.z);
         float hd = (float)Math.sqrt(x * x + z * z);
         float dist = (float)Math.sqrt(x * x + y * y + z * z);
         float fade = snowK * d.alpha * smooth(radius, radius * 0.72F, hd) * Math.min(1.0F, dist / 1.0F);
         float size = d.size;
         if (d.landed != 0L) {
            float k = (float)(now - d.landed) / d.stay;
            fade *= 1.0F - k * k;
            size *= 1.0F - k * 0.4F;
         }

         if (!(fade <= 0.004F)) {
            float detail = smooth(7.0F, 4.0F, dist);
            float ang = d.phase * 6.2832F + t * (d.phase - 0.5F) * 1.6F;
            float ca = (float)Math.cos(ang);
            float sa = (float)Math.sin(ang);
            Vector3f rr = new Vector3f(right).mul(ca).add(up.x * sa, up.y * sa, up.z * sa);
            Vector3f uu = new Vector3f(up).mul(ca).sub(right.x * sa, right.y * sa, right.z * sa);
            int a = Math.round(fade * 255.0F);
            if (detail > 0.0F && d.cell != 0) {
               float ds = size * 1.25F;
               quadCell(out, view, x, y, z, rr, uu, ds, ds, d.cell, cr, cr, cb, Math.round(a * detail));
            }

            if (detail < 1.0F || d.cell == 0) {
               quad(out, view, x, y, z, right, up, size, size, cr, cr, cb, d.cell == 0 ? a : Math.round(a * (1.0F - detail)));
            }
         }
      }
   }

   private static RainFx.Drop flake(MinecraftClient mc, Vec3d cam, float radius, boolean anywhere) {
      RainFx.Drop d = new RainFx.Drop();
      d.x = cam.x + (RANDOM.nextDouble() * 2.0 - 1.0) * radius;
      d.z = cam.z + (RANDOM.nextDouble() * 2.0 - 1.0) * radius;
      d.y = cam.y + (anywhere ? -6.0 + RANDOM.nextDouble() * 24.0 : 14.0 + RANDOM.nextDouble() * 5.0);
      float s = RANDOM.nextFloat();
      d.size = 0.03F + s * s * s * 0.085F + RANDOM.nextFloat() * 0.012F;
      d.speed = 0.75F + d.size * 9.0F + RANDOM.nextFloat() * 0.45F;
      d.alpha = 0.55F + RANDOM.nextFloat() * 0.4F;
      d.phase = RANDOM.nextFloat();
      float k = RANDOM.nextFloat();
      d.cell = k < 0.4F ? 3 : (k < 0.65F ? 1 : (k < 0.9F ? 0 : 2));
      return d;
   }

   private static void makeFlake() {
      flakeTexture = true;
      int n = 64;
      int size = n * 2;
      NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "goobaa snowflakes", size, size, false);
      NativeImage img = tex.getImage();
      Random rnd = new Random(7L);
      float[][] blobs = new float[7][3];

      for (float[] b : blobs) {
         double a = rnd.nextDouble() * Math.PI * 2.0;
         double d = Math.sqrt(rnd.nextDouble()) * 0.45;
         b[0] = (float)(Math.cos(a) * d);
         b[1] = (float)(Math.sin(a) * d);
         b[2] = 0.18F + rnd.nextFloat() * 0.2F;
      }

      for (int cy = 0; cy < 2; cy++) {
         for (int cx = 0; cx < 2; cx++) {
            int type = cy * 2 + cx;

            for (int y = 0; y < n; y++) {
               for (int x = 0; x < n; x++) {
                  float px = (x + 0.5F) / (n / 2.0F) - 1.0F;
                  float py = (y + 0.5F) / (n / 2.0F) - 1.0F;
                  float r = (float)Math.sqrt(px * px + py * py);
                  float v;
                  if (type == 0) {
                     v = r >= 1.0F ? 0.0F : (float)Math.exp(-r * r * 3.5) * (1.0F - r * r) * 1.3F;
                  } else if (type == 1) {
                     v = star(px, py, 0.82F, 0.055F);
                  } else if (type == 2) {
                     float hx = hexDist(px, py);
                     float body = 1.0F - smooth(0.52F, 0.6F, hx);
                     float rim = smooth(0.38F, 0.55F, hx) * body;
                     v = body * (0.45F + 0.5F * rim) + star(px, py, 0.5F, 0.04F) * 0.35F;
                  } else {
                     v = 0.0F;

                     for (float[] b : blobs) {
                        float dx = px - b[0];
                        float dy = py - b[1];
                        float q = (float)Math.sqrt(dx * dx + dy * dy) / b[2];
                        v = Math.max(v, q >= 1.0F ? 0.0F : (1.0F - q * q) * 0.85F);
                     }

                     v = Math.max(v, star(px * 1.6F - 0.25F, py * 1.6F + 0.2F, 0.8F, 0.07F) * 0.9F);
                     v = Math.max(v, star(px * 1.8F + 0.45F, py * 1.8F - 0.3F, 0.8F, 0.08F) * 0.8F);
                     v *= 1.0F - smooth(0.8F, 1.0F, r);
                  }

                  int a = Math.round(Math.max(0.0F, Math.min(1.0F, v)) * 255.0F);
                  img.setColorArgb(cx * n + x, cy * n + y, a << 24 | 16777215);
               }
            }
         }
      }

      tex.upload();
      MinecraftClient.getInstance().getTextureManager().registerTexture(FLAKE, tex);
   }

   private static float star(float px, float py, float len, float w) {
      float v = 0.0F;

      for (int k = 0; k < 6; k++) {
         double a = k * Math.PI / 3.0;
         float dx = (float)Math.cos(a);
         float dy = (float)Math.sin(a);
         v = Math.max(v, seg(px, py, 0.0F, 0.0F, dx * len, dy * len, w));

         for (float t : new float[]{0.35F, 0.55F, 0.72F}) {
            float bx = dx * len * t;
            float by = dy * len * t;
            float bl = len * (1.0F - t) * 0.45F;

            for (int sgn = -1; sgn <= 1; sgn += 2) {
               double ba = a + sgn * Math.PI / 3.0;
               v = Math.max(v, seg(px, py, bx, by, bx + (float)Math.cos(ba) * bl, by + (float)Math.sin(ba) * bl, w * 0.75F));
            }
         }
      }

      float r = (float)Math.sqrt(px * px + py * py);
      return Math.max(v, 1.0F - smooth(0.06F, 0.14F, r));
   }

   private static float seg(float px, float py, float ax, float ay, float bx, float by, float w) {
      float vx = bx - ax;
      float vy = by - ay;
      float t = Math.max(0.0F, Math.min(1.0F, ((px - ax) * vx + (py - ay) * vy) / (vx * vx + vy * vy)));
      float dx = px - ax - vx * t;
      float dy = py - ay - vy * t;
      float d = (float)Math.sqrt(dx * dx + dy * dy);
      return 1.0F - smooth(w * (1.0F - 0.4F * t) * 0.4F, w * (1.0F - 0.4F * t), d);
   }

   private static float hexDist(float px, float py) {
      float ax = Math.abs(px);
      float ay = Math.abs(py);
      return Math.max(ax * 0.866F + ay * 0.5F, ay);
   }

   static {
      Arrays.fill(DRIP, Float.NaN);
      Arrays.fill(FORM, 1.0F);
   }

   private static final class Drip {
      double x;
      double y;
      double z;
      double land;
      float vy;
      float size;
      float grow;
      long born;
      byte landMat;
      boolean snow;
   }

   private static final class Drop {
      double x;
      double y;
      double z;
      float speed;
      float size;
      float alpha;
      float phase;
      boolean through;
      double under;
      double canopyBottom;
      int cell;
      long landed;
      int stay;
   }

   private static final class Ember {
      double x;
      double y;
      double z;
      float vx;
      float vy;
      float vz;
      float life;
      long born;
   }

   private static final class Puff {
      double x;
      double y;
      double z;
      float vx;
      float vz;
      float size;
      float life;
      long born;
      int seed;
   }

   private static final class Spark {
      double x;
      double y;
      double z;
      long born;
      float life;
      float size;
      int seed;
      boolean soul;
   }

   private static final class Splash {
      double x;
      double y;
      double z;
      long born;
      int seed;
      int kind;
   }

   private static final class Torch {
      double x;
      double y;
      double z;
      boolean soul;
      boolean candle;
      long seen;
      long checked;
   }
}
