package ru.avdeeeeeva.utils.other;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class LightBypass {
   public static final ThreadLocal<Boolean> BYPASS = ThreadLocal.withInitial(() -> false);

   private LightBypass() {
   }
}
