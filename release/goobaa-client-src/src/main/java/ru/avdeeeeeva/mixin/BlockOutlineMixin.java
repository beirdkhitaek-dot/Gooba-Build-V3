package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.render.BlockOutlines;

@Environment(EnvType.CLIENT)
@Mixin({WorldRenderer.class})
public class BlockOutlineMixin {
   @Inject(
      method = {"renderTargetBlockOutline"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$renderTargetBlockOutline(Immediate immediate, MatrixStack matrices, boolean translucent, WorldRenderState state, CallbackInfo ci) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         BlockOutlines module = Client.get().moduleManager().get(BlockOutlines.class);
         if (module != null && module.isEnabled()) {
            ci.cancel();
         }
      }
   }
}
