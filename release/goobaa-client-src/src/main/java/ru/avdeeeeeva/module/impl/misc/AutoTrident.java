package ru.avdeeeeeva.module.impl.misc;

import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry.Reference;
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
   name = "Auto Trident",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER,
   desc = "Automatically charges and releases Riptide tridents."
)
@Environment(EnvType.CLIENT)
public class AutoTrident extends Module {
   public final SliderSetting chargeTicks = new SliderSetting(this, "Charge Ticks", 10.0F, 5.0F, 20.0F, 1.0F);
   public final SliderSetting minDurability = new SliderSetting(this, "Min Durability %", 20.0F, 0.0F, 50.0F, 1.0F);
   public final BooleanSetting autoSwitch = new BooleanSetting(this, "Auto Switch", true);
   private boolean charging;
   private boolean releasing;
   private int previousSlot = -1;
   private int releaseCounter;

   @Override
   protected void onEnable() {
      this.charging = false;
      this.releasing = false;
      this.previousSlot = -1;
      this.releaseCounter = 0;
      if (mc.player != null && !this.selectTrident()) {
         NotificationManager.send("No riptide trident found", NotificationManager.Type.WARNING);
         this.setEnabled(false);
      }
   }

   @Override
   protected void onDisable() {
      if (mc.options != null) {
         mc.options.useKey.setPressed(false);
      }

      if (this.previousSlot != -1 && mc.player != null) {
         mc.player.getInventory().setSelectedSlot(this.previousSlot);
         this.previousSlot = -1;
      }

      this.charging = false;
      this.releasing = false;
      this.releaseCounter = 0;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         ItemStack held = mc.player.getMainHandStack();
         if (this.getRiptide(held) == 0) {
            if (!this.autoSwitch.getValue() || !this.selectTrident()) {
               NotificationManager.send("No riptide trident", NotificationManager.Type.WARNING);
               this.setEnabled(false);
               return;
            }

            held = mc.player.getMainHandStack();
         }

         if (held.isDamageable()) {
            double dur = (double)(held.getMaxDamage() - held.getDamage()) / held.getMaxDamage() * 100.0;
            if (dur <= this.minDurability.getValue().floatValue()) {
               NotificationManager.send("Trident durability too low", NotificationManager.Type.WARNING);
               this.setEnabled(false);
               return;
            }
         }

         int maxUse = held.getMaxUseTime(mc.player);
         int useLeft = mc.player.getItemUseTimeLeft();
         int charged = maxUse - useLeft;
         int required = this.chargeTicks.getValue().intValue();
         if (this.releasing) {
            if (++this.releaseCounter >= 1) {
               this.releasing = false;
               this.charging = true;
               mc.options.useKey.setPressed(true);
            }
         } else if (this.charging) {
            if (mc.player.isUsingItem() && charged >= required) {
               mc.options.useKey.setPressed(false);
               this.charging = false;
               this.releasing = true;
               this.releaseCounter = 0;
            } else if (!mc.player.isUsingItem()) {
               mc.options.useKey.setPressed(true);
            }
         } else {
            this.charging = true;
            mc.options.useKey.setPressed(true);
         }
      }
   }

   private boolean selectTrident() {
      if (mc.player == null) {
         return false;
      } else if (this.getRiptide(mc.player.getMainHandStack()) > 0) {
         return true;
      } else {
         if (this.previousSlot == -1) {
            this.previousSlot = mc.player.getInventory().getSelectedSlot();
         }

         for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (s.isOf(Items.TRIDENT) && this.getRiptide(s) > 0) {
               mc.player.getInventory().setSelectedSlot(i);
               return true;
            }
         }

         return false;
      }
   }

   private int getRiptide(ItemStack stack) {
      if (mc.world != null && stack != null && !stack.isEmpty() && stack.isOf(Items.TRIDENT)) {
         try {
            Optional<Registry<Enchantment>> reg = mc.world.getRegistryManager().getOptional(RegistryKeys.ENCHANTMENT);
            if (reg.isPresent()) {
               Optional<Reference<Enchantment>> entry = reg.get().getEntry(Enchantments.RIPTIDE.getValue());
               if (entry.isPresent()) {
                  return EnchantmentHelper.getLevel((RegistryEntry)entry.get(), stack);
               }
            }
         } catch (Exception var4) {
         }

         return 0;
      } else {
         return 0;
      }
   }
}
