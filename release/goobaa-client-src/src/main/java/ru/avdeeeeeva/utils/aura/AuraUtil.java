package ru.avdeeeeeva.utils.aura;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.Window;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Vector2f;
import org.joml.Vector4f;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.math.MathUtil;

@Environment(EnvType.CLIENT)
public final class AuraUtil implements IMinecraft {
   public static Vec3d getNearestPoint(LivingEntity entity) {
      Vec3d pos = mc.player.getEyePos();
      return new Vec3d(
         MathHelper.clamp(pos.x, entity.getBoundingBox().minX, entity.getBoundingBox().maxX),
         MathHelper.clamp(pos.y, entity.getBoundingBox().minY, entity.getBoundingBox().maxY),
         MathHelper.clamp(pos.z, entity.getBoundingBox().minZ, entity.getBoundingBox().maxZ)
      );
   }

   public static double[] calculateDirection(double distance) {
      float[] movement = getMovementFromKeys();
      return calculateDirection(movement[0], movement[1], distance);
   }

   public static boolean nullCheck() {
      return mc.player == null || mc.world == null;
   }

   public static boolean isPlayerInWeb() {
      Box playerBox = mc.player.getBoundingBox();
      BlockPos playerPosition = mc.player.getBlockPos();
      return getNearbyBlockPositions(playerPosition).stream().anyMatch(pos -> isBlockCobweb(playerBox, pos));
   }

   private static boolean isBlockCobweb(Box playerBox, BlockPos pos) {
      if (!mc.world.getBlockState(pos).isOf(Blocks.COBWEB)) {
         return false;
      } else {
         Box blockBox = new Box(pos);
         return playerBox.intersects(blockBox);
      }
   }

   private static List<BlockPos> getNearbyBlockPositions(BlockPos center) {
      List<BlockPos> positions = new ArrayList<>();

      for (int x = center.getX() - 2; x <= center.getX() + 2; x++) {
         for (int y = center.getY() - 1; y <= center.getY() + 4; y++) {
            for (int z = center.getZ() - 2; z <= center.getZ() + 2; z++) {
               positions.add(new BlockPos(x, y, z));
            }
         }
      }

      return positions;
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

   public static float[] getMovementFromKeys() {
      float forward = 0.0F;
      float strafe = 0.0F;
      Window handle = mc.getWindow();
      if (InputUtil.isKeyPressed(handle, mc.options.forwardKey.getDefaultKey().getCode())) {
         forward++;
      }

      if (InputUtil.isKeyPressed(handle, mc.options.backKey.getDefaultKey().getCode())) {
         forward--;
      }

      if (InputUtil.isKeyPressed(handle, mc.options.leftKey.getDefaultKey().getCode())) {
         strafe++;
      }

      if (InputUtil.isKeyPressed(handle, mc.options.rightKey.getDefaultKey().getCode())) {
         strafe--;
      }

      return new float[]{forward, strafe};
   }

   public static float calculateCorrectYawOffset(float yaw) {
      double xDiff = mc.player.getX() - mc.player.lastX;
      double zDiff = mc.player.getZ() - mc.player.lastZ;
      float distSquared = (float)(xDiff * xDiff + zDiff * zDiff);
      float renderYawOffset = mc.player.lastBodyYaw;
      float offset = renderYawOffset;
      if (distSquared > 0.0025000002F) {
         offset = (float)MathHelper.atan2(zDiff, xDiff) * 180.0F / (float) Math.PI - 90.0F;
      }

      if (mc.player != null && mc.player.handSwingProgress > 0.0F) {
         offset = yaw;
      }

      float yawOffsetDiff = MathHelper.wrapDegrees(yaw - (renderYawOffset + MathHelper.wrapDegrees(offset - renderYawOffset) * 0.3F));
      yawOffsetDiff = MathHelper.clamp(yawOffsetDiff, -15.0F, 15.0F);
      renderYawOffset = yaw - yawOffsetDiff;
      if (yawOffsetDiff * yawOffsetDiff > 2500.0F) {
         renderYawOffset += yawOffsetDiff * 0.2F;
      }

      return renderYawOffset;
   }

   public static boolean collideWith(LivingEntity entity, float grow) {
      Box box = mc.player.getBoundingBox();
      Box targetbox = entity.getBoundingBox().expand(grow, 0.0, grow);
      return box.maxX > targetbox.minX
         && box.maxY > targetbox.minY
         && box.maxZ > targetbox.minZ
         && box.minX < targetbox.maxX
         && box.minY < targetbox.maxY
         && box.minZ < targetbox.maxZ;
   }

   public static float getAngleDiff(float targetYaw, float currentYaw) {
      float diff = targetYaw - currentYaw;

      while (diff <= -180.0F) {
         diff += 360.0F;
      }

      while (diff > 180.0F) {
         diff -= 360.0F;
      }

      return Math.abs(diff);
   }

   public static BlockHitResult raycast(Vec3d start, Vec3d end, ShapeType shapeType, Entity entity) {
      return mc.world.raycast(new RaycastContext(start, end, shapeType, FluidHandling.NONE, entity));
   }

   public static Rotation getOffset(Rotation deltaToTarget, float progress) {
      float curveStrength = 3.0F;
      float smoothness = 1.0F - (float)Math.cos(progress * Math.PI);
      float yawSign = Math.signum(deltaToTarget.getYaw());
      float pitchSign = Math.signum(deltaToTarget.getPitch());
      float offsetYaw = 0.0F;
      float offsetPitch = 0.0F;
      boolean verticalAiming = Math.abs(deltaToTarget.getYaw()) < 1.5F && Math.abs(deltaToTarget.getYaw()) > 10.0F;
      if (verticalAiming) {
         offsetYaw = pitchSign * curveStrength * (1.0F - progress);
         offsetPitch = 0.0F;
      } else if (pitchSign > 0.0F && yawSign >= 0.0F) {
         offsetYaw = -curveStrength * (1.0F - progress);
         offsetPitch = -curveStrength * smoothness;
      } else if (pitchSign > 0.0F && yawSign < 0.0F) {
         offsetYaw = curveStrength * (1.0F - progress);
         offsetPitch = -curveStrength * smoothness;
      } else if (pitchSign < 0.0F && yawSign >= 0.0F) {
         offsetYaw = -curveStrength * (1.0F - progress);
         offsetPitch = curveStrength * smoothness;
      } else if (pitchSign < 0.0F && yawSign < 0.0F) {
         offsetYaw = curveStrength * (1.0F - progress);
         offsetPitch = curveStrength * smoothness;
      }

      return new Rotation(offsetYaw, offsetPitch);
   }

   public static double getStrictDistance(Entity entity) {
      return getClosestVec(entity).length();
   }

   public static Rotation cameraAngle() {
      return new Rotation(mc.player.getYaw(), mc.player.getPitch());
   }

   public static float interpolate(double oldValue, double newValue, double interpolationValue) {
      return (float)(oldValue + (newValue - oldValue) * interpolationValue);
   }

   public static boolean validDistance(Entity entity, float distance, boolean smart) {
      return getStrictDistance(entity) < distance;
   }

   public static Vec3d getClosestVec(Entity entity) {
      Vec3d eyePosVec = mc.player.getEyePos();
      return getClosestVec(eyePosVec, entity).subtract(eyePosVec);
   }

   public static Vec3d getClosestVec(Vec3d vec, Box AABB) {
      return new Vec3d(
         MathUtil.clamp(vec.x, AABB.minX, AABB.maxX),
         MathUtil.clamp(vec.y, AABB.minY, AABB.maxY),
         MathUtil.clamp(vec.z, AABB.minZ, AABB.maxZ)
      );
   }

   public static Vec3d getClosestVec(Vec3d vec, Entity entity) {
      return getClosestVec(vec, entity.getBoundingBox());
   }

   public static Vec3d getVector4(LivingEntity target) {
      double wHalf = target.getWidth() / 2.0F;
      double yExpand = MathHelper.clamp(target.getY() - 6.0, 0.0, target.getHeight());
      double xExpand = MathHelper.clamp(mc.player.getX() - target.getX(), -wHalf, wHalf);
      double zExpand = MathHelper.clamp(mc.player.getZ() - target.getZ(), -wHalf, wHalf);
      return new Vec3d(
         target.getX() - mc.player.getX() + xExpand,
         target.getY() - mc.player.getY() - 0.8F,
         target.getZ() - mc.player.getZ() + zExpand
      );
   }

   public static Vec3d getVector3(LivingEntity target) {
      double yExpand = MathHelper.clamp(target.getY() - target.getY(), 0.0, target.getHeight());
      double xExpand = MathHelper.clamp(mc.player.getX() - target.getX(), 0.0, 0.0);
      double zExpand = MathHelper.clamp(mc.player.getZ() - target.getZ(), 0.0, 0.0);
      return new Vec3d(
         target.getX() - mc.player.getX() + xExpand,
         target.getY() - mc.player.getY() - 0.8F,
         target.getZ() - mc.player.getZ() + zExpand
      );
   }

   public static Vec2f getVecTAKSA1(Vec3d targetedEntity) {
      double posX = targetedEntity.getX();
      double posY = targetedEntity.getY();
      double posZ = targetedEntity.getZ();
      double deltaX = posX - mc.player.getX();
      double deltaY = posY - (mc.player.getY() + mc.player.getEyeHeight(mc.player.getPose()));
      double deltaZ = posZ - mc.player.getZ();
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
      return new Vec2f(yaw, pitch);
   }

   public static float wrapAngleTo180(float angle) {
      angle %= 360.0F;
      if (angle >= 180.0F) {
         angle -= 360.0F;
      }

      if (angle < -180.0F) {
         angle += 360.0F;
      }

      return angle;
   }

   public static Vec3d getVector2(LivingEntity target) {
      double yExpand = MathHelper.clamp(target.getEyeY() - target.getY(), 0.0, target.getHeight());
      double xExpand = MathHelper.clamp(mc.player.getX() - target.getX(), 0.0, 0.0);
      double zExpand = MathHelper.clamp(mc.player.getZ() - target.getZ(), 0.0, 0.0);
      return new Vec3d(
         target.getX() - mc.player.getX() + xExpand,
         target.getY() - mc.player.getEyeY() + yExpand,
         target.getZ() - mc.player.getZ() + zExpand
      );
   }

   public static Vec3d getVector(LivingEntity target) {
      double wHalf = target.getWidth() / 2.0F;
      double yExpand = MathHelper.clamp(target.getEyeY() - target.getY(), 0.0, target.getHeight());
      double xExpand = MathHelper.clamp(mc.player.getX() - target.getX(), -wHalf, wHalf);
      double zExpand = MathHelper.clamp(mc.player.getZ() - target.getZ(), -wHalf, wHalf);
      return new Vec3d(
         target.getX() - mc.player.getX() + xExpand,
         target.getY() - mc.player.getEyeY() + yExpand,
         target.getZ() - mc.player.getZ() + zExpand
      );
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

   public static Vec3d getClosestTargetPoint(Vec3d vec, Entity entity, float point) {
      if (entity == null) {
         return Vec3d.ZERO;
      } else {
         Box box = entity.getBoundingBox().expand(-point);
         Vec3d center = box.getCenter();
         Vec3d closestPoint = null;
         double closestDistance = Double.MAX_VALUE;

         for (double offsetX = 0.0; offsetX <= (box.maxX - box.minX) / 2.0; offsetX += 0.1) {
            for (double offsetY = 0.0; offsetY <= (box.maxY - box.minY) / 2.0; offsetY += 0.1) {
               for (double offsetZ = 0.0; offsetZ <= (box.maxZ - box.minZ) / 2.0; offsetZ += 0.1) {
                  for (int signX : new int[]{-1, 1}) {
                     for (int signY : new int[]{-1, 1}) {
                        for (int signZ : new int[]{-1, 1}) {
                           double x = center.x + signX * offsetX;
                           double y = center.y + signY * offsetY;
                           double z = center.z + signZ * offsetZ;
                           Vec3d potentialPoint = new Vec3d(x, y, z);
                           Vector2f rotation = calculate(potentialPoint);
                           if (RayTraceUtil.calculateRayTrace(6.0, rotation.x, rotation.y, mc.player, false) instanceof EntityHitResult entityTrace
                              && entityTrace.getEntity().equals(entity)) {
                              double distance = vec.distanceTo(potentialPoint);
                              if (distance < closestDistance) {
                                 closestDistance = distance;
                                 closestPoint = potentialPoint;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         if (closestPoint != null) {
            return closestPoint;
         } else {
            double closestX = MathUtil.clamp(vec.x, box.minX, box.maxX);
            double closestY = MathUtil.clamp(vec.y, box.minY, box.maxY);
            double closestZ = MathUtil.clamp(vec.z, box.minZ, box.maxZ);
            return new Vec3d(closestX, closestY, closestZ);
         }
      }
   }

   public static Vector2f calculate(Vec3d toVec) {
      return calculate(mc.player.getEntityPos().add(0.0, mc.player.getEyeY(), 0.0), toVec);
   }

   public static Vector2f calculate(Vec3d fromVec, Vec3d toVec) {
      double TO_DEGREES = 180.0 / Math.PI;
      Vec3d diff = toVec.subtract(fromVec);
      double distance = Math.hypot(diff.x, diff.z);
      float yaw = (float)(MathHelper.atan2(diff.z, diff.x) * (180.0 / Math.PI)) - 90.0F;
      float pitch = (float)(-(MathHelper.atan2(diff.y, distance) * (180.0 / Math.PI)));
      return new Vector2f(yaw, pitch);
   }

   public static Vec3d getClosestTargetPoint(Entity entity) {
      float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
      return getClosestTargetPoint(mc.player.getCameraPosVec(tickDelta), entity, Math.min(entity.getWidth(), entity.getHeight()) / 4.0F);
   }

   public static Vector4f calculateRotationFromCamera(LivingEntity target) {
      float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
      Vec3d eyePos = mc.player.getCameraPosVec(tickDelta);
      Vec3d vec = getClosestTargetPoint(target).subtract(eyePos);
      float rawYaw = MathHelper.wrapDegrees((float)(Math.toDegrees(Math.atan2(vec.z, vec.x)) - 90.0));
      float rawPitch = (float)(-Math.toDegrees(Math.atan2(vec.y, Math.sqrt(vec.x * vec.x + vec.z * vec.z))));
      float yawDelta = MathHelper.wrapDegrees(rawYaw - mc.player.getYaw());
      float pitchDelta = rawPitch - mc.player.getPitch();
      return new Vector4f(rawYaw, rawPitch, yawDelta, pitchDelta);
   }

   public static double calculateFOVFromCamera(LivingEntity target) {
      Vector4f rotation = calculateRotationFromCamera(target);
      float yawDelta = rotation.z;
      float pitchDelta = rotation.w;
      return Math.sqrt(yawDelta * yawDelta + pitchDelta * pitchDelta);
   }

   private AuraUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
