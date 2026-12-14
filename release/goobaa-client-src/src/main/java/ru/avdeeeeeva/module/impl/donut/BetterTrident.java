package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Better Trident",
   category = Category.DONUT,
   subcategory = Subcategory.TOOLS,
   desc = "Riptide out of water and instant trident charge"
)
@Environment(EnvType.CLIENT)
public class BetterTrident extends Module {
   public final BooleanSetting instantCharge = new BooleanSetting(this, "Instant Charge", true);
   public final BooleanSetting riptideAnywhere = new BooleanSetting(this, "Riptide Anywhere", true);
   public final BooleanSetting autoRelease = new BooleanSetting(this, "Auto Release", false);

   public boolean instantChargeActive() {
      return this.isEnabled() && this.instantCharge.getValue();
   }

   public boolean riptideAnywhereActive() {
      return this.isEnabled() && this.riptideAnywhere.getValue();
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (this.autoRelease.getValue() && mc.player != null && mc.interactionManager != null && mc.player.isUsingItem()) {
         ItemStack active = mc.player.getActiveItem();
         if (active.isOf(Items.TRIDENT) && mc.player.getItemUseTime() >= 2) {
            mc.interactionManager.stopUsingItem(mc.player);
         }
      }
   }
}
