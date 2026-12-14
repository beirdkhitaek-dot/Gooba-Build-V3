package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.GlassFx;
import ru.avdeeeeeva.module.impl.render.XRayFx;

@Environment(EnvType.CLIENT)
@Mixin({WorldRenderer.class})
public abstract class GoobaaEntityPassMixin {
   @Inject(
      method = {"pushEntityRenders"},
      at = {@At("HEAD")}
   )
   private void goobaa$entitiesStart(MatrixStack matrices, WorldRenderState renderStates, OrderedRenderCommandQueue queue, CallbackInfo ci) {
      XRayFx.worldPass(true);
      GlassFx.worldPass(true);
   }

   @Inject(
      method = {"pushEntityRenders"},
      at = {@At("RETURN")}
   )
   private void goobaa$entitiesEnd(MatrixStack matrices, WorldRenderState renderStates, OrderedRenderCommandQueue queue, CallbackInfo ci) {
      XRayFx.worldPass(false);
      GlassFx.worldPass(false);
   }
}
