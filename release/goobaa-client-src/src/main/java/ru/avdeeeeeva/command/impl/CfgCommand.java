package ru.avdeeeeeva.command.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.other.SoundUtil;

@Environment(EnvType.CLIENT)
public class CfgCommand extends Command {
   private static final List<String> SUBCOMMANDS = List.of("copy", "paste", "listen");
   private static boolean listening;

   public CfgCommand() {
      super("cfg", ".cfg <copy|paste|listen>", "Configs");
   }

   @Override
   public void execute(String[] args) {
      if (args.length != 1) {
         this.showHelp();
      } else {
         String var2 = args[0].toLowerCase();
         switch (var2) {
            case "copy":
               this.copy();
               break;
            case "paste":
               this.paste();
               break;
            case "listen":
               listening = true;
               ChatUtils.addChatMessage("Listening for the config");
               break;
            default:
               this.showHelp();
         }
      }
   }

   public static boolean isListening() {
      return listening;
   }

   public static void consumeClipboard() {
      if (listening) {
         MinecraftClient minecraft = MinecraftClient.getInstance();
         if (minecraft.keyboard != null) {
            if (Client.get().configManager().importConfig(minecraft.keyboard.getClipboard())) {
               listening = false;
               ChatUtils.addChatMessage("Successfully loaded");
               SoundUtil.playSound_wav("cfgload", 0.5F);
            } else {
               ChatUtils.addChatMessage("Invalid config");
            }
         }
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      String prefix = subPrefix.toLowerCase();
      return SUBCOMMANDS.stream().filter(value -> value.startsWith(prefix)).toList();
   }

   private void copy() {
      MinecraftClient minecraft = MinecraftClient.getInstance();
      if (minecraft.keyboard != null) {
         minecraft.keyboard.setClipboard(Client.get().configManager().exportConfig());
         ChatUtils.addChatMessage("Successfully copied");
      }
   }

   private void paste() {
      MinecraftClient minecraft = MinecraftClient.getInstance();
      if (minecraft.keyboard != null) {
         if (Client.get().configManager().importConfig(minecraft.keyboard.getClipboard())) {
            long on = Client.get().moduleManager().values().stream().filter(module -> module.isEnabled()).count();
            ChatUtils.addChatMessage("Config pasted - " + on + " modules on");
            SoundUtil.playSound_wav("cfgload", 0.5F);
         } else {
            ChatUtils.addChatMessage("No Goobaa config on your clipboard - copy one with .cfg copy first");
         }
      }
   }

   private void showHelp() {
      ChatUtils.addChatMessage(".cfg <copy|paste|listen>");
   }
}
