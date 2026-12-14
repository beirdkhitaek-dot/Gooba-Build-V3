package ru.avdeeeeeva.manager;

import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Properties;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class GuiManager {
   public static final File file = FabricLoader.getInstance().getConfigDir().resolve("goobaa").resolve("config").resolve("theme/theme.json").toFile();
   private Theme currentTheme = Theme.Purple;

   public void init() {
      try {
         File parent = file.getParentFile();
         if (parent != null && !parent.exists()) {
            parent.mkdirs();
         }

         if (!file.exists()) {
            file.createNewFile();
            this.saveSettings();
         } else {
            this.readSettings();
         }
      } catch (Exception var2) {
      }
   }

   public void setGuiTheme(Theme theme) {
      this.currentTheme = theme;
      this.saveSettings();
   }

   public Theme getCurrentTheme() {
      return this.currentTheme;
   }

   private void saveSettings() {
      try (FileWriter writer = new FileWriter(file)) {
         Properties props = new Properties();
         props.setProperty("theme", this.currentTheme.name());
         props.store(writer, "GUI Settings");
      } catch (IOException var6) {
      }
   }

   private void readSettings() {
      try (FileReader reader = new FileReader(file)) {
         Properties props = new Properties();
         props.load(reader);
         this.currentTheme = Theme.valueOf(props.getProperty("theme", Theme.Purple.name()));
      } catch (IOException | IllegalArgumentException var6) {
      }
   }
}
