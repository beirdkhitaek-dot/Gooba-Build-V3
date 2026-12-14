package ru.avdeeeeeva.utils.notification;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.display.ClickGui;
import ru.avdeeeeeva.module.impl.display.hud.NotificationsHud;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class NotificationManager {
   public static final long DEFAULT_DURATION = 2500L;
   private static long lastSound;
   public static final int COLOR_SUCCESS = -8201066;
   public static final int COLOR_ERROR = -3663591;
   public static final int COLOR_WARN = ColorUtil.getColor(245, 190, 45, 255);
   public static final String ICON_INFO = "A";
   public static final String ICON_WARN = "B";
   public static final String ICON_POTION = "C";
   public static final String ICON_ON = "m";
   public static final String ICON_OFF = "u";
   private static final List<NotificationManager.Entry> entries = new CopyOnWriteArrayList<>();

   public static void post(String title, String description, String iconGlyph, int iconColor, long durationMs) {
      add(title, description, NotificationManager.Type.INFO, iconGlyph, iconColor, null, null, durationMs);
   }

   public static void success(String title, String description) {
      add(title, description, NotificationManager.Type.MODULE, "m", -8201066, null, null, 2500L);
   }

   public static void failure(String title, String description) {
      add(title, description, NotificationManager.Type.MODULE, "u", -3663591, null, null, 2500L);
   }

   public static void send(String text) {
      send(text, NotificationManager.Type.INFO, 2500L);
   }

   public static void send(String text, NotificationManager.Type type) {
      send(text, type, 2500L);
   }

   public static void send(String text, NotificationManager.Type type, long ms) {
      add(text, "", type, glyphFor(type), colorFor(type), null, null, ms);
   }

   public static void send(String text, NotificationManager.Type type, String glyph) {
      send(text, type, glyph, 2500L);
   }

   public static void send(String text, NotificationManager.Type type, String glyph, long ms) {
      add(text, "", type, glyphFor(type), colorFor(type), null, null, ms);
   }

   public static void send(String text, NotificationManager.Type type, Identifier texture) {
      send(text, type, texture, 2500L);
   }

   public static void send(String text, NotificationManager.Type type, Identifier texture, long ms) {
      add(text, "", type, glyphFor(type), colorFor(type), texture, null, ms);
   }

   public static void send(String text, NotificationManager.Type type, ItemStack item) {
      send(text, type, item, 2500L);
   }

   public static void send(String text, NotificationManager.Type type, ItemStack item, long ms) {
      add(text, "", type, glyphFor(type), colorFor(type), null, item, ms);
   }

   public static void alertHead(String text, String playerName, int color, long ms) {
      add(text, "", NotificationManager.Type.WARNING, glyphFor(NotificationManager.Type.WARNING), color, null, null, ms);
      if (!entries.isEmpty()) {
         NotificationManager.Entry e = entries.get(entries.size() - 1);
         e.headName = playerName;
         e.alertColor = color;
      }
   }

   public static void sendHead(String text, String playerName, long ms) {
      add(text, "", NotificationManager.Type.INFO, glyphFor(NotificationManager.Type.INFO), colorFor(NotificationManager.Type.INFO), null, null, ms);
      if (!entries.isEmpty()) {
         entries.get(entries.size() - 1).headName = playerName;
      }
   }

   public static void sendIcon(String text, Identifier icon, long ms) {
      add(text, "", NotificationManager.Type.INFO, glyphFor(NotificationManager.Type.INFO), colorFor(NotificationManager.Type.INFO), icon, null, ms);
   }

   private static String glyphFor(NotificationManager.Type type) {
      return switch (type) {
         case MODULE -> "m";
         case EFFECT -> "C";
         default -> "A";
         case WARNING -> "B";
      };
   }

   private static int colorFor(NotificationManager.Type type) {
      return switch (type) {
         case MODULE -> -8201066;
         case EFFECT -> ColorUtil.getClientColor1(0);
         default -> ColorUtil.getClientColor1(0);
         case WARNING -> COLOR_WARN;
      };
   }

   private static void add(
      String title, String description, NotificationManager.Type type, String glyph, int color, Identifier texture, ItemStack item, long ms
   ) {
      if (title != null) {
         title = title.replaceAll("§.", "").trim();
         if (!title.isBlank()) {
            String desc = description == null ? "" : description.replaceAll("§.", "").trim();
            entries.removeIf(entry -> entry.removing && entry.anim.get() <= 0.01F);
            entries.add(
               new NotificationManager.Entry(title, desc, type == null ? NotificationManager.Type.INFO : type, glyph, color, texture, item, Math.max(250L, ms))
            );
            playSound(type);
         }
      }
   }

   private static void playSound(NotificationManager.Type type) {
      if (type != NotificationManager.Type.MODULE) {
         try {
            Client client = Client.get();
            if (client != null && client.moduleManager() != null) {
               NotificationsHud hud = client.moduleManager().get(NotificationsHud.class);
               if (hud != null && hud.isEnabled() && hud.sound.getValue()) {
                  ClickGui gui = client.moduleManager().get(ClickGui.class);
                  float volume = gui == null ? 1.0F : gui.soundVolume.getValue() / 100.0F;
                  if (volume <= 0.001F) {
                     return;
                  }

                  long now = System.currentTimeMillis();
                  if (now - lastSound < 120L) {
                     return;
                  }

                  lastSound = now;
                  boolean warning = type == NotificationManager.Type.WARNING;
                  MinecraftClient mc = MinecraftClient.getInstance();
                  mc.execute(
                     () -> mc.getSoundManager()
                        .play(
                           PositionedSoundInstance.ui((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), warning ? 1.2F : 1.7F, Math.min(1.0F, 0.55F * volume))
                        )
                  );
                  return;
               }

               return;
            }

            return;
         } catch (Exception var9) {
         }
      }
   }

   public static List<NotificationManager.Entry> entries() {
      return entries;
   }

   @Environment(EnvType.CLIENT)
   public static class Entry {
      public final String title;
      public final String description;
      public final NotificationManager.Type type;
      public final String iconGlyph;
      public final int iconColor;
      public final Identifier effectTexture;
      public String headName;
      public int alertColor;
      public final ItemStack itemStack;
      public final Animation anim = new Animation();
      public boolean removing = false;
      private final long created = System.currentTimeMillis();
      private final long duration;

      Entry(
         String title,
         String description,
         NotificationManager.Type type,
         String iconGlyph,
         int iconColor,
         Identifier effectTexture,
         ItemStack itemStack,
         long duration
      ) {
         this.title = title;
         this.description = description;
         this.type = type;
         this.iconGlyph = iconGlyph;
         this.iconColor = iconColor;
         this.effectTexture = effectTexture;
         this.itemStack = itemStack;
         this.duration = duration;
      }

      public boolean isExpired() {
         return System.currentTimeMillis() - this.created >= this.duration;
      }

      public float getProgress() {
         long elapsed = System.currentTimeMillis() - this.created;
         return Math.max(0.0F, Math.min(1.0F, 1.0F - (float)elapsed / (float)this.duration));
      }
   }

   @Environment(EnvType.CLIENT)
   public static enum Type {
      MODULE,
      EFFECT,
      INFO,
      WARNING;
   }
}
