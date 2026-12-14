package ru.avdeeeeeva.module.impl.donut;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.BlockHitResult;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Spawner Protect",
   category = Category.DONUT,
   subcategory = Subcategory.TOOLS,
   desc = "Protects your spawners."
)
@Environment(EnvType.CLIENT)
public class SpawnerProtect extends Module {
   private static final int SPAWNER_DETECT_RANGE = 50;
   private static final double ROTATION_RANDOM_RANGE = 1.5;
   private static final double POSITION_TOLERANCE = 5.0;
   public final SliderSetting breakDelay = new SliderSetting(this, "Break Delay", 2.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting rotationSpeed = new SliderSetting(this, "Rotation Speed", 22.5F, 1.0F, 90.0F, 0.5F);
   public final SliderSetting depositDelay = new SliderSetting(this, "Deposit Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final StringSetting webhookUrl = new StringSetting(this, "Webhook URL", "");
   private SpawnerProtect.State currentState = SpawnerProtect.State.AWAITING_RECALIBRATION;
   private String detectedPlayer = "";
   private long detectionTime = 0L;
   private boolean itemsDepositedSuccessfully = false;
   private int tickCounter = 0;
   private int lastProcessedSlot = -1;
   private boolean sneaking = false;
   private BlockPos currentTarget = null;
   private int confirmDelay = 0;
   private boolean waiting = false;
   private boolean isMining = false;
   private BlockPos targetChest = null;
   private BlockPos lastMinedPos = null;
   private int chestOpenAttempts = 0;
   private int breakDelayTimer = 0;
   private int depositTimer = 0;
   private boolean isAttackKeyHeld = false;
   private int spawnersTransferred = 0;
   private int spawnersMined = 0;
   private double randomYawOffset = 0.0;
   private double randomPitchOffset = 0.0;
   private boolean positionTracked = false;
   private Vec3d startPosition = null;
   private final Set<BlockPos> spawnerCache = new HashSet<>();
   private final Set<BlockPos> detectedBlocks = ConcurrentHashMap.newKeySet();

   @Override
   protected void onEnable() {
      this.detectedBlocks.clear();
      this.resetState();
      if (mc.player != null) {
         this.currentState = SpawnerProtect.State.AWAITING_RECALIBRATION;
         this.sendMsg("§8[§6SP§8] §eSpawnerProtect activated. Calibrating position... Stand at your base.");
      }

      this.sendMsg("§8[§6SP§8] §cEnsure your inventory is empty except for a silk touch pickaxe and an ender chest nearby!");
   }

   @Override
   protected void onDisable() {
      this.releaseAllKeys();
      this.spawnerCache.clear();
      this.sendMsg("§8[§6SP§8] §eSpawnerProtect deactivated.");
   }

   private void resetState() {
      this.currentState = SpawnerProtect.State.AWAITING_RECALIBRATION;
      this.detectedPlayer = "";
      this.detectionTime = 0L;
      this.itemsDepositedSuccessfully = false;
      this.tickCounter = 0;
      this.lastProcessedSlot = -1;
      this.setSneaking(false);
      this.currentTarget = null;
      this.confirmDelay = 0;
      this.waiting = false;
      this.isMining = false;
      this.targetChest = null;
      this.lastMinedPos = null;
      this.chestOpenAttempts = 0;
      this.breakDelayTimer = 0;
      this.depositTimer = 0;
      this.isAttackKeyHeld = false;
      this.spawnersTransferred = 0;
      this.spawnersMined = 0;
      this.randomYawOffset = 0.0;
      this.randomPitchOffset = 0.0;
      this.positionTracked = false;
      this.startPosition = null;
      this.spawnerCache.clear();
      this.releaseAllKeys();
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (mc.player != null && mc.world != null && this.currentState == SpawnerProtect.State.IDLE) {
         BlockState state = event.getState();
         BlockState oldState = event.getOldState();
         BlockPos pos = event.getPos();
         if (state.isAir() && oldState != null && (oldState.isOf(Blocks.STONE) || oldState.isOf(Blocks.DEEPSLATE))) {
            this.detectedPlayer = "BLOCK_BREAK";
            this.detectionTime = System.currentTimeMillis();
            this.detectedBlocks.add(pos.toImmutable());
            String blockName = oldState.getBlock().getName().getString();
            this.sendMsg(
               String.format("§8[§6SP§8] §cBroken block detected: %s at [%d, %d, %d]", blockName, pos.getX(), pos.getY(), pos.getZ())
            );
            this.currentState = SpawnerProtect.State.GOING_TO_SPAWNERS;
            this.setSneaking(true);
            this.sendMsg("§8[§6SP§8] §eStarting protection sequence due to broken block...");
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         this.tickCounter++;
         Vec3d currentPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
         this.updateSpawnerCache();
         if (this.currentState == SpawnerProtect.State.AWAITING_RECALIBRATION) {
            if (this.tickCounter >= 10) {
               this.startPosition = currentPos;
               this.positionTracked = true;
               this.currentState = SpawnerProtect.State.IDLE;
               this.sendMsg("§8[§6SP§8] §aBase position calibrated.");
               this.sendMsg("§8[§6SP§8] §aSpawnerProtect now ACTIVE and monitoring for broken blocks!");
            } else if (this.tickCounter == 1) {
               this.sendMsg("§8[§6SP§8] §eCalibrating position...");
            }
         } else if (this.positionTracked && this.startPosition != null) {
            double dist = currentPos.distanceTo(this.startPosition);
            if (dist > 5.0) {
               if (this.currentState == SpawnerProtect.State.IDLE) {
                  this.currentState = SpawnerProtect.State.POSITION_DISPLACED;
                  this.sendMsg(String.format("§8[§6SP§8] §eLeft protected zone (%.1fm away). Paused until return.", dist));
               }
            } else if (this.currentState == SpawnerProtect.State.POSITION_DISPLACED) {
               this.currentState = SpawnerProtect.State.IDLE;
               this.sendMsg("§8[§6SP§8] §aReturned to protected zone. Protection RESUMED.");
            }

            switch (this.currentState) {
               case IDLE:
               case AWAITING_RECALIBRATION:
               default:
                  break;
               case GOING_TO_SPAWNERS:
               case MINING_SPAWNER:
                  this.handleGoingToSpawners();
                  break;
               case GOING_TO_CHEST:
                  this.handleGoingToChest();
                  break;
               case OPENING_CHEST:
                  this.handleOpeningChest();
                  break;
               case DEPOSITING_ITEMS:
                  this.handleDepositingItems();
                  break;
               case DISCONNECTING:
                  this.handleDisconnecting();
                  break;
               case POSITION_DISPLACED:
                  this.releaseAllKeys();
            }
         } else {
            this.currentState = SpawnerProtect.State.AWAITING_RECALIBRATION;
            this.tickCounter = 0;
            this.sendMsg("§8[§6SP§8] §cPosition lost. Recalibrating...");
         }
      }
   }

   private void updateSpawnerCache() {
      if (mc.world != null && mc.player != null && this.tickCounter % 20 == 0) {
         this.spawnerCache.clear();
         BlockPos playerPos = mc.player.getBlockPos();
         int range = 50;

         for (int x = -range; x <= range; x++) {
            for (int y = -range; y <= range; y++) {
               for (int z = -range; z <= range; z++) {
                  BlockPos pos = playerPos.add(x, y, z);
                  if (mc.world.getBlockState(pos).isOf(Blocks.SPAWNER)) {
                     this.spawnerCache.add(pos.toImmutable());
                  }
               }
            }
         }
      }
   }

   private void handleGoingToSpawners() {
      if (!this.isMining && this.currentTarget == null) {
         this.currentTarget = this.findNearestSpawner();
         if (this.currentTarget == null && !this.waiting) {
            this.waiting = true;
            this.confirmDelay = 0;
            this.sendMsg("§8[§6SP§8] §eNo spawners found, waiting to confirm...");
         } else if (this.currentTarget != null) {
            this.sendMsg("§8[§6SP§8] §aTargeting spawner.");
            this.updateRandomRotation();
            this.currentState = SpawnerProtect.State.GOING_TO_SPAWNERS;
         }
      } else if (this.currentTarget != null) {
         double distanceToSpawner = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ())
            .distanceTo(Vec3d.ofCenter(this.currentTarget));
         if (distanceToSpawner > 4.5 && this.currentState == SpawnerProtect.State.GOING_TO_SPAWNERS) {
            this.moveTowardsBlock(this.currentTarget);
         } else {
            if (this.currentState == SpawnerProtect.State.GOING_TO_SPAWNERS) {
               this.currentState = SpawnerProtect.State.MINING_SPAWNER;
               this.breakDelayTimer = 0;
               this.releaseMovementKeys();
            }

            if (this.currentState == SpawnerProtect.State.MINING_SPAWNER && !this.isMining) {
               this.lookAtBlock(this.currentTarget);
               if (this.breakDelayTimer < (int)this.breakDelay.getValue().floatValue()) {
                  this.breakDelayTimer++;
               } else {
                  this.stopBreaking();
                  this.isMining = true;
                  this.sendMsg("§8[§6SP§8] §aInitiating mining of spawner.");
                  if (mc.interactionManager != null) {
                     mc.interactionManager.attackBlock(this.currentTarget, Direction.UP);
                  }
               }
            }
         }
      }

      if (this.currentState == SpawnerProtect.State.MINING_SPAWNER && this.isMining && this.currentTarget != null) {
         this.lookAtBlock(this.currentTarget);
         this.breakBlock(this.currentTarget);
         if (mc.world.getBlockState(this.currentTarget).isAir()) {
            this.sendMsg("§8[§6SP§8] §aSpawner mined!");
            this.spawnersMined++;
            this.lastMinedPos = this.currentTarget;
            this.updateRandomRotation();
            this.stopBreaking();
            this.isMining = false;
            this.currentTarget = null;
            this.sendMsg("§8[§6SP§8] §eChecking for next spawner immediately...");
            this.currentState = SpawnerProtect.State.GOING_TO_SPAWNERS;
         }
      }

      if (this.waiting) {
         this.handleWaitingForSpawners();
      }
   }

   private void handleWaitingForSpawners() {
      BlockPos foundSpawner = this.findNearestSpawner();
      if (foundSpawner != null) {
         this.waiting = false;
         this.currentTarget = foundSpawner;
         this.currentState = SpawnerProtect.State.GOING_TO_SPAWNERS;
         this.sendMsg("§8[§6SP§8] §aFound spawner.");
      } else {
         this.confirmDelay++;
         if (this.confirmDelay >= 5) {
            this.stopBreaking();
            this.isMining = false;
            this.setSneaking(false);
            this.updateRandomRotation();
            this.currentState = SpawnerProtect.State.GOING_TO_CHEST;
            this.sendMsg("§8[§6SP§8] §eAll spawners mined. Moving to ender chest...");
         }
      }
   }

   private BlockPos findNearestSpawner() {
      if (!this.spawnerCache.isEmpty() && mc.player != null) {
         BlockPos nearest = null;
         double nearestDistance = Double.MAX_VALUE;
         Vec3d playerPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());

         for (BlockPos pos : this.spawnerCache) {
            double distance = pos.getSquaredDistance(playerPos);
            if (distance < nearestDistance) {
               nearestDistance = distance;
               nearest = pos;
            }
         }

         return nearest;
      } else {
         return null;
      }
   }

   private void lookAtBlock(BlockPos pos) {
      if (mc.player != null) {
         Vec3d targetPos = Vec3d.ofCenter(pos);
         Vec3d playerPos = mc.player.getEyePos();
         Vec3d direction = targetPos.subtract(playerPos).normalize();
         double targetYaw = Math.toDegrees(Math.atan2(-direction.x, direction.z)) + this.randomYawOffset;
         double targetPitch = Math.toDegrees(-Math.asin(direction.y)) + this.randomPitchOffset;
         float currentYaw = MathHelper.wrapDegrees(mc.player.getYaw());
         float currentPitch = mc.player.getPitch();
         float yawDiff = MathHelper.wrapDegrees((float)(targetYaw - currentYaw));
         float pitchDiff = (float)(targetPitch - currentPitch);
         float speed = this.rotationSpeed.getValue();
         mc.player.setYaw(currentYaw + MathHelper.clamp(yawDiff, -speed, speed));
         mc.player.setPitch(currentPitch + MathHelper.clamp(pitchDiff, -speed, speed));
      }
   }

   private void breakBlock(BlockPos pos) {
      if (mc.interactionManager != null && mc.options != null && !this.isAttackKeyHeld) {
         mc.options.attackKey.setPressed(true);
         this.isAttackKeyHeld = true;
         mc.interactionManager.updateBlockBreakingProgress(pos, Direction.UP);
      }
   }

   private void stopBreaking() {
      if (mc.interactionManager != null) {
         mc.interactionManager.cancelBlockBreaking();
      }

      if (this.isAttackKeyHeld && mc.options != null) {
         mc.options.attackKey.setPressed(false);
         this.isAttackKeyHeld = false;
      }
   }

   private void setSneaking(boolean sneak) {
      if (mc.options != null) {
         mc.options.sneakKey.setPressed(sneak);
         this.sneaking = sneak;
      }
   }

   private void moveTowardsBlock(BlockPos target) {
      if (mc.player != null && mc.options != null) {
         Vec3d playerPos = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
         Vec3d targetPos = Vec3d.ofCenter(target);
         Vec3d direction = targetPos.subtract(playerPos).normalize();
         double yaw = Math.toDegrees(Math.atan2(-direction.x, direction.z));
         mc.player.setYaw((float)yaw);
         mc.options.forwardKey.setPressed(true);
      }
   }

   private void releaseMovementKeys() {
      if (mc.options != null) {
         mc.options.forwardKey.setPressed(false);
         mc.options.jumpKey.setPressed(false);
      }
   }

   private void releaseAllKeys() {
      if (mc.options != null) {
         mc.options.forwardKey.setPressed(false);
         mc.options.jumpKey.setPressed(false);
         mc.options.sneakKey.setPressed(false);
         mc.options.attackKey.setPressed(false);
      }
   }

   private void handleGoingToChest() {
      if (this.targetChest == null) {
         this.targetChest = this.findNearestEnderChest();
         if (this.targetChest == null) {
            this.sendMsg("§8[§6SP§8] §cNo ender chest found nearby!");
            this.currentState = SpawnerProtect.State.DISCONNECTING;
            return;
         }

         this.sendMsg("§8[§6SP§8] §aFound ender chest.");
      }

      this.moveTowardsBlock(this.targetChest);
      if (mc.player != null && mc.player.getBlockPos().getSquaredDistance(this.targetChest) <= 9.0) {
         this.currentState = SpawnerProtect.State.OPENING_CHEST;
         this.chestOpenAttempts = 0;
         this.releaseMovementKeys();
         this.sendMsg("§8[§6SP§8] §aReached ender chest. Attempting to open...");
      }
   }

   private BlockPos findNearestEnderChest() {
      if (mc.player != null && mc.world != null) {
         BlockPos playerPos = mc.player.getBlockPos();
         BlockPos nearestChest = null;
         double nearestDistance = Double.MAX_VALUE;

         for (int x = -16; x <= 16; x++) {
            for (int y = -8; y <= 8; y++) {
               for (int z = -16; z <= 16; z++) {
                  BlockPos pos = playerPos.add(x, y, z);
                  double distance = pos.getSquaredDistance(new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
                  if (mc.world.getBlockState(pos).isOf(Blocks.ENDER_CHEST) && distance < nearestDistance) {
                     nearestDistance = distance;
                     nearestChest = pos.toImmutable();
                  }
               }
            }
         }

         return nearestChest;
      } else {
         return null;
      }
   }

   private void handleOpeningChest() {
      if (this.targetChest != null && mc.player != null) {
         this.lookAtBlock(this.targetChest);
         if (this.isRotationAligned(this.targetChest)) {
            if (this.chestOpenAttempts % 5 == 0 && mc.interactionManager != null) {
               BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(this.targetChest), Direction.UP, this.targetChest, false);
               mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
               this.sendMsg(String.format("§8[§6SP§8] §eAttempting to open ender chest (attempt %d)", this.chestOpenAttempts / 5 + 1));
            }

            this.chestOpenAttempts++;
         }

         if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
            this.currentState = SpawnerProtect.State.DEPOSITING_ITEMS;
            this.lastProcessedSlot = -1;
            this.depositTimer = 0;
            this.sendMsg("§8[§6SP§8] §aEnder chest opened successfully!");
         }

         if (this.chestOpenAttempts > 200) {
            this.sendMsg("§8[§6SP§8] §cFailed to open ender chest after multiple attempts!");
            this.currentState = SpawnerProtect.State.DISCONNECTING;
         }
      } else {
         this.currentState = SpawnerProtect.State.GOING_TO_CHEST;
      }
   }

   private boolean isRotationAligned(BlockPos pos) {
      if (mc.player == null) {
         return false;
      } else {
         Vec3d targetPos = Vec3d.ofCenter(pos);
         Vec3d playerPos = mc.player.getEyePos();
         Vec3d direction = targetPos.subtract(playerPos).normalize();
         double targetYaw = Math.toDegrees(Math.atan2(-direction.x, direction.z)) + this.randomYawOffset;
         double targetPitch = Math.toDegrees(-Math.asin(direction.y)) + this.randomPitchOffset;
         float yawDiff = MathHelper.wrapDegrees((float)(targetYaw - mc.player.getYaw()));
         float pitchDiff = (float)(targetPitch - mc.player.getPitch());
         return Math.abs(yawDiff) < 1.0 && Math.abs(pitchDiff) < 1.0;
      }
   }

   private void updateRandomRotation() {
      this.randomYawOffset = (Math.random() * 2.0 - 1.0) * 1.5;
      this.randomPitchOffset = (Math.random() * 2.0 - 1.0) * 1.5;
   }

   private void handleDepositingItems() {
      if (mc.player != null) {
         if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (!this.hasItemsToDeposit()) {
               this.itemsDepositedSuccessfully = true;
               this.sendMsg(String.format("§8[§6SP§8] §aAll items deposited successfully! Transferred %d spawners to ender chest.", this.spawnersTransferred));
               mc.player.closeHandledScreen();
               this.currentState = SpawnerProtect.State.DISCONNECTING;
            } else {
               if (this.depositTimer > 0) {
                  this.depositTimer--;
                  return;
               }

               this.transferItemsToChest(handler);
               this.depositTimer = (int)this.depositDelay.getValue().floatValue();
            }
         } else {
            this.currentState = SpawnerProtect.State.OPENING_CHEST;
            this.chestOpenAttempts = 0;
         }
      }
   }

   private boolean hasItemsToDeposit() {
      if (mc.player == null) {
         return false;
      } else {
         for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(Items.SPAWNER)) {
               return true;
            }
         }

         return false;
      }
   }

   private void transferItemsToChest(GenericContainerScreenHandler handler) {
      if (mc.player != null) {
         int totalSlots = handler.slots.size();
         int playerInventoryStart = totalSlots - 36;
         int startSlot = Math.max(this.lastProcessedSlot + 1, playerInventoryStart);

         for (int i = 0; i < 36; i++) {
            int slotId = playerInventoryStart + (startSlot - playerInventoryStart + i) % 36;
            ItemStack stack = handler.getSlot(slotId).getStack();
            if (stack.isOf(Items.SPAWNER)) {
               this.spawnersTransferred = this.spawnersTransferred + stack.getCount();
               this.sendMsg(
                  String.format("§8[§6SP§8] §eTransferring %d spawners from slot %d (Total: %d)", stack.getCount(), slotId, this.spawnersTransferred)
               );
               if (mc.interactionManager != null) {
                  mc.interactionManager.clickSlot(handler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, mc.player);
               }

               this.lastProcessedSlot = slotId;
               return;
            }
         }

         if (this.lastProcessedSlot >= playerInventoryStart) {
            this.lastProcessedSlot = playerInventoryStart - 1;
         }
      }
   }

   private void handleDisconnecting() {
      this.releaseAllKeys();
      int amount = this.spawnersTransferred > 0 ? this.spawnersTransferred : this.spawnersMined;
      String message = amount + " Spawners Protected!";
      this.sendMsg("§8[§6SP§8] §c" + message);
      this.sendDiscordNotification("@everyone " + message, message);
      if (mc.getNetworkHandler() != null) {
         mc.getNetworkHandler().getConnection().disconnect(Text.literal(message));
      }

      this.resetState();
      this.toggle();
   }

   private void sendDiscordNotification(String content, String title) {
      // Webhook delivery is disabled in this source release.
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (!this.detectedBlocks.isEmpty() && mc.world != null && mc.player != null) {
         int fillColor = 1442783778;
         EspRenderUtil.begin();

         for (BlockPos pos : this.detectedBlocks) {
            Box box = new Box(
               pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0
            );
            EspRenderUtil.add(box, fillColor, false);
         }

         EspRenderUtil.draw(event.getMatrixStack());
      }
   }

   private void sendMsg(String msg) {
      NotificationManager.send(msg.replace("§8[§6SP§8] ", ""), NotificationManager.Type.INFO, 4000L);
   }

   @Environment(EnvType.CLIENT)
   private static enum State {
      IDLE,
      GOING_TO_SPAWNERS,
      MINING_SPAWNER,
      GOING_TO_CHEST,
      OPENING_CHEST,
      DEPOSITING_ITEMS,
      DISCONNECTING,
      POSITION_DISPLACED,
      AWAITING_RECALIBRATION;
   }
}
