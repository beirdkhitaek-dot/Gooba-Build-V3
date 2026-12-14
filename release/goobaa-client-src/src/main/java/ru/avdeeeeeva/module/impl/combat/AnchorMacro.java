package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.util.hit.HitResult.Type;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.MouseSimulation;

@ModuleInfo(
   name = "Anchor Macro",
   desc = "Charges and detonates respawn anchors",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class AnchorMacro extends Module {
   private final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 500.0F, 5.0F);
   private final SliderSetting chargeDelay = new SliderSetting(this, "Charge Delay", 0.0F, 0.0F, 500.0F, 5.0F);
   private final SliderSetting totemSlot = new SliderSetting(this, "Totem Slot", 1.0F, 1.0F, 9.0F, 1.0F);
   private final BooleanSetting autoExplode = new BooleanSetting(this, "Auto Explode", false);
   private final SliderSetting explosionDelay = new SliderSetting(this, "Explosion Delay", 0.0F, 0.0F, 500.0F, 5.0F).setVisible(this.autoExplode::getValue);
   private final BooleanSetting spam = new BooleanSetting(this, "Spam", true);
   private long lastChargeAt;
   private long explodeReadyAt;
   private long selectedAt;
   private int selectedByMacro = -1;
   private boolean activationLatched;
   private boolean cycleActive;

   @EventHandler
   public void onPreTick(EventPreTick event) {
      if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) {
         this.reset();
      } else if (!DoubleAnchor.shouldTakeControl() && !SafeAnchor.shouldTakeControl()) {
         boolean held = this.isRightMouseHeld();
         if (!held) {
            this.explodeReadyAt = 0L;
            this.activationLatched = false;
            this.cycleActive = false;
            this.selectedByMacro = -1;
            this.selectedAt = 0L;
         } else if (!this.activationLatched || this.spam.getValue() || this.cycleActive) {
            boolean holdingAnchor = mc.player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR);
            if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !hit.isInsideBlock()) {
               BlockState state = mc.world.getBlockState(hit.getBlockPos());
               long now = System.currentTimeMillis();
               if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
                  this.activationLatched = true;
                  this.cycleActive = true;
                  this.suppressUse();
                  if ((Integer)state.get(RespawnAnchorBlock.CHARGES) == 0) {
                     this.explodeReadyAt = 0L;
                     if (now - this.lastChargeAt >= Math.round(this.chargeDelay.getValue()) && this.ensureItem(Items.GLOWSTONE, now)) {
                        this.interact(hit);
                        this.lastChargeAt = now;
                     }
                  } else if (this.ensureSlot(Math.round(this.totemSlot.getValue()) - 1, now)) {
                     if (!this.autoExplode.getValue()) {
                        this.cycleActive = false;
                     } else if (!mc.player.getMainHandStack().isOf(Items.GLOWSTONE)
                        && !mc.player.getOffHandStack().isOf(Items.GLOWSTONE)) {
                        if (this.explodeReadyAt == 0L) {
                           this.explodeReadyAt = now;
                        }

                        if (now - this.explodeReadyAt >= Math.round(this.explosionDelay.getValue())) {
                           this.interact(hit);
                           this.cycleActive = false;
                           this.explodeReadyAt = 0L;
                        }
                     }
                  }
               } else if (holdingAnchor && !this.activationLatched) {
                  this.suppressUse();
                  ItemPlacementContext context = new ItemPlacementContext(mc.player, Hand.MAIN_HAND, mc.player.getMainHandStack(), hit);
                  if (context.canPlace()
                     && !mc.world.getBlockState(context.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)
                     && this.switchSettled(now)) {
                     this.activationLatched = true;
                     this.cycleActive = true;
                     this.interact(hit);
                  }
               }
            } else if (holdingAnchor) {
               this.suppressUse();
            }
         }
      }
   }

   private void suppressUse() {
      MouseSimulation.suppressUseFor(75L);
      mc.options.useKey.setPressed(false);
   }

   private void interact(BlockHitResult hit) {
      MouseSimulation.mouseClick(1);
      ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      if (result.isAccepted()) {
         mc.player.swingHand(Hand.MAIN_HAND);
      }
   }

   private boolean ensureItem(Item item, long now) {
      if (mc.player.getMainHandStack().isOf(item)) {
         return this.switchSettled(now);
      } else {
         int slot = this.findHotbarSlot(item);
         if (slot == -1) {
            return false;
         } else {
            this.selectSlot(slot, now);
            return this.delay.getValue() <= 0.0F;
         }
      }
   }

   private boolean ensureSlot(int slot, long now) {
      if (slot >= 0 && slot <= 8) {
         if (mc.player.getInventory().getSelectedSlot() == slot) {
            return this.switchSettled(now);
         } else {
            this.selectSlot(slot, now);
            return this.delay.getValue() <= 0.0F;
         }
      } else {
         return false;
      }
   }

   private boolean switchSettled(long now) {
      int selected = mc.player.getInventory().getSelectedSlot();
      return selected != this.selectedByMacro || now - this.selectedAt >= Math.round(this.delay.getValue());
   }

   private void selectSlot(int slot, long now) {
      if (slot >= 0 && slot <= 8 && mc.player.getInventory().getSelectedSlot() != slot) {
         mc.player.getInventory().setSelectedSlot(slot);
         mc.interactionManager.syncSelectedSlot();
         this.selectedByMacro = slot;
         this.selectedAt = now;
      }
   }

   private int findHotbarSlot(Item item) {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.isOf(item)) {
            return slot;
         }
      }

      return -1;
   }

   private boolean isRightMouseHeld() {
      return GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 1) == 1;
   }

   private void reset() {
      this.lastChargeAt = 0L;
      this.explodeReadyAt = 0L;
      this.selectedAt = 0L;
      this.selectedByMacro = -1;
      this.activationLatched = false;
      this.cycleActive = false;
   }

   @Override
   protected void onEnable() {
      this.reset();
      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.reset();
      super.onDisable();
   }
}
