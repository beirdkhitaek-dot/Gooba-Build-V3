package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.Packet;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class EventPacket extends CancellableEvent {
   private Packet<?> packet;
   private EventPacket.Type type;

   public boolean isSend() {
      return this.type.equals(EventPacket.Type.SEND);
   }

   public Packet<?> getPacket() {
      return this.packet;
   }

   public EventPacket.Type getType() {
      return this.type;
   }

   public void setPacket(Packet<?> packet) {
      this.packet = packet;
   }

   public void setType(EventPacket.Type type) {
      this.type = type;
   }

   public EventPacket(Packet<?> packet, EventPacket.Type type) {
      this.packet = packet;
      this.type = type;
   }

   @Environment(EnvType.CLIENT)
   public static enum Type {
      SEND,
      RECEIVE;
   }
}
