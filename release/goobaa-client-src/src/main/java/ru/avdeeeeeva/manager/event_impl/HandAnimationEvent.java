package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.client.util.math.MatrixStack;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class HandAnimationEvent extends CancellableEvent {
   private MatrixStack matrices;
   private Hand hand;
   private float swingProgress;
   private float equipProgress;
   private Arm arm;

   public HandAnimationEvent(MatrixStack matrices, Hand hand, float swingProgress, float equipProgress, Arm arm) {
      this.matrices = matrices;
      this.hand = hand;
      this.swingProgress = swingProgress;
      this.equipProgress = equipProgress;
      this.arm = arm;
   }

   public MatrixStack getMatrices() {
      return this.matrices;
   }

   public Hand getHand() {
      return this.hand;
   }

   public float getSwingProgress() {
      return this.swingProgress;
   }

   public float getEquipProgress() {
      return this.equipProgress;
   }

   public Arm getArm() {
      return this.arm;
   }

   public void setMatrices(MatrixStack matrices) {
      this.matrices = matrices;
   }

   public void setHand(Hand hand) {
      this.hand = hand;
   }

   public void setSwingProgress(float swingProgress) {
      this.swingProgress = swingProgress;
   }

   public void setEquipProgress(float equipProgress) {
      this.equipProgress = equipProgress;
   }

   public void setArm(Arm arm) {
      this.arm = arm;
   }
}
