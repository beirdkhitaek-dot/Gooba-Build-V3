package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.client.util.math.MatrixStack;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class RenderItemEvent extends Event {
   private final MatrixStack matrix;
   private final Hand hand;
   private final Arm arm;

   public RenderItemEvent(MatrixStack matrix, Hand hand, Arm arm) {
      this.matrix = matrix;
      this.hand = hand;
      this.arm = arm;
   }

   public MatrixStack getMatrix() {
      return this.matrix;
   }

   public Hand getHand() {
      return this.hand;
   }

   public Arm getArm() {
      return this.arm;
   }

   public boolean isRightHand() {
      return this.arm == Arm.RIGHT;
   }
}
