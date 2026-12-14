package ru.avdeeeeeva.module.impl.combat.aura.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.manager.rotation.RotationProcess;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.module.impl.combat.aura.RotationAura;
import ru.avdeeeeeva.utils.aura.RayTraceUtil;
import ru.avdeeeeeva.utils.aura.UBoxPoints;
import ru.avdeeeeeva.utils.math.MathUtil;

@Environment(EnvType.CLIENT)
public class MatrixRotation implements RotationAura {
   private float currentSpeedYaw = 34.0F;
   private float currentSpeedPitch = 12.0F;

   @Override
   public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
      if (mc.player != null && target != null) {
         Vec3d vec = UBoxPoints.getBestVector3dOnEntityBox(target.getBoundingBox()).subtract(mc.player.getEyePos()).normalize();
         float rawYaw = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
         float rawPitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90.0, 90.0);
         float targetSpeedYaw = MathUtil.randomLerp(50.0F, 80.0F);
         float targetSpeedPitch = MathUtil.randomLerp(7.0F, 12.0F);
         if (RayTraceUtil.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), aura.attackRange.getValue().floatValue(), target)) {
            targetSpeedYaw = MathUtil.randomLerp(3.0F, 4.0F);
            targetSpeedPitch = MathUtil.randomLerp(1.0F, 2.0F);
         }

         float smoothFactor = 0.3F;
         this.currentSpeedYaw = this.currentSpeedYaw + (targetSpeedYaw - this.currentSpeedYaw) * smoothFactor;
         this.currentSpeedPitch = this.currentSpeedPitch + (targetSpeedPitch - this.currentSpeedPitch) * smoothFactor;
         RotationProcess.update(
            new Rotation(rawYaw, rawPitch),
            this.currentSpeedYaw,
            this.currentSpeedPitch,
            MathUtil.random(360.0, 390.0),
            MathUtil.random(360.0, 390.0),
            (int)MathUtil.random(3.0, 5.0),
            1,
            false
         );
      }
   }
}
