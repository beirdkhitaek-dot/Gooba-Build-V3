package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.Items;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.FocusedSlotAccess;

@ModuleInfo(
   name = "Hover Totem",
   desc = "Equips the totem under your mouse in the inventory",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class HoverTotem extends Module {
   public final SliderSetting tickDelay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final BooleanSetting hotbarTotem = new BooleanSetting(this, "Hotbar Totem", true);
   public final SliderSetting hotbarSlot = new SliderSetting(this, "Hotbar Slot", 1.0F, 1.0F, 9.0F, 1.0F).setVisible(this.hotbarTotem::getValue);
   public final BooleanSetting autoSwitch = new BooleanSetting(this, "Auto Switch", false).setVisible(this.hotbarTotem::getValue);
   private int remainingTicks;

   @Override
   protected void onEnable() {
      this.resetDelay();
   }

   private void resetDelay() {
      this.remainingTicks = Math.round(this.tickDelay.getValue());
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.interactionManager != null) {
         if (mc.currentScreen instanceof InventoryScreen inventory) {
            Slot hovered = ((FocusedSlotAccess)inventory).goobaa$getFocusedSlot();
            if (hovered != null && hovered.getIndex() <= 35) {
               int destination = Math.round(this.hotbarSlot.getValue()) - 1;
               if (this.autoSwitch.getValue()) {
                  mc.player.getInventory().setSelectedSlot(destination);
               }

               if (hovered.getStack().isOf(Items.TOTEM_OF_UNDYING)) {
                  if (this.remainingTicks > 0) {
                     this.remainingTicks--;
                  } else {
                     int button;
                     if (!mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
                        button = 40;
                     } else {
                        if (!this.hotbarTotem.getValue() || mc.player.getInventory().getStack(destination).isOf(Items.TOTEM_OF_UNDYING)) {
                           return;
                        }

                        button = destination;
                     }

                     mc.interactionManager
                        .clickSlot(((PlayerScreenHandler)inventory.getScreenHandler()).syncId, hovered.getIndex(), button, SlotActionType.SWAP, mc.player);
                     this.resetDelay();
                  }
               }
            }
         } else {
            this.resetDelay();
         }
      }
   }
}
