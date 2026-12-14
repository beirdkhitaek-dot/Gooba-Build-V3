package ru.avdeeeeeva.utils.render.font;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class Fonts {
   private static final Map<String, String> FONT_REGISTRY = new LinkedHashMap<>();
   public static final Font sf_bold = register("sf_bold", "sf_bold");
   public static final Font sf_medium = register("sf_medium", "sf_medium");
   public static final Font sf_regular = register("sf_regular", "sf_regular");
   public static final Font interSemibold = register("inter_semibold", "inter_semibold");
   public static final Font menuGui = register("menu_gui", "menu_gui");
   public static final Font onest_regular = sf_medium;
   public static final Font icons = register("icons", "icons");
   public static final Font alpha = register("alpha", "alpha");
   public static final Font icon = register("goobaa", "goobaa");
   public static final Font category = register("category", "category");
   public static final Font gui = register("icongui", "icongui");
   public static final Font goobaa_2 = register("goobaa_2", "goobaa_2");
   public static final Font gooba_logo = register("gooba_logo", "gooba_logo");
   public static final Font friends_icon = register("friends_icon", "friends_icon");
   public static final Font visuals_icon = register("visuals_icon", "visuals_icon");
   public static final Font config_icon = register("config_icon", "config_icon");
   public static final Font reset_icon = register("reset_icon", "reset_icon");
   public static final Font donut_icon = register("donut_icon", "donut_icon");
   public static final Font notify_icons = register("notify_icons", "notify_icons");
   public static final Font monsterrat = register("monsterrat", "monsterrat");
   public static final Font sfproregular = register("sfproregular", "sfproregular");
   public static final Font sfprosemibold = register("sfprosemibold", "sfprosemibold");
   public static final Font sfpromedium = register("sfpromedium", "sfpromedium");
   public static final Font guiicons = register("guiicons", "guiicons");
   public static final Font inter_medium = register("inter_medium", "inter_medium");
   public static final Font hud_icons = register("hud_icons", "hud_icons");
   public static final Font menu_icons = register("menu_icons", "menu_icons");
   public static final Font inter_regular = register("inter_regular", "inter_regular");
   public static final Font inter_semi = register("inter_semi", "inter_semi");

   private static Font register(String name, String path) {
      FONT_REGISTRY.put(name, path);
      return new Font(name);
   }

   public static Map<String, String> getRegistry() {
      return FONT_REGISTRY;
   }

   private Fonts() {
   }
}
