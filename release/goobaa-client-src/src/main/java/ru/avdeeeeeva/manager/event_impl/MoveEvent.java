package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class MoveEvent extends Event {
   private Vec3d movement;

   public Vec3d getMovement() {
      return this.movement;
   }

   public void setMovement(Vec3d movement) {
      this.movement = movement;
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (o instanceof MoveEvent other) {
         if (!other.canEqual(this)) {
            return false;
         } else {
            Object this$movement = this.getMovement();
            Object other$movement = other.getMovement();
            return this$movement == null ? other$movement == null : this$movement.equals(other$movement);
         }
      } else {
         return false;
      }
   }

   protected boolean canEqual(Object other) {
      return other instanceof MoveEvent;
   }

   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      Object $movement = this.getMovement();
      return result * 59 + ($movement == null ? 43 : $movement.hashCode());
   }

   @Override
   public String toString() {
      return "MoveEvent(movement=" + this.getMovement() + ")";
   }

   public MoveEvent(Vec3d movement) {
      this.movement = movement;
   }
}
