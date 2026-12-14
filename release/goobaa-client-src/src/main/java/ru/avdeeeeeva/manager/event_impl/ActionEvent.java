package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class ActionEvent extends Event {
   private boolean sprintState;

   public boolean isSprintState() {
      return this.sprintState;
   }

   public void setSprintState(boolean sprintState) {
      this.sprintState = sprintState;
   }

   @Override
   public String toString() {
      return "ActionEvent(sprintState=" + this.isSprintState() + ")";
   }

   public ActionEvent(boolean sprintState) {
      this.sprintState = sprintState;
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (o instanceof ActionEvent other) {
         if (!other.canEqual(this)) {
            return false;
         } else {
            return !super.equals(o) ? false : this.isSprintState() == other.isSprintState();
         }
      } else {
         return false;
      }
   }

   protected boolean canEqual(Object other) {
      return other instanceof ActionEvent;
   }

   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = super.hashCode();
      return result * 59 + (this.isSprintState() ? 79 : 97);
   }
}
