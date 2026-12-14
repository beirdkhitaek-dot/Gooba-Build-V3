package ru.avdeeeeeva.module.impl.donut;

import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Webhook delivery is disabled in this source release. The class is retained so
 * the Area Digger settings and messages keep working, but nothing is ever sent
 * over the network.
 */
@Environment(EnvType.CLIENT)
final class DiggerWebhook {
   static boolean validUrl(String url) {
      if (url == null) {
         return false;
      } else {
         String link = url.trim();
         return link.startsWith("https://") || link.startsWith("http://");
      }
   }

   static boolean validId(String id) {
      return id != null && id.trim().matches("[0-9]{15,22}");
   }

   void send(String url, String userId, String message, Consumer<String> report) {
      report.accept("Webhook delivery is disabled");
   }
}