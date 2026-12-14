package ru.avdeeeeeva.mixin;

import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.world.BlockView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.BlockFx;
import ru.avdeeeeeva.module.impl.render.BlockOutlines;

@Mixin({WorldRenderer.class})
public abstract class GoobaaBlockChangeMixin {
   @Inject(
      method = {"updateBlock"},
      at = {@At("HEAD")}
   )
   private void goobaa$changed(BlockView world, BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
      BlockFx.changed(pos, oldState, newState);
   }

   @Inject(
      method = {"renderBlockDamage"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$noCracks(MatrixStack matrices, Immediate immediate, WorldRenderState state, CallbackInfo ci) {
      BlockOutlines m = BlockOutlines.get();
      if (m != null && m.isEnabled() && m.style.is("3D") && m.smoothBreak.getValue()) {
         ci.cancel();
      }
   }
}
