package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.manager.event_impl.AttackEvent;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ClientLayers;
import ru.avdeeeeeva.utils.render.EntityBunkPipeline;
import ru.avdeeeeeva.utils.render.HitEffectPipeline;

@ModuleInfo(
   name = "Hit Effect",
   desc = "Spawns a shockwave over the ground and a distortion bubble on the target when you hit",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class HitEffect extends Module {
   private static final float PI2 = (float) (Math.PI * 2);
   private static final float NEAR_PLANE = 0.05F;
   public final ModeSetting style = new ModeSetting(this, "Style", "Ripple", "Scan Line", "Wave", "Splash");
   public final BooleanSetting worldGroup = new BooleanSetting(this, "Ground Wave", true).setVisible(this::ripple);
   public final ModeSetting mode = new ModeSetting(this, "Ground Mode", "Bunk", "Bloom").setVisible(() -> this.ripple() && this.worldGroup.getValue());
   public final SliderSetting radius = new SliderSetting(this, "Radius", 8.0F, 2.0F, 15.0F, 0.5F).setVisible(() -> this.ripple() && this.worldGroup.getValue());
   public final SliderSetting duration = new SliderSetting(this, "Duration", 500.0F, 200.0F, 1500.0F, 25.0F)
      .setVisible(() -> this.ripple() && this.worldGroup.getValue());
   public final SliderSetting distortion = new SliderSetting(this, "Distortion", 1.0F, 0.1F, 3.0F, 0.1F)
      .setVisible(() -> this.ripple() && this.worldGroup.getValue() && this.mode.is("Bunk"));
   public final BooleanSetting colors = new BooleanSetting(this, "Theme Color", true)
      .setVisible(() -> this.ripple() && this.worldGroup.getValue() && !this.mode.is("Bunk"));
   public final ColorSetting colorSetting = new ColorSetting(this, "Color", new Color(255, 30, 90, 255).getRGB())
      .setVisible(() -> this.ripple() && this.worldGroup.getValue() && !this.colors.getValue() && !this.mode.is("Bunk"));
   public final BooleanSetting entityGroup = new BooleanSetting(this, "Entity Bunk", true).setVisible(this::ripple);
   public final SliderSetting entityBunkRadius = new SliderSetting(this, "Bubble Radius", 0.45F, 0.1F, 1.2F, 0.05F)
      .setVisible(() -> this.ripple() && this.entityGroup.getValue());
   public final SliderSetting entityBunkDuration = new SliderSetting(this, "Bubble Duration", 400.0F, 150.0F, 1000.0F, 25.0F)
      .setVisible(() -> this.ripple() && this.entityGroup.getValue());
   public final SliderSetting entityBunkStrength = new SliderSetting(this, "Bubble Distortion", 0.7F, 0.1F, 2.5F, 0.05F)
      .setVisible(() -> this.ripple() && this.entityGroup.getValue());
   public final SliderSetting entityBunkOutlineWidth = new SliderSetting(this, "Outline Width", 2.0F, 0.5F, 5.0F, 0.1F)
      .setVisible(() -> this.ripple() && this.entityGroup.getValue());
   public final BooleanSetting entityBunkThemeColor = new BooleanSetting(this, "Outline Theme Color", true)
      .setVisible(() -> this.ripple() && this.entityGroup.getValue());
   public final ColorSetting entityBunkOutlineColor = new ColorSetting(this, "Outline Color", new Color(0, 255, 200, 255).getRGB())
      .setVisible(() -> this.ripple() && this.entityGroup.getValue() && !this.entityBunkThemeColor.getValue());
   public final SliderSetting glowDuration = new SliderSetting(this, "Effect Duration", 1100.0F, 250.0F, 3000.0F, 25.0F)
      .setVisible(() -> !this.ripple() && !this.splash());
   public final SliderSetting glowBrightness = new SliderSetting(this, "Brightness", 1.0F, 0.3F, 2.0F, 0.05F).setVisible(() -> !this.ripple());
   public final ModeSetting glowColorMode = new ModeSetting(this, "Color", "Theme", "Custom").setVisible(() -> !this.ripple());
   public final ColorSetting glowColor = new ColorSetting(this, "Custom Color", -4956929).setVisible(() -> !this.ripple() && this.glowColorMode.is("Custom"));
   private final HitGlow glow = new HitGlow(this);
   public static long testNow = -1L;
   private final List<HitEffect.Wave> waveEffects = Collections.synchronizedList(new ArrayList<>());
   private final List<HitEffect.Bunk> entityBunkHits = Collections.synchronizedList(new ArrayList<>());
   private final HitEffectPipeline hitPipeline = new HitEffectPipeline();
   private final EntityBunkPipeline bunkPipeline = new EntityBunkPipeline();
   private BufferAllocator allocator;
   private Immediate imm;

   private boolean ripple() {
      return this.style.is("Ripple");
   }

   public void testHit(Entity target) {
      HitSplashFx.hit(target, splashNow());
   }

   static long splashNow() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }

   private boolean splash() {
      return this.style.is("Splash");
   }

   private int splashBase() {
      return 0xFF000000 | Palette.soft(this.glowColorMode.is("Custom") ? this.glowColor.getValue() : ColorUtil.getClientColor1(0));
   }

   @Override
   protected void onDisable() {
      this.waveEffects.clear();
      this.entityBunkHits.clear();
      this.glow.clear();
      HitSplashFx.clear();
      if (this.allocator != null) {
         this.allocator.close();
         this.allocator = null;
         this.imm = null;
      }
   }

   @EventHandler
   public void onAttack(AttackEvent e) {
      Entity target = e.getTarget();
      if (target != null && this.splash()) {
         HitSplashFx.hit(target, splashNow());
      } else if (target != null && !this.ripple()) {
         if (target instanceof LivingEntity living) {
            this.glow.hit(living, this.style.getValue());
         }
      } else if (target != null) {
         Vec3d exactHitPos = this.var91(target);
         if (this.worldGroup.getValue()) {
            this.var92(target.getBlockPos(), exactHitPos);
         }

         if (this.entityGroup.getValue() && target instanceof LivingEntity livingTarget) {
            this.entityBunkHits.add(new HitEffect.Bunk(livingTarget, exactHitPos, splashNow()));
         }
      }
   }

   @EventHandler(
      priority = 500
   )
   public void onRender(EventRender3D e) {
      if (mc.world != null) {
         if (this.splash()) {
            int base = this.splashBase();
            HitSplashFx.prepare();
            HitSplashFx.render(
               e.getMatrixStack().peek().getPositionMatrix(),
               mc.gameRenderer.getCamera().getCameraPos(),
               splashNow(),
               ShockwaveFx.mix(base, -14021028, 0.35F),
               ShockwaveFx.mix(base, -1, 0.3F),
               this.glowBrightness.getValue()
            );
         } else {
            HitSplashFx.clear();
         }

         this.glow.render(e);
         this.waveEffects.removeIf(HitEffect.Wave::var96);
         this.entityBunkHits.removeIf(HitEffect.Bunk::var97);
         if (this.worldGroup.getValue() && !this.waveEffects.isEmpty()) {
            if (this.mode.is("Bunk")) {
               this.var94();
            } else {
               if (this.allocator == null) {
                  this.allocator = new BufferAllocator(2097152);
                  this.imm = VertexConsumerProvider.immediate(this.allocator);
               }

               MatrixStack stack = e.getMatrixStack();
               Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
               stack.push();
               stack.translate(-cam.x, -cam.y, -cam.z);
               Matrix4f mat = stack.peek().getPositionMatrix();

               for (HitEffect.Wave wave : this.waveEffects) {
                  wave.var98(mat);
               }

               stack.pop();
               this.imm.draw();
            }
         }

         if (this.entityGroup.getValue() && !this.entityBunkHits.isEmpty()) {
            this.var95();
         }
      }
   }

   private Vec3d var91(Entity target) {
      if (mc.crosshairTarget instanceof EntityHitResult entityHit && entityHit.getEntity() == target) {
         return entityHit.getPos();
      } else if (mc.player != null) {
         Vec3d eyePos = mc.player.getEyePos();
         Box box = target.getBoundingBox();
         double clampedX = MathHelper.clamp(eyePos.x, box.minX, box.maxX);
         double clampedY = MathHelper.clamp(eyePos.y, box.minY, box.maxY);
         double clampedZ = MathHelper.clamp(eyePos.z, box.minZ, box.maxZ);
         return new Vec3d(clampedX, clampedY, clampedZ);
      } else {
         return target.getEntityPos().add(0.0, target.getHeight() * 0.5, 0.0);
      }
   }

   private void var92(BlockPos pos, Vec3d exactHitPos) {
      if (mc.world != null && pos != null) {
         BlockPos groundPos = this.var93(pos);
         if (groundPos != null) {
            this.waveEffects.add(new HitEffect.Wave(groundPos, exactHitPos, splashNow()));
         }
      }
   }

   private BlockPos var93(BlockPos pos) {
      if (mc.world == null) {
         return pos;
      } else {
         for (int y = 0; y <= 10; y++) {
            BlockPos down = pos.down(y);
            if (mc.world.isInBuildLimit(down) && !mc.world.getBlockState(down).isAir()) {
               return down;
            }
         }

         return pos;
      }
   }

   private void var94() {
      Framebuffer fb = mc.getFramebuffer();
      if (fb != null) {
         GpuTextureView colorView = fb.getColorAttachmentView();
         GpuTextureView depthView = fb.getDepthAttachmentView();
         if (colorView != null && depthView != null) {
            int fw = fb.textureWidth;
            int fh = fb.textureHeight;
            if (fw > 0 && fh > 0) {
               float time = (float)(splashNow() % 100000L) / 1000.0F;
               Camera cam = mc.gameRenderer.getCamera();
               Vec3d camPosVec = cam.getCameraPos();
               Vector3f camPos = new Vector3f((float)camPosVec.x, (float)camPosVec.y, (float)camPosVec.z);
               float dynamicFov = ((Integer)mc.options.getFov().getValue()).floatValue();

               try {
                  dynamicFov = mc.gameRenderer.getFov(cam, mc.getRenderTickCounter().getTickProgress(true), true);
               } catch (Throwable var17) {
               }

               float fovRad = (float)Math.toRadians(dynamicFov);
               float aspect = (float)fw / fh;
               Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, 0.05F, mc.gameRenderer.getFarPlaneDistance());
               Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation()).invert();
               Matrix4f invProj = new Matrix4f(projMatrix).invert();
               Matrix4f invView = new Matrix4f(viewMatrix).invert();
               this.hitPipeline.render(colorView, colorView, depthView, fw, fh, time, this.waveEffects, projMatrix, viewMatrix, invProj, invView, camPos);
            }
         }
      }
   }

   private void var95() {
      Framebuffer fb = mc.getFramebuffer();
      if (fb != null) {
         GpuTextureView colorView = fb.getColorAttachmentView();
         GpuTextureView depthView = fb.getDepthAttachmentView();
         if (colorView != null && depthView != null) {
            int fw = fb.textureWidth;
            int fh = fb.textureHeight;
            if (fw > 0 && fh > 0) {
               float time = (float)(splashNow() % 100000L) / 1000.0F;
               Camera cam = mc.gameRenderer.getCamera();
               Vec3d camPosVec = cam.getCameraPos();
               Vector3f camPos = new Vector3f((float)camPosVec.x, (float)camPosVec.y, (float)camPosVec.z);
               float dynamicFov = ((Integer)mc.options.getFov().getValue()).floatValue();

               try {
                  dynamicFov = mc.gameRenderer.getFov(cam, mc.getRenderTickCounter().getTickProgress(true), true);
               } catch (Throwable var17) {
               }

               float fovRad = (float)Math.toRadians(dynamicFov);
               float aspect = (float)fw / fh;
               Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, 0.05F, mc.gameRenderer.getFarPlaneDistance());
               Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation()).invert();
               Matrix4f invProj = new Matrix4f(projMatrix).invert();
               Matrix4f invView = new Matrix4f(viewMatrix).invert();
               this.bunkPipeline.render(colorView, colorView, depthView, fw, fh, time, this.entityBunkHits, projMatrix, viewMatrix, invProj, invView, camPos);
            }
         }
      }
   }

   private static void var103(VertexConsumer buf, Matrix4f mat, Vec3d p1, Vec3d p2, Vec3d p3, Vec3d p4, int c1, int c2, int c3, int c4) {
      buf.vertex(mat, (float)p1.x, (float)p1.y, (float)p1.z).color(c1);
      buf.vertex(mat, (float)p2.x, (float)p2.y, (float)p2.z).color(c2);
      buf.vertex(mat, (float)p3.x, (float)p3.y, (float)p3.z).color(c3);
      buf.vertex(mat, (float)p4.x, (float)p4.y, (float)p4.z).color(c4);
   }

   @Environment(EnvType.CLIENT)
   private class Bunk implements EntityBunkPipeline.BunkData {
      private final LivingEntity target;
      private final Vec3d localHitOffset;
      private final long startTime;

      Bunk(LivingEntity target, Vec3d hitPos, long startTime) {
         this.target = target;
         this.startTime = startTime;
         this.localHitOffset = hitPos.subtract(target.getEntityPos());
      }

      boolean var97() {
         return HitEffect.splashNow() - this.startTime > (long)HitEffect.this.entityBunkDuration.getValue().floatValue() || !this.target.isAlive();
      }

      @Override
      public Vec3d var78() {
         return this.target.getEntityPos().add(this.localHitOffset);
      }

      @Override
      public Vec3d var79() {
         return this.target.getEntityPos().add(0.0, this.target.getHeight() * 0.5, 0.0);
      }

      @Override
      public float var80() {
         return Math.max(this.target.getWidth(), this.target.getHeight()) * 0.85F;
      }

      @Override
      public float var81() {
         return this.var82() * HitEffect.this.entityBunkRadius.getValue();
      }

      @Override
      public float var82() {
         long elapsed = HitEffect.splashNow() - this.startTime;
         return Math.min(1.0F, (float)elapsed / HitEffect.this.entityBunkDuration.getValue());
      }

      @Override
      public float var83() {
         return HitEffect.this.entityBunkStrength.getValue();
      }

      @Override
      public float var84() {
         return HitEffect.this.entityBunkOutlineWidth.getValue();
      }

      @Override
      public int var85() {
         return HitEffect.this.entityBunkThemeColor.getValue() ? ColorUtil.getClientColor1(0) : HitEffect.this.entityBunkOutlineColor.getValue();
      }

      @Override
      public float var86() {
         return 1.0F - this.var82();
      }
   }

   @Environment(EnvType.CLIENT)
   private class Wave implements HitEffectPipeline.DropData {
      private final BlockPos centerPos;
      private final Vec3d exactHitPos;
      private final long startTime;

      Wave(BlockPos centerPos, Vec3d exactHitPos, long startTime) {
         this.centerPos = centerPos;
         this.exactHitPos = exactHitPos;
         this.startTime = startTime;
      }

      boolean var96() {
         return HitEffect.splashNow() - this.startTime > (long)HitEffect.this.duration.getValue().floatValue();
      }

      @Override
      public Vec3d var68() {
         return this.exactHitPos;
      }

      @Override
      public float var69() {
         return this.var70() * HitEffect.this.radius.getValue();
      }

      @Override
      public float var70() {
         long elapsed = HitEffect.splashNow() - this.startTime;
         return Math.min(1.0F, (float)elapsed / HitEffect.this.duration.getValue());
      }

      @Override
      public float var71() {
         return HitEffect.this.radius.getValue();
      }

      @Override
      public float var72() {
         return HitEffect.this.distortion.getValue();
      }

      @Override
      public float var73() {
         float globalAlpha = 1.0F - this.var70();
         return (float)Math.pow(globalAlpha, 0.5);
      }

      void var98(Matrix4f mat) {
         if (IMinecraft.mc.world != null) {
            float currentRadius = this.var69();
            float globalAlpha = this.var73();
            if (HitEffect.this.mode.is("Bloom")) {
               this.var99(mat, currentRadius, globalAlpha);
            }
         }
      }

      private void var99(Matrix4f mat, float currentRadius, float globalAlpha) {
         double centerX = this.centerPos.getX() + 0.5;
         double centerZ = this.centerPos.getZ() + 0.5;
         double refY = this.centerPos.getY();
         if (!(currentRadius < 0.1F)) {
            int segments = MathHelper.clamp((int)(currentRadius * 28.0F), 64, 240);
            int radialSteps = 20;
            float ringWidth = 0.85F;
            float rIn = Math.max(0.0F, currentRadius - ringWidth / 2.0F);
            float rOut = currentRadius + ringWidth / 2.0F;
            float dr = (rOut - rIn) / radialSteps;
            int baseColor = HitEffect.this.colors.getValue() ? ColorUtil.getClientColor1(0) : HitEffect.this.colorSetting.getValue();
            int peakAlpha = (int)(globalAlpha * 235.0F);
            float[] radii = new float[radialSteps + 1];
            int[] cols = new int[radialSteps + 1];

            for (int k = 0; k <= radialSteps; k++) {
               radii[k] = rIn + k * dr;
               float t = (float)k / radialSteps;
               float distFromCenter = Math.abs(t - 0.5F) * 2.0F;
               float fade = (float)Math.pow(1.0F - distFromCenter, 2.0);
               cols[k] = ColorUtil.replAlpha(baseColor, (int)(peakAlpha * fade));
            }

            float[] sins = new float[segments + 1];
            float[] coss = new float[segments + 1];

            for (int i = 0; i <= segments; i++) {
               float angle = (float)i / segments * (float) (Math.PI * 2);
               sins[i] = MathHelper.sin(angle);
               coss[i] = MathHelper.cos(angle);
            }

            double[][] cellY = new double[segments][radialSteps];

            for (int i = 0; i < segments; i++) {
               float midSin = MathHelper.sin((i + 0.5F) / segments * (float) (Math.PI * 2));
               float midCos = MathHelper.cos((i + 0.5F) / segments * (float) (Math.PI * 2));

               for (int k = 0; k < radialSteps; k++) {
                  float midR = (radii[k] + radii[k + 1]) / 2.0F;
                  double px = centerX - midSin * midR;
                  double pz = centerZ + midCos * midR;
                  cellY[i][k] = this.var100(px, pz, refY) + 0.012;
               }
            }

            VertexConsumer buf = HitEffect.this.imm.getBuffer(ClientLayers.FILL);

            for (int i = 0; i < segments; i++) {
               int nextI = (i + 1) % segments;
               float sin1 = sins[i];
               float cos1 = coss[i];
               float sin2 = sins[i + 1];
               float cos2 = coss[i + 1];

               for (int k = 0; k < radialSteps; k++) {
                  float r1 = radii[k];
                  float r2 = radii[k + 1];
                  int c1 = cols[k];
                  int c2 = cols[k + 1];
                  double y = cellY[i][k];
                  Vec3d p1 = new Vec3d(centerX - sin1 * r1, y, centerZ + cos1 * r1);
                  Vec3d p2 = new Vec3d(centerX - sin2 * r1, y, centerZ + cos2 * r1);
                  Vec3d p3 = new Vec3d(centerX - sin2 * r2, y, centerZ + cos2 * r2);
                  Vec3d p4 = new Vec3d(centerX - sin1 * r2, y, centerZ + cos1 * r2);
                  HitEffect.var103(buf, mat, p1, p2, p3, p4, c1, c1, c2, c2);
                  if (k + 1 < radialSteps) {
                     double nextRadialY = cellY[i][k + 1];
                     if (Math.abs(y - nextRadialY) > 0.02) {
                        double lowY = Math.min(y, nextRadialY);
                        double highY = Math.max(y, nextRadialY);
                        HitEffect.var103(
                           buf,
                           mat,
                           new Vec3d(p4.x, lowY, p4.z),
                           new Vec3d(p3.x, lowY, p3.z),
                           new Vec3d(p3.x, highY, p3.z),
                           new Vec3d(p4.x, highY, p4.z),
                           c2,
                           c2,
                           c2,
                           c2
                        );
                     }
                  }

                  double nextAngularY = cellY[nextI][k];
                  if (Math.abs(y - nextAngularY) > 0.02) {
                     double lowY = Math.min(y, nextAngularY);
                     double highY = Math.max(y, nextAngularY);
                     int avgColor = ColorUtil.replAlpha(baseColor, (int)(peakAlpha * (1.0F - Math.abs(k - radialSteps / 2.0F) / (radialSteps / 2.0F))));
                     HitEffect.var103(
                        buf,
                        mat,
                        new Vec3d(p2.x, lowY, p2.z),
                        new Vec3d(p3.x, lowY, p3.z),
                        new Vec3d(p3.x, highY, p3.z),
                        new Vec3d(p2.x, highY, p2.z),
                        avgColor,
                        avgColor,
                        avgColor,
                        avgColor
                     );
                  }
               }
            }
         }
      }

      private double var100(double x, double z, double refY) {
         if (IMinecraft.mc.world == null) {
            return refY;
         } else {
            int bx = MathHelper.floor(x);
            int bz = MathHelper.floor(z);
            int startY = MathHelper.floor(refY) + 4;
            Mutable pos = new Mutable(bx, startY, bz);

            for (int i = 0; i <= 10; i++) {
               BlockState state = IMinecraft.mc.world.getBlockState(pos);
               if (!state.isAir()) {
                  VoxelShape shape = state.getCollisionShape(IMinecraft.mc.world, pos);
                  if (shape.isEmpty()) {
                     shape = state.getOutlineShape(IMinecraft.mc.world, pos);
                  }

                  if (!shape.isEmpty()) {
                     double localX = x - bx;
                     double localZ = z - bz;
                     double maxY = -1.0;

                     for (Box box : shape.getBoundingBoxes()) {
                        if (localX >= box.minX - 0.001
                           && localX <= box.maxX + 0.001
                           && localZ >= box.minZ - 0.001
                           && localZ <= box.maxZ + 0.001
                           && box.maxY > maxY) {
                           maxY = box.maxY;
                        }
                     }

                     if (maxY >= 0.0) {
                        return pos.getY() + maxY;
                     }

                     return pos.getY() + shape.getMax(Axis.Y);
                  }
               }

               pos.move(Direction.DOWN);
            }

            return refY;
         }
      }
   }
}
