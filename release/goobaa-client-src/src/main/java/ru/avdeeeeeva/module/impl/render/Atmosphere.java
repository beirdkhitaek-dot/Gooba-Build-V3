package ru.avdeeeeeva.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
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
   name = "Atmosphere",
   desc = "Aurora sky, bloom, dream grade, Chroma, Cyberspace, shooting stars and floating cubes",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class Atmosphere extends Module {
   public final ModeSetting world = new ModeSetting(this, "World", "Normal", "Chroma", "Cyberspace");
   public final ModeSetting chroma = new ModeSetting(this, "Colour Comes Back", "Where You Go", "Around You").setVisible(() -> this.world.is("Chroma"));
   public final SliderSetting radius = new SliderSetting(this, "Colour Radius", 7.0F, 3.0F, 20.0F, 0.5F).setVisible(() -> this.world.is("Chroma"));
   public final BooleanSetting darkSky = new BooleanSetting(this, "Dark Sky", false).setVisible(() -> this.world.is("Cyberspace"));
   public final ModeSetting sky = new ModeSetting(this, "Sky", "Violet Aurora", "Normal");
   public final BooleanSetting planet = new BooleanSetting(this, "Planet", true).setVisible(() -> this.sky.is("Violet Aurora"));
   public final BooleanSetting skyLight = new BooleanSetting(this, "Sky Lights World", true).setVisible(() -> this.sky.is("Violet Aurora"));
   public final BooleanSetting skyGrid = new BooleanSetting(this, "Sky Grid", false);
   public final BooleanSetting shootingStars = new BooleanSetting(this, "Shooting Stars", true);
   public final SliderSetting starAmount = new SliderSetting(this, "Star Amount", 1.0F, 0.2F, 3.0F, 0.1F).setVisible(this.shootingStars::getValue);
   public final BooleanSetting cubes = new BooleanSetting(this, "Floating Cubes", false);
   public final SliderSetting cubeAmount = new SliderSetting(this, "Cube Amount", 1.0F, 0.2F, 3.0F, 0.1F).setVisible(this.cubes::getValue);
   public final BooleanSetting bloom = new BooleanSetting(this, "Bloom", true);
   public final SliderSetting bloomStrength = new SliderSetting(this, "Bloom Strength", 0.55F, 0.1F, 2.5F, 0.05F).setVisible(this.bloom::getValue);
   public final SliderSetting bloomSize = new SliderSetting(this, "Bloom Size", 1.2F, 0.4F, 2.0F, 0.05F).setVisible(this.bloom::getValue);
   public final SliderSetting bloomThreshold = new SliderSetting(this, "Bloom Threshold", 0.8F, 0.3F, 0.98F, 0.01F).setVisible(this.bloom::getValue);
   public final BooleanSetting grade = new BooleanSetting(this, "Dream Grade", true);
   public final SliderSetting gradeStrength = new SliderSetting(this, "Grade Strength", 0.45F, 0.1F, 1.5F, 0.05F).setVisible(this.grade::getValue);
   public final SliderSetting vignette = new SliderSetting(this, "Vignette", 0.22F, 0.0F, 0.9F, 0.05F);
   public final BooleanSetting theme = new BooleanSetting(this, "Theme Colors", true);
   public final ColorSetting color = new ColorSetting(this, "Color", new Color(181, 140, 255).getRGB()).setVisible(() -> !this.theme.getValue());
   public static long testNow = -1L;

   public static Atmosphere get() {
      return Instance.get(Atmosphere.class);
   }

   static long now() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }

   int tint() {
      int c = this.theme.getValue() ? ColorUtil.getClientColor1(0) : this.color.getValue();
      return Palette.soft(c & 16777215);
   }

   @Override
   protected void onEnable() {
      super.onEnable();
      AtmosphereFx.enabled(now());
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      AtmosphereFx.reset();
   }

   @EventHandler(
      priority = 400
   )
   public void onRender(EventRender3D e) {
      if (mc.world != null && mc.player != null && this.cubes.getValue()) {
         AtmosphereFx.cubes(
            e.getMatrixStack().peek().getPositionMatrix(), mc.gameRenderer.getCamera().getCameraPos(), now(), this.cubeAmount.getValue(), this.tint()
         );
      }
   }
}
