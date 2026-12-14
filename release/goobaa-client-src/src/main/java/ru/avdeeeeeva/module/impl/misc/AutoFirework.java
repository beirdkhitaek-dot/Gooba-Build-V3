package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Auto Firework",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER,
   desc = "Automatically uses firework rockets while flying and restocks from inventory."
)
@Environment(EnvType.CLIENT)
public class AutoFirework extends Module {
   public final SliderSetting delay = new SliderSetting(this, "Delay", 0.1F, 0.1F, 5.0F, 0.1F);
   private static final long SLOT_SWITCH_DELAY_MS = 100L;
   private static final int RESTOCK_WAIT_TICKS = 4;
   private long nextUseAt;
   private long useAllowedAt;
   private int restockState;
   private int restockSource = -1;
   private int restockTarget = -1;
   private int restockWait;

   @Override
   protected void onEnable() {
      this.nextUseAt = 0L;
      this.useAllowedAt = 0L;
      this.cancelRestock();
   }

   @Override
   protected void onDisable() {
      this.cancelRestock();
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.currentScreen == null && mc.interactionManager != null) {
         if (this.restockState != 0) {
            this.tickRestock();
         } else {
            PlayerInventory inv = mc.player.getInventory();
            int hotbar = this.findHotbar(inv);
            if (hotbar < 0) {
               int src = this.findInventory(inv);
               if (src >= 0) {
                  this.beginRestock(inv.getSelectedSlot(), src);
               }
            } else if (inv.getSelectedSlot() != hotbar) {
               inv.setSelectedSlot(hotbar);
               this.useAllowedAt = System.currentTimeMillis() + 100L;
            } else {
               ItemStack fw = mc.player.getMainHandStack();
               if (this.isFirework(fw)) {
                  if (fw.getCount() <= 1) {
                     int src = this.findInventory(inv);
                     if (src >= 0) {
                        this.beginRestock(hotbar, src);
                     }
                  } else {
                     long now = System.currentTimeMillis();
                     if (now >= this.nextUseAt && now >= this.useAllowedAt) {
                        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                        this.nextUseAt = now + Math.round(this.delay.getValue() * 1000.0F);
                     }
                  }
               }
            }
         }
      }
   }

   private void beginRestock(int target, int source) {
      if (target >= 0 && target < 9 && source >= 9) {
         this.restockTarget = target;
         this.restockSource = source;
         this.restockState = 1;
         this.restockWait = 0;
      }
   }

   private void tickRestock() {
      if (this.restockWait > 0) {
         this.restockWait--;
      } else if (mc.player != null && mc.interactionManager != null) {
         int syncId = mc.player.currentScreenHandler.syncId;
         switch (this.restockState) {
            case 1:
               mc.interactionManager.clickSlot(syncId, this.toScreen(this.restockSource), 0, SlotActionType.PICKUP, mc.player);
               this.restockState = 2;
               break;
            case 2:
               mc.interactionManager.clickSlot(syncId, this.toScreen(this.restockTarget), 0, SlotActionType.PICKUP, mc.player);
               this.restockState = 3;
               break;
            case 3:
               mc.interactionManager.clickSlot(syncId, this.toScreen(this.restockSource), 0, SlotActionType.PICKUP, mc.player);
               long now = System.currentTimeMillis();
               this.useAllowedAt = now + 100L;
               this.nextUseAt = now + Math.round(this.delay.getValue() * 1000.0F);
               this.cancelRestock();
               return;
         }

         this.restockWait = 4;
      } else {
         this.cancelRestock();
      }
   }

   private void cancelRestock() {
      this.restockState = 0;
      this.restockSource = -1;
      this.restockTarget = -1;
      this.restockWait = 0;
   }

   private int findHotbar(PlayerInventory inv) {
      int sel = inv.getSelectedSlot();
      if (this.isFirework(inv.getStack(sel)) && inv.getStack(sel).getCount() > 1) {
         return sel;
      } else {
         for (int i = 0; i < 9; i++) {
            if (this.isFirework(inv.getStack(i)) && inv.getStack(i).getCount() > 1) {
               return i;
            }
         }

         if (this.isFirework(inv.getStack(sel))) {
            return sel;
         } else {
            for (int ix = 0; ix < 9; ix++) {
               if (this.isFirework(inv.getStack(ix))) {
                  return ix;
               }
            }

            return -1;
         }
      }
   }

   private int findInventory(PlayerInventory inv) {
      int best = -1;
      int bestCount = 0;

      for (int i = 9; i < 36; i++) {
         ItemStack s = inv.getStack(i);
         if (this.isFirework(s) && s.getCount() > bestCount) {
            best = i;
            bestCount = s.getCount();
         }
      }

      return best;
   }

   private int toScreen(int slot) {
      return slot < 9 ? 36 + slot : slot;
   }

   private boolean isFirework(ItemStack s) {
      return s != null && s.isOf(Items.FIREWORK_ROCKET);
   }
}
