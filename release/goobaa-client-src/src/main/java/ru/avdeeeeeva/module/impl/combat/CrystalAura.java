package ru.avdeeeeeva.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.manager.rotation.RotationProcess;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.aura.RayTraceUtil;

@ModuleInfo(
   name = "Crystal Aura",
   desc = "Continuously places and breaks crystals near players",
   category = Category.COMBAT,
   subcategory = Subcategory.FIGHTING
)
@Environment(EnvType.CLIENT)
public class CrystalAura extends Module {
   private final SliderSetting breakDelay = new SliderSetting(this, "Break Delay", 80.0F, 0.0F, 500.0F, 10.0F);
   private final SliderSetting rotationSpeed = new SliderSetting(this, "Rotation Speed", 30.0F, 12.0F, 45.0F, 1.0F);
   private final SliderSetting aimRandomization = new SliderSetting(this, "Aim Randomization", 0.72F, 0.1F, 1.0F, 0.01F);
   private final BooleanSetting raycast = new BooleanSetting(this, "Raycast", true);
   private static final Direction[] PLACE_DIRECTIONS = new Direction[]{
      Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP
   };
   private static final double MIN_HORIZONTAL_PLACE_RANGE = 3.0;
   private static final double MAX_HORIZONTAL_PLACE_RANGE = 4.0;
   private static final double MAX_ACTIVE_HORIZONTAL_REACH = 4.5;
   private static final double MAX_VERTICAL_REACH = 4.5;
   private static final double MAX_TARGET_DAMAGE_RANGE = 4.0;
   private CrystalAura.SequenceState state = CrystalAura.SequenceState.IDLE;
   private PlayerEntity target;
   private BlockPos supportPos;
   private EndCrystalEntity crystal;
   private BlockHitResult placementHit;
   private Vec3d aimPoint;
   private int previousSlot = -1;
   private long stateStartedAt;
   private long lastAttemptAt;
   private boolean basePlacementAttempted;

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         long now = System.currentTimeMillis();
         if (!this.isActiveTargetValid(this.target)) {
            PlayerEntity next = this.findTarget();
            if (next == null) {
               this.finishSequence();
               return;
            }

            this.beginSequence(next);
         }

         if (this.state == CrystalAura.SequenceState.IDLE) {
            this.changeState(CrystalAura.SequenceState.PREPARE);
         }

         switch (this.state) {
            case IDLE:
            default:
               break;
            case PREPARE:
               this.prepareSequence(now);
               break;
            case PLACE_OBSIDIAN:
               this.placeObsidian(now);
               break;
            case PLACE_CRYSTAL:
               this.placeCrystal(now);
               break;
            case WAIT_CRYSTAL:
               this.waitForCrystal(now);
               break;
            case BREAK_CRYSTAL:
               this.breakCrystal(now);
         }
      } else {
         this.clearSequence();
      }
   }

   private void beginSequence(PlayerEntity player) {
      this.finishSequence();
      this.target = player;
      this.changeState(CrystalAura.SequenceState.PREPARE);
   }

   private PlayerEntity findTarget() {
      PlayerEntity closest = null;
      double closestDistance = Double.MAX_VALUE;

      for (PlayerEntity player : mc.world.getPlayers()) {
         if (!FakeLag.isRenderGhost(player) && this.isSelectableTarget(player)) {
            double distance = mc.player.squaredDistanceTo(player);
            if (distance < closestDistance) {
               closestDistance = distance;
               closest = player;
            }
         }
      }

      return closest;
   }

   private boolean isSelectableTarget(PlayerEntity player) {
      if (!this.isActiveTargetValid(player)) {
         return false;
      } else {
         BlockPos self = mc.player.getBlockPos();
         BlockPos other = player.getBlockPos();
         double dx = other.getX() - self.getX();
         double dz = other.getZ() - self.getZ();
         double horizontalDistanceSquared = dx * dx + dz * dz;
         double minimumTargetRange = 2.0;
         double maximumTargetRange = 5.0;
         return horizontalDistanceSquared >= minimumTargetRange * minimumTargetRange && horizontalDistanceSquared <= maximumTargetRange * maximumTargetRange;
      }
   }

   private boolean isActiveTargetValid(PlayerEntity player) {
      return player != null
         && player != mc.player
         && player.isAlive()
         && !player.isRemoved()
         && !Client.get().friendManager().isFriend(player.getName().getString());
   }

   private void prepareSequence(long now) {
      EndCrystalEntity existing = this.findCrystalUnderTarget();
      if (existing != null) {
         this.crystal = existing;
         this.supportPos = BlockPos.ofFloored(existing.getX(), existing.getY() - 1.0, existing.getZ()).toImmutable();
         this.changeState(CrystalAura.SequenceState.BREAK_CRYSTAL);
      } else if (mc.player.getOffHandStack().getItem() != Items.END_CRYSTAL && this.findHotbarSlot(Items.END_CRYSTAL) == -1) {
         this.finishSequence();
      } else {
         this.supportPos = this.findSupportPosition();
         if (this.supportPos == null) {
            if (now - this.stateStartedAt > 900L) {
               this.finishSequence();
            }
         } else {
            this.changeState(this.isCrystalSupport(this.supportPos) ? CrystalAura.SequenceState.PLACE_CRYSTAL : CrystalAura.SequenceState.PLACE_OBSIDIAN);
         }
      }
   }

   private void placeObsidian(long now) {
      if (!this.isTargetInDamageRange(this.supportPos) || !this.isSupportReachable(this.supportPos)) {
         this.supportPos = null;
         this.basePlacementAttempted = false;
         this.changeState(CrystalAura.SequenceState.PREPARE);
      } else if (this.isCrystalSupport(this.supportPos)) {
         this.changeState(CrystalAura.SequenceState.PLACE_CRYSTAL);
      } else if (!this.canReplaceWithObsidian(this.supportPos)) {
         this.supportPos = null;
         this.changeState(CrystalAura.SequenceState.PREPARE);
      } else {
         if (this.placementHit == null) {
            this.placementHit = this.findObsidianHit(this.supportPos);
            if (this.placementHit == null) {
               return;
            }

            this.aimPoint = this.placementHit.getPos();
         }

         if (this.rotateAndReady(this.aimPoint, 3.0F)) {
            if (this.raycast.getValue() && !this.rayHitsBlock(this.placementHit.getBlockPos(), this.aimPoint)) {
               this.placementHit = null;
               this.aimPoint = null;
            } else {
               int slot = this.findHotbarSlot(Items.OBSIDIAN);
               if (slot == -1) {
                  this.finishSequence();
               } else {
                  this.selectSlot(slot);
                  if (!this.placeBlock(this.placementHit, Hand.MAIN_HAND)) {
                     this.finishSequence();
                  } else {
                     this.basePlacementAttempted = true;
                     this.placeCrystalAfterBase(now);
                  }
               }
            }
         }
      }
   }

   private void placeCrystal(long now) {
      if (!this.isTargetInDamageRange(this.supportPos) || !this.isSupportReachable(this.supportPos)) {
         this.supportPos = null;
         this.basePlacementAttempted = false;
         this.changeState(CrystalAura.SequenceState.PREPARE);
      } else if (this.isCrystalSupport(this.supportPos)) {
         EndCrystalEntity existing = this.findCrystalAtSupport(this.supportPos);
         if (existing != null) {
            this.crystal = existing;
            this.changeState(CrystalAura.SequenceState.BREAK_CRYSTAL);
         } else if (mc.world.getBlockState(this.supportPos.up()).isAir()) {
            if (this.placementHit == null) {
               this.placementHit = this.findCrystalHit(this.supportPos);
               if (this.placementHit == null) {
                  return;
               }

               this.aimPoint = this.placementHit.getPos();
            }

            if (this.rotateAndReady(this.aimPoint, 3.0F)) {
               if (this.raycast.getValue() && !this.rayHitsBlock(this.supportPos, this.aimPoint)) {
                  this.placementHit = null;
                  this.aimPoint = null;
               } else {
                  Hand hand = this.getCrystalHand();
                  if (hand == null) {
                     this.finishSequence();
                  } else {
                     this.sendCrystalPlacement(this.placementHit, hand, now);
                  }
               }
            }
         }
      } else if (this.basePlacementAttempted) {
         if (now - this.lastAttemptAt > 1000L) {
            this.finishSequence();
         }
      } else {
         this.supportPos = null;
         this.changeState(CrystalAura.SequenceState.PREPARE);
      }
   }

   private void waitForCrystal(long now) {
      this.crystal = this.findCrystalAtSupport(this.supportPos);
      if (this.crystal != null) {
         this.changeState(CrystalAura.SequenceState.BREAK_CRYSTAL);
      } else if (this.isTargetInDamageRange(this.supportPos) && this.isSupportReachable(this.supportPos)) {
         if (!this.isCrystalSupport(this.supportPos) && this.basePlacementAttempted && now - this.stateStartedAt > 1000L) {
            this.supportPos = null;
            this.basePlacementAttempted = false;
            this.changeState(CrystalAura.SequenceState.PREPARE);
         } else {
            this.spamCrystalPlacement(now);
         }
      } else {
         this.supportPos = null;
         this.basePlacementAttempted = false;
         this.changeState(CrystalAura.SequenceState.PREPARE);
      }
   }

   private void placeCrystalAfterBase(long now) {
      Hand hand = this.getCrystalHand();
      if (hand == null) {
         this.finishSequence();
      } else {
         Vec3d hitPoint = new Vec3d(this.supportPos.getX() + 0.5, this.supportPos.getY() + 1.0, this.supportPos.getZ() + 0.5);
         BlockHitResult crystalHit = new BlockHitResult(hitPoint, Direction.UP, this.supportPos, false);
         this.sendCrystalPlacement(crystalHit, hand, now);
      }
   }

   private void sendCrystalPlacement(BlockHitResult hit, Hand hand, long now) {
      mc.interactionManager.interactBlock(mc.player, hand, hit);
      mc.player.swingHand(hand);
      this.lastAttemptAt = now;
      if (this.state != CrystalAura.SequenceState.WAIT_CRYSTAL) {
         this.changeState(CrystalAura.SequenceState.WAIT_CRYSTAL);
      }
   }

   private void spamCrystalPlacement(long now) {
      Hand hand = this.getCrystalHand();
      if (hand == null) {
         this.finishSequence();
      } else {
         BlockHitResult hit = this.placementHit;
         if (hit == null && this.isCrystalSupport(this.supportPos)) {
            hit = this.findCrystalHit(this.supportPos);
         }

         if (hit == null) {
            Vec3d point = new Vec3d(this.supportPos.getX() + 0.5, this.supportPos.getY() + 1.0, this.supportPos.getZ() + 0.5);
            hit = new BlockHitResult(point, Direction.UP, this.supportPos, false);
         }

         this.placementHit = hit;
         if (!this.isCrystalSupport(this.supportPos) || this.rotateAndReady(hit.getPos(), 3.0F)) {
            if (this.raycast.getValue() && this.isCrystalSupport(this.supportPos) && !this.rayHitsBlock(this.supportPos, hit.getPos())) {
               this.placementHit = null;
            } else {
               this.sendCrystalPlacement(hit, hand, now);
            }
         }
      }
   }

   private boolean placeBlock(BlockHitResult hit, Hand hand) {
      if (hit != null && hand != null && this.supportPos != null && this.canReplaceWithObsidian(this.supportPos)) {
         mc.interactionManager.interactBlock(mc.player, hand, hit);
         mc.player.swingHand(hand);
         return true;
      } else {
         return false;
      }
   }

   private void breakCrystal(long now) {
      if (this.crystal == null || !this.crystal.isAlive() || this.crystal.isRemoved()) {
         this.crystal = null;
         if (this.isActiveTargetValid(this.target)
            && this.isTargetInDamageRange(this.supportPos)
            && this.isSupportReachable(this.supportPos)
            && this.isCrystalSupport(this.supportPos)) {
            this.changeState(CrystalAura.SequenceState.PLACE_CRYSTAL);
         } else {
            this.supportPos = null;
            this.basePlacementAttempted = false;
            this.changeState(CrystalAura.SequenceState.PREPARE);
         }
      } else if (this.isSupportReachable(this.supportPos) && this.isTargetInDamageRange(this.supportPos)) {
         if (now - this.stateStartedAt >= this.breakDelay.getValue().longValue() && now - this.lastAttemptAt >= this.breakDelay.getValue().longValue()) {
            if (this.aimPoint == null || !this.crystal.getBoundingBox().expand(0.02).contains(this.aimPoint)) {
               this.aimPoint = this.nextCrystalAimPoint(this.crystal);
            }

            if (this.rotateAndReady(this.aimPoint, 2.25F) && this.isLookingThroughCrystal(this.crystal)) {
               if (this.raycast.getValue() && !this.hasClearPath(this.aimPoint)) {
                  this.aimPoint = this.nextCrystalAimPoint(this.crystal);
               } else {
                  mc.interactionManager.attackEntity(mc.player, this.crystal);
                  mc.player.swingHand(Hand.MAIN_HAND);
                  this.lastAttemptAt = now;
                  this.aimPoint = this.nextCrystalAimPoint(this.crystal);
               }
            }
         }
      } else {
         this.crystal = null;
         this.supportPos = null;
         this.basePlacementAttempted = false;
         this.changeState(CrystalAura.SequenceState.PREPARE);
      }
   }

   private BlockPos findSupportPosition() {
      BlockPos feet = BlockPos.ofFloored(this.target.getX(), this.target.getBoundingBox().minY + 0.05, this.target.getZ());
      Vec3d velocity = this.target.getVelocity();
      double predictedX = this.target.getX() + velocity.x * 3.0;
      double predictedZ = this.target.getZ() + velocity.z * 3.0;
      BlockPos best = null;
      double bestScore = Double.MAX_VALUE;

      for (int xOffset = -1; xOffset <= 1; xOffset++) {
         for (int zOffset = -1; zOffset <= 1; zOffset++) {
            if (Math.abs(xOffset) + Math.abs(zOffset) <= 1) {
               BlockPos pos = feet.add(xOffset, -1, zOffset);
               boolean existing = this.isCrystalSupport(pos);
               if ((existing || this.canReplaceWithObsidian(pos))
                  && (!existing || mc.world.getBlockState(pos.up()).isAir())
                  && this.isWithinInitialPlaceRange(pos)
                  && this.isSupportReachable(pos)
                  && (existing || this.findObsidianHit(pos) != null)
                  && (!existing || !this.raycast.getValue() || this.findCrystalHit(pos) != null)) {
                  double dx = pos.getX() + 0.5 - predictedX;
                  double dz = pos.getZ() + 0.5 - predictedZ;
                  BlockPos self = mc.player.getBlockPos();
                  double localDx = pos.getX() - self.getX();
                  double localDz = pos.getZ() - self.getZ();
                  double horizontalDistance = Math.hypot(localDx, localDz);
                  double score = dx * dx + dz * dz + (4.0 - horizontalDistance) * 12.0;
                  if (!existing) {
                     score += 0.1;
                  }

                  if (score < bestScore) {
                     bestScore = score;
                     best = pos.toImmutable();
                  }
               }
            }
         }
      }

      return best;
   }

   private boolean isWithinInitialPlaceRange(BlockPos pos) {
      if (pos != null && mc.player != null) {
         BlockPos self = mc.player.getBlockPos();
         double dx = pos.getX() - self.getX();
         double dz = pos.getZ() - self.getZ();
         double distanceSquared = dx * dx + dz * dz;
         return distanceSquared >= 9.0 && distanceSquared <= 16.0;
      } else {
         return false;
      }
   }

   private boolean isSupportReachable(BlockPos pos) {
      if (pos != null && mc.player != null) {
         BlockPos self = mc.player.getBlockPos();
         double dx = pos.getX() - self.getX();
         double dz = pos.getZ() - self.getZ();
         double horizontalSquared = dx * dx + dz * dz;
         double vertical = Math.abs(pos.getY() - mc.player.getY());
         return horizontalSquared <= 20.25 && vertical <= 4.5;
      } else {
         return false;
      }
   }

   private boolean isTargetInDamageRange(BlockPos pos) {
      if (pos != null && this.target != null) {
         double dx = this.target.getX() - (pos.getX() + 0.5);
         double dz = this.target.getZ() - (pos.getZ() + 0.5);
         double vertical = Math.abs(this.target.getBoundingBox().minY - (pos.getY() + 1.0));
         return dx * dx + dz * dz <= 16.0 && vertical <= 4.5;
      } else {
         return false;
      }
   }

   private boolean canReplaceWithObsidian(BlockPos pos) {
      if (pos != null && mc.world.getBlockState(pos).isReplaceable()) {
         if (!mc.world.getBlockState(pos.up()).isAir()) {
            return false;
         } else {
            return !mc.world.getOtherEntities(null, new Box(pos), Entity::isAlive).isEmpty()
               ? false
               : this.findHotbarSlot(Items.OBSIDIAN) != -1;
         }
      } else {
         return false;
      }
   }

   private boolean isCrystalSupport(BlockPos pos) {
      if (pos == null) {
         return false;
      } else {
         BlockState blockState = mc.world.getBlockState(pos);
         return blockState.isOf(Blocks.OBSIDIAN) || blockState.isOf(Blocks.BEDROCK);
      }
   }

   private BlockHitResult findObsidianHit(BlockPos pos) {
      for (Direction direction : PLACE_DIRECTIONS) {
         BlockPos neighbor = pos.offset(direction);
         BlockState blockState = mc.world.getBlockState(neighbor);
         if (!blockState.isAir() && blockState.isSolidBlock(mc.world, neighbor)) {
            Direction clickFace = direction.getOpposite();

            for (int attempt = 0; attempt < 4; attempt++) {
               Vec3d point = this.randomPointOnFace(neighbor, clickFace);
               if (!this.raycast.getValue() || this.rayHitsBlock(neighbor, point)) {
                  return new BlockHitResult(point, clickFace, neighbor, false);
               }
            }
         }
      }

      return null;
   }

   private BlockHitResult findCrystalHit(BlockPos pos) {
      if (this.isBelowSupport(pos)) {
         Vec3d point = this.supportTopAim(pos);
         if (!this.raycast.getValue() || this.rayHitsBlock(pos, point)) {
            return new BlockHitResult(point, Direction.UP, pos, false);
         }
      }

      if (!this.raycast.getValue()) {
         Vec3d point = this.randomPointOnFace(pos, Direction.UP);
         return new BlockHitResult(point, Direction.UP, pos, false);
      } else {
         for (Direction direction : Direction.values()) {
            for (int attempt = 0; attempt < 4; attempt++) {
               Vec3d point = this.randomPointOnFace(pos, direction);
               if (this.blockRaycast(point) instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(pos)) {
                  return new BlockHitResult(blockHit.getPos(), blockHit.getSide(), pos, false);
               }
            }
         }

         return null;
      }
   }

   private boolean isBelowSupport(BlockPos pos) {
      if (pos != null && mc.player != null) {
         int playerFeetY = BlockPos.ofFloored(mc.player.getX(), mc.player.getBoundingBox().minY + 0.05, mc.player.getZ())
            .getY();
         return playerFeetY < pos.getY();
      } else {
         return false;
      }
   }

   private Vec3d supportTopAim(BlockPos pos) {
      double centerX = pos.getX() + 0.5;
      double centerZ = pos.getZ() + 0.5;
      double dx = centerX - mc.player.getX();
      double dz = centerZ - mc.player.getZ();
      double length = Math.hypot(dx, dz);
      double yawOffset = this.random(-0.06, 0.06);
      double offsetX = length <= 0.001 ? 0.0 : -dz / length * yawOffset;
      double offsetZ = length <= 0.001 ? 0.0 : dx / length * yawOffset;
      return new Vec3d(centerX + offsetX, pos.getY() + 1.04, centerZ + offsetZ);
   }

   private EndCrystalEntity findCrystalUnderTarget() {
      for (Entity entity : mc.world.getEntities()) {
         if (entity instanceof EndCrystalEntity endCrystal && endCrystal.isAlive() && !endCrystal.isRemoved()) {
            BlockPos pos = BlockPos.ofFloored(endCrystal.getX(), endCrystal.getY() - 1.0, endCrystal.getZ());
            if (this.isTargetInDamageRange(pos) && this.isSupportReachable(pos)) {
               return endCrystal;
            }
         }
      }

      return null;
   }

   private EndCrystalEntity findCrystalAtSupport(BlockPos pos) {
      if (pos == null) {
         return null;
      } else {
         Vec3d expected = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
         EndCrystalEntity closest = null;
         double closestDistance = Double.MAX_VALUE;

         for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EndCrystalEntity endCrystal && endCrystal.isAlive() && !endCrystal.isRemoved()) {
               Vec3d position = endCrystal.getEntityPos();
               if (!(Math.abs(position.x - expected.x) > 0.35)
                  && !(Math.abs(position.y - expected.y) > 0.75)
                  && !(Math.abs(position.z - expected.z) > 0.35)) {
                  double distance = position.squaredDistanceTo(expected);
                  if (distance < closestDistance) {
                     closestDistance = distance;
                     closest = endCrystal;
                  }
               }
            }
         }

         return closest;
      }
   }

   private boolean rotateAndReady(Vec3d point, float tolerance) {
      if (point == null) {
         return false;
      } else {
         Rotation desired = this.rotationTo(point);
         Rotation current = new Rotation(mc.player);
         float yawDelta = MathHelper.wrapDegrees(desired.getYaw() - current.getYaw());
         float pitchDelta = desired.getPitch() - current.getPitch();
         float yawCap = Math.min(this.rotationSpeed.getValue(), 30.0F);
         float pitchCap = Math.min(this.rotationSpeed.getValue() * 1.5F, 45.0F);
         float yawStep = this.easedRotationStep(yawDelta, yawCap, 0.65F);
         float pitchStep = this.easedRotationStep(pitchDelta, pitchCap, 0.94F);
         Rotation smoothed = new Rotation(current.getYaw() + yawStep, current.getPitch() + pitchStep);
         RotationProcess.update(smoothed, yawCap, pitchCap, 24.0F, 36.0F, 4, 30, false);
         return new Rotation(mc.player).getDelta(desired) <= tolerance;
      }
   }

   private float easedRotationStep(float delta, float cap, float responsiveness) {
      float absolute = Math.abs(delta);
      if (absolute <= 0.08F) {
         return delta;
      } else {
         float eased = Math.max(0.85F, absolute * responsiveness);
         return Math.copySign(Math.min(absolute, Math.min(cap, eased)), delta);
      }
   }

   private Rotation rotationTo(Vec3d point) {
      Vec3d delta = point.subtract(mc.player.getEyePos());
      double horizontal = Math.hypot(delta.x, delta.z);
      float yaw = (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(delta.y, horizontal)));
      return new Rotation(yaw, pitch);
   }

   private Vec3d randomPointInCrystal(EndCrystalEntity endCrystal) {
      Box box = endCrystal.getBoundingBox();
      double scale = this.aimRandomization.getValue().floatValue();
      double xRadius = Math.max(0.04, (box.maxX - box.minX) * 0.5 * scale);
      double yRadius = Math.max(0.04, (box.maxY - box.minY) * 0.5 * scale);
      double zRadius = Math.max(0.04, (box.maxZ - box.minZ) * 0.5 * scale);
      Vec3d center = box.getCenter();
      return new Vec3d(
         this.random(center.x - xRadius, center.x + xRadius),
         this.random(center.y - yRadius, center.y + yRadius),
         this.random(center.z - zRadius, center.z + zRadius)
      );
   }

   private Vec3d nextCrystalAimPoint(EndCrystalEntity endCrystal) {
      if (this.isBelowSupport(this.supportPos)) {
         Box box = endCrystal.getBoundingBox();
         Vec3d top = this.supportTopAim(this.supportPos);
         return new Vec3d(
            MathHelper.clamp(top.x, box.minX + 0.04, box.maxX - 0.04),
            MathHelper.clamp(top.y, box.minY + 0.04, box.maxY - 0.04),
            MathHelper.clamp(top.z, box.minZ + 0.04, box.maxZ - 0.04)
         );
      } else {
         return this.randomPointInCrystal(endCrystal);
      }
   }

   private Vec3d randomPointOnFace(BlockPos pos, Direction face) {
      double spread = 0.28 * this.aimRandomization.getValue().floatValue();
      double x = pos.getX() + 0.5 + face.getOffsetX() * 0.5;
      double y = pos.getY() + 0.5 + face.getOffsetY() * 0.5;
      double z = pos.getZ() + 0.5 + face.getOffsetZ() * 0.5;
      if (face.getOffsetX() == 0) {
         x += this.random(-spread, spread);
      }

      if (face.getOffsetY() == 0) {
         y += this.random(-spread, spread);
      }

      if (face.getOffsetZ() == 0) {
         z += this.random(-spread, spread);
      }

      return new Vec3d(x, y, z);
   }

   private boolean isLookingThroughCrystal(EndCrystalEntity endCrystal) {
      Vec3d eye = mc.player.getEyePos();
      Vec3d direction = RayTraceUtil.getVectorForRotation(mc.player.getPitch(), mc.player.getYaw());
      double rayLength = eye.distanceTo(endCrystal.getBoundingBox().getCenter()) + 1.0;
      Vec3d end = eye.add(direction.multiply(rayLength));
      return endCrystal.getBoundingBox().expand(0.04).raycast(eye, end).isPresent();
   }

   private boolean hasClearPath(Vec3d point) {
      HitResult result = this.blockRaycast(point);
      return result.getType() == Type.MISS
         || result.getPos().squaredDistanceTo(mc.player.getEyePos()) + 0.002 >= point.squaredDistanceTo(mc.player.getEyePos());
   }

   private boolean rayHitsBlock(BlockPos expected, Vec3d point) {
      return this.blockRaycast(point) instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(expected);
   }

   private HitResult blockRaycast(Vec3d point) {
      Vec3d eye = mc.player.getEyePos();
      Vec3d direction = point.subtract(eye);
      Vec3d end = direction.lengthSquared() == 0.0 ? point : point.add(direction.normalize().multiply(0.01));
      return mc.world.raycast(new RaycastContext(eye, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
   }

   private Hand getCrystalHand() {
      if (mc.player.getOffHandStack().getItem() == Items.END_CRYSTAL) {
         return Hand.OFF_HAND;
      } else {
         int slot = this.findHotbarSlot(Items.END_CRYSTAL);
         if (slot == -1) {
            return null;
         } else {
            this.selectSlot(slot);
            return Hand.MAIN_HAND;
         }
      }
   }

   private int findHotbarSlot(Item item) {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.getItem() == item) {
            return slot;
         }
      }

      return -1;
   }

   private void selectSlot(int slot) {
      int selected = mc.player.getInventory().getSelectedSlot();
      if (selected != slot) {
         if (this.previousSlot == -1) {
            this.previousSlot = selected;
         }

         mc.player.getInventory().setSelectedSlot(slot);
         mc.interactionManager.syncSelectedSlot();
      }
   }

   private void restoreSlot() {
      if (this.previousSlot != -1 && mc.player != null && mc.interactionManager != null) {
         mc.player.getInventory().setSelectedSlot(this.previousSlot);
         mc.interactionManager.syncSelectedSlot();
         this.previousSlot = -1;
      }
   }

   private void changeState(CrystalAura.SequenceState next) {
      this.state = next;
      this.stateStartedAt = System.currentTimeMillis();
      this.placementHit = null;
      this.aimPoint = null;
   }

   private void finishSequence() {
      this.restoreSlot();
      this.clearSequence();
   }

   private void clearSequence() {
      this.state = CrystalAura.SequenceState.IDLE;
      this.target = null;
      this.supportPos = null;
      this.crystal = null;
      this.placementHit = null;
      this.aimPoint = null;
      this.stateStartedAt = 0L;
      this.lastAttemptAt = 0L;
      this.previousSlot = -1;
      this.basePlacementAttempted = false;
   }

   private double random(double min, double max) {
      return max <= min ? min : ThreadLocalRandom.current().nextDouble(min, max);
   }

   @Override
   protected void onDisable() {
      this.finishSequence();
   }

   @Environment(EnvType.CLIENT)
   private static enum SequenceState {
      IDLE,
      PREPARE,
      PLACE_OBSIDIAN,
      PLACE_CRYSTAL,
      WAIT_CRYSTAL,
      BREAK_CRYSTAL;
   }
}
