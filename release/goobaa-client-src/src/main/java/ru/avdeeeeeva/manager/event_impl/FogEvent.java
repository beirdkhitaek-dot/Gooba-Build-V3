package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class FogEvent extends CancellableEvent {
   private float distance;
   private int color;

   public float getDistance() {
      return this.distance;
   }

   public int getColor() {
      return this.color;
   }

   public void setDistance(float distance) {
      this.distance = distance;
   }

   public void setColor(int color) {
      this.color = color;
   }
}
