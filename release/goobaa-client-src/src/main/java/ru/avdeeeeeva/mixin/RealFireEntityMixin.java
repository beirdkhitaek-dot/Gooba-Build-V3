package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.client.render.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.RainFx;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderer.class})
public abstract class RealFireEntityMixin<T extends Entity, S extends EntityRenderState> {
   @Inject(
      method = {"updateRenderState"},
      at = {@At("TAIL")}
   )
   private void goobaa$realFire(T entity, S state, float tickProgress, CallbackInfo ci) {
      if (RainFx.realFireActive()) {
         state.onFire = false;
      }
   }
}
