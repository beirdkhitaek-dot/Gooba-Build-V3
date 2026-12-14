package ru.avdeeeeeva.utils.math;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class MoneyFmt {
   private MoneyFmt() {
   }

   public static Double parse(String raw) {
      if (raw == null) {
         return null;
      } else {
         String text = raw.trim().replace("$", "").replace(",", "").replace(" ", "");
         if (text.isEmpty()) {
            return null;
         } else {
            double multiplier = 1.0;
            char last = Character.toLowerCase(text.charAt(text.length() - 1));
            if (last == 'k') {
               multiplier = 1000.0;
            } else if (last == 'm') {
               multiplier = 1000000.0;
            } else if (last == 'b') {
               multiplier = 1.0E9;
            }

            if (multiplier != 1.0) {
               text = text.substring(0, text.length() - 1);
            }

            try {
               return Double.parseDouble(text) * multiplier;
            } catch (NumberFormatException var6) {
               return null;
            }
         }
      }
   }

   public static String format(double value) {
      if (value >= 1.0E9) {
         return trim(value / 1.0E9) + "B";
      } else if (value >= 1000000.0) {
         return trim(value / 1000000.0) + "M";
      } else {
         return value >= 1000.0 ? trim(value / 1000.0) + "k" : trim(value);
      }
   }

   private static String trim(double value) {
      if (value == Math.floor(value) && !Double.isInfinite(value)) {
         return Long.toString((long)value);
      } else {
         String text = String.format(Locale.ROOT, "%.2f", value);
         if (text.contains(".")) {
            text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
         }

         return text;
      }
   }
}
