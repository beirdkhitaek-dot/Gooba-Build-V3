package ru.avdeeeeeva.module.impl.combat;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.avdeeeeeva.manager.event_impl.ActionEvent;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Auto Totem",
   desc = "Equips an available offhand totem as soon as movement input is released",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class AutoTotem extends Module {
   public final SliderSetting delay = new SliderSetting(this, "Delay", 120.0F, 0.0F, 600.0F, 10.0F);
   public final SliderSetting randomDelay = new SliderSetting(this, "Random Delay", 60.0F, 0.0F, 300.0F, 10.0F);
   private static AutoTotem instance;
   private boolean equipping;
   private boolean inputPrepared;
   private final Random random = new Random();
   private long missingSince;
   private long swapAllowedAt;

   public AutoTotem() {
      instance = this;
   }

   public static AutoTotem getInstance() {
      return instance;
   }

   public static boolean isEquipping() {
      return instance != null && instance.isEnabled() && instance.equipping;
   }

   private boolean delayPassed(boolean needed) {
      long now = System.currentTimeMillis();
      if (!needed) {
         this.missingSince = 0L;
         return false;
      } else {
         if (this.missingSince == 0L) {
            this.missingSince = now;
            long extra = Math.round(this.random.nextDouble() * this.randomDelay.getValue().floatValue());
            this.swapAllowedAt = now + Math.round(this.delay.getValue()) + extra;
         }

         return now >= this.swapAllowedAt;
      }
   }

   @EventHandler
   public void update(EventUpdate eventUpdate) {
      this.equipPreparedTotem();
      this.equipping = false;
      this.inputPrepared = false;
      if (mc.player != null && mc.interactionManager != null && mc.player.isAlive()) {
         boolean needed = !mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) && this.findTotemSlot() != null;
         if (this.delayPassed(needed)) {
            this.equipping = true;
            if (this.equipping) {
               mc.player.setSprinting(false);
            }
         }
      }
   }

   public void prepareMovement() {
      if (isEquipping() && mc.player != null) {
         mc.player.input.playerInput = new PlayerInput(false, false, false, false, false, false, false);
         mc.player.setSprinting(false);
         this.inputPrepared = true;
      }
   }

   @EventHandler(
      priority = -500
   )
   public void onAction(ActionEvent event) {
      if (isEquipping() && mc.player != null) {
         mc.player.setSprinting(false);
         event.setSprintState(false);
      }
   }

   public void afterMovementSent() {
      if (this.isEnabled()) {
         this.equipPreparedTotem();
      }
   }

   private void equipPreparedTotem() {
      if (isEquipping() && this.inputPrepared && mc.player != null && mc.interactionManager != null) {
         try {
            if (!mc.player.isAlive()) {
               return;
            }

            if (mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
               return;
            }

            PlayerInput input = mc.player.input.playerInput;
            if (!input.forward()
               && !input.backward()
               && !input.left()
               && !input.right()
               && !input.jump()
               && !input.sneak()
               && !input.sprint()) {
               Slot slot = this.findTotemSlot();
               if (slot == null) {
                  return;
               }

               mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, slot.id, 40, SlotActionType.SWAP, mc.player);
               ItemStack equipped = mc.player.getOffHandStack();
               if (equipped.isOf(Items.TOTEM_OF_UNDYING)) {
                  NotificationManager.send("Totem has been equiped", NotificationManager.Type.INFO, equipped.copy(), 2000L);
               }

               return;
            }
         } finally {
            this.equipping = false;
            this.inputPrepared = false;
         }
      }
   }

   private Slot findTotemSlot() {
      PlayerInventory inventory = mc.player.getInventory();

      for (Slot slot : mc.player.currentScreenHandler.slots) {
         if (slot.inventory == inventory && slot.getIndex() >= 0 && slot.getIndex() < 36 && slot.getStack().isOf(Items.TOTEM_OF_UNDYING)) {
            return slot;
         }
      }

      return null;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.equipping = false;
      this.inputPrepared = false;
   }

   @Override
   protected void onDisable() {
      this.equipping = false;
      this.inputPrepared = false;
   }
}
