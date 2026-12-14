package ru.avdeeeeeva.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import ru.avdeeeeeva.manager.event_impl.EventMoveInput;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class MoveUtil implements IMinecraft {
   public static boolean isMoving() {
      return mc.player == null
         ? false
         : mc.player.input.getMovementInput().y != 0.0F || mc.player.input.getMovementInput().x != 0.0F;
   }

   public static float getDirection() {
      float rotationYaw = mc.player.getYaw();
      float strafeFactor = 0.0F;
      if (mc.player.input.playerInput.forward()) {
         strafeFactor = 1.0F;
      }

      if (mc.player.input.playerInput.backward()) {
         strafeFactor = -1.0F;
      }

      if (strafeFactor == 0.0F) {
         if (mc.player.input.playerInput.left()) {
            rotationYaw -= 90.0F;
         }

         if (mc.player.input.playerInput.right()) {
            rotationYaw += 90.0F;
         }
      } else {
         if (mc.player.input.playerInput.left()) {
            rotationYaw -= 45.0F * strafeFactor;
         }

         if (mc.player.input.playerInput.right()) {
            rotationYaw += 45.0F * strafeFactor;
         }
      }

      if (strafeFactor < 0.0F) {
         rotationYaw -= 180.0F;
      }

      return (float)Math.toRadians(rotationYaw);
   }

   public static double getDegreesRelativeToView(Vec3d positionRelativeToPlayer, float yaw) {
      float optimalYaw = (float)Math.atan2(-positionRelativeToPlayer.x, positionRelativeToPlayer.z);
      double currentYaw = Math.toRadians(MathHelper.wrapDegrees(yaw));
      return Math.toDegrees(MathHelper.wrapDegrees(optimalYaw - currentYaw));
   }

   public static PlayerInput getDirectionalInputForDegrees(PlayerInput input, double dgs) {
      return getDirectionalInputForDegrees(input, dgs, 20.0F);
   }

   public static void setSpeed(double speed) {
      if (mc.player != null) {
         float yaw = mc.player.getYaw();
         double rad = Math.toRadians(yaw);
         double x = 0.0;
         double z = 0.0;
         Vec2f move = mc.player.input.getMovementInput();
         float forward = move.y;
         float strafe = move.x;
         if (forward > 0.0F) {
            x -= Math.sin(rad) * speed;
            z += Math.cos(rad) * speed;
         }

         if (forward < 0.0F) {
            x += Math.sin(rad) * speed;
            z -= Math.cos(rad) * speed;
         }

         if (strafe > 0.0F) {
            x += Math.cos(rad) * speed;
            z += Math.sin(rad) * speed;
         }

         if (strafe < 0.0F) {
            x -= Math.cos(rad) * speed;
            z -= Math.sin(rad) * speed;
         }

         if (strafe > 0.0F && forward > 0.0F) {
            x = Math.cos(Math.toRadians(yaw + 45.0F)) * speed;
            z = Math.sin(Math.toRadians(yaw + 45.0F)) * speed;
         }

         if (strafe < 0.0F && forward > 0.0F) {
            x = -Math.cos(Math.toRadians(yaw - 45.0F)) * speed;
            z = -Math.sin(Math.toRadians(yaw - 45.0F)) * speed;
         }

         if (strafe > 0.0F && forward < 0.0F) {
            x = -Math.cos(Math.toRadians(yaw + 135.0F)) * speed;
            z = -Math.sin(Math.toRadians(yaw + 135.0F)) * speed;
         }

         if (strafe < 0.0F && forward < 0.0F) {
            x = Math.cos(Math.toRadians(yaw - 135.0F)) * speed;
            z = Math.sin(Math.toRadians(yaw - 135.0F)) * speed;
         }

         mc.player.setVelocity(x, mc.player.getVelocity().y, z);
      }
   }

   public static PlayerInput getDirectionalInputForDegrees(PlayerInput input, double dgs, float deadAngle) {
      boolean forwards = input.forward();
      boolean backwards = input.backward();
      boolean left = input.left();
      boolean right = input.right();
      if (dgs >= -90.0F + deadAngle && dgs <= 90.0F - deadAngle) {
         forwards = true;
      } else if (dgs < -90.0F - deadAngle || dgs > 90.0F + deadAngle) {
         backwards = true;
      }

      if (dgs >= 0.0F + deadAngle && dgs <= 180.0F - deadAngle) {
         right = true;
      } else if (dgs >= -180.0F + deadAngle && dgs <= 0.0F - deadAngle) {
         left = true;
      }

      return new PlayerInput(forwards, backwards, left, right, input.jump(), input.sneak(), input.sprint());
   }

   public static void targetMovement() {
      float[] movement = getMovementFromKeys();
      float forward = movement[0];
      float strafe = movement[1];
      if (forward != 0.0F || strafe != 0.0F) {
         Box box = AttackAura.target.getBoundingBox();
         double randX = MathHelper.lerp(Math.random(), box.minX, box.maxX);
         double randY = MathHelper.lerp(Math.random(), box.minY, box.maxY);
         double randZ = MathHelper.lerp(Math.random(), box.minZ, box.maxZ);
         randY = MathHelper.clamp(
            randY, AttackAura.target.getY() + 0.2, AttackAura.target.getY() + AttackAura.target.getHeight() - 0.2
         );
         Vec3d randomHitVec = new Vec3d(randX, randY, randZ);
         Vec3d direction = randomHitVec.subtract(mc.player.getEyePos()).normalize();
         float targetYaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0);
         double angle = MathHelper.wrapDegrees(
            Math.toDegrees(direction(mc.player.isFlyingVehicle() ? mc.player.getYaw() : targetYaw, forward, strafe))
         );
         float closestForward = 0.0F;
         float closestStrafe = 0.0F;
         float closestDifference = Float.MAX_VALUE;

         for (float predictedForward = -1.0F; predictedForward <= 1.0F; predictedForward++) {
            for (float predictedStrafe = -1.0F; predictedStrafe <= 1.0F; predictedStrafe++) {
               if (predictedStrafe != 0.0F || predictedForward != 0.0F) {
                  double predictedAngle = MathHelper.wrapDegrees(Math.toDegrees(direction(mc.player.getYaw(), predictedForward, predictedStrafe)));
                  double difference = Math.abs(angle - predictedAngle);
                  if (difference < closestDifference) {
                     closestDifference = (float)difference;
                     closestForward = predictedForward;
                     closestStrafe = predictedStrafe;
                  }
               }
            }
         }

         mc.options.forwardKey.setPressed(closestForward > 0.0F);
         mc.options.backKey.setPressed(closestForward < 0.0F);
         mc.options.leftKey.setPressed(closestStrafe > 0.0F);
         mc.options.rightKey.setPressed(closestStrafe < 0.0F);
      }
   }

   public static float[] getMovementFromKeys() {
      float forward = 0.0F;
      float strafe = 0.0F;
      if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.forwardKey.getDefaultKey().getCode())) {
         forward++;
      }

      if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.backKey.getDefaultKey().getCode())) {
         forward--;
      }

      if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.leftKey.getDefaultKey().getCode())) {
         strafe++;
      }

      if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.rightKey.getDefaultKey().getCode())) {
         strafe--;
      }

      return new float[]{forward, strafe};
   }

   public static double[] calculateDirection(double distance) {
      float[] movement = getMovementFromKeys();
      return calculateDirection(movement[0], movement[1], distance);
   }

   public static double[] calculateDirection(float forward, float sideways, double distance) {
      float yaw = mc.player.getYaw();
      if (forward != 0.0F) {
         if (sideways > 0.0F) {
            yaw += forward > 0.0F ? -45.0F : 45.0F;
         } else if (sideways < 0.0F) {
            yaw += forward > 0.0F ? 45.0F : -45.0F;
         }

         sideways = 0.0F;
         forward = forward > 0.0F ? 1.0F : -1.0F;
      }

      double sinYaw = Math.sin(Math.toRadians(yaw + 90.0F));
      double cosYaw = Math.cos(Math.toRadians(yaw + 90.0F));
      double xMovement = forward * distance * cosYaw + sideways * distance * sinYaw;
      double zMovement = forward * distance * sinYaw - sideways * distance * cosYaw;
      return new double[]{xMovement, zMovement};
   }

   public static void fixMovementTest(EventMoveInput event, float yaw, float targetYaw) {
      float forward = event.getForward();
      float strafe = event.getStrafe();
      double angle = MathHelper.wrapDegrees(Math.toDegrees(direction(mc.player.isGliding() ? yaw : targetYaw, forward, strafe)));
      if (forward != 0.0F || strafe != 0.0F) {
         float closestForward = 0.0F;
         float closestStrafe = 0.0F;
         float closestDifference = Float.MAX_VALUE;

         for (float predictedForward = -1.0F; predictedForward <= 1.0F; predictedForward++) {
            for (float predictedStrafe = -1.0F; predictedStrafe <= 1.0F; predictedStrafe++) {
               if (predictedStrafe != 0.0F || predictedForward != 0.0F) {
                  double predictedAngle = MathHelper.wrapDegrees(Math.toDegrees(direction(yaw, predictedForward, predictedStrafe)));
                  double difference = Math.abs(angle - predictedAngle);
                  if (difference < closestDifference) {
                     closestDifference = (float)difference;
                     closestForward = predictedForward;
                     closestStrafe = predictedStrafe;
                  }
               }
            }
         }

         event.setForward(closestForward);
         event.setStrafe(closestStrafe);
      }
   }

   public static void fixMovement(EventMoveInput event, float yaw, float targetYaw) {
      float forward = event.getForward();
      float strafe = event.getStrafe();
      double angle = MathHelper.wrapDegrees(Math.toDegrees(direction(mc.player.isGliding() ? yaw : targetYaw, forward, strafe)));
      if (forward != 0.0F || strafe != 0.0F) {
         float closestForward = 0.0F;
         float closestStrafe = 0.0F;
         float closestDifference = Float.MAX_VALUE;

         for (float predictedForward = -1.0F; predictedForward <= 1.0F; predictedForward++) {
            for (float predictedStrafe = -1.0F; predictedStrafe <= 1.0F; predictedStrafe++) {
               if (predictedStrafe != 0.0F || predictedForward != 0.0F) {
                  double predictedAngle = MathHelper.wrapDegrees(Math.toDegrees(direction(yaw, predictedForward, predictedStrafe)));
                  double difference = Math.abs(angle - predictedAngle);
                  if (difference < closestDifference) {
                     closestDifference = (float)difference;
                     closestForward = predictedForward;
                     closestStrafe = predictedStrafe;
                  }
               }
            }
         }

         event.setForward(closestForward);
         event.setStrafe(closestStrafe);
      }
   }

   public static double direction(float rotationYaw, float moveForward, float moveStrafing) {
      if (moveForward < 0.0F) {
         rotationYaw += 180.0F;
      }

      float forward = 1.0F;
      if (moveForward < 0.0F) {
         forward = -0.5F;
      }

      if (moveForward > 0.0F) {
         forward = 0.5F;
      }

      if (moveStrafing > 0.0F) {
         rotationYaw -= 90.0F * forward;
      }

      if (moveStrafing < 0.0F) {
         rotationYaw += 90.0F * forward;
      }

      return Math.toRadians(rotationYaw);
   }

   private MoveUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
