package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.EventMoveInput;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.manager.rotation.FreeLookUtil;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.manager.rotation.RotationProcess;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.aura.RayTraceUtil;
import ru.avdeeeeeva.utils.other.MouseSimulation;
import ru.avdeeeeeva.utils.player.MoveUtil;

@ModuleInfo(
   name = "Safe Anchor",
   desc = "Places anchors, charges them, places leg cover and detonates",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class SafeAnchor extends Module {
   private static SafeAnchor instance;
   private static final int ROTATION_PRIORITY = 35;
   private static final long CYCLE_TIMEOUT = 6000L;
   private static final long RETRY_DELAY = 500L;
   private static final long STALL_REFRESH = 600L;
   private static final long STALL_ABORT = 2500L;
   private static final double[] HIT_SAMPLES = new double[]{0.5, 0.2, 0.8};
   private final BindSetting activationKey = new BindSetting(this, "Activation Key", 1);
   private final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 500.0F, 5.0F);
   private final SliderSetting chargeDelay = new SliderSetting(this, "Charge Delay", 0.0F, 0.0F, 500.0F, 5.0F);
   private final SliderSetting switchSlot = new SliderSetting(this, "Switch Slot", 1.0F, 1.0F, 9.0F, 1.0F);
   private final SliderSetting rotation = new SliderSetting(this, "Rotation", 0.0F, 0.0F, 1.0F, 0.05F);
   private final BooleanSetting autoExplode = new BooleanSetting(this, "Auto Explode", true);
   private boolean activationPending;
   private boolean activationLatched;
   private boolean cycleActive;
   private boolean anchorObserved;
   private boolean rotating;
   private boolean rotationKnown;
   private boolean coverConfirmed;
   private boolean coverNotNeeded;
   private boolean interactedThisTick;
   private BlockHitResult queuedHit;
   private BlockHitResult placementHit;
   private BlockHitResult anchorHit;
   private BlockPos safeTarget;
   private BlockPos chargedAnchor;
   private BlockPos coverPos;
   private Item coverItem;
   private long cycleStartedAt;
   private long lastProgressAt;
   private long lastRefreshAt;
   private long anchorAttemptAt;
   private long coverAttemptAt;
   private long lastChargeAt;
   private long selectedAt;
   private int selectedByMacro = -1;
   private float sentYaw;
   private float sentPitch;

   public SafeAnchor() {
      instance = this;
   }

   public static boolean shouldTakeControl() {
      if (instance == null || !instance.isEnabled() || mc.player == null || mc.world == null || mc.currentScreen != null) {
         return false;
      } else if (!instance.cycleActive && !instance.activationPending) {
         return !instance.activationLatched && instance.activationHeld() ? instance.canStart(instance.currentHit()) : false;
      } else {
         return true;
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      int key = this.activationKey.get();
      if (mc.currentScreen == null && key > 7 && event.getKey() == key && this.activationHeld()) {
         this.queueActivation();
      }
   }

   @EventHandler
   public void onMousePress(MousePressEvent event) {
      int key = this.activationKey.get();
      if (event.getScreen() == null && key >= 0 && key <= 7 && event.getButton() == key && event.getAction() == 1 && !MouseSimulation.isPressed(key)) {
         this.queueActivation();
      }
   }

   private void queueActivation() {
      if (mc.player != null
         && mc.world != null
         && mc.interactionManager != null
         && !this.cycleActive
         && !this.activationPending
         && !DoubleAnchor.isBusy()
         && this.holdingAnchor()) {
         BlockHitResult hit = this.currentHit();
         if (this.canStart(hit)) {
            this.queuedHit = hit;
            this.activationPending = true;
            this.activationLatched = true;
         }
      }
   }

   private BlockHitResult currentHit() {
      return mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !hit.isInsideBlock() ? hit : null;
   }

   private boolean canStart(BlockHitResult hit) {
      if (hit != null && this.holdingAnchor()) {
         if (mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)) {
            return true;
         } else {
            ItemStack stack = mc.player.getMainHandStack();
            if (!stack.isEmpty() && this.findHotbarSlot(Items.GLOWSTONE) != -1) {
               ItemPlacementContext context = new ItemPlacementContext(mc.player, Hand.MAIN_HAND, stack, hit);
               return context.canPlace() && this.canOccupy(context.getBlockPos());
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private boolean canOccupy(BlockPos pos) {
      Box box = new Box(pos);
      return mc.world.isInBuildLimit(pos)
         && mc.world.getWorldBorder().contains(pos)
         && !mc.player.getBoundingBox().intersects(box)
         && mc.world.getOtherEntities(null, box, entity -> !entity.isSpectator()).isEmpty();
   }

   @EventHandler
   public void onPreTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.currentScreen == null) {
         this.interactedThisTick = false;
         boolean held = this.activationHeld();
         if (!held && !this.activationPending) {
            this.activationLatched = false;
         }

         if (!DoubleAnchor.isBusy()) {
            long now = System.currentTimeMillis();
            if (!this.cycleActive) {
               if (!this.activationPending && held && !this.activationLatched) {
                  this.queueActivation();
               }

               if (!this.activationPending) {
                  return;
               }

               BlockHitResult hit = this.queuedHit;
               this.activationPending = false;
               this.queuedHit = null;
               if (!this.startCycle(hit, now)) {
                  return;
               }
            }

            this.suppressUse();
            if (now - this.cycleStartedAt <= 6000L && now - this.lastProgressAt <= 2500L) {
               if (now - this.lastProgressAt > 600L && now - this.lastRefreshAt > 600L) {
                  this.lastRefreshAt = now;
                  this.placementHit = null;
                  this.anchorHit = null;
                  this.anchorAttemptAt = 0L;
               }

               BlockState state = mc.world.getBlockState(this.safeTarget);
               if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
                  this.anchorObserved = true;
                  BlockHitResult visible = this.findBlockHit(this.safeTarget);
                  if (visible != null) {
                     this.anchorHit = visible;
                  }

                  if (this.anchorHit != null) {
                     this.processAnchor(this.anchorHit, state, now);
                  }
               } else if (this.anchorObserved) {
                  this.completeCycle();
               } else {
                  this.placeAnchor(now);
               }
            } else {
               this.completeCycle();
            }
         }
      } else {
         this.reset();
      }
   }

   private boolean startCycle(BlockHitResult hit, long now) {
      if (hit != null && this.holdingAnchor()) {
         this.clearTarget();
         BlockState state = mc.world.getBlockState(hit.getBlockPos());
         if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
            this.safeTarget = hit.getBlockPos().toImmutable();
            this.anchorHit = hit;
            this.anchorObserved = true;
         } else {
            ItemStack stack = this.hotbarStack(Items.RESPAWN_ANCHOR);
            if (stack.isEmpty()) {
               return false;
            }

            ItemPlacementContext context = new ItemPlacementContext(mc.player, Hand.MAIN_HAND, stack, hit);
            BlockPos pos = context.getBlockPos().toImmutable();
            BlockState targetState = mc.world.getBlockState(pos);
            if (targetState.isOf(Blocks.RESPAWN_ANCHOR)) {
               this.safeTarget = pos;
               this.anchorHit = this.findBlockHit(pos);
               this.anchorObserved = true;
            } else {
               if (!context.canPlace() || !this.canOccupy(pos)) {
                  return false;
               }

               this.safeTarget = pos;
               this.placementHit = hit;
            }
         }

         this.cycleStartedAt = now;
         this.lastProgressAt = now;
         this.lastRefreshAt = now;
         this.cycleActive = true;
         this.activationLatched = true;
         return true;
      } else {
         return false;
      }
   }

   private boolean placeAnchor(long now) {
      if (this.anchorAttemptAt != 0L && now - this.anchorAttemptAt < 500L) {
         return false;
      } else if (!this.ensureItem(Items.RESPAWN_ANCHOR, now)) {
         return false;
      } else {
         if (!this.placesAt(this.placementHit, this.safeTarget, Items.RESPAWN_ANCHOR)) {
            this.placementHit = this.findPlacementHit(this.safeTarget, Items.RESPAWN_ANCHOR);
         }

         if (this.placementHit == null) {
            return false;
         } else {
            BlockHitResult hit = this.aimAndRaycast(this.placementHit);
            if (hit == null || !this.placesAt(hit, this.safeTarget, Items.RESPAWN_ANCHOR) || !this.canOccupy(this.safeTarget)) {
               return false;
            } else if (!this.interact(hit)) {
               return false;
            } else {
               this.anchorAttemptAt = now;
               return mc.world.getBlockState(this.safeTarget).isOf(Blocks.RESPAWN_ANCHOR);
            }
         }
      }
   }

   private void processAnchor(BlockHitResult hit, BlockState state, long now) {
      BlockPos pos = this.safeTarget;
      if ((Integer)state.get(RespawnAnchorBlock.CHARGES) == 0) {
         if ((!pos.equals(this.chargedAnchor) || now - this.lastChargeAt >= 500L)
            && now - this.lastChargeAt >= Math.round(this.chargeDelay.getValue())
            && this.ensureItem(Items.GLOWSTONE, now)) {
            BlockHitResult chargeHit = this.aimAndRaycast(hit);
            if (chargeHit != null && this.interact(chargeHit)) {
               this.chargedAnchor = pos;
               this.lastChargeAt = now;
            }
         }
      } else if (this.prepareCover(pos, now)) {
         int slot = Math.round(this.switchSlot.getValue()) - 1;
         if (this.ensureSlot(slot, now)) {
            if (!this.autoExplode.getValue()) {
               this.completeCycle();
            } else if ((this.coverNotNeeded || this.coverConfirmed && this.isCoverPresent() && this.blocksBlast(pos, this.coverPos))
               && !mc.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               BlockHitResult detonationHit = this.aimForDetonation(hit);
               if (detonationHit != null && this.interact(detonationHit)) {
                  this.completeCycle();
               }
            }
         }
      }
   }

   private boolean interact(BlockHitResult hit) {
      if (this.interactedThisTick) {
         return false;
      } else {
         this.interactedThisTick = true;
         ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
         if (!result.isAccepted()) {
            return false;
         } else {
            mc.player.swingHand(Hand.MAIN_HAND);
            this.lastProgressAt = System.currentTimeMillis();
            return true;
         }
      }
   }

   private void suppressUse() {
      MouseSimulation.suppressUseFor(75L);
      mc.options.useKey.setPressed(false);
   }

   private boolean prepareCover(BlockPos anchor, long now) {
      if (Math.abs(anchor.getY() - mc.player.getBlockPos().getY()) >= 1) {
         this.coverPos = null;
         this.coverItem = null;
         this.coverAttemptAt = 0L;
         this.coverConfirmed = false;
         this.coverNotNeeded = true;
         return true;
      } else {
         this.coverNotNeeded = false;
         BlockPos existing = this.findExistingLegCover(anchor);
         if (existing != null) {
            this.coverPos = existing;
            this.coverItem = null;
            this.coverAttemptAt = 0L;
            this.coverConfirmed = true;
            return true;
         } else {
            if (this.coverPos != null && (!this.blocksBlast(anchor, this.coverPos) || this.coverConfirmed && !this.isCoverPresent())) {
               this.clearCover();
            }

            if (this.coverPos != null && this.coverAttemptAt != 0L) {
               if (this.isCoverPresent()) {
                  this.coverConfirmed = true;
                  return true;
               }

               if (now - this.coverAttemptAt < 500L) {
                  return false;
               }

               this.clearCover();
            }

            if (this.coverPos == null) {
               this.coverItem = this.findHotbarSlot(Items.GLOWSTONE) != -1
                  ? Items.GLOWSTONE
                  : (this.findHotbarSlot(Items.OBSIDIAN) != -1 ? Items.OBSIDIAN : null);
               if (this.coverItem == null) {
                  return false;
               }

               BlockPos feet = mc.player.getBlockPos();
               double closest = Double.MAX_VALUE;

               for (int dx = -2; dx <= 2; dx++) {
                  for (int dz = -2; dz <= 2; dz++) {
                     int distance = Math.abs(dx) + Math.abs(dz);
                     if (distance >= 1 && distance <= 2) {
                        BlockPos candidate = feet.add(dx, 0, dz);
                        if (this.blocksBlast(anchor, candidate) && this.canPlaceCover(candidate) && this.findPlacementHit(candidate, this.coverItem) != null) {
                           double squared = candidate.toCenterPos().squaredDistanceTo(mc.player.getEntityPos());
                           if (!(squared >= closest)) {
                              closest = squared;
                              this.coverPos = candidate;
                              this.coverConfirmed = false;
                           }
                        }
                     }
                  }
               }
            }

            if (this.coverPos == null) {
               return false;
            } else if (!this.canPlaceCover(this.coverPos)) {
               this.clearCover();
               return false;
            } else if (!this.ensureItem(this.coverItem, now)) {
               return false;
            } else {
               BlockHitResult desired = this.findPlacementHit(this.coverPos, this.coverItem);
               if (desired == null) {
                  return false;
               } else {
                  BlockHitResult hit = this.aimAndRaycast(desired);
                  if (hit == null || !this.placesAt(hit, this.coverPos, this.coverItem) || !this.canPlaceCover(this.coverPos)) {
                     return false;
                  } else if (!this.interact(hit)) {
                     this.clearCover();
                     return false;
                  } else {
                     this.coverAttemptAt = now;
                     this.coverConfirmed = this.isCoverPresent();
                     return false;
                  }
               }
            }
         }
      }
   }

   private void clearCover() {
      this.coverPos = null;
      this.coverItem = null;
      this.coverAttemptAt = 0L;
      this.coverConfirmed = false;
   }

   private boolean canReplace(BlockPos pos, Item item) {
      ItemStack stack = this.hotbarStack(item);
      if (stack.isEmpty()) {
         return false;
      } else {
         BlockHitResult hit = new BlockHitResult(pos.toCenterPos().add(0.0, 0.5, 0.0), Direction.UP, pos, false);
         ItemPlacementContext context = new ItemPlacementContext(mc.player, Hand.MAIN_HAND, stack, hit);
         return mc.world.getBlockState(pos).canReplace(context);
      }
   }

   private boolean canPlaceCover(BlockPos pos) {
      return this.coverItem != null && this.canOccupy(pos) && this.canReplace(pos, this.coverItem);
   }

   private boolean isCoverPresent() {
      return this.coverPos != null && this.isProtectiveCover(this.coverPos, mc.world.getBlockState(this.coverPos));
   }

   private BlockPos findExistingLegCover(BlockPos anchor) {
      BlockPos feet = mc.player.getBlockPos();
      BlockPos best = null;
      double closest = Double.MAX_VALUE;

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            int distance = Math.abs(dx) + Math.abs(dz);
            if (distance >= 1 && distance <= 2) {
               BlockPos candidate = feet.add(dx, 0, dz);
               if (this.blocksBlast(anchor, candidate) && this.isProtectiveCover(candidate, mc.world.getBlockState(candidate))) {
                  double squared = candidate.toCenterPos().squaredDistanceTo(mc.player.getEntityPos());
                  if (!(squared >= closest)) {
                     closest = squared;
                     best = candidate;
                  }
               }
            }
         }
      }

      return best;
   }

   private boolean isProtectiveCover(BlockPos pos, BlockState state) {
      if (!state.isAir() && !state.isReplaceable() && !state.isOf(Blocks.RESPAWN_ANCHOR)) {
         VoxelShape shape = state.getCollisionShape(mc.world, pos);
         if (shape.isEmpty()) {
            return false;
         } else {
            Box bounds = shape.getBoundingBox();
            return bounds.getLengthX() >= 0.9 && bounds.getLengthY() >= 0.9 && bounds.getLengthZ() >= 0.9;
         }
      } else {
         return false;
      }
   }

   private boolean blocksBlast(BlockPos anchor, BlockPos cover) {
      if (cover != null && !anchor.equals(cover)) {
         Vec3d source = anchor.toCenterPos();
         Vec3d body = mc.player.getEntityPos().add(0.0, 0.5, 0.0);
         Box box = new Box(cover);
         return !box.intersects(mc.player.getBoundingBox()) && !box.contains(source) && box.raycast(source, body).isPresent();
      } else {
         return false;
      }
   }

   private boolean placesAt(BlockHitResult hit, BlockPos pos, Item item) {
      if (hit != null && pos != null && hit.getType() == Type.BLOCK && !hit.isInsideBlock()) {
         ItemStack stack = this.hotbarStack(item);
         if (stack.isEmpty()) {
            return false;
         } else {
            ItemPlacementContext context = new ItemPlacementContext(mc.player, Hand.MAIN_HAND, stack, hit);
            return context.getBlockPos().equals(pos) && context.canPlace();
         }
      } else {
         return false;
      }
   }

   private BlockHitResult findPlacementHit(BlockPos pos, Item item) {
      if (!this.canReplace(pos, item)) {
         return null;
      } else {
         for (Direction direction : Direction.values()) {
            BlockPos support = pos.offset(direction);
            BlockState state = mc.world.getBlockState(support);
            if (state.isSolidBlock(mc.world, support)
               && !state.hasBlockEntity()
               && !state.isOf(Blocks.RESPAWN_ANCHOR)
               && !state.isOf(Blocks.CRAFTING_TABLE)) {
               BlockHitResult hit = this.findFaceHit(support, direction.getOpposite());
               if (hit != null && this.placesAt(hit, pos, item)) {
                  return hit;
               }
            }
         }

         for (Direction face : Direction.values()) {
            BlockHitResult hit = this.findFaceHit(pos, face);
            if (hit != null && this.placesAt(hit, pos, item)) {
               return hit;
            }
         }

         return null;
      }
   }

   private BlockHitResult findBlockHit(BlockPos pos) {
      BlockHitResult current = this.lookRaycast(mc.player.getPitch(), mc.player.getYaw());
      if (current.getType() == Type.BLOCK && !current.isInsideBlock() && current.getBlockPos().equals(pos)) {
         return current;
      } else {
         for (Direction face : Direction.values()) {
            BlockHitResult hit = this.findFaceHit(pos, face);
            if (hit != null) {
               return hit;
            }
         }

         return null;
      }
   }

   private BlockHitResult findFaceHit(BlockPos pos, Direction face) {
      Vec3d eye = mc.player.getEyePos();
      double reach = mc.player.getBlockInteractionRange();
      VoxelShape shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
      if (shape.isEmpty()) {
         return null;
      } else {
         for (Box bounds : shape.getBoundingBoxes()) {
            for (double a : HIT_SAMPLES) {
               for (double b : HIT_SAMPLES) {
                  Vec3d point = switch (face.getAxis()) {
                     case X -> new Vec3d(
                        pos.getX() + (face == Direction.EAST ? bounds.maxX : bounds.minX),
                        pos.getY() + MathHelper.lerp(a, bounds.minY, bounds.maxY),
                        pos.getZ() + MathHelper.lerp(b, bounds.minZ, bounds.maxZ)
                     );
                     case Y -> new Vec3d(
                        pos.getX() + MathHelper.lerp(a, bounds.minX, bounds.maxX),
                        pos.getY() + (face == Direction.UP ? bounds.maxY : bounds.minY),
                        pos.getZ() + MathHelper.lerp(b, bounds.minZ, bounds.maxZ)
                     );
                     case Z -> new Vec3d(
                        pos.getX() + MathHelper.lerp(a, bounds.minX, bounds.maxX),
                        pos.getY() + MathHelper.lerp(b, bounds.minY, bounds.maxY),
                        pos.getZ() + (face == Direction.SOUTH ? bounds.maxZ : bounds.minZ)
                     );
                     default -> throw new MatchException(null, null);
                  };
                  if (!(eye.squaredDistanceTo(point) > reach * reach)) {
                     Vec3d end = point.add(point.subtract(eye).normalize().multiply(0.001));
                     BlockHitResult hit = this.raycast(eye, end);
                     if (hit.getType() == Type.BLOCK && !hit.isInsideBlock() && hit.getBlockPos().equals(pos) && hit.getSide() == face) {
                        return hit;
                     }
                  }
               }
            }
         }

         return null;
      }
   }

   private BlockHitResult aimAndRaycast(BlockHitResult desired) {
      if (desired != null && RotationProcess.currentPriority <= 35) {
         BlockHitResult current = this.lookRaycast(mc.player.getPitch(), mc.player.getYaw());
         if (this.rotationKnown) {
            BlockHitResult sent = this.lookRaycast(this.sentPitch, this.sentYaw);
            if (this.sameFace(current, desired) && this.sameFace(sent, desired)) {
               this.updateRotation(new Rotation(mc.player));
               return current;
            }
         }

         this.updateRotation(this.rotationTo(desired.getPos()));
         return null;
      } else {
         return null;
      }
   }

   private void updateRotation(Rotation target) {
      this.rotating = true;
      float value = this.rotation.getValue();
      RotationProcess.update(
         target,
         MathHelper.lerp(value, 180.0F, 65.0F),
         MathHelper.lerp(value, 180.0F, 70.0F),
         MathHelper.lerp(value, 180.0F, 50.0F),
         MathHelper.lerp(value, 180.0F, 55.0F),
         1,
         35,
         false
      );
   }

   private Rotation rotationTo(Vec3d point) {
      Vec3d delta = point.subtract(mc.player.getEyePos());
      return new Rotation(
         (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0),
         (float)(-Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))))
      );
   }

   private BlockHitResult aimForDetonation(BlockHitResult desired) {
      if (RotationProcess.currentPriority > 35) {
         return null;
      } else {
         BlockHitResult visible = this.aimAndRaycast(desired);
         if (visible != null) {
            return visible;
         } else if (!this.coverNotNeeded && this.coverConfirmed && this.coverPos != null && this.isCoverPresent()) {
            double reach = mc.player.getBlockInteractionRange();
            if (mc.player.getEyePos().squaredDistanceTo(desired.getPos()) > reach * reach) {
               return null;
            } else {
               Rotation target = this.rotationTo(desired.getPos());
               return this.rotationKnown
                     && !(new Rotation(mc.player).getDelta(target) > 1.5F)
                     && !(new Rotation(this.sentYaw, this.sentPitch).getDelta(target) > 2.5F)
                  ? desired
                  : null;
            }
         } else {
            return null;
         }
      }
   }

   private boolean sameFace(BlockHitResult hit, BlockHitResult desired) {
      return hit.getType() == Type.BLOCK
         && !hit.isInsideBlock()
         && hit.getBlockPos().equals(desired.getBlockPos())
         && hit.getSide() == desired.getSide();
   }

   private BlockHitResult lookRaycast(float pitch, float yaw) {
      Vec3d eye = mc.player.getEyePos();
      return this.raycast(eye, eye.add(RayTraceUtil.getVectorForRotation(pitch, yaw).multiply(mc.player.getBlockInteractionRange())));
   }

   private BlockHitResult raycast(Vec3d start, Vec3d end) {
      return mc.world.raycast(new RaycastContext(start, end, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
   }

   @EventHandler(
      priority = -500
   )
   public void onPacket(EventPacket event) {
      if (!event.isCancelled()) {
         if (event.isSend()) {
            if (event.getPacket() instanceof PlayerMoveC2SPacket move && mc.player != null && move.changesLook()) {
               this.sentYaw = move.getYaw(mc.player.getYaw());
               this.sentPitch = move.getPitch(mc.player.getPitch());
               this.rotationKnown = true;
            }
         } else if (event.getPacket() instanceof BlockUpdateS2CPacket update) {
            this.confirmCover(update.getPos(), update.getState());
         } else if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket update) {
            update.visitUpdates(this::confirmCover);
         }
      }
   }

   private void confirmCover(BlockPos position, BlockState state) {
      BlockPos pos = position.toImmutable();
      ClientWorld world = mc.world;
      mc.execute(() -> {
         if (this.isEnabled() && world != null && mc.world == world && this.coverPos != null && this.coverPos.equals(pos)) {
            this.coverConfirmed = this.isProtectiveCover(pos, state);
         }
      });
   }

   @EventHandler
   public void onMoveInput(EventMoveInput event) {
      if (this.rotating && mc.player != null && RotationProcess.currentPriority == 35 && RotationProcess.currentTask == RotationProcess.RotationTask.AIM) {
         MoveUtil.fixMovement(event, mc.player.getYaw(), FreeLookUtil.viewYaw());
      }
   }

   private boolean ensureItem(Item item, long now) {
      if (item == null) {
         return false;
      } else if (mc.player.getMainHandStack().isOf(item)) {
         return this.switchSettled(now);
      } else {
         int slot = this.findHotbarSlot(item);
         if (slot == -1) {
            return false;
         } else {
            this.selectSlot(slot, now);
            return this.delay.getValue() <= 0.0F;
         }
      }
   }

   private boolean ensureSlot(int slot, long now) {
      if (slot >= 0 && slot <= 8) {
         if (mc.player.getInventory().getSelectedSlot() == slot) {
            return this.switchSettled(now);
         } else {
            this.selectSlot(slot, now);
            return this.delay.getValue() <= 0.0F;
         }
      } else {
         return false;
      }
   }

   private boolean switchSettled(long now) {
      int selected = mc.player.getInventory().getSelectedSlot();
      return selected != this.selectedByMacro || now - this.selectedAt >= Math.round(this.delay.getValue());
   }

   private void selectSlot(int slot, long now) {
      if (slot >= 0 && slot <= 8 && mc.player.getInventory().getSelectedSlot() != slot) {
         mc.player.getInventory().setSelectedSlot(slot);
         mc.interactionManager.syncSelectedSlot();
         this.selectedByMacro = slot;
         this.selectedAt = now;
      }
   }

   private ItemStack hotbarStack(Item item) {
      if (item == null) {
         return ItemStack.EMPTY;
      } else {
         int slot = this.findHotbarSlot(item);
         return slot == -1 ? ItemStack.EMPTY : mc.player.getInventory().getStack(slot);
      }
   }

   private int findHotbarSlot(Item item) {
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getStack(slot).isOf(item)) {
            return slot;
         }
      }

      return -1;
   }

   private boolean holdingAnchor() {
      return mc.player != null && mc.player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR);
   }

   private boolean activationHeld() {
      int key = this.activationKey.get();
      if (key < 0) {
         return false;
      } else {
         return key <= 7 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key) == 1 : InputUtil.isKeyPressed(mc.getWindow(), key);
      }
   }

   private void clearTarget() {
      this.safeTarget = null;
      this.placementHit = null;
      this.anchorHit = null;
      this.anchorObserved = false;
      this.anchorAttemptAt = 0L;
      this.chargedAnchor = null;
      this.coverNotNeeded = false;
      this.clearCover();
      if (this.rotating && RotationProcess.currentPriority == 35) {
         RotationProcess.currentTask = RotationProcess.RotationTask.RESET;
      }

      this.rotating = false;
   }

   private void completeCycle() {
      this.cycleActive = false;
      this.activationPending = false;
      this.queuedHit = null;
      this.cycleStartedAt = 0L;
      this.activationLatched = mc.player != null && this.activationHeld();
      this.clearTarget();
   }

   private void reset() {
      this.cycleActive = false;
      this.activationPending = false;
      this.activationLatched = false;
      this.queuedHit = null;
      this.cycleStartedAt = 0L;
      this.lastChargeAt = 0L;
      this.selectedAt = 0L;
      this.selectedByMacro = -1;
      this.interactedThisTick = false;
      this.rotationKnown = false;
      this.sentYaw = 0.0F;
      this.sentPitch = 0.0F;
      this.clearTarget();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.reset();
   }

   @Override
   protected void onEnable() {
      this.reset();
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.reset();
      super.onDisable();
   }
}
