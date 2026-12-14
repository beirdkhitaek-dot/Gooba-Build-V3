package ru.avdeeeeeva.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.component.DataComponentTypes;
import ru.avdeeeeeva.manager.event_impl.DoAttackEvent;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "Trigger Bot",
   desc = "Attacks valid targets under your crosshair",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class TriggerBot extends Module {
   public final BooleanSetting onLeftClick = new BooleanSetting(this, "On Left Click", false);
   public final SliderSetting minDelay = new SliderSetting(this, "Min Hit Delay", 9.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting maxDelay = new SliderSetting(this, "Max Hit Delay", 11.0F, 0.0F, 20.0F, 1.0F);
   public final BooleanSetting checkShield = new BooleanSetting(this, "Check Shield", false);
   public final BooleanSetting whileAscending = new BooleanSetting(this, "While Ascending", false);
   public final BooleanSetting samePlayer = new BooleanSetting(this, "Same Player", false);
   public final BooleanSetting onlyCrit = new BooleanSetting(this, "Only Crit", false);
   public final BooleanSetting allEntities = new BooleanSetting(this, "All Entities", false);
   public final BooleanSetting onlyItem = new BooleanSetting(this, "Only Item", false);
   public final StringSetting item = new StringSetting(this, "Item", "diamond_sword").setVisible(this.onlyItem::getValue);
   private int cooldown;
   private int sTapWait = -1;

   private static boolean foodOrShield(ItemStack stack) {
      return stack.getItem().getComponents().contains(DataComponentTypes.FOOD) || stack.getItem() instanceof ShieldItem;
   }

   private boolean behindShield(PlayerEntity target) {
      Vec3d towardUs = mc.player.getEntityPos().subtract(target.getEntityPos()).normalize();
      double yaw = Math.toRadians(target.getYaw());
      double pitch = Math.toRadians(target.getPitch());
      Vec3d facing = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).normalize();
      return facing.dotProduct(towardUs) < 0.0;
   }

   private int sampleDelay() {
      int min = Math.round(Math.min(this.minDelay.getValue(), this.maxDelay.getValue()));
      int max = Math.round(Math.max(this.minDelay.getValue(), this.maxDelay.getValue()));
      return ThreadLocalRandom.current().nextInt(min, max + 1);
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (this.cooldown > 0) {
         this.cooldown--;
      } else if (mc.currentScreen == null
         && mc.player != null
         && mc.interactionManager != null
         && (!this.onlyItem.getValue() || CombatUtil.holdingItem(this.item.getValue()))
         && (!this.onLeftClick.getValue() || CombatUtil.mouseDown(0))
         && (!foodOrShield(mc.player.getMainHandStack()) && !foodOrShield(mc.player.getOffHandStack()) || !CombatUtil.mouseDown(1))) {
         if (!this.whileAscending.getValue()) {
            if (!mc.player.isOnGround()
               && mc.player.getVelocity().y > 0.0
               && !mc.player.isInFluid()
               && mc.player.getBlockStateAtPos().getBlock() != Blocks.COBWEB) {
               return;
            }

            if (!mc.player.isOnGround() && mc.player.fallDistance <= 0.0) {
               return;
            }
         }

         if (mc.crosshairTarget instanceof EntityHitResult hit) {
            Entity var5 = hit.getEntity();
            if ((mc.player.getAttacking() == null || !this.samePlayer.getValue() || var5 == mc.player.getAttacking())
               && (var5 instanceof PlayerEntity || var5 instanceof ZombieEntity || this.allEntities.getValue())
               && !(var5 instanceof PlayerEntity playerx && CombatUtil.isFriend(playerx))
               && !(var5 instanceof PlayerEntity player && this.checkShield.getValue() && player.isBlocking() && !this.behindShield(player))
               && (!this.onlyCrit.getValue() || !(mc.player.fallDistance <= 0.0))) {
               STap sTap = Instance.get(STap.class);
               if (sTap != null && sTap.isEnabled()) {
                  if (this.sTapWait < 0) {
                     sTap.tap();
                     this.sTapWait = sTap.leadTicks();
                  }

                  if (this.sTapWait > 0) {
                     this.sTapWait--;
                     return;
                  }
               }

               this.sTapWait = -1;
               mc.interactionManager.attackEntity(mc.player, var5);
               mc.player.swingHand(Hand.MAIN_HAND);
               this.cooldown = this.sampleDelay();
            }
         }
      }
   }

   @EventHandler
   public void onManualAttack(DoAttackEvent event) {
      if (!CombatUtil.mouseDown(0)) {
         event.cancel();
      }
   }
}
