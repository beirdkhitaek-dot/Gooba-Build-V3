package ru.avdeeeeeva.module.impl.render.inspect;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;

@Environment(EnvType.CLIENT)
public final class KnifeSmokeAccess {
   private KnifeSmokeAccess() {
   }

   public static boolean drawDeferredNow(Immediate buffers) {
      return KnifeSmoke.drawDeferredNow(buffers);
   }
}
