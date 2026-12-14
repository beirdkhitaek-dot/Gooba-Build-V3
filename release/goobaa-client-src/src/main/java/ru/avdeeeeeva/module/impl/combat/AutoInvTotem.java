package ru.avdeeeeeva.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Auto Inv Totem",
   desc = "Moves totems to your offhand and hotbar while the inventory is open",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class AutoInvTotem extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Always", "On Pop");
   public final SliderSetting delay = new SliderSetting(this, "Delay", 0.0F, 0.0F, 20.0F, 1.0F);
   public final BooleanSetting hotbar = new BooleanSetting(this, "Hotbar", true);
   public final SliderSetting totemSlot = new SliderSetting(this, "Totem Slot", 1.0F, 1.0F, 9.0F, 1.0F);
   public final BooleanSetting autoSwitch = new BooleanSetting(this, "Auto Switch", false);
   public final BooleanSetting forceTotem = new BooleanSetting(this, "Force Totem", false);
   public final BooleanSetting autoOpen = new BooleanSetting(this, "Auto Open", false);
   public final SliderSetting stayOpenFor = new SliderSetting(this, "Stay Open For", 0.0F, 0.0F, 20.0F, 1.0F);
   private int delayTicks = -1;
   private int closeTicks = -1;
   private boolean popPending;
   private boolean openedByUs;

   public static AutoInvTotem getInstance() {
      return Instance.get(AutoInvTotem.class);
   }

   public static boolean isEquipping() {
      return false;
   }

   public void prepareMovement() {
   }

   @Override
   protected void onEnable() {
      this.delayTicks = this.closeTicks = -1;
      this.popPending = false;
      this.openedByUs = false;
   }

   @Override
   protected void onDisable() {
      this.popPending = false;
      this.openedByUs = false;
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend()
         && event.getPacket() instanceof EntityStatusS2CPacket packet
         && packet.getStatus() == 35
         && mc.player != null
         && mc.world != null
         && packet.getEntity(mc.world) == mc.player
         && this.mode.is("On Pop")) {
         this.popPending = true;
         this.delayTicks = Math.round(this.delay.getValue());
      }
   }

   private int slotIndex() {
      return Math.round(this.totemSlot.getValue()) - 1;
   }

   public boolean needsInventory() {
      if (mc.player != null && !(mc.currentScreen instanceof InventoryScreen)) {
         boolean offhandFilled = mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
         boolean hotbarFilled = mc.player.getInventory().getStack(this.slotIndex()).isOf(Items.TOTEM_OF_UNDYING);
         if (!offhandFilled || this.hotbar.getValue() && !hotbarFilled) {
            for (int slot = 9; slot < 36; slot++) {
               if (mc.player.getInventory().getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) {
                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean isComplete() {
      return mc.player != null
         && mc.currentScreen instanceof InventoryScreen
         && mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)
         && (!this.hotbar.getValue() || mc.player.getInventory().getStack(this.slotIndex()).isOf(Items.TOTEM_OF_UNDYING));
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.interactionManager != null && (!this.mode.is("On Pop") || this.popPending)) {
         if (this.needsInventory() && this.autoOpen.getValue()) {
            mc.setScreen(new InventoryScreen(mc.player));
            this.openedByUs = true;
         }

         if (mc.currentScreen instanceof InventoryScreen inventory) {
            if (this.delayTicks == -1) {
               this.delayTicks = Math.round(this.delay.getValue());
            }

            if (this.closeTicks == -1) {
               this.closeTicks = Math.round(this.stayOpenFor.getValue());
            }

            if (this.delayTicks > 0) {
               this.delayTicks--;
            }

            if (this.autoSwitch.getValue()) {
               mc.player.getInventory().setSelectedSlot(this.slotIndex());
            }

            if (this.delayTicks <= 0) {
               if (!mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
                  int slot = this.randomTotemSlot();
                  if (slot != -1) {
                     mc.interactionManager.clickSlot(((PlayerScreenHandler)inventory.getScreenHandler()).syncId, slot, 40, SlotActionType.SWAP, mc.player);
                     this.popPending = false;
                     return;
                  }
               }

               ItemStack hand = mc.player.getMainHandStack();
               if (this.hotbar.getValue() && (hand.isEmpty() || this.forceTotem.getValue() && !hand.isOf(Items.TOTEM_OF_UNDYING))) {
                  int slot = this.randomTotemSlot();
                  if (slot != -1) {
                     mc.interactionManager
                        .clickSlot(
                           ((PlayerScreenHandler)inventory.getScreenHandler()).syncId,
                           slot,
                           mc.player.getInventory().getSelectedSlot(),
                           SlotActionType.SWAP,
                           mc.player
                        );
                     return;
                  }
               }

               if (this.isComplete() && this.autoOpen.getValue() && this.openedByUs) {
                  if (this.closeTicks != 0) {
                     this.closeTicks--;
                  } else {
                     mc.currentScreen.close();
                     this.openedByUs = false;
                     this.closeTicks = Math.round(this.stayOpenFor.getValue());
                  }
               }
            }
         } else {
            this.delayTicks = this.closeTicks = -1;
            this.openedByUs = false;
         }
      }
   }

   private int randomTotemSlot() {
      List<Integer> slots = new ArrayList<>();

      for (int slot = 9; slot < 36; slot++) {
         if (mc.player.getInventory().getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) {
            slots.add(slot);
         }
      }

      return slots.isEmpty() ? -1 : slots.get(ThreadLocalRandom.current().nextInt(slots.size()));
   }
}
