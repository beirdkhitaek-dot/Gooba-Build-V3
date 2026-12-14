package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.SnowBlock;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventJump;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Jump Cube",
   desc = "Spawns animated rotating cubes around you when you jump",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class JumpCube extends Module {
   public ModeSetting typeColor = new ModeSetting(this, "Color Mode", "Theme", "Custom");
   public ColorSetting tintColor = new ColorSetting(this, "Color", -16711681).setVisible(() -> this.typeColor.is("Custom"));
   public SliderSetting count = new SliderSetting(this, "Cubes", 3.0F, 1.0F, 10.0F, 1.0F);
   public SliderSetting size = new SliderSetting(this, "Size", 0.18F, 0.05F, 0.4F, 0.01F);
   private static final int RES_PX = 16;
   private static final long LIFETIME_MS = 2000L;
   private static final double SPAWN_MIN_DST = 0.6;
   private static final double SPAWN_MAX_DST = 2.6;
   private static final double MAX_OWNER_DIST = 6.0;
   private static final long RANGE_FADE_MS = 400L;
   private static final int[] JUMP_YAWS = new int[]{0, 90, 180, 270};
   private final Random random = new Random();
   private final List<JumpCube.Cube> cubes = new ArrayList<>();
   private final List<JumpCube.Cube> visible = new ArrayList<>();
   private final BufferAllocator allocator = new BufferAllocator(65536);
   private static final Identifier GLOW_TEX_BIG = Identifier.of("client", "textures/visuals/particles_1.png");
   private static final Identifier GLOW_TEX_SMALL = Identifier.of("client", "textures/visuals/particles_2.png");
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "jump_cube_fill"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer FILL_LAYER = RenderLayer.of(
      "jump_cube_fill", RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(8192).build()
   );
   private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "jump_cube_lines"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LINE_LAYER = RenderLayer.of(
      "jump_cube_lines", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(4096).build()
   );
   private static final RenderPipeline GLOW_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_TEX_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "jump_cube_glow"))
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer GLOW_LAYER_BIG = RenderLayer.of(
      "jump_cube_glow_big", RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", GLOW_TEX_BIG).translucent().expectedBufferSize(4096).build()
   );
   private static final RenderLayer GLOW_LAYER_SMALL = RenderLayer.of(
      "jump_cube_glow_small", RenderSetup.builder(GLOW_PIPELINE).texture("Sampler0", GLOW_TEX_SMALL).translucent().expectedBufferSize(4096).build()
   );

   @Override
   protected void onDisable() {
      this.cubes.clear();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.cubes.clear();
   }

   @EventHandler
   public void onJump(EventJump e) {
      for (JumpCube.Cube c : this.cubes) {
         c.tryStartJump();
      }
   }

   @EventHandler
   public void onTick(EventTick e) {
      if (mc.player != null && mc.world != null) {
         Vec3d playerPos = mc.player.getEntityPos();
         List<BlockPos> candidates = this.getPlaceableAround(playerPos, 0.6, 2.6, 3);
         int toSpawn = this.count.getValue().intValue();

         for (int i = 0; i < toSpawn && !candidates.isEmpty(); i++) {
            int idx = this.random.nextInt(candidates.size());
            Vec3d sp = this.findSpawnPoint(candidates.get(idx), playerPos);
            if (sp != null) {
               this.cubes.add(new JumpCube.Cube(sp));
            }
         }

         this.cubes.forEach(JumpCube.Cube::updateLogic);
         this.cubes.removeIf(JumpCube.Cube::isDead);
      }
   }

   @EventHandler
   public void onRender(EventRender3D e) {
      if (mc.player != null && mc.world != null && !this.cubes.isEmpty()) {
         float pt = e.getTickDelta();
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         MatrixStack pose = e.getMatrixStack();
         float s = this.size.getValue();
         int base = this.typeColor.is("Theme") ? ColorUtil.getClientColor1(1) : this.tintColor.getValue();
         int cr = base >> 16 & 0xFF;
         int cg = base >> 8 & 0xFF;
         int cb = base & 0xFF;
         this.visible.clear();

         for (JumpCube.Cube c : this.cubes) {
            float alpha;
            if (!c.isDead() && !((alpha = c.getAlpha()) < 0.01F)) {
               double wx = c.spawnPos.x - cam.x;
               double wy = MathHelper.lerp(pt, c.prevY, c.y) + 0.03125 + s * 0.5 + c.getJumpYOffset(pt) - cam.y;
               double wz = c.spawnPos.z - cam.z;
               pose.push();
               pose.translate(wx, wy, wz);
               if (c.jumpTicksMax > 0) {
                  float tLerped = MathHelper.lerp(pt, c.prevJumpTicks, c.jumpTicks);
                  float phase = 1.0F - tLerped / c.jumpTicksMax;
                  pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(c.jumpYaw));
                  pose.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F * phase));
               }

               pose.scale(alpha, alpha, alpha);
               c.cubeMatrix.set(pose.peek().getPositionMatrix());
               pose.pop();
               pose.push();
               pose.translate(wx, wy, wz);
               pose.multiply(mc.gameRenderer.getCamera().getRotation());
               pose.translate(0.0F, 0.0F, s * 1.8F);
               pose.scale(alpha, alpha, alpha);
               c.glowMatrix.set(pose.peek().getPositionMatrix());
               pose.pop();
               c.cachedAlpha = alpha;
               this.visible.add(c);
            }
         }

         if (!this.visible.isEmpty()) {
            Immediate immediate = VertexConsumerProvider.immediate(this.allocator);
            VertexConsumer buf = immediate.getBuffer(FILL_LAYER);

            for (JumpCube.Cube cx : this.visible) {
               int fa = (int)(cx.cachedAlpha * 0.2F * 255.0F);
               if (fa > 0) {
                  drawCubeFill(buf, cx.cubeMatrix, s, cr, cg, cb, fa);
               }
            }

            buf = immediate.getBuffer(LINE_LAYER);

            for (JumpCube.Cube cxx : this.visible) {
               int ea = (int)(cxx.cachedAlpha * 255.0F);
               if (ea > 0) {
                  drawCubeEdges(buf, cxx.cubeMatrix, s, cr, cg, cb, ea);
               }
            }

            buf = immediate.getBuffer(GLOW_LAYER_BIG);

            for (JumpCube.Cube cxxx : this.visible) {
               drawGlow(buf, cxxx.glowMatrix, cr, cg, cb, (int)(35.0F * cxxx.cachedAlpha), s * 5.5F);
            }

            buf = immediate.getBuffer(GLOW_LAYER_SMALL);

            for (JumpCube.Cube cxxx : this.visible) {
               drawGlow(buf, cxxx.glowMatrix, cr, cg, cb, (int)(40.0F * cxxx.cachedAlpha), s * 1.8F);
            }

            immediate.draw();
         }
      }
   }

   private List<BlockPos> getPlaceableAround(Vec3d center, double minDst, double maxDst, int offsetDown) {
      ArrayList<BlockPos> result = new ArrayList<>();
      if (mc.world == null) {
         return result;
      } else {
         double xE = center.x;
         double yE = center.y + 1.0;
         double zE = center.z;

         for (double x = xE - maxDst; x < xE + maxDst; x++) {
            for (double z = zE - maxDst; z < zE + maxDst; z++) {
               for (double y = yE - offsetDown; y < yE; y++) {
                  BlockPos pos = BlockPos.ofFloored(x, y, z);
                  if (this.canPlace(pos) && !result.contains(pos)) {
                     result.add(pos);
                  }
               }
            }
         }

         return result;
      }
   }

   private boolean canPlace(BlockPos pos) {
      if (mc.world == null) {
         return false;
      } else {
         BlockState state = mc.world.getBlockState(pos);
         boolean open = state.isAir()
            || state.getBlock() instanceof SnowBlock
            || state.isReplaceable() && state.getCollisionShape(mc.world, pos).isEmpty();
         if (!open) {
            return false;
         } else {
            return mc.world.isAir(pos.down()) ? false : mc.world.getOtherEntities(null, new Box(pos)).isEmpty();
         }
      }
   }

   private Vec3d findSpawnPoint(BlockPos pos, Vec3d playerPos) {
      double resOff = 0.0625;
      double half = resOff / 2.0;

      for (int att = 64; att > 0; att--) {
         Vec3d v = new Vec3d(
            pos.getX() + this.random.nextDouble(), pos.getY() + this.random.nextDouble(), pos.getZ() + this.random.nextDouble()
         );
         double dst = v.distanceTo(playerPos);
         if (dst >= 0.6 && dst <= 2.6) {
            double sx = Math.floor(v.x * 16.0) / 16.0 + half;
            double sy = Math.floor(v.y) + half - resOff;
            double sz = Math.floor(v.z * 16.0) / 16.0 + half;
            return new Vec3d(sx, sy, sz);
         }
      }

      return null;
   }

   private static double groundBelow(double x, double bottomY, double z) {
      Mutable bp = new Mutable();
      int startY = MathHelper.floor(bottomY + 0.001);

      for (int by = startY; by > startY - 16; by--) {
         bp.set(MathHelper.floor(x), by, MathHelper.floor(z));
         BlockState state = mc.world.getBlockState(bp);
         VoxelShape shape = state.getBlock() instanceof SnowBlock ? state.getOutlineShape(mc.world, bp) : state.getCollisionShape(mc.world, bp);
         if (!shape.isEmpty()) {
            double best = Double.NEGATIVE_INFINITY;
            double lx = x - bp.getX();
            double lz = z - bp.getZ();

            for (Box b : shape.getBoundingBoxes()) {
               double top = by + b.maxY;
               if (lx >= b.minX && lx <= b.maxX && lz >= b.minZ && lz <= b.maxZ && top <= bottomY + 0.001 && top > best) {
                  best = top;
               }
            }

            if (best != Double.NEGATIVE_INFINITY) {
               return best;
            }
         }
      }

      return bottomY - 16.0;
   }

   private static void drawCubeFill(VertexConsumer b, Matrix4f m, float s, int r, int g, int bl, int a) {
      float h = s / 2.0F;
      b.vertex(m, -h, -h, -h).color(r, g, bl, a);
      b.vertex(m, h, -h, -h).color(r, g, bl, a);
      b.vertex(m, h, -h, h).color(r, g, bl, a);
      b.vertex(m, -h, -h, h).color(r, g, bl, a);
      b.vertex(m, -h, h, -h).color(r, g, bl, a);
      b.vertex(m, h, h, -h).color(r, g, bl, a);
      b.vertex(m, h, h, h).color(r, g, bl, a);
      b.vertex(m, -h, h, h).color(r, g, bl, a);
      b.vertex(m, -h, -h, -h).color(r, g, bl, a);
      b.vertex(m, h, -h, -h).color(r, g, bl, a);
      b.vertex(m, h, h, -h).color(r, g, bl, a);
      b.vertex(m, -h, h, -h).color(r, g, bl, a);
      b.vertex(m, -h, -h, h).color(r, g, bl, a);
      b.vertex(m, h, -h, h).color(r, g, bl, a);
      b.vertex(m, h, h, h).color(r, g, bl, a);
      b.vertex(m, -h, h, h).color(r, g, bl, a);
      b.vertex(m, -h, -h, -h).color(r, g, bl, a);
      b.vertex(m, -h, -h, h).color(r, g, bl, a);
      b.vertex(m, -h, h, h).color(r, g, bl, a);
      b.vertex(m, -h, h, -h).color(r, g, bl, a);
      b.vertex(m, h, -h, -h).color(r, g, bl, a);
      b.vertex(m, h, -h, h).color(r, g, bl, a);
      b.vertex(m, h, h, h).color(r, g, bl, a);
      b.vertex(m, h, h, -h).color(r, g, bl, a);
   }

   private static void drawCubeEdges(VertexConsumer b, Matrix4f m, float s, int r, int g, int bl, int a) {
      float h = s / 2.0F;
      line(b, m, -h, -h, -h, h, -h, -h, r, g, bl, a);
      line(b, m, h, -h, -h, h, -h, h, r, g, bl, a);
      line(b, m, h, -h, h, -h, -h, h, r, g, bl, a);
      line(b, m, -h, -h, h, -h, -h, -h, r, g, bl, a);
      line(b, m, -h, h, -h, h, h, -h, r, g, bl, a);
      line(b, m, h, h, -h, h, h, h, r, g, bl, a);
      line(b, m, h, h, h, -h, h, h, r, g, bl, a);
      line(b, m, -h, h, h, -h, h, -h, r, g, bl, a);
      line(b, m, -h, -h, -h, -h, h, -h, r, g, bl, a);
      line(b, m, h, -h, -h, h, h, -h, r, g, bl, a);
      line(b, m, h, -h, h, h, h, h, r, g, bl, a);
      line(b, m, -h, -h, h, -h, h, h, r, g, bl, a);
   }

   private static void line(VertexConsumer b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int bl, int a) {
      b.vertex(m, x1, y1, z1).color(r, g, bl, a);
      b.vertex(m, x2, y2, z2).color(r, g, bl, a);
   }

   private static void drawGlow(VertexConsumer buf, Matrix4f m, int r, int g, int b, int alpha, float s) {
      if (alpha > 0) {
         buf.vertex(m, -s, -s, 0.0F)
            .color(r, g, b, alpha)
            .texture(0.0F, 1.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
         buf.vertex(m, s, -s, 0.0F)
            .color(r, g, b, alpha)
            .texture(1.0F, 1.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
         buf.vertex(m, s, s, 0.0F)
            .color(r, g, b, alpha)
            .texture(1.0F, 0.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
         buf.vertex(m, -s, s, 0.0F)
            .color(r, g, b, alpha)
            .texture(0.0F, 0.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
      }
   }

   @Environment(EnvType.CLIENT)
   private class Cube {
      final Vec3d spawnPos;
      double y;
      double prevY;
      double fallSpeed = 0.0;
      final long spawnTime = System.currentTimeMillis();
      float cachedAlpha;
      int jumpTicks = 0;
      int prevJumpTicks = 0;
      int jumpTicksMax = 0;
      int jumpYaw = 0;
      double jumpHeight = 0.0;
      boolean outOfRange = false;
      long outOfRangeStart = 0L;
      final Matrix4f cubeMatrix = new Matrix4f();
      final Matrix4f glowMatrix = new Matrix4f();

      Cube(Vec3d spawnPos) {
         this.spawnPos = spawnPos;
         this.y = this.prevY = spawnPos.y;
         if (IMinecraft.mc.world != null) {
            this.y = this.prevY = JumpCube.groundBelow(spawnPos.x, spawnPos.y + 0.03125 + 0.999, spawnPos.z) - 0.03125;
         }
      }

      void updateLogic() {
         this.prevJumpTicks = this.jumpTicks;
         this.prevY = this.y;
         this.applyGravity();
         if (this.jumpTicks > 0) {
            this.jumpTicks--;
         }

         if (IMinecraft.mc.player != null && IMinecraft.mc.player.getEntityPos().distanceTo(this.spawnPos) > 6.0 && !this.outOfRange) {
            this.outOfRange = true;
            this.outOfRangeStart = System.currentTimeMillis();
         }
      }

      private void applyGravity() {
         if (IMinecraft.mc.world != null) {
            double rest = JumpCube.groundBelow(this.spawnPos.x, this.y + 0.03125, this.spawnPos.z) - 0.03125;
            if (this.y <= rest + 1.0E-4) {
               this.y = Math.max(this.y, rest);
               this.fallSpeed = 0.0;
            } else {
               this.fallSpeed = Math.min(this.fallSpeed + 0.04, 1.0);
               this.y = Math.max(this.y - this.fallSpeed, rest);
               if (this.y == rest) {
                  this.fallSpeed = 0.0;
               }
            }
         }
      }

      void tryStartJump() {
         if (this.jumpTicks <= 0) {
            this.jumpTicksMax = this.jumpTicks = (int)(14.0F * (0.5F + 0.5F * JumpCube.this.random.nextFloat()));
            this.jumpHeight = (2 + JumpCube.this.random.nextInt(11)) / 16.0;
            this.jumpYaw = JumpCube.JUMP_YAWS[JumpCube.this.random.nextInt(JumpCube.JUMP_YAWS.length)];
         }
      }

      float getTimePc() {
         return MathHelper.clamp((float)(System.currentTimeMillis() - this.spawnTime) / 2000.0F, 0.0F, 1.0F);
      }

      float getRangeFade() {
         return !this.outOfRange ? 1.0F : MathHelper.clamp(1.0F - (float)(System.currentTimeMillis() - this.outOfRangeStart) / 400.0F, 0.0F, 1.0F);
      }

      float getAlpha() {
         float t = this.getTimePc();
         float a = t < 0.1F ? t / 0.1F : (t > 0.8F ? 1.0F - (t - 0.8F) / 0.2F : 1.0F);
         return MathHelper.clamp(a, 0.0F, 1.0F) * this.getRangeFade();
      }

      double getJumpYOffset(float pt) {
         if (this.jumpTicksMax <= 0) {
            return 0.0;
         } else {
            float t = MathHelper.lerp(pt, this.prevJumpTicks, this.jumpTicks) / this.jumpTicksMax;
            if (t > 0.5F) {
               t = 1.0F - t;
            }

            return t * 2.0 * this.jumpHeight;
         }
      }

      boolean isDead() {
         return this.getTimePc() >= 1.0F || this.outOfRange && this.getRangeFade() <= 0.01F;
      }
   }
}
