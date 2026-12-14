package ru.avdeeeeeva.module.impl.render;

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
   name = "Custom Glint",
   desc = "Your sword, pickaxe and armour made of nebula, void, magma, amethyst and more",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class CustomGlint extends Module {
   static final String[] STYLES = new String[]{"Nebula", "Void", "Abyss", "Ender", "Inferno", "Amethyst", "Aurora", "Toxic", "Solar", "Cosmos"};
   private static final int[][] STYLE_COLORS = new int[][]{
      {7028697, 15764710},
      {8006911, 14183423},
      {1998806, 7336191},
      {2078886, 10185727},
      {16730642, 16761402},
      {9125856, 15181567},
      {3137696, 10185727},
      {4575518, 13172538},
      {16738842, 16769146},
      {7240959, 16748512}
   };
   public final ModeSetting style = new ModeSetting(this, "Style", STYLES);
   public final ModeSetting finish = new ModeSetting(this, "Finish", "Full", "Blend", "Overlay");
   public final ModeSetting colors = new ModeSetting(this, "Colors", "Style", "Theme", "Custom");
   public final ColorSetting colorA = new ColorSetting(this, "Color 1", -8696321).setVisible(() -> this.colors.is("Custom"));
   public final ColorSetting colorB = new ColorSetting(this, "Color 2", -877569).setVisible(() -> this.colors.is("Custom"));
   public final SliderSetting strength = new SliderSetting(this, "Strength", 1.0F, 0.1F, 1.0F, 0.05F);
   public final SliderSetting size = new SliderSetting(this, "Pattern Size", 1.0F, 0.4F, 3.0F, 0.05F);
   public final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.0F, 3.0F, 0.05F);
   public final SliderSetting glow = new SliderSetting(this, "Glow", 1.0F, 0.0F, 1.0F, 0.05F);
   public final BooleanSetting reverse = new BooleanSetting(this, "Reverse Flow", false);
   public final ModeSetting applyTo = new ModeSetting(this, "Apply To", "Enchanted", "All");
   public final BooleanSetting inventory = new BooleanSetting(this, "Inventory & Hotbar", true);
   public final BooleanSetting held = new BooleanSetting(this, "Held Items", true);
   public final BooleanSetting dropped = new BooleanSetting(this, "Dropped Items", true);
   public final BooleanSetting frames = new BooleanSetting(this, "Item Frames", true);
   public final BooleanSetting armor = new BooleanSetting(this, "Worn Armor", true);

   public static String[] styles() {
      return (String[])STYLES.clone();
   }

   public static CustomGlint get() {
      return Instance.get(CustomGlint.class);
   }

   public static boolean active() {
      CustomGlint g = get();
      return g != null && g.isEnabled();
   }

   int styleIndex() {
      for (int i = 0; i < STYLES.length; i++) {
         if (this.style.is(STYLES[i])) {
            return i;
         }
      }

      return 0;
   }

   int colorA() {
      if (this.colors.is("Custom")) {
         return this.colorA.getValue() & 16777215;
      } else {
         return this.colors.is("Theme") ? ColorUtil.getClientColor1(0) & 16777215 : STYLE_COLORS[this.styleIndex()][0];
      }
   }

   int colorB() {
      if (this.colors.is("Custom")) {
         return this.colorB.getValue() & 16777215;
      } else {
         return this.colors.is("Theme") ? ShockwaveFx.mix(ColorUtil.getClientColor1(0) | 0xFF000000, -1, 0.55F) & 16777215 : STYLE_COLORS[this.styleIndex()][1];
      }
   }

   float show() {
      return this.finish.is("Full") ? 0.0F : (this.finish.is("Blend") ? 0.5F : 1.0F);
   }
}
