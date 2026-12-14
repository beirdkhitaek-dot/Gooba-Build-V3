package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class EventMoveInput extends CancellableEvent {
   private PlayerInput input;
   private float forward;
   private float strafe;

   public void setDirectionalLow(boolean forward, boolean backward, boolean left, boolean right) {
      this.input = new PlayerInput(forward, backward, left, right, this.input.jump(), this.input.sneak(), this.input.sprint());
   }

   public PlayerInput getInput() {
      return this.input;
   }

   public float getForward() {
      return this.forward;
   }

   public float getStrafe() {
      return this.strafe;
   }

   public void setInput(PlayerInput input) {
      this.input = input;
   }

   public void setForward(float forward) {
      this.forward = forward;
   }

   public void setStrafe(float strafe) {
      this.strafe = strafe;
   }

   public EventMoveInput(PlayerInput input, float forward, float strafe) {
      this.input = input;
      this.forward = forward;
      this.strafe = strafe;
   }
}
