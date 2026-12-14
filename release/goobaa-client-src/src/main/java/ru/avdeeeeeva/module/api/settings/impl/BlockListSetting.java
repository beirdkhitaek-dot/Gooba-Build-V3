package ru.avdeeeeeva.module.api.settings.impl;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.ItemStack;
import net.minecraft.block.Block;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import ru.avdeeeeeva.mixin.SpriteContentsAccessor;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.utils.render.ItemRender;

@Environment(EnvType.CLIENT)
public class BlockListSetting extends Setting<List<String>> implements ListInputSetting {
   public String input = "";
   private final List<String> allowedIds;
   private final Map<String, ColorSetting> colors = new LinkedHashMap<>();
   private final Map<String, Integer> defaultColors = new HashMap<>();
   private static List<String> ALL_IDS;
   private static String[] SEARCH_KEYS;
   private static final Map<String, String> DISPLAY = new HashMap<>();
   private static final Map<String, Integer> SWATCH = new HashMap<>();

   public BlockListSetting(Module parent, String name) {
      super(parent, name, new ArrayList<>());
      this.allowedIds = null;
   }

   public BlockListSetting(Module parent, String name, Collection<String> allowed, Collection<String> defaults) {
      super(parent, name, new ArrayList<>());
      List<String> normalizedAllowed = new ArrayList<>();

      for (String raw : allowed) {
         String id = normalize(raw);
         if (id != null && !normalizedAllowed.contains(id)) {
            normalizedAllowed.add(id);
         }
      }

      this.allowedIds = Collections.unmodifiableList(normalizedAllowed);

      for (String rawx : defaults) {
         this.addId(rawx);
      }
   }

   public ColorSetting colorSetting(String id) {
      return this.colors.computeIfAbsent(id, key -> new ColorSetting(displayName(key), this.defaultColor(key)));
   }

   public BlockListSetting defaultColor(String id, int color) {
      this.defaultColors.put(id, color);
      return this;
   }

   private int defaultColor(String id) {
      Integer color = this.defaultColors.get(id);
      return color != null ? color : swatchColor(id);
   }

   public int getColor(String id) {
      ColorSetting color = this.colors.get(id);
      return color == null ? this.defaultColor(id) : color.getValue();
   }

   public Map<String, ColorSetting> getColors() {
      return this.colors;
   }

   public List<String> getIds() {
      return this.getValue();
   }

   public boolean addId(String raw) {
      String id = normalize(raw);
      if (id != null && !this.getValue().contains(id) && (this.allowedIds == null || this.allowedIds.contains(id))) {
         this.getValue().add(id);
         return true;
      } else {
         return false;
      }
   }

   public boolean addCurrentInput() {
      if (this.addId(this.input)) {
         this.input = "";
         return true;
      } else {
         return false;
      }
   }

   public void remove(String id) {
      this.getValue().remove(id);
   }

   public Set<Block> resolveBlocks() {
      Set<Block> blocks = new HashSet<>();

      for (String id : this.getValue()) {
         Identifier ident = Identifier.tryParse(id);
         if (ident != null) {
            Registries.BLOCK.getOptionalValue(ident).ifPresent(blocks::add);
         }
      }

      return blocks;
   }

   public static String normalize(String raw) {
      if (raw == null) {
         return null;
      } else {
         String s = raw.trim().toLowerCase();
         if (s.isEmpty()) {
            return null;
         } else {
            if (!s.contains(":")) {
               s = "minecraft:" + s;
            }

            Identifier id = Identifier.tryParse(s);
            return id != null && Registries.BLOCK.containsId(id) ? s : null;
         }
      }
   }

   public static String shortName(String id) {
      int i = id.indexOf(58);
      return i >= 0 ? id.substring(i + 1) : id;
   }

   private static void buildCache() {
      List<String> ids = new ArrayList<>();

      try {
         for (Identifier id : Registries.BLOCK.getIds()) {
            ids.add(id.toString());
         }
      } catch (Exception var7) {
      }

      ids.sort((first, second) -> {
         try {
            return computeDisplayName(first).compareToIgnoreCase(computeDisplayName(second));
         } catch (Exception var3x) {
            return first.compareTo(second);
         }
      });
      String[] keys = new String[ids.size()];

      for (int i = 0; i < ids.size(); i++) {
         String id = ids.get(i);

         String name;
         try {
            name = computeDisplayName(id);
         } catch (Exception var6) {
            name = shortName(id);
         }

         DISPLAY.put(id, name);
         keys[i] = (shortName(id) + " " + name + " " + id).toLowerCase();
      }

      SEARCH_KEYS = keys;
      ALL_IDS = ids;
   }

   public static List<String> allIds() {
      if (ALL_IDS == null) {
         buildCache();
      }

      return ALL_IDS;
   }

   public static List<String> search(String query) {
      if (ALL_IDS == null) {
         buildCache();
      }

      String q = query == null ? "" : query.trim().toLowerCase();
      if (q.isEmpty()) {
         return ALL_IDS;
      } else {
         List<String> out = new ArrayList<>();

         for (int i = 0; i < ALL_IDS.size(); i++) {
            if (SEARCH_KEYS[i].contains(q)) {
               out.add(ALL_IDS.get(i));
            }
         }

         return out;
      }
   }

   public boolean isRestricted() {
      return this.allowedIds != null;
   }

   public List<String> availableIds() {
      return this.allowedIds == null ? allIds() : this.allowedIds;
   }

   public List<String> searchAvailable(String query) {
      String q = query == null ? "" : query.trim().toLowerCase();
      if (q.isEmpty()) {
         return this.availableIds();
      } else {
         List<String> out = new ArrayList<>();

         for (String id : this.availableIds()) {
            String key = (shortName(id) + " " + displayName(id) + " " + id).toLowerCase();
            if (key.contains(q)) {
               out.add(id);
            }
         }

         return out;
      }
   }

   public static String displayName(String id) {
      return DISPLAY.computeIfAbsent(id, BlockListSetting::computeDisplayName);
   }

   public static int swatchColor(String id) {
      return SWATCH.computeIfAbsent(id, BlockListSetting::computeSwatch);
   }

   private static String computeDisplayName(String id) {
      Identifier ident = Identifier.tryParse(id);
      if (ident != null) {
         Optional<Block> block = Registries.BLOCK.getOptionalValue(ident);
         if (block.isPresent()) {
            return block.get().getName().getString();
         }
      }

      return shortName(id);
   }

   private static int computeSwatch(String id) {
      Identifier ident = Identifier.tryParse(id);
      if (ident != null) {
         Optional<Block> block = Registries.BLOCK.getOptionalValue(ident);
         if (block.isPresent()) {
            int fallback = block.get().getDefaultMapColor().color;
            ItemStack stack = new ItemStack(block.get().asItem());
            Sprite sprite = ItemRender.getSpriteForStack(stack);
            if (sprite != null) {
               NativeImage[] images = ((SpriteContentsAccessor)sprite.getContents()).goobaa$getMipmapLevelsImages();
               if (images != null && images.length > 0 && images[0] != null) {
                  int sampled = representativeColor(images[0]);
                  if (sampled != 0) {
                     return sampled;
                  }
               }
            }

            if (fallback != 0) {
               return 0xFF000000 | fallback & 16777215;
            }
         }
      }

      return -11184811;
   }

   private static int representativeColor(NativeImage image) {
      float maximumSaturation = 0.0F;

      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            int color = image.getColorArgb(x, y);
            if (color >>> 24 >= 32) {
               float[] hsb = Color.RGBtoHSB(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, null);
               maximumSaturation = Math.max(maximumSaturation, hsb[1]);
            }
         }
      }

      boolean colorful = maximumSaturation >= 0.18F;
      float threshold = Math.max(0.12F, maximumSaturation * 0.55F);
      double red = 0.0;
      double green = 0.0;
      double blue = 0.0;
      double total = 0.0;

      for (int y = 0; y < image.getHeight(); y++) {
         for (int xx = 0; xx < image.getWidth(); xx++) {
            int color = image.getColorArgb(xx, y);
            int alpha = color >>> 24;
            if (alpha >= 32) {
               int r = color >> 16 & 0xFF;
               int g = color >> 8 & 0xFF;
               int b = color & 0xFF;
               float[] hsb = Color.RGBtoHSB(r, g, b, null);
               if (!colorful || !(hsb[1] < threshold)) {
                  double weight = alpha / 255.0;
                  if (colorful) {
                     weight *= (0.35 + hsb[1] * hsb[1] * 4.0) * (0.65 + hsb[2] * 0.35);
                  }

                  red += r * weight;
                  green += g * weight;
                  blue += b * weight;
                  total += weight;
               }
            }
         }
      }

      if (total <= 0.0) {
         return 0;
      } else {
         int r = Math.max(0, Math.min(255, (int)Math.round(red / total)));
         int g = Math.max(0, Math.min(255, (int)Math.round(green / total)));
         int b = Math.max(0, Math.min(255, (int)Math.round(blue / total)));
         return 0xFF000000 | r << 16 | g << 8 | b;
      }
   }

   @Override
   public String getInput() {
      return this.input;
   }

   @Override
   public void setInput(String value) {
      this.input = value == null ? "" : value;
   }

   @Override
   public boolean submitInput() {
      return this.addCurrentInput();
   }

   @Override
   public String inputHint() {
      return "Search block";
   }

   public BlockListSetting setVisible(Supplier<Boolean> value) {
      return (BlockListSetting)super.setVisible(value);
   }
}
