package ru.avdeeeeeva.module.impl.combat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.FishEntity;
import net.minecraft.entity.passive.SchoolingFishEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.CodEntity;
import net.minecraft.entity.passive.DolphinEntity;
import net.minecraft.entity.passive.PufferfishEntity;
import net.minecraft.entity.passive.SalmonEntity;
import net.minecraft.entity.passive.TropicalFishEntity;
import net.minecraft.entity.passive.SquidEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.entity.passive.AxolotlEntity;
import net.minecraft.entity.passive.GlowSquidEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventMoveInput;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.event_impl.VisualRotEvent;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.manager.rotation.FreeLookUtil;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.manager.rotation.RotationProcess;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.combat.aura.RotationType;
import ru.avdeeeeeva.module.impl.utils.FakePlayer;
import ru.avdeeeeeva.screen.Menu;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.aura.AttackUtil;
import ru.avdeeeeeva.utils.aura.AuraUtil;
import ru.avdeeeeeva.utils.aura.UAttack;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.MoveUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;

@ModuleInfo(
   name = "Attack Aura",
   desc = "Automatically selects, aims at, and attacks nearby targets",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class AttackAura extends Module {
   public SliderSetting attackRange = new SliderSetting(this, "Attack Range", 3.0F, 2.5F, 6.0F, 0.1F);
   public SliderSetting preRange = new SliderSetting(this, "Extra Detection Range", 1.0F, 0.0F, 3.0F, 0.1F);
   public MultiBooleanSetting targets = new MultiBooleanSetting(
      this,
      "Targets",
      new BooleanSetting("Players", true),
      new BooleanSetting("Unarmored Players", true),
      new BooleanSetting("Mobs", false),
      new BooleanSetting("Friends", false)
   );
   public ModeSetting typeRotation = new ModeSetting(this, "Rotation Mode", "Universal", "Grim", "Snap", "HvH");
   public ModeSetting typeSnap = new ModeSetting(this, "Snap Mode", "360", "FOV").setVisible(() -> this.typeRotation.is("Snap"));
   public SliderSetting fov = new SliderSetting(this, "FOV", 50.0F, 25.0F, 90.0F, 1.0F)
      .setVisible(() -> this.typeRotation.is("Snap") && this.typeSnap.is("FOV"));
   public BooleanSetting fovRender = new BooleanSetting(this, "Show FOV", false).setVisible(() -> this.typeRotation.is("Snap") && this.typeSnap.is("FOV"));
   public ModeSetting typeSprint = new ModeSetting(this, "Sprint Mode", "Packet", "Silent", "Legit");
   public ModeSetting typeMove = new ModeSetting(this, "Movement Correction", "Focused", "Free");
   public ModeSetting typeTargetESP = new ModeSetting(this, "Target Effect", "Off", "Image", "Spirits", "Ring", "Cubes", "Cube").setVisible(() -> false);
   public SliderSetting cubeSize = new SliderSetting(this, "Cube size", 1.15F, 0.6F, 2.5F, 0.05F).setVisible(() -> this.typeTargetESP.is("Cube"));
   public SliderSetting cubeRotateSpeed = new SliderSetting(this, "Cube rotation speed", 1.2F, 0.2F, 4.0F, 0.05F)
      .setVisible(() -> this.typeTargetESP.is("Cube"));
   public SliderSetting cubeThickness = new SliderSetting(this, "Cube thickness", 2.2F, 0.6F, 5.0F, 0.1F).setVisible(() -> this.typeTargetESP.is("Cube"));
   public BooleanSetting cubeColorOnHit = new BooleanSetting(this, "Change Color On Hit", true).setVisible(() -> this.typeTargetESP.is("Cube"));
   public BooleanSetting cubeGlow = new BooleanSetting(this, "Cube Glow", true).setVisible(() -> this.typeTargetESP.is("Cube"));
   public MultiBooleanSetting others = new MultiBooleanSetting(
      this, "Additional Checks", new BooleanSetting("Smart Crits", false), new BooleanSetting("Hit through blocks", false)
   );
   public MultiBooleanSetting noattackto = new MultiBooleanSetting(
      this, "Pause When", new BooleanSetting("Eating", false), new BooleanSetting("Container Open", false)
   );
   public static LivingEntity target = null;
   public static int stoptick = 0;
   public static long lastAttackTime = 0L;
   public float tick = 0.0F;
   private int count;
   public boolean justAttacked = false;
   public long attackFlickAt = 0L;
   private int hitCount = 0;
   private int pitchFlickThreshold = ThreadLocalRandom.current().nextInt(14, 19);
   public boolean pitchFlickActive = false;
   public long pitchFlickEndTime = 0L;
   private static final RenderPipeline CUBE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "pipeline/aura_target_cube"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.TRANSLUCENT)
         .build()
   );
   private static final RenderLayer CUBE_LAYER = RenderLayer.of(
      "aura_target_cube", RenderSetup.builder(CUBE_PIPELINE).translucent().expectedBufferSize(16384).build()
   );
   private float cubeRotationY;
   private float cubeRotationX;
   private float cubeTargetY;
   private float cubeTargetX;
   private float cubeHitFlash;
   private int cubePrevHurtTime;
   private long cubeLastUpdate = System.currentTimeMillis();
   private LivingEntity cubeTrackedTarget;
   private Vec3d cubeLastCenter;
   private float cubeLastHalf = 0.6F;
   private double cubeLastFeetY;
   private boolean cubeShattered;
   private final List<AttackAura.CubeFragment> cubeFragments = new ArrayList<>();
   private final Random cubeRandom = new Random();
   private Matrix4f cubeMatrix;

   public static AttackAura get() {
      return Instance.get(AttackAura.class);
   }

   public float[] getRanges() {
      return new float[]{this.attackRange.getValue(), this.preRange.getValue()};
   }

   @EventHandler
   public void onEvent(EventUpdate e) {
      LivingEntity prevTarget = target;
      if (target == null || !this.isValidTarget(target)) {
         this.updateTarget();
      }

      if (stoptick != 0) {
         stoptick--;
      }

      if (!this.checkToAttack() && target != null) {
         this.attackEntity();
      }
   }

   private boolean checkToAttack() {
      boolean baseCheck = mc.player.isUsingItem() && this.noattackto.getValue("Eating");
      boolean screenCheck = this.noattackto.getValue("Container Open") && mc.currentScreen != null && !(mc.currentScreen instanceof Menu);
      return baseCheck || screenCheck;
   }

   public void attackEntity() {
      if (!(AuraUtil.getStrictDistance(target) >= this.attackRange.getValue().floatValue())) {
         float[] ranges = this.getRanges();
         ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};
         if (target != null) {
            UAttack.antiMissesHittingUpdate(target, false, true, false);
            boolean canAttack = UAttack.shouldAttack(target, !this.typeRotation.is("HvH"), true, true, 0L, ranges);
            if (canAttack) {
               Runnable[] shieldBreak = UAttack.hitShieldBreakTaskForUse(target, true);
               Runnable[] shieldPressBypass = UAttack.resetShieldSilentTaskForUse(true);
               Runnable[] skipSilentSprint = UAttack.skipSilentSprintingTaskForUse(this.typeSprint.is("Packet") || this.typeSprint.is("Silent"));
               Runnable preHitSendCodeSingleTick = () -> {
                  skipSilentSprint[0].run();
                  shieldPressBypass[0].run();
                  shieldBreak[0].run();
               };
               Runnable postHitSendCodeSingleTick = () -> {
                  shieldBreak[1].run();
                  shieldPressBypass[1].run();
                  skipSilentSprint[1].run();
               };
               UAttack.useEntity(target, preHitSendCodeSingleTick, postHitSendCodeSingleTick, Hand.MAIN_HAND, false);
               this.justAttacked = true;
               this.attackFlickAt = System.currentTimeMillis() + 250L;
               this.count = (this.count + 1) % 2;
               this.hitCount++;
               if (this.hitCount >= this.pitchFlickThreshold) {
                  this.hitCount = 0;
                  this.pitchFlickThreshold = ThreadLocalRandom.current().nextInt(15, 19);
                  this.pitchFlickActive = true;
                  this.pitchFlickEndTime = System.currentTimeMillis() + ThreadLocalRandom.current().nextInt(50, 70);
               }
            }
         }
      }
   }

   @EventHandler
   private void setCorrection(EventMoveInput eventMoveInput) {
      if (target != null
         && mc.player != null
         && mc.world != null
         && UAttack.resetSprintTick(target, this.getRanges())
         && target != null
         && !AttackUtil.hasMovementRestrictions()
         && this.typeSprint.is("Legit")) {
         eventMoveInput.setForward(0.0F);
         eventMoveInput.setStrafe(0.0F);
      }

      if (target != null && mc.player != null && mc.world != null && this.typeMove.is("Free")) {
         MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), FreeLookUtil.viewYaw());
      }

      if (target != null && mc.player != null && mc.world != null && this.typeMove.is("Focused") && !mc.player.isSubmergedInWater()) {
         Vec3d vec = target.getEntityPos().subtract(mc.player.getEyePos()).normalize();
         float yaw = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
         MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);
      }
   }

   @EventHandler
   public void onRotate(EventTick e) {
      if (target != null && mc.player != null && mc.world != null) {
         float[] ranges = this.getRanges();
         ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};
         boolean canAttack = UAttack.shouldAttack(target, false, true, true, -350L, ranges);

         for (RotationType type : RotationType.values()) {
            if (this.typeRotation.is(type.getName())) {
               type.getRotation().onRotation(this, target, ranges, canAttack);
               break;
            }
         }
      }
   }

   @EventHandler
   private void onResetOnWorld(WorldLoadEvent event) {
      target = null;
      this.hitCount = 0;
      this.pitchFlickActive = false;
      this.resetCubeState();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      target = null;
      this.hitCount = 0;
      this.pitchFlickActive = false;
      this.resetCubeState();
   }

   private void updateTarget() {
      if (FakePlayer.fakePlayer != null && FakePlayer.fakePlayer.isAlive() && mc.player.distanceTo(FakePlayer.fakePlayer) <= this.auraDist()) {
         target = FakePlayer.fakePlayer;
      } else {
         LivingEntity bestTarget = null;
         double bestAngle = Double.MAX_VALUE;
         Vec3d eyePos = mc.player.getEyePos();
         Vec3d lookVec = mc.player.getRotationVec(1.0F).normalize();

         for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof LivingEntity living && this.isValidTarget(living)) {
               Vec3d targetPos = living.getEntityPos().add(0.0, living.getHeight() * 0.5, 0.0);
               Vec3d toTarget = targetPos.subtract(eyePos).normalize();
               double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toTarget), -1.0, 1.0));
               if (angle < bestAngle) {
                  bestAngle = angle;
                  bestTarget = living;
               }
            }
         }

         target = bestTarget;
      }
   }

   private float auraDist() {
      return this.attackRange.getValue() + this.preRange.getValue();
   }

   public double getTargetFov(LivingEntity entity) {
      Vec3d targetPos = entity.getEntityPos().add(0.0, entity.getHeight() * 0.5, 0.0);
      Vec3d vec = targetPos.subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
      float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90.0, 90.0);
      float yawDelta = MathHelper.wrapDegrees(yaw - Rotation.cameraYaw());
      float pitchDelta = pitch - Rotation.cameraPitch();
      return Math.hypot(yawDelta, pitchDelta);
   }

   private boolean isValidTarget(LivingEntity entity) {
      if (entity instanceof ClientPlayerEntity) {
         return false;
      } else if (FakeLag.isRenderGhost(entity)) {
         return false;
      } else if (mc.player.distanceTo(entity) > this.auraDist()) {
         return false;
      } else if (!this.others.getValue("Hit through blocks") && !mc.player.canSee(entity)) {
         return false;
      } else {
         if (entity instanceof PlayerEntity p) {
            if (AntiBot.getInstance().isBot(p)) {
               return false;
            }

            if (Client.get().friendManager().isFriend(p.getName().getString()) && !this.targets.getValue("Friends")) {
               return false;
            }
         }

         if (entity instanceof PlayerEntity && !this.targets.getValue("Players")) {
            return false;
         } else if (entity instanceof PlayerEntity && entity.getArmorVisibility() <= 0.0F && !this.targets.getValue("Unarmored Players")) {
            return false;
         } else if (entity instanceof PlayerEntity && ((PlayerEntity)entity).isCreative()) {
            return false;
         } else {
            return (
                     entity instanceof Monster
                        || entity instanceof SlimeEntity
                        || entity instanceof VillagerEntity
                        || entity instanceof AnimalEntity
                        || entity instanceof FishEntity
                        || entity instanceof SchoolingFishEntity
                        || entity instanceof CodEntity
                        || entity instanceof SalmonEntity
                        || entity instanceof TropicalFishEntity
                        || entity instanceof PufferfishEntity
                        || entity instanceof SquidEntity
                        || entity instanceof GlowSquidEntity
                        || entity instanceof DolphinEntity
                        || entity instanceof TurtleEntity
                        || entity instanceof AxolotlEntity
                  )
                  && !this.targets.getValue("Mobs")
               ? false
               : !entity.isInvulnerable() && entity.isAlive() && !(entity instanceof ArmorStandEntity);
         }
      }
   }

   @EventHandler
   public void onDisplay(VisualRotEvent e) {
   }

   @EventHandler
   public void onDisplay(EventDisplay e) {
      if (mc.player != null && mc.world != null && target != null) {
         if (!this.typeRotation.is("Snap") || !this.typeSnap.is("FOV") || !this.fovRender.getValue() || mc.player == null || mc.world == null) {
            return;
         }

         float targetScale = 2.0F;
         float currentScale = mc.getWindow().getScaleFactor();
         float scaleFix = targetScale / currentScale;
         int screenWidth = (int)(mc.getWindow().getScaledWidth() / scaleFix);
         int screenHeight = (int)(mc.getWindow().getScaledHeight() / scaleFix);
         float screenW = screenWidth;
         float screenH = screenHeight;
         float cx = screenW / 2.0F;
         float cy = screenH / 2.0F;
         float m00 = RenderUtil.Render3D.lastProjMat.m00();
         int hurtTicks = target.hurtTime;
         float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 10));
         int redColor = ColorUtil.getColor(255, 100, 100, 255);
         float pixelRadius = (float)(Math.tan(Math.toRadians(this.fov.getValue() - 15.0F)) * (screenW / 2.0F) * m00);
         float diameter = pixelRadius * 2.0F;
         float x = cx - pixelRadius;
         float y = cy - pixelRadius;
         boolean hasTarget = target != null;
         int baseAlpha = 255;
         int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.getColor(255), 255.0F), redColor, hurtPC);
         RenderUtil.Render2D.outline(x, y, diameter, diameter, 1.0F, ColorUtil.replAlpha(color, 0.1F), pixelRadius);
      }
   }

   @EventHandler
   public void onCubeTick(EventTick event) {
      if (this.typeTargetESP.is("Cube")) {
         this.updateCubeFragments();
         LivingEntity trackedTarget = this.cubeTrackedTarget;
         if (trackedTarget != null) {
            boolean dead = trackedTarget.isRemoved() || trackedTarget.getHealth() <= 0.0F || trackedTarget.isDead();
            if (dead) {
               if (!this.cubeShattered && this.cubeLastCenter != null) {
                  this.shatterCube();
               }

               this.cubeShattered = true;
               this.cubeTrackedTarget = null;
               this.cubePrevHurtTime = 0;
            } else {
               int hurt = trackedTarget.hurtTime;
               if (hurt > this.cubePrevHurtTime) {
                  int quartersY = 1 + this.cubeRandom.nextInt(3);
                  int quartersX = this.cubeRandom.nextInt(2);
                  float directionY = this.cubeRandom.nextBoolean() ? 1.0F : -1.0F;
                  float directionX = this.cubeRandom.nextBoolean() ? 1.0F : -1.0F;
                  this.cubeTargetY += directionY * 90.0F * quartersY;
                  this.cubeTargetX += directionX * 90.0F * quartersX;
                  this.cubeHitFlash = 1.0F;
               }

               this.cubePrevHurtTime = hurt;
            }
         }
      }
   }

   public void resetCubeState() {
      this.cubeRotationY = 0.0F;
      this.cubeRotationX = 0.0F;
      this.cubeTargetY = 0.0F;
      this.cubeTargetX = 0.0F;
      this.cubeHitFlash = 0.0F;
      this.cubePrevHurtTime = 0;
      this.cubeLastUpdate = System.currentTimeMillis();
      this.cubeTrackedTarget = null;
      this.cubeLastCenter = null;
      this.cubeLastHalf = 0.6F;
      this.cubeLastFeetY = 0.0;
      this.cubeShattered = false;
      this.cubeFragments.clear();
      this.cubeMatrix = null;
   }

   private float[][] buildCubeArms(float half) {
      float armLength = half * 0.46F;
      float inner = half - armLength;
      float[][] arms = new float[24][];
      int index = 0;

      for (int sideX = -1; sideX <= 1; sideX += 2) {
         for (int sideY = -1; sideY <= 1; sideY += 2) {
            for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
               float cornerX = sideX * half;
               float cornerY = sideY * half;
               float cornerZ = sideZ * half;
               arms[index++] = new float[]{cornerX, cornerY, cornerZ, sideX * inner, cornerY, cornerZ};
               arms[index++] = new float[]{cornerX, cornerY, cornerZ, cornerX, sideY * inner, cornerZ};
               arms[index++] = new float[]{cornerX, cornerY, cornerZ, cornerX, cornerY, sideZ * inner};
            }
         }
      }

      return arms;
   }

   public void renderTargetCube(EventRender3D event, LivingEntity renderTarget, float alphaProgress, Immediate immediate) {
      Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
      Vec3d feetPos = renderTarget.getLerpedPos(event.getTickDelta());
      float entityHeight = renderTarget.getHeight();
      float entityWidth = renderTarget.getWidth();
      if (renderTarget.isAlive()) {
         if (this.cubeTrackedTarget != renderTarget) {
            this.cubePrevHurtTime = renderTarget.hurtTime;
         }

         this.cubeTrackedTarget = renderTarget;
         this.cubeShattered = false;
      }

      float appear = (float)Easings.SINE_IN_OUT.ease(MathHelper.clamp(alphaProgress, 0.0F, 1.0F));
      if (!(appear <= 0.001F)) {
         float half = (entityWidth * 0.5F + 0.08F) * this.cubeSize.getValue() * (0.55F + 0.45F * appear);
         Vec3d center = feetPos.add(0.0, entityHeight * 0.5, 0.0);
         this.cubeLastCenter = center;
         this.cubeLastHalf = half;
         this.cubeLastFeetY = feetPos.y;
         long now = System.currentTimeMillis();
         float deltaTime = MathHelper.clamp((float)(now - this.cubeLastUpdate) / 1000.0F, 0.0F, 0.1F);
         this.cubeLastUpdate = now;
         float ease = 1.0F - (float)Math.exp(-(6.0F + this.cubeRotateSpeed.getValue() * 3.0F) * deltaTime);
         this.cubeRotationY = this.cubeRotationY + (this.cubeTargetY - this.cubeRotationY) * ease;
         this.cubeRotationX = this.cubeRotationX + (this.cubeTargetX - this.cubeRotationX) * ease;
         if (Math.abs(this.cubeTargetY - this.cubeRotationY) < 0.05F) {
            this.cubeRotationY = this.cubeTargetY;
         }

         if (Math.abs(this.cubeTargetX - this.cubeRotationX) < 0.05F) {
            this.cubeRotationX = this.cubeTargetX;
         }

         this.cubeHitFlash = Math.max(0.0F, this.cubeHitFlash - deltaTime * 2.2F);
         int baseColor = this.getCubeEspColor();
         int color = baseColor;
         if (this.cubeColorOnHit.getValue() && this.cubeHitFlash > 0.0F) {
            color = this.blendCubeColor(baseColor, ColorUtil.getColor(255, 25, 25, 255), this.cubeHitFlash);
         }

         color = this.multiplyCubeAlpha(this.replaceCubeAlpha(color, 190), appear);
         Quaternionf rotation = new Quaternionf().rotateY((float)Math.toRadians(this.cubeRotationY)).rotateX((float)Math.toRadians(this.cubeRotationX));
         float coreHalf = this.getCubeDistanceScale(cameraPos, center.x, center.y, center.z) * this.cubeThickness.getValue() * 0.5F;
         VertexConsumer consumer = immediate.getBuffer(CUBE_LAYER);
         double relativeX = center.x - cameraPos.x;
         double relativeY = center.y - cameraPos.y;
         double relativeZ = center.z - cameraPos.z;
         this.cubeMatrix = event.getMatrixStack().peek().getPositionMatrix();

         for (float[] arm : this.buildCubeArms(half)) {
            this.drawCubeEdgeBar(consumer, rotation, relativeX, relativeY, relativeZ, arm, coreHalf, color);
         }

         for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideY = -1; sideY <= 1; sideY += 2) {
               for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                  this.drawCornerCube(consumer, rotation, relativeX, relativeY, relativeZ, sideX * half, sideY * half, sideZ * half, coreHalf, color);
               }
            }
         }

         immediate.draw(CUBE_LAYER);
         if (this.cubeGlow.getValue()) {
            this.renderCubeGlow(event, rotation, relativeX, relativeY, relativeZ, half, coreHalf, baseColor, appear, immediate);
         }
      }
   }

   private void renderCubeGlow(
      EventRender3D event,
      Quaternionf rotation,
      double relativeX,
      double relativeY,
      double relativeZ,
      float half,
      float coreHalf,
      int baseColor,
      float appear,
      Immediate immediate
   ) {
      RenderLayer glowLayer = RotationProcess.ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png"));
      VertexConsumer glowConsumer = immediate.getBuffer(glowLayer);
      MatrixStack matrices = event.getMatrixStack();
      Quaternionf cameraRotation = mc.gameRenderer.getCamera().getRotation();
      int glowColor = this.multiplyCubeAlpha(this.replaceCubeAlpha(baseColor, 55), 0.45F * appear);
      float glowSize = coreHalf * 5.0F;

      for (float[] arm : this.buildCubeArms(half)) {
         for (int index = 0; index <= 2; index++) {
            float progress = index * 0.5F;
            float localX = arm[0] + (arm[3] - arm[0]) * progress;
            float localY = arm[1] + (arm[4] - arm[1]) * progress;
            float localZ = arm[2] + (arm[5] - arm[2]) * progress;
            Vector3f point = rotation.transform(new Vector3f(localX, localY, localZ));
            this.drawCubeGlowSprite(glowConsumer, matrices, cameraRotation, relativeX + point.x, relativeY + point.y, relativeZ + point.z, glowSize, glowColor);
         }
      }

      for (int sideX = -1; sideX <= 1; sideX += 2) {
         for (int sideY = -1; sideY <= 1; sideY += 2) {
            for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
               Vector3f point = rotation.transform(new Vector3f(sideX * half, sideY * half, sideZ * half));
               this.drawCubeGlowSprite(
                  glowConsumer, matrices, cameraRotation, relativeX + point.x, relativeY + point.y, relativeZ + point.z, glowSize * 1.2F, glowColor
               );
            }
         }
      }

      immediate.draw(glowLayer);
   }

   private void drawCubeGlowSprite(VertexConsumer consumer, MatrixStack matrices, Quaternionf cameraRotation, double x, double y, double z, float size, int color) {
      if ((color >> 24 & 0xFF) > 0) {
         matrices.push();
         matrices.translate(x, y, z);
         matrices.multiply(cameraRotation);
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         this.cubeGlowVertex(consumer, matrix, -size, -size, 0.0F, 0.0F, 1.0F, color);
         this.cubeGlowVertex(consumer, matrix, size, -size, 0.0F, 1.0F, 1.0F, color);
         this.cubeGlowVertex(consumer, matrix, size, size, 0.0F, 1.0F, 0.0F, color);
         this.cubeGlowVertex(consumer, matrix, -size, size, 0.0F, 0.0F, 0.0F, color);
         matrices.pop();
      }
   }

   private void cubeGlowVertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z, float u, float v, int color) {
      consumer.vertex(matrix, x, y, z)
         .color(color)
         .texture(u, v)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
   }

   private void drawCornerCube(
      VertexConsumer consumer,
      Quaternionf rotation,
      double relativeX,
      double relativeY,
      double relativeZ,
      float centerX,
      float centerY,
      float centerZ,
      float thickness,
      int color
   ) {
      if ((color >> 24 & 0xFF) > 0) {
         Vector3f n000 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX - thickness, centerY - thickness, centerZ - thickness)
         );
         Vector3f n100 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX + thickness, centerY - thickness, centerZ - thickness)
         );
         Vector3f n110 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX + thickness, centerY + thickness, centerZ - thickness)
         );
         Vector3f n010 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX - thickness, centerY + thickness, centerZ - thickness)
         );
         Vector3f n001 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX - thickness, centerY - thickness, centerZ + thickness)
         );
         Vector3f n101 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX + thickness, centerY - thickness, centerZ + thickness)
         );
         Vector3f n111 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX + thickness, centerY + thickness, centerZ + thickness)
         );
         Vector3f n011 = this.cubeLocalToRelative(
            rotation, relativeX, relativeY, relativeZ, new Vector3f(centerX - thickness, centerY + thickness, centerZ + thickness)
         );
         this.faceCubeQuad(consumer, this.cubeMatrix, n000, n100, n110, n010, color);
         this.faceCubeQuad(consumer, this.cubeMatrix, n001, n011, n111, n101, color);
         this.faceCubeQuad(consumer, this.cubeMatrix, n000, n001, n101, n100, color);
         this.faceCubeQuad(consumer, this.cubeMatrix, n010, n110, n111, n011, color);
         this.faceCubeQuad(consumer, this.cubeMatrix, n000, n010, n011, n001, color);
         this.faceCubeQuad(consumer, this.cubeMatrix, n100, n101, n111, n110, color);
      }
   }

   private void drawCubeEdgeBar(
      VertexConsumer consumer, Quaternionf rotation, double relativeX, double relativeY, double relativeZ, float[] arm, float thickness, int color
   ) {
      if ((color >> 24 & 0xFF) > 0) {
         Vector3f start = new Vector3f(arm[0], arm[1], arm[2]);
         Vector3f end = new Vector3f(arm[3], arm[4], arm[5]);
         Vector3f direction = new Vector3f(end).sub(start);
         Vector3f firstNormal;
         Vector3f secondNormal;
         if (Math.abs(direction.x) > 1.0E-5F) {
            firstNormal = new Vector3f(0.0F, thickness, 0.0F);
            secondNormal = new Vector3f(0.0F, 0.0F, thickness);
         } else if (Math.abs(direction.y) > 1.0E-5F) {
            firstNormal = new Vector3f(thickness, 0.0F, 0.0F);
            secondNormal = new Vector3f(0.0F, 0.0F, thickness);
         } else {
            firstNormal = new Vector3f(thickness, 0.0F, 0.0F);
            secondNormal = new Vector3f(0.0F, thickness, 0.0F);
         }

         Vector3f start00 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(start).sub(firstNormal).sub(secondNormal));
         Vector3f start10 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(start).add(firstNormal).sub(secondNormal));
         Vector3f start11 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(start).add(firstNormal).add(secondNormal));
         Vector3f start01 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(start).sub(firstNormal).add(secondNormal));
         Vector3f end00 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(end).sub(firstNormal).sub(secondNormal));
         Vector3f end10 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(end).add(firstNormal).sub(secondNormal));
         Vector3f end11 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(end).add(firstNormal).add(secondNormal));
         Vector3f end01 = this.cubeLocalToRelative(rotation, relativeX, relativeY, relativeZ, new Vector3f(end).sub(firstNormal).add(secondNormal));
         this.emitCubeBox(consumer, start00, start10, start11, start01, end00, end10, end11, end01, color);
      }
   }

   private Vector3f cubeLocalToRelative(Quaternionf rotation, double relativeX, double relativeY, double relativeZ, Vector3f local) {
      rotation.transform(local);
      local.add((float)relativeX, (float)relativeY, (float)relativeZ);
      return local;
   }

   private void emitCubeBox(
      VertexConsumer consumer,
      Vector3f start00,
      Vector3f start10,
      Vector3f start11,
      Vector3f start01,
      Vector3f end00,
      Vector3f end10,
      Vector3f end11,
      Vector3f end01,
      int color
   ) {
      this.faceCubeQuad(consumer, this.cubeMatrix, start00, end00, end10, start10, color);
      this.faceCubeQuad(consumer, this.cubeMatrix, start10, end10, end11, start11, color);
      this.faceCubeQuad(consumer, this.cubeMatrix, start11, end11, end01, start01, color);
      this.faceCubeQuad(consumer, this.cubeMatrix, start01, end01, end00, start00, color);
   }

   private void faceCubeQuad(VertexConsumer consumer, Matrix4f matrix, Vector3f first, Vector3f second, Vector3f third, Vector3f fourth, int color) {
      consumer.vertex(matrix, first.x, first.y, first.z).color(color);
      consumer.vertex(matrix, second.x, second.y, second.z).color(color);
      consumer.vertex(matrix, third.x, third.y, third.z).color(color);
      consumer.vertex(matrix, fourth.x, fourth.y, fourth.z).color(color);
   }

   private void shatterCube() {
      float half = this.cubeLastHalf;
      Vec3d center = this.cubeLastCenter;
      Quaternionf rotation = new Quaternionf().rotateY((float)Math.toRadians(this.cubeRotationY)).rotateX((float)Math.toRadians(this.cubeRotationX));
      double groundY = this.cubeLastFeetY + 0.05;

      for (float[] arm : this.buildCubeArms(half)) {
         Vector3f start = rotation.transform(new Vector3f(arm[0], arm[1], arm[2]));
         Vector3f end = rotation.transform(new Vector3f(arm[3], arm[4], arm[5]));
         Vec3d worldStart = center.add(start.x, start.y, start.z);
         Vec3d worldEnd = center.add(end.x, end.y, end.z);
         Vec3d fragmentCenter = worldStart.add(worldEnd).multiply(0.5);
         Vector3f offset = new Vector3f(
            (float)(worldEnd.x - fragmentCenter.x),
            (float)(worldEnd.y - fragmentCenter.y),
            (float)(worldEnd.z - fragmentCenter.z)
         );
         Vec3d outward = fragmentCenter.subtract(center);
         if (outward.lengthSquared() < 1.0E-6) {
            outward = new Vec3d(this.cubeRandom.nextDouble() - 0.5, 0.0, this.cubeRandom.nextDouble() - 0.5);
         }

         outward = outward.normalize();
         double speed = 0.12 + this.cubeRandom.nextDouble() * 0.14;
         Vec3d velocity = outward.multiply(speed)
            .add((this.cubeRandom.nextDouble() - 0.5) * 0.06, 0.08 + this.cubeRandom.nextDouble() * 0.16, (this.cubeRandom.nextDouble() - 0.5) * 0.06);
         Vector3f axis = new Vector3f(this.cubeRandom.nextFloat() - 0.5F, this.cubeRandom.nextFloat() - 0.5F, this.cubeRandom.nextFloat() - 0.5F);
         if (axis.lengthSquared() < 1.0E-6F) {
            axis.set(0.0F, 1.0F, 0.0F);
         }

         axis.normalize();
         float angularSpeed = 0.12F + this.cubeRandom.nextFloat() * 0.28F;
         int maxAge = 50 + this.cubeRandom.nextInt(30);
         this.cubeFragments.add(new AttackAura.CubeFragment(fragmentCenter, offset, velocity, axis, angularSpeed, groundY, maxAge));
      }
   }

   private void updateCubeFragments() {
      Iterator<AttackAura.CubeFragment> iterator = this.cubeFragments.iterator();

      while (iterator.hasNext()) {
         AttackAura.CubeFragment fragment = iterator.next();
         fragment.previousCenter = fragment.center;
         fragment.previousOffset = new Vector3f(fragment.offset);
         fragment.center = fragment.center.add(fragment.velocity);
         fragment.velocity = new Vec3d(fragment.velocity.x * 0.98, fragment.velocity.y - 0.028, fragment.velocity.z * 0.98);
         if (fragment.center.y <= fragment.groundY && fragment.velocity.y < 0.0) {
            fragment.center = new Vec3d(fragment.center.x, fragment.groundY, fragment.center.z);
            fragment.velocity = new Vec3d(fragment.velocity.x * 0.55, -fragment.velocity.y * 0.38, fragment.velocity.z * 0.55);
            fragment.angularSpeed *= 0.6F;
         }

         Quaternionf spin = new Quaternionf().fromAxisAngleRad(fragment.axis.x, fragment.axis.y, fragment.axis.z, fragment.angularSpeed);
         fragment.offset = spin.transform(new Vector3f(fragment.offset));
         fragment.age++;
         if (fragment.age >= fragment.maxAge) {
            iterator.remove();
         }
      }
   }

   public void renderTargetCubeFragments(EventRender3D event, Immediate immediate) {
      if (!this.cubeFragments.isEmpty()) {
         Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
         int baseColor = this.getCubeEspColor();
         VertexConsumer consumer = immediate.getBuffer(CUBE_LAYER);
         this.cubeMatrix = event.getMatrixStack().peek().getPositionMatrix();
         float delta = event.getTickDelta();

         for (AttackAura.CubeFragment fragment : this.cubeFragments) {
            float life = 1.0F - (float)fragment.age / Math.max(1, fragment.maxAge);
            float fade = life > 0.3F ? 1.0F : Math.max(0.0F, life / 0.3F);
            if (!(fade <= 0.0F)) {
               Vec3d center = new Vec3d(
                  MathHelper.lerp(delta, fragment.previousCenter.x, fragment.center.x),
                  MathHelper.lerp(delta, fragment.previousCenter.y, fragment.center.y),
                  MathHelper.lerp(delta, fragment.previousCenter.z, fragment.center.z)
               );
               Vector3f offset = new Vector3f(fragment.previousOffset).lerp(fragment.offset, delta);
               double relativeX = center.x - cameraPos.x;
               double relativeY = center.y - cameraPos.y;
               double relativeZ = center.z - cameraPos.z;
               float coreHalf = this.getCubeDistanceScale(cameraPos, center.x, center.y, center.z)
                  * this.cubeThickness.getValue()
                  * 0.5F;
               int color = this.multiplyCubeAlpha(this.replaceCubeAlpha(baseColor, 255), fade);
               this.drawCubeFragmentBar(
                  consumer,
                  (float)(relativeX - offset.x),
                  (float)(relativeY - offset.y),
                  (float)(relativeZ - offset.z),
                  (float)(relativeX + offset.x),
                  (float)(relativeY + offset.y),
                  (float)(relativeZ + offset.z),
                  coreHalf,
                  color
               );
            }
         }

         immediate.draw(CUBE_LAYER);
      }
   }

   private void drawCubeFragmentBar(
      VertexConsumer consumer, float startX, float startY, float startZ, float endX, float endY, float endZ, float thickness, int color
   ) {
      if ((color >> 24 & 0xFF) > 0) {
         Vector3f start = new Vector3f(startX, startY, startZ);
         Vector3f end = new Vector3f(endX, endY, endZ);
         Vector3f direction = new Vector3f(end).sub(start);
         if (!(direction.lengthSquared() < 1.0E-10F)) {
            direction.normalize();
            Vector3f reference = Math.abs(direction.y) < 0.99F ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(1.0F, 0.0F, 0.0F);
            Vector3f firstNormal = new Vector3f();
            direction.cross(reference, firstNormal).normalize().mul(thickness);
            Vector3f secondNormal = new Vector3f();
            direction.cross(firstNormal, secondNormal).normalize().mul(thickness);
            Vector3f start00 = new Vector3f(start).sub(firstNormal).sub(secondNormal);
            Vector3f start10 = new Vector3f(start).add(firstNormal).sub(secondNormal);
            Vector3f start11 = new Vector3f(start).add(firstNormal).add(secondNormal);
            Vector3f start01 = new Vector3f(start).sub(firstNormal).add(secondNormal);
            Vector3f end00 = new Vector3f(end).sub(firstNormal).sub(secondNormal);
            Vector3f end10 = new Vector3f(end).add(firstNormal).sub(secondNormal);
            Vector3f end11 = new Vector3f(end).add(firstNormal).add(secondNormal);
            Vector3f end01 = new Vector3f(end).sub(firstNormal).add(secondNormal);
            this.emitCubeBox(consumer, start00, start10, start11, start01, end00, end10, end11, end01, color);
         }
      }
   }

   private float getCubeDistanceScale(Vec3d cameraPos, double worldX, double worldY, double worldZ) {
      double deltaX = worldX - cameraPos.x;
      double deltaY = worldY - cameraPos.y;
      double deltaZ = worldZ - cameraPos.z;
      double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
      return (float)Math.max(0.1, distance * 0.007);
   }

   private int getCubeEspColor() {
      int color = ColorUtil.getClientColor1(1);
      if ((color >> 24 & 0xFF) == 0) {
         color |= -16777216;
      }

      return color;
   }

   private int multiplyCubeAlpha(int color, float multiplier) {
      int alpha = MathHelper.clamp((int)((color >> 24 & 0xFF) * multiplier), 0, 255);
      return alpha << 24 | color & 16777215;
   }

   private int replaceCubeAlpha(int color, int alpha) {
      return MathHelper.clamp(alpha, 0, 255) << 24 | color & 16777215;
   }

   private int blendCubeColor(int first, int second, float factor) {
      float clampedFactor = MathHelper.clamp(factor, 0.0F, 1.0F);
      int firstRed = first >> 16 & 0xFF;
      int firstGreen = first >> 8 & 0xFF;
      int firstBlue = first & 0xFF;
      int firstAlpha = first >> 24 & 0xFF;
      int secondRed = second >> 16 & 0xFF;
      int secondGreen = second >> 8 & 0xFF;
      int secondBlue = second & 0xFF;
      int secondAlpha = second >> 24 & 0xFF;
      int red = (int)(firstRed + (secondRed - firstRed) * clampedFactor);
      int green = (int)(firstGreen + (secondGreen - firstGreen) * clampedFactor);
      int blue = (int)(firstBlue + (secondBlue - firstBlue) * clampedFactor);
      int alpha = (int)(firstAlpha + (secondAlpha - firstAlpha) * clampedFactor);
      return alpha << 24 | red << 16 | green << 8 | blue;
   }

   @Environment(EnvType.CLIENT)
   private static class CubeFragment {
      private Vec3d previousCenter;
      private Vec3d center;
      private Vector3f previousOffset;
      private Vector3f offset;
      private Vec3d velocity;
      private final Vector3f axis;
      private float angularSpeed;
      private final double groundY;
      private final int maxAge;
      private int age;

      private CubeFragment(Vec3d center, Vector3f offset, Vec3d velocity, Vector3f axis, float angularSpeed, double groundY, int maxAge) {
         this.previousCenter = center;
         this.center = center;
         this.previousOffset = new Vector3f(offset);
         this.offset = offset;
         this.velocity = velocity;
         this.axis = axis;
         this.angularSpeed = angularSpeed;
         this.groundY = groundY;
         this.maxAge = maxAge;
      }
   }
}
