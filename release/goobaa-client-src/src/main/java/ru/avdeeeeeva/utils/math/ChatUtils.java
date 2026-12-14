package ru.avdeeeeeva.utils.math;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Formatting;
import net.minecraft.text.Text;
import net.minecraft.client.MinecraftClient;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class ChatUtils implements IMinecraft {
   public static void addChatMessage(String text) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.inGameHud != null && mc.inGameHud.getChatHud() != null) {
         Text message = Text.literal("Goobaa")
            .formatted(Formatting.DARK_PURPLE)
            .append(Text.literal(" » ").formatted(Formatting.GRAY))
            .append(Text.literal(text).formatted(Formatting.WHITE));
         mc.inGameHud.getChatHud().addMessage(message);
      }
   }

   public static void addFoundMessage(String module, String detail, String coords) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.inGameHud != null && mc.inGameHud.getChatHud() != null) {
         Text message = Text.literal("Goobaa")
            .formatted(new Formatting[]{Formatting.DARK_PURPLE, Formatting.BOLD})
            .append(Text.literal(" » ").formatted(Formatting.DARK_GRAY))
            .append(Text.literal(module).formatted(Formatting.LIGHT_PURPLE))
            .append(
               Text.literal(detail != null && !detail.isEmpty() ? " found " + detail + " at " : " found at ").formatted(Formatting.GRAY)
            )
            .append(Text.literal(coords).formatted(Formatting.WHITE));
         mc.inGameHud.getChatHud().addMessage(message);
      }
   }

   public static void addChatMessageDev(String text) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.inGameHud != null && mc.inGameHud.getChatHud() != null) {
         Text message = Text.literal("Goobaa [Dev]")
            .formatted(Formatting.DARK_PURPLE)
            .append(Text.literal(" » ").formatted(Formatting.GRAY))
            .append(Text.literal(text).formatted(Formatting.WHITE));
         mc.inGameHud.getChatHud().addMessage(message);
      }
   }

   private ChatUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
