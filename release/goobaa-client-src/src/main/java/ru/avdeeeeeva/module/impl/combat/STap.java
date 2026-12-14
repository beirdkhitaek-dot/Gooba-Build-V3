package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.KeyBinding;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "S-Tap",
   desc = "Taps S right before each Trigger Bot hit to reset sprint and keep the combo going",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class STap extends Module {
   public final SliderSetting duration = new SliderSetting(this, "Duration", 500.0F, 50.0F, 1000.0F, 10.0F);
   public final SliderSetting lead = new SliderSetting(this, "Lead", 1.0F, 0.0F, 5.0F, 1.0F);
   public final BooleanSetting releaseW = new BooleanSetting(this, "Release W", true);
   private boolean active;
   private long releaseAt;

   public void tap() {
      if (mc.player != null) {
         mc.options.backKey.setPressed(true);
         if (this.releaseW.getValue()) {
            mc.options.forwardKey.setPressed(false);
         }

         this.releaseAt = System.currentTimeMillis() + Math.round(this.duration.getValue());
         this.active = true;
      }
   }

   public int leadTicks() {
      return Math.round(this.lead.getValue());
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (this.active && System.currentTimeMillis() >= this.releaseAt) {
         this.release();
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.release();
   }

   @Override
   protected void onDisable() {
      this.release();
   }

   private void release() {
      if (this.active) {
         this.active = false;
         KeyBinding.updatePressedStates();
      }
   }
}
