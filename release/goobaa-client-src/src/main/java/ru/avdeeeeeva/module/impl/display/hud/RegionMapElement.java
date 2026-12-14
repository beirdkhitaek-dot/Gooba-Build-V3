package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.RegionKeysSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Region Map",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Mini map of server regions around you with your position"
)
@Environment(EnvType.CLIENT)
public class RegionMapElement extends Module {
   public final MultiBooleanSetting display = new MultiBooleanSetting(
      this,
      "Display",
      new BooleanSetting("Coordinates", true),
      new BooleanSetting("Region Labels", true),
      new BooleanSetting("Grid", true),
      new BooleanSetting("Player Indicator", true)
   );
   public final BooleanSetting advancedMap = new BooleanSetting(this, "Advanced Map", false);
   public final BooleanSetting showKeyEditor = new BooleanSetting(this, "Show Key Editor", true).setVisible(this.advancedMap::getValue);
   public final RegionKeysSetting keys = new RegionKeysSetting(
         this,
         "Keys",
         "Glitched (no RTP spots)|ffbe3cdc|89,90,97;Good for media / baltop|ff4682dc|4,5,8,30;Good for media / other bases|ffaaaaaa|2,7,28,29,32,34,59,86,88,98,99,109,112,113"
      )
      .setVisible(() -> this.advancedMap.getValue() && this.showKeyEditor.getValue());
   public final SliderSetting cellSize = new SliderSetting(this, "Cell Size", 22.0F, 12.0F, 30.0F, 1.0F);
   public final SliderSetting opacity = new SliderSetting(this, "Opacity", 0.75F, 0.1F, 1.0F, 0.05F);
   public final SliderSetting labelSize = new SliderSetting(this, "Label Size", 0.9F, 0.5F, 1.5F, 0.05F);
   public final SliderSetting playerSize = new SliderSetting(this, "Player Size", 9.0F, 5.0F, 20.0F, 0.5F)
      .setVisible(() -> this.display.getValue("Player Indicator"));
}
