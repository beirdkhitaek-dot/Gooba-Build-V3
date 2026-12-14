package ru.avdeeeeeva.module.impl.player;

import java.lang.reflect.Field;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Items;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "No Delay",
   category = Category.OTHER,
   subcategory = Subcategory.BASE,
   desc = "Removes the jump and experience-bottle use delays"
)
@Environment(EnvType.CLIENT)
public class NoDelay extends Module {
   public BooleanSetting jump = new BooleanSetting(this, "Jump Delay", true);
   public BooleanSetting expBottle = new BooleanSetting(this, "Experience Bottle Delay", true);

   public static NoDelay get() {
      return Instance.get(NoDelay.class);
   }

   @EventHandler
   private void onUpdate(EventUpdate event) {
      if (mc.player != null && this.expBottle.getValue() && mc.player.getMainHandStack().getItem() == Items.EXPERIENCE_BOTTLE) {
         mc.player.getItemCooldownManager().remove(Registries.ITEM.getId(Items.EXPERIENCE_BOTTLE));
         this.resetCooldown();
      }
   }

   private void resetCooldown() {
      try {
         Field f = MinecraftClient.class.getDeclaredField("itemUseCooldown");
         f.setAccessible(true);
         f.setInt(mc, 0);
      } catch (Exception var41) {
         try {
            Field fx = MinecraftClient.class.getDeclaredField("itemUseCooldown");
            fx.setAccessible(true);
            fx.setInt(mc, 0);
         } catch (Exception var3) {
         }
      }
   }
}
