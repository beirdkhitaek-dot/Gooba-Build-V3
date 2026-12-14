package ru.avdeeeeeva.utils.other;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class ScanOrder implements IMinecraft {
   private ScanOrder() {
   }

   public static List<ChunkPos> around(int radius) {
      List<ChunkPos> out = new ArrayList<>();
      if (mc.player == null) {
         return out;
      } else {
         ChunkPos c = mc.player.getChunkPos();

         for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
               out.add(new ChunkPos(c.x + dx, c.z + dz));
            }
         }

         sort(out);
         return out;
      }
   }

   public static boolean inRenderDistance(ChunkPos cp) {
      if (mc.player == null) {
         return false;
      } else {
         ChunkPos c = mc.player.getChunkPos();
         int r = (Integer)mc.options.getViewDistance().getValue();
         return Math.max(Math.abs(cp.x - c.x), Math.abs(cp.z - c.z)) <= r;
      }
   }

   public static void sort(List<ChunkPos> chunks) {
      if (mc.player != null) {
         ChunkPos c = mc.player.getChunkPos();
         double yaw = Math.toRadians(mc.player.getYaw());
         double fx = -Math.sin(yaw);
         double fz = Math.cos(yaw);
         chunks.sort(Comparator.comparingDouble(cp -> score(cp, c, fx, fz)));
      }
   }

   private static double score(ChunkPos cp, ChunkPos c, double fx, double fz) {
      double dx = cp.x - c.x;
      double dz = cp.z - c.z;
      double dist = Math.sqrt(dx * dx + dz * dz);
      if (dist < 1.5) {
         return dist;
      } else {
         double facing = (dx * fx + dz * fz) / dist;
         return dist * (1.25 - 0.95 * facing);
      }
   }
}
