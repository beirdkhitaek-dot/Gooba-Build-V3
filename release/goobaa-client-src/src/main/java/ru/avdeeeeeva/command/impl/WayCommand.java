package ru.avdeeeeeva.command.impl;

import net.fabricmc.loader.api.FabricLoader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.theme.ThemeColor;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorFormatting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.other.Projection;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class WayCommand extends Command implements IMinecraft {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("goobaa").resolve("waypoints.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final Map<String, WayCommand.Waypoint> waypoints = new ConcurrentHashMap<>();

   public WayCommand() {
      super("way", ".way <add|delete|clear|list>", "Waypoints - markers on coordinates");
      this.load();
      Client.eventHandler().subscribe(this);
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
                  ChatUtils.addChatMessage("§7Usage: §f.way add <name> [x y z]");
                  return;
               }

               String name = args[1];
               Vec3d pos;
               if (args.length >= 5) {
                  try {
                     pos = new Vec3d(Double.parseDouble(args[2]), Double.parseDouble(args[3]), Double.parseDouble(args[4]));
                  } catch (NumberFormatException var11) {
                     ChatUtils.addChatMessage("§cError: incorrect coordinates");
                     return;
                  }
               } else {
                  if (mc.player == null) {
                     ChatUtils.addChatMessage("§cYou are not in the world, enter the coordinates: §f.way add <name> <x> <y> <z>");
                     return;
                  }

                  pos = mc.player.getEntityPos();
               }

               boolean replaced = this.waypoints.put(name.toLowerCase(), new WayCommand.Waypoint(name, pos)) != null;
               this.save();
               ChatUtils.addChatMessage(
                  (replaced ? "§aWaypoint updated: §f" : "§aWaypoint added: §f")
                     + name
                     + " §7("
                     + (int)pos.x
                     + ", "
                     + (int)pos.y
                     + ", "
                     + (int)pos.z
                     + ")"
               );
               break;
            case "delete":
            case "del":
            case "remove":
               if (args.length < 2) {
                  ChatUtils.addChatMessage("§7Usage: §f.way delete <name>");
                  return;
               }

               if (this.waypoints.remove(args[1].toLowerCase()) != null) {
                  this.save();
                  ChatUtils.addChatMessage("§aWaypoint deleted: §f" + args[1]);
               } else {
                  ChatUtils.addChatMessage("§cWaypoint not found: §f" + args[1]);
               }
               break;
            case "clear":
               int count = this.waypoints.size();
               this.waypoints.clear();
               this.save();
               ChatUtils.addChatMessage("§a Waypoints removed: §f" + count);
               break;
            case "list":
               if (this.waypoints.isEmpty()) {
                  ChatUtils.addChatMessage("§7No waypoints");
                  return;
               }

               ChatUtils.addChatMessage("§7Waypoints (§f" + this.waypoints.size() + "§7):");

               for (WayCommand.Waypoint w : this.waypoints.values()) {
                  ChatUtils.addChatMessage(
                     "§8• §f" + w.name() + " §7— §f" + (int)w.pos().x + ", " + (int)w.pos().y + ", " + (int)w.pos().z
                  );
               }
               break;
            default:
               this.showHelp();
         }
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      String lower = subPrefix.toLowerCase();
      if (!lower.startsWith("delete ") && !lower.startsWith("del ") && !lower.startsWith("remove ")) {
         return Stream.of("add", "delete", "clear", "list").filter(s -> s.startsWith(lower)).toList();
      } else {
         String sub = lower.substring(0, lower.indexOf(32));
         String namePart = lower.substring(sub.length() + 1);
         return this.waypoints.values().stream().filter(w -> w.name().toLowerCase().startsWith(namePart)).map(w -> sub + " " + w.name()).toList();
      }
   }

   @EventHandler
   public void onDisplay(EventDisplay e) {
      if (mc.player != null && mc.world != null && !this.waypoints.isEmpty() && !mc.options.hudHidden) {
         Font font = Fonts.sf_medium;
         float fontSize = 8.0F;
         Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();
         float maxRenderDist = Math.max(64, (Integer)mc.options.getViewDistance().getValue() * 16 - 16);

         for (WayCommand.Waypoint w : this.waypoints.values()) {
            float dist = (float)camPos.distanceTo(w.pos());
            Vec3d renderPos = w.pos();
            boolean clamped = dist > maxRenderDist;
            if (clamped) {
               renderPos = camPos.add(w.pos().subtract(camPos).normalize().multiply(maxRenderDist));
            }

            Vec3d screen = Projection.worldSpaceToScreenSpace(renderPos);
            if (!(screen.z <= 0.0) && !(screen.z >= 1.0)) {
               String text = w.name() + " " + ColorFormatting.getColor(ThemeColor.getDarkTextColor(1.0F)) + (int)dist + "m";
               float wr = font.getWidth(text, fontSize) + 10.0F;
               float h = 13.0F;
               float x = (float)screen.x - wr / 2.0F;
               float y = (float)screen.y - h - 6.0F;
               RenderUtil.Blur.blur(x, y, wr, h, 1.0F, 4.0F, ColorUtil.getRectColor(1.0F));
               RenderUtil.Render2D.outline(x, y, wr, h, 0.5F, ThemeColor.getOutlineColor(1.0F), 4.0F);
               font.drawCentered(text, x + wr / 2.0F, y + 1.8F, fontSize, ThemeColor.getTextColor(1.0F));
               if (!clamped) {
                  RenderUtil.Render2D.rect((float)screen.x - 1.5F, (float)screen.y - 1.5F, 3.0F, 3.0F, ColorUtil.getClientColor1(1), 1.5F);
               }
            }
         }
      }
   }

   private void save() {
      JsonArray arr = new JsonArray();

      for (WayCommand.Waypoint w : this.waypoints.values()) {
         JsonObject obj = new JsonObject();
         obj.addProperty("name", w.name());
         obj.addProperty("x", w.pos().x);
         obj.addProperty("y", w.pos().y);
         obj.addProperty("z", w.pos().z);
         arr.add(obj);
      }

      try {
         Files.createDirectories(FILE.getParent());

         try (Writer wtr = new OutputStreamWriter(new FileOutputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(arr, wtr);
         }
      } catch (IOException var7) {
      }
   }

   private void load() {
      if (Files.exists(FILE)) {
         try (Reader r = new InputStreamReader(new FileInputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            JsonArray arr = JsonParser.parseReader(r).getAsJsonArray();
            this.waypoints.clear();

            for (JsonElement el : arr) {
               JsonObject obj = el.getAsJsonObject();
               String name = obj.get("name").getAsString();
               Vec3d pos = new Vec3d(obj.get("x").getAsDouble(), obj.get("y").getAsDouble(), obj.get("z").getAsDouble());
               this.waypoints.put(name.toLowerCase(), new WayCommand.Waypoint(name, pos));
            }
         } catch (Exception var10) {
         }
      }
   }

   private void showHelp() {
      ChatUtils.addChatMessage("§7.way §fadd §7<name> [x y z] §8| §7.way §fdelete §7<name> §8| §7.way §fclear §8| §7.way §flist");
   }

   @Environment(EnvType.CLIENT)
   private record Waypoint(String name, Vec3d pos) {
   }
}
