package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "No Render",
   desc = "Hides selected overlays, fog, effects, camera motion, and HUD elements",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class NoRender extends Module {
   public BooleanSetting ignoreFire = new BooleanSetting(this, "Remove Fire Overlay", true);
   public BooleanSetting ignoreEntityFire = new BooleanSetting(this, "Remove Entity Fire", true);
   public BooleanSetting noExplosions = new BooleanSetting(this, "No Explosions", false);
   public BooleanSetting ignoreLava = new BooleanSetting(this, "Remove lava fog", true);
   public BooleanSetting ignoreZalupa = new BooleanSetting(this, "Remove Negative Effects", true);
   public BooleanSetting ignoreScoreboard = new BooleanSetting(this, "Remove Scoreboard", false);
   public BooleanSetting ignoreBossBar = new BooleanSetting(this, "Remove Boss Bar", false);
   public BooleanSetting noCameraClip = new BooleanSetting(this, "Camera Clip", false);
   public BooleanSetting ignoreTotemPop = new BooleanSetting(this, "Remove Totem Animation", true);
   public BooleanSetting removeCamreZalupa = new BooleanSetting(this, "Remove Camera Shake", true);

   public static NoRender getInstance() {
      return Instance.get(NoRender.class);
   }

   public static boolean hidesFire() {
      NoRender n = getInstance();
      return n != null && n.isEnabled() && (n.ignoreFire.getValue() || n.noExplosions.getValue());
   }

   public static boolean hidesEntityFire() {
      NoRender n = getInstance();
      return n != null && n.isEnabled() && n.ignoreEntityFire.getValue();
   }
}
