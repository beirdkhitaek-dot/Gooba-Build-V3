package ru.avdeeeeeva.utils.math;

import java.security.SecureRandom;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class MathUtil implements IMinecraft {
   private static final double[] TRIG_TABLE = new double[65536];
   private static float[] lastSmoothRandom;
   private static float[] lastSmoothTarget;
   private static long lastSmoothTime = 0L;
   public static double PI2 = Math.PI * 2;
   private static final Random RANDOM = new Random();
   public static final Matrix4f lastProjMat = new Matrix4f();
   public static final Matrix4f lastModMat = new Matrix4f();
   public static final Matrix4f lastWorldSpaceMatrix = new Matrix4f();

   public static int floorNearestMulN(int x, int n) {
      return n * (int)Math.floor((double)x / n);
   }

   public static double deltaTime() {
      return mc.getCurrentFps() > 0 ? 1.0 / mc.getCurrentFps() : 1.0;
   }

   public static float invertScaleValue(float value, float minInput, float maxInput, float minOutput, float maxOutput) {
      if (maxInput - minInput == 0.0F) {
         throw new IllegalArgumentException("Диапазон входных значений не может быть равен нулю.");
      } else {
         float scaledValue = (maxInput - value) / (maxInput - minInput) * (maxOutput - minOutput) + minOutput;
         return Math.max(minOutput, Math.min(maxOutput, scaledValue));
      }
   }

   public static float smoothRandom(float min, float max, float smoothness) {
      if (lastSmoothRandom == null) {
         lastSmoothRandom = new float[]{(min + max) / 2.0F};
         lastSmoothTarget = new float[]{randomValue(min, max)};
      }

      long currentTime = System.currentTimeMillis();
      if (currentTime - lastSmoothTime > 250.0 + Math.random() * 300.0) {
         lastSmoothTarget[0] = randomValue(min, max);
         lastSmoothTime = currentTime;
      }

      lastSmoothRandom[0] = lastSmoothRandom[0] + (lastSmoothTarget[0] - lastSmoothRandom[0]) * smoothness;
      return lastSmoothRandom[0];
   }

   public static Vec3d cosSin(int i, int size, double width) {
      int index = Math.min(i, size);
      float cos = (float)(Math.cos(index * PI2 / size) * width);
      float sin = (float)(-Math.sin(index * PI2 / size) * width);
      return new Vec3d(cos, 0.0, sin);
   }

   public static float wrapLerp(float step, float input, float target) {
      return input + step * MathHelper.wrapDegrees(target - input);
   }

   public static double easeInOutQuadWave(double value) {
      value = (value > 0.5 ? 1.0 - value : value) * 2.0;
      value = value < 0.5 ? 2.0 * value * value : 1.0 - Math.pow(-2.0 * value + 2.0, 2.0) / 2.0;
      return value > 1.0 ? 1.0 : (value < 0.0 ? 0.0 : value);
   }

   public static float wrapAngleTo180_float(float p_76142_0_) {
      if ((p_76142_0_ = p_76142_0_ % 360.0F) >= 180.0F) {
         p_76142_0_ -= 360.0F;
      }

      if (p_76142_0_ < -180.0F) {
         p_76142_0_ += 360.0F;
      }

      return p_76142_0_;
   }

   public static double sin(double radians) {
      int index = (int)(radians * 10430.378350470453) & 65535;
      return TRIG_TABLE[index];
   }

   public static double cos(double radians) {
      int index = (int)(radians * 10430.378350470453 + 16384.0) & 65535;
      return TRIG_TABLE[index];
   }

   public static float random1(float min, float max) {
      return (float)(Math.random() * (max - min) + min);
   }

   public static float random(double min, double max) {
      return (float)(min + (max - min) * Math.random());
   }

   public static float randomSin(double min, double max, double time) {
      return (float)(Math.sin(System.currentTimeMillis() / time) * randomLerp((float)min, (float)max));
   }

   public static float randomCos(double min, double max, double time) {
      return (float)(Math.cos(System.currentTimeMillis() / time) * randomLerp((float)min, (float)max));
   }

   public static float randomGaussian(double min, double max) {
      double mean = (min + max) * 0.5;
      double deviation = (max - min) / 6.0;
      double value = mean + RANDOM.nextGaussian() * deviation;
      return (float)Math.max(min, Math.min(max, value));
   }

   public static float randomGaussianSmooth(double min, double max, double time) {
      double mean = (min + max) * 0.5;
      double deviation = (max - min) / 6.0;
      double noise = RANDOM.nextGaussian() * deviation;
      double smooth = Math.sin(System.currentTimeMillis() / time);
      double value = mean + noise * smooth;
      return (float)Math.max(min, Math.min(max, value));
   }

   public static double lerp(double delta, double start, double end) {
      return start + delta * (end - start);
   }

   public static float lerp(float delta, float start, float end) {
      return start + delta * (end - start);
   }

   public static float fast(float end, float start, float multiple) {
      return (1.0F - MathHelper.clamp((float)(deltaTime() * multiple), 0.0F, 1.0F)) * end
         + MathHelper.clamp((float)(deltaTime() * multiple), 0.0F, 1.0F) * start;
   }

   public static double clamps(double min, double max, double value) {
      return Math.max(min, Math.min(max, value));
   }

   public static float randomLerp(float min, float max) {
      return Interpolator.lerp(max, min, new SecureRandom().nextFloat());
   }

   public static double getRandomNumberBetween(double min, double max) {
      return Math.random() * (max - min) + min;
   }

   public static float interpolate(double oldValue, double newValue, double interpolationValue) {
      return (float)(oldValue + (newValue - oldValue) * interpolationValue);
   }

   public static Vec3d interpolate(Vec3d prevPos, Vec3d pos) {
      return new Vec3d(
         interpolate(prevPos.x, pos.x), interpolate(prevPos.y, pos.y), interpolate(prevPos.z, pos.z)
      );
   }

   public static double interpolate(double prev, double orig) {
      return lerp((double)mc.getRenderTickCounter().getTickProgress(false), prev, orig);
   }

   public static double clamp(double value, double min, double max) {
      return Math.max(min, Math.min(max, value));
   }

   public static float clamp(float value, float min, float max) {
      if (value < min) {
         return min;
      } else {
         return value > max ? max : value;
      }
   }

   public static int randomInt(int min, int max) {
      return min + (int)(Math.random() * (max - min + 1));
   }

   public static double randomValue(double min, double max) {
      validateRange(min, max);
      return min + ThreadLocalRandom.current().nextDouble() * (max - min);
   }

   public static float randomValue(float min, float max) {
      validateRange(min, max);
      return min + ThreadLocalRandom.current().nextFloat() * (max - min);
   }

   private static void validateRange(double min, double max) {
      if (max < min) {
         throw new IllegalArgumentException("max cannot be less than min.");
      }
   }

   public static float textScrolling(float textWidth) {
      int speed = 6000;
      return (float)MathHelper.clamp(System.currentTimeMillis() % speed * Math.PI / speed, 0.0, 1.0) * textWidth;
   }

   public static int clampMin(int value, int min) {
      return value < min ? min : value;
   }

   public static float clampMin(float value, float min) {
      return value < min ? min : value;
   }

   public static double clampMin(double value, double min) {
      return value < min ? min : value;
   }

   public static boolean isInRegion(int mouseX, int mouseY, float x, float y, float width, float height) {
      return mouseX >= x && mouseY >= y && mouseX <= x + width && mouseY <= y + height;
   }

   public static boolean isHovered(float mouseX, float mouseY, float x, float y, float width, float height) {
      return mouseX > x && mouseX < x + width && mouseY > y && mouseY < y + height;
   }

   public static float step(float value, float step) {
      return Math.round(value / step) * step;
   }

   public static double round(double value, int increment) {
      double num = Math.pow(10.0, increment);
      return Math.round(value * num) / num;
   }

   public static float round(float value, int decimals) {
      float multiplier = (float)Math.pow(10.0, decimals);
      return Math.round(value * multiplier) / multiplier;
   }

   public static float round(float value, float increment) {
      return Math.round(value / increment) * increment;
   }

   public static double getScaleFactor() {
      return mc.getWindow().getScaleFactor();
   }

   private MathUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   static {
      for (int i = 0; i < 65536; i++) {
         TRIG_TABLE[i] = Math.sin(i * (Math.PI * 2) / 65536.0);
      }
   }
}
