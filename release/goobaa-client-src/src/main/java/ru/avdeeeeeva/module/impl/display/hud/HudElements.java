package ru.avdeeeeeva.module.impl.display.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.utils.other.Instance;

@Environment(EnvType.CLIENT)
public final class HudElements {
   private HudElements() {
   }

   public static boolean on(Class<? extends Module> element) {
      Module module = Instance.get(element);
      return module != null && module.isEnabled();
   }

   public static <T extends Module> T get(Class<T> element) {
      return Instance.get(element);
   }
}
