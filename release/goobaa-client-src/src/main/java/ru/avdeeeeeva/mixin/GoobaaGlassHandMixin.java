package ru.avdeeeeeva.mixin;

import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.ArmFx;
import ru.avdeeeeeva.module.impl.render.GlassFx;

@Mixin({PlayerEntityRenderer.class})
public abstract class GoobaaGlassHandMixin {
   @Inject(
      method = {"renderRightArm", "renderLeftArm"},
      at = {@At("HEAD")}
   )
   private void goobaa$glassHand(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skinTexture, boolean sleeveVisible, CallbackInfo ci) {
      GlassFx.beginHand();
      ArmFx.begin(light);
   }

   @Inject(
      method = {"renderRightArm", "renderLeftArm"},
      at = {@At("RETURN")}
   )
   private void goobaa$glassHandEnd(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skinTexture, boolean sleeveVisible, CallbackInfo ci) {
      GlassFx.endHand();
      ArmFx.end();
   }
}
