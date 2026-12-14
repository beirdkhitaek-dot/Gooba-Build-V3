package ru.avdeeeeeva.module.impl.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.registry.tag.ItemTags;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.HumanRotation;
import ru.avdeeeeeva.utils.player.KeyPress;

@ModuleInfo(
   name = "Anti Mace",
   desc = "Raises your shield toward a player about to mace you, and wind charges them if it's broken",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class AntiMace extends Module {
   public final SliderSetting range = new SliderSetting(this, "Range", 5.0F, 2.0F, 12.0F, 0.5F);
   public final SliderSetting minHeight = new SliderSetting(this, "Min Height", 2.0F, 1.0F, 10.0F, 0.5F);
   public final SliderSetting leadTicks = new SliderSetting(this, "Shield Lead", 10.0F, 5.0F, 25.0F, 1.0F);
   public final SliderSetting turnSpeed = new SliderSetting(this, "Turn Speed", 12.0F, 1.0F, 20.0F, 0.5F);
   public final BooleanSetting alert = new BooleanSetting(this, "Alert", true);
   public final BooleanSetting ignoreFriends = new BooleanSetting(this, "Ignore Friends", true);
   private final HumanRotation rotation = new HumanRotation();
   private final Map<UUID, Vec3d> lastPositions = new HashMap<>();
   private final Map<UUID, Double> fallSpeeds = new HashMap<>();
   private PlayerEntity threat;
   private boolean defending;
   private boolean holdingUse;
   private int previousSlot = -1;
   private int calmTicks;
   private int defendTicks;
   private boolean windMode;
   private int windStage;
   private int windCooldown;

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.stopDefending();
      this.reset();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.stopDefending();
      this.reset();
   }

   private void reset() {
      this.lastPositions.clear();
      this.fallSpeeds.clear();
      this.threat = null;
      this.defending = false;
      this.previousSlot = -1;
      this.calmTicks = 0;
      this.defendTicks = 0;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         this.trackFalls();
         PlayerEntity incoming = mc.currentScreen == null ? this.findThreat() : null;
         if (!this.defending) {
            if (incoming != null && this.startDefending()) {
               this.threat = incoming;
               if (this.alert.getValue()) {
                  NotificationManager.send(incoming.getName().getString() + " is macing you!", NotificationManager.Type.INFO, 1500L);
               }
            }
         } else {
            this.defendTicks++;
            if (incoming != null) {
               this.threat = incoming;
               this.calmTicks = 0;
            } else {
               this.calmTicks++;
            }

            if (this.calmTicks <= 4 && this.defendTicks <= 80 && this.threat != null && !this.threat.isRemoved() && !this.threat.isDead()) {
               if (!this.windMode && this.shieldDisabled()) {
                  this.windMode = true;
                  this.releaseUse();
               }

               if (this.windMode) {
                  this.windCharge();
               } else {
                  if (this.shieldReady()) {
                     mc.options.useKey.setPressed(true);
                     this.holdingUse = true;
                  }

                  Vec3d delta = this.threat.getEntityPos().subtract(mc.player.getEntityPos());
                  float yaw = (float)Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
                  this.rotation.target(yaw, -25.0F, this.turnSpeed.getValue().floatValue());
               }
            } else {
               this.stopDefending();
            }
         }
      }
   }

   private void windCharge() {
      if (this.windCooldown > 0) {
         this.windCooldown--;
      }

      double fall = -this.fallSpeeds.getOrDefault(this.threat.getUuid(), 0.0);
      Vec3d aim = this.threat.getBoundingBox().getCenter().add(0.0, -Math.max(0.0, fall) * 3.0, 0.0);
      Vec3d delta = aim.subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));
      this.rotation.target(yaw, pitch, this.turnSpeed.getValue().floatValue());
      int wind = this.hotbar(stack -> stack.isOf(Items.WIND_CHARGE));
      if (wind != -1 && !this.threat.isOnGround()) {
         if (this.windStage == 1) {
            KeyPress.press(mc.options.useKey);
            this.windStage = 0;
            this.windCooldown = 10;
         } else if (this.windCooldown == 0
            && this.rotation.error() < 6.0
            && !mc.player.getItemCooldownManager().isCoolingDown(mc.player.getInventory().getStack(wind))) {
            if (mc.player.getInventory().getSelectedSlot() != wind) {
               KeyPress.hotbar(wind);
            }

            this.windStage = 1;
         }
      }
   }

   private boolean shieldDisabled() {
      ItemStack shield = mc.player.getOffHandStack().isOf(Items.SHIELD) ? mc.player.getOffHandStack() : null;
      if (shield == null) {
         int slot = this.hotbar(stack -> stack.isOf(Items.SHIELD));
         shield = slot == -1 ? null : mc.player.getInventory().getStack(slot);
      }

      return shield != null && mc.player.getItemCooldownManager().isCoolingDown(shield);
   }

   private void releaseUse() {
      if (this.holdingUse) {
         this.holdingUse = false;
         KeyBinding.updatePressedStates();
      }
   }

   private void trackFalls() {
      Map<UUID, Vec3d> seen = new HashMap<>();

      for (PlayerEntity player : mc.world.getPlayers()) {
         Vec3d pos = player.getEntityPos();
         Vec3d last = this.lastPositions.get(player.getUuid());
         if (last != null) {
            double dy = pos.y - last.y;
            double previous = this.fallSpeeds.getOrDefault(player.getUuid(), 0.0);
            this.fallSpeeds.put(player.getUuid(), Math.abs(dy) > 10.0 ? 0.0 : previous * 0.4 + dy * 0.6);
         }

         seen.put(player.getUuid(), pos);
      }

      this.lastPositions.clear();
      this.lastPositions.putAll(seen);
      this.fallSpeeds.keySet().retainAll(seen.keySet());
   }

   private PlayerEntity findThreat() {
      PlayerEntity best = null;
      double soonest = this.leadTicks.getValue().floatValue();
      double headY = mc.player.getY() + mc.player.getHeight();

      for (PlayerEntity player : mc.world.getPlayers()) {
         if (player != mc.player
            && !player.isDead()
            && !player.isRemoved()
            && !player.isSpectator()
            && !player.isOnGround()
            && (!this.ignoreFriends.getValue() || !CombatUtil.isFriend(player))
            && player.getMainHandStack().isOf(Items.MACE)) {
            double above = player.getY() - headY;
            if (!(above < this.minHeight.getValue().floatValue() - 2.0)
               && !(player.getY() - mc.player.getY() < this.minHeight.getValue().floatValue())) {
               double dx = player.getX() - mc.player.getX();
               double dz = player.getZ() - mc.player.getZ();
               if (!(dx * dx + dz * dz > this.range.getValue() * this.range.getValue())) {
                  double fall = -this.fallSpeeds.getOrDefault(player.getUuid(), 0.0);
                  if (!(fall < 0.3)) {
                     double ticks = Math.max(0.0, above) / fall;
                     if (ticks <= soonest) {
                        soonest = ticks;
                        best = player;
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private boolean startDefending() {
      boolean offhand = mc.player.getOffHandStack().isOf(Items.SHIELD);
      int slot = -1;
      this.windMode = false;
      this.windStage = 0;
      this.windCooldown = 0;
      if (this.shieldDisabled() || !offhand && this.hotbar(stack -> stack.isOf(Items.SHIELD)) == -1) {
         if (this.hotbar(stack -> stack.isOf(Items.WIND_CHARGE)) == -1) {
            return false;
         }

         this.windMode = true;
      } else if (offhand) {
         if (usableInMainHand(mc.player.getMainHandStack())) {
            slot = this.hotbar(
               stack -> stack.isEmpty()
                  || stack.isIn(ItemTags.SWORDS)
                  || stack.isIn(ItemTags.AXES)
                  || stack.isOf(Items.MACE)
            );
         }
      } else {
         slot = this.hotbar(stack -> stack.isOf(Items.SHIELD));
      }

      this.previousSlot = mc.player.getInventory().getSelectedSlot();
      if (slot != -1 && slot != this.previousSlot) {
         KeyPress.hotbar(slot);
      }

      this.defending = true;
      this.calmTicks = 0;
      this.defendTicks = 0;
      return true;
   }

   private static boolean usableInMainHand(ItemStack stack) {
      return !stack.isEmpty()
         && !stack.isIn(ItemTags.SWORDS)
         && !stack.isIn(ItemTags.AXES)
         && !stack.isOf(Items.MACE)
         && !stack.isOf(Items.SHIELD)
         && !(stack.getItem() instanceof BlockItem);
   }

   private boolean shieldReady() {
      return mc.player.getMainHandStack().isOf(Items.SHIELD)
         ? true
         : mc.player.getOffHandStack().isOf(Items.SHIELD) && !usableInMainHand(mc.player.getMainHandStack());
   }

   private void stopDefending() {
      this.releaseUse();
      this.windMode = false;
      this.windStage = 0;
      if (this.defending && mc.player != null && this.previousSlot != -1 && mc.player.getInventory().getSelectedSlot() != this.previousSlot) {
         KeyPress.hotbar(this.previousSlot);
      }

      this.rotation.stop();
      this.defending = false;
      this.threat = null;
      this.previousSlot = -1;
   }

   private int hotbar(Predicate<ItemStack> filter) {
      for (int slot = 0; slot < 9; slot++) {
         if (filter.test(mc.player.getInventory().getStack(slot))) {
            return slot;
         }
      }

      return -1;
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (this.defending) {
         this.rotation.update();
      }
   }
}
