package ru.avdeeeeeva.utils.other;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public final class Prof {
   public static final boolean ON = System.getenv("GOOBAA_PROF") != null;
   private static final Map<String, long[]> SECTIONS = new LinkedHashMap<>();
   private static long frames;

   private Prof() {
   }

   public static long start() {
      return ON ? System.nanoTime() : 0L;
   }

   public static void end(String name, long started) {
      if (ON) {
         long[] s = SECTIONS.computeIfAbsent(name, k -> new long[2]);
         s[0] += System.nanoTime() - started;
         s[1]++;
      }
   }

   public static void frame() {
      if (ON) {
         frames++;
      }
   }

   public static String report() {
      StringBuilder b = new StringBuilder();
      long f = Math.max(1L, frames);

      for (Entry<String, long[]> e : SECTIONS.entrySet()) {
         b.append(e.getKey()).append(' ').append(String.format(Locale.ROOT, "%.2f", e.getValue()[0] / 1000000.0 / f)).append("ms ");
         e.getValue()[0] = 0L;
         e.getValue()[1] = 0L;
      }

      frames = 0L;
      return b.toString();
   }
}
