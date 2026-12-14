package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.world.BlockRenderView;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.world.LightType;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.chunk.light.LightingProvider;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

@Environment(EnvType.CLIENT)
final class ShockwaveFx {
   private static final RenderPipeline GLOW_DEPTH_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_PROJECTION_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/shockwave_glow"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer GLOW = RenderLayer.of(
      "client_shockwave_glow", RenderSetup.builder(GLOW_DEPTH_PIPELINE).expectedBufferSize(8192).build()
   );
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_PROJECTION_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/shockwave_fill"))
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .build()
   );
   private static final RenderLayer FILL = RenderLayer.of(
      "client_shockwave_fill", RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(8192).build()
   );
   private static final BufferAllocator ALLOCATOR = new BufferAllocator(1048576);
   static final int CIRCLE = 0;
   static final int DIAMOND = 1;
   static final int SQUARE = 2;
   static final int SHOCKWAVE = 0;
   static final int STOMP = 1;
   static final int GROUND_RIPPLE = 2;
   static final int DOMINO = 3;
   private static final float[] STILL = new float[]{0.0F, 0.0F};
   private static final BufferAllocator BLOCK_ALLOCATOR = new BufferAllocator(2097152);

   private ShockwaveFx() {
   }

   private static long key(int x, int z) {
      return (long)x << 32 ^ z & 4294967295L;
   }

   static ShockwaveFx.Wave makeWave(Vec3d at, long now, ShockwaveFx.Style style) {
      MinecraftClient mc = MinecraftClient.getInstance();
      ShockwaveFx.Wave w = new ShockwaveFx.Wave(at, now, style);
      if (mc.world == null) {
         return w;
      } else {
         int r = (int)Math.ceil(style.radius());
         int baseY = (int)Math.floor(at.y - 0.001);
         int cx = (int)Math.floor(at.x);
         int cz = (int)Math.floor(at.z);

         for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
               int x = cx + dx;
               int z = cz + dz;
               double ox = x + 0.5 - at.x;
               double oz = z + 0.5 - at.z;

               float d = switch (style.shape()) {
                  case 1 -> (float)(Math.abs(ox) + Math.abs(oz));
                  case 2 -> (float)Math.max(Math.abs(ox), Math.abs(oz));
                  default -> (float)Math.sqrt(ox * ox + oz * oz);
               };
               if (!(d > style.radius())) {
                  Float top = surface(mc, x, baseY, z);
                  if (top != null && (style.terrain() || !(Math.abs(top.floatValue() - at.y) > 0.55))) {
                     int by = (int)Math.floor(top.floatValue() - 0.001);
                     BlockPos bp = new BlockPos(x, by, z);
                     BlockState bs = mc.world.getBlockState(bp);
                     boolean liftable = top - by > 0.999F
                        && mc.world.getBlockState(bp.up()).isAir()
                        && !bs.hasBlockEntity()
                        && bs.getRenderType() == BlockRenderType.MODEL;
                     ShockwaveFx.Tile t = new ShockwaveFx.Tile(x, z, top, d, by, liftable);
                     w.tiles.add(t);
                     w.byColumn.put(key(x, z), t);
                  }
               }
            }
         }

         if (style.kind() == 1) {
            makeCracks(w);
         }

         return w;
      }
   }

   private static void makeCracks(ShockwaveFx.Wave w) {
      Random rnd = new Random(w.start * 31L + (long)(w.origin.x * 977.0) + (long)(w.origin.z * 131.0));
      int n = Math.max(3, w.style.cracks());
      float reach = w.style.radius() * 0.95F;

      for (int i = 0; i < n; i++) {
         double ang = (i + rnd.nextDouble() * 0.6) / n * Math.PI * 2.0;
         float len = reach * (0.6F + 0.4F * rnd.nextFloat());
         crack(w, rnd, w.origin.x + Math.cos(ang) * 0.35, w.origin.z + Math.sin(ang) * 0.35, ang, len, 0.0F, true);
      }
   }

   private static void crack(ShockwaveFx.Wave w, Random rnd, double x, double z, double ang, float len, float s0, boolean branch) {
      float s = s0;
      float total = s0 + len;

      while (s < total) {
         float step = 0.32F + rnd.nextFloat() * 0.3F;
         ang += (rnd.nextDouble() - 0.5) * 0.9;
         double nx = x + Math.cos(ang) * step;
         double nz = z + Math.sin(ang) * step;
         w.cracks.add(new float[]{(float)x, (float)z, (float)nx, (float)nz, s, s + step, total});
         if (branch && rnd.nextFloat() < 0.16F && s > 0.6F) {
            crack(w, rnd, nx, nz, ang + (rnd.nextBoolean() ? 0.7 : -0.7), (total - s) * 0.45F, s + step, false);
         }

         x = nx;
         z = nz;
         s += step;
      }
   }

   private static Float surface(MinecraftClient mc, int x, int baseY, int z) {
      for (int y = baseY + 2; y >= baseY - 3; y--) {
         BlockPos below = new BlockPos(x, y, z);
         BlockState state = mc.world.getBlockState(below);
         VoxelShape shape = state.getCollisionShape(mc.world, below);
         if (!shape.isEmpty()) {
            BlockPos above = below.up();
            if (!mc.world.getBlockState(above).getCollisionShape(mc.world, above).isEmpty()) {
               return null;
            }

            return (float)(y + shape.getMax(Axis.Y));
         }
      }

      return null;
   }

   static void dust(Vec3d at) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null) {
         BlockPos below = BlockPos.ofFloored(at.x, at.y - 0.2, at.z);
         BlockState state = mc.world.getBlockState(below);
         if (!state.isAir()) {
            for (int i = 0; i < 14; i++) {
               double a = i / 14.0 * Math.PI * 2.0;
               double sp = 0.12 + mc.world.random.nextDouble() * 0.1;
               mc.world
                  .addParticleClient(
                     new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                     at.x + Math.cos(a) * 0.35,
                     at.y + 0.05,
                     at.z + Math.sin(a) * 0.35,
                     Math.cos(a) * sp,
                     0.12 + mc.world.random.nextDouble() * 0.08,
                     Math.sin(a) * sp
                  );
            }
         }
      }
   }

   private static void drawLiftedBlocks(Matrix4f m, Vec3d cam, List<ShockwaveFx.Wave> waves, long now) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null) {
         Immediate imm = null;
         BlockRenderManager brm = mc.getBlockRenderManager();
         MatrixStack ms = new MatrixStack();
         ms.multiplyPositionMatrix(new Matrix4f(m));

         for (ShockwaveFx.Wave w : waves) {
            if (!(w.style.blockLift() <= 0.0F)) {
               float p = (float)(now - w.start) / (w.style.seconds() * 1000.0F);
               float r = front(w, p);
               float g = fade(p);

               for (ShockwaveFx.Tile t : w.tiles) {
                  float[] mv = motion(w, t, p, r, g);
                  float lift = mv[0];
                  float turn = mv[1];
                  if (!(lift < 0.012F) || !(Math.abs(turn) < 0.5F)) {
                     BlockPos pos = new BlockPos(t.x(), t.by(), t.z());
                     BlockState state = mc.world.getBlockState(pos);
                     if (!state.isAir()) {
                        if (imm == null) {
                           imm = VertexConsumerProvider.immediate(BLOCK_ALLOCATOR);
                        }

                        ms.push();
                        ms.translate(pos.getX() - cam.x, pos.getY() - cam.y + lift, pos.getZ() - cam.z);
                        if (Math.abs(turn) >= 0.5F) {
                           double ox = t.x() + 0.5 - w.origin.x;
                           double oz = t.z() + 0.5 - w.origin.z;
                           double len = Math.max(1.0E-4, Math.sqrt(ox * ox + oz * oz));
                           ms.translate(0.5, 0.5, 0.5);
                           ms.multiply(new Quaternionf().rotateAxis((float)Math.toRadians(turn), (float)(oz / len), 0.0F, (float)(-ox / len)));
                           ms.translate(-0.5, -0.5, -0.5);
                        }

                        List<BlockModelPart> parts = brm.getModel(state).getParts(net.minecraft.util.math.random.Random.create(state.getRenderingSeed(pos)));
                        brm.renderBlock(
                           state, pos, new ShockwaveFx.LiftView(mc.world, pos), ms, imm.getBuffer(RenderLayers.cutout()), false, parts
                        );
                        ms.pop();
                     }
                  }
               }
            }
         }

         if (imm != null) {
            imm.draw();
         }
      }
   }

   static void lifted(Matrix4f m, Vec3d cam, List<ShockwaveFx.Wave> waves, long now) {
      if (!waves.isEmpty()) {
         drawLiftedBlocks(m, cam, waves, now);
      }
   }

   static void render(Matrix4f m, Vec3d cam, List<ShockwaveFx.Wave> waves, List<ShockwaveFx.Ripple> ripples, long now) {
      if (!waves.isEmpty() || !ripples.isEmpty()) {
         Immediate imm = VertexConsumerProvider.immediate(ALLOCATOR);
         VertexConsumer fill = imm.getBuffer(FILL);

         for (ShockwaveFx.Wave w : waves) {
            if (w.style.kind() == 0) {
               drawWaveFill(fill, m, cam, w, now, false);
            }
         }

         for (ShockwaveFx.Wave wx : waves) {
            if (wx.style.kind() == 0) {
               drawWaveEdges(fill, m, cam, wx, now, false);
            }
         }

         for (ShockwaveFx.Wave wxx : waves) {
            if (wxx.style.kind() == 1) {
               drawCracks(fill, m, cam, wxx, now, false);
            }
         }

         for (ShockwaveFx.Ripple r : ripples) {
            drawRipple(fill, m, cam, r, now, false);
         }

         imm.draw(FILL);
         VertexConsumer glow = imm.getBuffer(GLOW);

         for (ShockwaveFx.Wave wxxx : waves) {
            if (wxxx.style.kind() == 0) {
               drawWaveFill(glow, m, cam, wxxx, now, true);
            }
         }

         for (ShockwaveFx.Wave wxxxx : waves) {
            if (wxxxx.style.kind() == 0) {
               drawWaveEdges(glow, m, cam, wxxxx, now, true);
            }
         }

         for (ShockwaveFx.Wave wxxxxx : waves) {
            if (wxxxxx.style.kind() == 1) {
               drawCracks(glow, m, cam, wxxxxx, now, true);
            }
         }

         for (ShockwaveFx.Ripple r : ripples) {
            drawRipple(glow, m, cam, r, now, true);
         }

         imm.draw(GLOW);
      }
   }

   private static float easeOutCubic(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      float u = 1.0F - t;
      return 1.0F - u * u * u;
   }

   private static float front(ShockwaveFx.Wave w, float p) {
      float q = Math.max(0.0F, Math.min(1.0F, p));
      return 0.6F + w.style.radius() * (1.0F - (1.0F - q) * (1.0F - q));
   }

   private static float fade(float p) {
      if (p < 0.55F) {
         return 1.0F;
      } else {
         float k = Math.max(0.0F, 1.0F - (p - 0.55F) / 0.45F);
         return k * k;
      }
   }

   private static float near(ShockwaveFx.Tile t, float r) {
      float behind = r - t.dist();
      if (behind < 0.0F) {
         return 0.0F;
      } else {
         float k = 1.0F - behind / 3.2F;
         return Math.max(0.0F, k);
      }
   }

   private static float lift(ShockwaveFx.Wave w, float k) {
      return w.style.bump() ? 0.09F * (float)Math.sin(Math.PI * Math.min(1.0F, k)) * k : 0.0F;
   }

   private static float blockLift(ShockwaveFx.Wave w, ShockwaveFx.Tile t, float r, float g) {
      float h = w.style.blockLift();
      if (!(h <= 0.0F) && t.liftable()) {
         float u = (r - t.dist()) / 3.6F;
         if (!(u <= 0.0F) && !(u >= 1.0F)) {
            float y;
            if (u < 0.22F) {
               float a = u / 0.22F;
               y = 1.0F - (1.0F - a) * (1.0F - a);
            } else if (u < 0.7F) {
               float a = (u - 0.22F) / 0.48F;
               y = 1.0F - a * a;
            } else {
               float a = (u - 0.7F) / 0.3F;
               y = 0.16F * (float)Math.sin(Math.PI * a) * (1.0F - a);
            }

            return h * y * Math.max(0.35F, g);
         } else {
            return 0.0F;
         }
      } else {
         return 0.0F;
      }
   }

   private static float sq(float a) {
      return a * a;
   }

   private static float[] motion(ShockwaveFx.Wave w, ShockwaveFx.Tile t, float p, float r, float g) {
      float h = w.style.blockLift();
      if (!(h <= 0.0F) && t.liftable()) {
         switch (w.style.kind()) {
            case 1:
               if (t.dist() < 1.1F) {
                  return STILL;
               } else {
                  float u = (r - t.dist()) / 2.8F;
                  if (!(u <= 0.0F) && !(u >= 1.0F)) {
                     float y = u < 0.16F
                        ? 1.0F - sq(1.0F - u / 0.16F)
                        : (u < 0.72F ? 1.0F - sq((u - 0.16F) / 0.56F) : 0.18F * (float)Math.sin(Math.PI * (u - 0.72F) / 0.28F) * (1.0F - (u - 0.72F) / 0.28F));
                     float close = 1.0F - Math.min(1.0F, (t.dist() - 1.1F) / Math.max(1.0F, w.style.radius()));
                     return new float[]{h * 1.7F * y * (0.4F + 0.6F * close) * Math.max(0.4F, g), -16.0F * y * (0.35F + 0.65F * close)};
                  }

                  return STILL;
               }
            case 2:
               float y = 0.0F;
               float[] amp = new float[]{1.0F, 0.55F, 0.3F};

               for (int i = 0; i < 3; i++) {
                  float x = (t.dist() - (r - i * 1.7F)) / 1.15F;
                  if (Math.abs(x) < 1.0F) {
                     y += amp[i] * sq((float)Math.cos(x * Math.PI / 2.0));
                  }
               }

               return new float[]{h * 2.0F * y * g, 0.0F};
            case 3:
               float u = (r - t.dist()) / 2.4F;
               if (!(u <= 0.0F) && !(u >= 1.0F)) {
                  float e = u * u * (3.0F - 2.0F * u);
                  return new float[]{(0.34F + h * 0.5F) * (float)Math.sin(Math.PI * u), 360.0F * e};
               }

               return STILL;
            default:
               return new float[]{blockLift(w, t, r, g), 0.0F};
         }
      } else {
         return STILL;
      }
   }

   private static float tileLift(ShockwaveFx.Wave w, ShockwaveFx.Tile t, float r, float g, float k) {
      float b = blockLift(w, t, r, g);
      return b > 0.0F ? b : lift(w, k);
   }

   private static float groundAt(ShockwaveFx.Wave w, double x, double z, float p, float r, float g) {
      ShockwaveFx.Tile t = w.byColumn.get(key((int)Math.floor(x), (int)Math.floor(z)));
      return t == null ? Float.NaN : t.top() + motion(w, t, p, r, g)[0];
   }

   private static void drawCracks(VertexConsumer vc, Matrix4f m, Vec3d cam, ShockwaveFx.Wave w, long now, boolean core) {
      float p = (float)(now - w.start) / (w.style.seconds() * 1000.0F);
      float r = front(w, p);
      float g = fade(p);
      float shown = easeOutCubic(p / 0.24F);
      float life = p < 0.5F ? 1.0F : sq(Math.max(0.0F, 1.0F - (p - 0.5F) / 0.5F));
      float flash = 1.0F + 0.8F * Math.max(0.0F, 1.0F - p / 0.2F);
      float a = Math.min(1.0F, w.style.edge() * life * flash);
      if (!(a <= 0.01F)) {
         int c = w.style.glowColor();

         for (float[] sg : w.cracks) {
            float total = sg[6];
            float end = total * shown;
            if (!(sg[4] >= end)) {
               float k1 = Math.min(1.0F, (end - sg[4]) / (sg[5] - sg[4]));
               float x0 = sg[0];
               float z0 = sg[1];
               float x1 = x0 + (sg[2] - x0) * k1;
               float z1 = z0 + (sg[3] - z0) * k1;
               float y0 = groundAt(w, x0, z0, p, r, g);
               float y1 = groundAt(w, x1, z1, p, r, g);
               if (!Float.isNaN(y0) && !Float.isNaN(y1)) {
                  float s1 = sg[4] + (sg[5] - sg[4]) * k1;
                  float w0 = 0.025F + 0.11F * (1.0F - sg[4] / total);
                  float w1 = 0.025F + 0.11F * (1.0F - s1 / total);
                  if (core) {
                     strip(vc, m, cam, x0, z0, x1, z1, y0 + 0.024F, y1 + 0.024F, w0 * 0.35F, w1 * 0.35F, -1, a * 0.9F, a * 0.9F);
                  } else {
                     strip(vc, m, cam, x0, z0, x1, z1, y0 + 0.02F, y1 + 0.02F, w0, w1, c, a, a);
                     strip(vc, m, cam, x0, z0, x1, z1, y0 + 0.018F, y1 + 0.018F, w0 * 3.2F, w1 * 3.2F, c, a * 0.28F, a * 0.28F);
                  }
               }
            }
         }
      }
   }

   private static void strip(
      VertexConsumer vc, Matrix4f m, Vec3d cam, float x0, float z0, float x1, float z1, float y0, float y1, float w0, float w1, int c, float a0, float a1
   ) {
      float dx = x1 - x0;
      float dz = z1 - z0;
      float len = (float)Math.sqrt(dx * dx + dz * dz);
      if (!(len < 1.0E-4F)) {
         float nx = -dz / len;
         float nz = dx / len;
         v(vc, m, cam, x0 + nx * w0 / 2.0F, y0, z0 + nz * w0 / 2.0F, c, a0);
         v(vc, m, cam, x1 + nx * w1 / 2.0F, y1, z1 + nz * w1 / 2.0F, c, a1);
         v(vc, m, cam, x1 - nx * w1 / 2.0F, y1, z1 - nz * w1 / 2.0F, c, a1);
         v(vc, m, cam, x0 - nx * w0 / 2.0F, y0, z0 - nz * w0 / 2.0F, c, a0);
      }
   }

   private static void drawWaveFill(VertexConsumer vc, Matrix4f m, Vec3d cam, ShockwaveFx.Wave w, long now, boolean sheen) {
      float p = (float)(now - w.start) / (w.style.seconds() * 1000.0F);
      float r = front(w, p);
      float g = fade(p);
      int c = w.style.fillColor();

      for (ShockwaveFx.Tile t : w.tiles) {
         if (!(t.dist() > r)) {
            float k = near(t, r);
            float body = (float)Math.pow(k, 1.6);
            float a = sheen ? w.style.fill() * g * (0.05F + 0.42F * body) : w.style.fill() * g * (0.03F + 0.2F * body);
            if (!(a <= 0.003F)) {
               float y = t.top() + 0.012F + tileLift(w, t, r, g, k);
               quadFlat(vc, m, cam, t.x(), t.z(), t.x() + 1, t.z() + 1, y, c, a);
            }
         }
      }
   }

   private static void drawWaveEdges(VertexConsumer vc, Matrix4f m, Vec3d cam, ShockwaveFx.Wave w, long now, boolean core) {
      float p = (float)(now - w.start) / (w.style.seconds() * 1000.0F);
      float r = front(w, p);
      float g = fade(p);
      int c = w.style.glowColor();
      float edge = w.style.edge();

      for (ShockwaveFx.Tile t : w.tiles) {
         if (!(t.dist() > r)) {
            float k = near(t, r);
            float y = t.top() + 0.016F + tileLift(w, t, r, g, k);

            for (int side = 0; side < 4; side++) {
               int nx = t.x() + (side == 0 ? -1 : (side == 1 ? 1 : 0));
               int nz = t.z() + (side == 2 ? -1 : (side == 3 ? 1 : 0));
               ShockwaveFx.Tile n = w.byColumn.get(key(nx, nz));
               boolean outer = n == null || n.dist() > r || Math.abs(n.top() - t.top()) > 0.3F;
               if (outer) {
                  float a = Math.min(1.0F, edge * g * (0.35F + 0.65F * k));
                  if (core) {
                     band(vc, m, cam, t, side, y + 0.002F, 0.0F, 0.035F, -1, a * 0.85F, a * 0.85F);
                  } else {
                     band(vc, m, cam, t, side, y, 0.0F, 0.11F, c, a * 0.95F, a * 0.95F);
                     band(vc, m, cam, t, side, y, 0.11F, 0.45F, c, a * 0.55F, 0.0F);
                     lip(vc, m, cam, t, side, y, 0.22F, c, a * 0.8F);
                  }
               } else if (w.style.grid() && side % 2 == 1) {
                  float a = Math.min(1.0F, edge * g * (0.04F + 0.75F * k * k));
                  if (a > 0.01F) {
                     if (core) {
                        band(vc, m, cam, t, side, y + 0.002F, -0.02F, 0.02F, mix(c, -1, 0.6F), a * 0.75F, a * 0.75F);
                     } else {
                        band(vc, m, cam, t, side, y, -0.045F, 0.045F, mix(c, -1, 0.35F), a * 0.7F, a * 0.7F);
                     }
                  }
               }
            }
         }
      }
   }

   private static void band(
      VertexConsumer vc, Matrix4f m, Vec3d cam, ShockwaveFx.Tile t, int side, float y, float from, float to, int c, float aFrom, float aTo
   ) {
      float x0 = t.x();
      float x1 = t.x() + 1;
      float z0 = t.z();
      float z1 = t.z() + 1;
      switch (side) {
         case 0:
            v(vc, m, cam, x0 + from, y, z0, c, aFrom);
            v(vc, m, cam, x0 + from, y, z1, c, aFrom);
            v(vc, m, cam, x0 + to, y, z1, c, aTo);
            v(vc, m, cam, x0 + to, y, z0, c, aTo);
            break;
         case 1:
            v(vc, m, cam, x1 - from, y, z0, c, aFrom);
            v(vc, m, cam, x1 - from, y, z1, c, aFrom);
            v(vc, m, cam, x1 - to, y, z1, c, aTo);
            v(vc, m, cam, x1 - to, y, z0, c, aTo);
            break;
         case 2:
            v(vc, m, cam, x0, y, z0 + from, c, aFrom);
            v(vc, m, cam, x1, y, z0 + from, c, aFrom);
            v(vc, m, cam, x1, y, z0 + to, c, aTo);
            v(vc, m, cam, x0, y, z0 + to, c, aTo);
            break;
         default:
            v(vc, m, cam, x0, y, z1 - from, c, aFrom);
            v(vc, m, cam, x1, y, z1 - from, c, aFrom);
            v(vc, m, cam, x1, y, z1 - to, c, aTo);
            v(vc, m, cam, x0, y, z1 - to, c, aTo);
      }
   }

   private static void lip(VertexConsumer vc, Matrix4f m, Vec3d cam, ShockwaveFx.Tile t, int side, float y, float h, int c, float a) {
      float x0 = t.x();
      float x1 = t.x() + 1;
      float z0 = t.z();
      float z1 = t.z() + 1;
      switch (side) {
         case 0:
            wall(vc, m, cam, x0, z0, x0, z1, y, h, c, a);
            break;
         case 1:
            wall(vc, m, cam, x1, z0, x1, z1, y, h, c, a);
            break;
         case 2:
            wall(vc, m, cam, x0, z0, x1, z0, y, h, c, a);
            break;
         default:
            wall(vc, m, cam, x0, z1, x1, z1, y, h, c, a);
      }
   }

   private static void drawRipple(VertexConsumer vc, Matrix4f m, Vec3d cam, ShockwaveFx.Ripple rp, long now, boolean core) {
      float y = (float)rp.origin.y + 0.02F;

      for (int i = 0; i < rp.rings; i++) {
         float t = ((float)(now - rp.start) / 1000.0F - 0.14F * i) / rp.seconds;
         if (!(t < 0.0F) && !(t > 1.0F)) {
            float e = 1.0F - (float)Math.pow(1.0F - t, 4.0);
            float rad = 0.25F + rp.radius * e * (1.0F - 0.12F * i);
            float a = (1.0F - t) * (1.0F - t) * (i == 0 ? 1.0F : 0.7F);
            if (core) {
               ring(vc, m, cam, rp.origin, y + 0.002F, rad + 0.02F, 0.03F, -1, a * 0.8F, a * 0.8F);
            } else {
               ring(vc, m, cam, rp.origin, y, rad, 0.07F, rp.color, a * 0.95F, a * 0.95F);
               ring(vc, m, cam, rp.origin, y, rad + 0.07F, 0.32F, rp.color, a * 0.45F, 0.0F);
               ring(vc, m, cam, rp.origin, y, rad - 0.34F, 0.34F, rp.color, 0.0F, a * 0.3F);
            }
         }
      }
   }

   private static void v(VertexConsumer vc, Matrix4f m, Vec3d cam, double x, double y, double z, int c, float a) {
      int al = Math.max(0, Math.min(255, (int)(a * 255.0F)));
      vc.vertex(m, (float)(x - cam.x), (float)(y - cam.y), (float)(z - cam.z))
         .color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, al);
   }

   private static void quadFlat(VertexConsumer vc, Matrix4f m, Vec3d cam, float x0, float z0, float x1, float z1, float y, int c, float a) {
      v(vc, m, cam, x0, y, z0, c, a);
      v(vc, m, cam, x0, y, z1, c, a);
      v(vc, m, cam, x1, y, z1, c, a);
      v(vc, m, cam, x1, y, z0, c, a);
   }

   private static void gradFlat(VertexConsumer vc, Matrix4f m, Vec3d cam, float x0, float z0, float x1, float z1, float y, int c, float a, boolean fromLow) {
      float a0 = fromLow ? a : 0.0F;
      float a1 = fromLow ? 0.0F : a;
      v(vc, m, cam, x0, y, z0, c, a0);
      v(vc, m, cam, x0, y, z1, c, a0);
      v(vc, m, cam, x1, y, z1, c, a1);
      v(vc, m, cam, x1, y, z0, c, a1);
   }

   private static void gradFlatZ(VertexConsumer vc, Matrix4f m, Vec3d cam, float x0, float z0, float x1, float z1, float y, int c, float a, boolean fromLow) {
      float a0 = fromLow ? a : 0.0F;
      float a1 = fromLow ? 0.0F : a;
      v(vc, m, cam, x0, y, z0, c, a0);
      v(vc, m, cam, x1, y, z0, c, a0);
      v(vc, m, cam, x1, y, z1, c, a1);
      v(vc, m, cam, x0, y, z1, c, a1);
   }

   private static void wall(VertexConsumer vc, Matrix4f m, Vec3d cam, float x0, float z0, float x1, float z1, float y, float h, int c, float a) {
      v(vc, m, cam, x0, y, z0, c, a);
      v(vc, m, cam, x1, y, z1, c, a);
      v(vc, m, cam, x1, y + h, z1, c, 0.0F);
      v(vc, m, cam, x0, y + h, z0, c, 0.0F);
   }

   private static void ring(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d o, float y, float r, float w, int c, float aIn, float aOut) {
      if (!(r <= 0.0F) && (!(aIn <= 0.002F) || !(aOut <= 0.002F))) {
         int seg = Math.max(48, (int)(r * 24.0F));

         for (int i = 0; i < seg; i++) {
            double t0 = i * Math.PI * 2.0 / seg;
            double t1 = (i + 1) * Math.PI * 2.0 / seg;
            double c0 = Math.cos(t0);
            double s0 = Math.sin(t0);
            double c1 = Math.cos(t1);
            double s1 = Math.sin(t1);
            v(vc, m, cam, o.x + c0 * r, y, o.z + s0 * r, c, aIn);
            v(vc, m, cam, o.x + c1 * r, y, o.z + s1 * r, c, aIn);
            v(vc, m, cam, o.x + c1 * (r + w), y, o.z + s1 * (r + w), c, aOut);
            v(vc, m, cam, o.x + c0 * (r + w), y, o.z + s0 * (r + w), c, aOut);
         }
      }
   }

   static int mix(int a, int b, float t) {
      int ar = a >> 16 & 0xFF;
      int ag = a >> 8 & 0xFF;
      int ab = a & 0xFF;
      int br = b >> 16 & 0xFF;
      int bg = b >> 8 & 0xFF;
      int bb = b & 0xFF;
      return 0xFF000000 | (int)(ar + (br - ar) * t) << 16 | (int)(ag + (bg - ag) * t) << 8 | (int)(ab + (bb - ab) * t);
   }

   private static final class LiftView implements BlockRenderView {
      private final ClientWorld world;
      private final BlockPos self;

      LiftView(ClientWorld world, BlockPos self) {
         this.world = world;
         this.self = self;
      }

      private boolean beside(BlockPos pos) {
         return !pos.equals(this.self);
      }

      private BlockPos lit(BlockPos pos) {
         return new BlockPos(pos.getX(), this.self.getY() + 1, pos.getZ());
      }

      public float getBrightness(Direction direction, boolean shaded) {
         return this.world.getBrightness(direction, shaded);
      }

      public LightingProvider getLightingProvider() {
         return this.world.getLightingProvider();
      }

      public int getColor(BlockPos pos, ColorResolver resolver) {
         return this.world.getColor(pos, resolver);
      }

      public int getLightLevel(LightType type, BlockPos pos) {
         return this.world.getLightLevel(type, this.lit(pos));
      }

      public int getBaseLightLevel(BlockPos pos, int ambientDarkness) {
         return this.world.getBaseLightLevel(this.lit(pos), ambientDarkness);
      }

      public boolean isSkyVisible(BlockPos pos) {
         return this.world.isSkyVisible(this.lit(pos));
      }

      public BlockEntity getBlockEntity(BlockPos pos) {
         return this.beside(pos) ? null : this.world.getBlockEntity(pos);
      }

      public BlockState getBlockState(BlockPos pos) {
         return this.beside(pos) ? Blocks.AIR.getDefaultState() : this.world.getBlockState(pos);
      }

      public FluidState getFluidState(BlockPos pos) {
         return this.beside(pos) ? Fluids.EMPTY.getDefaultState() : this.world.getFluidState(pos);
      }

      public int getHeight() {
         return this.world.getHeight();
      }

      public int getBottomY() {
         return this.world.getBottomY();
      }
   }

   static final class Ripple {
      final Vec3d origin;
      final long start;
      final float radius;
      final float seconds;
      final int rings;
      final int color;

      Ripple(Vec3d origin, long start, float radius, float seconds, int rings, int color) {
         this.origin = origin;
         this.start = start;
         this.radius = radius;
         this.seconds = seconds;
         this.rings = rings;
         this.color = color;
      }

      boolean alive(long now) {
         return (float)(now - this.start) < (this.seconds + 0.14F * (this.rings - 1)) * 1000.0F;
      }
   }

   record Style(
      int kind,
      float radius,
      float seconds,
      int shape,
      float fill,
      float edge,
      boolean grid,
      boolean bump,
      int glowColor,
      int fillColor,
      boolean terrain,
      float blockLift,
      int cracks
   ) {
   }

   private record Tile(int x, int z, float top, float dist, int by, boolean liftable) {
   }

   static final class Wave {
      final Vec3d origin;
      final long start;
      final ShockwaveFx.Style style;
      final List<ShockwaveFx.Tile> tiles = new ArrayList<>();
      final Map<Long, ShockwaveFx.Tile> byColumn = new HashMap<>();
      final List<float[]> cracks = new ArrayList<>();

      Wave(Vec3d origin, long start, ShockwaveFx.Style style) {
         this.origin = origin;
         this.start = start;
         this.style = style;
      }

      boolean alive(long now) {
         return (float)(now - this.start) < this.style.seconds() * 1000.0F;
      }
   }
}
