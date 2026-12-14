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
public class HvHRotation implements RotationAura {
   private float currentSpeedPitch = 12.0F;
   private float currentSpeedPitch2 = 0.0F;

   @Override
   public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
      Vec3d vec = AuraUtil.getVector2(target);
      float rawYaw = (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
      float rawPitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90.0, 90.0);
      Rotation rotation = new Rotation(rawYaw, rawPitch);
      float speed_1 = MathUtil.random1(480.0F, 625.0F);
      float speed_2 = MathUtil.random1(455.0F, 555.0F);
      float smoothFactor = 0.5F;
      if (RayTraceUtil.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), aura.attackRange.getValue().floatValue(), target)) {
         speed_2 = 0.0F;
         speed_1 = MathUtil.randomLerp(450.0F, 700.0F);
      }

      RotationProcess.update(rotation, speed_1, speed_2, 425.0F, 425.0F, 0, 1, false);
   }
}
