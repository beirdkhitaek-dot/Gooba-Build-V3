package ru.avdeeeeeva.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.hit.EntityHitResult;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.KeyPress;

@ModuleInfo(
   name = "Kill Aura",
   desc = "Aims with Aim Assist and hits targets through your real aim; can circle, jump and crit",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class KillAura extends Module {
   public final SliderSetting range = new SliderSetting(this, "Range", 3.0F, 2.0F, 3.5F, 0.05F);
   public final SliderSetting aimRange = new SliderSetting(this, "Aim Range", 4.5F, 3.0F, 6.0F, 0.1F);
   public final SliderSetting fov = new SliderSetting(this, "FOV", 120.0F, 30.0F, 360.0F, 5.0F);
   public final SliderSetting aimSpeed = new SliderSetting(this, "Aim Speed", 9.0F, 1.0F, 10.0F, 0.1F);
   public final BooleanSetting snap = new BooleanSetting(this, "Snap", true);
   public final BooleanSetting requireClick = new BooleanSetting(this, "Require Click", false);
   public final BooleanSetting requireWeapon = new BooleanSetting(this, "Require Weapon", true);
   public final BooleanSetting playersOnly = new BooleanSetting(this, "Players Only", true);
   public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore Friends", true);
   public final BooleanSetting strafe = new BooleanSetting(this, "Strafe", false);
   public final SliderSetting strafeDistance = new SliderSetting(this, "Strafe Distance", 1.6F, 0.8F, 3.4F, 0.1F).setVisible(this.strafe::getValue);
   public final BooleanSetting autoJump = new BooleanSetting(this, "Auto Jump", false);
   public final BooleanSetting critsOnly = new BooleanSetting(this, "Crits Only", false);
   private Entity target;
   private float threshold = 0.95F;
   private int reaction;
   private boolean holdingKeys;
   private int strafeSide = 1;
   private int flipWait;
   private int unseenTicks;

   public boolean hasTarget() {
      return this.target != null;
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
      this.setTarget(null);
      this.releaseKeys();
   }

   private void setTarget(Entity next) {
      if (this.target != null && next == null) {
         AimAssist aimAssist = Instance.get(AimAssist.class);
         if (aimAssist != null) {
            aimAssist.release();
         }
      }

      this.target = next;
   }

   private void releaseKeys() {
      if (this.holdingKeys) {
         this.holdingKeys = false;
         KeyBinding.updatePressedStates();
      }
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.currentScreen == null) {
         boolean active = (!this.requireClick.getValue() || CombatUtil.mouseDown(0))
            && (!this.requireWeapon.getValue() || isWeapon(mc.player.getMainHandStack()))
            && !mc.player.isUsingItem();
         this.setTarget(active ? this.findTarget() : null);
         if (this.target == null) {
            this.releaseKeys();
         } else {
            this.move();
            this.attack();
         }
      } else {
         this.reset();
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      AimAssist aimAssist = Instance.get(AimAssist.class);
      if (this.target instanceof LivingEntity living && aimAssist != null) {
         aimAssist.aim(event, living, this.snap.getValue(), this.aimSpeed.getValue().floatValue());
      }
   }

   private Entity findTarget() {
      if (this.target != null && this.valid(this.target, true)) {
         return this.target;
      } else {
         Entity best = null;
         double bestScore = Double.MAX_VALUE;

         for (Entity entity : mc.world.getEntities()) {
            if (this.valid(entity, false)) {
               double score = this.angleTo(entity) + mc.player.distanceTo(entity) * 4.0;
               if (score < bestScore) {
                  bestScore = score;
                  best = entity;
               }
            }
         }

         this.unseenTicks = 0;
         return best;
      }
   }

   private boolean valid(Entity entity, boolean current) {
      if (!(entity != mc.player && entity instanceof LivingEntity living) || !living.isAlive() || living.isDead()) {
         return false;
      } else if (!entity.isInvisible() && !entity.isSpectator()) {
         if (entity instanceof PlayerEntity player) {
            if (player.isCreative() || this.ignoreFriends.getValue() && CombatUtil.isFriend(player)) {
               return false;
            }

            AntiBot antiBot = AntiBot.getInstance();
            if (antiBot != null && antiBot.isEnabled() && antiBot.isBot(player)) {
               return false;
            }
         } else if (this.playersOnly.getValue() || !(entity instanceof Monster)) {
            return false;
         }

         if (!current) {
            return !(distanceToBox(entity) > this.aimRange.getValue().floatValue()) && mc.player.canSee(entity)
               ? this.angleTo(entity) <= this.fov.getValue() * 0.5F
               : false;
         } else if (distanceToBox(entity) > this.aimRange.getValue().floatValue() + 1.5) {
            return false;
         } else {
            this.unseenTicks = mc.player.canSee(entity) ? 0 : this.unseenTicks + 1;
            return this.unseenTicks < 10;
         }
      } else {
         return false;
      }
   }

   private double angleTo(Entity entity) {
      Vec3d delta = entity.getBoundingBox().getCenter().subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));
      return Math.hypot(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), pitch - mc.player.getPitch());
   }

   private static double distanceToBox(Entity entity) {
      Vec3d eye = mc.player.getEyePos();
      Box box = entity.getBoundingBox();
      double x = MathHelper.clamp(eye.x, box.minX, box.maxX);
      double y = MathHelper.clamp(eye.y, box.minY, box.maxY);
      double z = MathHelper.clamp(eye.z, box.minZ, box.maxZ);
      return eye.distanceTo(new Vec3d(x, y, z));
   }

   private void move() {
      boolean strafing = this.strafe.getValue();
      boolean crits = this.critsOnly.getValue() && this.canCrit();
      boolean jumping = this.autoJump.getValue() || crits;
      if (!strafing && !jumping && !crits) {
         this.releaseKeys();
      } else {
         boolean airborne = !mc.player.isOnGround();
         if (strafing) {
            if (physicallyHeld(mc.options.leftKey)) {
               this.strafeSide = 1;
            } else if (physicallyHeld(mc.options.rightKey)) {
               this.strafeSide = -1;
            }

            if (this.flipWait > 0) {
               this.flipWait--;
            } else if (mc.player.horizontalCollision) {
               this.strafeSide = -this.strafeSide;
               this.flipWait = 10;
            }

            double distance = Math.hypot(this.target.getX() - mc.player.getX(), this.target.getZ() - mc.player.getZ());
            double want = this.strafeDistance.getValue().floatValue();
            boolean forward = distance > want - 0.3;
            boolean back = distance < want - 0.9;
            mc.options.forwardKey.setPressed(forward && !back);
            mc.options.backKey.setPressed(back);
            mc.options.leftKey.setPressed(this.strafeSide > 0);
            mc.options.rightKey.setPressed(this.strafeSide < 0);
            boolean critAir = this.critsOnly.getValue() && this.canCrit() && !mc.player.isOnGround();
            if (forward && !back && !critAir && !mc.player.isSprinting() && mc.player.getHungerManager().getFoodLevel() > 6) {
               mc.player.setSprinting(true);
            }
         }

         if (crits && airborne) {
            mc.options.sprintKey.setPressed(false);
            if (mc.player.isSprinting()) {
               mc.player.setSprinting(false);
            }
         }

         boolean wantJump = jumping && !airborne && !mc.player.isInFluid() && (!crits || mc.player.getAttackCooldownProgress(0.5F) > 0.45F);
         mc.options.jumpKey.setPressed(wantJump);
         this.holdingKeys = true;
      }
   }

   private void attack() {
      if (mc.crosshairTarget instanceof EntityHitResult hit
         && hit.getEntity() == this.target
         && !(distanceToBox(this.target) > this.range.getValue().floatValue())
         && !(mc.player.getAttackCooldownProgress(0.5F) < this.threshold)
         && (!this.critsOnly.getValue() || !this.canCrit() || this.critReady())) {
         if (this.reaction > 0 && !this.critsOnly.getValue()) {
            this.reaction--;
         } else {
            KeyPress.press(mc.options.attackKey);
            ThreadLocalRandom random = ThreadLocalRandom.current();
            this.threshold = 0.92F + random.nextFloat() * 0.08F;
            this.reaction = random.nextInt(3) == 0 ? 1 : 0;
         }
      }
   }

   private boolean critReady() {
      if (mc.player.isOnGround() || mc.player.fallDistance <= 0.0 || mc.player.getVelocity().y > -0.08) {
         return false;
      } else if (mc.player.isSprinting()) {
         mc.player.setSprinting(false);
         return false;
      } else {
         Box below = mc.player.getBoundingBox().offset(0.0, mc.player.getVelocity().y, 0.0);
         return mc.world.isSpaceEmpty(mc.player, below);
      }
   }

   private boolean canCrit() {
      return !mc.player.isInFluid()
         && !mc.player.isClimbing()
         && !mc.player.hasVehicle()
         && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
         && !mc.player.hasStatusEffect(StatusEffects.LEVITATION)
         && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, 0.6, 0.0));
   }

   private static boolean physicallyHeld(KeyBinding binding) {
      return !binding.isUnbound() && CombatUtil.isPressed(InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey()).getCode());
   }

   private static boolean isWeapon(ItemStack stack) {
      return stack.isIn(ItemTags.SWORDS) || stack.getItem() instanceof AxeItem || stack.isOf(Items.MACE);
   }
}
