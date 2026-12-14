package ru.avdeeeeeva.module.api;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.utils.animation.satoshi.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;

@Environment(EnvType.CLIENT)
public enum Category {
   COMBAT("Combat", "Q", "combat", Subcategory.FIGHTING, Subcategory.TOOLS, Subcategory.BASE, Subcategory.OTHER),
   OTHER("Misc", "V", "misc", Subcategory.BASE, Subcategory.HELPER, Subcategory.CLIENT, Subcategory.TRACKERS),
   RENDER("Render", "U", "visuals", Subcategory.INTERFACE, Subcategory.WORLD, Subcategory.SCREEN),
   DONUT("Donut", "\ue001", "autobuy", Subcategory.BASE, Subcategory.TOOLS, Subcategory.TRACKERS, Subcategory.OTHER),
   COSMETICS("Cosmetics", "T", "sparkles", Subcategory.BASE),
   CLIENT("HUD", "R", "presets", Subcategory.CLIENT, Subcategory.INTERFACE),
   FRIENDS("Friends", "F", "friends", Subcategory.CLIENT),
   CONFIGS("Config", "C", "config", Subcategory.CLIENT),
   VISUALS("Visuals", "W", "visuals-tab", Subcategory.WORLD, Subcategory.SCREEN, Subcategory.INTERFACE);

   private final String name;
   private final String icon;
   private final String menuIcon;
   private final Subcategory[] subcategories;
   public Animation alphaS = new EaseInOutQuad(300, 1.0);
   public Animation alphaS2 = new EaseInOutQuad(300, 1.0);
   public ru.avdeeeeeva.utils.animation.Animation animation = new ru.avdeeeeeva.utils.animation.Animation();

   private Category(String name, String icon, String menuIcon, Subcategory... subcategories) {
      this.name = name;
      this.icon = icon;
      this.menuIcon = menuIcon;
      this.subcategories = subcategories;
   }

   public String getName() {
      return this.name;
   }

   public String getIcon() {
      return this.icon;
   }

   public String getMenuIcon() {
      return this.menuIcon;
   }

   public Subcategory[] getSubcategories() {
      return this.subcategories;
   }

   public Animation getAlphaS() {
      return this.alphaS;
   }

   public Animation getAlphaS2() {
      return this.alphaS2;
   }

   public ru.avdeeeeeva.utils.animation.Animation getAnimation() {
      return this.animation;
   }
}
