package ru.avdeeeeeva.module.impl.donut;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.LightType;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.block.BlockState;
import net.minecraft.state.property.Properties;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Type;

@Environment(EnvType.CLIENT)
final class AmethystLeakScan {
   private static final int MIN_Y = -64;
   private static final int MAX_Y = 64;
   private static final int GENERATED_VINE = 5;

   private AmethystLeakScan() {
   }

   static BlockPos paletteLeak(WorldChunk chunk) {
      ChunkSection[] sections = chunk.getSectionArray();
      int bottomY = chunk.getBottomY();
      ChunkPos pos = chunk.getPos();

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         int sectionY = bottomY + (i << 4);
         if (section != null && sectionY <= 64 && sectionY + 15 >= -64 && section.hasAny(AmethystLeakScan::isBud) && !hasVisibleBud(section)) {
            BlockPos marker = pickMarker(chunk, section, sectionY, pos);
            return marker != null ? marker : new BlockPos(pos.getStartX() + 8, sectionY + 8, pos.getStartZ() + 8);
         }
      }

      return null;
   }

   static void hiddenBuds(World world, WorldChunk chunk, Set<BlockPos> out, int limit) {
      ChunkSection[] sections = chunk.getSectionArray();
      int minSectionY = chunk.getBottomSectionCoord();
      ChunkPos pos = chunk.getPos();
      AmethystLeakScan.LightCache light = new AmethystLeakScan.LightCache(world, pos.x, pos.z, minSectionY, sections.length);
      Mutable cursor = new Mutable();
      Mutable nb = new Mutable();

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         if (section != null && !section.isEmpty() && !light.quiet(i) && section.hasAny(AmethystLeakScan::isGeode)) {
            int baseY = (minSectionY + i) * 16;

            for (int ly = 0; ly < 16; ly++) {
               for (int lz = 0; lz < 16; lz++) {
                  for (int lx = 0; lx < 16; lx++) {
                     BlockState state = section.getBlockState(lx, ly, lz);
                     if (state.getLuminance() <= 0) {
                        int x = pos.getStartX() + lx;
                        int y = baseY + ly;
                        int z = pos.getStartZ() + lz;
                        int value = light.get(x, y, z);
                        int brightest = light.brightestAround(x, y, z);
                        cursor.set(x, y, z);
                        if (value == 0
                           ? (brightest == 4 || brightest == 3)
                              && isOpen(state)
                              && touchesGeode(world, cursor, nb)
                              && litOpening(world, light, cursor, nb, brightest)
                           : isBudLight(value)
                              && brightest < value
                              && touchesGeode(world, cursor, nb)
                              && (value != 4 || !besideDarkOpening(world, light, cursor, nb))) {
                           out.add(cursor.toImmutable());
                           if (out.size() >= limit) {
                              return;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean litOpening(World world, AmethystLeakScan.LightCache light, BlockPos pos, Mutable nb, int brightest) {
      for (Direction d : Direction.values()) {
         nb.set(pos, d);
         if (light.get(nb.getX(), nb.getY(), nb.getZ()) == brightest && isOpen(world.getBlockState(nb))) {
            return true;
         }
      }

      return false;
   }

   private static boolean besideDarkOpening(World world, AmethystLeakScan.LightCache light, BlockPos pos, Mutable nb) {
      for (Direction d : Direction.values()) {
         nb.set(pos, d);
         if (light.get(nb.getX(), nb.getY(), nb.getZ()) == 0) {
            BlockState state = world.getBlockState(nb);
            if (isOpen(state) && !state.isOf(Blocks.VOID_AIR)) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean isOpen(BlockState state) {
      return state.isAir() || state.isOf(Blocks.AMETHYST_CLUSTER) || state.isOf(Blocks.WATER);
   }

   static AmethystLeakScan.GrowthSignal growthSignal(World world, WorldChunk chunk, Set<BlockPos> touching, int cap) {
      ChunkSection[] sections = chunk.getSectionArray();
      int bottomY = chunk.getBottomY();
      ChunkPos pos = chunk.getPos();
      Set<Long> stone = new HashSet<>();
      Mutable nb = new Mutable();
      int hives = 0;
      int vines = 0;

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         int sectionY = bottomY + (i << 4);
         if (section != null && !section.isEmpty()) {
            boolean amethystRange = sectionY <= 64 && sectionY + 15 >= -64;
            if (section.hasAny(s -> amethystRange && isAmethystSignal(s) || isHive(s) || s.isOf(Blocks.VINE))) {
               for (int ly = 0; ly < 16; ly++) {
                  for (int lz = 0; lz < 16; lz++) {
                     for (int lx = 0; lx < 16; lx++) {
                        BlockState state = section.getBlockState(lx, ly, lz);
                        if (amethystRange && isAmethystSignal(state)) {
                           int x = pos.getStartX() + lx;
                           int y = sectionY + ly;
                           int z = pos.getStartZ() + lz;
                           boolean touches = false;

                           for (Direction d : Direction.values()) {
                              nb.set(x + d.getOffsetX(), y + d.getOffsetY(), z + d.getOffsetZ());
                              if (world.getBlockState(nb).isOf(Blocks.STONE)) {
                                 stone.add(nb.asLong());
                                 touches = true;
                              }
                           }

                           if (touches && touching != null && touching.size() < cap) {
                              touching.add(new BlockPos(x, y, z));
                           }
                        } else if (isHive(state) && (Integer)state.get(Properties.HONEY_LEVEL) >= 5) {
                           hives++;
                        } else if (state.isOf(Blocks.VINE)) {
                           nb.set(pos.getStartX() + lx, sectionY + ly, pos.getStartZ() + lz);
                           if (hangingVine(world, nb) > 5) {
                              vines++;
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return stone.isEmpty() && hives == 0 && vines == 0 ? AmethystLeakScan.GrowthSignal.NONE : new AmethystLeakScan.GrowthSignal(stone.size(), hives, vines);
   }

   static int hangingVine(World world, BlockPos tip) {
      if (world.getBlockState(tip.down()).isOf(Blocks.VINE)) {
         return 0;
      } else {
         int length = 0;
         Mutable at = tip.mutableCopy();

         while (world.getBlockState(at).isOf(Blocks.VINE) && hangsFree(world, at)) {
            length++;
            at.move(Direction.UP);
         }

         return length;
      }
   }

   private static boolean hangsFree(World world, BlockPos pos) {
      for (Direction side : Type.HORIZONTAL) {
         BlockState beside = world.getBlockState(pos.offset(side));
         if (!beside.isAir() && !beside.isOf(Blocks.VINE)) {
            return false;
         }
      }

      return true;
   }

   private static boolean isAmethystSignal(BlockState state) {
      return isGeode(state) || isBud(state) || state.isOf(Blocks.AMETHYST_CLUSTER);
   }

   private static boolean isHive(BlockState state) {
      return state.isOf(Blocks.BEEHIVE) || state.isOf(Blocks.BEE_NEST);
   }

   private static boolean hasVisibleBud(ChunkSection section) {
      for (int ly = 0; ly < 16; ly++) {
         for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
               if (isBud(section.getBlockState(lx, ly, lz))) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static BlockPos pickMarker(WorldChunk chunk, ChunkSection section, int sectionY, ChunkPos pos) {
      Mutable nb = new Mutable();
      BlockPos best = null;
      int bestScore = Integer.MAX_VALUE;

      for (int ly = 0; ly < 16; ly++) {
         for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
               if (section.getBlockState(lx, ly, lz).isAir()) {
                  int x = pos.getStartX() + lx;
                  int y = sectionY + ly;
                  int z = pos.getStartZ() + lz;

                  for (Direction d : Direction.values()) {
                     int nx = x + d.getOffsetX();
                     int nz = z + d.getOffsetZ();
                     if (nx >> 4 == pos.x && nz >> 4 == pos.z && isGeode(chunk.getBlockState(nb.set(nx, y + d.getOffsetY(), nz)))) {
                        int score = scatter(x, y, z);
                        if (score < bestScore) {
                           bestScore = score;
                           best = new BlockPos(x, y, z);
                        }
                        break;
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private static int scatter(int x, int y, int z) {
      long h = x * -7046029254386353131L ^ y * -4417276706812531889L ^ z * 1609587929392839161L;
      h ^= h >>> 29;
      h *= -4658895280553007687L;
      h ^= h >>> 32;
      return (int)Math.floorMod(h, 100L);
   }

   private static boolean isBudLight(int light) {
      return light == 1 || light == 2 || light == 4 || light == 5;
   }

   private static boolean touchesGeode(World world, BlockPos pos, Mutable nb) {
      for (Direction d : Direction.values()) {
         if (isGeode(world.getBlockState(nb.set(pos, d)))) {
            return true;
         }
      }

      return false;
   }

   private static boolean isBud(BlockState state) {
      return state.isOf(Blocks.SMALL_AMETHYST_BUD) || state.isOf(Blocks.MEDIUM_AMETHYST_BUD) || state.isOf(Blocks.LARGE_AMETHYST_BUD);
   }

   private static boolean isGeode(BlockState state) {
      return state.isOf(Blocks.AMETHYST_BLOCK) || state.isOf(Blocks.BUDDING_AMETHYST);
   }

   record GrowthSignal(int stone, int fullHives, int longVines) {
      static final AmethystLeakScan.GrowthSignal NONE = new AmethystLeakScan.GrowthSignal(0, 0, 0);

      boolean passes(int threshold, boolean hives) {
         return this.stone >= Math.max(1, threshold) || hives && this.fullHives >= 2 || this.longVines >= 3;
      }
   }

   private static final class LightCache {
      private final ChunkLightingView view;
      private final int chunkX;
      private final int chunkZ;
      private final int minSectionY;
      private final int sectionCount;
      private final ChunkNibbleArray[] layers;
      private final boolean[] fetched;

      LightCache(World world, int chunkX, int chunkZ, int minSectionY, int sectionCount) {
         this.view = world.getLightingProvider().get(LightType.BLOCK);
         this.chunkX = chunkX;
         this.chunkZ = chunkZ;
         this.minSectionY = minSectionY - 1;
         this.sectionCount = sectionCount + 2;
         this.layers = new ChunkNibbleArray[9 * this.sectionCount];
         this.fetched = new boolean[this.layers.length];
      }

      private ChunkNibbleArray layer(int dx, int dz, int section) {
         int slot = ((dx + 1) * 3 + dz + 1) * this.sectionCount + section;
         if (!this.fetched[slot]) {
            this.fetched[slot] = true;
            ChunkNibbleArray data = this.view.getLightSection(ChunkSectionPos.from(this.chunkX + dx, this.minSectionY + section, this.chunkZ + dz));
            this.layers[slot] = data != null && !data.isUninitialized() ? data : null;
         }

         return this.layers[slot];
      }

      int get(int x, int y, int z) {
         int dx = (x >> 4) - this.chunkX;
         int dz = (z >> 4) - this.chunkZ;
         int section = (y >> 4) - this.minSectionY;
         if (dx >= -1 && dx <= 1 && dz >= -1 && dz <= 1 && section >= 0 && section < this.sectionCount) {
            ChunkNibbleArray data = this.layer(dx, dz, section);
            return data == null ? 0 : data.get(x & 15, y & 15, z & 15);
         } else {
            return 0;
         }
      }

      int brightestAround(int x, int y, int z) {
         int best = this.get(x + 1, y, z);
         best = Math.max(best, this.get(x - 1, y, z));
         best = Math.max(best, this.get(x, y + 1, z));
         best = Math.max(best, this.get(x, y - 1, z));
         best = Math.max(best, this.get(x, y, z + 1));
         return Math.max(best, this.get(x, y, z - 1));
      }

      boolean quiet(int sectionIndex) {
         int section = sectionIndex + 1;
         return this.layer(0, 0, section) == null
            && this.layer(0, 0, section - 1) == null
            && this.layer(0, 0, section + 1) == null
            && this.layer(-1, 0, section) == null
            && this.layer(1, 0, section) == null
            && this.layer(0, -1, section) == null
            && this.layer(0, 1, section) == null;
      }
   }
}
