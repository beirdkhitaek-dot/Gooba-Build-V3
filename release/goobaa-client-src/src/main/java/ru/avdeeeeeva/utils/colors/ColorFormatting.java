package ru.avdeeeeeva.utils.colors;

import java.util.HashMap;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Formatting;
import net.minecraft.text.Text;
import net.minecraft.text.MutableText;

@Environment(EnvType.CLIENT)
public final class ColorFormatting {
   public static final Pattern PATTERN = Pattern.compile("\\$\\{(rgba|rgb)\\((\\d{1,3}),(\\d{1,3}),(\\d{1,3})(?:,(\\d{1,3}))?\\)}|\\$\\{reset}", 2);
   private static final HashMap<String, String> FORMATS = new HashMap<>();

   public static String get(String input) {
      if (input == null || input.isEmpty()) {
         return input;
      } else if (input.indexOf("${") < 0) {
         return input;
      } else {
         String result = input;

         for (Entry<String, String> format : FORMATS.entrySet()) {
            result = result.replace(format.getKey(), format.getValue());
         }

         return result;
      }
   }

   public static String getColor(int red, int green, int blue) {
      return "${rgb(" + red + "," + green + "," + blue + ")}";
   }

   public static String getColor(int red, int green, int blue, int alpha) {
      return "${rgba(" + red + "," + green + "," + blue + "," + alpha + ")}";
   }

   public static String getColor(int color) {
      return getColor(ColorUtil.red(color), ColorUtil.green(color), ColorUtil.blue(color), ColorUtil.alpha(color));
   }

   public static Text gradient(String message) {
      MutableText text = Text.empty();

      for (int i = 0; i < message.length(); i++) {
         int fade = ColorUtil.fade(i);
         text.append(Text.literal(String.valueOf(message.charAt(i))).styled(style -> style.withColor(fade)));
      }

      return text;
   }

   public static int overColor(int firstColor, int secondColor, float factorPercent) {
      return ColorUtil.overCol(firstColor, secondColor, factorPercent);
   }

   public static String reset() {
      return "${reset}";
   }

   public static String removeFormatting(String text) {
      if (text != null && !text.isEmpty()) {
         return text.indexOf("${") < 0 ? text : PATTERN.matcher(text).replaceAll("");
      } else {
         return text;
      }
   }

   public static String typeRGB() {
      return "rgb";
   }

   public static String typeRGBA() {
      return "rgba";
   }

   public static String replaceColor(String text, int red, int green, int blue) {
      return PATTERN.matcher(text).replaceAll(Matcher.quoteReplacement(getColor(red, green, blue)));
   }

   public static String replaceColor(String text, int red, int green, int blue, int alpha) {
      return PATTERN.matcher(text).replaceAll(Matcher.quoteReplacement(getColor(red, green, blue, alpha)));
   }

   public static ColorFormatting.ColorTag parseTag(String text, int index, int defaultColor) {
      if (text == null || index < 0 || index >= text.length() - 1) {
         return null;
      } else if (text.charAt(index) == '$' && text.charAt(index + 1) == '{') {
         Matcher matcher = PATTERN.matcher(text);
         if (!matcher.find(index) || matcher.start() != index) {
            return null;
         } else if (matcher.group().equalsIgnoreCase(reset())) {
            return new ColorFormatting.ColorTag(defaultColor, matcher.end() - index);
         } else {
            String type = matcher.group(1).toLowerCase();
            int red = clamp255(Integer.parseInt(matcher.group(2)));
            int green = clamp255(Integer.parseInt(matcher.group(3)));
            int blue = clamp255(Integer.parseInt(matcher.group(4)));
            int alpha = type.equals(typeRGBA()) && matcher.group(5) != null ? clamp255(Integer.parseInt(matcher.group(5))) : ColorUtil.alpha(defaultColor);
            return new ColorFormatting.ColorTag(ColorUtil.getColor(red, green, blue, alpha), matcher.end() - index);
         }
      } else {
         return null;
      }
   }

   public static String stripForWidth(String text) {
      return text != null && !text.isEmpty() ? removeFormatting(get(text)) : text;
   }

   private static int clamp255(int value) {
      return Math.max(0, Math.min(255, value));
   }

   private ColorFormatting() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   static {
      FORMATS.put("${black}", Formatting.BLACK.toString());
      FORMATS.put("${dark_blue}", Formatting.DARK_BLUE.toString());
      FORMATS.put("${dark_green}", Formatting.DARK_GREEN.toString());
      FORMATS.put("${dark_aqua}", Formatting.DARK_AQUA.toString());
      FORMATS.put("${dark_red}", Formatting.DARK_RED.toString());
      FORMATS.put("${dark_purple}", Formatting.DARK_PURPLE.toString());
      FORMATS.put("${orange}", Formatting.GOLD.toString());
      FORMATS.put("${gray}", Formatting.GRAY.toString());
      FORMATS.put("${dark_gray}", Formatting.DARK_GRAY.toString());
      FORMATS.put("${blue}", Formatting.BLUE.toString());
      FORMATS.put("${green}", Formatting.GREEN.toString());
      FORMATS.put("${aqua}", Formatting.AQUA.toString());
      FORMATS.put("${red}", Formatting.RED.toString());
      FORMATS.put("${purple}", Formatting.LIGHT_PURPLE.toString());
      FORMATS.put("${yellow}", Formatting.YELLOW.toString());
      FORMATS.put("${avdeeeeeva}", Formatting.WHITE.toString());
      FORMATS.put("${bold}", Formatting.BOLD.toString());
      FORMATS.put("${reset}", Formatting.RESET.toString());
   }

   @Environment(EnvType.CLIENT)
   public record ColorTag(int color, int length) {
   }
}
