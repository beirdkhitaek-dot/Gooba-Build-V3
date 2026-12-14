package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.screen.Menu;

@Environment(EnvType.CLIENT)
@Mixin({EntityGuiElementRenderer.class})
public class GuiEntityFlagMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/gui/render/state/special/EntityGuiElementRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V"},
      at = {@At("HEAD")},
      require = 0
   )
   private void goobaa$guiStart(EntityGuiElementRenderState state, MatrixStack matrices, CallbackInfo ci) {
      Menu.inGuiEntity = true;
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/gui/render/state/special/EntityGuiElementRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V"},
      at = {@At("RETURN")},
      require = 0
   )
   private void goobaa$guiEnd(EntityGuiElementRenderState state, MatrixStack matrices, CallbackInfo ci) {
      Menu.inGuiEntity = false;
   }
}
