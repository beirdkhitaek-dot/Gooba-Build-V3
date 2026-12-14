package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Auto Sell Axe",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Switches to a netherite axe in the hotbar and holds left click"
)
@Environment(EnvType.CLIENT)
public class AutoSellAxe extends Module {
   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.currentScreen == null && mc.options != null) {
         if (!mc.player.getMainHandStack().isOf(Items.NETHERITE_AXE)) {
            int axeSlot = this.findNetheriteAxeHotbarSlot();
            if (axeSlot < 0) {
               mc.options.attackKey.setPressed(false);
               return;
            }

            mc.player.getInventory().setSelectedSlot(axeSlot);
            if (mc.player.networkHandler != null) {
               mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(axeSlot));
            }
         }

         mc.options.attackKey.setPressed(true);
      } else if (mc.options != null) {
         mc.options.attackKey.setPressed(false);
      }
   }

   private int findNetheriteAxeHotbarSlot() {
      if (mc.player == null) {
         return -1;
      } else {
         for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty() && stack.isOf(Items.NETHERITE_AXE)) {
               return slot;
            }
         }

         return -1;
      }
   }

   @Override
   protected void onDisable() {
      if (mc.options != null) {
         mc.options.attackKey.setPressed(false);
      }
   }
}
