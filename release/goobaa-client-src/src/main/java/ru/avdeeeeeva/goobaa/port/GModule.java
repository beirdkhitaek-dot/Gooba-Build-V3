package ru.avdeeeeeva.goobaa.port;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.module.api.Module;

public abstract class GModule extends Module {
   public static final Logger LOGGER = LoggerFactory.getLogger("Goobaa");
   private static final List<GModule> ALL = new CopyOnWriteArrayList<>();
   static GModule building;
   protected final String name = this.getBigName();
   protected final String description = this.getDesc();
   private static boolean hooked;
   private static long lastFrame;

   protected GModule() {
      building = this;
      ALL.add(this);
   }

   protected <T> T add(T s) {
      return s;
   }

   public void onPreTick() {
   }

   public void onTick() {
   }

   public void onFrame(float dt) {
   }

   public static void init() {
      if (!hooked) {
         hooked = true;
         ClientTickEvents.START_CLIENT_TICK.register((StartTick)client -> {
            if (client.player != null && client.world != null) {
               for (GModule m : ALL) {
                  if (m.isEnabled()) {
                     run(m, 0, 0.0F);
                  }
               }
            }
         });
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
            if (client.player != null) {
               for (GModule m : ALL) {
                  if (m.isEnabled()) {
                     run(m, 1, 0.0F);
                  }
               }
            }
         });
      }
   }

   public static void frame() {
      long now = System.nanoTime();
      float dt = lastFrame == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastFrame) / 1.0E9F);
      lastFrame = now;
      if (MinecraftClient.getInstance().player != null) {
         for (GModule m : ALL) {
            if (m.isEnabled()) {
               run(m, 2, dt);
            }
         }
      }
   }

   private static void run(GModule m, int hook, float dt) {
      try {
         switch (hook) {
            case 0:
               m.onPreTick();
               break;
            case 1:
               m.onTick();
               break;
            default:
               m.onFrame(dt);
         }
      } catch (Throwable var4) {
         LOGGER.error("[Goobaa] {} failed", m.name, var4);
      }
   }

   public static void forget(GModule m) {
      ALL.remove(m);
   }

   public static List<GModule> all() {
      return ALL;
   }
}
