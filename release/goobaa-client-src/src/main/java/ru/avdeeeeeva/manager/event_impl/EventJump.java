package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class EventJump extends Event {
   private final PlayerEntity player;

   public EventJump(PlayerEntity player) {
      this.player = player;
   }

   public PlayerEntity getPlayer() {
      return this.player;
   }
}
