package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.utils.render.GoobaaPetState;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderer.class})
public abstract class GoobaaPetFlagMixin<T extends Entity, S extends EntityRenderState> {
   @Inject(
      method = {"updateRenderState"},
      at = {@At("TAIL")}
   )
   private void goobaa$pet(T entity, S state, float tickProgress, CallbackInfo ci) {
      boolean pet = entity instanceof TameableEntity t && t.isTamed() || entity instanceof AbstractHorseEntity h && h.isTame();
      ((GoobaaPetState)state).goobaa$setPet(pet);
   }
}
