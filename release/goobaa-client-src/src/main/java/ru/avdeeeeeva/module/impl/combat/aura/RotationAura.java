package ru.avdeeeeeva.module.impl.combat.aura;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public interface RotationAura extends IMinecraft {
   void onRotation(AttackAura var1, LivingEntity var2, float[] var3, boolean var4);
}
