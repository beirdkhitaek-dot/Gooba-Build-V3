package ru.avdeeeeeva.module.impl.render.inspect;

public final class KnifeGpuAccess {
   private KnifeGpuAccess() {
   }

   public static long patternKey() {
      return CsgoKnifePattern.shownKey();
   }

   public static int pattern(int look, int seed, float u, float x, float y) {
      return CsgoKnifeMesh.pattern(look, seed, u, x, y);
   }

   public static int tilePattern(int look, int colour, float u, float x, float y) {
      return CsgoKnifeMesh.pattern(look, 0, u, x, y, colour, false);
   }

   public static int tileColour(int colourIndex, int custom) {
      return colourIndex == 8 ? custom | 0xFF000000 : (colourIndex >= 9 ? WeaponInspect.WHOLE_KNIFE[Math.min(2, colourIndex - 9)] : 0);
   }

   public static void flush() {
      KnifeGpu.flush();
   }
}
