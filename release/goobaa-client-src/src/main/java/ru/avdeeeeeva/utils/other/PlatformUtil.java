package ru.avdeeeeeva.utils.other;

import java.io.File;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Detects the host platform. Android is detected when the game runs inside a
 * mobile launcher (PojavLauncher, ZalithLauncher, FCL, ...), where there is no
 * Windows API, no Discord IPC and no AWT font stack.
 */
@Environment(EnvType.CLIENT)
public final class PlatformUtil {
   private static final boolean ANDROID = detectAndroid();
   private static final String RENDERER = detectRenderer();

   private PlatformUtil() {
   }

   private static boolean detectAndroid() {
      try {
         String force = System.getProperty("goobaa.android");
         if (force != null) {
            return Boolean.parseBoolean(force);
         }

         for (String key : System.getenv().keySet()) {
            String k = key.toUpperCase(Locale.ROOT);
            if (k.startsWith("POJAV") || k.startsWith("ZALITH") || k.startsWith("FCL_") || k.startsWith("MOBILEGLUES") || k.equals("LAUNCHER_NAME")) {
               return true;
            }
         }

         String vendor = String.valueOf(System.getProperty("java.vendor", "")).toLowerCase(Locale.ROOT);
         String home = String.valueOf(System.getProperty("java.home", "")).toLowerCase(Locale.ROOT);
         String os = String.valueOf(System.getProperty("os.name", "")).toLowerCase(Locale.ROOT);
         if (vendor.contains("android") || os.contains("android")) {
            return true;
         }

         if (home.contains("pojav") || home.contains("zalith") || home.contains("/data/user/") || home.contains("/data/data/")) {
            return true;
         }

         return new File("/system/build.prop").exists() && !os.contains("windows") && !os.contains("mac");
      } catch (Throwable var4) {
         return false;
      }
   }

   private static String detectRenderer() {
      try {
         String r = System.getenv("POJAV_RENDERER");
         return r == null ? "" : r;
      } catch (Throwable var1) {
         return "";
      }
   }

   /** True when running inside PojavLauncher / ZalithLauncher / FCL on Android. */
   public static boolean isAndroid() {
      return ANDROID;
   }

   public static boolean isWindows() {
      try {
         return String.valueOf(System.getProperty("os.name", "")).toLowerCase(Locale.ROOT).contains("windows");
      } catch (Throwable var0) {
         return false;
      }
   }

   /** Renderer chosen in the Android launcher (gl4es, zink, mobileglues, ...), or an empty string. */
   public static String renderer() {
      return RENDERER;
   }

   /** gl4es only supports old GLSL, so custom core shaders are unreliable there. */
   public static boolean weakGl() {
      String r = RENDERER.toLowerCase(Locale.ROOT);
      return ANDROID && (r.isEmpty() || r.contains("gl4es") || r.contains("holy") || r.contains("virgl"));
   }
}
