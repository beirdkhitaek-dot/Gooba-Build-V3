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
import ru.avdeeeeeva.utils.aura.AuraUtil;
import ru.avdeeeeeva.utils.aura.RayTraceUtil;
import ru.avdeeeeeva.utils.math.MathUtil;

@Environment(EnvType.CLIENT)
public class UniversalRotation implements RotationAura {
   private float currentSpeedYaw = 24.0F;
   private float currentSpeedPitch = 6.0F;
   private float currentSpeedYawf = 0.0F;
   private float currentSpeedPitchf = 0.0F;

   @Override
   public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
      if (mc.player != null && target != null) {
         Vec3d vec = AuraUtil.getVector2(target);
         float yawJitter = (float)(Math.cos(System.currentTimeMillis() / 200.0) * MathUtil.randomLerp(6.0F, 8.0F));
         float pitchJitter = (float)(Math.sin(System.currentTimeMillis() / 200.0) * MathUtil.randomLerp(6.0F, 8.0F));
         float targetSpeedYaw = MathUtil.randomLerp(35.0F, 40.0F);
         float targetSpeedPitch = MathUtil.randomLerp(4.0F, 8.0F);
         float rawYaw = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
         float rawPitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90.0, 90.0);
         float smoothFactor = 0.3F;
         if (RayTraceUtil.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), 5.0, target)) {
            targetSpeedYaw = 0.0F;
            targetSpeedPitch = 0.0F;
         }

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
