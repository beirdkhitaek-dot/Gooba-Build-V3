package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;

@ModuleInfo(
   name = "Watermark",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows the Goobaa logo bar with your name, FPS, ping, time, BPS and TPS - pick which parts to show, or split them into separate pieces to drag around",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class WatermarkHud extends Module {
   public final MultiBooleanSetting parts = new MultiBooleanSetting(
      this,
      "Parts",
      new BooleanSetting("Logo", true),
      new BooleanSetting("Username", true),
      new BooleanSetting("FPS", true),
      new BooleanSetting("Ping", true),
      new BooleanSetting("Time", true),
      new BooleanSetting("Coordinates", true),
      new BooleanSetting("BPS", true),
      new BooleanSetting("TPS", true)
   );
   public final BooleanSetting split = new BooleanSetting(this, "Split parts", false);
   public final StringSetting joins = new StringSetting(this, "Joins", "").setVisible(() -> false);
}
