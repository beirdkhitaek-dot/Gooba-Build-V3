package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class BlockUpdateEvent extends Event {
   private final BlockPos pos;
   private final BlockState state;
   private final BlockState oldState;

   public BlockUpdateEvent(BlockPos pos, BlockState state, BlockState oldState) {
      this.pos = pos;
      this.state = state;
      this.oldState = oldState;
   }

   public BlockPos getPos() {
      return this.pos;
   }

   public BlockState getState() {
      return this.state;
   }

   public BlockState getOldState() {
      return this.oldState;
   }
}
