package ru.avdeeeeeva.utils.math;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.taskript.StopWatch;

@Environment(EnvType.CLIENT)
public final class ServerUtil implements IMinecraft {
   private static final StopWatch pvpWatch = new StopWatch();
   public static String server = "Local";
   public static float TPS = 20.0F;
   public static long timestamp;
   public static boolean pvpEnd;

   public static void tick() {
      server = getServer();
      pvpEnd = inPvpEnd();
      if (inPvp()) {
         pvpWatch.reset();
      }
   }

   public static void packet(EventPacket event) {
      if (event.getPacket() instanceof WorldTimeUpdateS2CPacket) {
         long nanoTime = System.nanoTime();
         float rawTPS = 20.0F * (1.0E9F / (float)(nanoTime - timestamp));
         TPS = MathHelper.clamp(rawTPS, 0.0F, 20.0F);
         timestamp = nanoTime;
      }
   }

   public static boolean nullCheck() {
      return mc.player == null || mc.world == null;
   }

   private static String getServer() {
      return !nullCheck() && mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null
         ? mc.getNetworkHandler().getServerInfo().address.toLowerCase()
         : "Vanilla";
   }

   public static boolean isPvp() {
      return !pvpWatch.finished(500.0);
   }

   private static boolean inPvp() {
      return mc.inGameHud
         .getBossBarHud()
         .bossBars
         .values()
         .stream()
         .map(bar -> bar.getName().getString().toLowerCase())
         .anyMatch(text -> text.contains("pvp"));
   }

   private static boolean inPvpEnd() {
      return mc.inGameHud
         .getBossBarHud()
         .bossBars
         .values()
         .stream()
         .map(bar -> bar.getName().getString().toLowerCase())
         .anyMatch(text -> text.contains("pvp") && (text.contains("0") || text.contains("1")));
   }

   public static String getWorldType() {
      return mc.world.getRegistryKey().getValue().getPath();
   }

   private ServerUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
