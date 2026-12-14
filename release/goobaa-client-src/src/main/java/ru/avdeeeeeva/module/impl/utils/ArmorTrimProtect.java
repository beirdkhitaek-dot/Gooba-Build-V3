package ru.avdeeeeeva.module.impl.utils;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.component.DataComponentTypes;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Armor Trim Protect",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT,
   desc = "Shows your armor without its trims"
)
@Environment(EnvType.CLIENT)
public class ArmorTrimProtect extends Module {
   public BooleanSetting onlySelf = new BooleanSetting(this, "Only Self", true);
   public BooleanSetting items = new BooleanSetting(this, "Hide On Items", true);
   private static final Map<ItemStack, ArmorTrimProtect.Stripped> STRIPPED = new WeakHashMap<>();

   private static ArmorTrimProtect active() {
      Client client = Client.get();
      if (client != null && client.moduleManager() != null) {
         ArmorTrimProtect module = client.moduleManager().get(ArmorTrimProtect.class);
         return module != null && module.isEnabled() ? module : null;
      } else {
         return null;
      }
   }

   public static boolean hasTrim(ItemStack stack) {
      return stack != null && !stack.isEmpty() && stack.get(DataComponentTypes.TRIM) != null;
   }

   public static ItemStack wornArmor(ItemStack stack, boolean self) {
      if (!hasTrim(stack)) {
         return stack;
      } else {
         ArmorTrimProtect module = active();
         return module == null || module.onlySelf.getValue() && !self ? stack : strip(stack);
      }
   }

   public static ItemStack item(ItemStack stack, boolean self) {
      if (!hasTrim(stack)) {
         return stack;
      } else {
         ArmorTrimProtect module = active();
         return module == null || !module.items.getValue() || module.onlySelf.getValue() && !self ? stack : strip(stack);
      }
   }

   private static ItemStack strip(ItemStack stack) {
      Object trim = stack.get(DataComponentTypes.TRIM);
      ArmorTrimProtect.Stripped cached = STRIPPED.get(stack);
      if (cached != null && cached.trim == trim && cached.count == stack.getCount()) {
         return cached.copy;
      } else {
         ItemStack copy = stack.copy();
         copy.remove(DataComponentTypes.TRIM);
         STRIPPED.put(stack, new ArmorTrimProtect.Stripped(trim, stack.getCount(), copy));
         return copy;
      }
   }

   private record Stripped(Object trim, int count, ItemStack copy) {
   }
}
