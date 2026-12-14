package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.DelimiterSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.BlurFogPipeline;
import ru.avdeeeeeva.utils.render.VolumetricFogPipeline;

@ModuleInfo(
   name = "Ambience",
   desc = "Changes the world atmosphere",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class Ambience extends Module {
   private static Ambience instance;
   public final DelimiterSetting skyHeader = new DelimiterSetting(this, "Sky");
   public final BooleanSetting skyx = new BooleanSetting(this, "Sky Custom", true);
   public final ColorSetting skyColor = new ColorSetting(this, "Color", new Color(30, 0, 60).getRGB());
   public final DelimiterSetting fallingHeader = new DelimiterSetting(this, "Rain & Snow");
   public final ModeSetting falling = new ModeSetting(this, "Falling", "None", "Rain", "Snow");
   public final SliderSetting fallingIntensity = new SliderSetting(this, "Intensity", 1.0F, 0.2F, 3.0F, 0.1F).setVisible(() -> !this.falling.is("None"));
   public final SliderSetting fallingWind = new SliderSetting(this, "Wind", 0.15F, 0.0F, 1.0F, 0.05F).setVisible(() -> !this.falling.is("None"));
   public final BooleanSetting splashes = new BooleanSetting(this, "Splashes", true).setVisible(() -> this.falling.is("Rain"));
   public final BooleanSetting ripples = new BooleanSetting(this, "Ripples", true).setVisible(() -> this.falling.is("Rain") || this.wetGround.getRawValue());
   public final BooleanSetting leafDrips = new BooleanSetting(this, "Leaf Drips", true).setVisible(() -> !this.falling.is("None"));
   public final BooleanSetting snowAroundOnly = new BooleanSetting(this, "Snow Around Player Only", false).setVisible(() -> this.falling.is("Snow"));
   public final SliderSetting snowRadius = new SliderSetting(this, "Snow Radius", 10.0F, 4.0F, 32.0F, 1.0F)
      .setVisible(() -> this.falling.is("Snow") && this.snowAroundOnly.getValue());
   public final ModeSetting quality = new ModeSetting(this, "Effects Quality", "High", "Low", "Medium", "High");
   public final BooleanSetting snowCover = new BooleanSetting(this, "Snow Cover", true).setVisible(() -> this.falling.is("Snow"));
   public final SliderSetting meltRadius = new SliderSetting(this, "Melt Radius", 3.0F, 0.0F, 8.0F, 0.25F)
      .setVisible(() -> this.falling.is("Snow") && this.snowCover.getValue());
   public final SliderSetting meltSpeed = new SliderSetting(this, "Melt Speed", 1.0F, 0.2F, 3.0F, 0.1F)
      .setVisible(() -> this.falling.is("Snow") && this.snowCover.getValue() && this.meltRadius.getValue() > 0.0F);
   public final BooleanSetting refreeze = new BooleanSetting(this, "Refreeze", false)
      .setVisible(() -> this.falling.is("Snow") && this.snowCover.getValue() && this.meltRadius.getValue() > 0.0F);
   public final BooleanSetting realFire = new BooleanSetting(this, "Real Fire", false);
   public final BooleanSetting hidePlants = new BooleanSetting(this, "Hide Plants", false);
   public final BooleanSetting realWater = new BooleanSetting(this, "Realistic Water", true);
   public final BooleanSetting leafSway = new BooleanSetting(this, "Leaf Sway", true);
   public final DelimiterSetting wetHeader = new DelimiterSetting(this, "Wet Ground");
   public final BooleanSetting wetGround = new BooleanSetting(this, "Wet Ground", false);
   public final SliderSetting reflections = new SliderSetting(this, "Reflections", 0.8F, 0.1F, 1.0F, 0.05F).setVisible(this.wetGround::getValue);
   public final SliderSetting puddles = new SliderSetting(this, "Puddles", 0.6F, 0.0F, 1.0F, 0.05F).setVisible(this.wetGround::getValue);
   public final BooleanSetting dryWhenClear = new BooleanSetting(this, "Dry When Clear", true).setVisible(this.wetGround::getValue);
   public final DelimiterSetting volumetricFogHeader = new DelimiterSetting(this, "Volumetric Fog");
   public final BooleanSetting useVolumetricFog = new BooleanSetting(this, "Volumetric Fog", false);
   public final BooleanSetting volFogTheme = new BooleanSetting(this, "Color from Theme", true).setVisible(() -> this.useVolumetricFog.getValue());
   public final ColorSetting volFogColor = new ColorSetting(this, "Fog Color", new Color(255, 100, 180, 255).getRGB())
      .setVisible(() -> this.useVolumetricFog.getValue() && !this.volFogTheme.getValue());
   public final SliderSetting volFogDensity = new SliderSetting(this, "Density", 0.8F, 0.1F, 1.0F, 0.05F).setVisible(() -> this.useVolumetricFog.getValue());
   public final SliderSetting volFogThickness = new SliderSetting(this, "Thickness", 0.6F, 0.0F, 1.0F, 0.05F)
      .setVisible(() -> this.useVolumetricFog.getValue());
   public final SliderSetting volFogHeight = new SliderSetting(this, "Layer Height", 15.0F, 2.0F, 60.0F, 1.0F)
      .setVisible(() -> this.useVolumetricFog.getValue());
   public final DelimiterSetting blurFogHeader = new DelimiterSetting(this, "Blur Fog");
   public final BooleanSetting useBlurFog = new BooleanSetting(this, "Blur Fog", false);
   public final ModeSetting blurTintMode = new ModeSetting(this, "Tint", "Theme", "None", "Custom").setVisible(() -> this.useBlurFog.getValue());
   public final ColorSetting blurCustomColor = new ColorSetting(this, "Custom Tint", new Color(120, 160, 255).getRGB())
      .setVisible(() -> this.useBlurFog.getValue() && this.blurTintMode.is("Custom"));
   public final SliderSetting blurIntensity = new SliderSetting(this, "Blur Strength", 0.8F, 0.1F, 1.0F, 0.05F).setVisible(() -> this.useBlurFog.getValue());
   public final SliderSetting blurAlpha = new SliderSetting(this, "Blur Opacity", 1.0F, 0.1F, 1.0F, 0.05F).setVisible(() -> this.useBlurFog.getValue());
   public final SliderSetting blurDistanceMin = new SliderSetting(this, "Blur Distance Min", 16.0F, 0.0F, 256.0F, 4.0F)
      .setVisible(() -> this.useBlurFog.getValue());
   public final SliderSetting blurDistanceMax = new SliderSetting(this, "Blur Distance Max", 64.0F, 0.0F, 256.0F, 4.0F)
      .setVisible(() -> this.useBlurFog.getValue());
   public final DelimiterSetting timeHeader = new DelimiterSetting(this, "Time");
   public final ModeSetting time = new ModeSetting(this, "Time", "Day", "Midnight", "Night", "Custom", "None");
   public final SliderSetting customTime = new SliderSetting(this, "Custom Time", 1000.0F, 0.0F, 24000.0F, 1.0F).setVisible(() -> this.time.is("Custom"));
   public final DelimiterSetting nightHeader = new DelimiterSetting(this, "Night Mode");
   public final BooleanSetting nightMode = new BooleanSetting(this, "Night Mode", false);
   public final SliderSetting nightDarkness = new SliderSetting(this, "Darkness", 0.75F, 0.1F, 1.0F, 0.05F).setVisible(() -> this.nightMode.getValue());
   public final DelimiterSetting weatherHeader = new DelimiterSetting(this, "Weather");
   public final ModeSetting weather = new ModeSetting(this, "Weather", "Sunny", "Rainy", "Thunder", "Snowy", "Custom", "None");
   public final SliderSetting customRainGradient = new SliderSetting(this, "Custom rain gradient", 0.0F, 0.0F, 1.0F, 0.1F)
      .setVisible(() -> this.weather.is("Custom"));
   public final SliderSetting customThunderGradient = new SliderSetting(this, "Custom thunder gradient", 0.0F, 0.0F, 1.0F, 0.1F)
      .setVisible(() -> this.weather.is("Custom"));
   public final DelimiterSetting fogHeader = new DelimiterSetting(this, "Fog");
   public final BooleanSetting useFog = new BooleanSetting(this, "Fog", true);
   public final BooleanSetting fogTheme = new BooleanSetting(this, "Color from Theme", true);
   public final ColorSetting fogColor = new ColorSetting(this, "Fog color", new Color(255, 192, 203, 255).getRGB()).setVisible(() -> !this.fogTheme.getValue());
   public final SliderSetting fogAlpha = new SliderSetting(this, "Fog Opacity", 0.55F, 0.0F, 1.0F, 0.05F);
   public final SliderSetting fogDistanceMin = new SliderSetting(this, "Fog Distance Min", 24.0F, 0.0F, 512.0F, 4.0F);
   public final SliderSetting fogDistanceMax = new SliderSetting(this, "Fog Distance Max", 160.0F, 0.0F, 512.0F, 4.0F);
   private final VolumetricFogPipeline volumetricFogPipeline = new VolumetricFogPipeline();
   private final BlurFogPipeline blurFogPipeline = new BlurFogPipeline();
   private long startMillis = -1L;
   private float animatedTime = 0.0F;

   public Ambience() {
      instance = this;
   }

   public static Ambience get() {
      return instance;
   }

   public static Ambience getInstance() {
      return instance;
   }

   @Override
   protected void onDisable() {
      this.startMillis = -1L;
      RainFx.clear();
      RainFx.syncRealFire(false);
      RainFx.syncHidePlants(false);
      RainFx.syncWater(false);
   }

   public long getTime(long original) {
      if (this.isEnabled() && !this.time.is("None")) {
         return this.time.is("Custom") ? (long)this.customTime.getValue().floatValue() : (long)this.animatedTime;
      } else {
         return original;
      }
   }

   private float var172() {
      String var1 = this.time.getValue();

      return switch (var1) {
         case "Day" -> 1000.0F;
         case "Midnight" -> 18000.0F;
         case "Night" -> 12300.0F;
         default -> 1000.0F;
      };
   }

   public int getCustomSkyColor() {
      return this.skyColor.getValue();
   }

   public int getActiveFogColor() {
      return this.fogTheme.getValue() ? ColorUtil.getClientColor1(0) : this.fogColor.getValue();
   }

   public float[] fogRange() {
      float start = Math.min(this.fogDistanceMin.getValue(), this.fogDistanceMax.getValue());
      float max = Math.max(this.fogDistanceMin.getValue(), this.fogDistanceMax.getValue());
      float opacity = this.fogAlpha.getValue();
      return opacity <= 0.01F ? null : new float[]{start, start + Math.max(1.0F, max - start) / opacity};
   }

   private int skyFogColor() {
      WorldLook.Sky sky = WorldLook.sky();
      if (sky != WorldLook.Sky.CUSTOM && sky != WorldLook.Sky.ATMOSPHERE) {
         return this.useFog.getValue() ? this.applyNightMode(this.getActiveFogColor()) : ColorUtil.getClientColor1(0);
      } else {
         return WorldLook.fogRgb();
      }
   }

   public float getRainGradient() {
      if (!this.isEnabled() || this.weather.is("None")) {
         return -1.0F;
      } else if (this.weather.is("Custom")) {
         return this.customRainGradient.getValue();
      } else {
         String var1 = this.weather.getValue();

         return switch (var1) {
            case "Rainy" -> 1.0F;
            case "Thunder" -> 1.0F;
            case "Snowy" -> 0.9F;
            default -> 0.0F;
         };
      }
   }

   public float getThunderGradient() {
      if (!this.isEnabled() || this.weather.is("None")) {
         return -1.0F;
      } else if (this.weather.is("Custom")) {
         return this.customThunderGradient.getValue();
      } else {
         return this.weather.is("Thunder") ? 1.0F : 0.0F;
      }
   }

   public Integer applyNightMode(Integer rgb) {
      return rgb == null ? null : this.applyNightMode(rgb.intValue());
   }

   public int applyNightMode(int rgb) {
      if (this.isEnabled() && this.nightMode.getValue()) {
         float factor = 1.0F - this.nightDarkness.getValue();
         int a = rgb >> 24 & 0xFF;
         int r = Math.max(0, (int)((rgb >> 16 & 0xFF) * factor));
         int g = Math.max(0, (int)((rgb >> 8 & 0xFF) * factor));
         int b = Math.max(0, (int)((rgb & 0xFF) * factor));
         return a << 24 | r << 16 | g << 8 | b;
      } else {
         return rgb;
      }
   }

   @EventHandler(
      priority = 500
   )
   public void onRender(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         this.animatedTime = MathHelper.lerp(
            mc.getRenderTickCounter().getTickProgress(true), this.animatedTime, this.animatedTime + (this.var172() - this.animatedTime) * 0.01F
         );
         RainFx.syncRealFire(this.isEnabled() && this.realFire.getValue());
         RainFx.syncHidePlants(this.isEnabled() && this.hidePlants.getValue());
         RainFx.syncWater(this.isEnabled() && this.realWater.getValue());
         if (this.isEnabled()) {
            RainFx.fall(event.getMatrixStack().peek().getPositionMatrix(), mc.gameRenderer.getCamera().getCameraPos(), RainFx.now(), this);
         }
      }
   }

   public void renderVolumetricFog() {
      if (this.isEnabled() && this.useVolumetricFog.getValue() && mc.player != null && mc.world != null) {
         if (this.startMillis < 0L) {
            this.startMillis = System.currentTimeMillis();
         }

         Framebuffer fb = mc.getFramebuffer();
         if (fb != null) {
            GpuTextureView colorView = fb.getColorAttachmentView();
            GpuTextureView depthView = fb.getDepthAttachmentView();
            if (colorView != null && depthView != null) {
               int fw = mc.getWindow().getFramebufferWidth();
               int fh = mc.getWindow().getFramebufferHeight();
               float timeSeconds = (float)(System.currentTimeMillis() - this.startMillis) / 1000.0F;
               Camera cam = mc.gameRenderer.getCamera();
               Vec3d camPosVec = cam.getCameraPos();
               Vector3f camPos = new Vector3f((float)camPosVec.x, (float)camPosVec.y, (float)camPosVec.z);
               float fovRad = (float)Math.toRadians(((Integer)mc.options.getFov().getValue()).intValue());
               float aspect = (float)fw / fh;
               float nearPlane = 0.05F;
               float farPlane = mc.gameRenderer.getFarPlaneDistance();
               Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, nearPlane, farPlane);
               Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation());
               Matrix4f invProj = new Matrix4f(projMatrix).invert();
               Matrix4f invView = new Matrix4f(viewMatrix).invert();
               int activeColor = this.volFogTheme.getValue() ? this.skyFogColor() : this.volFogColor.getValue();
               this.volumetricFogPipeline
                  .render(
                     colorView,
                     depthView,
                     fw,
                     fh,
                     timeSeconds,
                     activeColor,
                     this.volFogDensity.getValue(),
                     this.volFogHeight.getValue(),
                     this.volFogThickness.getValue(),
                     projMatrix,
                     viewMatrix,
                     invProj,
                     invView,
                     camPos
                  );
            }
         }
      }
   }

   public void renderBlurFog() {
      if (this.isEnabled() && this.useBlurFog.getValue() && mc.player != null && mc.world != null) {
         if (this.startMillis < 0L) {
            this.startMillis = System.currentTimeMillis();
         }

         Framebuffer fb = mc.getFramebuffer();
         if (fb != null) {
            GpuTextureView colorView = fb.getColorAttachmentView();
            GpuTextureView depthView = fb.getDepthAttachmentView();
            if (colorView != null && depthView != null) {
               int fw = mc.getWindow().getFramebufferWidth();
               int fh = mc.getWindow().getFramebufferHeight();
               float timeSeconds = (float)(System.currentTimeMillis() - this.startMillis) / 1000.0F;
               Camera cam = mc.gameRenderer.getCamera();
               Vec3d camPosVec = cam.getCameraPos();
               Vector3f camPos = new Vector3f((float)camPosVec.x, (float)camPosVec.y, (float)camPosVec.z);
               float fovRad = (float)Math.toRadians(((Integer)mc.options.getFov().getValue()).intValue());
               float aspect = (float)fw / fh;
               float nearPlane = 0.05F;
               float farPlane = mc.gameRenderer.getFarPlaneDistance();
               Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, nearPlane, farPlane);
               Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation());
               Matrix4f invProj = new Matrix4f(projMatrix).invert();
               Matrix4f invView = new Matrix4f(viewMatrix).invert();
               boolean useTint = !this.blurTintMode.is("None");
               int tintColor = -1;
               if (this.blurTintMode.is("Theme")) {
                  tintColor = this.skyFogColor();
               } else if (this.blurTintMode.is("Custom")) {
                  tintColor = this.blurCustomColor.getValue();
               }

               this.blurFogPipeline
                  .render(
                     colorView,
                     colorView,
                     depthView,
                     fw,
                     fh,
                     timeSeconds,
                     this.blurIntensity.getValue(),
                     useTint,
                     tintColor,
                     this.blurDistanceMin.getValue(),
                     this.blurDistanceMax.getValue(),
                     this.blurAlpha.getValue(),
                     projMatrix,
                     viewMatrix,
                     invProj,
                     invView,
                     camPos
                  );
            }
         }
      }
   }
}
