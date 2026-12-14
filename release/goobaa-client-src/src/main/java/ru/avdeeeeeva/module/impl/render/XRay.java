package ru.avdeeeeeva.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "X-Ray",
   desc = "See the glowing skeleton inside players and mobs",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class XRay extends Module {
   public final ModeSetting look = new ModeSetting(this, "Look", "Radiograph", "Dark", "Stick Figure");
   public final BooleanSetting self = new BooleanSetting(this, "Yourself", true);
   public final BooleanSetting players = new BooleanSetting(this, "Other Players", true);
   public final BooleanSetting mobs = new BooleanSetting(this, "Mobs", true);
   public final BooleanSetting pets = new BooleanSetting(this, "Pets", true);
   public final BooleanSetting throughWalls = new BooleanSetting(this, "Through Walls", true);
   public final SliderSetting glow = new SliderSetting(this, "Glow", 1.0F, 0.3F, 2.0F, 0.05F);
   public final BooleanSetting theme = new BooleanSetting(this, "Theme Colors", true);
   public final ColorSetting color = new ColorSetting(this, "Color", new Color(190, 150, 255).getRGB()).setVisible(() -> !this.theme.getValue());

   public static XRay get() {
      return Instance.get(XRay.class);
   }

   int tint() {
      return Palette.soft((this.theme.getValue() ? ColorUtil.getClientColor1(0) : this.color.getValue()) & 16777215);
   }
}
