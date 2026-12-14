package ru.avdeeeeeva.module.impl.render.inspect;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;
import ru.avdeeeeeva.module.impl.render.HandShader;
import ru.avdeeeeeva.utils.render.HandShaderRenderer;

@Environment(EnvType.CLIENT)
public final class KnifeFire {
   static boolean enabled;
   static float intensity = 1.0F;
   static int colour = -7722008;
   private static HandShaderRenderer renderer;
   private static float motion;
   private static Vector3f lastTip;
   private static long lastNanos;

   private KnifeFire() {
   }

   public static void flushKnives() {
      if (enabled && KnifeGpu.hasQueued()) {
         HandShaderRenderer r = renderer();
         configure(r);
         KnifeGpu.flushWithoutBlades();
         r.captureSceneBeforeHands();
         KnifeGpu.flush();
         r.captureSceneAfterHands();
         r.renderFireEffect();
      } else {
         if (renderer != null && !enabled) {
            renderer.setEnabled(false);
         }

         KnifeGpu.flush();
      }
   }

   static void track(List<Vector3f> samples, Vector3f fist) {
      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastNanos) / 1.0E9F);
      lastNanos = now;
      if (!samples.isEmpty() && fist != null) {
         Vector3f tip = samples.get(0);
         float far = -1.0F;

         for (Vector3f s : samples) {
            float d = s.distanceSquared(fist);
            if (d > far) {
               far = d;
               tip = s;
            }
         }

         float target = 0.0F;
         if (lastTip != null && dt > 0.0F) {
            float speed = lastTip.distance(tip) / dt;
            float x = Math.max(0.0F, Math.min(1.0F, (speed - 0.6F) / 1.8F));
            target = x * x * (3.0F - 2.0F * x);
         }

         lastTip = new Vector3f(tip);
         float k = 1.0F - (float)Math.exp(-dt * (target > motion ? 18.0F : 5.0F));
         motion = motion + (target - motion) * k;
      }
   }

   private static HandShaderRenderer renderer() {
      if (renderer == null) {
         renderer = new HandShaderRenderer();
         renderer.setKnifeTrail(true);
      }

      renderer.setEnabled(true);
      return renderer;
   }

   private static void configure(HandShaderRenderer r) {
      HandShader hs = HandShader.getInstance();
      float k = Math.max(0.1F, intensity) * motion;
      r.setFireEffectEnabled(true);
      r.setEdgeGlowEnabled(false);
      r.setGlassHand(false);
      r.setRadius(0.35F);
      if (hs != null) {
         r.setIntensity(hs.intensity.getValue() * 0.45F * k);
         r.setSpeed(hs.speed.getValue());
         r.setFlameHeight(Math.min(hs.length.getValue(), 0.45F));
         r.setTrailFade(Math.min(hs.trailFade.getValue(), 0.88F));
         r.setTrailSoftness(hs.trailSoftness.getValue());
         r.setTrailBlurRadius(Math.min(hs.trailBlur.getValue(), 2.0F));
         r.setHandFade(hs.handFade.getValue());
         r.setHandSoftness(hs.handSoftness.getValue());
         r.setHandBlurRadius(hs.handBlur.getValue());
         r.setSmoke(Math.min(hs.smoke.getValue(), 0.45F));
      } else {
         r.setIntensity(0.36F * k);
         r.setSpeed(1.0F);
         r.setFlameHeight(0.45F);
         r.setTrailFade(0.88F);
         r.setTrailSoftness(2.5F);
         r.setTrailBlurRadius(2.0F);
         r.setHandFade(0.9F);
         r.setHandSoftness(2.5F);
         r.setHandBlurRadius(1.4F);
         r.setSmoke(0.45F);
      }

      r.setColor((colour >> 16 & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour & 0xFF) / 255.0F, 2.0F);
   }
}
