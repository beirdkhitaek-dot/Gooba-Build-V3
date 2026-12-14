package ru.avdeeeeeva.utils.aura;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class TriggerUAttack implements IMinecraft {
   public static int getAxeSlot() {
      if (mc.player == null) {
         return -1;
      } else {
         for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).getItem() instanceof AxeItem) {
               return slot;
            }
         }

         return -1;
      }
   }

   public static Runnable[] hitShieldBreakTaskForUse(LivingEntity target, boolean enabled) {
      Runnable[] task = new Runnable[]{() -> {}, () -> {}};
      if (enabled && mc.player != null && target instanceof PlayerEntity player && player.isBlocking()) {
         ItemStack mainHand = player.getMainHandStack();
         ItemStack offHand = player.getOffHandStack();
         if (!mainHand.isOf(Items.SHIELD) && !offHand.isOf(Items.SHIELD)) {
            return task;
         } else {
            int axeSlot = getAxeSlot();
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            if (axeSlot >= 0 && axeSlot != selectedSlot) {
               task[0] = () -> {
                  if (mc.getNetworkHandler() != null) {
                     mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(axeSlot));
                  }
               };
               task[1] = () -> {
                  if (mc.getNetworkHandler() != null) {
                     mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                  }
               };
               return task;
            } else {
               return task;
            }
         }
      } else {
         return task;
      }
   }

   private TriggerUAttack() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
