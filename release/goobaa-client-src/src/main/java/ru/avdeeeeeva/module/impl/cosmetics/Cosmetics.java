package ru.avdeeeeeva.module.impl.cosmetics;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.cosmetic.CosmeticRegistry;
import ru.avdeeeeeva.cosmetic.GoobaaPet;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Cosmetics",
   desc = "Wearable cosmetics",
   category = Category.COSMETICS,
   subcategory = Subcategory.BASE,
   autoEnabled = true,
   allowDisable = false
)
@Environment(EnvType.CLIENT)
public class Cosmetics extends Module {
   public final ModeSetting hat = new ModeSetting(this, "Hat", CosmeticRegistry.names("Hat"));
   public final ModeSetting wings = new ModeSetting(this, "Wings", CosmeticRegistry.names("Wings"));
   public final ModeSetting backpack = new ModeSetting(this, "Backpack", CosmeticRegistry.names("Backpack"));
   public final ModeSetting pet = new ModeSetting(this, "Pet", withSkinPets(CosmeticRegistry.names("Pet")));

   private static String[] withSkinPets(String[] names) {
      int extra = GoobaaPet.SKIN_OWNERS.size();
      String[] out = new String[names.length + extra];
      out[0] = names[0];
      int i = 1;

      for (String pet : GoobaaPet.SKIN_OWNERS.keySet()) {
         out[i++] = pet;
      }

      System.arraycopy(names, 1, out, 1 + extra, names.length - 1);
      return out;
   }

   public String skinPet() {
      String value = this.pet.getValue();
      return GoobaaPet.isSkinPet(value) ? value : null;
   }

   public boolean isSkinPet(String name) {
      return name.equals(this.pet.getValue());
   }

   public void toggleSkinPet(String name) {
      this.pet.set(this.isSkinPet(name) ? "None" : name);
   }

   public static Cosmetics get() {
      return Instance.get(Cosmetics.class);
   }

   public ModeSetting setting(String type) {
      return switch (type) {
         case "Hat" -> this.hat;
         case "Wings" -> this.wings;
         case "Backpack" -> this.backpack;
         default -> this.pet;
      };
   }

   public boolean isSelected(CosmeticRegistry.Entry entry) {
      return entry != null && entry.name().equals(this.setting(entry.type()).getValue());
   }

   public void toggle(CosmeticRegistry.Entry entry) {
      ModeSetting setting = this.setting(entry.type());
      setting.set(this.isSelected(entry) ? "None" : entry.name());
   }

   public List<CosmeticRegistry.Entry> selected() {
      List<CosmeticRegistry.Entry> result = new ArrayList<>();

      for (String type : CosmeticRegistry.TYPES) {
         CosmeticRegistry.Entry entry = CosmeticRegistry.byName(type, this.setting(type).getValue());
         if (entry != null) {
            result.add(entry);
         }
      }

      return result;
   }
}
