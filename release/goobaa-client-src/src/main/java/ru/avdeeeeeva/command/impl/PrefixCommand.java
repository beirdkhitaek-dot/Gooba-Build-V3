package ru.avdeeeeeva.command.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.utils.math.ChatUtils;

@Environment(EnvType.CLIENT)
public class PrefixCommand extends Command {
   public PrefixCommand() {
      super("prefix", ".prefix <character>", "Change command prefix");
   }

   @Override
   public void execute(String[] args) {
      if (args.length != 0 && !args[0].isEmpty()) {
         char newPrefix = args[0].charAt(0);
         Client.get().commandManager().setPrefix(newPrefix);
         ChatUtils.addChatMessage("§7Prefix changed to: §a" + newPrefix);
      } else {
         char cur = Client.get().commandManager().getPrefix();
         ChatUtils.addChatMessage("§7Current prefix: §a" + cur);
         ChatUtils.addChatMessage("§7Usage: " + cur + "prefix <character>");
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      return List.of();
   }
}
