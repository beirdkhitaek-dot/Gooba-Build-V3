package ru.avdeeeeeva.cosmetic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public final class CosmeticRegistry {
   public static final String HAT = "Hat";
   public static final String WINGS = "Wings";
   public static final String BACKPACK = "Backpack";
   public static final String PET = "Pet";
   public static final String[] TYPES = new String[]{"Hat", "Wings", "Backpack", "Pet"};
   public static final String NONE = "None";
   private static final int MAX_SCAN_INDEX = 256;
   private static final List<CosmeticRegistry.Entry> ENTRIES = load();

   private CosmeticRegistry() {
   }

   public static List<CosmeticRegistry.Entry> entries() {
      return ENTRIES;
   }

   public static List<CosmeticRegistry.Entry> entries(String type) {
      List<CosmeticRegistry.Entry> result = new ArrayList<>();

      for (CosmeticRegistry.Entry entry : ENTRIES) {
         if (entry.type.equals(type)) {
            result.add(entry);
         }
      }

      return result;
   }

   public static String[] names(String type) {
      List<CosmeticRegistry.Entry> typed = entries(type);
      String[] names = new String[typed.size() + 1];
      names[0] = "None";

      for (int i = 0; i < typed.size(); i++) {
         names[i + 1] = typed.get(i).name;
      }

      return names;
   }

   public static CosmeticRegistry.Entry byName(String type, String name) {
      if (name != null && !name.equals("None")) {
         for (CosmeticRegistry.Entry entry : ENTRIES) {
            if (entry.type.equals(type) && entry.name.equals(name)) {
               return entry;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static List<CosmeticRegistry.Entry> load() {
      List<CosmeticRegistry.Entry> entries = new ArrayList<>();
      Set<String> usedNames = new HashSet<>();

      for (int index = 0; index < 256; index++) {
         String path = "/assets/client/cosmetics/cosmetic_" + index + ".json";

         try (InputStream in = CosmeticRegistry.class.getResourceAsStream(path)) {
            if (in != null) {
               JsonObject json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
               if (json.has("model")) {
                  String rawName = json.has("name") ? json.get("name").getAsString() : "Cosmetic " + index;
                  String rawType = json.has("type") ? json.get("type").getAsString() : "";
                  int pos = json.has("pos") ? json.get("pos").getAsInt() : -1;
                  int category = json.has("category") ? json.get("category").getAsInt() : 1;
                  String type = classify(index, rawName, rawType, pos, category);
                  if (type != null) {
                     String name = uniqueName(displayName(rawName), type, usedNames);
                     Identifier texture = Identifier.of("client", "textures/cosmetics/cosmetic_" + index + ".png");
                     Identifier icon = Identifier.of("client", "textures/cosmetic_icons/cosmetic_" + index + ".png");
                     CosmeticModel model = CosmeticModel.fromJson(json, index, texture);
                     if (model != null) {
                        entries.add(new CosmeticRegistry.Entry(index, name, type, texture, icon, model));
                     }
                  }
               }
            }
         } catch (Exception var17) {
         }
      }

      return List.copyOf(entries);
   }

   private static String displayName(String rawName) {
      String name = rawName != null && !rawName.isBlank() ? rawName : "Cosmetic";
      if (name.startsWith("pulse_")) {
         name = name.substring("pulse_".length());
      }

      return name.replace('_', ' ').trim();
   }

   private static String uniqueName(String name, String type, Set<String> used) {
      String candidate = name;
      int suffix = 2;

      while (!used.add(type + "/" + candidate)) {
         candidate = name + " " + suffix++;
      }

      return candidate;
   }

   private static String classify(int index, String name, String rawType, int pos, int category) {
      String explicit = rawType == null ? "" : rawType.trim().toLowerCase(Locale.ROOT);
      if (explicit.equals("cape")) {
         return null;
      } else if (explicit.equals("wings")) {
         return "Wings";
      } else if (explicit.equals("pet")) {
         return "Pet";
      } else if (explicit.equals("hat")) {
         return "Hat";
      } else if (explicit.equals("bodywear")) {
         return "Backpack";
      } else {
         String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
         if (lower.contains("cape")) {
            return null;
         } else if (pos == 2 || lower.contains("hat") || lower.contains("nimb") || lower.contains("mask")) {
            return "Hat";
         } else if (lower.contains("wing")) {
            return "Wings";
         } else {
            return category != 2 && !lower.contains("pet") && !lower.contains("bee") && !lower.contains("radish") ? "Backpack" : "Pet";
         }
      }
   }

   @Environment(EnvType.CLIENT)
   public record Entry(int index, String name, String type, Identifier texture, Identifier icon, CosmeticModel model) {
   }
}
