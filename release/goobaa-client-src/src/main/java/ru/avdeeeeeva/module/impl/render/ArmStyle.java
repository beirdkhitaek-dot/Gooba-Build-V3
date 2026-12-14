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
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Arm Style",
   desc = "Clean first-person arms: hoodie sleeve, glove, solid colour, hologram or hidden",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class ArmStyle extends Module {
   public final ModeSetting style = new ModeSetting(this, "Style", "Sleeve", "Glove", "Sleeve & Glove", "Solid", "Hologram", "Hidden");
   public final ColorSetting main = new ColorSetting(this, "Main Color", new Color(28, 27, 36).getRGB()).setVisible(() -> !this.style.is("Hidden"));
   public final BooleanSetting themeAccent = new BooleanSetting(this, "Theme Accent", true).setVisible(() -> !this.style.is("Hidden"));
   public final ColorSetting accent = new ColorSetting(this, "Accent Color", new Color(181, 140, 255).getRGB())
      .setVisible(() -> !this.style.is("Hidden") && !this.themeAccent.getValue());
   public final BooleanSetting cuff = new BooleanSetting(this, "Cuff", true)
      .setVisible(() -> this.style.is("Sleeve") || this.style.is("Glove") || this.style.is("Sleeve & Glove"));
   public final BooleanSetting gradient = new BooleanSetting(this, "Gradient", true).setVisible(() -> this.style.is("Solid"));

   public static ArmStyle get() {
      return Instance.get(ArmStyle.class);
   }

   int mainColor() {
      return this.main.getValue() & 16777215;
   }

   int accentColor() {
      return (this.themeAccent.getValue() ? Palette.soft(ColorUtil.getClientColor1(0) & 16777215) : this.accent.getValue()) & 16777215;
   }
}
