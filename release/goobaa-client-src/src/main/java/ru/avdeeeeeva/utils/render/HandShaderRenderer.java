package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public class HandShaderRenderer {
   private static HandShaderRenderer instance;
   private final MinecraftClient client = MinecraftClient.getInstance();
   private final PostEffectContext ctx = new PostEffectContext();
   private HandFirePipeline firePipeline;
   private HandTrailPipeline handTrail;
   private KawaseBlurPipeline kawaseBlur;
   private MaskDiffPipeline maskDiff;
   private HandEdgeGlowPipeline edgeGlow;
   private boolean initialized = false;
   private boolean enabled = false;
   private boolean fireEffectEnabled = true;
   private boolean edgeGlowEnabled = false;
   private float glowStrength = 0.2F;
   private float intensity = 1.0F;
   private float radius = 8.0F;
   private float speed = 1.0F;
   private float flameHeight = 1.0F;
   private float trailBlurRadius = 1.55F;
   private float trailSoftness = 1.35F;
   private float trailFade = 0.84F;
   private float handBlurRadius = 1.45F;
   private float handSoftness = 1.25F;
   private float handFade = 0.68F;
   private float smoke = 0.55F;
   private float colorR = 0.6F;
   private float colorG = 0.2F;
   private float colorB = 1.0F;
   private float colorA = 1.0F;
   private float attackImpulse = 0.0F;
   private float slashImpulse = 0.0F;
   private float slashDirection = 1.0F;
   private long startTimeNanos = System.nanoTime();
   private static volatile long knifeShownAt;
   private boolean knifeTrail;
   private boolean edgeGlowItemColors;
   private boolean glassHand;

   public static HandShaderRenderer getInstance() {
      if (instance == null) {
         instance = new HandShaderRenderer();
      }

      return instance;
   }

   private void var124() {
      if (!this.initialized) {
         this.var125();
         this.firePipeline = new HandFirePipeline();
         this.handTrail = new HandTrailPipeline();
         this.kawaseBlur = new KawaseBlurPipeline();
         this.maskDiff = new MaskDiffPipeline();
         this.edgeGlow = new HandEdgeGlowPipeline();
         this.startTimeNanos = System.nanoTime();
         this.initialized = true;
      }
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
      if (enabled) {
         this.var124();
      } else {
         this.attackImpulse = 0.0F;
         this.slashImpulse = 0.0F;
         this.ctx.endFrame();
         if (this.handTrail != null) {
            this.handTrail.clear();
         }
      }
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public void setFireEffectEnabled(boolean v) {
      this.fireEffectEnabled = v;
   }

   public void setEdgeGlowEnabled(boolean v) {
      this.edgeGlowEnabled = v;
   }

   public void setGlowStrength(float v) {
      this.glowStrength = v;
   }

   public void setIntensity(float v) {
      this.intensity = v;
   }

   public void setRadius(float v) {
      this.radius = v;
   }

   public void setTrailBlurRadius(float v) {
      this.trailBlurRadius = v;
   }

   public void setHandBlurRadius(float v) {
      this.handBlurRadius = v;
   }

   public void setSpeed(float v) {
      this.speed = v;
   }

   public void setFlameHeight(float v) {
      this.flameHeight = v;
   }

   public void setTrailSoftness(float v) {
      this.trailSoftness = v;
   }

   public void setHandSoftness(float v) {
      this.handSoftness = v;
   }

   public static void knifeShown() {
      knifeShownAt = System.currentTimeMillis();
   }

   public void setTrailFade(float v) {
      this.trailFade = v;
   }

   public void setHandFade(float v) {
      this.handFade = v;
   }

   public void setSmoke(float v) {
      this.smoke = v;
   }

   public void setKnifeTrail(boolean v) {
      this.knifeTrail = v;
   }

   public void setGlassHand(boolean v) {
      this.glassHand = v;
   }

   public void setEdgeGlowItemColors(boolean v) {
      this.edgeGlowItemColors = v;
   }

   public void setColor(float r, float g, float b, float a) {
      this.colorR = r;
      this.colorG = g;
      this.colorB = b;
      this.colorA = a;
   }

   public void captureSceneBeforeHands() {
      if (this.enabled) {
         this.var124();
         this.ctx.captureBefore();
      }
   }

   public void recaptureBeforeHands() {
      if (this.enabled) {
         this.ctx.recaptureBefore();
      }
   }

   public void captureSceneAfterHands() {
      if (this.enabled) {
         this.var124();
         this.ctx.captureAfter();
      }
   }

   public boolean renderFireEffect() {
      if (this.enabled && this.ctx.isAfterCaptured()) {
         this.var124();

         boolean var15;
         try {
            Framebuffer fb = this.client.getFramebuffer();
            if (fb == null || fb.getColorAttachment() == null) {
               return false;
            }

            int w = this.ctx.width();
            int h = this.ctx.height();
            this.maskDiff.createMask(this.ctx.mask(), this.ctx.sceneBefore(), this.ctx.sceneAfter(), this.ctx.depthBefore(), this.ctx.depthAfter(), w, h);
            float time = (float)(System.nanoTime() - this.startTimeNanos) / 1.0E9F;
            if (this.fireEffectEnabled) {
               float swing = 0.0F;
               if (this.client.player != null && this.client.player.handSwinging) {
                  swing = 1.0F - Math.min(1.0F, this.client.player.handSwingProgress);
               }

               float activity = Math.max(this.attackImpulse, swing);
               float slash = this.slashImpulse;
               this.attackImpulse = this.attackImpulse * this.handFade;
               float fade = this.knifeTrail
                  ? this.trailFade
                  : (
                     System.currentTimeMillis() - knifeShownAt < 150L
                        ? Math.min(this.trailFade, 0.55F)
                        : (this.glassHand ? Math.min(this.trailFade, 0.7F) : this.trailFade)
                  );
               this.slashImpulse *= fade;
               if (this.attackImpulse < 0.01F) {
                  this.attackImpulse = 0.0F;
               }

               if (this.slashImpulse < 0.01F) {
                  this.slashImpulse = 0.0F;
               }

               float intensity = this.glassHand ? this.intensity * 0.6F : this.intensity;
               float smoke = this.glassHand ? this.smoke * 0.5F : this.smoke;
               GpuTextureView trailView = this.handTrail
                  .update(
                     this.ctx.sceneAfter(),
                     this.ctx.mask(),
                     w,
                     h,
                     time,
                     intensity,
                     this.colorR,
                     this.colorG,
                     this.colorB,
                     this.colorA,
                     this.radius,
                     this.speed,
                     this.flameHeight,
                     this.trailSoftness,
                     this.trailBlurRadius,
                     smoke,
                     activity,
                     slash,
                     this.slashDirection,
                     fade
                  );
               if (trailView != null) {
                  int blurIterations = this.handBlurRadius >= 2.15F ? 3 : (this.handBlurRadius >= 1.05F ? 2 : 1);
                  GpuTextureView smokeView = this.kawaseBlur
                     .blur(this.handTrail.texture(), trailView, w, h, blurIterations, Math.max(1.05F, this.handBlurRadius * 1.22F));
                  if (smokeView == null) {
                     smokeView = trailView;
                  }

                  this.firePipeline
                     .composite(
                        fb.getColorAttachmentView(),
                        this.ctx.sceneAfter(),
                        smokeView,
                        this.ctx.mask(),
                        w,
                        h,
                        time,
                        intensity,
                        this.colorR,
                        this.colorG,
                        this.colorB,
                        this.colorA,
                        this.radius,
                        this.speed,
                        this.flameHeight,
                        this.handSoftness,
                        this.handBlurRadius,
                        smoke,
                        activity
                     );
               }
            } else if (this.edgeGlowEnabled) {
               this.edgeGlow
                  .composite(
                     fb.getColorAttachmentView(),
                     this.ctx.mask(),
                     this.ctx.sceneAfter(),
                     w,
                     h,
                     this.colorR,
                     this.colorG,
                     this.colorB,
                     this.glowStrength,
                     this.edgeGlowItemColors
                  );
            }

            var15 = true;
         } finally {
            this.ctx.endFrame();
         }

         return var15;
      } else {
         return false;
      }
   }

   public void close() {
      this.var125();
      this.ctx.close();
      this.initialized = false;
   }

   private void var125() {
      if (this.firePipeline != null) {
         this.firePipeline.close();
         this.firePipeline = null;
      }

      if (this.handTrail != null) {
         this.handTrail.close();
         this.handTrail = null;
      }

      if (this.kawaseBlur != null) {
         this.kawaseBlur.close();
         this.kawaseBlur = null;
      }

      if (this.maskDiff != null) {
         this.maskDiff.close();
         this.maskDiff = null;
      }

      if (this.edgeGlow != null) {
         this.edgeGlow.close();
         this.edgeGlow = null;
      }
   }
}
