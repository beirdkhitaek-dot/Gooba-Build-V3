package ru.avdeeeeeva.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BlockColorListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BlockListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSettingHud;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.DelimiterSetting;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSettingHud;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.PixelGridSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.module.impl.render.ShaderEsp;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class ConfigManager {
   private static final int DEFAULTS_REV = 6;
   private static final Map<String, Integer> RESET_BLOCK_COLORS = Map.of("Block ESP", 5);
   private static final Map<String, Integer> RESET_SETTINGS = Map.of("Sus Chunk Finder", 1, "Chunk Finder", 1, "Amethyst ESP", 1, "Aim Assist", 3);
   private static final String FORMAT = "x7Qm2";
   private static final String STATE_FORMAT = "p9Lm4V";
   private static final int VERSION = 1;
   private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
   private final Path statePath = FabricLoader.getInstance().getConfigDir().resolve("goobaa").resolve("state.json");
   private String memoryConfig = "";
   private String defaultConfig = "";
   private final Map<String, float[]> dragPositions = new HashMap<>();
   private final Map<String, float[]> defaultDragPositions = new HashMap<>();
   private final Map<String, String> savedConfigs = new LinkedHashMap<>();
   private int tickTimer;
   private volatile boolean dirty;
   private int dirtyTicks;
   private final Map<String, String[]> communityConfigs = new LinkedHashMap<>();
   private static final Map<String, String> RENAMED = Map.of(
      "Hand Shader", "Shader Hands", "HUD", "General HUD", "Friends", "Add Friends", "Gamma", "Full Bright", "Wings", "Digital Wings"
   );

   public void setup() {
      Client.eventHandler().subscribe(this);
   }

   public void init() {
      this.rememberDragPositions();
      this.defaultConfig = this.serialize();
      this.copyDragPositions(this.dragPositions, this.defaultDragPositions);
      if (!this.loadState()) {
         this.autoSave();
      }
   }

   public void markDirty() {
      this.dirty = true;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (this.dirty && ++this.dirtyTicks >= 20) {
         this.dirty = false;
         this.dirtyTicks = 0;
         this.tickTimer = 0;
         this.autoSave();
      }

      if (++this.tickTimer >= 1200) {
         this.tickTimer = 0;
         this.autoSave();
      }
   }

   public synchronized void autoSave() {
      this.rememberDragPositions();
      this.memoryConfig = this.serialize();
      this.saveState();
   }

   public synchronized String exportConfig() {
      this.autoSave();
      return this.memoryConfig;
   }

   public synchronized String snapshot() {
      return this.serialize();
   }

   public synchronized boolean importConfig(String text) {
      if (text != null && !text.isBlank()) {
         try {
            JsonElement parsed = JsonParser.parseString(text.trim());
            if (!parsed.isJsonObject()) {
               return false;
            } else {
               JsonObject root = parsed.getAsJsonObject();
               if (!this.isLoadable(root)) {
                  return false;
               } else {
                  this.rememberDragPositions();
                  this.applyHudLayout(root);
                  this.apply(root.getAsJsonObject("modules"));
                  this.restoreDragPositions();
                  this.memoryConfig = this.serialize();
                  this.saveState();
                  return true;
               }
            }
         } catch (RuntimeException var41) {
            return false;
         }
      } else {
         return false;
      }
   }

   public synchronized Map<String, String> savedConfigs() {
      return new LinkedHashMap<>(this.savedConfigs);
   }

   public synchronized boolean saveNamedConfig(String name, String data) {
      if (name != null && !name.isBlank() && data != null && !data.isBlank()) {
         try {
            JsonElement parsed = JsonParser.parseString(data.trim());
            if (parsed.isJsonObject() && this.isLoadable(parsed.getAsJsonObject())) {
               this.savedConfigs.put(name, GSON.toJson(parsed));
               this.saveState();
               return true;
            }

            return false;
         } catch (RuntimeException var4) {
         }
      }

      return false;
   }

   public synchronized boolean renameNamedConfig(String from, String to) {
      if (from != null && to != null && !to.isBlank() && this.savedConfigs.containsKey(from)) {
         if (from.equals(to)) {
            return true;
         } else if (this.savedConfigs.containsKey(to)) {
            return false;
         } else {
            Map<String, String> renamed = new LinkedHashMap<>();

            for (Entry<String, String> entry : this.savedConfigs.entrySet()) {
               renamed.put(entry.getKey().equals(from) ? to : entry.getKey(), entry.getValue());
            }

            this.savedConfigs.clear();
            this.savedConfigs.putAll(renamed);
            this.saveState();
            return true;
         }
      } else {
         return false;
      }
   }

   public synchronized Map<String, String[]> communityConfigs() {
      return new LinkedHashMap<>(this.communityConfigs);
   }

   public synchronized boolean isPublished(String name) {
      return this.communityConfigs.containsKey(name);
   }

   public synchronized boolean publishConfig(String name, String author) {
      String data = this.savedConfigs.get(name);
      if (data == null) {
         return false;
      } else {
         this.communityConfigs.put(name, new String[]{author == null ? "" : author, data});
         this.saveState();
         return true;
      }
   }

   public synchronized boolean updateNamedConfig(String name) {
      if (name == null || !this.savedConfigs.containsKey(name)) {
         return false;
      } else if (!this.saveNamedConfig(name, this.exportConfig())) {
         return false;
      } else {
         String[] published = this.communityConfigs.get(name);
         if (published != null) {
            this.communityConfigs.put(name, new String[]{published[0], this.savedConfigs.get(name)});
            this.saveState();
         }

         return true;
      }
   }

   public synchronized void unpublishConfig(String name) {
      if (this.communityConfigs.remove(name) != null) {
         this.saveState();
      }
   }

   public synchronized boolean deleteNamedConfig(String name) {
      if (name != null && this.savedConfigs.containsKey(name)) {
         this.savedConfigs.remove(name);
         this.saveState();
         return true;
      } else {
         return false;
      }
   }

   public synchronized void resetToDefaults() {
      if (!this.defaultConfig.isBlank()) {
         JsonObject root = JsonParser.parseString(this.defaultConfig).getAsJsonObject();
         this.apply(root.getAsJsonObject("modules"));
         this.dragPositions.clear();
         this.copyDragPositions(this.defaultDragPositions, this.dragPositions);
         this.restoreDragPositions();
         this.memoryConfig = this.serialize();
         this.saveState();
      }
   }

   private String serialize() {
      JsonObject root = new JsonObject();
      root.addProperty("format", "x7Qm2");
      root.addProperty("version", 1);
      JsonObject modules = new JsonObject();

      for (Module module : Client.get().moduleManager().values()) {
         JsonObject moduleObject = new JsonObject();
         moduleObject.addProperty("enabled", module.isEnabled());
         moduleObject.addProperty("key", module.getKey());
         JsonObject settings = new JsonObject();

         for (Setting<?> setting : module.getSettings()) {
            if (setting != module.keybind && !(setting instanceof DragSetting)) {
               this.serializeSetting(settings, setting);
            }
         }

         moduleObject.add("settings", settings);
         modules.add(module.getName(), moduleObject);
      }

      root.add("modules", modules);
      JsonObject hud = new JsonObject();

      for (Module module : Client.get().moduleManager().values()) {
         for (Setting<?> settingx : module.getSettings()) {
            if (settingx instanceof DragSetting drag && drag.targetPosition.x >= 0.0F && drag.targetPosition.y >= 0.0F) {
               JsonObject value = new JsonObject();
               value.addProperty("x", drag.targetPosition.x);
               value.addProperty("y", drag.targetPosition.y);
               hud.add(module.getName() + "/" + settingx.getName(), value);
            }
         }
      }

      root.add("hud", hud);
      return GSON.toJson(root);
   }

   private void applyHudLayout(JsonObject root) {
      if (root.has("hud") && root.get("hud").isJsonObject()) {
         JsonObject hud = root.getAsJsonObject("hud");

         for (Module module : Client.get().moduleManager().values()) {
            for (Setting<?> setting : module.getSettings()) {
               if (setting instanceof DragSetting) {
                  JsonElement element = hud.get(module.getName() + "/" + setting.getName());
                  if (element != null && element.isJsonObject()) {
                     JsonObject value = element.getAsJsonObject();
                     if (value.has("x") && value.has("y") && this.isFiniteNumber(value.get("x")) && this.isFiniteNumber(value.get("y"))) {
                        this.dragPositions
                           .put(module.getName() + "\u0000" + setting.getName(), new float[]{value.get("x").getAsFloat(), value.get("y").getAsFloat()});
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isValid(JsonObject root) {
      if (root.has("format") && root.get("format").isJsonPrimitive() && "x7Qm2".equals(root.get("format").getAsString())) {
         if (root.has("version") && root.get("version").isJsonPrimitive() && root.get("version").getAsInt() == 1) {
            if (root.has("modules") && root.get("modules").isJsonObject()) {
               JsonObject modules = root.getAsJsonObject("modules");

               for (Module module : Client.get().moduleManager().values()) {
                  if (modules.has(module.getName())) {
                     JsonElement moduleElement = modules.get(module.getName());
                     if (!moduleElement.isJsonObject()) {
                        return false;
                     }

                     JsonObject moduleObject = moduleElement.getAsJsonObject();
                     if (moduleObject.has("enabled") && !this.isBoolean(moduleObject.get("enabled"))) {
                        return false;
                     }

                     if (moduleObject.has("key") && !this.isNumber(moduleObject.get("key"))) {
                        return false;
                     }

                     if (moduleObject.has("settings")) {
                        if (!moduleObject.get("settings").isJsonObject()) {
                           return false;
                        }

                        JsonObject settings = moduleObject.getAsJsonObject("settings");

                        for (Setting<?> setting : module.getSettings()) {
                           if (setting != module.keybind && settings.has(setting.getName()) && !this.isValidSetting(setting, settings.get(setting.getName()))) {
                              return false;
                           }
                        }
                     }
                  }
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean isLoadable(JsonObject root) {
      return root.has("format")
         && root.get("format").isJsonPrimitive()
         && "x7Qm2".equals(root.get("format").getAsString())
         && root.has("modules")
         && root.get("modules").isJsonObject();
   }

   private boolean isValidSetting(Setting<?> setting, JsonElement element) {
      if (setting instanceof DragSetting) {
         if (!element.isJsonObject()) {
            return false;
         } else {
            JsonObject value = element.getAsJsonObject();
            return value.has("x") && value.has("y") && this.isFiniteNumber(value.get("x")) && this.isFiniteNumber(value.get("y"));
         }
      } else if (setting instanceof MultiBooleanSetting multi) {
         if (!element.isJsonObject()) {
            return false;
         } else {
            JsonObject value = element.getAsJsonObject();

            for (BooleanSetting option : multi.getValues()) {
               String key = option.getName().toLowerCase();
               if (value.has(key) && !this.isBoolean(value.get(key))) {
                  return false;
               }
            }

            return true;
         }
      } else if (setting instanceof BlockListSetting) {
         JsonElement ids = element;
         if (element.isJsonObject()) {
            JsonObject data = element.getAsJsonObject();
            if (!data.has("blocks") || !data.has("colors") || !data.get("colors").isJsonObject()) {
               return false;
            }

            ids = data.get("blocks");

            for (Entry<String, JsonElement> entry : data.getAsJsonObject("colors").entrySet()) {
               if (BlockListSetting.normalize(entry.getKey()) == null || !this.isNumber(entry.getValue())) {
                  return false;
               }
            }
         }

         if (!ids.isJsonArray()) {
            return false;
         } else {
            for (JsonElement value : ids.getAsJsonArray()) {
               if (!this.isString(value)) {
                  return false;
               }
            }

            return true;
         }
      } else if (setting instanceof BlockColorListSetting) {
         if (!element.isJsonArray()) {
            return false;
         } else {
            for (JsonElement valuex : element.getAsJsonArray()) {
               if (!valuex.isJsonObject()) {
                  return false;
               }

               JsonObject entryx = valuex.getAsJsonObject();
               if (!entryx.has("block") || !this.isString(entryx.get("block")) || !entryx.has("color") || !this.isNumber(entryx.get("color"))) {
                  return false;
               }
            }

            return true;
         }
      } else if (setting instanceof PixelGridSetting grid) {
         if (element.isJsonArray() && element.getAsJsonArray().size() <= grid.size) {
            for (JsonElement valuex : element.getAsJsonArray()) {
               if (!this.isString(valuex)) {
                  return false;
               }

               String row = valuex.getAsString();
               if (row.length() > grid.size || !row.matches("[01]*")) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      } else if (setting instanceof BooleanSetting || setting instanceof BooleanSettingHud) {
         return this.isBoolean(element);
      } else if (setting instanceof SliderSetting slider) {
         if (!this.isFiniteNumber(element)) {
            return false;
         } else {
            float valuex = element.getAsFloat();
            return valuex >= slider.min && valuex <= slider.max;
         }
      } else if (setting instanceof ModeSetting mode) {
         return this.isAllowedMode(element, mode.values)
            || this.isString(element) && this.isAllowedMode(new JsonPrimitive(mode.resolve(element.getAsString())), mode.values);
      } else if (setting instanceof ModeSettingHud mode) {
         return this.isAllowedMode(element, mode.values);
      } else if (setting instanceof BindSetting || setting instanceof ColorSetting) {
         return this.isNumber(element);
      } else if (setting instanceof StringSetting) {
         return this.isString(element);
      } else {
         return setting instanceof DelimiterSetting ? this.isString(element) : false;
      }
   }

   private boolean isAllowedMode(JsonElement element, List<String> values) {
      if (!this.isString(element)) {
         return false;
      } else {
         String selected = element.getAsString();
         return values.stream().anyMatch(value -> value.equalsIgnoreCase(selected));
      }
   }

   private boolean isBoolean(JsonElement element) {
      return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean();
   }

   private boolean isNumber(JsonElement element) {
      return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
   }

   private boolean isFiniteNumber(JsonElement element) {
      return this.isNumber(element) && Float.isFinite(element.getAsFloat());
   }

   private boolean isString(JsonElement element) {
      return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
   }

   private void apply(JsonObject modules) {
      for (Entry<String, String> rename : RENAMED.entrySet()) {
         String from = rename.getKey().replace(" ", "");
         String to = rename.getValue().replace(" ", "");
         if (modules.has(from) && !modules.has(to)) {
            modules.add(to, modules.get(from));
         }
      }

      for (Module module : Client.get().moduleManager().values()) {
         if (modules.has(module.getName()) && modules.get(module.getName()).isJsonObject()) {
            try {
               JsonObject moduleObject = modules.getAsJsonObject(module.getName());
               if (moduleObject.has("key") && this.isNumber(moduleObject.get("key"))) {
                  module.setKey(moduleObject.get("key").getAsInt());
               }

               if (moduleObject.has("settings") && moduleObject.get("settings").isJsonObject()) {
                  JsonObject settings = moduleObject.getAsJsonObject("settings");

                  for (Setting<?> setting : module.getSettings()) {
                     if (!(setting instanceof DragSetting)
                        && settings.has(setting.getName())
                        && (setting == module.keybind || this.isValidSetting(setting, settings.get(setting.getName())))) {
                        try {
                           this.deserializeSetting(settings, setting);
                        } catch (RuntimeException var10) {
                        }
                     }
                  }
               }
            } catch (RuntimeException var11) {
            }
         }
      }

      for (Module modulex : Client.get().moduleManager().values()) {
         if (modules.has(modulex.getName()) && modules.get(modulex.getName()).isJsonObject()) {
            JsonObject moduleObjectx = modules.getAsJsonObject(modulex.getName());
            if (moduleObjectx.has("enabled") && this.isBoolean(moduleObjectx.get("enabled"))) {
               try {
                  modulex.setEnabled(moduleObjectx.get("enabled").getAsBoolean(), false);
               } catch (RuntimeException var9) {
               }
            }
         }
      }
   }

   private void serializeSetting(JsonObject object, Setting<?> setting) {
      if (setting instanceof DragSetting drag) {
         JsonObject value = new JsonObject();
         value.addProperty("x", drag.position.x);
         value.addProperty("y", drag.position.y);
         object.add(setting.getName(), value);
      } else if (setting instanceof MultiBooleanSetting multi) {
         JsonObject value = new JsonObject();

         for (BooleanSetting option : multi.getValues()) {
            value.addProperty(option.getName().toLowerCase(), option.getValue());
         }

         object.add(setting.getName(), value);
      } else if (setting instanceof BlockListSetting blocks) {
         JsonArray value = new JsonArray();

         for (String id : blocks.getIds()) {
            value.add(id);
         }

         JsonObject data = new JsonObject();
         data.add("blocks", value);
         JsonObject colors = new JsonObject();
         blocks.getColors().forEach((id, color) -> colors.addProperty(id, color.getValue()));
         data.add("colors", colors);
         object.add(setting.getName(), data);
      } else if (setting instanceof BlockColorListSetting blocks) {
         JsonArray value = new JsonArray();

         for (BlockColorListSetting.Entry entry : blocks.getEntries()) {
            JsonObject item = new JsonObject();
            item.addProperty("block", entry.blockId());
            item.addProperty("color", entry.color());
            value.add(item);
         }

         object.add(setting.getName(), value);
      } else if (setting instanceof PixelGridSetting grid) {
         JsonArray var16 = new JsonArray();

         for (String row : grid.toRows()) {
            var16.add(row);
         }

         object.add(setting.getName(), var16);
      } else {
         Object value = setting instanceof BooleanSetting bool ? bool.getRawValue() : setting.getValue();
         if (value instanceof Boolean booleanValue) {
            object.addProperty(setting.getName(), booleanValue);
         } else if (value instanceof Float floatValue) {
            object.addProperty(setting.getName(), floatValue);
         } else if (value instanceof String stringValue) {
            object.addProperty(setting.getName(), stringValue);
         } else if (value instanceof Integer integerValue) {
            object.addProperty(setting.getName(), integerValue);
         }
      }
   }

   private void deserializeSetting(JsonObject object, Setting<?> setting) {
      if (object.has(setting.getName())) {
         JsonElement element = object.get(setting.getName());
         if (setting instanceof DragSetting drag) {
            JsonObject value = element.getAsJsonObject();
            drag.position.set(value.get("x").getAsFloat(), value.get("y").getAsFloat());
            drag.targetPosition.set(drag.position);
         } else if (setting instanceof MultiBooleanSetting multi) {
            JsonObject value = element.getAsJsonObject();

            for (BooleanSetting option : multi.getValues()) {
               String key = option.getName().toLowerCase();
               if (value.has(key)) {
                  option.set(value.get(key).getAsBoolean());
               }
            }
         } else if (setting instanceof BlockListSetting blocks) {
            blocks.getIds().clear();
            blocks.getColors().clear();
            JsonElement ids = element.isJsonObject() ? element.getAsJsonObject().get("blocks") : element;

            for (JsonElement value : ids.getAsJsonArray()) {
               blocks.addId(value.getAsString());
            }

            if (element.isJsonObject()) {
               for (Entry<String, JsonElement> entry : element.getAsJsonObject().getAsJsonObject("colors").entrySet()) {
                  String id = BlockListSetting.normalize(entry.getKey());
                  if (id != null) {
                     blocks.colorSetting(id).set(entry.getValue().getAsInt());
                  }
               }
            }
         } else if (setting instanceof BlockColorListSetting blocks) {
            List<BlockColorListSetting.Entry> entries = new ArrayList<>();

            for (JsonElement value : element.getAsJsonArray()) {
               JsonObject entryx = value.getAsJsonObject();
               entries.add(new BlockColorListSetting.Entry(entryx.get("block").getAsString(), entryx.get("color").getAsInt()));
            }

            blocks.setEntries(entries);
         } else if (setting instanceof PixelGridSetting grid) {
            List<String> rows = new ArrayList<>();

            for (JsonElement value : element.getAsJsonArray()) {
               rows.add(value.getAsString());
            }

            grid.fromRows(rows);
         } else if (setting instanceof BooleanSetting booleanSetting) {
            booleanSetting.set(element.getAsBoolean());
         } else if (setting instanceof BooleanSettingHud booleanSetting) {
            booleanSetting.set(element.getAsBoolean());
         } else if (setting instanceof SliderSetting slider) {
            slider.set(element.getAsFloat());
         } else if (setting instanceof ModeSetting mode) {
            mode.set(element.getAsString());
         } else if (setting instanceof ModeSettingHud mode) {
            mode.set(element.getAsString());
         } else if (setting instanceof BindSetting bind) {
            bind.set(element.getAsInt());
         } else if (setting instanceof ColorSetting color) {
            if (color.getParent() instanceof ShaderEsp && object.has("Color Mode") && "Theme".equals(object.get("Color Mode").getAsString())) {
               color.set(ColorUtil.getClientColor1(1));
            } else {
               color.set(element.getAsInt());
            }
         } else if (setting instanceof StringSetting string) {
            string.set(element.getAsString());
         } else if (setting instanceof DelimiterSetting delimiter) {
            delimiter.set(element.getAsString());
         }
      }
   }

   private void rememberDragPositions() {
      for (Module module : Client.get().moduleManager().values()) {
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof DragSetting drag) {
               this.dragPositions.put(module.getName() + "\u0000" + setting.getName(), new float[]{drag.targetPosition.x, drag.targetPosition.y});
            }
         }
      }
   }

   private void restoreDragPositions() {
      for (Module module : Client.get().moduleManager().values()) {
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof DragSetting drag) {
               float[] position = this.dragPositions.get(module.getName() + "\u0000" + setting.getName());
               if (position != null) {
                  drag.position.set(position[0], position[1]);
                  drag.targetPosition.set(position[0], position[1]);
                  drag.animationX.set(position[0]);
                  drag.animationY.set(position[1]);
               }
            }
         }
      }
   }

   private void copyDragPositions(Map<String, float[]> source, Map<String, float[]> destination) {
      destination.clear();

      for (Entry<String, float[]> entry : source.entrySet()) {
         destination.put(entry.getKey(), new float[]{entry.getValue()[0], entry.getValue()[1]});
      }
   }

   private boolean loadState() {
      if (!Files.isRegularFile(this.statePath)) {
         return false;
      } else {
         try {
            JsonElement parsed = JsonParser.parseString(Files.readString(this.statePath));
            if (!parsed.isJsonObject()) {
               return false;
            } else {
               JsonObject state = parsed.getAsJsonObject();
               if (state.has("format") && "p9Lm4V".equals(state.get("format").getAsString())) {
                  if (state.has("version") && state.get("version").getAsInt() == 1) {
                     this.dragPositions.clear();
                     if (state.has("layout") && state.get("layout").isJsonObject()) {
                        for (Entry<String, JsonElement> entry : state.getAsJsonObject("layout").entrySet()) {
                           if (entry.getValue().isJsonObject()) {
                              JsonObject value = entry.getValue().getAsJsonObject();
                              if (value.has("x") && value.has("y") && this.isFiniteNumber(value.get("x")) && this.isFiniteNumber(value.get("y"))) {
                                 this.dragPositions.put(entry.getKey(), new float[]{value.get("x").getAsFloat(), value.get("y").getAsFloat()});
                              }
                           }
                        }
                     }

                     this.savedConfigs.clear();
                     if (state.has("configs") && state.get("configs").isJsonArray()) {
                        for (JsonElement element : state.getAsJsonArray("configs")) {
                           if (element.isJsonObject()) {
                              JsonObject value = element.getAsJsonObject();
                              if (value.has("name") && this.isString(value.get("name")) && value.has("data") && value.get("data").isJsonObject()) {
                                 JsonObject data = value.getAsJsonObject("data");
                                 if (this.isLoadable(data)) {
                                    this.savedConfigs.put(value.get("name").getAsString(), GSON.toJson(data));
                                 }
                              }
                           }
                        }
                     }

                     this.communityConfigs.clear();
                     if (state.has("community") && state.get("community").isJsonArray()) {
                        for (JsonElement elementx : state.getAsJsonArray("community")) {
                           if (elementx.isJsonObject()) {
                              JsonObject value = elementx.getAsJsonObject();
                              if (value.has("name") && this.isString(value.get("name")) && value.has("data") && value.get("data").isJsonObject()) {
                                 String author = value.has("author") && this.isString(value.get("author")) ? value.get("author").getAsString() : "";
                                 this.communityConfigs.put(value.get("name").getAsString(), new String[]{author, GSON.toJson(value.get("data"))});
                              }
                           }
                        }
                     }

                     if (state.has("active") && state.get("active").isJsonObject() && this.isLoadable(state.getAsJsonObject("active"))) {
                        JsonObject activeModules = state.getAsJsonObject("active").getAsJsonObject("modules");
                        int rev = state.has("defaultsRev") && this.isNumber(state.get("defaultsRev")) ? state.get("defaultsRev").getAsInt() : 0;
                        if (rev < 6) {
                           for (Entry<String, Integer> reset : RESET_SETTINGS.entrySet()) {
                              String name = reset.getKey().replace(" ", "");
                              if (rev < reset.getValue() && activeModules.has(name) && activeModules.get(name).isJsonObject()) {
                                 activeModules.getAsJsonObject(name).remove("settings");
                              }
                           }

                           if (rev < 6 && activeModules.has("Ambience") && activeModules.get("Ambience").isJsonObject()) {
                              JsonObject ambience = activeModules.getAsJsonObject("Ambience");
                              if (ambience.has("settings") && ambience.get("settings").isJsonObject()) {
                                 JsonObject fog = ambience.getAsJsonObject("settings");
                                 if (this.isOld(fog, "Fog Distance Min", 32.0)
                                    && this.isOld(fog, "Fog Distance Max", 64.0)
                                    && this.isOld(fog, "Fog Opacity", 1.0)) {
                                    fog.addProperty("Fog Distance Min", 24.0F);
                                    fog.addProperty("Fog Distance Max", 160.0F);
                                    fog.addProperty("Fog Opacity", 0.55F);
                                 }
                              }
                           }

                           for (Entry<String, Integer> resetx : RESET_BLOCK_COLORS.entrySet()) {
                              String name = resetx.getKey().replace(" ", "");
                              if (rev < resetx.getValue() && activeModules.has(name) && activeModules.get(name).isJsonObject()) {
                                 JsonObject module = activeModules.getAsJsonObject(name);
                                 if (module.has("settings") && module.get("settings").isJsonObject()) {
                                    for (Entry<String, JsonElement> setting : module.getAsJsonObject("settings").entrySet()) {
                                       if (setting.getValue().isJsonObject() && setting.getValue().getAsJsonObject().has("colors")) {
                                          setting.getValue().getAsJsonObject().add("colors", new JsonObject());
                                       }
                                    }
                                 }
                              }
                           }
                        }

                        this.apply(activeModules);
                        if (rev < 6) {
                           this.memoryConfig = this.serialize();
                           this.saveState();
                        }
                     }

                     this.restoreDragPositions();
                     this.memoryConfig = this.serialize();
                     return true;
                  } else {
                     return false;
                  }
               } else {
                  return false;
               }
            }
         } catch (IOException | RuntimeException var11) {
            return false;
         }
      }
   }

   private boolean isOld(JsonObject settings, String name, double old) {
      if (!settings.has(name)) {
         return true;
      } else {
         JsonElement v = settings.get(name);
         return this.isNumber(v) && Math.abs(v.getAsDouble() - old) < 1.0E-4;
      }
   }

   private void saveState() {
      try {
         Files.createDirectories(this.statePath.getParent());
         JsonObject state = new JsonObject();
         state.addProperty("format", "p9Lm4V");
         state.addProperty("version", 1);
         state.addProperty("defaultsRev", 6);
         JsonElement active = JsonParser.parseString(this.memoryConfig.isBlank() ? this.serialize() : this.memoryConfig);
         state.add("active", active);
         JsonObject layout = new JsonObject();

         for (Entry<String, float[]> entry : this.dragPositions.entrySet()) {
            JsonObject value = new JsonObject();
            value.addProperty("x", entry.getValue()[0]);
            value.addProperty("y", entry.getValue()[1]);
            layout.add(entry.getKey(), value);
         }

         state.add("layout", layout);
         JsonArray configs = new JsonArray();

         for (Entry<String, String> entry : this.savedConfigs.entrySet()) {
            JsonObject value = new JsonObject();
            value.addProperty("name", entry.getKey());
            value.add("data", JsonParser.parseString(entry.getValue()));
            configs.add(value);
         }

         state.add("configs", configs);
         JsonArray community = new JsonArray();

         for (Entry<String, String[]> entry : this.communityConfigs.entrySet()) {
            JsonObject value = new JsonObject();
            value.addProperty("name", entry.getKey());
            value.addProperty("author", entry.getValue()[0]);
            value.add("data", JsonParser.parseString(entry.getValue()[1]));
            community.add(value);
         }

         state.add("community", community);
         Files.writeString(this.statePath, GSON.toJson(state));
      } catch (IOException | RuntimeException var9) {
      }
   }

   static {
   }
}
