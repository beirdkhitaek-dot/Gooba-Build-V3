package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class Palette {
   private Palette() {
   }

   public static int soft(int rgb) {
      float r = (rgb >> 16 & 0xFF) / 255.0F;
      float g = (rgb >> 8 & 0xFF) / 255.0F;
      float b = (rgb & 0xFF) / 255.0F;
      float lum = 0.299F * r + 0.587F * g + 0.114F * b;
      r = mix(mix(r, lum, 0.38F), 1.0F, 0.16F) * 0.96F + 0.02F;
      g = mix(mix(g, lum, 0.38F), 1.0F, 0.16F) * 0.96F + 0.01F;
      b = mix(mix(b, lum, 0.38F), 1.0F, 0.16F) * 0.96F + 0.05F;
      return to(r) << 16 | to(g) << 8 | to(b);
   }

   private static float mix(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private static int to(float v) {
      return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
   }
}
