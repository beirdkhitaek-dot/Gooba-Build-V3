package ru.avdeeeeeva.module.api;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public enum Subcategory {
   FIGHTING("Fighting"),
   TOOLS("Tools"),
   BASE("Base"),
   AUTO("Auto"),
   HELPER("Helper"),
   INTERFACE("Interface"),
   WORLD("World"),
   SCREEN("Screen"),
   TRACKERS("Trackers"),
   CLIENT("Client"),
   OTHER("Other"),
   CRYSTAL_PVP("Crystal PvP", "crystal"),
   MACE_PVP("Mace PvP", "mace"),
   SWORD_PVP("Sword PvP", "sword"),
   ANTICHEAT_OFF("ANTI-CHEAT OFF", "warning");

   private final String title;
   private final String icon;

   public String getIcon() {
      return this.icon;
   }

   public String getTitle() {
      return this.title;
   }

   private Subcategory(final String title) {
      this(title, null);
   }

   private Subcategory(final String title, final String icon) {
      this.title = title;
      this.icon = icon;
   }
}
