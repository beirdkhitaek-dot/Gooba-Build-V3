package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class CameraPositionEvent extends Event {
   private Vec3d pos;

   public Vec3d getPos() {
      return this.pos;
   }

   public void setPos(Vec3d pos) {
      this.pos = pos;
   }

   public CameraPositionEvent(Vec3d pos) {
      this.pos = pos;
   }
}
