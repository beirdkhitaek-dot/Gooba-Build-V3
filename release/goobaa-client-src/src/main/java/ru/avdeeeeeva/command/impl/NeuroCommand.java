package ru.avdeeeeeva.command.impl;

import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.manager.neuro.NeuroManager;
import ru.avdeeeeeva.manager.neuro.NeuroModel;
import ru.avdeeeeeva.utils.math.ChatUtils;

@Environment(EnvType.CLIENT)
public class NeuroCommand extends Command {
   private static final List<String> SUBCOMMANDS = List.of("create", "select", "train", "stop", "list", "delete", "info");

   public NeuroCommand() {
      super("neuro", ".neuro <create|select|train|stop|list|delete|info> [name]", "Neuro-rotation: models and training");
   }

   @Override
   public void execute(String[] args) {
      if (args.length == 0) {
         this.help();
      } else {
         NeuroManager nm = NeuroManager.get();
         String var3 = args[0].toLowerCase();
         switch (var3) {
            case "create":
               if (args.length < 2) {
                  ChatUtils.addChatMessage("§7Usage: §f.neuro create <name>");
                  return;
               }

               if (nm.create(args[1])) {
                  ChatUtils.addChatMessage("§a[Neuro] §7Model §f" + args[1] + "§7 created and selected");
               } else {
                  ChatUtils.addChatMessage("§cModel §f" + args[1] + "§c already exists");
               }
               break;
            case "select":
               if (args.length < 2) {
                  ChatUtils.addChatMessage("§7Usage: §f.neuro select <name>");
                  return;
               }

               if (nm.select(args[1])) {
                  ChatUtils.addChatMessage("§a[Neuro] §7Model selected §f" + args[1]);
               } else {
                  ChatUtils.addChatMessage("§cModel §f" + args[1] + "§c not found");
               }
               break;
            case "train":
               nm.startTrain();
               break;
            case "stop":
               nm.stopTrain();
               break;
            case "delete":
               if (args.length < 2) {
                  ChatUtils.addChatMessage("§7Usage: §f.neuro delete <name>");
                  return;
               }

               if (nm.delete(args[1])) {
                  ChatUtils.addChatMessage("§c[Neuro] §7Model §f" + args[1] + "§7 deleted");
               } else {
                  ChatUtils.addChatMessage("§cModel §f" + args[1] + "§c not found");
               }
               break;
            case "list":
               if (nm.all().isEmpty()) {
                  ChatUtils.addChatMessage("§7No models. §f.neuro create <name>");
                  return;
               }

               ChatUtils.addChatMessage("§7Models §8[" + nm.all().size() + "§8]§7:");
               nm.all().forEach(model -> ChatUtils.addChatMessage((model == nm.getCurrent() ? "§a" : "§f") + model.name + " §7(" + model.samples + ")"));
               break;
            case "info":
               NeuroModel c = nm.getCurrent();
               if (c == null) {
                  ChatUtils.addChatMessage("§7Model not selected");
                  return;
               }

               ChatUtils.addChatMessage(
                  String.format("§a[Neuro] §f%s§7 - samples: §f%d§7, error: §f%s", c.name, c.samples, c.loss < 0.0 ? "—" : String.format("%.4f", c.loss))
               );
               break;
            default:
               this.help();
         }
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      return SUBCOMMANDS.stream().filter(s -> s.startsWith(subPrefix.toLowerCase())).collect(Collectors.toList());
   }

   private void help() {
      ChatUtils.addChatMessage("§7.neuro §fcreate §7<name> §8| §fselect §7<name> §8| §ftrain §8| §fstop §8| §flist §8| §finfo §8| §fdelete §7<name>");
      ChatUtils.addChatMessage("§8Training: §7.neuro create my §8→ §7.neuro train §8→ aim for the dummy §8→ §7.neuro stop");
   }
}
