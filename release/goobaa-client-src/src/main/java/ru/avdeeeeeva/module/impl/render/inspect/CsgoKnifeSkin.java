package ru.avdeeeeeva.module.impl.render.inspect;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class CsgoKnifeSkin {
   static final String NONE = "None";
   static final String BUTTERFLY = "Butterfly";
   static final String KARAMBIT = "Karambit";
   static final String KATANA = "Katana";
   static final int MAX_STREAKS = 2;
   private static final Vector3f ARM_BEHIND = new Vector3f(0.0F, -0.05F, -0.1F);
   public static Vector3f BUTTERFLY_HANDLE = new Vector3f(-0.35F, -0.9F, 0.25F).normalize();
   public static Vector3f BUTTERFLY_BLADE = new Vector3f(0.72F, 0.66F, -0.1F).normalize();
   public static Vector3f BUTTERFLY_FREE = new Vector3f(-0.96F, -0.08F, 0.2F).normalize();
   public static Vector3f BUTTERFLY_FIST = new Vector3f(-0.25F, 0.08F, -0.4F);
   public static Vector3f BUTTERFLY_ARM = new Vector3f(0.72F, -0.66F, 0.1F);
   public static Vector3f BUTTERFLY_ARM_OFFSET = new Vector3f(0.03F, -0.05F, -0.12F);
   public static float BUTTERFLY_ARM_WIDTH = 1.0F;
   private static final Vector3f BUTTERFLY_ARM_EDGE = new Vector3f(0.94F, -0.32F, 0.1F).normalize();
   public static float BUTTERFLY_VOXEL = 0.018F;
   public static Vector3f KARAMBIT_FIST = new Vector3f(-0.077F, 0.6796F, -0.3822F);
   public static Vector3f KARAMBIT_AXIS = new Vector3f(-0.4866F, -0.8372F, 0.2498F);
   public static Vector3f KARAMBIT_SPINE = new Vector3f(0.4573F, -0.4877F, -0.7437F);
   public static Vector3f KARAMBIT_ARM = new Vector3f(0.0517F, -0.8092F, 0.5853F);
   public static float KARAMBIT_VOXEL = 0.0191F;
   public static float KARAMBIT_GRIP = -4.0F;
   public static float KARAMBIT_ARM_WIDTH = 1.3F;
   public static Vector3f KARAMBIT_ARM_OFFSET = new Vector3f(-0.0424F, -0.0361F, -0.0136F);
   private boolean butterflyRoll;
   private static final Vector3f BUTTERFLY_BEHIND = new Vector3f(0.35F, -0.15F, -1.0F).normalize();
   private static final float TOSS_SCALE = 0.5F;
   private static final Vector3f FOREARM_BIAS = new Vector3f(0.3F, -0.3F, 0.9F).normalize();
   private static final Vector3f OFF_FOREARM = new Vector3f(0.4F, -0.85F, 0.35F).normalize();
   private static final Vector3f OFF_AWAY = new Vector3f(-0.3F, -0.75F, 0.1F);
   private static final float WIPE_LIFT = 3.0F;
   private static final float WIPE_TAIL = 16.0F;
   private static final Vector3f IDLE_OFF_HAND = new Vector3f(-0.84F, 0.15F, 0.02F);
   private static final Vector3f SCABBARD_FALL = new Vector3f(-0.3F, -0.9F, 0.25F);
   private static final float SCABBARD_TURN = (float) (Math.PI * 2.0 / 9.0);
   private static final float[][] BUTTERFLY_INSPECT = new float[][]{
      {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.058824F, 0.0F, 0.015F, 0.0F, 8.0F, 0.0F, 12.0F, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, 0.0F},
      {0.117647F, 0.0F, 0.014F, 0.0F, 14.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.0F, -10.0F, 0.0F, 0.0F},
      {0.147059F, 0.0F, 0.006F, 0.0F, -8.0F, 5.0F, -70.0F, 0.0F, 0.0F, 0.0F, 15.0F, 0.0F, 0.0F},
      {0.176471F, 0.0F, 0.015F, 0.0F, 10.0F, -3.0F, -140.0F, 0.0F, 0.0F, 0.0F, -30.0F, 0.0F, 0.0F},
      {0.205882F, 0.0F, 0.007F, 0.0F, -12.0F, 6.0F, -220.0F, 0.0F, 0.0F, 0.0F, 25.0F, 0.0F, 0.0F},
      {0.235294F, 0.0F, 0.014F, 0.0F, 9.0F, -4.0F, -268.0F, 0.0F, 0.0F, 0.0F, -33.0F, 0.0F, 0.0F},
      {0.264706F, 0.0F, 0.01F, 0.0F, 16.0F, -6.0F, -295.0F, 0.0F, 0.0F, 0.0F, -31.0F, 0.0F, 0.0F},
      {0.294118F, 0.0F, 0.014F, 0.0F, 14.0F, -4.0F, -360.0F, 0.0F, 0.0F, 0.0F, -7.0F, 0.0F, 0.0F},
      {0.323529F, 0.0F, 0.006F, 0.0F, -8.0F, 5.0F, -430.0F, 0.0F, 0.0F, 0.0F, 15.0F, 0.0F, 0.0F},
      {0.352941F, 0.0F, 0.015F, 0.0F, 10.0F, -3.0F, -500.0F, 0.0F, 0.0F, 0.0F, -30.0F, 0.0F, 0.0F},
      {0.382353F, 0.0F, 0.007F, 0.0F, -12.0F, 6.0F, -580.0F, 0.0F, 0.0F, 0.0F, 25.0F, 0.0F, 0.0F},
      {0.411765F, 0.0F, 0.014F, 0.0F, 9.0F, -4.0F, -628.0F, 0.0F, 0.0F, 0.0F, -33.0F, 0.0F, 0.0F},
      {0.441176F, 0.0F, 0.01F, 0.0F, 16.0F, -6.0F, -655.0F, 0.0F, 0.0F, 0.0F, -31.0F, 0.0F, 0.0F},
      {0.470588F, 0.0F, 0.014F, 0.0F, 14.0F, -4.0F, -720.0F, 0.0F, 0.0F, 0.0F, -7.0F, 0.0F, 0.0F},
      {0.5F, 0.0F, 0.006F, 0.0F, -8.0F, 5.0F, -790.0F, 0.0F, 0.0F, 0.0F, 15.0F, 0.0F, 0.0F},
      {0.529412F, 0.0F, 0.015F, 0.0F, 10.0F, -3.0F, -860.0F, 0.0F, 0.0F, 0.0F, -30.0F, 0.0F, 0.0F},
      {0.558824F, 0.0F, 0.007F, 0.0F, -12.0F, 6.0F, -940.0F, 0.0F, 0.0F, 0.0F, 25.0F, 0.0F, 0.0F},
      {0.588235F, 0.0F, 0.014F, 0.0F, 9.0F, -4.0F, -988.0F, 0.0F, 0.0F, 0.0F, -33.0F, 0.0F, 0.0F},
      {0.602941F, -0.0044F, 0.008F, 0.0F, 0.0F, 0.0F, -1020.0F, 0.0F, 0.0F, 0.0F, -18.0F, 0.0F, 0.0F},
      {0.617647F, -0.0484F, -0.014F, 0.0F, 0.0F, 0.0F, -1065.0F, 0.0F, 0.0F, 0.0F, -16.0F, 0.0F, 0.0F},
      {0.632353F, -0.067467F, -0.068F, 0.0F, 40.0F, 0.0F, -1075.0F, 0.0F, 0.0F, 0.0F, -23.0F, 0.0F, 0.0F},
      {0.647059F, -0.077733F, -0.076F, 0.0F, 70.0F, 0.0F, -1089.0F, 0.0F, 0.0F, 0.0F, -33.2F, 0.0F, 0.0F},
      {0.676471F, -0.112933F, -0.1F, 0.0F, 75.0F, 0.0F, -1111.0F, 0.0F, 0.0F, 0.0F, -33.2F, 0.0F, 0.0F},
      {0.705882F, -0.121733F, -0.144F, 0.0F, 75.0F, 0.0F, -1122.0F, 0.0F, 0.0F, 0.0F, -33.2F, 0.0F, 0.0F},
      {0.735294F, -0.132F, -0.16F, 0.0F, 75.0F, 0.0F, -1118.0F, 0.0F, 0.0F, 0.0F, -33.2F, 0.0F, 0.0F},
      {0.764706F, -0.112933F, -0.1F, 0.0F, 50.0F, 0.0F, -1111.0F, 0.0F, 0.0F, 0.0F, -33.2F, 0.0F, 0.0F},
      {0.794118F, -0.0836F, -0.054F, 0.0F, 0.0F, 0.0F, -1099.0F, 0.0F, 0.0F, 0.0F, -33.2F, 0.0F, 0.0F},
      {0.823529F, -0.0308F, -0.03F, 0.0F, 0.0F, 0.0F, -1087.0F, 0.0F, 0.0F, 0.0F, -18.0F, 0.0F, 0.0F},
      {0.852941F, -0.023467F, 0.008F, 0.0F, 0.0F, 0.0F, -1084.0F, 0.0F, 0.0F, 0.0F, -8.0F, 0.166667F, 0.0F},
      {0.882353F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1080.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.333333F, 0.0F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1080.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F}
   };
   private static final float[][] BUTTERFLY_DEPLOY = new float[][]{
      {0.0F, 0.02F, -0.14F, 0.02F, 0.0F, -30.0F, -20.0F, 0.0F, 0.0F, 180.0F, 0.0F, 0.0F, 10.0F},
      {0.3F, 0.01F, -0.04F, 0.01F, 0.0F, -10.0F, -10.0F, 0.0F, 0.0F, 220.0F, 100.0F, 0.0F, 10.0F},
      {0.62F, 0.0F, 0.01F, 0.0F, 0.0F, 4.0F, 6.0F, 0.0F, 0.0F, 350.0F, 340.0F, 0.0F, 3.0F},
      {0.8F, 0.0F, 0.0F, 0.0F, 0.0F, -2.0F, -2.0F, 0.0F, 0.0F, 365.0F, 368.0F, 0.0F, 0.0F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 360.0F, 360.0F, 0.0F, 0.0F}
   };
   private static final float[][] KARAMBIT_INSPECT = new float[][]{
      {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.1F, -0.01F, 0.03F, 0.01F, -20.0F, 1.0F, -8.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.18F, -0.015F, 0.04F, 0.015F, -32.0F, 2.0F, -13.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.36F, -0.015F, 0.042F, 0.015F, -35.0F, 2.0F, -12.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.46F, -0.01F, 0.035F, 0.01F, 18.0F, 7.0F, -2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.53F, -0.005F, 0.03F, 0.01F, 30.0F, 9.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.56F, -0.005F, 0.03F, 0.01F, 31.0F, 9.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.66F, -0.005F, 0.032F, 0.01F, 33.0F, 10.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.76F, -0.005F, 0.03F, 0.01F, 31.0F, 9.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.84F, 0.0F, 0.008F, 0.0F, -6.0F, -2.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.9F, 0.0F, -0.002F, 0.0F, 2.0F, 0.5F, 0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.25F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F}
   };
   private static final float[][] KARAMBIT_DEPLOY = new float[][]{
      {0.0F, 0.04F, -0.4F, 0.04F, -70.0F, -20.0F, -12.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.3F, 0.02F, -0.13F, 0.02F, -35.0F, -7.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.62F, 0.0F, 0.012F, 0.0F, 6.0F, 3.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.8F, 0.0F, -0.004F, 0.0F, -2.0F, -1.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
   };
   private static final float[][] KATANA_INSPECT = new float[][]{
      {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 4.0F},
      {0.1F, -0.06F, 0.12F, 0.06F, 0.0F, 0.0F, 60.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.6F, 4.0F},
      {0.15F, -0.07F, 0.14F, 0.08F, -2.0F, 0.0F, 60.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 4.0F},
      {0.2F, -0.07F, 0.14F, 0.08F, -2.0F, 0.0F, 60.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 12.0F},
      {0.36F, -0.07F, 0.14F, 0.08F, 0.0F, 0.0F, 58.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 44.0F},
      {0.4F, -0.07F, 0.14F, 0.08F, 0.0F, 0.0F, 58.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 53.0F},
      {0.44F, -0.06F, 0.13F, 0.06F, 2.0F, 1.0F, 54.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.6F, 58.0F},
      {0.48F, -0.05F, 0.11F, 0.03F, 4.0F, 2.0F, 42.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F},
      {0.52F, -0.04F, 0.1F, 0.02F, 0.0F, 4.0F, 20.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F},
      {0.6F, -0.05F, 0.12F, 0.03F, 22.0F, -6.0F, 32.0F, 70.0F, 0.0F, 0.0F, 0.0F, 0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F},
      {0.68F, -0.04F, 0.1F, 0.02F, 0.0F, 4.0F, 20.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F},
      {0.8F, -0.03F, 0.12F, 0.02F, -6.0F, -8.0F, 30.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F},
      {0.92F, -0.01F, 0.03F, 0.005F, -1.0F, 2.0F, 6.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 62.0F}
   };
   private static final float[][] KATANA_DEPLOY = new float[][]{
      {0.0F, 0.06F, 0.0F, 0.02F, -10.0F, 0.0F, 45.0F, 180.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F},
      {0.05F, 0.05F, 0.01F, 0.01F, -12.0F, 0.0F, 47.0F, 180.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.0F, 1.0F, 0.0F},
      {0.18F, 0.15F, 0.0F, 0.05F, -10.0F, 0.0F, 45.0F, 180.0F, 0.0F, 0.0F, 0.0F, 0.3F, 0.0F, 16.0F, 1.0F, 0.0F},
      {0.3F, 0.3F, -0.02F, 0.1F, -8.0F, 0.0F, 43.0F, 180.0F, 0.0F, 0.0F, 0.0F, 0.9F, 0.0F, 50.0F, 1.0F, 0.0F},
      {0.33F, 0.3F, 0.0F, 0.1F, -4.0F, 4.0F, 36.0F, 180.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 52.0F, 1.0F, 0.0F},
      {0.41F, 0.08F, 0.12F, 0.04F, 0.0F, 10.0F, -40.0F, 180.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 52.0F, 0.25F, 0.0F},
      {0.47F, -0.02F, 0.1F, 0.02F, 5.0F, 8.0F, -100.0F, 180.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 52.0F, 0.0F, 0.0F},
      {0.62F, -0.02F, 0.08F, 0.02F, 0.0F, 6.0F, -460.0F, 180.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 52.0F, 0.0F, 0.0F},
      {0.71F, 0.04F, -0.04F, 0.0F, 0.0F, -6.0F, -520.0F, 180.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 52.0F, 0.0F, 0.0F},
      {0.82F, 0.0F, 0.02F, 0.0F, 0.0F, 2.0F, -370.0F, 300.0F, 0.0F, 0.0F, 0.0F, 2.0F, 0.0F, 52.0F, 0.0F, 0.0F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -360.0F, 360.0F, 0.0F, 0.0F, 0.0F, 3.0F, 0.0F, 52.0F, 0.0F, 0.0F}
   };
   private static final float[][] M9_INSPECT = new float[][]{
      key(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
      key(0.08F, 0.03F, -0.12F, 0.03F, -6.0F, 10.0F, 35.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
      key(0.13F, -0.01F, 0.03F, 0.02F, -8.0F, -4.0F, -5.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F),
      key(0.16F, -0.04F, 0.17F, 0.0F, -10.0F, -12.0F, -30.0F, 0.0F, 0.0F, 0.0F, 0.0F, 63.0F),
      key(0.22F, -0.04F, 0.12F, 0.0F, -8.0F, -8.0F, -12.0F, 0.0F, -0.015F, 0.39F, -0.02F, 191.0F),
      key(0.26F, -0.03F, 0.04F, 0.0F, -6.0F, -2.0F, -6.0F, 0.0F, -0.03F, 0.54F, -0.04F, 275.0F),
      key(0.31F, -0.02F, -0.03F, 0.0F, -4.0F, 4.0F, 0.0F, 0.0F, -0.04F, 0.62F, -0.05F, 381.0F),
      key(0.36F, -0.02F, -0.02F, 0.0F, -4.0F, 3.0F, 1.0F, 0.0F, -0.035F, 0.57F, -0.045F, 487.0F),
      key(0.42F, -0.02F, 0.02F, 0.0F, -4.0F, 2.0F, 2.0F, 0.0F, -0.02F, 0.34F, -0.03F, 614.0F),
      key(0.47F, -0.02F, -0.09F, 0.01F, -4.0F, 14.0F, 3.0F, 0.0F, 0.0F, 0.0F, 0.0F, 720.0F),
      key(0.55F, -0.03F, 0.0F, 0.01F, -2.0F, 2.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 720.0F),
      key(0.66F, -0.12F, 0.11F, -0.02F, 10.0F, -4.0F, -14.0F, 0.0F, 0.0F, 0.0F, 0.0F, 720.0F),
      key(0.82F, -0.12F, 0.12F, -0.02F, 6.0F, -2.0F, -12.0F, 1.0F, 0.0F, 0.0F, 0.0F, 720.0F),
      key(0.92F, -0.05F, 0.05F, 0.0F, 1.0F, 0.0F, -3.0F, 1.0F, 0.0F, 0.0F, 0.0F, 720.0F),
      key(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 720.0F)
   };
   private static final float[][] M9_DEPLOY = new float[][]{
      {0.0F, 0.02F, -0.14F, 0.02F, 0.0F, -30.0F, -20.0F, -540.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.55F, 0.0F, 0.0F, 0.0F, 0.0F, 4.0F, 4.0F, -20.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {0.78F, 0.0F, 0.0F, 0.0F, 0.0F, -2.0F, -2.0F, 6.0F, 0.0F, 0.0F, 0.0F, 0.0F},
      {1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F}
   };
   static final String[] NAMES = new String[]{"Butterfly", "Karambit", "Skeleton", "M9 Bayonet", "Katana"};
   private static CsgoKnifeSkin skeleton;
   private static CsgoKnifeSkin m9;
   private static CsgoKnifeSkin butterfly;
   private static CsgoKnifeSkin karambit;
   private static CsgoKnifeSkin katana;
   final String name;
   final CsgoInspectAnimation.Clip inspect;
   final CsgoInspectAnimation.Clip deploy;
   private final CsgoKnifeSkin.Part[] parts;
   private final CsgoKnifeSkin.Streak[] streaks;
   private final float voxel;
   private final float gripX;
   private final float gripY;
   private final Vector3f fist;
   private final Vector3f elbow = new Vector3f();
   private final Quaternionf rest;
   private CsgoKnifeMesh scabbard;
   private float saddleX;
   private float saddleY;
   private float[] letGo;
   private CsgoKnifeSkin.Centre centre;
   private float bladeFrom;
   private float bladeTo;
   private final float[] restAngle = new float[20];
   private Vector3f twistPivot;
   private Vector3f twistAxis;
   private float tumbleCentre = 0.0F;

   public static synchronized void testRebuild() {
      butterfly = null;
      karambit = null;
   }

   private static float[] key(
      float t, float x, float y, float z, float yaw, float pitch, float roll, float shine, float tossX, float tossY, float tossZ, float tumble
   ) {
      float[] k = new float[21];
      k[0] = t;
      k[1] = x;
      k[2] = y;
      k[3] = z;
      k[4] = yaw;
      k[5] = pitch;
      k[6] = roll;
      k[11] = shine;
      k[17] = tossX;
      k[18] = tossY;
      k[19] = tossZ;
      k[20] = tumble;
      return k;
   }

   private void forearm(float x, float y, float z) {
      this.fist.fma(0.6F, new Vector3f(x, y, z).normalize(), this.elbow);
   }

   private CsgoKnifeSkin(
      String name,
      CsgoKnifeSkin.Part[] parts,
      CsgoKnifeSkin.Streak[] streaks,
      float voxel,
      float gripX,
      float gripY,
      Vector3f fist,
      Vector3f blade,
      Vector3f spine,
      CsgoInspectAnimation.Clip inspect,
      CsgoInspectAnimation.Clip deploy
   ) {
      this.name = name;
      this.parts = parts;
      this.streaks = streaks;
      this.voxel = voxel;
      this.gripX = gripX;
      this.gripY = gripY;
      this.fist = fist;
      this.inspect = inspect;
      this.deploy = deploy;
      Vector3f x = new Vector3f(blade).normalize();
      Vector3f y = new Vector3f(spine).fma(-spine.dot(x), x).normalize();
      this.rest = new Quaternionf().setFromNormalized(new Matrix3f(x, y, new Vector3f(x).cross(y)));
      Vector3f forearm = new Vector3f(FOREARM_BIAS).fma(-0.35F * FOREARM_BIAS.dot(x), x).normalize();
      fist.fma(0.6F, forearm, this.elbow);
   }

   static void warmUp() {
      Thread t = new Thread(() -> {
         for (String name : NAMES) {
            try {
               of(name);
            } catch (Throwable var5) {
            }
         }
      }, "Goobaa-KnifeWarmUp");
      t.setDaemon(true);
      t.setPriority(1);
      t.start();
   }

   static synchronized CsgoKnifeSkin of(String name) {
      if (name == null) {
         return null;
      } else {
         String picked = name.trim();
         if (picked.equalsIgnoreCase("Butterfly")) {
            return butterfly != null ? butterfly : (butterfly = butterfly());
         } else if (picked.equalsIgnoreCase("Karambit")) {
            return karambit != null ? karambit : (karambit = karambit());
         } else if (picked.equalsIgnoreCase("M9 Bayonet")) {
            return m9 != null ? m9 : (m9 = m9());
         } else if (picked.equalsIgnoreCase("Skeleton")) {
            return skeleton != null ? skeleton : (skeleton = skeleton());
         } else if (picked.equalsIgnoreCase("Katana")) {
            return katana != null ? katana : (katana = katana());
         } else {
            return null;
         }
      }
   }

   private static CsgoKnifeSkin butterfly() {
      GkmModel model = GkmModel.load("butterfly");
      GkmModel.Part front = model.part("front");
      GkmModel.Part blade = model.part("blade");
      GkmModel.Part rear = model.part("rear");
      CsgoKnifeSkin.Part[] parts = new CsgoKnifeSkin.Part[]{
         new CsgoKnifeSkin.Part(front, -1, front.pivotX, front.pivotY),
         new CsgoKnifeSkin.Part(blade, 8, blade.pivotX, blade.pivotY),
         new CsgoKnifeSkin.Part(rear, 9, rear.pivotX, rear.pivotY)
      };
      CsgoKnifeSkin.Streak[] streaks = new CsgoKnifeSkin.Streak[]{
         new CsgoKnifeSkin.Streak(1, 2.5F, 0.5F, 22.6F, 3.9F, 1.0F), new CsgoKnifeSkin.Streak(2, -4.0F, 0.5F, -27.5F, 0.5F, 0.8F)
      };
      CsgoKnifeSkin skin = new CsgoKnifeSkin(
         "Butterfly",
         parts,
         streaks,
         BUTTERFLY_VOXEL,
         -6.0F,
         0.52F,
         new Vector3f(BUTTERFLY_FIST),
         new Vector3f(BUTTERFLY_HANDLE).negate(),
         new Vector3f(BUTTERFLY_BLADE).negate(),
         new CsgoInspectAnimation.Clip(BUTTERFLY_INSPECT, 2.2667F, 0.147059F, 0.323529F),
         new CsgoInspectAnimation.Clip(BUTTERFLY_DEPLOY, 0.9F)
      );
      Vector3f x = new Vector3f(BUTTERFLY_HANDLE).negate().normalize();
      Vector3f y = new Vector3f(BUTTERFLY_BLADE).fma(-BUTTERFLY_BLADE.dot(x), x).normalize().negate();
      skin.restAngle[8] = (float)Math.toDegrees(Math.atan2(BUTTERFLY_BLADE.dot(y), BUTTERFLY_BLADE.dot(x)));
      float free = (float)Math.toDegrees(Math.atan2(BUTTERFLY_FREE.dot(y), BUTTERFLY_FREE.dot(x))) - 180.0F - skin.restAngle[8];
      skin.restAngle[9] = MathHelper.wrapDegrees(free);
      skin.butterflyRoll = true;
      skin.forearm(0.389F, -0.915F, 0.105F);
      return skin;
   }

   private static CsgoKnifeSkin m9() {
      CsgoKnifeSkin.Part[] parts = new CsgoKnifeSkin.Part[]{new CsgoKnifeSkin.Part(CsgoKnifeModels.m9(), -1, 0.0F, 0.0F)};
      CsgoKnifeSkin.Streak[] streaks = new CsgoKnifeSkin.Streak[]{new CsgoKnifeSkin.Streak(0, 6.0F, 0.0F, 27.2F, 0.35F, 1.0F)};
      CsgoKnifeSkin skin = new CsgoKnifeSkin(
         "M9 Bayonet",
         parts,
         streaks,
         0.0176F,
         -10.0F,
         0.15F,
         new Vector3f(-0.016F, 0.061F, -0.373F),
         new Vector3f(-0.19F, 0.94F, -0.28F),
         new Vector3f(0.95F, 0.2F, 0.24F),
         new CsgoInspectAnimation.Clip(M9_INSPECT, 3.9F),
         new CsgoInspectAnimation.Clip(M9_DEPLOY, 0.85F)
      );
      skin.tumbleCentre = 3.0F;
      skin.forearm(-0.164F, -0.337F, 0.927F);
      return skin;
   }

   private static CsgoKnifeSkin skeleton() {
      GkmModel model = GkmModel.load("skeleton");
      CsgoKnifeSkin.Part[] parts = new CsgoKnifeSkin.Part[model.parts.length];

      for (int i = 0; i < parts.length; i++) {
         parts[i] = new CsgoKnifeSkin.Part(model.parts[i], -1, 0.0F, 0.0F);
      }

      CsgoKnifeSkin.Streak[] streaks = new CsgoKnifeSkin.Streak[]{new CsgoKnifeSkin.Streak(0, 4.0F, 0.0F, 27.2F, 0.35F, 1.0F)};
      CsgoKnifeSkin skin = new CsgoKnifeSkin(
         "Skeleton",
         parts,
         streaks,
         0.013F,
         -12.0F,
         0.15F,
         new Vector3f(-0.136F, 0.162F, -0.131F),
         new Vector3f(-0.19F, 0.94F, -0.28F),
         new Vector3f(0.95F, 0.2F, 0.24F),
         new CsgoInspectAnimation.Clip(M9_INSPECT, 3.9F),
         new CsgoInspectAnimation.Clip(M9_DEPLOY, 0.85F)
      );
      skin.tumbleCentre = 2.0F;
      skin.forearm(-0.284F, -0.191F, 0.94F);
      return skin;
   }

   private static CsgoKnifeSkin karambit() {
      float ringX = -16.0F;
      float ringY = -1.0F;
      GkmModel model = GkmModel.load("karambit");
      CsgoKnifeSkin.Part[] parts = new CsgoKnifeSkin.Part[model.parts.length];

      for (int i = 0; i < parts.length; i++) {
         parts[i] = new CsgoKnifeSkin.Part(model.parts[i], 8, ringX, ringY);
      }

      float[] tip = CsgoKnifeModels.KARAMBIT_TIP;
      int k = 2;
      CsgoKnifeSkin.Streak[] streaks = new CsgoKnifeSkin.Streak[]{new CsgoKnifeSkin.Streak(0, 6.0F * k, 0.5F * k, tip[0], tip[1], 1.0F)};
      CsgoKnifeSkin skin = new CsgoKnifeSkin(
         "Karambit",
         parts,
         streaks,
         KARAMBIT_VOXEL,
         KARAMBIT_GRIP,
         0.3F,
         new Vector3f(KARAMBIT_FIST),
         new Vector3f(KARAMBIT_AXIS).normalize(),
         new Vector3f(KARAMBIT_SPINE).normalize(),
         new CsgoInspectAnimation.Clip(KARAMBIT_INSPECT, 4.5F, 0.56F, 0.76F),
         new CsgoInspectAnimation.Clip(KARAMBIT_DEPLOY, 0.9F)
      );
      skin.forearm(KARAMBIT_ARM.x, KARAMBIT_ARM.y, KARAMBIT_ARM.z);
      Vector3f hand = new Vector3f(KARAMBIT_FIST).add(KARAMBIT_ARM_OFFSET);
      Vector3f[] line = CsgoKnifeArm.centreLine(hand, new Vector3f(hand).fma(0.6F, new Vector3f(KARAMBIT_ARM).normalize()));
      skin.twistPivot = line[0].sub(KARAMBIT_FIST);
      skin.twistAxis = line[1];
      return skin;
   }

   private static CsgoKnifeSkin katana() {
      CsgoKnifeSkin.Part[] parts = new CsgoKnifeSkin.Part[]{new CsgoKnifeSkin.Part(CsgoKnifeModels.katana(), -1, 0.0F, 0.0F)};
      CsgoKnifeSkin.Streak[] streaks = new CsgoKnifeSkin.Streak[]{
         new CsgoKnifeSkin.Streak(0, 6.0F, CsgoKnifeModels.katanaBow(6) - 1.6F, 49.5F, CsgoKnifeModels.katanaBow(48) + 0.8F, 1.0F)
      };
      CsgoKnifeSkin skin = new CsgoKnifeSkin(
         "Katana",
         parts,
         streaks,
         0.019F,
         -8.0F,
         0.5F,
         new Vector3f(-0.06F, 0.02F, 0.02F),
         new Vector3f(-0.6F, 0.8F, -0.2F),
         new Vector3f(0.6F, 0.45F, 0.1F),
         new CsgoInspectAnimation.Clip(KATANA_INSPECT, 4.4F, 0.52F, 0.68F),
         new CsgoInspectAnimation.Clip(KATANA_DEPLOY, 2.0F)
      );
      skin.scabbard = CsgoKnifeModels.katanaScabbard();
      skin.saddleX = 20.0F;
      skin.saddleY = 0.0F;
      skin.centre = x -> x < 3.0F ? 0.5F : CsgoKnifeModels.katanaCentre(x);
      skin.bladeFrom = 3.0F;
      skin.bladeTo = 49.0F;
      skin.letGo = skin.findLetGo();
      return skin;
   }

   private float[] findLetGo() {
      float[] at = new float[20];
      float[] held = new float[20];

      for (int i = 0; i <= 2000; i++) {
         this.deploy.sample(i / 2000.0F, at);
         if (at[13] < 1.0F) {
            break;
         }

         System.arraycopy(at, 0, held, 0, held.length);
      }

      return held;
   }

   int streakCount() {
      return this.streaks.length;
   }

   float streakStrength(int streak) {
      return this.streaks[streak].strength;
   }

   void draw(MatrixStack pose, float[] at, float weight, boolean slim, float size, CsgoKnifeSkin.Sink sink, float[] trail) {
      KnifeGpu.inFront = this.name.equals("Butterfly");
      Matrix4f knife = this.knifeMatrix(at, weight, size, new Matrix4f());
      Vector3f hand = new Vector3f(this.fist).add(at[0] * weight, at[1] * weight, at[2] * weight).add(ARM_BEHIND);
      Vector3f elbowAt = new Vector3f(this.elbow).add(ARM_BEHIND);
      if (this.name.equals("Butterfly")) {
         Matrix4f still = this.knifeMatrix(new float[at.length], 1.0F, size, new Matrix4f());
         CsgoKnifeSkin.Part held = this.parts[0];
         Vector3f pin = knife.transformPosition(held.pivotX, held.pivotY, 0.5F, new Vector3f())
            .add(still.transformPosition(-3.0F, 0.5F, 0.5F, new Vector3f()))
            .sub(still.transformPosition(held.pivotX, held.pivotY, 0.5F, new Vector3f()));
         float edge = MathHelper.clamp(Math.abs(MathHelper.wrapDegrees(at[3])) * weight / 75.0F, 0.0F, 1.0F);
         Vector3f along = new Vector3f(BUTTERFLY_ARM).normalize().lerp(BUTTERFLY_ARM_EDGE, edge).normalize();
         hand = new Vector3f(pin).fma(0.05F, along).add(BUTTERFLY_ARM_OFFSET);
         elbowAt = new Vector3f(hand).fma(0.6F, along);
      }

      if (this.twistPivot != null) {
         Matrix4f arm = this.forearmTurn(at, weight, size);
         Vector3f fistAt = new Vector3f(this.fist).add(at[0] * weight, at[1] * weight, at[2] * weight);
         hand = arm.transformPosition(new Vector3f(KARAMBIT_ARM_OFFSET).mul(size)).add(fistAt);
         elbowAt = new Vector3f(hand).fma(0.6F, arm.transformDirection(new Vector3f(KARAMBIT_ARM).normalize()));
      }

      CsgoKnifeArm.widthOverride = this.name.equals("Butterfly") ? BUTTERFLY_ARM_WIDTH : (this.twistPivot != null ? KARAMBIT_ARM_WIDTH * size : 0.0F);
      CsgoKnifeArm.fullWidth = this.twistPivot != null;
      CsgoKnifeArm.place(pose, hand, elbowAt, slim, posed -> sink.arm(posed, false));
      CsgoKnifeArm.widthOverride = 0.0F;
      CsgoKnifeArm.fullWidth = false;
      Matrix4f sheath = this.scabbard != null && weight >= 0.999F && at[13] > 0.01F ? this.scabbardMatrix(at, size) : null;
      Vector3f other = null;
      if (sheath != null) {
         other = sheath.transformPosition(this.saddleX, this.saddleY, 0.5F, new Vector3f());
      } else if (this.centre != null && at[14] * weight > 0.01F) {
         float t = MathHelper.clamp(at[14] * weight, 0.0F, 1.0F);
         float x = at[15];
         float y = this.centre.y(x) + (x >= this.bladeFrom ? 3.0F : 0.0F);
         other = knife.transformPosition(x, y, 0.5F, new Vector3f()).fma(1.0F - t * t * (3.0F - 2.0F * t), OFF_AWAY);
      }

      if (other != null) {
         pose.push();
         pose.scale(-1.0F, 1.0F, 1.0F);
         Vector3f mirrored = new Vector3f(-other.x, other.y, other.z);
         CsgoKnifeArm.place(pose, mirrored, new Vector3f(mirrored).fma(0.6F, OFF_FOREARM), slim, posed -> sink.arm(posed, true));
         pose.pop();
      }

      CsgoKnifeMesh.Shine wipe = this.wipe(at, weight);
      CsgoKnifeMesh.Shine shine = wipe;
      if (wipe == null) {
         float sweep = shinePosition(at[10]);
         shine = new CsgoKnifeMesh.Shine(sweep, sweep > 0.0F ? MathHelper.sin((float) Math.PI * sweep) * weight : 0.0F, 0.0F);
      }

      pose.push();
      pose.multiplyPositionMatrix(knife);

      for (int i = 0; i < this.parts.length; i++) {
         CsgoKnifeSkin.Part part = this.parts[i];
         pose.push();
         if (part.channel >= 0) {
            float angle = this.restAngle[part.channel] + MathHelper.wrapDegrees(at[part.channel]) * weight;
            if (this.butterflyRoll) {
               float bladeAngle = butterflyJoint(this.restAngle[8], at[8], weight);
               angle = part.channel == 8 ? bladeAngle : butterflyJoint(this.restAngle[9], at[9], weight);
               if (part.channel == 9) {
                  CsgoKnifeSkin.Part blade = this.parts[1];
                  if (bladeAngle != 0.0F) {
                     pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(bladeAngle), blade.pivotX, blade.pivotY, 0.5F);
                  }
               }
            }

            if (angle != 0.0F) {
               pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle), part.pivotX, part.pivotY, 0.5F);
            }
         }

         if (part.model != null) {
            sink.model(pose, part.model, shine);
         } else {
            sink.part(pose, part.mesh, shine);
            if (wipe != null) {
               sink.glow(pose, part.mesh, wipe);
            }
         }

         if (trail != null) {
            this.streaks(i, pose.peek().getPositionMatrix(), trail);
         }

         pose.pop();
      }

      pose.pop();
      if (sheath != null) {
         pose.push();
         pose.multiplyPositionMatrix(sheath);
         sink.part(pose, this.scabbard, CsgoKnifeMesh.Shine.NONE);
         pose.pop();
      }
   }

   void drawHeld(MatrixStack pose, float size, CsgoKnifeSkin.Sink sink) {
      boolean reverse = this.name.equals("Karambit");
      float scale = this.voxel * size * (reverse ? 1.0F : 0.7F);
      pose.push();
      pose.translate(-0.2F, -0.2F, 0.0F);
      pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(reverse ? -135.0F : 45.0F));
      pose.scale(scale, scale, scale);
      pose.translate(-this.gripX, -this.gripY, -0.5F);

      for (CsgoKnifeSkin.Part part : this.parts) {
         if (part.model != null) {
            sink.model(pose, part.model, CsgoKnifeMesh.Shine.NONE);
         } else {
            sink.part(pose, part.mesh, CsgoKnifeMesh.Shine.NONE);
         }
      }

      pose.pop();
   }

   private void streaks(int part, Matrix4f m, float[] trail) {
      Vector3f p = new Vector3f();

      for (int s = 0; s < this.streaks.length; s++) {
         CsgoKnifeSkin.Streak streak = this.streaks[s];
         if (streak.part == part) {
            m.transformPosition(streak.baseX, streak.baseY, 0.5F, p);
            trail[s * 6] = p.x;
            trail[s * 6 + 1] = p.y;
            trail[s * 6 + 2] = p.z;
            m.transformPosition(streak.tipX, streak.tipY, 0.5F, p);
            trail[s * 6 + 3] = p.x;
            trail[s * 6 + 4] = p.y;
            trail[s * 6 + 5] = p.z;
         }
      }
   }

   private static float butterflyJoint(float rest, float key, float weight) {
      return MathHelper.clamp(rest - MathHelper.wrapDegrees(key) * weight, -180.0F, 0.0F);
   }

   private Matrix4f knifeMatrix(float[] at, float weight, float size, Matrix4f dest) {
      float turn = (float) (Math.PI / 180.0) * weight;
      float scale = this.voxel * size;
      dest.translation(
         this.fist.x + (at[0] + at[16] * 0.5F) * weight, this.fist.y + (at[1] + at[17] * 0.5F) * weight, this.fist.z + (at[2] + at[18] * 0.5F) * weight
      );
      if (this.butterflyRoll) {
         float pinX = (this.parts[0].pivotX - this.gripX) * scale;
         float pinY = (this.parts[0].pivotY - this.gripY) * scale;
         dest.rotate(this.rest)
            .translate(pinX, pinY, 0.0F)
            .rotate(
               new Quaternionf()
                  .rotateZ(-MathHelper.wrapDegrees(at[5]) * turn)
                  .rotateY(-MathHelper.wrapDegrees(at[4]) * turn * 0.5F)
                  .rotateX(MathHelper.wrapDegrees(at[3]) * turn)
            )
            .translate(-pinX, -pinY, 0.0F);
      } else if (this.twistPivot != null) {
         dest.mul(this.forearmTurn(at, weight, size)).rotate(this.rest);
      } else {
         dest.rotate(
               new Quaternionf()
                  .rotateY(MathHelper.wrapDegrees(at[3]) * turn)
                  .rotateX(MathHelper.wrapDegrees(at[4]) * turn)
                  .rotateZ(MathHelper.wrapDegrees(at[5]) * turn)
            )
            .rotate(this.rest);
      }

      float flip = MathHelper.wrapDegrees(at[6]) * turn;
      if (flip != 0.0F) {
         dest.rotateX(flip);
      }

      float tumble = MathHelper.wrapDegrees(at[19]) * turn;
      if (tumble != 0.0F) {
         float pivot = (this.tumbleCentre - this.gripX) * scale;
         dest.translate(pivot, 0.0F, 0.0F).rotateZ(tumble).translate(-pivot, 0.0F, 0.0F);
      }

      return dest.scale(scale).translate(at[11] * weight - this.gripX, -this.gripY, -0.5F);
   }

   private Matrix4f forearmTurn(float[] at, float weight, float size) {
      float turn = (float) (Math.PI / 180.0) * weight;
      Vector3f p = new Vector3f(this.twistPivot).mul(size);
      Vector3f e = new Vector3f(KARAMBIT_ARM_OFFSET).mul(size).fma(0.6F, new Vector3f(KARAMBIT_ARM).normalize());
      return new Matrix4f()
         .translate(e)
         .rotateX(MathHelper.wrapDegrees(at[4]) * turn)
         .rotateZ(MathHelper.wrapDegrees(at[5]) * turn)
         .translate(-e.x, -e.y, -e.z)
         .translate(p)
         .rotate(new Quaternionf().rotationAxis(MathHelper.wrapDegrees(at[3]) * turn, this.twistAxis))
         .translate(-p.x, -p.y, -p.z);
   }

   private Matrix4f scabbardMatrix(float[] at, float size) {
      boolean held = at[13] >= 1.0F;
      float[] state = held ? at : this.letGo;
      float radius = 312.5F;
      Matrix4f m = this.knifeMatrix(state, 1.0F, size, new Matrix4f())
         .rotateAround(new Quaternionf().rotationZ(state[12] / radius), 3.0F, radius, 0.5F)
         .translate(0.05F, 0.0F, 0.0F);
      if (!held) {
         float fall = 1.0F - Math.max(at[13], 0.0F);
         fall *= fall;
         Vector3f hold = m.transformPosition(this.saddleX, this.saddleY, 0.5F, new Vector3f());
         m.translateLocal(-hold.x, -hold.y, -hold.z)
            .rotateLocalZ((float) (Math.PI * 2.0 / 9.0) * fall)
            .translateLocal(hold.x + SCABBARD_FALL.x * fall, hold.y + SCABBARD_FALL.y * fall, hold.z + SCABBARD_FALL.z * fall);
      }

      return m;
   }

   private CsgoKnifeMesh.Shine wipe(float[] at, float weight) {
      float touch = this.centre != null ? MathHelper.clamp((at[14] * weight - 0.7F) / 0.3F, 0.0F, 1.0F) : 0.0F;
      if (!(touch <= 0.01F) && !(at[15] < this.bladeFrom)) {
         float along = (at[15] - this.bladeFrom) / (this.bladeTo - this.bladeFrom);
         return new CsgoKnifeMesh.Shine(along, touch * touch * (3.0F - 2.0F * touch), 16.0F);
      } else {
         return null;
      }
   }

   float sparkle(float[] at, float weight) {
      float flash = sparkle(at[10]);
      if (this.centre != null && at[15] >= this.bladeFrom) {
         float along = (at[15] - this.bladeFrom) / (this.bladeTo - this.bladeFrom);
         float leaving = MathHelper.clamp((along - 0.96F) / 0.06F, 0.0F, 1.0F) * MathHelper.clamp((1.3F - along) / 0.15F, 0.0F, 1.0F);
         flash = Math.max(flash, leaving * MathHelper.clamp(at[14] * 1.6F, 0.0F, 1.0F));
      }

      return flash * weight;
   }

   static float shinePosition(float channel) {
      if (channel <= 0.0F) {
         return 0.0F;
      } else {
         float f = channel - 2.0F * MathHelper.floor(channel / 2.0F);
         return f < 1.0F ? f : 0.0F;
      }
   }

   static float sparkle(float channel) {
      float f = shinePosition(channel);
      return MathHelper.clamp((f - 0.72F) / 0.16F, 0.0F, 1.0F) * MathHelper.clamp((1.0F - f) / 0.07F, 0.0F, 1.0F);
   }

   @Environment(EnvType.CLIENT)
   private interface Centre {
      float y(float var1);
   }

   @Environment(EnvType.CLIENT)
   private record Part(CsgoKnifeMesh mesh, GkmModel.Part model, int channel, float pivotX, float pivotY) {
      Part(CsgoKnifeMesh mesh, int channel, float pivotX, float pivotY) {
         this(mesh, null, channel, pivotX, pivotY);
      }

      Part(GkmModel.Part model, int channel, float pivotX, float pivotY) {
         this(null, model, channel, pivotX, pivotY);
      }
   }

   @Environment(EnvType.CLIENT)
   interface Sink {
      void part(MatrixStack var1, CsgoKnifeMesh var2, CsgoKnifeMesh.Shine var3);

      void model(MatrixStack var1, GkmModel.Part var2, CsgoKnifeMesh.Shine var3);

      void glow(MatrixStack var1, CsgoKnifeMesh var2, CsgoKnifeMesh.Shine var3);

      void arm(MatrixStack var1, boolean var2);
   }

   @Environment(EnvType.CLIENT)
   record Streak(int part, float baseX, float baseY, float tipX, float tipY, float strength) {
   }
}
