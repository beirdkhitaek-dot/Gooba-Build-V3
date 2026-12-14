package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.DataComponentTypes;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Auto Eat",
   category = Category.OTHER,
   subcategory = Subcategory.HELPER,
   desc = "Automatically eats food when health or hunger is low."
)
@Environment(EnvType.CLIENT)
public class AutoEat extends Module {
   public final ModeSetting thresholdMode = new ModeSetting(this, "Threshold Mode", "Any", "Health", "Hunger", "Both");
   public final SliderSetting healthThreshold = new SliderSetting(this, "Health Threshold", 10.0F, 1.0F, 19.0F, 1.0F);
   public final SliderSetting hungerThreshold = new SliderSetting(this, "Hunger Threshold", 16.0F, 1.0F, 19.0F, 1.0F);
   public final BooleanSetting searchInventory = new BooleanSetting(this, "Search Inventory", false);
   public final ModeSetting foodPriority = new ModeSetting(this, "Food Priority", "Saturation", "Combined", "Hunger");
   private boolean eating;
   private int activeSlot = -1;
   private int previousSlot = -1;

   @Override
   protected void onDisable() {
      if (mc.player != null) {
         mc.options.useKey.setPressed(false);
      }

      this.previousSlot = -1;
      this.activeSlot = -1;
      this.eating = false;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.currentScreen == null) {
         if (this.eating) {
            if (this.shouldEat() && this.isFood(mc.player.getInventory().getStack(this.activeSlot))) {
               if (this.activeSlot < 9) {
                  mc.player.getInventory().setSelectedSlot(this.activeSlot);
               }

               mc.options.useKey.setPressed(true);
            } else {
               this.stopEating();
            }
         } else if (this.shouldEat()) {
            this.startEating();
         }
      }
   }

   private void startEating() {
      int slot = this.findFood();
      if (slot >= 0) {
         this.previousSlot = mc.player.getInventory().getSelectedSlot();
         this.activeSlot = slot;
         if (slot < 9) {
            mc.player.getInventory().setSelectedSlot(slot);
         }

         mc.options.useKey.setPressed(true);
         this.eating = true;
      }
   }

   private void stopEating() {
      mc.options.useKey.setPressed(false);
      if (this.previousSlot >= 0 && this.previousSlot < 9) {
         mc.player.getInventory().setSelectedSlot(this.previousSlot);
      }

      this.previousSlot = -1;
      this.activeSlot = -1;
      this.eating = false;
   }

   private boolean shouldEat() {
      boolean health = mc.player.getHealth() <= this.healthThreshold.getValue();
      boolean hunger = mc.player.getHungerManager().getFoodLevel() <= this.hungerThreshold.getValue();
      String var4 = this.thresholdMode.getValue();

      boolean threshold = switch (var4) {
         case "Health" -> health;
         case "Hunger" -> hunger;
         case "Both" -> health && hunger;
         default -> health || hunger;
      };
      return threshold && (mc.player.getHungerManager().isNotFull() || this.hasAlwaysEatFood());
   }

   private boolean hasAlwaysEatFood() {
      for (int i = 0; i < 9; i++) {
         FoodComponent food = (FoodComponent)mc.player.getInventory().getStack(i).get(DataComponentTypes.FOOD);
         if (food != null && food.canAlwaysEat()) {
            return true;
         }
      }

      return false;
   }

   private int findFood() {
      ItemStack off = mc.player.getOffHandStack();
      if (this.isFood(off)) {
         return 40;
      } else {
         int slot = this.findBestFood(0, 9);
         if (slot >= 0) {
            return slot;
         } else {
            return this.searchInventory.getValue() ? this.findBestFood(9, mc.player.getInventory().size()) : -1;
         }
      }
   }

   private int findBestFood(int start, int end) {
      int best = -1;
      float bestVal = -1.0F;

      for (int i = start; i < end; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         FoodComponent food = (FoodComponent)stack.get(DataComponentTypes.FOOD);
         if (food != null) {
            String var9 = this.foodPriority.getValue();

            float val = switch (var9) {
               case "Combined" -> food.nutrition() + food.saturation();
               case "Hunger" -> food.nutrition();
               default -> food.saturation();
            };
            if (val > bestVal) {
               bestVal = val;
               best = i;
            }
         }
      }

      return best;
   }

   private boolean isFood(ItemStack stack) {
      return stack != null && stack.get(DataComponentTypes.FOOD) != null;
   }
}
