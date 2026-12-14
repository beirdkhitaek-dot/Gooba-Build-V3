package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class AttackEvent extends CancellableEvent {
   private Entity target;

   public Entity getTarget() {
      return this.target;
   }

   public void setTarget(Entity target) {
      this.target = target;
   }

   public AttackEvent(Entity target) {
      this.target = target;
   }
}
