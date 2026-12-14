package ru.avdeeeeeva.module.api.settings.impl;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;

@Environment(EnvType.CLIENT)
public class PixelCanvasSetting extends StringSetting {
   public final int size;
   public Supplier<Integer> extraColor = () -> -1;
   public Supplier<Float> previewPixel = () -> 1.0F;
   public final int[] defaults;
   private String decodedFrom;
   private int[] decoded;

   public PixelCanvasSetting(Module parent, String name, int size, int[] defaults) {
      super(parent, name, encode(defaults));
      this.size = size;
      this.defaults = (int[])defaults.clone();
   }

   public PixelCanvasSetting setVisible(Supplier<Boolean> value) {
      return (PixelCanvasSetting)super.setVisible(value);
   }

   public int[] cells() {
      String s = this.getValue();
      if (this.decoded == null || !s.equals(this.decodedFrom)) {
         this.decodedFrom = s;
         this.decoded = decode(s, this.size * this.size, this.defaults);
      }

      return this.decoded;
   }

   public void setCells(int[] cells) {
      this.set(encode(cells));
   }

   public static String encode(int[] cells) {
      StringBuilder sb = new StringBuilder(cells.length * 8);

      for (int c : cells) {
         sb.append(String.format("%08x", c));
      }

      return sb.toString();
   }

   private static int[] decode(String s, int n, int[] fallback) {
      if (s != null && s.length() >= n * 8) {
         int[] c = new int[n];

         try {
            for (int i = 0; i < n; i++) {
               c[i] = (int)Long.parseLong(s.substring(i * 8, i * 8 + 8), 16);
            }

            return c;
         } catch (NumberFormatException var5) {
            return (int[])fallback.clone();
         }
      } else {
         return (int[])fallback.clone();
      }
   }
}
