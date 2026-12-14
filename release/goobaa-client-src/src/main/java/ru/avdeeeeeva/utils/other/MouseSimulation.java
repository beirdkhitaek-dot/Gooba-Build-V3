package ru.avdeeeeeva.utils.other;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.event_impl.MouseReleaseEvent;

@Environment(EnvType.CLIENT)
public final class MouseSimulation {
   private static final Map<Integer, Boolean> BUTTONS = new ConcurrentHashMap<>();
   private static volatile long suppressUseUntil;
   private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(task -> {
      Thread thread = new Thread(task, "goobaa-mouse-simulation");
      thread.setDaemon(true);
      return thread;
   });

   private MouseSimulation() {
   }

   public static boolean isPressed(int button) {
      return BUTTONS.getOrDefault(button, false);
   }

   public static boolean consume(int button) {
      return BUTTONS.replace(button, true, false);
   }

   public static void suppressUseFor(long duration) {
      suppressUseUntil = Math.max(suppressUseUntil, System.currentTimeMillis() + Math.max(1L, duration));
   }

   public static boolean shouldSuppressUse() {
      return System.currentTimeMillis() <= suppressUseUntil;
   }

   public static void mousePress(int button) {
      MinecraftClient client = MinecraftClient.getInstance();
      BUTTONS.put(button, true);
      if (client != null) {
         new EventKey(button).hook();
         new MousePressEvent(button, 1, 0, client.currentScreen, mouseX(client), mouseY(client)).hook();
      }
   }

   public static void mouseRelease(int button) {
      MinecraftClient client = MinecraftClient.getInstance();
      BUTTONS.put(button, false);
      if (client != null) {
         new MouseReleaseEvent(mouseX(client), mouseY(client), button, client.currentScreen).hook();
      }
   }

   public static void mouseClick(int button) {
      mouseClick(button, 35L);
   }

   public static void mouseClick(int button, long duration) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null) {
         mousePress(button);
         EXECUTOR.schedule(() -> client.execute(() -> mouseRelease(button)), Math.max(1L, duration), TimeUnit.MILLISECONDS);
      }
   }

   private static double mouseX(MinecraftClient client) {
      return client.mouse.getX() * client.getWindow().getScaledWidth() / client.getWindow().getWidth();
   }

   private static double mouseY(MinecraftClient client) {
      return client.mouse.getY() * client.getWindow().getScaledHeight() / client.getWindow().getHeight();
   }
}
