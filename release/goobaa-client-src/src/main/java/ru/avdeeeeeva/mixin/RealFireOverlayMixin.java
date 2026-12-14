package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.NoRender;
import ru.avdeeeeeva.module.impl.render.RainFx;

@Environment(EnvType.CLIENT)
@Mixin({InGameOverlayRenderer.class})
public abstract class RealFireOverlayMixin {
   @Inject(
      method = {"renderFireOverlay"},
      at = {@At("HEAD")}
   )
   private static void goobaa$lowFire(MatrixStack matrices, VertexConsumerProvider consumers, Sprite sprite, CallbackInfo ci) {
      if (RainFx.realFireActive() && !NoRender.hidesFire()) {
         matrices.push();
         matrices.translate(0.0F, -0.2F, 0.0F);
         matrices.scale(1.0F, 0.6F, 1.0F);
      }
   }

   @Inject(
      method = {"renderFireOverlay"},
      at = {@At("TAIL")}
   )
   private static void goobaa$lowFireEnd(MatrixStack matrices, VertexConsumerProvider consumers, Sprite sprite, CallbackInfo ci) {
      if (RainFx.realFireActive() && !NoRender.hidesFire()) {
         matrices.pop();
      }
   }
}
