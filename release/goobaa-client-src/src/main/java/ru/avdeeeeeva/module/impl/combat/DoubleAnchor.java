package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.util.hit.BlockHitResult;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "Double Anchor",
   desc = "Places, charges and explodes two anchors at the selected block",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class DoubleAnchor extends Module {
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final SliderSetting totemSlot = new SliderSetting(this, "Totem Slot", 1.0F, 1.0F, 9.0F, 1.0F);
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", 71, true);
   private int delayTicks;
   private int stage;
   private boolean active;

   public static boolean isBusy() {
      DoubleAnchor module = Instance.get(DoubleAnchor.class);
      return module != null && module.isEnabled() && module.active;
   }

   public static boolean shouldTakeControl() {
      DoubleAnchor module = Instance.get(DoubleAnchor.class);
      if (module != null && module.isEnabled() && mc.player != null && mc.world != null && mc.currentScreen == null) {
         return module.active
            ? true
            : CombatUtil.isPressed(module.activateKey.get())
               && mc.crosshairTarget instanceof BlockHitResult hit
               && !mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.AIR)
               && module.hasMaterials();
      } else {
         return false;
      }
   }

   @Override
   protected void onDisable() {
      this.active = false;
      this.stage = 0;
      this.delayTicks = 0;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.currentScreen == null && mc.player != null && mc.world != null && mc.interactionManager != null && this.hasMaterials()) {
         if (!this.active) {
            if (this.activateKey.get() == -1 || !CombatUtil.isPressed(this.activateKey.get())) {
               this.delayTicks = 0;
               return;
            }

            this.active = true;
         }

         if (!(mc.crosshairTarget instanceof BlockHitResult hit && !mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.AIR))) {
            this.active = false;
            this.delayTicks = 0;
         } else if (this.delayTicks < Math.round(this.switchDelay.getValue())) {
            this.delayTicks++;
         } else {
            switch (this.stage) {
               case 0:
               case 4:
                  CombatUtil.selectItem(Items.RESPAWN_ANCHOR);
                  break;
               case 1:
               case 3:
               case 7:
               case 9:
                  this.interact(hit);
                  break;
               case 2:
               case 6:
                  CombatUtil.selectItem(Items.GLOWSTONE);
                  break;
               case 5:
                  this.interact(hit);
                  this.interact(hit);
                  break;
               case 8:
                  CombatUtil.selectSlot(Math.round(this.totemSlot.getValue()) - 1);
                  break;
               case 10:
                  this.active = false;
                  this.stage = 0;
                  this.delayTicks = 0;
                  return;
            }

            this.stage++;
         }
      }
   }

   private boolean hasMaterials() {
      boolean anchor = false;
      boolean glowstone = false;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         anchor |= stack.isOf(Items.RESPAWN_ANCHOR);
         glowstone |= stack.isOf(Items.GLOWSTONE);
      }

      return anchor && glowstone;
   }

   private void interact(BlockHitResult hit) {
      ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      if (result.isAccepted()) {
         mc.player.swingHand(Hand.MAIN_HAND);
      }
   }
}
