package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Items;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "Auto Double Hand",
   desc = "Switches to a hotbar totem when your offhand is empty, health is low or you leave the ground",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class AutoDoubleHand extends Module {
   public final BooleanSetting skipWhileBlocking = new BooleanSetting(this, "Stop While Blocking", false);
   public final BooleanSetting whenOffhandMissing = new BooleanSetting(this, "On Offhand Pop", false);
   public final BooleanSetting whenLowHealth = new BooleanSetting(this, "On Low Health", false);
   public final SliderSetting healthThreshold = new SliderSetting(this, "Health", 2.0F, 1.0F, 20.0F, 1.0F).setVisible(this.whenLowHealth::getValue);
   public final BooleanSetting whenAirborne = new BooleanSetting(this, "In Air", false);
   private boolean healthTriggered;
   private boolean offhandTriggered;
   private boolean airborneTriggered;

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (mc.player != null && (!this.skipWhileBlocking.getValue() || !mc.player.isBlocking())) {
         boolean hasOffhandTotem = mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
         if (!hasOffhandTotem && this.whenOffhandMissing.getValue() && !this.offhandTriggered) {
            this.offhandTriggered = true;
            CombatUtil.selectItem(Items.TOTEM_OF_UNDYING);
         }

         if (hasOffhandTotem) {
            this.offhandTriggered = false;
         }

         if (mc.player.getHealth() <= this.healthThreshold.getValue()) {
            if (this.whenLowHealth.getValue() && !this.healthTriggered) {
               this.healthTriggered = true;
               CombatUtil.selectItem(Items.TOTEM_OF_UNDYING);
            }
         } else {
            this.healthTriggered = false;
         }

         if (!mc.player.isOnGround()) {
            if (this.whenAirborne.getValue() && !this.airborneTriggered) {
               this.airborneTriggered = true;
               CombatUtil.selectItem(Items.TOTEM_OF_UNDYING);
            }
         } else {
            this.airborneTriggered = false;
         }
      }
   }
}
