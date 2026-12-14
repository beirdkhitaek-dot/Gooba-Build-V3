package ru.avdeeeeeva.utils.other;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.IntPredicate;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.FixedBiomeSource;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.world.gen.chunk.GenerationShapeConfig;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.ChunkNoiseSampler;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSetKeys;
import net.minecraft.structure.StructureSet;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.biome.source.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.gen.chunk.AquiferSampler.FluidLevel;
import net.minecraft.world.gen.chunk.AquiferSampler.FluidLevelSampler;
import net.minecraft.world.gen.densityfunction.DensityFunction.NoisePos;
import net.minecraft.world.gen.densityfunction.DensityFunctionTypes.Beardifying;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import ru.avdeeeeeva.mixin.ChunkNoiseSamplerAccessor;

public final class SeedTerrain {
   private static WrapperLookup registries;
   public static Function<ChunkNoiseSampler, BlockState> sampleFunction = s -> ((ChunkNoiseSamplerAccessor)s).goobaa$sampleBlockState();
   public final ChunkGeneratorSettings settings;
   public final NoiseConfig noiseConfig;
   public final NoiseChunkGenerator generator;
   private final FluidLevelSampler fluidLevelSampler;
   private static final Set<RegistryKey<Biome>> VILLAGE_BIOMES = Set.of(
      BiomeKeys.PLAINS, BiomeKeys.MEADOW, BiomeKeys.DESERT, BiomeKeys.SAVANNA, BiomeKeys.TAIGA, BiomeKeys.SNOWY_PLAINS
   );
   private final long seed;
   private final MultiNoiseBiomeSource biomeSource;
   private final RandomSpreadStructurePlacement villagePlacement;
   private final Map<Long, Boolean> villageCache = new ConcurrentHashMap<>();
   private static final HeightLimitView OVERWORLD_HEIGHT = HeightLimitView.create(-64, 384);

   private SeedTerrain(long seed) {
      synchronized (SeedTerrain.class) {
         if (registries == null) {
            registries = BuiltinRegistries.createWrapperLookup();
         }
      }

      RegistryEntry<ChunkGeneratorSettings> entry = registries.getOrThrow(RegistryKeys.CHUNK_GENERATOR_SETTINGS).getOrThrow(ChunkGeneratorSettings.OVERWORLD);
      RegistryEntry<Biome> plains = registries.getOrThrow(RegistryKeys.BIOME).getOrThrow(BiomeKeys.PLAINS);
      this.settings = (ChunkGeneratorSettings)entry.value();
      FluidLevel lava = new FluidLevel(-54, Blocks.LAVA.getDefaultState());
      FluidLevel water = new FluidLevel(this.settings.seaLevel(), this.settings.defaultFluid());
      int lavaLevel = Math.min(-54, this.settings.seaLevel());
      this.fluidLevelSampler = (x, y, z) -> y < lavaLevel ? lava : water;
      this.noiseConfig = NoiseConfig.create(this.settings, registries.getOrThrow(RegistryKeys.NOISE_PARAMETERS), seed);
      this.generator = new NoiseChunkGenerator(new FixedBiomeSource(plains), entry);
      this.seed = seed;
      this.biomeSource = MultiNoiseBiomeSource.create(registries.getOrThrow(RegistryKeys.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
      StructureSet villages = (StructureSet)registries.getOrThrow(RegistryKeys.STRUCTURE_SET).getOrThrow(StructureSetKeys.VILLAGES).value();
      this.villagePlacement = (RandomSpreadStructurePlacement)villages.placement();
   }

   public boolean isNearVillage(int chunkX, int chunkZ, int radius) {
      int spacing = this.villagePlacement.getSpacing();
      int minRX = Math.floorDiv(chunkX - radius, spacing);
      int maxRX = Math.floorDiv(chunkX + radius, spacing);
      int minRZ = Math.floorDiv(chunkZ - radius, spacing);
      int maxRZ = Math.floorDiv(chunkZ + radius, spacing);

      for (int rx = minRX; rx <= maxRX; rx++) {
         for (int rz = minRZ; rz <= maxRZ; rz++) {
            ChunkPos start = this.villagePlacement.getStartChunk(this.seed, rx * spacing, rz * spacing);
            if (Math.abs(start.x - chunkX) <= radius
               && Math.abs(start.z - chunkZ) <= radius
               && this.villageCache.computeIfAbsent(start.toLong(), k -> this.hasVillage(start))) {
               return true;
            }
         }
      }

      return false;
   }

   private boolean hasVillage(ChunkPos start) {
      int x = start.getCenterX();
      int z = start.getCenterZ();
      int y = this.generator.getHeight(x, z, Type.WORLD_SURFACE_WG, OVERWORLD_HEIGHT, this.noiseConfig);
      RegistryEntry<Biome> biome = this.biomeSource
         .getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(z), this.noiseConfig.getMultiNoiseSampler());
      Optional<RegistryKey<Biome>> key = biome.getKey();
      return key.map(VILLAGE_BIOMES::contains).orElse(false);
   }

   public static SeedTerrain create(long seed) {
      return new SeedTerrain(seed);
   }

   public void sampleChunk(ChunkPos cp, HeightLimitView world, IntPredicate sectionFilter, SeedTerrain.BlockFilter filter, SeedTerrain.Result result) {
      GenerationShapeConfig shape = this.settings.generationShapeConfig().trimHeight(world);
      int cellW = shape.horizontalCellBlockCount();
      int cellH = shape.verticalCellBlockCount();
      int cellsXZ = 16 / cellW;
      int minCellY = MathHelper.floorDiv(shape.minimumY(), cellH);
      int cellCountY = MathHelper.floorDiv(shape.height(), cellH);
      int startX = cp.getStartX();
      int startZ = cp.getStartZ();
      ChunkNoiseSampler sampler = new ChunkNoiseSampler(
         cellsXZ, this.noiseConfig, startX, startZ, shape, SeedTerrain.NoBeard.INSTANCE, this.settings, this.fluidLevelSampler, Blender.getNoBlending()
      );
      sampler.sampleStartDensity();

      try {
         for (int cx = 0; cx < cellsXZ; cx++) {
            sampler.sampleEndDensity(cx);

            for (int cz = 0; cz < cellsXZ; cz++) {
               for (int cy = cellCountY - 1; cy >= 0; cy--) {
                  int cellBaseY = (minCellY + cy) * cellH;
                  if (sectionFilter.test(cellBaseY >> 4)) {
                     sampler.onSampledCellCorners(cy, cz);

                     for (int by = cellH - 1; by >= 0; by--) {
                        int y = cellBaseY + by;
                        sampler.interpolateY(y, (double)by / cellH);

                        for (int bx = 0; bx < cellW; bx++) {
                           int x = cx * cellW + bx;
                           sampler.interpolateX(startX + x, (double)bx / cellW);

                           for (int bz = 0; bz < cellW; bz++) {
                              int z = cz * cellW + bz;
                              if (filter.test(x, y, z)) {
                                 sampler.interpolateZ(startZ + z, (double)bz / cellW);
                                 if (result.accept(x, y, z, sampleFunction.apply(sampler))) {
                                    return;
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }

            sampler.swapBuffers();
         }
      } finally {
         sampler.stopInterpolation();
      }
   }

   public interface BlockFilter {
      boolean test(int var1, int var2, int var3);
   }

   private static enum NoBeard implements Beardifying {
      INSTANCE;

      public double sample(NoisePos pos) {
         return 0.0;
      }

      public double minValue() {
         return 0.0;
      }

      public double maxValue() {
         return 0.0;
      }

      private static SeedTerrain.NoBeard[] $values() {
         return new SeedTerrain.NoBeard[]{INSTANCE};
      }
   }

   public interface Result {
      boolean accept(int var1, int var2, int var3, BlockState var4);
   }
}
