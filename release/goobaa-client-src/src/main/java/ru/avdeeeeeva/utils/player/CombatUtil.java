package ru.avdeeeeeva.utils.player;

import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.InputUtil;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.Registries;
import net.minecraft.component.DataComponentTypes;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class CombatUtil implements IMinecraft {
   private CombatUtil() {
   }

   public static boolean isPressed(int key) {
      if (key >= 0 && mc.getWindow() != null) {
         return key <= 7 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key) == 1 : InputUtil.isKeyPressed(mc.getWindow(), key);
      } else {
         return false;
      }
   }

   public static boolean mouseDown(int button) {
      return mc.getWindow() != null && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), button) == 1;
   }

   public static boolean selectStack(Predicate<ItemStack> filter) {
      if (mc.player == null) {
         return false;
      } else {
         for (int slot = 0; slot < 9; slot++) {
            if (filter.test(mc.player.getInventory().getStack(slot))) {
               WeaponSwapUtil.select(slot);
               return true;
            }
         }

         return false;
      }
   }

   public static boolean selectItem(Item item) {
      return selectStack(stack -> stack.isOf(item));
   }

   public static boolean selectItem(Predicate<Item> filter) {
      return selectStack(stack -> filter.test(stack.getItem()));
   }

   public static void selectSlot(int slot) {
      WeaponSwapUtil.select(slot);
   }

   public static boolean hasEnchantment(ItemStack stack, RegistryKey<Enchantment> enchantment) {
      return WeaponSwapUtil.level(stack, enchantment) > 0;
   }

   public static boolean isChestArmor(Item item) {
      if (item == Items.ELYTRA) {
         return false;
      } else {
         EquippableComponent equippable = (EquippableComponent)item.getComponents().get(DataComponentTypes.EQUIPPABLE);
         return equippable != null && equippable.slot() == EquipmentSlot.CHEST;
      }
   }

   public static boolean isFriend(PlayerEntity player) {
      return player != null
         && Client.get() != null
         && Client.get().friendManager() != null
         && Client.get().friendManager().isFriend(player.getName().getString());
   }

   public static Item parseItem(String id) {
      if (id != null && !id.isBlank()) {
         Identifier identifier = Identifier.tryParse(id.trim().toLowerCase(Locale.ROOT));
         return identifier != null && Registries.ITEM.containsId(identifier) ? (Item)Registries.ITEM.get(identifier) : null;
      } else {
         return null;
      }
   }

   public static boolean holdingItem(String id) {
      Item item = parseItem(id);
      return mc.player != null && (item == null ? mc.player.getMainHandStack().isEmpty() : mc.player.getMainHandStack().isOf(item));
   }
}
