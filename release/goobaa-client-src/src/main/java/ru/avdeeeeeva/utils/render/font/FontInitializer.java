package ru.avdeeeeeva.utils.render.font;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.Client;

@Environment(EnvType.CLIENT)
public class FontInitializer {
   private static final Logger LOGGER = LoggerFactory.getLogger("client/FontInitializer");
   private static boolean registered = false;
   private static boolean initialized = false;

   public static void register() {
      if (!registered) {
         registered = true;
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
            if (!initialized && client.getResourceManager() != null && client.getWindow() != null) {
               try {
                  FontRenderer fontRenderer = Client.get().render2D().getFontRenderer();
                  if (fontRenderer != null && !fontRenderer.isInitialized()) {
                     fontRenderer.initialize();
                     initialized = true;
                  }
               } catch (Exception var21) {
                  LOGGER.error("Failed to initialize fonts", var21);
               }
            }
         });
      }
   }

   public static boolean isInitialized() {
      return initialized;
   }

   static {
   }
}
