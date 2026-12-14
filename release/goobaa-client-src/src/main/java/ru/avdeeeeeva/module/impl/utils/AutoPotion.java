package ru.avdeeeeeva.module.impl.utils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.component.DataComponentTypes;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.manager.rotation.Rotation;
import ru.avdeeeeeva.manager.rotation.RotationProcess;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.TimerUtil;

@ModuleInfo(
   name = "Auto Potion",
   desc = "Automatically throws selected splash potions when their effects are missing",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER
)
@Environment(EnvType.CLIENT)
public class AutoPotion extends Module {
   public final MultiBooleanSetting potions = new MultiBooleanSetting(
      this, "Potions", new BooleanSetting("Strength", true), new BooleanSetting("Speed", true), new BooleanSetting("Fire Resistance", true)
   );
   public final SliderSetting delay = new SliderSetting(this, "Throw Delay", 500.0F, 100.0F, 2000.0F, 50.0F);
   private final TimerUtil throwCooldown = new TimerUtil();
   private int oldSlot = -1;

   @Override
   protected void onDisable() {
      this.restoreSlot();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.player != null
         && mc.world != null
         && mc.interactionManager != null
         && mc.player.networkHandler != null
         && mc.currentScreen == null
         && !mc.player.isUsingItem()) {
         List<Integer> slots = this.collectPotionSlots();
         if (slots.isEmpty()) {
            this.restoreSlot();
         } else {
            RotationProcess.update(new Rotation(mc.player.getYaw(), 90.0F), 180.0F, 180.0F, 2, 90);
            if (!(mc.player.getPitch() < 88.0F) && this.throwCooldown.isReached((long)this.delay.getValue().floatValue())) {
               this.oldSlot = mc.player.getInventory().getSelectedSlot();

               for (int slot : slots) {
                  mc.player.getInventory().setSelectedSlot(slot);
                  mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
                  mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                  mc.player.swingHand(Hand.MAIN_HAND);
               }

               this.restoreSlot();
               this.throwCooldown.reset();
            }
         }
      }
   }

   private void restoreSlot() {
      if (this.oldSlot != -1 && mc.player != null) {
         mc.player.getInventory().setSelectedSlot(this.oldSlot);
         if (mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.oldSlot));
         }

         this.oldSlot = -1;
      }
   }

   private List<Integer> collectPotionSlots() {
      List<Integer> slots = new ArrayList<>();
      Set<String> queued = new HashSet<>();

      for (int i = 0; i <= 8; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.getItem() == Items.SPLASH_POTION) {
            List<String> eligible = this.getEligibleEffects(stack);
            if (!eligible.isEmpty()) {
               boolean useful = false;

               for (String key : eligible) {
                  if (!queued.contains(key)) {
                     useful = true;
                     break;
                  }
               }

               if (useful) {
                  slots.add(i);
                  queued.addAll(eligible);
               }
            }
         }
      }

      return slots;
   }

   private List<String> getEligibleEffects(ItemStack stack) {
      List<String> keys = new ArrayList<>();
      PotionContentsComponent contents = (PotionContentsComponent)stack.get(DataComponentTypes.POTION_CONTENTS);
      if (contents == null) {
         return keys;
      } else {
         for (StatusEffectInstance instance : contents.getEffects()) {
            RegistryEntry<StatusEffect> type = instance.getEffectType();
            String key = this.effectKey(type);
            if (key != null && this.potions.getValue(key) && !mc.player.hasStatusEffect(type)) {
               keys.add(key);
            }
         }

         return keys;
      }
   }

   private String effectKey(RegistryEntry<StatusEffect> type) {
      if (type.value() == StatusEffects.STRENGTH.value()) {
         return "Strength";
      } else if (type.value() == StatusEffects.SPEED.value()) {
         return "Speed";
      } else {
         return type.value() == StatusEffects.FIRE_RESISTANCE.value() ? "Fire resistance" : null;
      }
   }
}
