package ru.avdeeeeeva.command.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.module.impl.display.ClickGui;

/** Opens the ClickGUI from chat; handy on Android where Right Shift is hard to press. */
@Environment(EnvType.CLIENT)
public class GuiCommand extends Command {
   public GuiCommand() {
      super("gui", ".gui", "Open the ClickGUI (useful on Android)");
   }

   @Override
   public void execute(String[] args) {
      ClickGui.openGui();
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      return List.of();
   }
}
