package ru.avdeeeeeva.module.impl.combat;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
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
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.WeaponSwapUtil;

@ModuleInfo(
   name = "Auto Mace",
   desc = "Hits with the mace on the last tick before you land, for the most fall damage",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class AutoMace extends Module {
   public final SliderSetting minFall = new SliderSetting(this, "Min Fall Distance", 2.0F, 1.5F, 20.0F, 0.5F);
   public final BooleanSetting autoSwap = new BooleanSetting(this, "Auto Swap", true);
   public final BooleanSetting switchBack = new BooleanSetting(this, "Switch Back", true).setVisible(this.autoSwap::getValue);
   public final BooleanSetting needCrosshair = new BooleanSetting(this, "Need Crosshair", true);
   public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore Friends", true);
   private boolean armed = true;

   @Override
   protected void onEnable() {
      this.armed = true;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.armed = true;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.currentScreen == null) {
         if (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing()) {
            this.armed = true;
         } else if (this.armed
            && !mc.player.isGliding()
            && !(mc.player.getVelocity().y >= 0.0)
            && !(mc.player.fallDistance < this.minFall.getValue().floatValue())) {
            int mace = mc.player.getMainHandStack().isOf(Items.MACE) ? mc.player.getInventory().getSelectedSlot() : -1;
            if (mace == -1 && this.autoSwap.getValue()) {
               mace = hotbar(stack -> stack.isOf(Items.MACE));
            }

            if (mace != -1) {
               PlayerEntity target = this.findTarget();
               if (target != null) {
                  int previous = mc.player.getInventory().getSelectedSlot();
                  WeaponSwapUtil.select(mace);
                  mc.interactionManager.attackEntity(mc.player, target);
                  mc.player.swingHand(Hand.MAIN_HAND);
                  if (this.autoSwap.getValue() && this.switchBack.getValue() && previous != mace) {
                     WeaponSwapUtil.select(previous);
                  }

                  this.armed = false;
               }
            }
         }
      }
   }

   private PlayerEntity findTarget() {
      if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity looked && this.hitNow(looked)) {
         return looked;
      } else {
         PlayerEntity best = null;
         double bestAngle = 35.0;

         for (PlayerEntity player : mc.world.getPlayers()) {
            if (this.hitNow(player)) {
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

   private boolean hitNow(PlayerEntity player) {
      if (player == mc.player || player.isDead() || player.isRemoved() || player.isSpectator()) {
         return false;
      } else if (this.ignoreFriends.getValue() && CombatUtil.isFriend(player)) {
         return false;
      } else {
         double reach = mc.player.getEntityInteractionRange();
         Vec3d eye = mc.player.getEyePos();
         double now = eye.distanceTo(closestPoint(player.getBoundingBox(), eye));
         if (now > reach + 1.0) {
            return false;
         } else {
            Vec3d velocity = mc.player.getVelocity();
            Vec3d nextEye = eye.add(velocity);
            Box nextBox = player.getBoundingBox().offset(player.getVelocity());
            double next = nextEye.distanceTo(closestPoint(nextBox, nextEye));
            boolean outOfReachNext = next > reach;
            boolean onThemNext = mc.player.getY() + velocity.y <= player.getBoundingBox().maxY;
            boolean groundNext = !mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0, velocity.y, 0.0));
            boolean lastChance = outOfReachNext || onThemNext || groundNext;
            return lastChance && (now <= reach || outOfReachNext || groundNext);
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

   private static int hotbar(Predicate<ItemStack> filter) {
      for (int slot = 0; slot < 9; slot++) {
         if (filter.test(mc.player.getInventory().getStack(slot))) {
            return slot;
         }
      }

      return -1;
   }
}
