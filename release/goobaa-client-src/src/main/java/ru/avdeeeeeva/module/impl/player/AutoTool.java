package ru.avdeeeeeva.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;
import net.minecraft.block.BlockState;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.utils.math.StopGPT;

@ModuleInfo(
   name = "Auto Tool",
   desc = "Automatically selects the best tool for the block being mined",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER
)
@Environment(EnvType.CLIENT)
public class AutoTool extends Module {
   private static final long SWAP_STOP_MS = 60L;
   private AutoTool.State state = AutoTool.State.IDLE;
   private final StopGPT timer = new StopGPT();
   private int toolSlot = -1;
   private int previousHotbarSlot = -1;

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         this.state = AutoTool.State.IDLE;
         this.toolSlot = -1;
         this.previousHotbarSlot = -1;
      } else if (mc.currentScreen == null) {
         switch (this.state) {
            case IDLE:
               this.tryStart();
               break;
            case PREPARE_SWAP:
               this.prepareSwap();
               break;
            case MINING:
               this.continueMining();
               break;
            case PREPARE_RESTORE:
               this.prepareRestore();
         }
      }
   }

   @Override
   public void onDisable() {
      this.abort();
      super.onDisable();
   }

   private void tryStart() {
      BlockState blockState = this.getTargetState();
      if (blockState != null && this.mining()) {
         int bestSlot = this.findBestTool(blockState);
         int selectedSlot = mc.player.getInventory().getSelectedSlot();
         if (bestSlot != -1 && bestSlot != selectedSlot) {
            this.toolSlot = bestSlot;
            this.previousHotbarSlot = selectedSlot;
            if (bestSlot < 9) {
               mc.player.getInventory().setSelectedSlot(bestSlot);
               mc.interactionManager.syncSelectedSlot();
               this.state = AutoTool.State.MINING;
            } else {
               this.timer.reset();
               this.state = AutoTool.State.PREPARE_SWAP;
            }
         }
      }
   }

   private void prepareSwap() {
      if (this.mining() && this.getTargetState() != null) {
         this.setKey(false);
         if (this.timer.hasTimePassed(60L)) {
            this.setKey(true);
            this.swapInventoryTool();
            this.state = AutoTool.State.MINING;
         }
      } else {
         this.reset();
      }
   }

   private void continueMining() {
      BlockState blockState = this.getTargetState();
      if (this.mining() && blockState != null) {
         if (this.toolSlot < 9) {
            int bestSlot = this.findBestTool(blockState);
            if (bestSlot != -1 && bestSlot < 9 && bestSlot != mc.player.getInventory().getSelectedSlot()) {
               this.toolSlot = bestSlot;
               mc.player.getInventory().setSelectedSlot(bestSlot);
               mc.interactionManager.syncSelectedSlot();
            }
         }
      } else if (this.toolSlot < 9) {
         this.restoreSelectedSlot();
         this.reset();
      } else {
         this.timer.reset();
         this.state = AutoTool.State.PREPARE_RESTORE;
      }
   }

   private void prepareRestore() {
      this.setKey(false);
      if (this.timer.hasTimePassed(60L)) {
         this.swapInventoryTool();
         this.closeInventorySilent();
         this.reset();
      }
   }

   private void swapInventoryTool() {
      if (this.toolSlot >= 9 && this.previousHotbarSlot >= 0 && this.previousHotbarSlot <= 8) {
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, this.toolSlot, this.previousHotbarSlot, SlotActionType.SWAP, mc.player);
      }
   }

   private void closeInventorySilent() {
      mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
      mc.player.closeHandledScreen();
   }

   private void restoreSelectedSlot() {
      if (this.previousHotbarSlot >= 0 && this.previousHotbarSlot <= 8) {
         mc.player.getInventory().setSelectedSlot(this.previousHotbarSlot);
         mc.interactionManager.syncSelectedSlot();
      }
   }

   private boolean mining() {
      return mc.options.attackKey.isPressed() || Freecam.isHoldingMine();
   }

   private BlockState getTargetState() {
      return mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK ? mc.world.getBlockState(hit.getBlockPos()) : null;
   }

   private int findBestTool(BlockState blockState) {
      int selectedSlot = mc.player.getInventory().getSelectedSlot();
      int bestSlot = this.isUsable(mc.player.getInventory().getStack(selectedSlot)) ? selectedSlot : -1;
      float bestSpeed = bestSlot == -1 ? 1.0F : mc.player.getInventory().getStack(bestSlot).getMiningSpeedMultiplier(blockState);
      boolean bestCanHarvest = bestSlot != -1 && (!blockState.isToolRequired() || mc.player.getInventory().getStack(bestSlot).isSuitableFor(blockState));

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (this.isUsable(stack)) {
            float speed = stack.getMiningSpeedMultiplier(blockState);
            boolean canHarvest = !blockState.isToolRequired() || stack.isSuitableFor(blockState);
            if (canHarvest && !bestCanHarvest || canHarvest == bestCanHarvest && speed > bestSpeed) {
               bestSlot = slot;
               bestSpeed = speed;
               bestCanHarvest = canHarvest;
            }
         }
      }

      return bestSlot;
   }

   private boolean isUsable(ItemStack stack) {
      return !stack.isEmpty() && (!stack.isDamageable() || stack.getMaxDamage() - stack.getDamage() > 1);
   }

   private void reset() {
      this.setKey(true);
      this.state = AutoTool.State.IDLE;
      this.toolSlot = -1;
      this.previousHotbarSlot = -1;
   }

   private void abort() {
      if (mc.player != null && mc.interactionManager != null) {
         if (this.state == AutoTool.State.MINING || this.state == AutoTool.State.PREPARE_RESTORE) {
            if (this.toolSlot >= 9) {
               this.swapInventoryTool();
               this.closeInventorySilent();
            } else {
               this.restoreSelectedSlot();
            }
         }

         this.setKey(true);
      }

      this.state = AutoTool.State.IDLE;
      this.toolSlot = -1;
      this.previousHotbarSlot = -1;
   }

   private void setKey(boolean state) {
      KeyBinding[] movementKeys = new KeyBinding[]{
         mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey
      };

      for (KeyBinding keyBinding : movementKeys) {
         boolean pressed = state && InputUtil.isKeyPressed(mc.getWindow(), keyBinding.getDefaultKey().getCode());
         keyBinding.setPressed(pressed);
      }
   }

   @Environment(EnvType.CLIENT)
   private static enum State {
      IDLE,
      PREPARE_SWAP,
      MINING,
      PREPARE_RESTORE;
   }
}
