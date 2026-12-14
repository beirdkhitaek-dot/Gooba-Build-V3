package ru.avdeeeeeva.module.impl.donut;

import java.util.EnumMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.biome.Biome;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.block.CropBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.block.BlockState;
import net.minecraft.state.property.Properties;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.state.property.IntProperty;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos.Mutable;

@Environment(EnvType.CLIENT)
final class GrowthEvidence {
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final Direction[] HORIZONTAL = new Direction[]{
      Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
   };
   private final EnumMap<GrowthEvidence.Kind, GrowthEvidence.Sample> samples = new EnumMap<>(GrowthEvidence.Kind.class);
   private boolean unspreadDirt;
   private int highestY;

   static GrowthEvidence scan(ClientWorld world, WorldChunk chunk, boolean donut, int kelpUpdates) {
      GrowthEvidence evidence = new GrowthEvidence();
      evidence.highestY = world.getBottomY();
      Mutable pos = new Mutable();
      int startX = chunk.getPos().getStartX();
      int startZ = chunk.getPos().getStartZ();
      ChunkSection[] sections = chunk.getSectionArray();
      boolean[][] seenSurface = new boolean[16][16];

      for (int index = sections.length - 1; index >= 0; index--) {
         ChunkSection section = sections[index];
         if (!section.isEmpty()) {
            int baseY = world.getBottomSectionCoord() + index << 4;

            for (int y = 15; y >= 0; y--) {
               for (int z = 0; z < 16; z++) {
                  for (int x = 0; x < 16; x++) {
                     BlockState state = section.getBlockState(x, y, z);
                     if (!state.isAir()) {
                        pos.set(startX + x, baseY + y, startZ + z);
                        if (!seenSurface[x][z]) {
                           seenSurface[x][z] = true;
                           evidence.highestY = Math.max(evidence.highestY, pos.getY());
                           evidence.sampleClimate(world, pos, state);
                        }

                        if (affectsGrowth(state)) {
                           evidence.sampleGrowth(world, pos, state, donut);
                        }
                     }
                  }
               }
            }
         }
      }

      if (donut && evidence.samples.containsKey(GrowthEvidence.Kind.KELP)) {
         for (int i = 0; i < kelpUpdates; i++) {
            evidence.add(GrowthEvidence.Kind.KELP, 1.0);
         }
      }

      return evidence;
   }

   private void sampleClimate(ClientWorld world, BlockPos pos, BlockState state) {
      BlockPos above = pos.up();
      if (state.isOf(Blocks.SNOW)) {
         this.add(GrowthEvidence.Kind.SNOW, 1.0);
      } else if (world.getBlockState(above).isAir() && ((Biome)world.getBiome(above).value()).canSetSnow(world, above)) {
         this.add(GrowthEvidence.Kind.SNOW, 0.0);
      }

      if (state.isOf(Blocks.WATER) || state.isOf(Blocks.ICE)) {
         Biome biome = (Biome)world.getBiome(pos).value();
         if (state.isOf(Blocks.WATER)) {
            if (world.getBlockState(above).isAir() && biome.canSetIce(world, pos)) {
               this.add(GrowthEvidence.Kind.ICE, 0.0);
            }
         } else if (biome.isCold(pos, world.getSeaLevel())
            && (world.getFluidState(pos.down()).isIn(FluidTags.WATER) || hasWaterNeighbor(world, pos))) {
            this.add(GrowthEvidence.Kind.ICE, 1.0);
         }
      }
   }

   private static boolean hasWaterNeighbor(ClientWorld world, BlockPos pos) {
      for (Direction side : HORIZONTAL) {
         if (world.getFluidState(pos.offset(side)).isIn(FluidTags.WATER)) {
            return true;
         }
      }

      return false;
   }

   private void sampleGrowth(ClientWorld world, BlockPos pos, BlockState state, boolean donut) {
      Block block = state.getBlock();
      if (block == Blocks.GRASS_BLOCK || block == Blocks.MYCELIUM) {
         this.add(block == Blocks.GRASS_BLOCK ? GrowthEvidence.Kind.GRASS : GrowthEvidence.Kind.MYCELIUM, 1.0);
      } else if (block == Blocks.DIRT) {
         this.sampleDirt(world, pos);
      } else if (block == Blocks.KELP) {
         boolean waterAbove = world.getBlockState(pos.up()).isOf(Blocks.WATER);
         int height = height(world, pos, Blocks.KELP_PLANT, Direction.DOWN, 3);
         if (donut) {
            if (height >= 3) {
               this.add(GrowthEvidence.Kind.KELP, 1.0);
            } else if (waterAbove) {
               this.add(GrowthEvidence.Kind.KELP, 0.0);
            }
         } else {
            boolean reachedSurface = world.getBlockState(pos.up()).isAir();
            this.add(GrowthEvidence.Kind.KELP, reachedSurface && height >= 3 ? 1.0 : ((Integer)state.get(Properties.AGE_25)).intValue() / 25.0);
         }
      } else if (block == Blocks.VINE) {
         if (!world.getBlockState(pos.down()).isOf(block)) {
            this.add(GrowthEvidence.Kind.VINE, Math.min(1.0, (AmethystLeakScan.hangingVine(world, pos) - 1) / 11.0));
         }
      } else if (block != Blocks.BAMBOO && block != Blocks.BAMBOO_SAPLING) {
         if (block == Blocks.SUGAR_CANE) {
            this.sampleColumn(world, pos, block, GrowthEvidence.Kind.CANE, Direction.UP, 3);
         } else if (block != Blocks.CACTUS && block != Blocks.CACTUS_FLOWER) {
            if (block == Blocks.COCOA) {
               this.addAge(GrowthEvidence.Kind.COCOA, state, Properties.AGE_2, 2);
            } else if (block == Blocks.NETHER_WART) {
               this.addAge(GrowthEvidence.Kind.WART, state, Properties.AGE_3, 3);
            } else if (block == Blocks.SWEET_BERRY_BUSH) {
               this.addAge(GrowthEvidence.Kind.BERRY, state, Properties.AGE_3, 3);
            } else if (block == Blocks.PITCHER_CROP) {
               if (state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
                  this.addAge(GrowthEvidence.Kind.PITCHER, state, Properties.AGE_4, 4);
               }
            } else if (block != Blocks.TORCHFLOWER && block != Blocks.TORCHFLOWER_CROP) {
               if (block instanceof CropBlock crop) {
                  this.add(GrowthEvidence.Kind.CROP, (double)crop.getAge(state) / crop.getMaxAge());
               } else if (block == Blocks.MELON_STEM || block == Blocks.PUMPKIN_STEM) {
                  this.add(GrowthEvidence.Kind.STEM, ((Integer)state.get(Properties.AGE_7)).intValue() / 8.0);
               } else if (block == Blocks.ATTACHED_MELON_STEM || block == Blocks.ATTACHED_PUMPKIN_STEM) {
                  this.add(GrowthEvidence.Kind.STEM, 1.0);
               } else if (block == Blocks.TWISTING_VINES || block == Blocks.WEEPING_VINES) {
                  this.add(GrowthEvidence.Kind.NETHER_VINE, tipMaturity(state));
               } else if (block == Blocks.CAVE_VINES || block == Blocks.CAVE_VINES_PLANT) {
                  double maturity = state.get(Properties.BERRIES) ? 1.0 : 0.0;
                  if (block == Blocks.CAVE_VINES) {
                     maturity = Math.max(maturity, tipMaturity(state));
                  }

                  this.add(GrowthEvidence.Kind.CAVE_VINE, maturity);
               } else if (block == Blocks.BUDDING_AMETHYST) {
                  this.sampleAmethyst(world, pos);
               }
            } else {
               this.add(
                  GrowthEvidence.Kind.TORCHFLOWER,
                  block == Blocks.TORCHFLOWER ? 1.0 : ((Integer)state.get(Properties.AGE_1)).intValue() / 2.0
               );
            }
         } else if (block == Blocks.CACTUS_FLOWER) {
            this.add(GrowthEvidence.Kind.CACTUS, 1.0);
         } else if (!world.getBlockState(pos.up()).isOf(Blocks.CACTUS_FLOWER)) {
            this.sampleColumn(world, pos, block, GrowthEvidence.Kind.CACTUS, Direction.UP, 3);
         }
      } else if (block == Blocks.BAMBOO_SAPLING) {
         this.add(GrowthEvidence.Kind.BAMBOO, 0.0);
      } else {
         this.sampleColumn(world, pos, block, GrowthEvidence.Kind.BAMBOO, Direction.UP, 16);
      }
   }

   private void sampleDirt(ClientWorld world, BlockPos pos) {
      BlockPos above = pos.up();
      BlockState cover = world.getBlockState(above);
      boolean thinSnow = cover.isOf(Blocks.SNOW) && (Integer)cover.get(Properties.LAYERS) == 1;
      if (thinSnow || !cover.getFluidState().isIn(FluidTags.WATER) && cover.getOpacity() < 15) {
         boolean grass = false;
         boolean mycelium = false;
         Mutable source = new Mutable();

         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               for (int dy = -1; dy <= 3; dy++) {
                  source.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                  BlockState neighbor = world.getBlockState(source);
                  boolean grassSource = neighbor.isOf(Blocks.GRASS_BLOCK);
                  boolean myceliumSource = neighbor.isOf(Blocks.MYCELIUM);
                  if ((grassSource || myceliumSource) && world.getLightLevel(source.up()) >= 9) {
                     grass |= grassSource;
                     mycelium |= myceliumSource;
                  }
               }
            }
         }

         if (grass) {
            this.add(GrowthEvidence.Kind.GRASS, 0.0);
         }

         if (mycelium) {
            this.add(GrowthEvidence.Kind.MYCELIUM, 0.0);
         }

         this.unspreadDirt |= grass || mycelium;
      }
   }

   private void sampleAmethyst(ClientWorld world, BlockPos pos) {
      for (Direction side : DIRECTIONS) {
         BlockState neighbor = world.getBlockState(pos.offset(side));
         if (neighbor.contains(Properties.FACING) && neighbor.get(Properties.FACING) == side) {
            if (neighbor.isOf(Blocks.AMETHYST_CLUSTER)) {
               this.add(GrowthEvidence.Kind.AMETHYST, 1.0);
            } else if (neighbor.isOf(Blocks.LARGE_AMETHYST_BUD)) {
               this.add(GrowthEvidence.Kind.AMETHYST, 0.75);
            } else if (neighbor.isOf(Blocks.MEDIUM_AMETHYST_BUD)) {
               this.add(GrowthEvidence.Kind.AMETHYST, 0.5);
            } else if (neighbor.isOf(Blocks.SMALL_AMETHYST_BUD)) {
               this.add(GrowthEvidence.Kind.AMETHYST, 0.25);
            }
         } else if (neighbor.isAir() || neighbor.isOf(Blocks.WATER) && neighbor.getFluidState().isStill()) {
            this.add(GrowthEvidence.Kind.AMETHYST, 0.0);
         }
      }
   }

   private void sampleColumn(ClientWorld world, BlockPos tip, Block block, GrowthEvidence.Kind kind, Direction growth, int maximum) {
      BlockState next = world.getBlockState(tip.offset(growth));
      if (!next.isOf(block)) {
         int height = height(world, tip, block, growth.getOpposite(), maximum);
         boolean stopped = kind == GrowthEvidence.Kind.BAMBOO && (Integer)world.getBlockState(tip).get(Properties.STAGE) == 1;
         this.add(kind, stopped ? 1.0 : (double)(height - 1) / (maximum - 1));
      }
   }

   private static double tipMaturity(BlockState state) {
      return ((Integer)state.get(Properties.AGE_25)).intValue() / 25.0;
   }

   private static int height(ClientWorld world, BlockPos tip, Block body, Direction direction, int maximum) {
      int height = 1;

      while (height < maximum && world.getBlockState(tip.offset(direction, height)).isOf(body)) {
         height++;
      }

      return height;
   }

   private void addAge(GrowthEvidence.Kind kind, BlockState state, IntProperty age, int max) {
      this.add(kind, (double)((Integer)state.get(age)).intValue() / max);
   }

   private void add(GrowthEvidence.Kind kind, double maturity) {
      GrowthEvidence.Sample sample = this.samples.computeIfAbsent(kind, ignored -> new GrowthEvidence.Sample());
      sample.maturity += maturity;
      sample.count++;
   }

   void addTo(Map<GrowthEvidence.Kind, GrowthEvidence.Sample> totals) {
      this.samples.forEach((kind, sample) -> {
         GrowthEvidence.Sample total = totals.computeIfAbsent(kind, ignored -> new GrowthEvidence.Sample());
         total.maturity = total.maturity + sample.maturity;
         total.count = total.count + sample.count;
      });
   }

   double differenceFrom(Map<GrowthEvidence.Kind, GrowthEvidence.Sample> nearby) {
      double delta = 0.0;
      int matches = 0;

      for (Entry<GrowthEvidence.Kind, GrowthEvidence.Sample> entry : this.samples.entrySet()) {
         GrowthEvidence.Sample baseline = nearby.get(entry.getKey());
         if (baseline != null) {
            GrowthEvidence.Sample candidate = entry.getValue();
            delta += candidate.maturity / candidate.count - baseline.maturity / baseline.count;
            matches++;
         }
      }

      return matches == 0 ? 0.0 : 100.0 * delta / matches;
   }

   boolean unspreadDirt() {
      return this.unspreadDirt;
   }

   int highestY() {
      return this.highestY;
   }

   static boolean affectsGrowth(BlockState state) {
      Block block = state.getBlock();
      return block instanceof CropBlock
         || block == Blocks.DIRT
         || block == Blocks.GRASS_BLOCK
         || block == Blocks.MYCELIUM
         || block == Blocks.SNOW
         || block == Blocks.ICE
         || block == Blocks.WATER
         || block == Blocks.KELP
         || block == Blocks.KELP_PLANT
         || block == Blocks.VINE
         || block == Blocks.BAMBOO
         || block == Blocks.BAMBOO_SAPLING
         || block == Blocks.SUGAR_CANE
         || block == Blocks.CACTUS
         || block == Blocks.CACTUS_FLOWER
         || block == Blocks.COCOA
         || block == Blocks.NETHER_WART
         || block == Blocks.SWEET_BERRY_BUSH
         || block == Blocks.PITCHER_CROP
         || block == Blocks.TORCHFLOWER
         || block == Blocks.TORCHFLOWER_CROP
         || block == Blocks.MELON_STEM
         || block == Blocks.PUMPKIN_STEM
         || block == Blocks.ATTACHED_MELON_STEM
         || block == Blocks.ATTACHED_PUMPKIN_STEM
         || block == Blocks.TWISTING_VINES
         || block == Blocks.WEEPING_VINES
         || block == Blocks.CAVE_VINES
         || block == Blocks.CAVE_VINES_PLANT
         || block == Blocks.BUDDING_AMETHYST
         || block == Blocks.AMETHYST_CLUSTER
         || block == Blocks.LARGE_AMETHYST_BUD
         || block == Blocks.MEDIUM_AMETHYST_BUD
         || block == Blocks.SMALL_AMETHYST_BUD;
   }

   static enum Kind {
      GRASS,
      MYCELIUM,
      SNOW,
      ICE,
      KELP,
      VINE,
      BAMBOO,
      CANE,
      CACTUS,
      COCOA,
      CROP,
      STEM,
      WART,
      BERRY,
      PITCHER,
      TORCHFLOWER,
      NETHER_VINE,
      CAVE_VINE,
      AMETHYST;
   }

   static final class Sample {
      double maturity;
      int count;
   }
}
