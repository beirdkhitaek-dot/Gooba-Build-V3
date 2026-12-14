package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class VisualRotEvent extends CancellableEvent {
   private float yaw;
   private float pitch;
   private float bodyaw;

   public float getYaw() {
      return this.yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public float getBodyaw() {
      return this.bodyaw;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public void setPitch(float pitch) {
      this.pitch = pitch;
   }

   public void setBodyaw(float bodyaw) {
      this.bodyaw = bodyaw;
   }

   public VisualRotEvent(float yaw, float pitch, float bodyaw) {
      this.yaw = yaw;
      this.pitch = pitch;
      this.bodyaw = bodyaw;
   }
}
