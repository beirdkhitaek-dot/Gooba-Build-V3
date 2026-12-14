package ru.avdeeeeeva.module.api.settings.impl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;

@Environment(EnvType.CLIENT)
public class RegionKeysSetting extends StringSetting {
   private final String defaults;
   private String parsedFrom;
   private List<RegionKeysSetting.Key> keys = new ArrayList<>();

   public RegionKeysSetting(Module parent, String name, String defaults) {
      super(parent, name, defaults);
      this.defaults = defaults;
   }

   public RegionKeysSetting setVisible(Supplier<Boolean> value) {
      return (RegionKeysSetting)super.setVisible(value);
   }

   public List<RegionKeysSetting.Key> keys() {
      String s = this.getValue();
      if (!s.equals(this.parsedFrom)) {
         this.parsedFrom = s;
         this.keys = parse(s);
      }

      return this.keys;
   }

   public void save() {
      String s = serialize(this.keys);
      this.parsedFrom = s;
      this.set(s);
   }

   public void resetToDefaults() {
      this.set(this.defaults);
   }

   public RegionKeysSetting.Key keyFor(int region) {
      for (RegionKeysSetting.Key k : this.keys()) {
         if (k.regions.contains(region)) {
            return k;
         }
      }

      return null;
   }

   public RegionKeysSetting.Key addKey(String name, int color) {
      RegionKeysSetting.Key k = new RegionKeysSetting.Key(name, color);
      this.keys().add(k);
      this.save();
      return k;
   }

   public static String clean(String name) {
      return name == null ? "" : name.replace("|", "").replace(";", "").replace(",", " ");
   }

   private static List<RegionKeysSetting.Key> parse(String s) {
      List<RegionKeysSetting.Key> out = new ArrayList<>();
      if (s != null && !s.isEmpty()) {
         for (String entry : s.split(";")) {
            String[] p = entry.split("\\|", -1);
            if (p.length >= 2) {
               try {
                  RegionKeysSetting.Key k = new RegionKeysSetting.Key(p[0], (int)Long.parseLong(p[1], 16));
                  if (p.length > 2 && !p[2].isEmpty()) {
                     for (String r : p[2].split(",")) {
                        k.regions.add(Integer.parseInt(r.trim()));
                     }
                  }

                  out.add(k);
               } catch (NumberFormatException var12) {
               }
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static String serialize(List<RegionKeysSetting.Key> keys) {
      StringBuilder sb = new StringBuilder();

      for (RegionKeysSetting.Key k : keys) {
         if (sb.length() > 0) {
            sb.append(';');
         }

         sb.append(clean(k.name)).append('|').append(String.format("%08x", k.color)).append('|');
         boolean first = true;

         for (int r : k.regions) {
            if (!first) {
               sb.append(',');
            }

            sb.append(r);
            first = false;
         }
      }

      return sb.toString();
   }

   public static final class Key {
      public String name;
      public int color;
      public final Set<Integer> regions = new LinkedHashSet<>();

      public Key(String name, int color) {
         this.name = name;
         this.color = color;
      }
   }
}
