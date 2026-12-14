package ru.avdeeeeeva.mixin;

import net.minecraft.util.math.BlockPos;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ClientPlayerInteractionManager.class})
public interface GoobaaMiningAccessor {
   @Accessor("currentBreakingProgress")
   float goobaa$breakingProgress();

   @Accessor("currentBreakingPos")
   BlockPos goobaa$breakingPos();
}
