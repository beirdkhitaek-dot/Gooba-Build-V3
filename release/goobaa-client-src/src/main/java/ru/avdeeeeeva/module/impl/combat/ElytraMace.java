package ru.avdeeeeeva.module.impl.combat;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.WeaponSwapUtil;

@ModuleInfo(
   name = "Auto Elytra Mace",
   desc = "Rockets up with an elytra, then dives onto the target and smashes them with a mace",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class ElytraMace extends Module {
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", -1, true);
   public final SliderSetting range = new SliderSetting(this, "Range", 24.0F, 4.0F, 64.0F, 1.0F);
   public final SliderSetting height = new SliderSetting(this, "Height", 18.0F, 6.0F, 50.0F, 1.0F);
   public final SliderSetting apexPause = new SliderSetting(this, "Apex Pause", 3.0F, 0.0F, 10.0F, 1.0F);
   public final SliderSetting swapDelay = new SliderSetting(this, "Swap Delay", 1.0F, 0.0F, 4.0F, 1.0F);
   public final SliderSetting rotationSpeed = new SliderSetting(this, "Turn Speed", 5.0F, 1.0F, 10.0F, 0.1F);
   public final SliderSetting endSlot = new SliderSetting(this, "End Slot", 0.0F, 0.0F, 9.0F, 1.0F);
   public final BooleanSetting extraRocket = new BooleanSetting(this, "Extra Rocket", true);
   public final BooleanSetting useMaceSwap = new BooleanSetting(this, "Use Mace Swap", false);
   public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore Friends", true);
   private ElytraMace.Phase phase = ElytraMace.Phase.IDLE;
   private PlayerEntity target;
   private Vec3d lastTargetPos;
   private Vec3d targetVelocity = Vec3d.ZERO;
   private int ticks;
   private int rockets;
   private int takeoffTries;
   private int startSlot = -1;
   private boolean keyWasDown;
   private boolean holdingJump;
   private int jumpReleasedFor;
   private boolean swung;
   private final Deque<ElytraMace.Press> presses = new ArrayDeque<>();
   private int pressCooldown;
   private int settle;
   private boolean rotating;
   private float desiredYaw;
   private float desiredPitch;
   private float turnBoost = 1.0F;
   private double velYaw;
   private double velPitch;
   private double carryYaw;
   private double carryPitch;
   private long lastFrame;
   private float noiseClock;

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.reset();
   }

   private void reset() {
      this.releaseJump();
      this.phase = ElytraMace.Phase.IDLE;
      this.target = null;
      this.lastTargetPos = null;
      this.targetVelocity = Vec3d.ZERO;
      this.ticks = 0;
      this.rockets = 0;
      this.takeoffTries = 0;
      this.startSlot = -1;
      this.swung = false;
      this.presses.clear();
      this.pressCooldown = 0;
      this.settle = 0;
      this.rotating = false;
      this.velYaw = this.velPitch = 0.0;
      this.carryYaw = this.carryPitch = 0.0;
      this.lastFrame = 0L;
   }

   private void finish() {
      int chosen = Math.round(this.endSlot.getValue());
      int slot = chosen >= 1 ? chosen - 1 : this.startSlot;
      this.reset();
      if (slot != -1 && mc.player != null && mc.player.getInventory().getSelectedSlot() != slot) {
         this.pressHotbar(slot);
      }
   }

   private void go(ElytraMace.Phase next) {
      this.phase = next;
      this.ticks = 0;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.getNetworkHandler() != null) {
         boolean keyDown = mc.currentScreen == null && CombatUtil.isPressed(this.activateKey.get());
         boolean pressed = keyDown && !this.keyWasDown;
         this.keyWasDown = keyDown;
         if (this.phase == ElytraMace.Phase.IDLE) {
            if (pressed) {
               this.start();
            }
         } else if (!pressed && mc.player.isAlive() && mc.currentScreen == null) {
            this.ticks++;
            if (this.target != null
               && !this.target.isRemoved()
               && !this.target.isDead()
               && !(mc.player.distanceTo(this.target) > this.range.getValue() + 48.0F)) {
               this.trackTarget();
               if (this.holdingJump) {
                  this.releaseJump();
               } else {
                  this.jumpReleasedFor++;
               }

               this.playPresses();
               switch (this.phase) {
                  case TAKEOFF:
                     this.takeoff();
                     break;
                  case LAUNCH:
                     this.launch();
                     break;
                  case ASCEND:
                     this.ascend();
                     break;
                  case APEX:
                     this.apex();
                     break;
                  case DIVE:
                     this.dive();
                     break;
                  case STRIKE:
                     this.strike();
               }
            } else {
               this.finish();
            }
         } else {
            this.finish();
         }
      }
   }

   private void start() {
      PlayerEntity found = this.findTarget();
      boolean wearingElytra = this.wearingElytra();
      boolean wearingChest = CombatUtil.isChestArmor(mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem());
      if (found != null
         && (wearingElytra || hotbar(stack -> stack.isOf(Items.ELYTRA)) != -1)
         && (wearingChest || hotbar(stack -> CombatUtil.isChestArmor(stack.getItem())) != -1)
         && hotbar(stack -> stack.isOf(Items.FIREWORK_ROCKET)) != -1
         && hotbar(stack -> stack.isOf(Items.MACE)) != -1) {
         this.target = found;
         this.startSlot = mc.player.getInventory().getSelectedSlot();
         this.rockets = 0;
         this.takeoffTries = 0;
         this.jumpReleasedFor = 10;
         this.go(ElytraMace.Phase.TAKEOFF);
      }
   }

   private void takeoff() {
      this.face(this.target.getEyePos(), -20.0F, 1.0F);
      if (this.busy()) {
         this.ticks = 0;
      } else if (!this.wearingElytra()) {
         this.queueWear(stack -> stack.isOf(Items.ELYTRA), false);
         this.ticks = 0;
      } else if (this.ticks >= 2) {
         if (mc.player.isGliding()) {
            this.go(ElytraMace.Phase.LAUNCH);
         } else {
            if (mc.player.isOnGround()) {
               if (this.jumpReleasedFor >= 2) {
                  if (++this.takeoffTries > 4) {
                     this.finish();
                     return;
                  }

                  this.pressJump();
               }
            } else if (mc.player.getVelocity().y < 0.2 && this.jumpReleasedFor >= 2) {
               this.pressJump();
            }

            if (this.ticks > 60) {
               this.finish();
            }
         }
      }
   }

   private void launch() {
      this.face(this.target.getEyePos(), -88.0F, 1.6F);
      if (this.keepGliding()) {
         boolean lookingUp = mc.player.getPitch() <= -70.0F && mc.crosshairTarget != null && mc.crosshairTarget.getType() == Type.MISS;
         if (!this.busy() && (lookingUp || this.ticks > 16)) {
            this.queueRocket();
            this.go(ElytraMace.Phase.ASCEND);
         }
      }
   }

   private void ascend() {
      this.face(this.target.getEyePos(), -88.0F, 1.0F);
      double above = mc.player.getY() - this.target.getY();
      if (above >= this.height.getValue().floatValue()) {
         this.go(ElytraMace.Phase.APEX);
      } else if (this.keepGliding()) {
         if (!this.busy() && this.ticks > 14 && mc.player.getVelocity().y < 0.25) {
            if (this.extraRocket.getValue() && this.rockets < 3 && hotbar(stack -> stack.isOf(Items.FIREWORK_ROCKET)) != -1) {
               this.queueRocket();
               this.ticks = 0;
            } else {
               this.go(ElytraMace.Phase.APEX);
            }
         }

         if (this.ticks > 90) {
            this.go(ElytraMace.Phase.APEX);
         }
      }
   }

   private void apex() {
      if (this.ticks == 1) {
         this.presses.clear();
         this.queueWear(stack -> CombatUtil.isChestArmor(stack.getItem()), true);
      }

      this.aimAt(this.leadPoint(), 1.0F);
      if (!this.busy() && this.ticks > Math.round(this.apexPause.getValue())) {
         this.go(ElytraMace.Phase.DIVE);
      }
   }

   private void dive() {
      Vec3d lead = this.leadPoint();
      this.aimAt(lead, 1.4F);
      if (!this.busy()) {
         if (!this.wearingElytra()) {
            this.queueWear(stack -> stack.isOf(Items.ELYTRA), true);
         } else if (!mc.player.isGliding() && !mc.player.isOnGround() && this.jumpReleasedFor >= 2) {
            this.pressJump();
         }
      }

      double distance = mc.player.getEyePos().distanceTo(this.closestPoint());
      double speed = Math.max(0.4, mc.player.getVelocity().length());
      double reach = mc.player.getEntityInteractionRange();
      double ticksToReach = Math.max(0.0, distance - reach) / speed;
      double swapTicks = 3.0 * Math.max(1.0, (double)this.swapDelay.getValue().floatValue()) + 3.0;
      if (this.busy() || !this.wearingElytra() || !mc.player.isGliding() || !(ticksToReach <= swapTicks) && !(distance <= reach + 2.0)) {
         if (mc.player.isOnGround() || this.ticks > 160) {
            this.finish();
         }
      } else {
         this.queueWear(stack -> CombatUtil.isChestArmor(stack.getItem()), true);
         this.go(ElytraMace.Phase.STRIKE);
      }
   }

   private void strike() {
      Vec3d aim = this.target.getBoundingBox().getCenter().add(this.targetVelocity);
      this.aimAt(aim, 3.0F);
      if (this.swung) {
         if (this.ticks > 2) {
            this.finish();
         }
      } else {
         if (!this.busy() && this.wearingElytra()) {
            this.queueWear(stack -> CombatUtil.isChestArmor(stack.getItem()), true);
         }

         double reach = mc.player.getEntityInteractionRange();
         int weapon = this.weaponSlot();
         boolean ready = weapon != -1 && mc.player.getInventory().getSelectedSlot() == weapon && !mc.player.isGliding();
         boolean inReach = mc.player.getEyePos().squaredDistanceTo(this.closestPoint()) <= reach * reach;
         if (ready && inReach) {
            boolean onTarget = mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == this.target;
            if (onTarget || this.lookHits(reach)) {
               this.swapToMaceForHit();
               this.pressKey(mc.options.attackKey);
               this.swung = true;
               this.ticks = 0;
               return;
            }

            if (this.aimError(aim) < 30.0) {
               this.swapToMaceForHit();
               mc.interactionManager.attackEntity(mc.player, this.target);
               mc.player.swingHand(Hand.MAIN_HAND);
               this.swung = true;
               this.ticks = 0;
               return;
            }
         }

         if (mc.player.isOnGround() || this.ticks > 50) {
            this.finish();
         }
      }
   }

   private Vec3d closestPoint() {
      Vec3d eye = mc.player.getEyePos();
      Box box = this.target.getBoundingBox();
      return new Vec3d(
         MathHelper.clamp(eye.x, box.minX, box.maxX),
         MathHelper.clamp(eye.y, box.minY, box.maxY),
         MathHelper.clamp(eye.z, box.minZ, box.maxZ)
      );
   }

   private double aimError(Vec3d point) {
      Vec3d to = point.subtract(mc.player.getEyePos()).normalize();
      Vec3d look = mc.player.getRotationVec(1.0F);
      return Math.toDegrees(Math.acos(MathHelper.clamp(to.dotProduct(look), -1.0, 1.0)));
   }

   private boolean keepGliding() {
      if (mc.player.isGliding()) {
         return true;
      } else {
         if (mc.player.isOnGround()) {
            this.go(ElytraMace.Phase.TAKEOFF);
         } else if (this.jumpReleasedFor >= 2 && this.wearingElytra()) {
            this.pressJump();
         }

         return false;
      }
   }

   private boolean busy() {
      return !this.presses.isEmpty() || this.settle > 0;
   }

   private void playPresses() {
      if (this.presses.isEmpty() && this.settle > 0) {
         this.settle--;
      }

      if (this.pressCooldown > 0) {
         this.pressCooldown--;
      } else {
         int delay = Math.round(this.swapDelay.getValue());

         do {
            ElytraMace.Press press = this.presses.poll();
            if (press == null) {
               return;
            }

            this.settle = 2;
            if (press.rocket()) {
               this.rockets++;
            }

            if (press.key() == null) {
               this.pressHotbar(press.slot());
            } else {
               this.pressKey(press.key());
            }
         } while (delay == 0);

         this.pressCooldown = Math.max(0, delay - 1);
      }
   }

   private void queueWear(Predicate<ItemStack> item, boolean thenMace) {
      int slot = hotbar(item);
      if (slot != -1) {
         this.presses.add(new ElytraMace.Press(null, slot, false));
         this.presses.add(new ElytraMace.Press(mc.options.useKey, -1, false));
         if (thenMace) {
            int weapon = this.weaponSlot();
            if (weapon != -1 && weapon != slot) {
               this.presses.add(new ElytraMace.Press(null, weapon, false));
            }
         }
      }
   }

   private int weaponSlot() {
      if (this.useMaceSwap.getValue()) {
         Item from = MaceSwap.swapFromItem();
         int slot = from != null ? hotbar(stack -> stack.isOf(from)) : hotbar(stack -> stack.isIn(ItemTags.SWORDS));
         if (slot != -1) {
            return slot;
         }
      }

      return hotbar(stack -> stack.isOf(Items.MACE));
   }

   private void swapToMaceForHit() {
      if (this.useMaceSwap.getValue() && !mc.player.getMainHandStack().isOf(Items.MACE)) {
         MaceSwap maceSwap = Instance.get(MaceSwap.class);
         if (maceSwap == null || !maceSwap.isEnabled()) {
            int mace = hotbar(stack -> stack.isOf(Items.MACE));
            if (mace != -1) {
               WeaponSwapUtil.select(mace);
            }
         }
      }
   }

   private void queueRocket() {
      int slot = hotbar(stack -> stack.isOf(Items.FIREWORK_ROCKET));
      if (slot != -1) {
         this.presses.add(new ElytraMace.Press(null, slot, false));
         this.presses.add(new ElytraMace.Press(mc.options.useKey, -1, true));
      }
   }

   private void pressKey(KeyBinding binding) {
      if (!binding.isUnbound()) {
         KeyBinding.onKeyPressed(InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey()));
      }
   }

   private void pressHotbar(int slot) {
      if (slot >= 0 && slot <= 8) {
         KeyBinding binding = mc.options.hotbarKeys[slot];
         if (binding.isUnbound()) {
            mc.player.getInventory().setSelectedSlot(slot);
         } else {
            this.pressKey(binding);
         }
      }
   }

   private void pressJump() {
      mc.options.jumpKey.setPressed(true);
      this.holdingJump = true;
      this.jumpReleasedFor = 0;
   }

   private void releaseJump() {
      if (this.holdingJump) {
         this.holdingJump = false;
         KeyBinding.updatePressedStates();
      }
   }

   private boolean wearingElytra() {
      return mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
   }

   private static int hotbar(Predicate<ItemStack> filter) {
      for (int slot = 0; slot < 9; slot++) {
         if (filter.test(mc.player.getInventory().getStack(slot))) {
            return slot;
         }
      }

      return -1;
   }

   private PlayerEntity findTarget() {
      double maxSq = this.range.getValue() * this.range.getValue();
      return mc.targetedEntity instanceof PlayerEntity looked && this.eligible(looked)
         ? looked
         : mc.world
            .getPlayers()
            .stream()
            .filter(this::eligible)
            .filter(player -> mc.player.squaredDistanceTo(player) <= maxSq)
            .min(Comparator.comparingDouble(player -> mc.player.squaredDistanceTo(player)))
            .orElse(null);
   }

   private boolean eligible(PlayerEntity player) {
      return player != mc.player && !player.isDead() && !player.isRemoved() && !player.isSpectator()
         ? !this.ignoreFriends.getValue() || !CombatUtil.isFriend(player)
         : false;
   }

   private void trackTarget() {
      Vec3d pos = this.target.getEntityPos();
      if (this.lastTargetPos != null) {
         Vec3d step = pos.subtract(this.lastTargetPos);
         if (step.lengthSquared() > 4.0) {
            step = Vec3d.ZERO;
         }

         this.targetVelocity = this.targetVelocity.multiply(0.5).add(step.multiply(0.5));
      }

      this.lastTargetPos = pos;
   }

   private Vec3d leadPoint() {
      Vec3d center = this.target.getBoundingBox().getCenter();
      double speed = Math.max(0.6, mc.player.getVelocity().length());
      double ticksAhead = MathHelper.clamp(mc.player.getEyePos().distanceTo(center) / speed, 0.0, 25.0);
      return center.add(this.targetVelocity.x * ticksAhead, 0.0, this.targetVelocity.z * ticksAhead);
   }

   private boolean lookHits(double reach) {
      Vec3d eye = mc.player.getEyePos();
      Vec3d end = eye.add(mc.player.getRotationVec(1.0F).multiply(reach));
      Box box = this.target.getBoundingBox().expand(this.target.getTargetingMargin());
      return box.contains(eye) || box.raycast(eye, end).isPresent();
   }

   private float[] angles(Vec3d to) {
      Vec3d delta = to.subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z))));
      return new float[]{yaw, MathHelper.clamp(pitch, -90.0F, 90.0F)};
   }

   private void aimAt(Vec3d to, float boost) {
      float[] angles = this.angles(to);
      this.desiredYaw = angles[0];
      this.desiredPitch = angles[1];
      this.turnBoost = boost;
      this.rotating = true;
   }

   private void face(Vec3d to, float pitch, float boost) {
      this.desiredYaw = this.angles(to)[0];
      this.desiredPitch = pitch;
      this.turnBoost = boost;
      this.rotating = true;
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      long now = System.nanoTime();
      double dt = this.lastFrame == 0L ? 0.0 : Math.min(0.05, (now - this.lastFrame) / 1.0E9);
      this.lastFrame = now;
      if (mc.player != null && this.phase != ElytraMace.Phase.IDLE && this.rotating && !(dt <= 0.0)) {
         double errYaw = MathHelper.wrapDegrees(this.desiredYaw - mc.player.getYaw());
         double errPitch = this.desiredPitch - mc.player.getPitch();
         double speed = this.rotationSpeed.getValue() * this.turnBoost;
         this.noiseClock += (float)dt;
         double wobble = 1.0 + 0.07 * Math.sin(this.noiseClock * 6.1) + 0.04 * Math.sin(this.noiseClock * 13.3 + 0.7);
         double wantYaw = errYaw * speed * 2.2 * wobble;
         double wantPitch = errPitch * speed * 2.2 * wobble;
         double maxSpeed = 70.0 * speed;
         double length = Math.hypot(wantYaw, wantPitch);
         if (length > maxSpeed) {
            wantYaw *= maxSpeed / length;
            wantPitch *= maxSpeed / length;
         }

         double accel = 1.0 - Math.exp(-dt * (6.0 + speed * 2.0));
         this.velYaw = this.velYaw + (wantYaw - this.velYaw) * accel;
         this.velPitch = this.velPitch + (wantPitch - this.velPitch) * accel;
         double stepYaw = this.velYaw * dt + this.carryYaw;
         double stepPitch = this.velPitch * dt + this.carryPitch;
         double sens = (Double)mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
         double unit = sens * sens * sens * 8.0 * 0.15;
         long stepsYaw = Math.round(stepYaw / unit);
         long stepsPitch = Math.round(stepPitch / unit);
         this.carryYaw = stepYaw - stepsYaw * unit;
         this.carryPitch = stepPitch - stepsPitch * unit;
         if (stepsYaw != 0L || stepsPitch != 0L) {
            mc.player.changeLookDirection(stepsYaw * unit / 0.15, stepsPitch * unit / 0.15);
         }
      }
   }

   private static enum Phase {
      IDLE,
      TAKEOFF,
      LAUNCH,
      ASCEND,
      APEX,
      DIVE,
      STRIKE;
   }

   private record Press(KeyBinding key, int slot, boolean rocket) {
   }
}
