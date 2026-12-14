package ru.avdeeeeeva.module.impl.misc;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.render.Camera;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.goobaa.input.BotInput;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.mixin.InputAccessor;
import ru.avdeeeeeva.mixin.KeyBindingAccessor;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.math.SmoothLook;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Freecam",
   category = Category.OTHER,
   subcategory = Subcategory.BASE,
   desc = "Detached camera (WASD = fly)."
)
@Environment(EnvType.CLIENT)
public class Freecam extends Module {
   private static Freecam instance;
   public final SliderSetting speed = new SliderSetting(this, "Speed", 2.0F, 0.1F, 1000.0F, 0.1F);
   public final SliderSetting verticalMultiplier = new SliderSetting(this, "Vertical Speed", 1.0F, 0.2F, 5.0F, 0.05F);
   public final BooleanSetting smoothing = new BooleanSetting(this, "Smoothing", true);
   public final BooleanSetting showPlayerModel = new BooleanSetting(this, "Show Own Body", true);
   public final BooleanSetting showHands = new BooleanSetting(this, "Show Hands", true);
   public final BooleanSetting sneakWhileMining = new BooleanSetting(this, "Sneak While Mining", false);
   public final BooleanSetting keepLastAction = new BooleanSetting(this, "Keep Last Action", true);
   public final BindSetting anchorKey = new BindSetting(this, "Anchor Key Point");
   public final SliderSetting lookSensitivity = new SliderSetting(this, "Look Sensitivity", 0.5F, 0.1F, 2.0F, 0.05F);
   public final SliderSetting lookSmoothing = new SliderSetting(this, "Look Smoothing", 0.06F, 0.0F, 0.4F, 0.01F);
   public final SliderSetting scrollStep = new SliderSetting(this, "Scroll Step", 0.15F, 0.05F, 0.5F, 0.01F);
   private final SmoothLook smoothView = new SmoothLook();
   private double targetSpeed;
   private static final double MIN_SPEED = 0.02;
   private static final double MAX_SPEED = 5000.0;
   private double currentX;
   private double currentY;
   private double currentZ;
   private double prevX;
   private double prevY;
   private double prevZ;
   private float currentYaw;
   private float currentPitch;
   private float prevYaw;
   private float prevPitch;
   private float savedPlayerYaw;
   private float savedPlayerPitch;
   private boolean savedPlayerSneaking;
   private double lastMouseX;
   private double lastMouseY;
   private boolean mouseInitialized;
   private double runtimeSpeed;
   private boolean activationPending;
   private boolean active;
   private boolean savedSmartCull;
   private boolean savedAbilitiesFlying;
   private boolean anchored;
   private Vec3d anchorPoint;
   private boolean holdForward;
   private boolean holdBack;
   private boolean holdLeft;
   private boolean holdRight;
   private boolean holdJump;
   private boolean holdSneak;
   private boolean holdSprint;
   private boolean holdMine;
   private boolean anchorKeyWasDown;
   private long lastAnchorToggle;
   private static final float ENTRY_SECONDS = 0.5F;
   private Vec3d entryFrom;
   private long entryStart;
   private double velX;
   private double velY;
   private double velZ;

   public Freecam() {
      instance = this;
   }

   public static Freecam get() {
      return instance;
   }

   @Override
   protected void onEnable() {
      this.anchored = false;
      this.activationPending = true;
      this.active = false;
      this.mouseInitialized = false;
   }

   @Override
   protected void onDisable() {
      boolean wasActive = this.active;
      this.anchored = false;
      this.holdForward = this.holdBack = this.holdLeft = this.holdRight = false;
      this.holdJump = this.holdSneak = this.holdSprint = this.holdMine = false;
      this.activationPending = this.active = false;
      this.mouseInitialized = false;
      mc.chunkCullingEnabled = this.savedSmartCull;
      if (mc.interactionManager != null) {
         mc.interactionManager.cancelBlockBreaking();
      }

      if (mc.worldRenderer != null) {
         mc.worldRenderer.scheduleTerrainUpdate();
      }

      if (wasActive && mc.player != null && !BotInput.active()) {
         mc.player.setYaw(this.savedPlayerYaw);
         mc.player.setPitch(this.savedPlayerPitch);
         mc.player.setSneaking(this.savedPlayerSneaking);
         mc.player.getAbilities().flying = this.savedAbilitiesFlying;
      }

      mc.mouse.setResolutionChanged();
   }

   @EventHandler
   public void onTick(EventTick event) {
      this.tryCompleteActivation();
      this.pollAnchorKey();
      if (this.active && mc.player != null) {
         if (mc.currentScreen != null || !mc.mouse.isCursorLocked() || !mc.isWindowFocused()) {
            this.resetMouseTracking();
         }

         this.lockPlayerInput(mc.player);
         if (!this.hasHeldMovement() && !isAirborneFlying(mc.player)) {
            mc.player.setVelocity(0.0, mc.player.getVelocity().y, 0.0);
         }

         this.prevX = this.currentX;
         this.prevY = this.currentY;
         this.prevZ = this.currentZ;
         this.prevYaw = this.currentYaw;
         this.prevPitch = this.currentPitch;
         GameOptions o = mc.options;
         double forward = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
         double side = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
         double vertical = (o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0);
         this.easeSpeed();
         double sprint = this.isSprintPhysicallyPressed() ? 1.25 : 1.0;
         double moveSpeed = this.runtimeSpeed * sprint;
         double r = Math.toRadians(this.currentYaw);
         double s = moveSpeed * (this.smoothing.getValue() ? 0.5 : 1.0);
         double tx = (-Math.sin(r) * forward + Math.cos(r) * side) * s;
         double ty = vertical * moveSpeed * this.verticalMultiplier.getValue().floatValue() * (this.smoothing.getValue() ? 0.5 : 1.0);
         double tz = (Math.cos(r) * forward + Math.sin(r) * side) * s;
         boolean moving = forward != 0.0 || side != 0.0 || vertical != 0.0;
         double ease = moving ? 0.45 : 0.28;
         this.velX = this.velX + (tx - this.velX) * ease;
         this.velY = this.velY + (ty - this.velY) * ease;
         this.velZ = this.velZ + (tz - this.velZ) * ease;
         if (!moving && Math.abs(this.velX) + Math.abs(this.velY) + Math.abs(this.velZ) < 1.0E-4) {
            this.velX = this.velY = this.velZ = 0.0;
         }

         this.currentX = this.currentX + this.velX;
         this.currentY = this.currentY + this.velY;
         this.currentZ = this.currentZ + this.velZ;
         this.aimAtAnchor();
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      int key = event.getKey();
      if (this.isActive() && key >= 0 && key == this.anchorKey.get() && mc.currentScreen == null) {
         this.anchorKeyWasDown = true;
         this.toggleAnchorOnce();
      }
   }

   private void toggleAnchorOnce() {
      long now = System.currentTimeMillis();
      if (now - this.lastAnchorToggle >= 150L) {
         this.lastAnchorToggle = now;
         this.toggleAnchor();
      }
   }

   private void pollAnchorKey() {
      int key = this.anchorKey.get();
      boolean down = false;
      if (key >= 0 && mc.getWindow() != null && mc.currentScreen == null) {
         down = key <= 7 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key) == 1 : InputUtil.isKeyPressed(mc.getWindow(), key);
      }

      boolean pressed = down && !this.anchorKeyWasDown;
      this.anchorKeyWasDown = down;
      if (pressed && this.isActive()) {
         this.toggleAnchorOnce();
      }
   }

   private void toggleAnchor() {
      if (this.anchored) {
         this.anchored = false;
         this.anchorPoint = null;
         NotificationManager.send("Lock off", NotificationManager.Type.INFO, new ItemStack(Items.ENDER_EYE), 2000L);
         ChatUtils.addChatMessage("Freecam: lock off");
      } else {
         Camera camera = mc.gameRenderer.getCamera();
         Vec3d eye = camera.getCameraPos();
         Vec3d look = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
         BlockHitResult hit = mc.world
            .raycast(new RaycastContext(eye, eye.add(look.multiply(256.0)), ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
         String what;
         if (hit.getType() == Type.BLOCK) {
            this.anchorPoint = Vec3d.ofCenter(hit.getBlockPos());
            what = mc.world.getBlockState(hit.getBlockPos()).getBlock().getName().getString() + " at " + hit.getBlockPos().toShortString();
         } else {
            this.anchorPoint = eye.add(look.multiply(48.0));
            what = "a point ahead (no block in view)";
         }

         this.anchored = true;
         this.aimAtAnchor();
         this.prevYaw = this.currentYaw;
         this.prevPitch = this.currentPitch;
         NotificationManager.send("Locked on " + what, NotificationManager.Type.INFO, new ItemStack(Items.ENDER_EYE), 3000L);
         ChatUtils.addChatMessage("Freecam: locked on " + what);
      }
   }

   private void aimAtAnchor() {
      if (this.anchored && this.anchorPoint != null) {
         double dx = this.anchorPoint.x - this.currentX;
         double dy = this.anchorPoint.y - this.currentY;
         double dz = this.anchorPoint.z - this.currentZ;
         double flat = Math.sqrt(dx * dx + dz * dz);
         if (!(flat < 1.0E-4) || !(Math.abs(dy) < 1.0E-4)) {
            float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float pitch = (float)(-Math.toDegrees(Math.atan2(dy, flat)));
            this.currentYaw = this.prevYaw + MathHelper.wrapDegrees(yaw - this.prevYaw);
            this.currentPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
         }
      }
   }

   public boolean isAnchored() {
      return this.isActive() && this.anchored;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      if (this.isEnabled()) {
         this.setEnabled(false, false);
      }
   }

   private void tryCompleteActivation() {
      if (this.activationPending && mc.player != null && mc.world != null) {
         ClientPlayerEntity player = mc.player;
         this.runtimeSpeed = this.speed.getValue().floatValue();
         this.targetSpeed = this.runtimeSpeed;
         this.savedPlayerYaw = player.getYaw();
         this.savedPlayerPitch = player.getPitch();
         this.savedPlayerSneaking = player.isSneaking();
         GameOptions o = mc.options;
         boolean keep = this.keepLastAction.getValue() && !BotInput.active();
         this.holdForward = keep && o.forwardKey.isPressed();
         this.holdBack = keep && o.backKey.isPressed();
         this.holdLeft = keep && o.leftKey.isPressed();
         this.holdRight = keep && o.rightKey.isPressed();
         this.holdJump = keep && o.jumpKey.isPressed();
         this.holdSneak = keep && (o.sneakKey.isPressed() || player.isSneaking());
         this.holdSprint = keep && (player.isSprinting() || this.isSprintPhysicallyPressed()) && (this.holdForward || this.holdLeft || this.holdRight);
         this.holdMine = keep && o.attackKey.isPressed();
         Vec3d eye = new Vec3d(player.getX(), player.getY() + player.getStandingEyeHeight(), player.getZ());
         this.entryFrom = mc.gameRenderer.getCamera().getCameraPos();
         this.entryStart = System.nanoTime();
         Vec3d back = Vec3d.fromPolar(player.getPitch(), player.getYaw()).multiply(-1.0);
         Vec3d wanted = eye.add(back.multiply(2.2)).add(0.0, 0.35, 0.0);
         BlockHitResult wall = mc.world.raycast(new RaycastContext(eye, wanted, ShapeType.COLLIDER, FluidHandling.NONE, player));
         Vec3d start = wall.getType() == Type.MISS ? wanted : eye.add(wall.getPos().subtract(eye).multiply(0.8));
         this.currentX = this.prevX = start.x;
         this.currentY = this.prevY = start.y;
         this.currentZ = this.prevZ = start.z;
         this.velX = this.velY = this.velZ = 0.0;
         this.currentYaw = this.prevYaw = player.getYaw();
         this.currentPitch = this.prevPitch = player.getPitch();
         this.smoothView.reset(this.currentYaw, this.currentPitch);
         this.savedAbilitiesFlying = player.getAbilities().flying;
         this.savedSmartCull = mc.chunkCullingEnabled;
         this.activationPending = false;
         this.active = true;
         mc.chunkCullingEnabled = false;
      }
   }

   private boolean isSprintPhysicallyPressed() {
      Key key = ((KeyBindingAccessor)mc.options.sprintKey).goobaa$getBoundKey();
      return key.getCode() >= 0 && InputUtil.isKeyPressed(mc.getWindow(), key.getCode());
   }

   private boolean bodySneaking() {
      return this.holdSneak || this.sneakWhileMining.getValue() && (mc.options.attackKey.isPressed() || this.holdMine);
   }

   public void lockPlayerInput(ClientPlayerEntity player) {
      if (BotInput.active()) {
         player.input.playerInput = BotInput.playerInput();
         ((InputAccessor)player.input).goobaa$setMovementVector(BotInput.movement());
         player.setSneaking(BotInput.get(5));
      } else {
         boolean sneaking = this.bodySneaking();
         player.input.playerInput = this.bodyInput(sneaking);
         ((InputAccessor)player.input).goobaa$setMovementVector(this.bodyMovement());
         player.setSneaking(sneaking);
         if (this.holdSprint && !sneaking) {
            player.setSprinting(true);
         }
      }
   }

   private PlayerInput bodyInput(boolean sneaking) {
      return new PlayerInput(this.holdForward, this.holdBack, this.holdLeft, this.holdRight, this.holdJump, sneaking, this.holdSprint);
   }

   private Vec2f bodyMovement() {
      float forward = (this.holdForward ? 1.0F : 0.0F) - (this.holdBack ? 1.0F : 0.0F);
      float strafe = (this.holdLeft ? 1.0F : 0.0F) - (this.holdRight ? 1.0F : 0.0F);
      return new Vec2f(strafe, forward).normalize();
   }

   private boolean hasHeldMovement() {
      return BotInput.moving() || BotInput.get(4) || this.holdForward || this.holdBack || this.holdLeft || this.holdRight || this.holdJump;
   }

   public static PlayerInput heldBodyInput() {
      Freecam f = instance;
      if (f != null && f.isActive()) {
         return BotInput.active() ? BotInput.playerInput() : f.bodyInput(f.bodySneaking());
      } else {
         return null;
      }
   }

   public static boolean isAirborneFlying(ClientPlayerEntity player) {
      return player != null && (player.isGliding() || player.getAbilities().flying);
   }

   public static boolean isHoldingJump() {
      Freecam f = instance;
      return f != null && f.isActive() && (f.holdJump || BotInput.get(4));
   }

   public static boolean isHoldingMovement() {
      Freecam f = instance;
      return f != null && f.isActive() && (f.holdForward || f.holdBack || f.holdLeft || f.holdRight || BotInput.moving());
   }

   public static boolean isHoldingMine() {
      Freecam f = instance;
      return f != null && f.isActive() && f.holdMine;
   }

   public static Vec2f heldBodyMovement() {
      Freecam f = instance;
      if (f != null && f.isActive() && BotInput.active()) {
         return BotInput.movement();
      } else {
         return f != null ? f.bodyMovement() : Vec2f.ZERO;
      }
   }

   public static void reapplyBodyInput() {
      Freecam f = instance;
      MinecraftClient mc2 = MinecraftClient.getInstance();
      if (f != null && f.isActive() && mc2 != null && mc2.player != null) {
         f.lockPlayerInput(mc2.player);
      }
   }

   public void testPose(double x, double y, double z, float yaw, float pitch) {
      this.currentX = this.prevX = x;
      this.currentY = this.prevY = y;
      this.currentZ = this.prevZ = z;
      this.currentYaw = this.prevYaw = yaw;
      this.currentPitch = this.prevPitch = pitch;
      this.velX = this.velY = this.velZ = 0.0;
      this.entryFrom = null;
      this.smoothView.reset(yaw, pitch);
   }

   public boolean isActive() {
      return this.isEnabled() && this.active;
   }

   public boolean isShowPlayerModel() {
      return this.showPlayerModel.getValue();
   }

   public boolean renderHands() {
      return !this.isActive() || this.showHands.getValue();
   }

   public double getInterpolatedX(float t) {
      return MathHelper.lerp(MathHelper.clamp(t, 0.0F, 1.0F), this.prevX, this.currentX);
   }

   public double getInterpolatedY(float t) {
      return MathHelper.lerp(MathHelper.clamp(t, 0.0F, 1.0F), this.prevY, this.currentY);
   }

   public double getInterpolatedZ(float t) {
      return MathHelper.lerp(MathHelper.clamp(t, 0.0F, 1.0F), this.prevZ, this.currentZ);
   }

   public float getInterpolatedYaw(float t) {
      return this.anchored && this.anchorPoint != null ? this.anchorAngles(t)[0] : this.currentYaw;
   }

   public float getInterpolatedPitch(float t) {
      return this.anchored && this.anchorPoint != null ? this.anchorAngles(t)[1] : this.currentPitch;
   }

   public float[] viewAngles(float t) {
      if (this.anchored && this.anchorPoint != null) {
         float[] a = this.anchorAngles(t);
         this.smoothView.reset(a[0], a[1]);
         return a;
      } else {
         this.smoothView.step(this.currentYaw, this.currentPitch, this.lookSmoothing.getValue());
         return new float[]{this.smoothView.yaw, this.smoothView.pitch};
      }
   }

   public Vec3d getInterpolatedPos(float t) {
      Vec3d pos = new Vec3d(this.getInterpolatedX(t), this.getInterpolatedY(t), this.getInterpolatedZ(t));
      if (this.entryFrom != null) {
         float k = (float)(System.nanoTime() - this.entryStart) / 1.0E9F / 0.5F;
         if (k >= 1.0F) {
            this.entryFrom = null;
         } else {
            float e = 1.0F - (float)Math.pow(1.0F - k, 3.0);
            pos = this.entryFrom.lerp(pos, e);
         }
      }

      return pos;
   }

   private float[] anchorAngles(float t) {
      double dx = this.anchorPoint.x - this.getInterpolatedX(t);
      double dy = this.anchorPoint.y - this.getInterpolatedY(t);
      double dz = this.anchorPoint.z - this.getInterpolatedZ(t);
      double flat = Math.sqrt(dx * dx + dz * dz);
      if (flat < 1.0E-4 && Math.abs(dy) < 1.0E-4) {
         return new float[]{this.currentYaw, this.currentPitch};
      } else {
         float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
         float pitch = (float)(-Math.toDegrees(Math.atan2(dy, flat)));
         yaw = this.currentYaw + MathHelper.wrapDegrees(yaw - this.currentYaw);
         return new float[]{yaw, MathHelper.clamp(pitch, -90.0F, 90.0F)};
      }
   }

   public float getCurrentYaw() {
      return this.currentYaw;
   }

   public float getCurrentPitch() {
      return this.currentPitch;
   }

   public float getLookSensitivity() {
      return this.lookSensitivity.getValue();
   }

   public void setRotation(float yaw, float pitch) {
      this.currentYaw = yaw;
      this.currentPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
   }

   public void handleMousePosition(double x, double y) {
      if (this.anchored) {
         this.lastMouseX = x;
         this.lastMouseY = y;
         this.mouseInitialized = true;
      } else if (!this.mouseInitialized) {
         this.lastMouseX = x;
         this.lastMouseY = y;
         this.mouseInitialized = true;
      } else {
         double dx = x - this.lastMouseX;
         double dy = y - this.lastMouseY;
         this.lastMouseX = x;
         this.lastMouseY = y;
         if (!(Math.abs(dx) > 200.0) && !(Math.abs(dy) > 200.0)) {
            this.setRotation(
               this.currentYaw + (float)(dx * this.getLookSensitivity() * 0.15), this.currentPitch + (float)(dy * this.getLookSensitivity() * 0.15)
            );
         }
      }
   }

   public void resetMouseTracking() {
      this.mouseInitialized = false;
   }

   public void adjustSpeedFromScroll(double scroll) {
      if (scroll != 0.0) {
         if (this.targetSpeed <= 0.0) {
            this.targetSpeed = Math.max(0.02, this.runtimeSpeed);
         }

         double notches = Math.max(-5.0, Math.min(5.0, scroll));
         this.targetSpeed = MathHelper.clamp(this.targetSpeed * Math.pow(1.0 + this.scrollStep.getValue().floatValue(), notches), 0.02, 5000.0);
         if (mc.player != null) {
            mc.player.sendMessage(Text.literal("Freecam speed: " + formatSpeed(this.targetSpeed)), true);
         }
      }
   }

   private void easeSpeed() {
      if (this.targetSpeed <= 0.0) {
         this.targetSpeed = Math.max(0.02, this.runtimeSpeed);
      }

      double from = Math.log(Math.max(0.02, this.runtimeSpeed));
      double to = Math.log(this.targetSpeed);
      double next = from + (to - from) * 0.3;
      this.runtimeSpeed = Math.abs(to - next) < 0.001 ? this.targetSpeed : Math.exp(next);
   }

   private static String formatSpeed(double v) {
      return v < 1.0 ? String.format(Locale.ROOT, "%.2f", v) : (v < 10.0 ? String.format(Locale.ROOT, "%.1f", v) : String.valueOf(Math.round(v)));
   }

   public double[] testSpeeds() {
      return new double[]{this.targetSpeed, this.runtimeSpeed};
   }
}
