package ru.avdeeeeeva.theme;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class Theme {
   public static final int ACCENT = 0;
   public static final int BACKGROUND = 1;
   public static final int OUTLINE = 2;
   public static final int TEXT = 3;
   public static final int TEXT2 = 4;
   public static final int ELEMENT = 5;
   public static final int SEPARATOR = 6;
   public static final int LIGHT_BG = 7;
   public static final int COLOR_COUNT = 8;
   public static final String[] NAMES = new String[]{
      "Visual color", "Background color", "Stroke", "Light text", "Dark text", "Hood color", "Divider color", "Light background color"
   };
   public static final int OPACITY = 0;
   public static final int BLUR = 1;
   public static final String[] SLIDER_NAMES = new String[]{"Transparency", "Blur strength"};
   public static final float[] SLIDER_MIN = new float[]{0.1F, 0.0F};
   public static final float[] SLIDER_MAX = new float[]{1.0F, 6.0F};
   public static final float[] SLIDER_DEF = new float[]{1.0F, 0.0F};
   public static final float[] SLIDER_STEP = new float[]{0.0F, 1.0F};
   public static final int SHADOW = 0;
   public static final int DISTORTION = 1;
   public static final String[] BOOL_NAMES = new String[]{"Shadow effect", "Distortion effect"};
   public static final boolean[] BOOL_DEF = new boolean[]{false, false};
   public String name;
   public final int[] colors = new int[8];
   public final float[] sliders = new float[2];
   public final boolean[] booleans = new boolean[BOOL_NAMES.length];
   public boolean builtin = false;

   public static int rgb(int r, int g, int b) {
      return 0xFF000000 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
   }

   public Theme(String name) {
      this.name = name;
      this.colors[0] = rgb(92, 160, 245);
      this.colors[1] = rgb(20, 23, 32);
      this.colors[2] = -1;
      this.colors[3] = -1;
      this.colors[4] = -1;
      this.colors[5] = rgb(118, 142, 203);
      this.colors[6] = -1;
      this.colors[7] = -15066592;
      System.arraycopy(SLIDER_DEF, 0, this.sliders, 0, this.sliders.length);
      System.arraycopy(BOOL_DEF, 0, this.booleans, 0, this.booleans.length);
   }

   public int get(int index) {
      return this.colors[index];
   }

   public void set(int index, int argb) {
      this.colors[index] = argb;
   }

   public float getSlider(int index) {
      return clampSlider(index, this.sliders[index]);
   }

   public void setSlider(int index, float value) {
      this.sliders[index] = clampSlider(index, value);
   }

   private static float clampSlider(int index, float value) {
      float step = SLIDER_STEP[index];
      if (step > 0.0F) {
         value = Math.round(value / step) * step;
      }

      if (value < SLIDER_MIN[index]) {
         return SLIDER_MIN[index];
      } else {
         return value > SLIDER_MAX[index] ? SLIDER_MAX[index] : value;
      }
   }

   public boolean getBool(int index) {
      return this.booleans[index];
   }

   public void setBool(int index, boolean value) {
      this.booleans[index] = value;
   }

   public Theme copy(String newName) {
      Theme t = new Theme(newName);
      System.arraycopy(this.colors, 0, t.colors, 0, 8);
      System.arraycopy(this.sliders, 0, t.sliders, 0, this.sliders.length);
      System.arraycopy(this.booleans, 0, t.booleans, 0, this.booleans.length);
      return t;
   }
}
