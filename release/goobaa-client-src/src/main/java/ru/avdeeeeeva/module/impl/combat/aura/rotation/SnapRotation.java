package ru.avdeeeeeva.module.impl.combat.aura.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.manager.rotation.FreeLookUtil;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.manager.rotation.RotationProcess;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.module.impl.combat.aura.RotationAura;
import ru.avdeeeeeva.utils.aura.AuraUtil;
import ru.avdeeeeeva.utils.aura.UAttack;
import ru.avdeeeeeva.utils.aura.UBoxPoints;
import ru.avdeeeeeva.utils.math.MathUtil;

@Environment(EnvType.CLIENT)
public class SnapRotation implements RotationAura {
   @Override
   public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
      if (aura.typeSnap.is("Fov")) {
         this.fov(aura, target, canAttack);
      } else {
         this.snap360(aura, target, ranges);
      }
   }

   private void snap360(AttackAura aura, LivingEntity target, float[] ranges) {
      boolean canAttack = UAttack.shouldAttack(target, false, true, true, -100L, ranges);
      Vec3d vec3d = AuraUtil.getVector3(target);
      float yaw = (float)Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
      float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec3d.y, Math.hypot(vec3d.x, vec3d.z))), -90.0, 90.0);
      float speedYAW = MathUtil.randomLerp(80.0F, 90.0F);
      float speedPit = MathUtil.randomLerp(80.0F, 90.0F);
      float waveA = (float)Math.cos(System.currentTimeMillis() / 30.0);
      float waveB = (float)Math.sin(System.currentTimeMillis() / 30.0);
      float yawJitter = waveA * MathUtil.randomLerp(8.0F, 16.0F);
      float pitchJitter = waveB * MathUtil.randomLerp(8.0F, 16.0F);
      boolean attack = false;
      if (canAttack) {
         aura.tick = 1.0F;
      }

      if (aura.tick > 0.0F) {
         attack = true;
         aura.tick--;
      }

      if (!attack) {
         yawJitter = 0.0F;
         pitchJitter = 0.0F;
         yaw = FreeLookUtil.freeYaw;
         pitch = FreeLookUtil.freePitch;
      }

      Rotation newRotation = new Rotation(yaw + yawJitter, pitch + pitchJitter);
      RotationProcess.update(newRotation, speedYAW, speedPit, MathUtil.randomInt(90, 180), MathUtil.randomInt(90, 180), MathUtil.randomInt(0, 3), 15, false);
   }

   private void fov(AttackAura aura, LivingEntity target, boolean canAttack) {
      Vec3d vec = UBoxPoints.getBestVector3dOnEntityBox(target.getBoundingBox(), false)
         .add(
            0.3F * Math.sin(System.currentTimeMillis() / 50.0),
            0.1F * Math.sin(System.currentTimeMillis() / 50.0) + 0.3F * Math.cos(System.currentTimeMillis() / 50.0),
            0.3F * Math.cos(System.currentTimeMillis() / 50.0)
         )
         .subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
      float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90.0, 90.0);
      float waveA = (float)Math.cos(System.currentTimeMillis() / 40.0) * 4.0F;
      float waveB = (float)Math.sin(System.currentTimeMillis() / 70.0) * 4.0F;
      if (!canAttack || aura.getTargetFov(target) >= aura.fov.getValue().floatValue()) {
         waveA = 0.0F;
         waveB = 0.0F;
         yaw = FreeLookUtil.freeYaw;
         pitch = FreeLookUtil.freePitch;
      }

      RotationProcess.update(new Rotation(yaw + waveA, pitch + waveB), 30.0F, 30.0F, 30.0F, 30.0F, 1, 15, false);
   }
}
