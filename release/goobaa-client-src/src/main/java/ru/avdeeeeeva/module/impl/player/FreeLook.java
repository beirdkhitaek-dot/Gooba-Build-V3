package ru.avdeeeeeva.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.manager.rotation.FreeLookUtil;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.math.SmoothLook;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Free Look",
   desc = "Lets you rotate the camera without changing your movement direction",
   category = Category.RENDER,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class FreeLook extends Module {
   public final BooleanSetting cameraClip = new BooleanSetting(this, "Camera Clip", true);
   public final BooleanSetting thirdPerson = new BooleanSetting(this, "Third Person", true);
   public final BooleanSetting scrollZoom = new BooleanSetting(this, "Scroll Zoom", true);
   public final BooleanSetting zoomAnimation = new BooleanSetting(this, "Zoom Animation", true);
   public final BooleanSetting smoothLook = new BooleanSetting(this, "Smooth Look", false);
   public final SliderSetting smoothness = new SliderSetting(this, "Smoothness", 0.05F, 0.02F, 0.3F, 0.01F).setVisible(() -> this.smoothLook.getValue());
   public final BooleanSetting easeBack = new BooleanSetting(this, "Ease Back", true);
   public final SliderSetting easeBackTime = new SliderSetting(this, "Ease Back Time", 0.25F, 0.05F, 1.0F, 0.05F).setVisible(() -> this.easeBack.getValue());
   public final BooleanSetting holdKey = new BooleanSetting(this, "Hold Key", false);
   public static Boolean testKeyHeld;
   private static final float HEAD_RADIUS = 0.35F;
   private FreeLook.Phase phase = FreeLook.Phase.IDLE;
   private float aimYaw;
   private float aimPitch;
   private final SmoothLook view = new SmoothLook();
   private float shownYaw;
   private float shownPitch;
   private Perspective savedPerspective;
   private float zoomTarget = 1.0F;
   private float zoom = 1.0F;
   private long lastFrame;
   private long returnStart;
   private boolean returnPrimed;
   private float returnFromYaw;
   private float returnFromPitch;
   private float returnOffYaw;
   private float returnOffPitch;
   private float returnZoomFrom;
   private float returnZoomTo;
   private Perspective returnPerspective;
   private boolean inFrame;
   private boolean handOverFrame;

   public static FreeLook getInstance() {
      return Instance.get(FreeLook.class);
   }

   public boolean isLooking() {
      return this.isEnabled() && this.phase == FreeLook.Phase.LOOKING;
   }

   public boolean isReturning() {
      return this.phase == FreeLook.Phase.RETURNING;
   }

   public boolean controlsCamera() {
      return this.phase != FreeLook.Phase.IDLE;
   }

   public boolean zoomActive() {
      return this.phase != FreeLook.Phase.IDLE || this.handOverFrame;
   }

   public boolean takeHandOverFrame() {
      boolean b = this.handOverFrame;
      this.handOverFrame = false;
      return b;
   }

   public float cameraZoom() {
      return this.zoom;
   }

   public boolean wantsScroll() {
      return this.isLooking() && this.scrollZoom.getValue() && mc.options != null && !mc.options.getPerspective().isFirstPerson();
   }

   public void onScroll(double amount) {
      this.zoomTarget = this.zoomTarget * (float)Math.pow(0.88, amount);
      this.zoomTarget = Math.max(0.3F, Math.min(8.0F, this.zoomTarget));
   }

   public boolean capturesMouse() {
      return this.isLooking();
   }

   public void addMouse(double dx, double dy) {
      this.aimYaw += (float)(dx * 0.15);
      this.aimPitch = MathHelper.clamp(this.aimPitch + (float)(dy * 0.15), -90.0F, 90.0F);
   }

   public float[] frame(float baseYaw, float basePitch) {
      this.inFrame = true;

      float[] var3;
      try {
         var3 = this.step(baseYaw, basePitch);
      } finally {
         this.inFrame = false;
      }

      return var3;
   }

   private float[] step(float baseYaw, float basePitch) {
      long now = System.nanoTime();
      float dt = this.lastFrame == 0L ? 0.0F : Math.max(0.0F, (float)(now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      if (this.phase == FreeLook.Phase.LOOKING) {
         if (!this.isEnabled() || mc.player == null) {
            this.phase = FreeLook.Phase.IDLE;
            this.restorePerspective(this.savedPerspective);
            this.savedPerspective = null;
            return null;
         }

         if (this.holdReleased()) {
            this.setEnabled(false, false);
         }
      }

      if (this.phase == FreeLook.Phase.LOOKING) {
         this.view.step(this.aimYaw, this.aimPitch, this.smoothLook.getValue() ? this.smoothness.getValue() : 0.0F);
         this.zoom = approach(this.zoom, this.zoomTarget, dt, 12.0F);
         return this.show(this.view.yaw, this.view.pitch);
      } else if (this.phase != FreeLook.Phase.RETURNING) {
         return null;
      } else {
         if (!this.returnPrimed) {
            this.returnOffYaw = MathHelper.wrapDegrees(this.returnFromYaw - baseYaw);
            this.returnOffPitch = this.returnFromPitch - basePitch;
            this.returnPrimed = true;
         }

         float duration = this.easeBackTime.getValue();
         float k = duration <= 0.0F ? 1.0F : (float)(now - this.returnStart) / 1.0E9F / duration;
         if (k >= 1.0F) {
            this.finishReturn();
            this.shownYaw = baseYaw;
            this.shownPitch = basePitch;
            return null;
         } else {
            float e = k <= 0.0F ? 0.0F : k * k * (3.0F - 2.0F * k);
            float left = 1.0F - e;
            boolean third = mc.options != null && !mc.options.getPerspective().isFirstPerson();
            if (third) {
               this.zoom = this.returnZoomFrom + (this.returnZoomTo - this.returnZoomFrom) * e;
            }

            if (third && this.returnPerspective != null && this.returnPerspective.isFirstPerson() && this.zoom * this.cameraDistance() < 0.35F) {
               this.restorePerspective(this.returnPerspective);
            }

            return this.show(baseYaw + this.returnOffYaw * left, MathHelper.clamp(basePitch + this.returnOffPitch * left, -90.0F, 90.0F));
         }
      }
   }

   private float[] show(float yaw, float pitch) {
      this.shownYaw = yaw;
      this.shownPitch = pitch;
      return new float[]{yaw, pitch};
   }

   private static float approach(float value, float target, float dt, float rate) {
      float next = value + (target - value) * (1.0F - (float)Math.exp(-rate * dt));
      return Math.abs(target - next) < 1.0E-4F ? target : next;
   }

   private float cameraDistance() {
      return mc.player == null ? 4.0F : (float)mc.player.getAttributeValue(EntityAttributes.CAMERA_DISTANCE) * mc.player.getScale();
   }

   @Override
   protected void onEnable() {
      this.startLook();
   }

   @Override
   public void onDisable() {
      this.stopLook();
   }

   public void onWorldChange() {
      if (this.phase == FreeLook.Phase.LOOKING) {
         this.restorePerspective(this.savedPerspective);
      } else if (this.phase == FreeLook.Phase.RETURNING) {
         this.restorePerspective(this.returnPerspective);
      }

      this.phase = FreeLook.Phase.IDLE;
      this.savedPerspective = null;
      this.returnPerspective = null;
      if (this.isEnabled()) {
         this.setEnabled(false, false);
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.options != null) {
         if (this.phase != FreeLook.Phase.LOOKING) {
            this.startLook();
         } else if (this.holdReleased()) {
            this.setEnabled(false, false);
         } else if (this.thirdPerson.getValue() && mc.options.getPerspective().isFirstPerson()) {
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
         }
      }
   }

   private boolean holdReleased() {
      return this.holdKey.getValue() && this.getKey() >= 0 && !this.keyHeld();
   }

   private boolean keyHeld() {
      if (testKeyHeld != null) {
         return testKeyHeld;
      } else {
         int key = this.getKey();
         if (mc.getWindow() == null) {
            return true;
         } else {
            return key <= 7 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key) == 1 : InputUtil.isKeyPressed(mc.getWindow(), key);
         }
      }
   }

   private void startLook() {
      if (mc.player != null && mc.options != null && this.phase != FreeLook.Phase.LOOKING) {
         Perspective now = mc.options.getPerspective();
         float yaw;
         float pitch;
         if (this.phase == FreeLook.Phase.RETURNING) {
            yaw = this.shownYaw;
            pitch = this.shownPitch;
            this.savedPerspective = this.returnPerspective;
            if (now.isFirstPerson()) {
               this.zoom = this.zoomAnimation.getValue() ? 0.05F : 1.0F;
            }
         } else {
            yaw = FreeLookUtil.baseYaw();
            pitch = FreeLookUtil.basePitch();
            this.savedPerspective = now;
            this.zoom = this.zoomAnimation.getValue() && now.isFirstPerson() ? 0.05F : 1.0F;
         }

         this.returnPerspective = null;
         this.aimYaw = yaw;
         this.aimPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
         this.view.reset(this.aimYaw, this.aimPitch);
         this.shownYaw = this.aimYaw;
         this.shownPitch = this.aimPitch;
         this.zoomTarget = 1.0F;
         this.phase = FreeLook.Phase.LOOKING;
         if (this.thirdPerson.getValue()) {
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
         }
      }
   }

   private void stopLook() {
      if (this.phase == FreeLook.Phase.LOOKING) {
         Perspective back = this.savedPerspective == null ? Perspective.FIRST_PERSON : this.savedPerspective;
         this.savedPerspective = null;
         if (this.easeBack.getValue() && this.easeBackTime.getValue() > 0.0F && mc.player != null && mc.options != null) {
            this.phase = FreeLook.Phase.RETURNING;
            this.returnStart = System.nanoTime();
            this.returnPrimed = false;
            this.returnFromYaw = this.shownYaw;
            this.returnFromPitch = this.shownPitch;
            this.returnZoomFrom = this.zoom;
            this.returnZoomTo = back.isFirstPerson() ? 0.0F : 1.0F;
            this.returnPerspective = back;
            if (!back.isFirstPerson()) {
               this.restorePerspective(back);
            }
         } else {
            this.phase = FreeLook.Phase.IDLE;
            this.restorePerspective(back);
         }
      }
   }

   private void finishReturn() {
      this.phase = FreeLook.Phase.IDLE;
      this.restorePerspective(this.returnPerspective);
      this.returnPerspective = null;
   }

   public String testPhase() {
      return this.phase.name();
   }

   public float[] testAim() {
      return new float[]{this.aimYaw, this.aimPitch, this.zoom};
   }

   private void restorePerspective(Perspective p) {
      if (p != null && mc.options != null && mc.options.getPerspective() != p) {
         if (this.inFrame && p.isFirstPerson() && !mc.options.getPerspective().isFirstPerson()) {
            this.zoom = 0.0F;
            this.handOverFrame = true;
         }

         mc.options.setPerspective(p);
      }
   }

   private static enum Phase {
      IDLE,
      LOOKING,
      RETURNING;
   }
}
