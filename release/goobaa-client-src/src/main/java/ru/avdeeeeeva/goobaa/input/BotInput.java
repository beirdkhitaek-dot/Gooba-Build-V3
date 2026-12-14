package ru.avdeeeeeva.goobaa.input;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import ru.avdeeeeeva.module.impl.misc.Freecam;

@Environment(EnvType.CLIENT)
public final class BotInput {
   public static final int FORWARD = 0;
   public static final int BACK = 1;
   public static final int LEFT = 2;
   public static final int RIGHT = 3;
   public static final int JUMP = 4;
   public static final int SNEAK = 5;
   public static final int MINE = 6;
   private static final boolean[] WANT = new boolean[7];
   private static final boolean[] PUSHED = new boolean[6];
   private static volatile boolean active;

   private BotInput() {
   }

   public static void begin() {
      active = true;
   }

   public static void end() {
      clear();
      sync();
      active = false;
   }

   public static boolean active() {
      return active;
   }

   public static void set(int var0, boolean var1) {
      WANT[var0] = var1;
   }

   public static boolean get(int var0) {
      return active && WANT[var0];
   }

   public static void clear() {
      Arrays.fill(WANT, false);
   }

   public static boolean mining() {
      return active && WANT[6];
   }

   public static boolean moving() {
      return active && (WANT[0] || WANT[1] || WANT[2] || WANT[3]);
   }

   public static PlayerInput playerInput() {
      return new PlayerInput(get(0), get(1), get(2), get(3), get(4), get(5), false);
   }

   public static Vec2f movement() {
      float var0 = (get(0) ? 1.0F : 0.0F) - (get(1) ? 1.0F : 0.0F);
      float var1 = (get(2) ? 1.0F : 0.0F) - (get(3) ? 1.0F : 0.0F);
      return new Vec2f(var1, var0).normalize();
   }

   public static void sync() {
      MinecraftClient var0 = MinecraftClient.getInstance();
      if (var0 != null && var0.options != null) {
         Freecam var1 = Freecam.get();
         boolean var2 = var1 != null && var1.isActive();
         KeyBinding[] var3 = new KeyBinding[]{
            var0.options.forwardKey,
            var0.options.backKey,
            var0.options.leftKey,
            var0.options.rightKey,
            var0.options.jumpKey,
            var0.options.sneakKey
         };

         for (int var4 = 0; var4 < var3.length; var4++) {
            boolean var5 = active && !var2 && WANT[var4];
            if (var5) {
               var3[var4].setPressed(true);
               PUSHED[var4] = true;
            } else if (PUSHED[var4]) {
               var3[var4].setPressed(false);
               PUSHED[var4] = false;
            }
         }
      }
   }
}
