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
import ru.avdeeeeeva.module.impl.render.NoRender;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderer.class})
public class NoRenderEntityFireMixin<T extends Entity, S extends EntityRenderState> {
   @Inject(
      method = {"updateRenderState"},
      at = {@At("TAIL")},
      require = 0
   )
   private void goobaa$noEntityFire(T entity, S state, float tickProgress, CallbackInfo ci) {
      if (NoRender.hidesEntityFire()) {
         state.onFire = false;
      }
   }
}
