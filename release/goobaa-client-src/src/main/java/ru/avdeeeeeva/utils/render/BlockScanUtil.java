package ru.avdeeeeeva.utils.render;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class BlockScanUtil implements IMinecraft {
   private BlockScanUtil() {
   }

   public static boolean chunkHasAny(WorldChunk chunk, Predicate<BlockState> matcher) {
      if (chunk == null) {
         return false;
      } else {
         for (ChunkSection section : chunk.getSectionArray()) {
            if (section != null && !section.isEmpty() && section.hasAny(matcher)) {
               return true;
            }
         }

         return false;
      }
   }

   public static boolean sectionHasAny(WorldChunk chunk, int sectionIndex, Predicate<BlockState> matcher) {
      ChunkSection[] sections = chunk.getSectionArray();
      if (sectionIndex >= 0 && sectionIndex < sections.length) {
         ChunkSection section = sections[sectionIndex];
         return section != null && !section.isEmpty() && section.hasAny(matcher);
      } else {
         return false;
      }
   }

   public static List<BlockPos> scanLoaded(int limit, Predicate<BlockState> matcher) {
      List<BlockPos> found = new ArrayList<>();
      if (mc.world != null && mc.player != null && limit > 0) {
         ChunkPos centerChunk = mc.player.getChunkPos();
         int chunkRadius = Math.max(2, mc.options.getClampedViewDistance()) + 3;

         for (int chunkX = centerChunk.x - chunkRadius; chunkX <= centerChunk.x + chunkRadius; chunkX++) {
            for (int chunkZ = centerChunk.z - chunkRadius; chunkZ <= centerChunk.z + chunkRadius; chunkZ++) {
               if (mc.world.isChunkLoaded(chunkX, chunkZ)) {
                  WorldChunk chunk = mc.world.getChunk(chunkX, chunkZ);
                  ChunkSection[] sections = chunk.getSectionArray();
                  int startX = chunk.getPos().getStartX();
                  int startZ = chunk.getPos().getStartZ();

                  for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
                     ChunkSection section = sections[sectionIndex];
                     int startY = chunk.getBottomY() + (sectionIndex << 4);
                     if (!section.isEmpty() && section.hasAny(matcher)) {
                        for (int localY = 0; localY < 16; localY++) {
                           int y = startY + localY;

                           for (int localX = 0; localX < 16; localX++) {
                              int x = startX + localX;

                              for (int localZ = 0; localZ < 16; localZ++) {
                                 int z = startZ + localZ;
                                 if (matcher.test(section.getBlockState(localX, localY, localZ))) {
                                    found.add(new BlockPos(x, y, z));
                                    if (found.size() >= limit) {
                                       return found;
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         return found;
      } else {
         return found;
      }
   }
}
