package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffects;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Full Bright",
   desc = "Sets world brightness to its maximum value",
   category = Category.RENDER,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class Gamma extends Module {
   @Override
   public void onEnable() {
      super.onEnable();
      if (mc.worldRenderer != null) {
         mc.worldRenderer.reload();
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      if (mc.worldRenderer != null) {
         mc.worldRenderer.reload();
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.player != null) {
         mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
      }
   }
}
