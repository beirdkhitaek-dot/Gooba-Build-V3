package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Hitboxes",
   desc = "Expands player hitboxes to make targets easier to hit",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class HitBoxes extends Module {
   public final SliderSetting size = new SliderSetting(this, "Expansion", 0.5F, 0.0F, 2.0F, 0.05F);
   public final BooleanSetting renderExpansion = new BooleanSetting(this, "Render Expansion", true);

   public static HitBoxes get() {
      return Instance.get(HitBoxes.class);
   }

   public double getRenderExpansion() {
      return this.renderExpansion.getValue() ? this.size.getValue().floatValue() : 0.0;
   }
}
