package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class MotionEvent extends CancellableEvent {
   private double x;
   private double y;
   private double z;
   private double yaw;
   private double pitch;
   private boolean ground;

   public double x() {
      return this.x;
   }

   public double y() {
      return this.y;
   }

   public double z() {
      return this.z;
   }

   public double yaw() {
      return this.yaw;
   }

   public double pitch() {
      return this.pitch;
   }

   public boolean ground() {
      return this.ground;
   }

   public MotionEvent x(double x) {
      this.x = x;
      return this;
   }

   public MotionEvent y(double y) {
      this.y = y;
      return this;
   }

   public MotionEvent z(double z) {
      this.z = z;
      return this;
   }

   public MotionEvent yaw(double yaw) {
      this.yaw = yaw;
      return this;
   }

   public MotionEvent pitch(double pitch) {
      this.pitch = pitch;
      return this;
   }

   public MotionEvent ground(boolean ground) {
      this.ground = ground;
      return this;
   }

   public MotionEvent(double x, double y, double z, double yaw, double pitch, boolean ground) {
      this.x = x;
      this.y = y;
      this.z = z;
      this.yaw = yaw;
      this.pitch = pitch;
      this.ground = ground;
   }
}
