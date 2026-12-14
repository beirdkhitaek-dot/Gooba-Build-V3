package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.util.hit.HitResult.Type;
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
   name = "Auto Spawner Sell",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Automatically sells items from your spawners."
)
@Environment(EnvType.CLIENT)
public class AutoSpawnerSell extends Module {
   public final SliderSetting interval = new SliderSetting(this, "Interval (min)", 5.0F, 1.0F, 60.0F, 1.0F);
   public final SliderSetting clickDelay = new SliderSetting(this, "Click Delay (ticks)", 5.0F, 1.0F, 40.0F, 1.0F);
   public final BooleanSetting notifications = new BooleanSetting(this, "Notifications", true);
   private AutoSpawnerSell.State state = AutoSpawnerSell.State.WAITING;
   private int tickTimer = 0;
   private int stepDelay = 0;
   private int timeoutCounter = 0;
   private String lastGuiTitle = "";
   private int totalCycles = 0;

   @Override
   protected void onEnable() {
      this.state = AutoSpawnerSell.State.WAITING;
      this.tickTimer = 0;
      this.stepDelay = 0;
      this.timeoutCounter = 0;
      this.totalCycles = 0;
      this.info("§aEnabled §7— first cycle in §e" + (int)this.interval.getValue().floatValue() + " §7min.");
   }

   @Override
   protected void onDisable() {
      this.state = AutoSpawnerSell.State.WAITING;
      this.tickTimer = 0;
      this.stepDelay = 0;
      this.timeoutCounter = 0;
      if (mc.currentScreen != null && mc.player != null) {
         mc.player.closeHandledScreen();
      }

      this.info("§cDisabled §7— ran §e" + this.totalCycles + " §7cycles.");
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         this.tickTimer++;
         switch (this.state) {
            case WAITING:
               this.handleWaiting();
               break;
            case RIGHT_CLICK:
               this.handleRightClick();
               break;
            case WAIT_FIRST_GUI:
               this.handleWaitFirstGui();
               break;
            case CLICK_GOLD_INGOT:
               this.handleClickGoldIngot();
               break;
            case WAIT_SECOND_GUI:
               this.handleWaitSecondGui();
               break;
            case CLICK_LIME_1:
               this.handleClickLime1();
               break;
            case CLICK_LIME_2:
               this.handleClickLime2();
               break;
            case CLOSE_GUI:
               this.handleCloseGui();
         }
      }
   }

   private void handleWaiting() {
      int intervalTicks = (int)(this.interval.getValue() * 60.0F * 20.0F);
      if (this.tickTimer >= intervalTicks) {
         this.state = AutoSpawnerSell.State.RIGHT_CLICK;
         this.tickTimer = 0;
         this.info("§7Starting sell cycle...");
      }
   }

   private void handleRightClick() {
      if (mc.currentScreen != null) {
         mc.player.closeHandledScreen();
         this.tickTimer = 0;
         this.stepDelay = 5;
      } else if (this.stepDelay > 0) {
         this.stepDelay--;
      } else if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == Type.BLOCK) {
         BlockHitResult hit = (BlockHitResult)mc.crosshairTarget;
         mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
         this.state = AutoSpawnerSell.State.WAIT_FIRST_GUI;
         this.tickTimer = 0;
         this.timeoutCounter = 0;
      } else {
         this.info("§cNo block in crosshair — retrying next cycle.");
         this.resetToWaiting();
      }
   }

   private void handleWaitFirstGui() {
      if (mc.currentScreen instanceof GenericContainerScreen) {
         this.lastGuiTitle = mc.currentScreen.getTitle().getString();
         this.state = AutoSpawnerSell.State.CLICK_GOLD_INGOT;
         this.tickTimer = 0;
         this.stepDelay = this.getClickDelay();
      } else if (++this.timeoutCounter > 60) {
         this.info("§cFirst GUI did not open — retrying next cycle.");
         this.resetToWaiting();
      }
   }

   private void handleClickGoldIngot() {
      if (this.stepDelay > 0) {
         this.stepDelay--;
      } else if (mc.currentScreen instanceof GenericContainerScreen screen) {
         GenericContainerScreenHandler handler = (GenericContainerScreenHandler)screen.getScreenHandler();
         int containerSlots = handler.getRows() * 9;
         int goldSlot = -1;

         for (int i = 0; i < containerSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (slot != null && slot.hasStack() && slot.getStack().isOf(Items.GOLD_INGOT)) {
               goldSlot = i;
               break;
            }
         }

         if (goldSlot == -1) {
            this.info("§cGold Ingot not found in GUI — retrying next cycle.");
            this.closeAndReset();
         } else {
            mc.interactionManager.clickSlot(handler.syncId, goldSlot, 0, SlotActionType.PICKUP, mc.player);
            this.info("§7Clicked Gold Ingot.");
            this.state = AutoSpawnerSell.State.WAIT_SECOND_GUI;
            this.tickTimer = 0;
            this.timeoutCounter = 0;
         }
      } else {
         this.info("§cGUI closed unexpectedly — retrying next cycle.");
         this.resetToWaiting();
      }
   }

   private void handleWaitSecondGui() {
      if (mc.currentScreen instanceof GenericContainerScreen) {
         String currentTitle = mc.currentScreen.getTitle().getString();
         if (!currentTitle.equals(this.lastGuiTitle) || this.timeoutCounter > 5) {
            this.state = AutoSpawnerSell.State.CLICK_LIME_1;
            this.tickTimer = 0;
            this.stepDelay = this.getClickDelay();
            return;
         }
      }

      if (++this.timeoutCounter > 60) {
         this.info("§cSecond GUI did not open — retrying next cycle.");
         this.closeAndReset();
      }
   }

   private void handleClickLime1() {
      if (this.stepDelay > 0) {
         this.stepDelay--;
      } else if (mc.currentScreen instanceof GenericContainerScreen screen) {
         int limeSlot = this.findLimeGlassPane(screen);
         if (limeSlot == -1) {
            this.info("§cLime Stained Glass Pane not found — retrying next cycle.");
            this.closeAndReset();
         } else {
            GenericContainerScreenHandler handler = (GenericContainerScreenHandler)screen.getScreenHandler();
            mc.interactionManager.clickSlot(handler.syncId, limeSlot, 0, SlotActionType.PICKUP, mc.player);
            this.info("§7Clicked Lime Glass Pane (1/2).");
            this.state = AutoSpawnerSell.State.CLICK_LIME_2;
            this.tickTimer = 0;
            this.stepDelay = this.getClickDelay();
         }
      } else {
         this.info("§cGUI closed unexpectedly — retrying next cycle.");
         this.resetToWaiting();
      }
   }

   private void handleClickLime2() {
      if (this.stepDelay > 0) {
         this.stepDelay--;
      } else if (mc.currentScreen instanceof GenericContainerScreen screen) {
         int limeSlot = this.findLimeGlassPane(screen);
         if (limeSlot == -1) {
            this.info("§cLime Stained Glass Pane not found for 2nd click — retrying next cycle.");
            this.closeAndReset();
         } else {
            GenericContainerScreenHandler handler = (GenericContainerScreenHandler)screen.getScreenHandler();
            mc.interactionManager.clickSlot(handler.syncId, limeSlot, 0, SlotActionType.PICKUP, mc.player);
            this.info("§7Clicked Lime Glass Pane (2/2).");
            this.state = AutoSpawnerSell.State.CLOSE_GUI;
            this.tickTimer = 0;
            this.stepDelay = this.getClickDelay();
         }
      } else {
         this.info("§cGUI closed unexpectedly — retrying next cycle.");
         this.resetToWaiting();
      }
   }

   private void handleCloseGui() {
      if (this.stepDelay > 0) {
         this.stepDelay--;
      } else {
         if (mc.currentScreen != null && mc.player != null) {
            mc.player.closeHandledScreen();
         }

         this.totalCycles++;
         this.info("§aCycle §e#" + this.totalCycles + " §acomplete! §7Next in §e" + (int)this.interval.getValue().floatValue() + " §7min.");
         this.resetToWaiting();
      }
   }

   private int findLimeGlassPane(GenericContainerScreen screen) {
      GenericContainerScreenHandler handler = (GenericContainerScreenHandler)screen.getScreenHandler();
      int containerSlots = handler.getRows() * 9;

      for (int i = 0; i < containerSlots; i++) {
         Slot slot = handler.getSlot(i);
         if (slot != null && slot.hasStack() && slot.getStack().isOf(Items.LIME_STAINED_GLASS_PANE)) {
            return i;
         }
      }

      return -1;
   }

   private int getClickDelay() {
      return Math.max(1, (int)this.clickDelay.getValue().floatValue());
   }

   private void resetToWaiting() {
      this.state = AutoSpawnerSell.State.WAITING;
      this.tickTimer = 0;
      this.stepDelay = 0;
      this.timeoutCounter = 0;
   }

   private void closeAndReset() {
      if (mc.currentScreen != null && mc.player != null) {
         mc.player.closeHandledScreen();
      }

      this.resetToWaiting();
   }

   private void info(String message) {
      if (this.notifications.getValue()) {
         NotificationManager.send(message, NotificationManager.Type.INFO);
      }
   }

   @Environment(EnvType.CLIENT)
   private static enum State {
      WAITING,
      RIGHT_CLICK,
      WAIT_FIRST_GUI,
      CLICK_GOLD_INGOT,
      WAIT_SECOND_GUI,
      CLICK_LIME_1,
      CLICK_LIME_2,
      CLOSE_GUI;
   }
}
