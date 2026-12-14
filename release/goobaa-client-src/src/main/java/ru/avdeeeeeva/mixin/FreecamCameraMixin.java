package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.misc.Freecam;

@Environment(EnvType.CLIENT)
@Mixin({Camera.class})
public abstract class FreecamCameraMixin {
   @Shadow
   private boolean thirdPerson;

   @Shadow
   protected abstract void setPos(Vec3d var1);

   @Shadow
   protected abstract void setPos(double var1, double var3, double var5);

   @Shadow
   protected abstract void setRotation(float var1, float var2);

   @Shadow
   protected abstract void moveBy(float var1, float var2, float var3);

   @Shadow
   protected abstract float clipToSpace(float var1);

   @Inject(
      method = {"update"},
      at = {@At("TAIL")}
   )
   private void onUpdate(World world, Entity entity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         Freecam freecam = Client.get().moduleManager().get(Freecam.class);
         if (freecam != null && freecam.isActive()) {
            float[] view = freecam.viewAngles(tickProgress);
            this.setRotation(view[0], view[1]);
            this.setPos(freecam.getInterpolatedPos(tickProgress));
            if (freecam.isShowPlayerModel()) {
               this.thirdPerson = true;
            }
         }
      }
   }
}
