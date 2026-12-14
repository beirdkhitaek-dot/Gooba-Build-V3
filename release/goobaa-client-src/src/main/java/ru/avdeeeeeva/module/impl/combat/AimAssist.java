package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.EntityHitResult;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Aim Assist",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP,
   desc = "Smoothly tracks players and mobs with your crosshair"
)
@Environment(EnvType.CLIENT)
public class AimAssist extends Module {
   public final MultiBooleanSetting targets = new MultiBooleanSetting(
      this, "Targets", new BooleanSetting("Players", true), new BooleanSetting("Hostile Mobs", true), new BooleanSetting("Passive Mobs", false)
   );
   public final ModeSetting aimPoint = new ModeSetting(this, "Aim Point", "Head Hitbox", "Head Hitbox", "Closest Point", "Head", "Chest");
   public final SliderSetting speed = new SliderSetting(this, "Speed", 6.0F, 1.0F, 10.0F, 0.1F);
   public final SliderSetting range = new SliderSetting(this, "Range", 8.0F, 1.0F, 16.0F, 0.5F);
   public final SliderSetting fov = new SliderSetting(this, "FOV", 180.0F, 10.0F, 360.0F, 5.0F);
   public final BooleanSetting vertical = new BooleanSetting(this, "Vertical", true);
   public final BooleanSetting throughWalls = new BooleanSetting(this, "Through Walls", false);
   public final BooleanSetting humanize = new BooleanSetting(this, "Humanize", true);
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Delay", 200.0F, 0.0F, 1000.0F, 10.0F);
   public final SliderSetting switchSmoothness = new SliderSetting(this, "Switch Smoothness", 0.6F, 0.0F, 2.0F, 0.05F);
   private LivingEntity target;
   private LivingEntity lastEngaged;
   private long lostAt;
   private long engageAt;
   private boolean switching;
   private double velYaw;
   private double velPitch;
   private boolean lockedIn;
   private long lastFrame;
   private double carryYaw;
   private double carryPitch;
   private float noiseClock;
   private LivingEntity trackedTarget;
   private double ffYaw;
   private double ffPitch;
   private float lastRefYaw;
   private float lastRefPitch;

   public static AimAssist get() {
      return Instance.get(AimAssist.class);
   }

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   private void reset() {
      this.target = null;
      this.lastFrame = 0L;
      this.carryYaw = 0.0;
      this.carryPitch = 0.0;
      this.trackedTarget = null;
      this.ffYaw = this.ffPitch = 0.0;
      this.lastEngaged = null;
      this.lostAt = 0L;
      this.engageAt = 0L;
      this.switching = false;
      this.velYaw = this.velPitch = 0.0;
      this.lockedIn = false;
   }

   private void onTargetChanged(LivingEntity next, long now) {
      boolean hadRecent = this.lastEngaged != null || this.lostAt != 0L && now - this.lostAt < 1500000000L;
      this.lockedIn = false;
      if (next == null) {
         if (this.lastEngaged != null) {
            this.lostAt = now;
         }

         this.lastEngaged = null;
         this.switching = false;
      } else {
         if (next != this.lastEngaged) {
            double delayMs = this.switchDelay.getValue().floatValue() * (hadRecent ? 1.0 : 0.5);
            if (this.humanize.getValue()) {
               delayMs *= 0.75 + Math.random() * 0.5;
            }

            this.engageAt = now + (long)(delayMs * 1000000.0);
            this.switching = true;
         }

         this.lastEngaged = next;
         this.lostAt = 0L;
      }
   }

   private double switchRamp(long now) {
      if (!this.switching) {
         return 1.0;
      } else {
         double length = this.switchSmoothness.getValue().floatValue();
         if (length <= 0.0) {
            this.switching = false;
            return 1.0;
         } else {
            double t = MathHelper.clamp((now - this.engageAt) / 1.0E9 / length, 0.0, 1.0);
            if (t >= 1.0) {
               this.switching = false;
            }

            return t * t * (3.0 - 2.0 * t);
         }
      }
   }

   private static float[] angles(Vec3d from, Vec3d to) {
      double dx = to.x - from.x;
      double dy = to.y - from.y;
      double dz = to.z - from.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      return new float[]{(float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0), (float)(-Math.toDegrees(Math.atan2(dy, horizontal)))};
   }

   private Vec3d referencePoint(LivingEntity e, float tickDelta) {
      Vec3d pos = e.getLerpedPos(tickDelta);
      String var6 = this.aimPoint.getValue();

      double y = switch (var6) {
         case "Chest" -> e.getHeight() * 0.6;
         case "Closest Point" -> e.getHeight() * 0.5;
         default -> e.getStandingEyeHeight();
      };
      return new Vec3d(pos.x, pos.y + y, pos.z);
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      KillAura aura = Instance.get(KillAura.class);
      if (aura == null || !aura.isEnabled() || !aura.hasTarget()) {
         this.aim(event, null);
      }
   }

   public void release() {
      if (this.target != null) {
         this.onTargetChanged(null, System.nanoTime());
         this.target = null;
      }
   }

   public void aim(EventRender3D event, LivingEntity forced) {
      this.aim(event, forced, false, 0.0);
   }

   public void aim(EventRender3D event, LivingEntity forced, boolean snap, double speedOverride) {
      double spd = speedOverride > 0.0 ? speedOverride : this.speed.getValue().floatValue();
      boolean newForced = forced != null && forced != this.target;
      long now = System.nanoTime();
      double dt = this.lastFrame == 0L ? 0.0 : Math.min(0.1, (now - this.lastFrame) / 1.0E9);
      this.lastFrame = now;
      if (mc.player == null || mc.world == null || mc.currentScreen != null || !mc.player.isAlive()) {
         this.target = null;
      } else if (!(dt <= 0.0)) {
         float tickDelta = event.getTickDelta();
         Vec3d eye = mc.player.getCameraPosVec(tickDelta);
         float yaw = mc.player.getYaw();
         float pitch = mc.player.getPitch();
         if (forced != null) {
            if (forced != this.target) {
               this.onTargetChanged(forced, now);
            }

            this.target = forced;
            if (snap && newForced) {
               this.switching = false;
               this.lockedIn = true;
               this.trackedTarget = null;
               this.velYaw = this.velPitch = 0.0;
               float[] want = angles(eye, this.aimPos(forced, eye, yaw, pitch, tickDelta));
               double sens = (Double)mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
               double unit = sens * sens * sens * 8.0 * 0.15;
               long stepsYaw = Math.round(MathHelper.wrapDegrees(want[0] - yaw) / unit);
               long stepsPitch = this.vertical.getValue() ? Math.round((MathHelper.clamp(want[1], -90.0F, 90.0F) - pitch) / unit) : 0L;
               this.carryYaw = this.carryPitch = 0.0;
               mc.player.changeLookDirection(stepsYaw * unit / 0.15, stepsPitch * unit / 0.15);
               return;
            }
         } else if (this.target == null || !this.isValid(this.target, eye, yaw, pitch, true)) {
            LivingEntity next = this.findTarget(eye, yaw, pitch);
            if (next != this.target) {
               this.onTargetChanged(next, now);
            }

            this.target = next;
         }

         if (this.target == null) {
            this.carryYaw = this.carryPitch = 0.0;
            this.trackedTarget = null;
            this.ffYaw = this.ffPitch = 0.0;
            this.velYaw = this.velPitch = 0.0;
         } else if (this.switching && now < this.engageAt) {
            this.carryYaw = this.carryPitch = 0.0;
            this.trackedTarget = null;
            this.ffYaw = this.ffPitch = 0.0;
            this.velYaw = this.velPitch = 0.0;
         } else {
            double ramp = this.switchRamp(now);
            Vec3d aim = this.aimPos(this.target, eye, yaw, pitch, tickDelta);
            float[] want = angles(eye, aim);
            double deltaYaw = MathHelper.wrapDegrees(want[0] - yaw);
            double deltaPitch = this.vertical.getValue() ? MathHelper.clamp(want[1], -90.0F, 90.0F) - pitch : 0.0;
            float[] ref = angles(eye, this.referencePoint(this.target, tickDelta));
            if (this.target != this.trackedTarget) {
               this.trackedTarget = this.target;
               this.ffYaw = this.ffPitch = 0.0;
            } else {
               double rawYaw = MathHelper.wrapDegrees(ref[0] - this.lastRefYaw) / dt;
               double rawPitch = (ref[1] - this.lastRefPitch) / dt;
               if (Math.abs(rawYaw) > 900.0 || Math.abs(rawPitch) > 900.0) {
                  rawPitch = 0.0;
                  rawYaw = 0.0;
               }

               double smooth = 1.0 - Math.exp(-dt * 22.0);
               this.ffYaw = this.ffYaw + (rawYaw - this.ffYaw) * smooth;
               this.ffPitch = this.ffPitch + (rawPitch - this.ffPitch) * smooth;
            }

            this.lastRefYaw = ref[0];
            this.lastRefPitch = ref[1];
            if (!this.lockedIn && ramp >= 1.0) {
               boolean onTarget = mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == this.target;
               this.lockedIn = onTarget || Math.hypot(deltaYaw, deltaPitch) < 3.0;
            }

            double angularSpeed = Math.hypot(this.ffYaw, this.ffPitch);
            double noise = 1.0;
            if (this.humanize.getValue()) {
               this.noiseClock += (float)dt;
               noise = 1.0 + 0.06 * Math.sin(this.noiseClock * 5.3) + 0.03 * Math.sin(this.noiseClock * 11.7 + 1.1);
            }

            double stepYaw;
            double stepPitch;
            if (this.lockedIn) {
               double rate = spd * 2.6 * (1.0 + Math.min(2.5, angularSpeed / 45.0)) * noise;
               double factor = 1.0 - Math.exp(-rate * dt);
               double moveYaw = this.ffYaw * dt + deltaYaw * factor;
               double movePitch = (this.vertical.getValue() ? this.ffPitch * dt : 0.0) + deltaPitch * factor;
               this.velYaw = moveYaw / dt;
               this.velPitch = movePitch / dt;
               stepYaw = moveYaw + this.carryYaw;
               stepPitch = movePitch + this.carryPitch;
            } else {
               double rate = spd * 1.8 * (1.0 + Math.min(1.0, angularSpeed / 60.0)) * noise;
               rate *= 0.12 + 0.88 * ramp;
               double factor = 1.0 - Math.exp(-rate * dt);
               double moveYaw = this.ffYaw * ramp * dt + deltaYaw * factor;
               double movePitch = (this.vertical.getValue() ? this.ffPitch * ramp * dt : 0.0) + deltaPitch * factor;
               double maxSpeed = spd * 30.0;
               if (ramp < 1.0) {
                  maxSpeed = Math.min(maxSpeed, 60.0 + (maxSpeed - 60.0) * ramp * ramp);
               }

               double wantYaw = moveYaw / dt;
               double wantPitch = movePitch / dt;
               double wantLength = Math.hypot(wantYaw, wantPitch);
               if (wantLength > maxSpeed) {
                  wantYaw *= maxSpeed / wantLength;
                  wantPitch *= maxSpeed / wantLength;
               }

               double accel = 1.0 - Math.exp(-dt * (8.0 + spd));
               this.velYaw = this.velYaw + (wantYaw - this.velYaw) * accel;
               this.velPitch = this.velPitch + (wantPitch - this.velPitch) * accel;
               stepYaw = this.velYaw * dt + this.carryYaw;
               stepPitch = this.velPitch * dt + this.carryPitch;
            }

            double sens = (Double)mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
            double unit = sens * sens * sens * 8.0 * 0.15;
            long stepsYaw = Math.round(stepYaw / unit);
            long stepsPitch = Math.round(stepPitch / unit);
            this.carryYaw = stepYaw - stepsYaw * unit;
            this.carryPitch = stepPitch - stepsPitch * unit;
            if (stepsYaw != 0L || stepsPitch != 0L) {
               mc.player.changeLookDirection(stepsYaw * unit / 0.15, stepsPitch * unit / 0.15);
            }
         }
      }
   }

   private Vec3d aimPos(LivingEntity e, Vec3d eye, float yaw, float pitch, float tickDelta) {
      Vec3d pos = e.getLerpedPos(tickDelta);
      Box box = e.getBoundingBox().offset(pos.subtract(e.getEntityPos()));
      String var8 = this.aimPoint.getValue();

      return switch (var8) {
         case "Head" -> new Vec3d(pos.x, pos.y + e.getStandingEyeHeight() * 0.95, pos.z);
         case "Chest" -> new Vec3d(pos.x, pos.y + e.getHeight() * 0.6, pos.z);
         default -> {
            Box inner = box.contract(box.getLengthX() * 0.18, box.getLengthY() * 0.12, box.getLengthZ() * 0.18);
            if (this.aimPoint.is("Head Hitbox")) {
               double headTop = box.maxY - box.getLengthY() * 0.04;
               double headBottom = Math.max(box.minY, pos.y + e.getStandingEyeHeight() - box.getLengthY() * 0.2);
               inner = new Box(inner.minX, Math.min(headBottom, headTop), inner.minZ, inner.maxX, headTop, inner.maxZ);
            }

            Vec3d look = Vec3d.fromPolar(pitch, yaw);
            double dist = eye.distanceTo(inner.getCenter());
            Vec3d onRay = eye.add(look.multiply(dist));
            yield new Vec3d(
               MathHelper.clamp(onRay.x, inner.minX, inner.maxX),
               MathHelper.clamp(onRay.y, inner.minY, inner.maxY),
               MathHelper.clamp(onRay.z, inner.minZ, inner.maxZ)
            );
         }
      };
   }

   private LivingEntity findTarget(Vec3d eye, float yaw, float pitch) {
      LivingEntity best = null;
      double bestScore = Double.MAX_VALUE;

      for (Entity entity : mc.world.getEntities()) {
         if (entity instanceof LivingEntity living && this.isValid(living, eye, yaw, pitch, false)) {
            double score = this.angleTo(living, eye, yaw, pitch) + eye.distanceTo(living.getBoundingBox().getCenter()) * 2.0;
            if (score < bestScore) {
               bestScore = score;
               best = living;
            }
         }
      }

      return best;
   }

   private boolean isTargetType(LivingEntity e) {
      if (e == mc.player || !e.isAlive() || e instanceof ArmorStandEntity) {
         return false;
      } else if (!(e instanceof PlayerEntity player)) {
         return e instanceof Monster ? this.targets.getValue("Hostile Mobs") : this.targets.getValue("Passive Mobs");
      } else if (this.targets.getValue("Players") && !player.isSpectator()) {
         if (Client.get().friendManager().isFriend(player.getName().getString())) {
            return false;
         } else {
            AntiBot antiBot = AntiBot.getInstance();
            return antiBot == null || !antiBot.isEnabled() || !antiBot.isBot(player);
         }
      } else {
         return false;
      }
   }

   private boolean isValid(LivingEntity e, Vec3d eye, float yaw, float pitch, boolean current) {
      if (!this.isTargetType(e)) {
         return false;
      } else {
         Box box = e.getBoundingBox();
         double dx = Math.max(box.minX - eye.x, Math.max(0.0, eye.x - box.maxX));
         double dy = Math.max(box.minY - eye.y, Math.max(0.0, eye.y - box.maxY));
         double dz = Math.max(box.minZ - eye.z, Math.max(0.0, eye.z - box.maxZ));
         double reach = this.range.getValue().floatValue() + (current ? 1.0 : 0.0);
         if (dx * dx + dy * dy + dz * dz > reach * reach) {
            return false;
         } else {
            double halfFov = this.fov.getValue().floatValue() * 0.5 + (current ? 15.0 : 0.0);
            return halfFov < 180.0 && this.angleTo(e, eye, yaw, pitch) > halfFov ? false : this.throughWalls.getValue() || mc.player.canSee(e);
         }
      }
   }

   private double angleTo(LivingEntity e, Vec3d eye, float yaw, float pitch) {
      Vec3d to = e.getBoundingBox().getCenter().subtract(eye).normalize();
      Vec3d look = Vec3d.fromPolar(pitch, yaw);
      return Math.toDegrees(Math.acos(MathHelper.clamp(to.dotProduct(look), -1.0, 1.0)));
   }

   public void applyThroughWalls() {
      if (this.isEnabled() && this.throughWalls.getValue() && mc.player != null && mc.world != null && !(mc.crosshairTarget instanceof EntityHitResult)) {
         double reach = mc.player.getEntityInteractionRange();
         Vec3d eye = mc.player.getCameraPosVec(1.0F);
         Vec3d look = mc.player.getRotationVec(1.0F);
         Vec3d end = eye.add(look.multiply(reach));
         Box sweep = mc.player.getBoundingBox().stretch(look.multiply(reach)).expand(1.0);
         EntityHitResult hit = ProjectileUtil.raycast(
            mc.player, eye, end, sweep, entity -> entity instanceof LivingEntity living && !entity.isSpectator() && this.isTargetType(living), reach * reach
         );
         if (hit != null) {
            mc.crosshairTarget = hit;
            mc.targetedEntity = hit.getEntity();
         }
      }
   }
}
