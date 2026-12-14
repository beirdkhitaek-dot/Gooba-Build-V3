package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.PlayerLikeEntity;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.impl.combat.FakeLag;

@ModuleInfo(
   name = "Custom Models",
   category = Category.COSMETICS,
   subcategory = Subcategory.SCREEN,
   desc = "Replaces player models with custom animated models"
)
@Environment(EnvType.CLIENT)
public class CustomModels extends Module {
   public static final String RABBIT = "Crazy Rabbit";
   public static final String FREDDY = "Freddy Bear";
   public static final String TUNG = "Tung Tung Sahur";
   public static final String NETANYAHU = "Benjamin Netanyahu";
   public final ModeSetting models = new ModeSetting(this, "Model", "Crazy Rabbit", "Freddy Bear", "Tung Tung Sahur", "Benjamin Netanyahu") {
      @Override
      public ModeSetting set(String value) {
         return super.set(this.values.contains(value) ? value : "Crazy Rabbit");
      }
   };
   public final BooleanSetting friends = new BooleanSetting(this, "Friends", true);
   public static volatile String previewModel;

   public String getModelName() {
      return previewModel != null ? previewModel : this.models.getValue();
   }

   public boolean shouldApplyTo(PlayerLikeEntity player) {
      if (previewModel != null && mc.player != null && player == mc.player) {
         return true;
      } else if (!this.isEnabled() || player == null || player.isSpectator()) {
         return false;
      } else if (FakeLag.isRenderGhost(player)) {
         return true;
      } else {
         return mc.player != null && player == mc.player
            ? true
            : this.friends.getValue() && Client.get().friendManager().isFriend(player.getName().getString());
      }
   }
}
