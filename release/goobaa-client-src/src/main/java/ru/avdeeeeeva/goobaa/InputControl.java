package ru.avdeeeeeva.goobaa;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.option.KeyBinding;

public final class InputControl {
   private static final Set<KeyBinding> KEYS = ConcurrentHashMap.newKeySet();
   private static volatile boolean camera;

   private InputControl() {
   }

   public static void take(KeyBinding k) {
      KEYS.add(k);
   }

   public static boolean controls(KeyBinding k) {
      return KEYS.contains(k);
   }

   public static void releaseKeys() {
      KEYS.clear();
   }

   public static void release(KeyBinding k) {
      KEYS.remove(k);
   }

   public static void lockCamera(boolean on) {
      camera = on;
   }

   public static boolean cameraLocked() {
      return camera;
   }
}
