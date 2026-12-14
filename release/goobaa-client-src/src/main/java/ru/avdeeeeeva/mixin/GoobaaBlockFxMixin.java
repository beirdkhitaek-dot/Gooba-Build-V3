package ru.avdeeeeeva.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.BlockFx;

@Mixin({ChunkRendererRegion.class})
public abstract class GoobaaBlockFxMixin {
   @Inject(
      method = {"getBlockState"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$popping(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
      if (BlockFx.hidden(pos)) {
         cir.setReturnValue(Blocks.AIR.getDefaultState());
      }
   }
}
