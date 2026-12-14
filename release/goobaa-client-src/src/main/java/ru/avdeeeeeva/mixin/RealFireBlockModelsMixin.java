package ru.avdeeeeeva.mixin;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.CampfireBlock;
import net.minecraft.client.render.block.BlockModels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.RainFx;
import ru.avdeeeeeva.module.impl.render.ShortFireModel;

@Environment(EnvType.CLIENT)
@Mixin({BlockModels.class})
public abstract class RealFireBlockModelsMixin {
   @Unique
   private final Map<BlockState, BlockStateModel> goobaa$short = new ConcurrentHashMap<>();

   @Inject(
      method = {"getModel"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void goobaa$realFire(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
      if (RainFx.hidePlantsActive() && RainFx.isDecorativePlant(state)) {
         cir.setReturnValue(this.goobaa$short.computeIfAbsent(state, s -> new ShortFireModel((BlockStateModel)cir.getReturnValue(), 0.0F, false)));
      } else if (RainFx.realFireActive()) {
         boolean fire = state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE);
         boolean camp = state.getBlock() instanceof CampfireBlock && (Boolean)state.get(CampfireBlock.LIT);
         if (fire || camp) {
            BlockStateModel base = (BlockStateModel)cir.getReturnValue();
            cir.setReturnValue(this.goobaa$short.computeIfAbsent(state, s -> new ShortFireModel(base, 0.0F, !fire)));
         }
      }
   }
}
