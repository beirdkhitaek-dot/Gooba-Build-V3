package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Fast Place",
   category = Category.OTHER,
   subcategory = Subcategory.BASE,
   desc = "Allows you to place blocks and use items at high speeds."
)
@Environment(EnvType.CLIENT)
public class FastPlace extends Module {
   public final BooleanSetting blocks = new BooleanSetting(this, "Blocks", true);
   public final BooleanSetting xp = new BooleanSetting(this, "XP", true);
   public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 4.0F, 1.0F);

   public int getItemUseCooldown(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return 4;
      } else if (mc.player != null && stack.getMaxUseTime(mc.player) > 0) {
         return 4;
      } else if (this.blocks.getValue() && stack.getItem() instanceof BlockItem) {
         return Math.round(this.delay.getValue());
      } else {
         return this.xp.getValue() && stack.isOf(Items.EXPERIENCE_BOTTLE) ? Math.round(this.delay.getValue()) : 4;
      }
   }
}
