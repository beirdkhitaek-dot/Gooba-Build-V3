package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import ru.avdeeeeeva.manager.event_impl.DoItemUseEvent;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "Auto Crystal",
   desc = "Places and breaks crystals while the activation key is held",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class AutoCrystal extends Module {
   public final BooleanSetting stopOnKill = new BooleanSetting(this, "Stop On Kill", false);
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", 1, true);
   public final SliderSetting placeDelay = new SliderSetting(this, "Place Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting breakDelay = new SliderSetting(this, "Break Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   private int placeCooldown;
   private int breakCooldown;

   public boolean shouldRemoveBounce() {
      return false;
   }

   private void resetCooldowns() {
      this.placeCooldown = 0;
      this.breakCooldown = 0;
   }

   @Override
   protected void onEnable() {
      this.resetCooldowns();
   }

   private boolean nearbyPlayerDied() {
      return mc.world
         .getPlayers()
         .stream()
         .filter(player -> player != mc.player)
         .filter(player -> player.squaredDistanceTo(mc.player) <= 36.0)
         .anyMatch(player -> player.isDead());
   }

   private boolean crystalBase(BlockPos position) {
      Block block = mc.world.getBlockState(position).getBlock();
      return block == Blocks.OBSIDIAN || block == Blocks.BEDROCK;
   }

   private boolean placeable(BlockPos base) {
      BlockPos position = base.up();
      if (!mc.world.isAir(position)) {
         return false;
      } else {
         double x = position.getX();
         double y = position.getY();
         double z = position.getZ();
         return mc.world.getOtherEntities(null, new Box(x, y, z, x + 1.0, y + 2.0, z + 1.0)).isEmpty();
      }
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      this.run();
   }

   public void run() {
      if (mc.currentScreen == null
         && mc.player != null
         && mc.world != null
         && mc.interactionManager != null
         && (!this.stopOnKill.getValue() || !this.nearbyPlayerDied())) {
         if (this.placeCooldown > 0) {
            this.placeCooldown--;
         }

         if (this.breakCooldown > 0) {
            this.breakCooldown--;
         }

         if (!mc.player.isUsingItem()) {
            int key = this.activateKey.get();
            if (key != -1 && !CombatUtil.isPressed(key)) {
               this.resetCooldowns();
            } else if (mc.player.getMainHandStack().getItem() == Items.END_CRYSTAL) {
               if (mc.crosshairTarget instanceof BlockHitResult hit) {
                  this.placeCrystal(hit);
               } else if (mc.crosshairTarget instanceof EntityHitResult hit) {
                  this.breakCrystal(hit);
               }
            }
         }
      }
   }

   private void placeCrystal(BlockHitResult hit) {
      if (hit.getType() == Type.BLOCK && this.placeCooldown <= 0) {
         BlockPos base = hit.getBlockPos();
         if (this.crystalBase(base) && this.placeable(base)) {
            if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
               mc.player.swingHand(Hand.MAIN_HAND);
            }

            this.placeCooldown = Math.round(this.placeDelay.getValue());
         }
      }
   }

   private void breakCrystal(EntityHitResult hit) {
      if (this.breakCooldown <= 0) {
         Entity target = hit.getEntity();
         if (target instanceof EndCrystalEntity || target instanceof SlimeEntity) {
            mc.interactionManager.attackEntity(mc.player, target);
            mc.player.swingHand(Hand.MAIN_HAND);
            this.breakCooldown = Math.round(this.breakDelay.getValue());
         }
      }
   }

   @EventHandler
   public void onItemUse(DoItemUseEvent event) {
      if (mc.player != null
         && mc.world != null
         && mc.player.getMainHandStack().getItem() == Items.END_CRYSTAL
         && mc.crosshairTarget instanceof BlockHitResult hit
         && hit.getType() == Type.BLOCK
         && this.crystalBase(hit.getBlockPos())) {
         event.cancel();
      }
   }
}
