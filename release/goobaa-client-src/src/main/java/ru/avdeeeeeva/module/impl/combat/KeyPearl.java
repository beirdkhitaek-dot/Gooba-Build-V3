package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Key Pearl",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP,
   desc = "Press the bind to instantly throw a pearl and swap back"
)
@Environment(EnvType.CLIENT)
public class KeyPearl extends Module {
   public final BooleanSetting switchBack = new BooleanSetting(this, "Switch Back", true);
   public final BooleanSetting useOffhand = new BooleanSetting(this, "Use Offhand Pearl", true);
   public final BooleanSetting notifyMissing = new BooleanSetting(this, "Notify If Missing", true);
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Back Delay", 1.0F, 0.0F, 5.0F, 1.0F).setVisible(() -> this.switchBack.getValue());
   private static final int HOLD_TICKS = 3;
   private int restoreSlot = -1;
   private int restoreIn;
   private int holdTicks;

   @Override
   protected void onEnable() {
      this.restoreSlot = -1;
      this.holdTicks = 0;

      try {
         this.throwPearl();
      } catch (Throwable var2) {
      }

      if (this.restoreSlot == -1) {
         mc.execute(() -> this.setEnabled(false));
      } else if (this.restoreIn <= 0) {
         this.restore();
      }
   }

   @Override
   protected void onDisable() {
      if (this.restoreSlot != -1 && mc.player != null) {
         this.select(this.restoreSlot);
      }

      this.restoreSlot = -1;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && this.restoreSlot != -1) {
         if (this.restoreIn > 0) {
            if (--this.restoreIn == 0) {
               this.restore();
            }
         } else {
            if (mc.player.getInventory().getSelectedSlot() != this.restoreSlot) {
               this.select(this.restoreSlot);
            }

            if (++this.holdTicks >= 3) {
               this.restoreSlot = -1;
               this.setEnabled(false);
            }
         }
      }
   }

   private void restore() {
      if (mc.player != null && this.restoreSlot != -1) {
         this.select(this.restoreSlot);
      }
   }

   private void throwPearl() {
      if (mc.player != null && mc.interactionManager != null && mc.player.networkHandler != null) {
         if (!this.useOffhand.getValue() || !mc.player.getOffHandStack().isOf(Items.ENDER_PEARL)) {
            int pearlSlot = -1;

            for (int i = 0; i < 9; i++) {
               if (mc.player.getInventory().getStack(i).isOf(Items.ENDER_PEARL)) {
                  pearlSlot = i;
                  break;
               }
            }

            if (pearlSlot == -1) {
               if (this.notifyMissing.getValue()) {
                  NotificationManager.send("No pearls in hotbar", NotificationManager.Type.WARNING, new ItemStack(Items.ENDER_PEARL), 2000L);
               }
            } else if (!this.onCooldown(mc.player.getInventory().getStack(pearlSlot))) {
               int original = mc.player.getInventory().getSelectedSlot();
               this.select(pearlSlot);
               mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
               mc.player.swingHand(Hand.MAIN_HAND);
               if (this.switchBack.getValue() && original != pearlSlot) {
                  this.restoreSlot = original;
                  this.restoreIn = Math.round(this.switchDelay.getValue());
               }
            }
         } else if (!this.onCooldown(mc.player.getOffHandStack())) {
            mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
            mc.player.swingHand(Hand.OFF_HAND);
         }
      }
   }

   private boolean onCooldown(ItemStack stack) {
      return mc.player.getItemCooldownManager().isCoolingDown(stack);
   }

   private void select(int slot) {
      mc.player.getInventory().setSelectedSlot(slot);
      mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
   }
}
