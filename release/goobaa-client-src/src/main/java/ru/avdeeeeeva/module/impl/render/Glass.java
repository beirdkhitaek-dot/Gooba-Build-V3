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
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Glass",
   desc = "Draws players and mobs as clear glass with glowing edges",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class Glass extends Module {
   public final BooleanSetting self = new BooleanSetting(this, "Yourself", true);
   public final BooleanSetting players = new BooleanSetting(this, "Other Players", true);
   public final BooleanSetting mobs = new BooleanSetting(this, "Mobs", false);
   public final BooleanSetting armor = new BooleanSetting(this, "Armor As Glass", true);
   public final BooleanSetting hand = new BooleanSetting(this, "Your Hand", true);
   public final BooleanSetting heldItems = new BooleanSetting(this, "Held Items", true);
   public final BooleanSetting layers = new BooleanSetting(this, "Skin Layers", false);
   public final SliderSetting clarity = new SliderSetting(this, "Frost", 0.55F, 0.1F, 1.0F, 0.05F);
   public final SliderSetting edges = new SliderSetting(this, "Edge Glow", 1.0F, 0.0F, 2.0F, 0.05F);
   public final BooleanSetting sheen = new BooleanSetting(this, "Light Sweep", true);
   public final SliderSetting sheenSpeed = new SliderSetting(this, "Sweep Speed", 1.0F, 0.3F, 2.5F, 0.05F).setVisible(() -> this.sheen.getValue());
   public final BooleanSetting theme = new BooleanSetting(this, "Theme Colors", false);
   public final ColorSetting tint = new ColorSetting(this, "Tint", new Color(214, 196, 255).getRGB()).setVisible(() -> !this.theme.getValue());
   public final SliderSetting tintStrength = new SliderSetting(this, "Tint Strength", 0.45F, 0.0F, 1.0F, 0.05F);
   public final BooleanSetting armorOutline = new BooleanSetting(this, "Armor Outline", true).setVisible(() -> this.armor.getValue());
   public final BooleanSetting throughWalls = new BooleanSetting(this, "Through Walls", true);
   public static long testNow = -1L;

   public static Glass get() {
      return Instance.get(Glass.class);
   }

   int tintColor() {
      return this.theme.getValue() ? ShockwaveFx.mix(ColorUtil.getClientColor1(0), -1, 0.55F) : this.tint.getValue();
   }

   static long now() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }
}
