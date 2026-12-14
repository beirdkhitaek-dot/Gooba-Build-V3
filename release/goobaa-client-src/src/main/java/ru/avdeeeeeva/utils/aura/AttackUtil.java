package ru.avdeeeeeva.utils.aura;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.Entity;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.entity.EntityPose;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.player.SimulatedPlayer;

@Environment(EnvType.CLIENT)
public final class AttackUtil implements IMinecraft {
   private static int count = 0;

   public static void attackEntity(Entity entity) {
      mc.interactionManager.attackEntity(mc.player, entity);
      mc.player.swingHand(Hand.MAIN_HAND);
      count++;
   }

   public static boolean hasMovementRestrictions() {
      return mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
         || mc.player.hasStatusEffect(StatusEffects.LEVITATION)
         || isPlayerInBlock(Blocks.COBWEB)
         || mc.player.isSubmergedInWater()
         || mc.player.isInLava()
         || mc.player.isClimbing()
         || !canChangeIntoPose(EntityPose.STANDING) && mc.player.isInSneakingPose()
         || mc.player.getAbilities().flying;
   }

   public static boolean hasPreMovementRestrictions(SimulatedPlayer simulatedPlayer) {
      return simulatedPlayer.hasStatusEffect(StatusEffects.BLINDNESS)
         || simulatedPlayer.hasStatusEffect(StatusEffects.LEVITATION)
         || isBoxInBlock(simulatedPlayer.boundingBox, Blocks.COBWEB)
         || simulatedPlayer.isSubmergedInWater()
         || simulatedPlayer.isInLava()
         || simulatedPlayer.isClimbing()
         || !canChangeIntoPose(EntityPose.STANDING) && mc.player.isInSneakingPose()
         || mc.player.getAbilities().flying;
   }

   public static boolean canChangeIntoPose(EntityPose pose) {
      return mc.player
         .getEntityWorld()
         .isSpaceEmpty(mc.player, mc.player.getDimensions(pose).getBoxAt(mc.player.getEntityPos()).contract(1.0E-7));
   }

   public static boolean isPlayerInBlock(Block block) {
      return isBoxInBlock(mc.player.getBoundingBox().expand(-0.001), block);
   }

   public static boolean isBoxInBlock(Box box, Block block) {
      return isBox(box, pos -> mc.world.getBlockState(pos).getBlock().equals(block));
   }

   public static boolean isBox(Box box, Predicate<BlockPos> pos) {
      return BlockPos.stream(box).anyMatch(pos);
   }

   public static boolean isPlayerInCriticalState() {
      boolean crit = mc.player.fallDistance > 0.0 && (mc.player.fallDistance < 0.08 || !SimulatedPlayer.simulateLocalPlayer(1).onGround);
      return !mc.player.isOnGround() && crit;
   }

   public static boolean isPrePlayerInCriticalState(SimulatedPlayer simulatedPlayer) {
      boolean crit = simulatedPlayer.fallDistance > 0.0F && (simulatedPlayer.fallDistance < 0.08 || !SimulatedPlayer.simulateLocalPlayer(2).onGround);
      return !simulatedPlayer.onGround && crit;
   }

   private AttackUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
