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
   name = "Block Outlines",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD,
   desc = "Replaces block outlines with animated theme-colored lines and smooth transitions."
)
@Environment(EnvType.CLIENT)
public class BlockOutlines extends Module {
   public final ModeSetting style = new ModeSetting(this, "Style", "3D", "Glass", "Lines", "Filled", "Corners", "Glow");
   public final ModeSetting color = new ModeSetting(this, "Color", "Theme", "Custom", "Gradient", "Rainbow", "Default");
   public final ColorSetting customColor = new ColorSetting(this, "Custom Color", 6080767)
      .setVisible(() -> this.color.is("Custom") || this.color.is("Gradient"));
   public final ColorSetting secondColor = new ColorSetting(this, "Second Color", 13134847).setVisible(() -> this.color.is("Gradient"));
   public final SliderSetting opacity = new SliderSetting(this, "Opacity", 1.0F, 0.1F, 1.0F, 0.05F);
   public final SliderSetting thickness = new SliderSetting(this, "Thickness", 2.0F, 0.5F, 5.0F, 0.5F);
   public final SliderSetting fillOpacity = new SliderSetting(this, "Fill Opacity", 0.22F, 0.0F, 0.8F, 0.02F)
      .setVisible(() -> this.style.is("Filled") || this.style.is("Lines") || this.style.is("Corners") || this.style.is("Glow"));
   public final SliderSetting cornerLength = new SliderSetting(this, "Corner Length", 0.25F, 0.1F, 0.5F, 0.05F).setVisible(() -> this.style.is("Corners"));
   public final BooleanSetting exactShape = new BooleanSetting(this, "Exact Shape", false)
      .setVisible(() -> this.style.is("Lines") || this.style.is("Glow") || this.style.is("Filled"));
   public final BooleanSetting seeThrough = new BooleanSetting(this, "See Through", false).setVisible(() -> !this.style.is("Glass"));
   public final SliderSetting hiddenOpacity = new SliderSetting(this, "Hidden Opacity", 0.35F, 0.05F, 1.0F, 0.05F)
      .setVisible(() -> this.seeThrough.getValue() && !this.style.is("Glass"));
   public final BooleanSetting animation = new BooleanSetting(this, "Animation", true);
   public final SliderSetting animationSpeed = new SliderSetting(this, "Animation Speed", 1.0F, 0.25F, 3.0F, 0.25F).setVisible(() -> this.animation.getValue());
   public final BooleanSetting pulse = new BooleanSetting(this, "Pulse", false);
   public final SliderSetting pulseSpeed = new SliderSetting(this, "Pulse Speed", 1.0F, 0.25F, 3.0F, 0.25F).setVisible(() -> this.pulse.getValue());
   public final BooleanSetting fadeIn = new BooleanSetting(this, "Fade In", true);
   public final BooleanSetting fadeOnChange = new BooleanSetting(this, "Fade On Change", true).setVisible(() -> this.fadeIn.getValue());
   public final BooleanSetting smoothTransitions = new BooleanSetting(this, "Transitions", true);
   public final SliderSetting transitionSpeed = new SliderSetting(this, "Transition Speed", 15.0F, 2.0F, 30.0F, 1.0F)
      .setVisible(() -> this.smoothTransitions.getValue());
   public final ModeSetting surface = new ModeSetting(this, "Surface", "Blur", "Mirror").setVisible(() -> this.style.is("Glass"));
   public final SliderSetting mirror = new SliderSetting(this, "Surface Strength", 0.6F, 0.0F, 1.0F, 0.05F).setVisible(() -> this.style.is("Glass"));
   public final SliderSetting glow = new SliderSetting(this, "Glow Strength", 0.85F, 0.0F, 1.0F, 0.05F);
   public final ModeSetting breakProgress = new ModeSetting(this, "Break Progress", "Fill", "Grow", "Off");
   public final BooleanSetting placePop = new BooleanSetting(this, "Place Pop", true);
   public final BooleanSetting smoothBreak = new BooleanSetting(this, "Smooth Break", true);
   public final BooleanSetting freecamTarget = new BooleanSetting(this, "Freecam Body Target", true);

   public static BlockOutlines get() {
      return Instance.get(BlockOutlines.class);
   }

   @EventHandler
   public void onRender(EventRender3D e) {
      if (mc.world != null) {
         BlockFx.render(e.getMatrixStack().peek().getPositionMatrix(), mc.gameRenderer.getCamera().getCameraPos());
      }
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      BlockFx.clear();
      BlockOutlineFx.reset();
   }

   private static double clock() {
      return BlockFx.now() / 1000.0;
   }

   public int colorAt(double along) {
      float speed = this.animation.getValue() ? this.animationSpeed.getValue() : 0.0F;
      if (this.color.is("Custom")) {
         return this.customColor.getValue() & 16777215;
      } else if (this.color.is("Default")) {
         return this.style.is("Glass") ? 14476267 : (this.style.is("Glow") ? 15922943 : 0);
      } else if (this.color.is("Gradient")) {
         double t = 0.5 + 0.5 * Math.sin(along * 1.6 - clock() * speed * 2.4);
         return ColorUtil.interpolateColor(this.customColor.getValue() | 0xFF000000, this.secondColor.getValue() | 0xFF000000, (float)t) & 16777215;
      } else if (this.color.is("Rainbow")) {
         float hue = (float)((along * 0.09 + clock() * 0.12 * Math.max(0.25F, speed)) % 1.0);
         return Color.HSBtoRGB(hue < 0.0F ? hue + 1.0F : hue, 0.62F, 1.0F) & 16777215;
      } else if (!this.animation.getValue()) {
         return ColorUtil.client() & 16777215;
      } else {
         int fadeSpeed = Math.max(2, Math.round(10.0F / this.animationSpeed.getValue()));
         int base = ColorUtil.getClientColor1(0);
         return ColorUtil.fade(fadeSpeed, (int)(along * 30.0), base, ColorUtil.multBright(base, 0.75F)) & 16777215;
      }
   }

   public float pulseFactor() {
      if (!this.pulse.getValue()) {
         return 1.0F;
      } else {
         double k = 0.5 + 0.5 * Math.cos(clock() * Math.PI * 2.0 * this.pulseSpeed.getValue().floatValue());
         return (float)(0.55 + 0.45 * k);
      }
   }
}
