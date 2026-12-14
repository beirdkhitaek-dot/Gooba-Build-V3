package ru.avdeeeeeva.module.impl.render;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.HandRenderEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.screen.XmasTheme;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.HandShaderRenderer;

@ModuleInfo(
   name = "Shader Hands",
   desc = "Burning shader hands",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public final class HandShader extends Module {
   public final BooleanSetting fireEffect = new BooleanSetting(this, "Fire Effect", true);
   public final SliderSetting intensity = new SliderSetting(this, "Strength", 0.8F, 0.1F, 1.5F, 0.1F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.2F, 3.0F, 0.1F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting length = new SliderSetting(this, "Length", 0.55F, 0.1F, 1.0F, 0.01F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting smoke = new SliderSetting(this, "Smoke", 0.55F, 0.0F, 0.8F, 0.01F).setVisible(() -> this.fireEffect.getValue());
   public final BooleanSetting edgeGlow = new BooleanSetting(this, "Edge Glow", true).setVisible(() -> !this.fireEffect.getValue());
   public final SliderSetting glowStrength = new SliderSetting(this, "Glow Strength", 0.2F, 0.0F, 1.0F, 0.01F)
      .setVisible(() -> !this.fireEffect.getValue() && this.edgeGlow.getValue());
   public final BooleanSetting useItemColor = new BooleanSetting(this, "Item Color", true);
   public final BooleanSetting themeColor = new BooleanSetting(this, "Theme Color", true).setVisible(() -> !this.useItemColor.getValue());
   public final ColorSetting customColor = new ColorSetting(this, "Custom Color", -16711681)
      .setVisible(() -> !this.useItemColor.getValue() && !this.themeColor.getValue());
   public final SliderSetting trailFade = new SliderSetting(this, "Fire Power", 0.96F, 0.84F, 0.96F, 0.01F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting trailSoftness = new SliderSetting(this, "Fire Softness", 2.5F, 1.35F, 2.5F, 0.01F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting trailBlur = new SliderSetting(this, "Fire Blur", 3.0F, 1.55F, 3.0F, 0.01F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting handFade = new SliderSetting(this, "Hand Power", 0.9F, 0.68F, 0.9F, 0.01F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting handSoftness = new SliderSetting(this, "Hand Softness", 2.5F, 1.3F, 2.5F, 0.1F).setVisible(() -> this.fireEffect.getValue());
   public final SliderSetting handBlur = new SliderSetting(this, "Hand Bloom", 1.4F, 1.4F, 3.0F, 0.1F).setVisible(() -> this.fireEffect.getValue());
   private static HandShader instance;

   public HandShader() {
      instance = this;
   }

   public static HandShader getInstance() {
      return instance;
   }

   @Override
   protected void onEnable() {
      this.var126();
   }

   @Override
   protected void onDisable() {
      HandShaderRenderer.getInstance().setEnabled(false);
   }

   @EventHandler
   public void onTick(EventTick event) {
      this.var126();
   }

   @EventHandler
   public void onRenderHand(HandRenderEvent event) {
      if (this.isRendererActive()) {
         if (event.getPhase() == HandRenderEvent.Phase.PRE) {
            HandShaderRenderer.getInstance().captureSceneBeforeHands();
         } else {
            HandShaderRenderer.getInstance().captureSceneAfterHands();
            HandShaderRenderer.getInstance().renderFireEffect();
         }
      }
   }

   private void var126() {
      HandShaderRenderer renderer = HandShaderRenderer.getInstance();
      boolean shouldEnableRenderer = this.isEnabled() && this.isRendererActive();
      renderer.setEnabled(shouldEnableRenderer);
      if (shouldEnableRenderer) {
         boolean fire = this.fireEffect.getValue();
         Glass glass = Glass.get();
         boolean glassHand = glass != null && glass.isEnabled() && glass.hand.getValue();
         renderer.setGlassHand(glassHand);
         renderer.setFireEffectEnabled(fire);
         renderer.setEdgeGlowEnabled(!fire && this.edgeGlow.getValue());
         renderer.setGlowStrength(this.glowStrength.getValue());
         renderer.setEdgeGlowItemColors(this.useItemColor.getValue() && !glassHand);
         renderer.setIntensity(this.intensity.getValue());
         renderer.setRadius(0.35F);
         renderer.setSpeed(this.speed.getValue());
         renderer.setFlameHeight(this.length.getValue());
         renderer.setTrailFade(this.trailFade.getValue());
         renderer.setTrailSoftness(this.trailSoftness.getValue());
         renderer.setTrailBlurRadius(this.trailBlur.getValue());
         renderer.setHandFade(this.handFade.getValue());
         renderer.setHandSoftness(this.handSoftness.getValue());
         renderer.setHandBlurRadius(this.handBlur.getValue());
         renderer.setSmoke(this.smoke.getValue());
         int color = glassHand && this.useItemColor.getValue() ? glassAccent(glass) : this.var127();
         float mode = fire && (!this.useItemColor.getValue() || glassHand) ? 2.0F : 1.0F;
         renderer.setColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, mode);
      }
   }

   private static int glassAccent(Glass glass) {
      int c = glass.tintColor();
      float[] hsb = Color.RGBtoHSB(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, null);
      return Color.HSBtoRGB(hsb[0], Math.max(hsb[1], 0.6F), 0.78F);
   }

   private boolean isRendererActive() {
      return this.fireEffect.getValue() || this.edgeGlow.getValue();
   }

   private int var127() {
      if (this.useItemColor.getValue()) {
         return this.var129();
      } else {
         return this.themeColor.getValue() ? theme() : this.customColor.getValue();
      }
   }

   private static int theme() {
      return XmasTheme.themeAccent(ColorUtil.getClientColor1(0));
   }

   private int var129() {
      if (mc.player == null) {
         return theme();
      } else {
         ItemStack stack = mc.player.getMainHandStack();
         if (stack.isEmpty()) {
            stack = mc.player.getOffHandStack();
         }

         if (stack.isEmpty()) {
            return theme();
         } else {
            String path = Registries.ITEM.getId(stack.getItem()).getPath();
            if (path.contains("diamond")) {
               return -11149856;
            } else if (path.contains("netherite")) {
               return -10794393;
            } else if (path.contains("gold")) {
               return -11174;
            } else if (path.contains("iron")) {
               return -2564376;
            } else if (path.contains("emerald")) {
               return -13250449;
            } else if (path.contains("redstone")) {
               return -1950917;
            } else {
               return path.contains("lapis") ? -13543724 : theme();
            }
         }
      }
   }
}
