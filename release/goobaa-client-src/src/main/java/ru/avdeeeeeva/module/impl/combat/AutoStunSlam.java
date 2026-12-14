package ru.avdeeeeeva.module.impl.combat;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.EntityHitResult;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.WeaponSwapUtil;

@ModuleInfo(
   name = "Auto Stun Slam",
   desc = "Falling onto a shielding player: axe breaks the shield and the mace smashes them in the same tick",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class AutoStunSlam extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Automatic", "Manual");
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", -1, true).setVisible(() -> this.mode.is("Manual"));
   public final SliderSetting minFall = new SliderSetting(this, "Min Fall Distance", 2.0F, 1.5F, 20.0F, 0.5F);
   public final BooleanSetting slamUnshielded = new BooleanSetting(this, "Slam Unshielded", true);
   public final BooleanSetting needCrosshair = new BooleanSetting(this, "Need Crosshair", true);
   public final BooleanSetting switchBack = new BooleanSetting(this, "Switch Back", true);
   public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore Friends", true);
   public final SliderSetting slamDelay = new SliderSetting(this, "Slam Delay", 1.0F, 0.0F, 5.0F, 1.0F);
   private boolean armed = true;
   private PlayerEntity pending;
   private int pendingTicks;
   private int previousSlot = -1;

   @Override
   protected void onEnable() {
      this.armed = true;
      this.pending = null;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.armed = true;
      this.pending = null;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.currentScreen == null) {
         if (this.pending != null) {
            this.tickPending();
         } else if (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing()) {
            this.armed = true;
         } else if (this.armed
            && !mc.player.isGliding()
            && !(mc.player.getVelocity().y >= 0.0)
            && !(mc.player.fallDistance < this.minFall.getValue().floatValue())
            && (!this.mode.is("Manual") || CombatUtil.isPressed(this.activateKey.get()))) {
            PlayerEntity target = this.findTarget();
            if (target != null) {
               int mace = hotbar(stack -> stack.isOf(Items.MACE));
               if (mace != -1) {
                  boolean hasShield = target.getMainHandStack().isOf(Items.SHIELD) || target.getOffHandStack().isOf(Items.SHIELD);
                  boolean shielded = (target.isBlocking() || hasShield) && !this.behindShield(target);
                  int axe = shielded ? hotbar(stack -> stack.getItem() instanceof AxeItem) : -1;
                  if ((!shielded || axe != -1) && (shielded || this.slamUnshielded.getValue())) {
                     this.previousSlot = mc.player.getInventory().getSelectedSlot();
                     this.armed = false;
                     int delay = Math.round(this.slamDelay.getValue());
                     if (shielded) {
                        WeaponSwapUtil.select(axe);
                        mc.interactionManager.attackEntity(mc.player, target);
                        mc.player.swingHand(Hand.MAIN_HAND);
                        WeaponSwapUtil.select(mace);
                        if (delay > 0 && !this.landingSoon(target)) {
                           this.pending = target;
                           this.pendingTicks = delay;
                           return;
                        }
                     }

                     this.slam(target, mace);
                  }
               }
            }
         }
      }
   }

   private void tickPending() {
      PlayerEntity target = this.pending;
      int mace = hotbar(stack -> stack.isOf(Items.MACE));
      boolean gone = target.isDead() || target.isRemoved() || mace == -1 || mc.player.isOnGround();
      if (gone) {
         this.pending = null;
         this.restoreSlot();
      } else if (--this.pendingTicks <= 0 || this.landingSoon(target)) {
         this.pending = null;
         double reach = mc.player.getEntityInteractionRange() + 1.0;
         Vec3d eye = mc.player.getEyePos();
         if (eye.distanceTo(closestPoint(target.getBoundingBox(), eye)) <= reach) {
            this.slam(target, mace);
         } else {
            this.restoreSlot();
         }
      }
   }

   private void slam(PlayerEntity target, int mace) {
      WeaponSwapUtil.select(mace);
      mc.interactionManager.attackEntity(mc.player, target);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.restoreSlot();
   }

   private void restoreSlot() {
      if (this.switchBack.getValue() && this.previousSlot != -1) {
         WeaponSwapUtil.select(this.previousSlot);
      }

      this.previousSlot = -1;
   }

   private boolean landingSoon(PlayerEntity target) {
      double nextY = mc.player.getY() + mc.player.getVelocity().y * 1.5;
      return nextY <= target.getY() + 0.1
         ? true
         : !mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, mc.player.getVelocity().y * 1.5, 0.0));
   }

   private PlayerEntity findTarget() {
      if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity looked && this.valid(looked)) {
         return looked;
      } else {
         PlayerEntity best = null;
         double bestAngle = this.needCrosshair.getValue() ? Double.MAX_VALUE : 35.0;

         for (PlayerEntity player : mc.world.getPlayers()) {
            if (this.valid(player)) {
               if (this.needCrosshair.getValue()) {
                  if (this.lookHits(player)) {
                     return player;
                  }
               } else {
                  double angle = this.angleTo(player);
                  if (angle < bestAngle) {
                     bestAngle = angle;
                     best = player;
                  }
               }
            }
         }

         return best;
      }
   }

   private boolean valid(PlayerEntity player) {
      if (player == mc.player || player.isDead() || player.isRemoved() || player.isSpectator()) {
         return false;
      } else if (this.ignoreFriends.getValue() && CombatUtil.isFriend(player)) {
         return false;
      } else {
         double reach = mc.player.getEntityInteractionRange();
         Vec3d eye = mc.player.getEyePos();
         double now = eye.distanceTo(closestPoint(player.getBoundingBox(), eye));
         if (now <= reach) {
            return true;
         } else {
            Vec3d nextEye = eye.add(mc.player.getVelocity());
            Box nextBox = player.getBoundingBox().offset(player.getVelocity());
            double next = nextEye.distanceTo(closestPoint(nextBox, nextEye));
            boolean landingNext = mc.player.getY() + mc.player.getVelocity().y <= player.getY() + 0.1;
            boolean lastChance = next > reach || landingNext;
            return lastChance && now <= reach + 1.0;
         }
      }
   }

   private static Vec3d closestPoint(Box box, Vec3d eye) {
      return new Vec3d(
         MathHelper.clamp(eye.x, box.minX, box.maxX),
         MathHelper.clamp(eye.y, box.minY, box.maxY),
         MathHelper.clamp(eye.z, box.minZ, box.maxZ)
      );
   }

   private boolean lookHits(PlayerEntity player) {
      Vec3d eye = mc.player.getEyePos();
      Vec3d end = eye.add(mc.player.getRotationVec(1.0F).multiply(mc.player.getEntityInteractionRange() + 1.0));
      Box box = player.getBoundingBox().expand(0.4);
      return box.contains(eye) || box.raycast(eye, end).isPresent();
   }

   private double angleTo(Entity entity) {
      Vec3d to = entity.getBoundingBox().getCenter().subtract(mc.player.getEyePos()).normalize();
      return Math.toDegrees(Math.acos(MathHelper.clamp(to.dotProduct(mc.player.getRotationVec(1.0F)), -1.0, 1.0)));
   }

   private boolean behindShield(PlayerEntity target) {
      Vec3d towardUs = mc.player.getEntityPos().subtract(target.getEntityPos()).normalize();
      double yaw = Math.toRadians(target.getYaw());
      Vec3d facing = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw));
      return facing.dotProduct(new Vec3d(towardUs.x, 0.0, towardUs.z)) < 0.0;
   }

   private static int hotbar(Predicate<ItemStack> filter) {
      for (int slot = 0; slot < 9; slot++) {
         if (filter.test(mc.player.getInventory().getStack(slot))) {
            return slot;
         }
      }

      return -1;
   }
}
