package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Auto Sell",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Automatically runs /sell macro for supported sell menus"
)
@Environment(EnvType.CLIENT)
public class AutoSell extends Module {
   public final StringSetting menuTitle = new StringSetting(this, "Menu Title", "Sell");
   public final SliderSetting minCycleDelay = new SliderSetting(this, "Min Cycle Delay", 1.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting maxCycleDelay = new SliderSetting(this, "Max Cycle Delay", 3.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting minClickDelay = new SliderSetting(this, "Min Click Delay", 1.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting maxClickDelay = new SliderSetting(this, "Max Click Delay", 3.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting menuOpenWait = new SliderSetting(this, "Menu Open Wait", 3.0F, 0.0F, 20.0F, 1.0F);
   public final BooleanSetting randomizeDelays = new BooleanSetting(this, "Randomize Delays", true);
   public final BooleanSetting showMessages = new BooleanSetting(this, "Show Messages", true);
   public final BooleanSetting showStats = new BooleanSetting(this, "Show Stats", true);
   public final BooleanSetting forceBackgroundTick = new BooleanSetting(this, "Background Mode", true);
   private final int confirmSlotIndex = -1;
   private final boolean onlyWhenInventoryHasItems = true;
   private final int maxSellRetries = 3;
   private final int postFillWait = 1;
   private final int postSellWait = 1;
   private final int jitterRange = 2;
   private final boolean skipRandomCycles = false;
   private final int skipChance = 8;
   private final boolean closeMenuAfterSell = false;
   private AutoSell.State state = AutoSell.State.IDLE;
   private int tickCounter;
   private int currentDelay = 1;
   private final List<Integer> slotsToFill = new ArrayList<>();
   private int sellRetryCount;
   private int totalCycles;
   private int totalItemsSold;
   private long sessionStartTime;
   private boolean originalPauseOnLostFocus = true;
   private final Set<Item> unsellable = new HashSet<>();
   private final Map<Integer, Item> movedThisCycle = new HashMap<>();
   private int itemsBeforeSell = -1;
   private int noProgressSells;
   private int menuSyncId = -1;
   private static final int MOVES_PER_TICK = 9;

   @Override
   protected void onEnable() {
      this.state = AutoSell.State.IDLE;
      this.tickCounter = 0;
      this.currentDelay = 1;
      this.slotsToFill.clear();
      this.sellRetryCount = 0;
      this.totalCycles = 0;
      this.totalItemsSold = 0;
      this.sessionStartTime = System.currentTimeMillis();
      this.unsellable.clear();
      this.movedThisCycle.clear();
      this.itemsBeforeSell = -1;
      this.noProgressSells = 0;
      this.menuSyncId = -1;
      if (this.forceBackgroundTick.getValue() && mc.options != null) {
         this.originalPauseOnLostFocus = mc.options.pauseOnLostFocus;
         mc.options.pauseOnLostFocus = false;
      }

      if (this.showMessages.getValue()) {
         this.sendMsg("§8[§a$§8] §aAuto Sell §7activated. First cycle in §e" + this.currentDelay + " §7ticks.");
         if (this.forceBackgroundTick.getValue()) {
            this.sendMsg("§8[§a$§8] §7Background mode §aenabled§7.");
         }
      }
   }

   @Override
   protected void onDisable() {
      if (this.forceBackgroundTick.getValue() && mc.options != null) {
         mc.options.pauseOnLostFocus = this.originalPauseOnLostFocus;
      }

      if (this.showMessages.getValue() && this.showStats.getValue()) {
         long elapsed = (System.currentTimeMillis() - this.sessionStartTime) / 1000L;
         this.sendMsg(
            "§8[§a$§8] §cAuto Sell §7deactivated. §eCycles: §a"
               + this.totalCycles
               + " §8| §eItems: §a"
               + this.totalItemsSold
               + " §8| §eTime: §a"
               + this.formatTime(elapsed)
         );
      }

      this.state = AutoSell.State.IDLE;
      this.tickCounter = 0;
      this.sellRetryCount = 0;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         this.tickCounter++;
         switch (this.state) {
            case IDLE:
               this.handleIdle();
               break;
            case SEND_COMMAND:
               this.handleSendCommand();
               break;
            case WAIT_MENU_OPEN:
               this.handleWaitMenuOpen();
               break;
            case FILLING_ITEMS:
               this.handleFillingItems();
               break;
            case POST_FILL_WAIT:
               this.handlePostFillWait();
               break;
            case CLICK_SELL:
               this.handleClickSell();
               break;
            case POST_SELL_WAIT:
               this.handlePostSellWait();
               break;
            case CLOSE_MENU:
               this.handleCloseMenu();
               break;
            case COOLDOWN:
               this.handleCooldown();
               break;
            case REOPEN_MENU:
               this.handleReopenMenu();
         }
      }
   }

   private void handleIdle() {
      if (this.tickCounter >= this.currentDelay) {
         if (!this.isInSellMenu()) {
            if (!this.hasInventoryItems()) {
               this.tickCounter = 0;
               this.currentDelay = this.randomDelay((int)this.minCycleDelay.getValue().floatValue(), (int)this.maxCycleDelay.getValue().floatValue());
            } else {
               this.sellRetryCount = 0;
               this.state = AutoSell.State.SEND_COMMAND;
               this.tickCounter = 0;
            }
         } else if (!this.hasInventoryItems() && !this.hasContainerItems()) {
            this.tickCounter = 0;
            this.currentDelay = this.randomDelay((int)this.minCycleDelay.getValue().floatValue(), (int)this.maxCycleDelay.getValue().floatValue());
         } else {
            this.state = AutoSell.State.FILLING_ITEMS;
            this.tickCounter = 0;
            this.prepareFillSlots();
         }
      }
   }

   private void handleSendCommand() {
      if (mc.player != null) {
         if (mc.currentScreen instanceof HandledScreen) {
            mc.player.closeHandledScreen();
            this.tickCounter = 0;
            this.currentDelay = this.jitter(2);
            this.state = AutoSell.State.IDLE;
         } else if (mc.currentScreen != null) {
            this.tickCounter = 0;
         } else if (mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatCommand("sell");
            this.state = AutoSell.State.WAIT_MENU_OPEN;
            this.tickCounter = 0;
            this.currentDelay = this.jitter((int)this.menuOpenWait.getValue().floatValue());
            if (this.showMessages.getValue()) {
               this.sendMsg("§8[§a$§8] §7Sent §e/sell §7command.");
            }
         }
      }
   }

   private void handleWaitMenuOpen() {
      if (this.isInSellMenu()) {
         this.state = AutoSell.State.FILLING_ITEMS;
         this.tickCounter = 0;
         this.prepareFillSlots();
      } else if (this.tickCounter >= this.currentDelay + 20) {
         if (this.showMessages.getValue()) {
            this.sendMsg("§8[§a$§8] §cMenu did not open, retrying.");
         }

         this.state = AutoSell.State.IDLE;
         this.tickCounter = 0;
         this.currentDelay = this.jitter(3);
      }
   }

   private void handleFillingItems() {
      if (!this.isInSellMenu()) {
         this.state = AutoSell.State.IDLE;
         this.tickCounter = 0;
         this.currentDelay = this.jitter(2);
      } else {
         GenericContainerScreenHandler handler = this.getContainerHandler();
         if (handler == null) {
            this.state = AutoSell.State.IDLE;
            this.tickCounter = 0;
         } else {
            if (this.menuSyncId != handler.syncId) {
               this.menuSyncId = handler.syncId;
               this.slotsToFill.clear();
               this.movedThisCycle.clear();
            }

            if (this.slotsToFill.isEmpty() && this.movedThisCycle.isEmpty()) {
               this.prepareFillSlots();
            }

            if (this.slotsToFill.isEmpty()) {
               this.state = AutoSell.State.POST_FILL_WAIT;
               this.tickCounter = 0;
               this.currentDelay = this.jitter(1);
            } else {
               int moved = 0;
               Iterator<Integer> it = this.slotsToFill.iterator();

               while (it.hasNext() && moved < 9) {
                  int slotId = it.next();
                  it.remove();
                  Slot slot = handler.getSlot(slotId);
                  if (slot != null && slot.hasStack() && !slot.getStack().isEmpty()) {
                     this.movedThisCycle.put(slotId, slot.getStack().getItem());
                     if (mc.interactionManager != null && mc.player != null) {
                        mc.interactionManager.clickSlot(handler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, mc.player);
                     }

                     this.totalItemsSold++;
                     moved++;
                  }
               }

               if (this.slotsToFill.isEmpty()) {
                  if (this.showMessages.getValue() && !this.movedThisCycle.isEmpty()) {
                     this.sendMsg("§8[§a$§8] §7Moved §e" + this.movedThisCycle.size() + " §7stacks into sell menu.");
                  }

                  this.state = AutoSell.State.POST_FILL_WAIT;
                  this.tickCounter = 0;
                  this.currentDelay = this.jitter(1);
               }
            }
         }
      }
   }

   private void handlePostFillWait() {
      if (this.tickCounter >= this.currentDelay) {
         this.movedThisCycle.clear();
         this.state = AutoSell.State.CLICK_SELL;
         this.tickCounter = 0;
      }
   }

   private void handleClickSell() {
      if (!this.isInSellMenu()) {
         this.state = AutoSell.State.IDLE;
         this.tickCounter = 0;
         this.currentDelay = this.jitter(2);
      } else {
         GenericContainerScreenHandler handler = this.getContainerHandler();
         if (handler == null) {
            this.state = AutoSell.State.IDLE;
            this.tickCounter = 0;
         } else {
            int sellSlot = this.findSellButton(handler);
            if (sellSlot == -1) {
               this.sellRetryCount++;
               if (this.sellRetryCount > 3) {
                  if (this.showMessages.getValue()) {
                     this.sendMsg("§8[§a$§8] §cSell button not found after §e3 §cretries.");
                  }

                  this.sellRetryCount = 0;
                  if (mc.player != null && mc.currentScreen != null) {
                     mc.player.closeHandledScreen();
                  }

                  this.state = AutoSell.State.COOLDOWN;
                  this.tickCounter = 0;
                  this.currentDelay = this.randomDelay((int)this.minCycleDelay.getValue().floatValue(), (int)this.maxCycleDelay.getValue().floatValue());
               } else {
                  if (this.showMessages.getValue()) {
                     this.sendMsg("§8[§a$§8] §eSell button not found, reopening menu. §7Retry §e" + this.sellRetryCount + "§7/§e3");
                  }

                  if (mc.player != null && mc.currentScreen != null) {
                     mc.player.closeHandledScreen();
                  }

                  this.state = AutoSell.State.REOPEN_MENU;
                  this.tickCounter = 0;
                  this.currentDelay = this.jitter(3);
               }
            } else {
               this.sellRetryCount = 0;
               this.itemsBeforeSell = this.countItems();
               if (mc.interactionManager != null && mc.player != null) {
                  mc.interactionManager.clickSlot(handler.syncId, sellSlot, 0, SlotActionType.PICKUP, mc.player);
               }

               this.totalCycles++;
               if (this.showMessages.getValue()) {
                  this.sendMsg("§8[§a$§8] §aSold! §7Cycle §e#" + this.totalCycles);
               }

               this.state = AutoSell.State.POST_SELL_WAIT;
               this.tickCounter = 0;
               this.currentDelay = this.jitter(1);
            }
         }
      }
   }

   private void handlePostSellWait() {
      if (this.tickCounter >= this.currentDelay) {
         this.itemsBeforeSell = -1;
         this.state = AutoSell.State.CLOSE_MENU;
         this.tickCounter = 0;
      }
   }

   private void handleCloseMenu() {
      if (mc.player != null && mc.currentScreen != null) {
         mc.player.closeHandledScreen();
      }

      this.state = AutoSell.State.COOLDOWN;
      this.tickCounter = 0;
      this.currentDelay = this.randomDelay((int)this.minCycleDelay.getValue().floatValue(), (int)this.maxCycleDelay.getValue().floatValue());
   }

   private void handleCooldown() {
      if (this.tickCounter >= this.currentDelay) {
         this.state = AutoSell.State.IDLE;
         this.tickCounter = 0;
         this.currentDelay = this.randomDelay((int)this.minCycleDelay.getValue().floatValue(), (int)this.maxCycleDelay.getValue().floatValue());
      }
   }

   private void handleReopenMenu() {
      if (this.tickCounter >= this.currentDelay) {
         this.state = AutoSell.State.SEND_COMMAND;
         this.tickCounter = 0;
      }
   }

   private boolean isInSellMenu() {
      return !(mc.currentScreen instanceof GenericContainerScreen) ? false : mc.currentScreen.getTitle().getString().trim().equalsIgnoreCase(this.menuTitle.getValue().trim());
   }

   private GenericContainerScreenHandler getContainerHandler() {
      return mc.currentScreen instanceof GenericContainerScreen screen ? (GenericContainerScreenHandler)screen.getScreenHandler() : null;
   }

   private void prepareFillSlots() {
      this.slotsToFill.clear();
      GenericContainerScreenHandler handler = this.getContainerHandler();
      if (handler != null) {
         int containerSlots = handler.getRows() * 9;

         for (int i = containerSlots; i < handler.slots.size(); i++) {
            Slot slot = handler.getSlot(i);
            if (slot != null && slot.hasStack() && !slot.getStack().isEmpty() && !this.unsellable.contains(slot.getStack().getItem())) {
               this.slotsToFill.add(i);
            }
         }

         if (this.showMessages.getValue() && !this.slotsToFill.isEmpty()) {
            this.sendMsg("§8[§a$§8] §7Filling §e" + this.slotsToFill.size() + " §7items into sell menu.");
         }
      }
   }

   private int findSellButton(GenericContainerScreenHandler handler) {
      int slotIndex = -1;
      if (slotIndex >= 0) {
         return slotIndex;
      } else {
         int lastGreenGlass = -1;

         for (int i = 0; i < handler.getRows() * 9; i++) {
            Slot slot = handler.getSlot(i);
            if (slot != null && slot.hasStack()) {
               ItemStack stack = slot.getStack();
               if (stack.getItem() == Items.LIME_STAINED_GLASS_PANE || stack.getItem() == Items.GREEN_STAINED_GLASS_PANE) {
                  lastGreenGlass = i;
               }
            }
         }

         return lastGreenGlass;
      }
   }

   private boolean hasContainerItems() {
      GenericContainerScreenHandler handler = this.getContainerHandler();
      if (handler == null) {
         return false;
      } else {
         for (int i = 0; i < handler.getRows() * 9; i++) {
            Slot slot = handler.getSlot(i);
            if (slot != null && slot.hasStack()) {
               ItemStack stack = slot.getStack();
               if (stack.getItem() != Items.LIME_STAINED_GLASS_PANE
                  && stack.getItem() != Items.GREEN_STAINED_GLASS_PANE
                  && stack.getItem() != Items.GRAY_STAINED_GLASS_PANE
                  && stack.getItem() != Items.BLACK_STAINED_GLASS_PANE
                  && stack.getItem() != Items.RED_STAINED_GLASS_PANE
                  && stack.getItem() != Items.AIR) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   private boolean hasInventoryItems() {
      if (mc.player == null) {
         return false;
      } else {
         for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack != null && !stack.isEmpty() && !this.unsellable.contains(stack.getItem())) {
               return true;
            }
         }

         return false;
      }
   }

   private int countItems() {
      int total = 0;
      if (mc.player != null) {
         for (int i = 0; i < 36; i++) {
            total += mc.player.getInventory().getStack(i).getCount();
         }
      }

      GenericContainerScreenHandler handler = this.getContainerHandler();
      if (handler != null) {
         for (int i = 0; i < handler.getRows() * 9; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty()
               && !stack.isOf(Items.LIME_STAINED_GLASS_PANE)
               && !stack.isOf(Items.GREEN_STAINED_GLASS_PANE)
               && !stack.isOf(Items.GRAY_STAINED_GLASS_PANE)
               && !stack.isOf(Items.BLACK_STAINED_GLASS_PANE)
               && !stack.isOf(Items.RED_STAINED_GLASS_PANE)) {
               total += stack.getCount();
            }
         }
      }

      return total;
   }

   private int randomDelay(int min, int max) {
      int low = Math.min(min, max);
      int high = Math.max(min, max);
      int base = low == high ? low : ThreadLocalRandom.current().nextInt(low, high + 1);
      if (this.randomizeDelays.getValue()) {
         base += ThreadLocalRandom.current().nextInt(-2, 3);
      }

      return Math.max(0, base);
   }

   private int jitter(int base) {
      if (!this.randomizeDelays.getValue()) {
         return Math.max(0, base);
      } else {
         int h = 1;
         return Math.max(0, base + ThreadLocalRandom.current().nextInt(-h, h + 1));
      }
   }

   private void sendMsg(String msg) {
      NotificationManager.send(msg.replace("§8[§a$§8] ", ""), NotificationManager.Type.INFO);
   }

   private String formatTime(long seconds) {
      long h = seconds / 3600L;
      long m = seconds % 3600L / 60L;
      long s = seconds % 60L;
      if (h > 0L) {
         return h + "h " + m + "m " + s + "s";
      } else {
         return m > 0L ? m + "m " + s + "s" : s + "s";
      }
   }

   @Environment(EnvType.CLIENT)
   private static enum State {
      IDLE,
      SEND_COMMAND,
      WAIT_MENU_OPEN,
      FILLING_ITEMS,
      POST_FILL_WAIT,
      CLICK_SELL,
      POST_SELL_WAIT,
      CLOSE_MENU,
      COOLDOWN,
      REOPEN_MENU;
   }
}
