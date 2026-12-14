package ru.avdeeeeeva.command.impl;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.utils.math.ChatUtils;

@Environment(EnvType.CLIENT)
public class FriendCommand extends Command {
   private static final List<String> SUBCOMMANDS = List.of("add", "remove", "list");

   public FriendCommand() {
      super("friend", ".friend <add|remove|list> [name]", "Friends list");
   }

   @Override
   public void execute(String[] args) {
      if (args.length == 0) {
         this.showHelp();
      } else {
         String var2 = args[0].toLowerCase();
         switch (var2) {
            case "add":
               if (args.length < 2) {
                  ChatUtils.addChatMessage("Usage: .friend add <nickname>");
                  return;
               }

               String name = args[1];
               boolean ok = Client.get().friendManager().add(name);
               if (ok) {
                  ChatUtils.addChatMessage("§a" + name + "§r added as a friend");
               } else {
                  ChatUtils.addChatMessage("§7" + name + " already friends");
               }
               break;
            case "remove":
               if (args.length < 2) {
                  ChatUtils.addChatMessage("Usage: .friend remove <nickname>");
                  return;
               }

               String removeName = args[1];
               boolean removed = Client.get().friendManager().remove(removeName);
               if (removed) {
                  ChatUtils.addChatMessage("§c" + removeName + "§r has been removed from friends");
               } else {
                  ChatUtils.addChatMessage("§7" + removeName + " not friends");
               }
               break;
            case "list":
               Set<String> list = Client.get().friendManager().getFriends();
               if (list.isEmpty()) {
                  ChatUtils.addChatMessage("§7Friend list is empty");
               } else {
                  ChatUtils.addChatMessage("§7Friends §8[" + list.size() + "§8]§7:");
                  list.forEach(friend -> ChatUtils.addChatMessage("§a" + friend));
               }
               break;
            default:
               this.showHelp();
         }
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      return SUBCOMMANDS.stream().filter(s -> s.startsWith(subPrefix.toLowerCase())).collect(Collectors.toList());
   }

   private void showHelp() {
      ChatUtils.addChatMessage("§7.friend add/remove §f<nickname> §8| §7.friend list");
   }
}
