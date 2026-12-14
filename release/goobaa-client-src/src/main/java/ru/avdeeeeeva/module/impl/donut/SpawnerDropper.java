package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Spawner Dropper",
   category = Category.DONUT,
   subcategory = Subcategory.TOOLS,
   desc = "Drops items from nearby spawners and closes when arrows appear"
)
@Environment(EnvType.CLIENT)
public class SpawnerDropper extends Module {
   public final BooleanSetting notifications = new BooleanSetting(this, "Notifications", true);
   public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final BooleanSetting boneOnly = new BooleanSetting(this, "Bone Only", true);
   public final SliderSetting autoReopenInterval = new SliderSetting(this, "Auto Reopen Interval", 10.0F, 1.0F, 600.0F, 1.0F);
   private static final int CHECK_DELAY = 3;
   private int tickCounter = 0;
   private int currentStep = 0;
   private int checkDelayCounter = 0;
   private int reopenTimer = 0;
   private BlockPos spawnerPos = null;
   private boolean waitingForInterval = false;

   private boolean hasArrowsInInventory(HandledScreen<?> screen) {
      ScreenHandler handler = screen.getScreenHandler();
      int limit = Math.min(45, handler.slots.size());

      for (int i = 0; i < limit; i++) {
         if (handler.getSlot(i).getStack().isOf(Items.ARROW)) {
            return true;
         }
      }

      return false;
   }

   private BlockPos findNearbySpawner() {
      if (mc.player != null && mc.world != null) {
         BlockPos playerPos = mc.player.getBlockPos();

         for (int x = -6; x <= 6; x++) {
            for (int y = -6; y <= 6; y++) {
               for (int z = -6; z <= 6; z++) {
                  BlockPos pos = playerPos.add(x, y, z);
                  if (mc.world.getBlockState(pos).isOf(Blocks.SPAWNER)) {
                     return pos;
                  }
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private void openSpawner() {
      if (this.spawnerPos == null) {
         this.spawnerPos = this.findNearbySpawner();
      }

      if (this.spawnerPos != null && mc.interactionManager != null && mc.player != null) {
         BlockHitResult hitResult = new BlockHitResult(Vec3d.ofCenter(this.spawnerPos), Direction.UP, this.spawnerPos, false);
         mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
         this.currentStep = 0;
         this.checkDelayCounter = 0;
         this.tickCounter = 0;
         this.waitingForInterval = false;
      }
   }

   private void closeScreen() {
      if (mc.currentScreen != null) {
         mc.currentScreen.close();
      }
   }

   private void clickDropButtons(HandledScreen<?> screen) {
      if (mc.interactionManager != null && mc.player != null) {
         int syncId = screen.getScreenHandler().syncId;
         int slotCount = screen.getScreenHandler().slots.size();
         if (slotCount > 50) {
            mc.interactionManager.clickSlot(syncId, 50, 0, SlotActionType.PICKUP, mc.player);
         }

         if (slotCount > 53) {
            mc.interactionManager.clickSlot(syncId, 53, 0, SlotActionType.PICKUP, mc.player);
         }
      }
   }

   private void info(String message) {
      if (this.notifications.getValue()) {
         NotificationManager.send(message, NotificationManager.Type.INFO);
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.interactionManager != null && mc.world != null) {
         if (this.spawnerPos == null) {
            this.spawnerPos = this.findNearbySpawner();
            if (this.spawnerPos != null) {
               this.info("Spawner detected nearby!");
            }
         }

         this.reopenTimer++;
         int reopenIntervalTicks = (int)(this.autoReopenInterval.getValue() * 60.0F * 20.0F);
         if (this.waitingForInterval) {
            if (this.reopenTimer >= reopenIntervalTicks) {
               this.info("Interval reached - opening spawner.");
               this.openSpawner();
               this.reopenTimer = 0;
            }
         } else if (mc.currentScreen instanceof HandledScreen<?> screen) {
            if (this.boneOnly.getValue() && this.hasArrowsInInventory(screen)) {
               this.info("Arrows detected - closing spawner and waiting for interval.");
               this.closeScreen();
               this.waitingForInterval = true;
               this.reopenTimer = 0;
            } else {
               int clickDelay = (int)this.delay.getValue().floatValue();
               if (this.currentStep == 2 || this.currentStep == 5) {
                  this.checkDelayCounter++;
                  if (this.checkDelayCounter >= 3) {
                     if (screen.getScreenHandler().slots.isEmpty() || screen.getScreenHandler().getSlot(0).getStack().isEmpty()) {
                        this.info("All bones dropped - closing and waiting for interval.");
                        this.closeScreen();
                        this.waitingForInterval = true;
                        this.reopenTimer = 0;
                        return;
                     }

                     this.currentStep = this.currentStep == 2 ? 3 : 0;
                     this.checkDelayCounter = 0;
                  }
               } else if (clickDelay > 0) {
                  this.tickCounter++;
                  if (this.tickCounter >= clickDelay) {
                     this.tickCounter = 0;
                     int syncId = screen.getScreenHandler().syncId;
                     int slotCount = screen.getScreenHandler().slots.size();
                     switch (this.currentStep) {
                        case 0:
                           if (slotCount > 50) {
                              mc.interactionManager.clickSlot(syncId, 50, 0, SlotActionType.PICKUP, mc.player);
                           }

                           this.currentStep = 1;
                           break;
                        case 1:
                           if (slotCount > 53) {
                              mc.interactionManager.clickSlot(syncId, 53, 0, SlotActionType.PICKUP, mc.player);
                           }

                           this.currentStep = 2;
                           this.checkDelayCounter = 0;
                        case 2:
                        default:
                           break;
                        case 3:
                           if (slotCount > 50) {
                              mc.interactionManager.clickSlot(syncId, 50, 0, SlotActionType.PICKUP, mc.player);
                           }

                           this.currentStep = 4;
                           break;
                        case 4:
                           if (slotCount > 53) {
                              mc.interactionManager.clickSlot(syncId, 53, 0, SlotActionType.PICKUP, mc.player);
                           }

                           this.currentStep = 5;
                           this.checkDelayCounter = 0;
                     }
                  }
               } else {
                  boolean secondPass = this.currentStep == 3 || this.currentStep == 4;
                  this.clickDropButtons(screen);
                  this.currentStep = secondPass ? 5 : 2;
                  this.checkDelayCounter = 0;
                  this.tickCounter = 0;
               }
            }
         } else if ((this.reopenTimer >= reopenIntervalTicks || this.reopenTimer == 20) && this.spawnerPos != null) {
            this.openSpawner();
            this.reopenTimer = 0;
         }
      }
   }

   @Override
   protected void onEnable() {
      this.tickCounter = 0;
      this.currentStep = 0;
      this.checkDelayCounter = 0;
      this.reopenTimer = 0;
      this.spawnerPos = null;
      this.waitingForInterval = false;
      this.info("Spawner Dropper activated - will auto-open spawner.");
   }

   @Override
   protected void onDisable() {
      this.currentStep = 0;
      this.checkDelayCounter = 0;
      this.reopenTimer = 0;
      this.spawnerPos = null;
      this.waitingForInterval = false;
      if (mc.currentScreen != null) {
         mc.setScreen(null);
      }
   }
}
