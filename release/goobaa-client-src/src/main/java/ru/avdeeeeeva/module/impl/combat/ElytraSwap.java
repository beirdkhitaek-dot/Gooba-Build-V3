package ru.avdeeeeeva.module.impl.combat;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "Elytra Swap",
   desc = "Swaps between your elytra and chestplate on a key",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class ElytraSwap extends Module {
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", 71, true);
   public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final BooleanSetting switchBack = new BooleanSetting(this, "Switch Back", true);
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Delay", 0.0F, 0.0F, 20.0F, 1.0F).setVisible(this.switchBack::getValue);
   public final BooleanSetting moveToSlot = new BooleanSetting(this, "Move To Slot", true);
   public final SliderSetting elytraSlot = new SliderSetting(this, "Elytra Slot", 9.0F, 1.0F, 9.0F, 1.0F).setVisible(this.moveToSlot::getValue);
   private boolean active;
   private boolean used;
   private boolean selected;
   private int ticks;
   private int restoreTicks;
   private int activationCooldown;
   private int previousSlot = -1;

   @Override
   protected void onEnable() {
      this.reset();
   }

   private void reset() {
      this.previousSlot = -1;
      this.restoreTicks = this.ticks = 0;
      this.active = this.used = this.selected = false;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.currentScreen == null && mc.player != null && mc.interactionManager != null) {
         if (this.activationCooldown > 0) {
            this.activationCooldown--;
         } else if (CombatUtil.isPressed(this.activateKey.get())) {
            this.active = true;
            this.activationCooldown = 4;
         }

         if (this.active) {
            if (this.previousSlot == -1) {
               this.previousSlot = mc.player.getInventory().getSelectedSlot();
            }

            if (this.ticks < Math.round(this.delay.getValue())) {
               this.ticks++;
            } else {
               Predicate<Item> wanted = mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
                  ? CombatUtil::isChestArmor
                  : item -> item == Items.ELYTRA;
               if (!this.selected) {
                  if (!CombatUtil.selectItem(wanted)) {
                     if (!this.moveToSlot.getValue()) {
                        this.reset();
                        return;
                     }

                     int inventorySlot = -1;

                     for (int slot = 9; slot < 36; slot++) {
                        if (wanted.test(mc.player.getInventory().getStack(slot).getItem())) {
                           inventorySlot = slot;
                           break;
                        }
                     }

                     if (inventorySlot == -1) {
                        this.reset();
                        return;
                     }

                     mc.interactionManager
                        .clickSlot(
                           mc.player.currentScreenHandler.syncId, inventorySlot, Math.round(this.elytraSlot.getValue()) - 1, SlotActionType.SWAP, mc.player
                        );
                     this.ticks = 0;
                     return;
                  }

                  this.selected = true;
               }

               if (!this.used) {
                  mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                  mc.player.swingHand(Hand.MAIN_HAND);
                  this.used = true;
               }

               if (this.switchBack.getValue()) {
                  if (this.restoreTicks < Math.round(this.switchDelay.getValue())) {
                     this.restoreTicks++;
                     return;
                  }

                  CombatUtil.selectSlot(this.previousSlot);
               }

               this.reset();
            }
         }
      }
   }
}
