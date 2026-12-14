package ru.avdeeeeeva.utils.player;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class WeaponSwapUtil implements IMinecraft {
   private WeaponSwapUtil() {
   }

   public static int level(ItemStack stack, RegistryKey<Enchantment> enchantment) {
      return mc.world != null && !stack.isEmpty()
         ? mc.world
            .getRegistryManager()
            .getOptional(RegistryKeys.ENCHANTMENT)
            .flatMap(registry -> registry.getEntry(enchantment.getValue()))
            .map(entry -> EnchantmentHelper.getLevel(entry, stack))
            .orElse(0)
         : 0;
   }

   public static int find(Predicate<ItemStack> weapon, RegistryKey<Enchantment> enchantment) {
      if (mc.player == null) {
         return -1;
      } else {
         int bestSlot = -1;
         int bestLevel = 0;

         for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (weapon.test(stack)) {
               int level = level(stack, enchantment);
               if (level > bestLevel) {
                  bestSlot = slot;
                  bestLevel = level;
               }
            }
         }

         return bestSlot;
      }
   }

   public static void select(int slot) {
      if (mc.player != null && mc.interactionManager != null && slot >= 0 && slot <= 8 && mc.player.getInventory().getSelectedSlot() != slot) {
         mc.player.getInventory().setSelectedSlot(slot);
         mc.interactionManager.syncSelectedSlot();
      }
   }
}
