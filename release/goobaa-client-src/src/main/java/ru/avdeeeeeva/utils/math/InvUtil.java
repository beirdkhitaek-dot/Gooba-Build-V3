package ru.avdeeeeeva.utils.math;

import java.util.stream.IntStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class InvUtil implements IMinecraft {
   public static int getItemInHotBar(Item item) {
      return IntStream.range(0, 9).filter(i -> mc.player.getInventory().getStack(i).getItem().equals(item)).findFirst().orElse(-1);
   }

   public static int getItemIndex(Item item) {
      if (mc.player == null) {
         return -1;
      } else {
         for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (mc.player.getInventory().getStack(i).getItem() == item) {
               return i;
            }
         }

         return -1;
      }
   }

   public static void addTaskWithLock(Runnable task, long delayMs) {
      if (mc.player != null) {
         setMovementKeys(false);
         new Thread(() -> {
            try {
               Thread.sleep(30L);
               mc.execute(() -> {
                  if (task != null) {
                     task.run();
                  }
               });
               Thread.sleep(delayMs);
               mc.execute(() -> setMovementKeys(true));
            } catch (InterruptedException var4) {
               mc.execute(() -> setMovementKeys(true));
            }
         }).start();
      }
   }

   private static void setMovementKeys(boolean state) {
      KeyBinding[] movementKeys = new KeyBinding[]{
         mc.options.forwardKey,
         mc.options.backKey,
         mc.options.leftKey,
         mc.options.rightKey,
         mc.options.jumpKey,
         mc.options.sprintKey
      };
      long handle = mc.getWindow().getHandle();

      for (KeyBinding keyBinding : movementKeys) {
         boolean pressed = state && InputUtil.isKeyPressed(mc.getWindow(), keyBinding.getDefaultKey().getCode());
         keyBinding.setPressed(pressed);
      }
   }

   public static boolean doesHotbarHaveItem(Item item) {
      if (mc.player == null) {
         return false;
      } else {
         for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).getItem() == item) {
               return true;
            }
         }

         return false;
      }
   }

   public static void inventorySwapClick(Item item, boolean rotation) {
      if (mc.player != null && mc.interactionManager != null) {
         int index = getItemIndex(item);
         if (index != -1) {
            int currentSlot = mc.player.getInventory().getSelectedSlot();
            if (index < 9) {
               if (index != currentSlot) {
                  mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(index));
               }

               mc.player.networkHandler.sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, mc.player.getYaw(), mc.player.getPitch()));
               if (index != currentSlot) {
                  mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(currentSlot));
               }
            } else {
               mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, index, currentSlot, SlotActionType.SWAP, mc.player);
               mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(currentSlot));
               mc.player.networkHandler.sendPacket(new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, 0, mc.player.getYaw(), mc.player.getPitch()));
               mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(currentSlot));
               mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, index, currentSlot, SlotActionType.SWAP, mc.player);
            }
         }
      }
   }

   public static int find(Item item) {
      int slot = -1;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (!stack.isEmpty() && stack.getItem() == item) {
            slot = i;
            break;
         }
      }

      if (slot < 9 && slot != -1) {
         slot += 36;
      }

      return slot;
   }

   public static int find(Item item, boolean ignoreEnchanted) {
      return find(item, ignoreEnchanted, false);
   }

   public static int find(Item item, boolean ignoreEnchanted, boolean onlyEnchanted) {
      int slot = -1;
      if (onlyEnchanted) {
         for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() == item && stack.hasEnchantments()) {
               slot = i;
               break;
            }
         }
      } else {
         for (int ix = 0; ix < 36; ix++) {
            ItemStack stack = mc.player.getInventory().getStack(ix);
            if (!stack.isEmpty() && stack.getItem() == item && !stack.hasEnchantments()) {
               slot = ix;
               break;
            }
         }

         if (slot == -1 && !ignoreEnchanted) {
            for (int ixx = 0; ixx < 36; ixx++) {
               ItemStack stack = mc.player.getInventory().getStack(ixx);
               if (!stack.isEmpty() && stack.getItem() == item) {
                  slot = ixx;
                  break;
               }
            }
         }
      }

      if (slot < 9 && slot != -1) {
         slot += 36;
      }

      return slot;
   }

   private InvUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
