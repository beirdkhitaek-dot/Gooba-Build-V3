package ru.avdeeeeeva.utils.render.customsky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.module.impl.render.ShaderSky;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ShaderSkyPipeline;

@Environment(EnvType.CLIENT)
public final class SkyPreviews {
   private static final Logger LOG = LoggerFactory.getLogger("Sky Gallery");
   public static final int W = 320;
   public static final int H = 180;
   private static final float STILL_TIME = 40.0F;
   private static final float SPIN = (float) (Math.PI / 10);
   private static final float TILT_PERIOD = 13.0F;
   private static final Map<String, SkyPreviews.Thumb> THUMBS = new HashMap<>();
   private static final Set<String> VISIBLE = new LinkedHashSet<>();
   private static final Set<String> LIVE = new LinkedHashSet<>();
   private static ShaderSkyPipeline shader;
   private static CustomSkyRenderer custom;
   private static final long START = System.currentTimeMillis();
   private static String hovered;
   private static String animating;
   private static long animStart;
   private static long lastRequest;
   private static boolean warned;
   private static final int KINGDOM = 3;
   private static final String PLAYER_NAME = "GoofyGoobaa";
   private static final float ROCKET_FLIGHT = 32.0F;
   private static final float ROCKET_HEADING = 0.4F;
   private static volatile boolean skinRequested;
   private static volatile boolean slimArms;

   private SkyPreviews() {
   }

   public static Identifier picture(String mode, boolean animate) {
      SkyPreviews.Thumb t = THUMBS.get(mode);

      try {
         if (t == null) {
            t = new SkyPreviews.Thumb(mode);
            MinecraftClient.getInstance().getTextureManager().registerTexture(t.id, t);
            THUMBS.put(mode, t);
         }
      } catch (Throwable var4) {
         warn("couldn't create the picture texture", var4);
         return null;
      }

      lastRequest = System.currentTimeMillis();
      VISIBLE.add(mode);
      if (animate) {
         hovered = mode;
      }

      return t.id;
   }

   public static Identifier livePicture(String mode) {
      Identifier id = picture(mode, false);
      if (id != null) {
         LIVE.add(mode);
      }

      return id;
   }

   public static void renderPending() {
      if (System.currentTimeMillis() - lastRequest > 250L) {
         VISIBLE.clear();
         LIVE.clear();
         hovered = null;
         animating = null;
      } else {
         String hover = hovered;
         hovered = null;

         try {
            if (hover == null) {
               animating = null;
            } else if (!hover.equals(animating)) {
               animating = hover;
               animStart = System.currentTimeMillis();
            }

            for (String mode : VISIBLE) {
               SkyPreviews.Thumb t = THUMBS.get(mode);
               if (t != null) {
                  if (!mode.equals(hover) && LIVE.contains(mode)) {
                     float time = 40.0F + (float)(System.currentTimeMillis() - START) / 1000.0F;
                     float flight = -1.0F;
                     if (ShaderSky.customIndexFor(mode) == 3) {
                        requestSkin();
                        flight = (float)(System.currentTimeMillis() - START) / 1000.0F * 1.2F % 32.0F;
                     }

                     draw(t, mode, time, t.yawOffset, (float)Math.toRadians(-25.0), flight);
                     t.drawn = false;
                  } else if (!mode.equals(hover)) {
                     if (!t.drawn) {
                        draw(t, mode, 40.0F, t.yawOffset, (float)Math.toRadians(-25.0), -1.0F);
                        t.drawn = true;
                     }
                  } else {
                     float played = (float)(System.currentTimeMillis() - animStart) / 1000.0F;
                     float time = 40.0F + played;
                     if (ShaderSky.customIndexFor(mode) == 3) {
                        requestSkin();
                        float flight = (1.5F + played * 1.2F) % 32.0F;
                        float[] look = rocketDirection(flight);
                        draw(t, mode, time, look[0], look[1], flight);
                     } else {
                        float yaw = t.yawOffset + played * (float) (Math.PI / 10);
                        float pitch = (float)Math.toRadians(-32.5 + 42.5 * Math.sin(played / 13.0F * Math.PI * 2.0 + 0.18));
                        draw(t, mode, time, yaw, pitch, -1.0F);
                     }

                     t.drawn = false;
                  }
               }
            }
         } catch (Throwable var8) {
            warn("couldn't draw a sky picture", var8);
         }

         VISIBLE.clear();
         LIVE.clear();
      }
   }

   private static float[] rocketDirection(float u) {
      double az = 0.4F;
      double el = 0.36;
      double bx = Math.cos(az) * Math.cos(el);
      double by = Math.sin(el);
      double bz = Math.sin(az) * Math.cos(el);
      double ux = -bx * by;
      double uy = 1.0 - by * by;
      double uz = -bz * by;
      double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
      ux /= ul;
      uy /= ul;
      uz /= ul;
      double rx = by * uz - bz * uy;
      double ry = bz * ux - bx * uz;
      double rz = bx * uy - by * ux;
      double rl = Math.sqrt(rx * rx + ry * ry + rz * rz);
      rx /= rl;
      ry /= rl;
      rz /= rl;
      double arc = (u / 32.0F - 0.5) * 2.2;
      double cx = bx * Math.cos(arc) + rx * Math.sin(arc);
      double cy = by * Math.cos(arc) + ry * Math.sin(arc);
      double cz = bz * Math.cos(arc) + rz * Math.sin(arc);
      float pitch = (float)(-Math.asin(Math.max(-1.0, Math.min(1.0, cy))));
      float yaw = (float)Math.atan2(cx, -cz);
      return new float[]{yaw, pitch};
   }

   private static void requestSkin() {
      if (!skinRequested) {
         skinRequested = true;
         Thread worker = new Thread(() -> {
            SkyAtlas.Skin skin = SkyAtlas.fetchSkin("GoofyGoobaa");
            slimArms = skin != null && skin.slim();
            if (custom == null) {
               custom = new CustomSkyRenderer();
            }

            custom.setAtlas(SkyAtlas.build(skin == null ? null : skin.image(), "", ""));
         }, "Sky Gallery skin");
         worker.setDaemon(true);
         worker.start();
      }
   }

   private static void warn(String what, Throwable e) {
      if (!warned) {
         warned = true;
         LOG.warn("Sky Gallery: {}", what, e);
      }
   }

   private static void draw(SkyPreviews.Thumb t, String mode, float time, float yaw, float pitch, float rocketFlight) {
      RenderSystem.getDevice().createCommandEncoder().clearColorTexture(t.getGlTexture(), -16777216);
      int idx = ShaderSky.customIndexFor(mode);
      if (idx >= 0) {
         if (custom == null) {
            custom = new CustomSkyRenderer();
         }

         Matrix4f proj = new Matrix4f().setPerspective((float)Math.toRadians(75.0), 1.7777778F, 0.05F, 1000.0F);
         Matrix4f view = new Matrix4f().rotationX(pitch).rotateY(yaw);
         Matrix4f invViewProj = new Matrix4f(proj).mul(view).invert();
         boolean rocket = idx == 3 && rocketFlight >= 0.0F;
         custom.render(
            t.getGlTextureView(),
            invViewProj,
            time * 1.6F,
            idx,
            1.0F,
            0.7F,
            6,
            true,
            true,
            1.0F,
            true,
            time * 0.012F,
            time * 1.2F,
            time * 1.8F,
            true,
            slimArms,
            rocket,
            rocket ? rocketFlight : -1.0F,
            0.4F
         );
      } else {
         if (shader == null) {
            shader = new ShaderSkyPipeline();
         }

         ShaderSky sky = ShaderSky.getInstance();
         float speed = sky == null ? 1.0F : sky.shaderSpeed.getValue();
         float scale = sky == null ? 5.0F : sky.shaderScale.getValue();
         float intensity = sky == null ? 0.01F : sky.shaderIntensity.getValue();
         int color = sky != null && !sky.shaderTheme.getValue() ? sky.shaderColor.getValue() : ColorUtil.getClientColor1(0);
         shader.render(t.getGlTextureView(), mode, 320, 180, yaw, pitch, color, time, 1.0F, speed, scale, intensity, 75.0F);
      }
   }

   private static final class Thumb extends AbstractTexture {
      final Identifier id;
      final float yawOffset;
      boolean drawn;

      Thumb(String mode) {
         this.id = Identifier.of("client", "textures/misc/sky_preview_" + Integer.toHexString(mode.hashCode()));
         this.yawOffset = 0.0F;
         this.glTexture = RenderSystem.getDevice().createTexture(() -> "client:sky_preview", 13, TextureFormat.RGBA8, 320, 180, 1, 1);
         this.glTextureView = RenderSystem.getDevice().createTextureView(this.glTexture);
      }

      public GpuSampler getSampler() {
         return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }
}
