package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.awt.Color;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.block.enums.CameraSubmersionType;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SkyGallerySetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ShaderSkyPipeline;
import ru.avdeeeeeva.utils.render.customsky.CustomSkyRenderer;
import ru.avdeeeeeva.utils.render.customsky.SkyAtlas;

@ModuleInfo(
   name = "Custom Sky",
   desc = "Replaces the sky with animated procedural skies: shader effects, space themes and more",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class ShaderSky extends Module {
   private static final String[] CUSTOM_SKIES = new String[]{
      "Nebula Drift", "Amethyst Frost", "Event Horizon", "Goobaa's Kingdom", "Magenta Nova", "Synthwave Sunset", "Aurora Night", "Dreamy Clouds", "Blood Moon"
   };
   private static final int[] CUSTOM_FOG = new int[]{6167912, 3419233, 2625342, 2497088, 4395315, 1577533, 1253433, 11966353, 5573912};
   private static final int KINGDOM = 3;
   private static final int OCTAVES = 6;
   private static final float BRIGHTNESS = 0.7F;
   private static final float ANIMATION_SPEED = 1.6F;
   private static final float METEOR_SPEED = 1.8F;
   private static final float SHIP_SPEED = 1.2F;
   private static final String PLAYER_NAME = "GoofyGoobaa";
   private static final float ROCKET_INTERVAL = 40.0F;
   private static final float ROCKET_FLIGHT = 32.0F;
   public final ModeSetting shaderSkyMode = new ModeSetting(
      this,
      "Shader",
      "Drain",
      "Nebula",
      "Plasma",
      "AMCS",
      "Galacties",
      "Bloom",
      "Summer",
      "Black Hole",
      "Aurora Veil",
      "Silk Waves",
      "Neon Pulse",
      "Nebula Drift",
      "Amethyst Frost",
      "Event Horizon",
      "Goobaa's Kingdom",
      "Magenta Nova",
      "Synthwave Sunset",
      "Aurora Night",
      "Dreamy Clouds",
      "Blood Moon"
   );
   public final SliderSetting shaderSpeed = new SliderSetting(this, "Speed", 1.0F, 0.1F, 5.0F, 0.1F);
   public final SliderSetting shaderScale = new SliderSetting(this, "Scale", 5.0F, 1.0F, 20.0F, 0.5F);
   public final SliderSetting shaderIntensity = new SliderSetting(this, "Intensity", 0.01F, 0.001F, 0.05F, 0.001F);
   public final SliderSetting shaderAlpha = new SliderSetting(this, "Opacity", 1.0F, 0.3F, 1.0F, 0.05F);
   public final BooleanSetting shaderTheme = new BooleanSetting(this, "Theme Color", true);
   public final ColorSetting shaderColor = new ColorSetting(this, "Sky Color", new Color(0, 150, 255).getRGB())
      .setVisible(() -> !this.shaderTheme.getValue() && !this.isCustomMode());
   public final BooleanSetting showGallery = new BooleanSetting(this, "Show Sky Gallery", true);
   public final SkyGallerySetting gallery = new SkyGallerySetting(this, "Sky Gallery", this.shaderSkyMode).setVisible(this.showGallery::getValue);
   private static ShaderSky instance;
   private final ShaderSkyPipeline pipeline = new ShaderSkyPipeline();
   private final CustomSkyRenderer customRenderer = new CustomSkyRenderer();
   private long startMillis = -1L;
   private final Matrix4f view = new Matrix4f();
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f invViewProj = new Matrix4f();
   private float time = 40.0F;
   private float rotation;
   private float shipTime = 40.0F;
   private float meteorTime = 40.0F;
   private long lastNanos;
   private float rocketClock = -8.0F;
   private float rocketHeading = -1.75F;
   private volatile boolean skinRequested;
   private volatile boolean slimArms;
   private float globalFade;
   private String currentMode;
   private String previousMode;
   private float switchProgress = 1.0F;
   private long fadeNanos;

   public ShaderSky() {
      instance = this;
      this.shaderScale.setVisible(() -> !this.isCustomMode());
      this.shaderIntensity.setVisible(() -> !this.isCustomMode());
      this.shaderTheme.setVisible(() -> !this.isCustomMode());
   }

   public static ShaderSky getInstance() {
      return instance;
   }

   @Override
   protected void onDisable() {
   }

   private static float smooth(float x) {
      x = Math.max(0.0F, Math.min(1.0F, x));
      return x * x * (3.0F - 2.0F * x);
   }

   public boolean shouldRender() {
      return this.isEnabled() || this.globalFade > 0.001F;
   }

   public boolean isOpaque() {
      return this.globalFade >= 0.999F;
   }

   public float fadeLevel() {
      return this.globalFade;
   }

   private static int customIndex(String mode) {
      return mode == null ? -1 : Arrays.asList(CUSTOM_SKIES).indexOf(mode);
   }

   public static int customIndexFor(String mode) {
      return customIndex(mode);
   }

   private int customIndex() {
      return customIndex(this.shaderSkyMode.getValue());
   }

   public boolean isCustomMode() {
      return this.customIndex() >= 0;
   }

   public static void captureMatrices(Matrix4f viewRotation, Matrix4f projectionMatrix) {
      ShaderSky sky = instance;
      if (sky != null && sky.shouldRender()) {
         sky.view.set(viewRotation);
         sky.projection.set(projectionMatrix);
      }
   }

   private static Vector4f fogFor(String mode) {
      int idx = customIndex(mode);
      if (idx < 0) {
         ShaderSky sky = instance;
         if (sky != null && mode != null) {
            int c = sky.shaderTheme.getValue() ? ColorUtil.getClientColor1(0) : sky.shaderColor.getValue();
            float k = 0.3F;
            return new Vector4f((c >> 16 & 0xFF) / 255.0F * k + 0.02F, (c >> 8 & 0xFF) / 255.0F * k + 0.015F, (c & 0xFF) / 255.0F * k + 0.035F, 1.0F);
         } else {
            return null;
         }
      } else {
         int c = CUSTOM_FOG[idx];
         return new Vector4f((c >> 16 & 0xFF) / 255.0F * 0.7F, (c >> 8 & 0xFF) / 255.0F * 0.7F, (c & 0xFF) / 255.0F * 0.7F, 1.0F);
      }
   }

   public static Vector4f customFogColor(Vector4f original) {
      ShaderSky sky = instance;
      if (sky != null && sky.shouldRender() && mc.world != null && sky.currentMode != null) {
         if (mc.gameRenderer.getCamera().getSubmersionType() != CameraSubmersionType.NONE) {
            return null;
         } else {
            Vector4f cur = fogFor(sky.currentMode);
            Vector4f prev = sky.previousMode != null && sky.switchProgress < 1.0F ? fogFor(sky.previousMode) : null;
            if (cur == null && prev == null) {
               return null;
            } else {
               Vector4f target = cur != null ? cur : new Vector4f(original);
               if (prev != null) {
                  target = new Vector4f(prev).lerp(target, smooth(sky.switchProgress));
               } else if (cur != null && sky.previousMode != null && sky.switchProgress < 1.0F) {
                  target = new Vector4f(original).lerp(cur, smooth(sky.switchProgress));
               }

               return new Vector4f(original).lerp(target, smooth(sky.globalFade) * sky.shaderAlpha.getValue());
            }
         }
      } else {
         return null;
      }
   }

   public void var49() {
      if (this.shouldRender() && mc.player != null && mc.world != null) {
         long now = System.nanoTime();
         float dt = this.fadeNanos == 0L ? 0.0F : Math.min((float)(now - this.fadeNanos) / 1.0E9F, 0.25F);
         this.fadeNanos = now;
         this.globalFade = Math.max(0.0F, Math.min(1.0F, this.globalFade + (this.isEnabled() ? dt : -dt) / 0.8F));
         String wanted = this.shaderSkyMode.getValue();
         if (this.currentMode == null) {
            this.currentMode = wanted;
         }

         if (!wanted.equals(this.currentMode)) {
            this.previousMode = this.switchProgress < 0.5F ? this.previousMode : this.currentMode;
            this.currentMode = wanted;
            this.switchProgress = 0.0F;
         }

         this.switchProgress = Math.min(1.0F, this.switchProgress + dt / 1.2F);
         if (this.startMillis < 0L) {
            this.startMillis = System.currentTimeMillis();
         }

         Framebuffer fb = mc.getFramebuffer();
         GpuTextureView screenTexture = fb == null ? null : fb.getColorAttachmentView();
         if (screenTexture != null) {
            float fade = smooth(this.globalFade);
            if (this.previousMode != null && this.switchProgress < 1.0F) {
               this.drawMode(screenTexture, this.previousMode, fade, dt, false);
               this.drawMode(screenTexture, this.currentMode, fade * smooth(this.switchProgress), dt, true);
            } else {
               this.drawMode(screenTexture, this.currentMode, fade, dt, true);
            }
         }

         if (!this.isEnabled() && this.globalFade <= 0.001F) {
            this.startMillis = -1L;
            this.lastNanos = 0L;
            this.fadeNanos = 0L;
            this.rocketClock = -8.0F;
            this.currentMode = null;
            this.previousMode = null;
         }
      }
   }

   private void drawMode(GpuTextureView screenTexture, String mode, float fade, float dt, boolean advance) {
      float alpha = this.shaderAlpha.getValue() * fade;
      if (!(alpha <= 0.001F)) {
         int idx = customIndex(mode);
         if (idx >= 0) {
            this.renderCustom(screenTexture, idx, alpha, advance);
         } else {
            int fw = mc.getWindow().getFramebufferWidth();
            int fh = mc.getWindow().getFramebufferHeight();
            if (fw > 0 && fh > 0) {
               float timeSeconds = (float)(System.currentTimeMillis() - this.startMillis) / 1000.0F;
               int color = this.shaderTheme.getValue() ? ColorUtil.getClientColor1(0) : this.shaderColor.getValue();
               Camera cam = mc.gameRenderer.getCamera();
               float yawRad = (float)Math.toRadians(-cam.getYaw());
               float pitchRad = (float)Math.toRadians(cam.getPitch());
               float fov = ((Integer)mc.options.getFov().getValue()).intValue();
               this.pipeline
                  .render(
                     screenTexture,
                     mode,
                     fw,
                     fh,
                     yawRad,
                     pitchRad,
                     color,
                     timeSeconds,
                     alpha,
                     this.shaderSpeed.getValue(),
                     this.shaderScale.getValue(),
                     this.shaderIntensity.getValue(),
                     fov
                  );
            }
         }
      }
   }

   private void renderCustom(GpuTextureView target, int idx, float alpha, boolean advance) {
      float speed = this.shaderSpeed.getValue();
      if (advance) {
         long now = System.nanoTime();
         float dt = this.lastNanos == 0L ? 0.0F : Math.min((float)(now - this.lastNanos) / 1.0E9F, 0.25F);
         this.lastNanos = now;
         this.time = (this.time + dt * 1.6F * speed) % 20000.0F;
         this.rotation = (this.rotation + dt * 0.012F * speed) % (float) (Math.PI * 2);
         this.shipTime = (this.shipTime + dt * 1.2F * speed) % 20000.0F;
         this.meteorTime = (this.meteorTime + dt * 1.8F * speed) % 20000.0F;
         if (idx == 3) {
            this.requestSkin();
            this.rocketClock += dt * 1.2F * speed;
            if (this.rocketClock > 40.0F) {
               this.rocketClock = 0.0F;
               this.rocketHeading = (float)ThreadLocalRandom.current().nextDouble(-Math.PI, Math.PI);
            }
         }
      }

      boolean rocket = idx == 3;
      float flight = rocket && this.rocketClock >= 0.0F && this.rocketClock <= 32.0F ? this.rocketClock : -1.0F;
      this.invViewProj.set(this.projection).mul(this.view).invert();
      this.customRenderer
         .render(
            target,
            this.invViewProj,
            this.time,
            idx,
            alpha,
            0.7F,
            6,
            true,
            true,
            1.0F,
            true,
            this.rotation,
            this.shipTime,
            this.meteorTime,
            true,
            this.slimArms,
            rocket,
            flight,
            this.rocketHeading
         );
   }

   private void requestSkin() {
      if (!this.skinRequested) {
         this.skinRequested = true;
         Thread worker = new Thread(() -> {
            SkyAtlas.Skin skin = SkyAtlas.fetchSkin("GoofyGoobaa");
            this.slimArms = skin != null && skin.slim();
            this.customRenderer.setAtlas(SkyAtlas.build(skin == null ? null : skin.image(), "", ""));
         }, "Custom Skies skin");
         worker.setDaemon(true);
         worker.start();
      }
   }
}
