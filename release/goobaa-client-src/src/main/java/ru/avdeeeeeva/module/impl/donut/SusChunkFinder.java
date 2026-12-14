package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.LightType;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.BlockPos.Mutable;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.ScanOrder;
import ru.avdeeeeeva.utils.render.ChunkAreaRenderer;

@ModuleInfo(
   name = "Sus Chunk Finder",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Detects suspicious player-loaded chunks"
)
@Environment(EnvType.CLIENT)
public class SusChunkFinder extends Module {
   private static final int MIN_Y = -64;
   private static final int MAX_Y = 64;
   private static final int SCAN_RADIUS = 8;
   private static final int MAX_HITS_PER_CHUNK = 9000;
   private static final int[][] NEIGHBORS = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
   public final SliderSetting sensitivity = new SliderSetting(this, "Sensitivity", 5.0F, 1.0F, 20.0F, 1.0F);
   public final BooleanSetting newAc = new BooleanSetting(this, "New AC", false);
   public final SliderSetting simulationDistance = new SliderSetting(this, "Growth Range", 5.0F, 2.0F, 16.0F, 1.0F);
   public final ColorSetting chunkColor = new ColorSetting(this, "Chunk Color", 16711680);
   public final SliderSetting alpha = new SliderSetting(this, "Alpha", 200.0F, 0.0F, 255.0F, 1.0F);
   private final Map<ChunkPos, AmethystLeakScan.GrowthSignal> growthScores = new ConcurrentHashMap<>();
   private volatile Set<ChunkPos> growthCells = Collections.emptySet();
   public final Set<Long> queuedChunks = ConcurrentHashMap.newKeySet();
   public final Set<ChunkPos> notifiedChunks = ConcurrentHashMap.newKeySet();
   public final Set<ChunkPos> markedChunks = ConcurrentHashMap.newKeySet();
   public final Set<ChunkPos> ungrownChunks = ConcurrentHashMap.newKeySet();
   public final Set<ChunkPos> confirmedGrownChunks = ConcurrentHashMap.newKeySet();
   public final Map<ChunkPos, Integer> geodeChunkHits = new ConcurrentHashMap<>();
   public final Map<ChunkPos, Integer> visibleBuddingHits = new ConcurrentHashMap<>();
   public final Map<ChunkPos, Set<BlockPos>> foundPositions = new ConcurrentHashMap<>();
   private static final int WORKERS = 2;
   private final ExecutorService scanExecutor = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "Goobaa-SusChunkFinder-Scanner");
      t.setDaemon(true);
      t.setPriority(1);
      return t;
   });
   private final LinkedBlockingQueue<long[]> scanQueue = new LinkedBlockingQueue<>();
   private final AtomicInteger scannersRunning = new AtomicInteger();
   private volatile List<SusChunkFinder.SusRegion> cachedRegions = Collections.emptyList();
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private int tickCounter;
   private static final int MIN_THRESHOLD = 6;
   private static final SusChunkFinder.Part RUINED = new SusChunkFinder.Part(0, null, 0);
   private final Map<ChunkPos, SusChunkFinder.Raw> raw = new ConcurrentHashMap<>();
   private int appliedThreshold = -1;

   public Set<ChunkPos> flaggedChunks() {
      Set<ChunkPos> cells = new HashSet<>(this.growthCells);

      for (SusChunkFinder.SusRegion region : this.cachedRegions) {
         for (int cx = region.minChunkX(); cx <= region.maxChunkX(); cx++) {
            for (int cz = region.minChunkZ(); cz <= region.maxChunkZ(); cz++) {
               cells.add(new ChunkPos(cx, cz));
            }
         }
      }

      return cells;
   }

   public int getEffectiveScanRadius() {
      if (mc.options == null) {
         return 16;
      } else {
         try {
            return Math.max(2, Math.min(32, (Integer)mc.options.getViewDistance().getValue()));
         } catch (Throwable var2) {
            return 16;
         }
      }
   }

   public int getEffectiveSusRadius() {
      return Math.round(this.simulationDistance.getValue());
   }

   @Override
   protected void onEnable() {
      this.scanQueue.clear();
      this.queuedChunks.clear();
      this.foundPositions.clear();
      this.geodeChunkHits.clear();
      this.visibleBuddingHits.clear();
      this.markedChunks.clear();
      this.ungrownChunks.clear();
      this.confirmedGrownChunks.clear();
      this.notifiedChunks.clear();
      this.raw.clear();
      this.growthScores.clear();
      this.growthCells = Collections.emptySet();
      this.tickCounter = 0;
      this.enqueueFullScan();
   }

   @Override
   protected void onDisable() {
      this.scanQueue.clear();
      this.queuedChunks.clear();
      this.foundPositions.clear();
      this.geodeChunkHits.clear();
      this.visibleBuddingHits.clear();
      this.markedChunks.clear();
      this.ungrownChunks.clear();
      this.confirmedGrownChunks.clear();
      this.notifiedChunks.clear();
      this.raw.clear();
      this.growthScores.clear();
      this.growthCells = Collections.emptySet();
      this.cachedRegions = Collections.emptyList();
   }

   private void enqueueFullScan() {
      if (mc.player != null && mc.world != null) {
         this.scanQueue.clear();
         this.queuedChunks.clear();

         for (ChunkPos cp : ScanOrder.around(this.getEffectiveScanRadius())) {
            this.enqueueChunk(cp.x, cp.z);
         }
      }
   }

   public void enqueueChunk(int x, int z) {
      long key = encodeChunk(x, z);
      if (this.queuedChunks.add(key)) {
         this.scanQueue.offer(new long[]{x, z});
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (mc.world != null) {
         BlockPos pos = event.getPos();
         int cx = pos.getX() >> 4;
         int cz = pos.getZ() >> 4;
         this.enqueueChunk(cx, cz);
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         this.tickCounter++;
         int threshold = this.threshold();
         if (threshold != this.appliedThreshold) {
            boolean first = this.appliedThreshold < 0;
            this.appliedThreshold = threshold;
            if (!first) {
               this.reclassifyAll(threshold);
            }
         }

         if (this.tickCounter % 10 == 0) {
            this.pruneFarClusters();
         }

         if (this.tickCounter % 40 == 0) {
            this.enqueueFullScan();
         }

         if (this.tickCounter % 5 == 0) {
            try {
               this.cachedRegions = this.calculateSusRegions();
            } catch (Throwable var4) {
            }

            if (this.newAc.getValue()) {
               this.growthScores.clear();
            }

            this.growthCells = !this.newAc.getValue() ? this.calculateGrowthCells() : Collections.emptySet();
         }

         this.drainScanQueue();
      }
   }

   private void pruneFarClusters() {
      if (mc.player != null) {
         int maxDist = this.getEffectiveScanRadius() + 6;
         ChunkPos playerPos = mc.player.getChunkPos();
         Set<ChunkPos> allKnown = new HashSet<>();
         allKnown.addAll(this.markedChunks);
         allKnown.addAll(this.ungrownChunks);
         allKnown.addAll(this.confirmedGrownChunks);
         allKnown.addAll(this.foundPositions.keySet());
         allKnown.addAll(this.geodeChunkHits.keySet());
         allKnown.addAll(this.visibleBuddingHits.keySet());
         allKnown.addAll(this.raw.keySet());
         allKnown.addAll(this.growthScores.keySet());

         for (ChunkPos cp : allKnown) {
            int dx = Math.abs(cp.x - playerPos.x);
            int dz = Math.abs(cp.z - playerPos.z);
            if (Math.max(dx, dz) > maxDist) {
               this.unloadChunk(cp);
            }
         }
      }
   }

   private int threshold() {
      return Math.max(6, Math.round(this.sensitivity.getValue()) * 3);
   }

   private void classify(ChunkPos pos, SusChunkFinder.Raw result, int threshold) {
      SusChunkFinder.Part standard = result.standard();
      if (standard != null) {
         boolean grown = standard.cluster() != null && standard.hits() >= threshold;
         this.geodeChunkHits.put(pos, grown ? standard.hits() : 0);
         if (grown) {
            this.visibleBuddingHits.put(pos, standard.budding());
            this.foundPositions.put(pos, standard.cluster());
            this.confirmedGrownChunks.add(pos);
            this.ungrownChunks.remove(pos);
            this.notifiedChunks.add(pos);
            return;
         }

         if (!this.confirmedGrownChunks.contains(pos)) {
            this.visibleBuddingHits.put(pos, Math.max(1, standard.budding()));
            this.ungrownChunks.add(pos);
            this.foundPositions.remove(pos);
            this.notifiedChunks.add(pos);
         }
      }

      if (!this.confirmedGrownChunks.contains(pos)) {
         SusChunkFinder.Part light = result.light();
         if (light.cluster() != null && light.hits() >= threshold) {
            this.geodeChunkHits.put(pos, light.hits());
            this.visibleBuddingHits.put(pos, 0);
            this.foundPositions.put(pos, light.cluster());
            this.confirmedGrownChunks.add(pos);
            this.ungrownChunks.remove(pos);
            this.notifiedChunks.add(pos);
         } else if (!this.ungrownChunks.contains(pos)) {
            this.dropResults(pos);
         }
      }
   }

   private void reclassifyAll(int threshold) {
      this.foundPositions.clear();
      this.geodeChunkHits.clear();
      this.visibleBuddingHits.clear();
      this.markedChunks.clear();
      this.ungrownChunks.clear();
      this.confirmedGrownChunks.clear();

      for (Entry<ChunkPos, SusChunkFinder.Raw> entry : this.raw.entrySet()) {
         this.classify(entry.getKey(), entry.getValue(), threshold);
      }

      try {
         this.cachedRegions = this.calculateSusRegions();
      } catch (Throwable var4) {
      }
   }

   private void dropResults(ChunkPos cp) {
      this.foundPositions.remove(cp);
      this.geodeChunkHits.remove(cp);
      this.visibleBuddingHits.remove(cp);
      this.markedChunks.remove(cp);
      this.ungrownChunks.remove(cp);
      this.confirmedGrownChunks.remove(cp);
   }

   public void unloadChunk(ChunkPos cp) {
      this.raw.remove(cp);
      this.growthScores.remove(cp);
      this.foundPositions.remove(cp);
      this.geodeChunkHits.remove(cp);
      this.visibleBuddingHits.remove(cp);
      this.markedChunks.remove(cp);
      this.ungrownChunks.remove(cp);
      this.confirmedGrownChunks.remove(cp);
      this.notifiedChunks.remove(cp);
      this.queuedChunks.remove(encodeChunk(cp.x, cp.z));
   }

   public void drainScanQueue() {
      if (this.isEnabled() && !this.scanQueue.isEmpty()) {
         while (this.scannersRunning.get() < 2) {
            this.scannersRunning.incrementAndGet();
            this.scanExecutor.submit(() -> {
               try {
                  while (this.isEnabled() && !this.scanQueue.isEmpty()) {
                     long[] coords = this.scanQueue.poll();
                     if (coords != null) {
                        int x = (int)coords[0];
                        int z = (int)coords[1];
                        this.queuedChunks.remove(encodeChunk(x, z));
                        World world = mc.world;
                        if (world == null || !world.isChunkLoaded(x, z)) {
                           continue;
                        }

                        WorldChunk chunk = world.getChunkManager().getWorldChunk(x, z, false);
                        if (chunk == null || chunk.isEmpty()) {
                           continue;
                        }

                        try {
                           this.scanChunk(world, chunk);
                        } catch (Throwable var10) {
                        }
                        continue;
                     }
                     break;
                  }
               } finally {
                  this.scannersRunning.decrementAndGet();
               }
            });
         }
      }
   }

   private void scanChunk(World world, WorldChunk chunk) {
      if (chunk != null) {
         ChunkPos pos = chunk.getPos();
         AmethystLeakScan.GrowthSignal signal = !this.newAc.getValue()
            ? AmethystLeakScan.growthSignal(world, chunk, null, 0)
            : AmethystLeakScan.GrowthSignal.NONE;
         if (signal == AmethystLeakScan.GrowthSignal.NONE) {
            this.growthScores.remove(pos);
         } else {
            this.growthScores.put(pos, signal);
         }

         if (!this.confirmedGrownChunks.contains(pos)) {
            BlockPos center = this.findGeodeCenter(world, chunk);
            SusChunkFinder.Part standard = center != null ? this.scanChunkStandardWithCenter(world, chunk, center) : null;
            SusChunkFinder.Part light = this.scanChunkLightOnly(world, chunk);
            if (light == RUINED) {
               this.raw.remove(pos);
               this.unloadChunk(pos);
               return;
            }

            SusChunkFinder.Raw result = new SusChunkFinder.Raw(standard, light);
            this.raw.put(pos, result);
            this.classify(pos, result, this.threshold());
         }
      }
   }

   private Set<ChunkPos> calculateGrowthCells() {
      if (this.growthScores.isEmpty()) {
         return Collections.emptySet();
      } else {
         int threshold = Math.max(1, Math.min(20, Math.round(this.sensitivity.getValue() * 12.0F / 5.0F)));
         List<ChunkPos> flagged = new ArrayList<>();

         for (Entry<ChunkPos, AmethystLeakScan.GrowthSignal> entry : this.growthScores.entrySet()) {
            if (entry.getValue().passes(threshold, true)) {
               flagged.add(entry.getKey());
            }
         }

         if (flagged.isEmpty()) {
            return Collections.emptySet();
         } else {
            flagged.sort((a, b) -> a.x != b.x ? Integer.compare(a.x, b.x) : Integer.compare(a.z, b.z));
            return ChunkRegionJoiner.build(flagged, this.getEffectiveSusRadius());
         }
      }
   }

   private SusChunkFinder.Part scanChunkStandardWithCenter(World world, WorldChunk chunk, BlockPos center) {
      SusChunkFinder.LightCache lights = new SusChunkFinder.LightCache(world);
      ChunkPos chunkPos = chunk.getPos();
      Set<BlockPos> clusterHits = new HashSet<>();
      Set<BlockPos> visibleBudding = new HashSet<>();
      Mutable pos = new Mutable();
      Mutable nbPos = new Mutable();
      int startX = chunkPos.getStartX();
      int startZ = chunkPos.getStartZ();
      int minX = Math.max(startX - 2, center.getX() - 8);
      int maxX = Math.min(startX + 17, center.getX() + 8);
      int minY = Math.max(-64, center.getY() - 8);
      int maxY = Math.min(64, center.getY() + 8);
      int minZ = Math.max(startZ - 2, center.getZ() - 8);
      int maxZ = Math.min(startZ + 17, center.getZ() + 8);

      for (int y = minY; y <= maxY; y++) {
         for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
               pos.set(x, y, z);
               BlockState state = world.getBlockState(pos);
               if (state.isOf(Blocks.RED_CANDLE_CAKE)) {
                  boolean hasOpenNeighbor = false;

                  for (int[] d : NEIGHBORS) {
                     nbPos.set(x + d[0], y + d[1], z + d[2]);
                     BlockState nbState = world.getBlockState(nbPos);
                     if ((
                           nbState.isAir()
                              || nbState.isOf(Blocks.WATER)
                              || nbState.isOf(Blocks.SOUL_SAND)
                              || !nbState.getFluidState().isEmpty()
                        )
                        && !nbState.isOf(Blocks.AMETHYST_CLUSTER)) {
                        hasOpenNeighbor = true;
                        break;
                     }
                  }

                  if (hasOpenNeighbor) {
                     visibleBudding.add(pos.toImmutable());
                  }
               } else if (state.isOf(Blocks.AMETHYST_CLUSTER)) {
                  clusterHits.add(pos.toImmutable());
                  if (clusterHits.size() >= 9000) {
                     break;
                  }
               } else {
                  if (clusterHits.size() >= 9000) {
                     break;
                  }

                  boolean isOpen = state.isAir() || state.isOf(Blocks.WATER) || state.isOf(Blocks.SOUL_SAND);
                  if (!isOpen) {
                     z = this.walkForward(world, lights, x, y, z);
                  } else {
                     int light = lights.get(pos);
                     if (light == 4) {
                        z = this.walkForward(world, lights, x, y, z);
                     } else if (light != 0) {
                        if (light < 4) {
                           z = this.walkForward(world, lights, x, y, z);
                        }
                     } else {
                        int maxNbLight = 0;
                        boolean hasAirNbAtLight4 = false;

                        for (int[] dx : NEIGHBORS) {
                           nbPos.set(x + dx[0], y + dx[1], z + dx[2]);
                           int nbLight = lights.get(nbPos);
                           if (nbLight > maxNbLight) {
                              maxNbLight = nbLight;
                              if (nbLight == 4) {
                                 BlockState nbState = world.getBlockState(nbPos);
                                 if (nbState.isAir() && !nbState.isOf(Blocks.AMETHYST_CLUSTER)) {
                                    hasAirNbAtLight4 = true;
                                 }
                              }
                           }
                        }

                        if (maxNbLight == 4 && hasAirNbAtLight4) {
                           clusterHits.add(pos.toImmutable());
                        }
                     }
                  }
               }
            }
         }
      }

      int thresholdVal = 6;
      List<BlockPos> hitList = new ArrayList<>(clusterHits);
      List<Set<BlockPos>> hitClusters = new ArrayList<>();
      boolean[] visitedHits = new boolean[hitList.size()];

      for (int i = 0; i < hitList.size(); i++) {
         if (!visitedHits[i]) {
            Set<BlockPos> cluster = new HashSet<>();
            Queue<Integer> queue = new ArrayDeque<>();
            queue.add(i);
            visitedHits[i] = true;

            while (!queue.isEmpty()) {
               int currIdx = queue.poll();
               BlockPos currPos = hitList.get(currIdx);
               cluster.add(currPos);

               for (int j = 0; j < hitList.size(); j++) {
                  if (!visitedHits[j]) {
                     BlockPos otherPos = hitList.get(j);
                     if (currPos.getSquaredDistance(otherPos) <= 36.0) {
                        visitedHits[j] = true;
                        queue.add(j);
                     }
                  }
               }
            }

            if (cluster.size() >= thresholdVal) {
               hitClusters.add(cluster);
            }
         }
      }

      Set<BlockPos> largestCluster = null;
      int maxClusterHits = 0;

      for (Set<BlockPos> c : hitClusters) {
         if (c.size() > maxClusterHits) {
            maxClusterHits = c.size();
            largestCluster = c;
         }
      }

      return new SusChunkFinder.Part(largestCluster != null ? maxClusterHits : 0, largestCluster, visibleBudding.size());
   }

   private SusChunkFinder.Part scanChunkLightOnly(World world, WorldChunk chunk) {
      SusChunkFinder.LightCache lights = new SusChunkFinder.LightCache(world);
      ChunkPos chunkPos = chunk.getPos();
      int startX = chunkPos.getStartX();
      int startZ = chunkPos.getStartZ();
      Mutable pos = new Mutable();
      Mutable nbPos = new Mutable();
      List<BlockPos> candidatePositions = new ArrayList<>();
      Set<Long> light6Sections = new HashSet<>();
      ChunkSection[] sections = chunk.getSectionArray();
      int bottomY = chunk.getBottomY();

      for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
         ChunkSection section = sections[sectionIndex];
         if (section != null && !section.isEmpty()) {
            int sectionY = bottomY + (sectionIndex << 4);
            if (sectionY <= 64 && sectionY + 15 >= -64) {
               if (section.hasAny(s -> s.isOf(Blocks.MAGMA_BLOCK) || s.isOf(Blocks.CRYING_OBSIDIAN))) {
                  return RUINED;
               }

               if (section.hasAny(s -> s.isAir() || !s.getFluidState().isEmpty() || s.isOf(Blocks.AMETHYST_CLUSTER))) {
                  for (int localY = 0; localY < 16; localY++) {
                     int y = sectionY + localY;
                     if (y >= -64 && y <= 64) {
                        for (int dx = 0; dx < 16; dx++) {
                           int x = startX + dx;

                           for (int dz = 0; dz < 16; dz++) {
                              int z = startZ + dz;
                              BlockState state = section.getBlockState(dx, localY, dz);
                              if (state.isAir() || !state.getFluidState().isEmpty() || state.isOf(Blocks.AMETHYST_CLUSTER)) {
                                 pos.set(x, y, z);
                                 int light = lights.get(pos);
                                 if (light >= 6) {
                                    light6Sections.add(encodeChunk(x >> 3, z >> 3));
                                 } else if (light >= 3 && light <= 5) {
                                    boolean hasRuinedPortalBlock = false;

                                    for (int[] d : NEIGHBORS) {
                                       nbPos.set(x + d[0], y + d[1], z + d[2]);
                                       BlockState nbState = world.getBlockState(nbPos);
                                       if (nbState.isOf(Blocks.MAGMA_BLOCK) || nbState.isOf(Blocks.CRYING_OBSIDIAN)) {
                                          hasRuinedPortalBlock = true;
                                          break;
                                       }
                                    }

                                    if (hasRuinedPortalBlock) {
                                       return RUINED;
                                    }

                                    boolean isLocalMax = true;

                                    for (int[] dxx : NEIGHBORS) {
                                       nbPos.set(x + dxx[0], y + dxx[1], z + dxx[2]);
                                       int nbLight = lights.get(nbPos);
                                       if (nbLight >= 6) {
                                          light6Sections.add(encodeChunk(x >> 3, z >> 3));
                                          isLocalMax = false;
                                          break;
                                       }

                                       if (nbLight > light) {
                                          isLocalMax = false;
                                          break;
                                       }
                                    }

                                    if (isLocalMax) {
                                       candidatePositions.add(new BlockPos(x, y, z));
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
      }

      List<BlockPos> filteredCandidates = new ArrayList<>();

      for (BlockPos p : candidatePositions) {
         long section = encodeChunk(p.getX() >> 3, p.getZ() >> 3);
         if (!light6Sections.contains(section)) {
            filteredCandidates.add(p);
         }
      }

      int thresholdVal = 6;
      if (filteredCandidates.size() < thresholdVal) {
         return SusChunkFinder.Part.NONE;
      } else {
         List<List<BlockPos>> clusters = new ArrayList<>();
         boolean[] visited = new boolean[filteredCandidates.size()];

         for (int i = 0; i < filteredCandidates.size(); i++) {
            if (!visited[i]) {
               new ArrayList();
               Queue<Integer> queue = new ArrayDeque<>();
               queue.add(i);
               this.visitedHits(visited, i, queue, filteredCandidates, thresholdVal, clusters);
            }
         }

         int bestHits = 0;
         Set<BlockPos> bestCluster = new HashSet<>();

         for (List<BlockPos> cluster : clusters) {
            int n = cluster.size();
            if (n >= thresholdVal) {
               double sumX = 0.0;
               double sumY = 0.0;
               double sumZ = 0.0;

               for (BlockPos px : cluster) {
                  sumX += px.getX();
                  sumY += px.getY();
                  sumZ += px.getZ();
               }

               double meanX = sumX / n;
               double meanY = sumY / n;
               double meanZ = sumZ / n;
               double[][] A = new double[4][4];
               double[] b = new double[4];

               for (BlockPos px : cluster) {
                  double dx = px.getX() - meanX;
                  double dy = px.getY() - meanY;
                  double dzx = px.getZ() - meanZ;
                  double rSq = dx * dx + dy * dy + dzx * dzx;
                  double[] row = new double[]{dx, dy, dzx, 1.0};

                  for (int r = 0; r < 4; r++) {
                     for (int c = 0; c < 4; c++) {
                        A[r][c] = A[r][c] + row[r] * row[c];
                     }

                     b[r] += row[r] * rSq;
                  }
               }

               double[] sol = solve4x4(A, b);
               if (sol != null) {
                  double ox = sol[0] / 2.0;
                  double oy = sol[1] / 2.0;
                  double oz = sol[2] / 2.0;
                  double rSq = sol[3] + ox * ox + oy * oy + oz * oz;
                  if (!(rSq <= 0.0)) {
                     double sphereRadius = Math.sqrt(rSq);
                     double centerX = meanX + ox;
                     double centerY = meanY + oy;
                     double centerZ = meanZ + oz;
                     if (!(sphereRadius < 3.0) && !(sphereRadius > 7.0)) {
                        double sumRadDiff = 0.0;
                        double dirSumX = 0.0;
                        double dirSumY = 0.0;
                        double dirSumZ = 0.0;
                        Set<Integer> octants = new HashSet<>();
                        int minXVal = Integer.MAX_VALUE;
                        int maxXVal = Integer.MIN_VALUE;
                        int minYVal = Integer.MAX_VALUE;
                        int maxYVal = Integer.MIN_VALUE;
                        int minZVal = Integer.MAX_VALUE;
                        int maxZVal = Integer.MIN_VALUE;

                        for (BlockPos px : cluster) {
                           double dx = px.getX() - centerX;
                           double dy = px.getY() - centerY;
                           double dzx = px.getZ() - centerZ;
                           double dist = Math.sqrt(dx * dx + dy * dy + dzx * dzx);
                           if (dist < 1.0E-4) {
                              dist = 1.0;
                           }

                           sumRadDiff += Math.abs(dist - sphereRadius);
                           dirSumX += dx / dist;
                           dirSumY += dy / dist;
                           dirSumZ += dzx / dist;
                           int oct = (dx >= 0.0 ? 1 : 0) | (dy >= 0.0 ? 1 : 0) << 1 | (dzx >= 0.0 ? 1 : 0) << 2;
                           octants.add(oct);
                           minXVal = Math.min(minXVal, px.getX());
                           maxXVal = Math.max(maxXVal, px.getX());
                           minYVal = Math.min(minYVal, px.getY());
                           maxYVal = Math.max(maxYVal, px.getY());
                           minZVal = Math.min(minZVal, px.getZ());
                           maxZVal = Math.max(maxZVal, px.getZ());
                        }

                        double meanRadError = sumRadDiff / n;
                        if (!(meanRadError > 1.35) && octants.size() >= 3) {
                           double asymmetry = Math.sqrt(dirSumX * dirSumX + dirSumY * dirSumY + dirSumZ * dirSumZ) / n;
                           if (!(asymmetry > 0.72)) {
                              pos.set((int)Math.round(centerX), (int)Math.round(centerY), (int)Math.round(centerZ));
                              int centerLight = lights.get(pos);
                              if (centerLight <= 3) {
                                 int sizeX = maxXVal - minXVal + 1;
                                 int sizeY = maxYVal - minYVal + 1;
                                 int sizeZ = maxZVal - minZVal + 1;
                                 if ((sizeX >= 3 || sizeZ >= 3) && sizeX + sizeZ >= 6 && sizeY >= 2 && n > bestHits) {
                                    bestHits = n;
                                    bestCluster = new HashSet<>(cluster);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         return bestHits >= thresholdVal ? new SusChunkFinder.Part(bestHits, bestCluster, 0) : SusChunkFinder.Part.NONE;
      }
   }

   private void visitedHits(
      boolean[] visited, int i, Queue<Integer> queue, List<BlockPos> filteredCandidates, int thresholdVal, List<List<BlockPos>> clusters
   ) {
      List<BlockPos> cluster = new ArrayList<>();
      queue.add(i);
      visited[i] = true;

      while (!queue.isEmpty()) {
         int currIdx = queue.poll();
         BlockPos currPos = filteredCandidates.get(currIdx);
         cluster.add(currPos);

         for (int j = 0; j < filteredCandidates.size(); j++) {
            if (!visited[j]) {
               BlockPos otherPos = filteredCandidates.get(j);
               if (currPos.getSquaredDistance(otherPos) <= 121.0) {
                  visited[j] = true;
                  queue.add(j);
               }
            }
         }
      }

      if (cluster.size() >= thresholdVal) {
         clusters.add(cluster);
      }
   }

   private static double[] solve4x4(double[][] a, double[] b) {
      int n = 4;
      double[][] m = new double[4][5];

      for (int i = 0; i < 4; i++) {
         System.arraycopy(a[i], 0, m[i], 0, 4);
         m[i][4] = b[i];
      }

      for (int i = 0; i < n; i++) {
         int maxRow = i;

         for (int k = i + 1; k < n; k++) {
            if (Math.abs(m[k][i]) > Math.abs(m[maxRow][i])) {
               maxRow = k;
            }
         }

         double[] temp = m[i];
         m[i] = m[maxRow];
         m[maxRow] = temp;
         if (Math.abs(m[i][i]) < 1.0E-9) {
            return null;
         }

         for (int kx = i + 1; kx < n; kx++) {
            double factor = m[kx][i] / m[i][i];

            for (int j = i; j <= n; j++) {
               m[kx][j] = m[kx][j] - factor * m[i][j];
            }
         }
      }

      double[] x = new double[n];

      for (int i = n - 1; i >= 0; i--) {
         double sum = 0.0;

         for (int j = i + 1; j < n; j++) {
            sum += m[i][j] * x[j];
         }

         x[i] = (m[i][n] - sum) / m[i][i];
      }

      return x;
   }

   private int walkForward(World world, SusChunkFinder.LightCache lights, int x, int y, int z) {
      int curZ = z + 1;
      Mutable p = new Mutable();

      while (true) {
         p.set(x, y, curZ);
         BlockState state = world.getBlockState(p);
         if (!state.isAir() && !state.isOf(Blocks.AMETHYST_CLUSTER)) {
            return curZ;
         }

         if (lights.get(p) != 4) {
            return curZ - 1;
         }

         curZ++;
      }
   }

   private static boolean isGeodeBlock(BlockState s) {
      return s.isOf(Blocks.AMETHYST_BLOCK)
         || s.isOf(Blocks.BUDDING_AMETHYST)
         || s.isOf(Blocks.BLACK_CANDLE_CAKE)
         || s.isOf(Blocks.RED_CANDLE_CAKE);
   }

   private BlockPos findGeodeCenter(World world, WorldChunk chunk) {
      ChunkPos chunkPos = chunk.getPos();
      int startX = chunkPos.getStartX();
      int startZ = chunkPos.getStartZ();
      long sumX = 0L;
      long sumY = 0L;
      long sumZ = 0L;
      int count = 0;
      ChunkSection[] sections = chunk.getSectionArray();
      int bottomY = chunk.getBottomY();

      for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
         ChunkSection section = sections[sectionIndex];
         if (section != null && !section.isEmpty()) {
            int sectionY = bottomY + (sectionIndex << 4);
            if (sectionY <= 64 && sectionY + 15 >= -64 && section.hasAny(SusChunkFinder::isGeodeBlock)) {
               for (int ly = 0; ly < 16; ly++) {
                  int y = sectionY + ly;
                  if (y >= -64 && y <= 64) {
                     for (int lx = 0; lx < 16; lx++) {
                        for (int lz = 0; lz < 16; lz++) {
                           if (isGeodeBlock(section.getBlockState(lx, ly, lz))) {
                              sumX += startX + lx;
                              sumY += y;
                              sumZ += startZ + lz;
                              count++;
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return count < 5 ? null : new BlockPos((int)(sumX / count), (int)(sumY / count), (int)(sumZ / count));
   }

   private static long encodeChunk(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   public List<SusChunkFinder.SusRegion> calculateSusRegions() {
      if (this.geodeChunkHits.isEmpty() && this.ungrownChunks.isEmpty() && this.confirmedGrownChunks.isEmpty()) {
         return Collections.emptyList();
      } else {
         int simDist = this.getEffectiveSusRadius();
         int thresh = Math.max(1, Math.round(this.sensitivity.getValue()) * 3);
         Set<ChunkPos> allChunkPos = new HashSet<>(this.geodeChunkHits.keySet());
         allChunkPos.addAll(this.ungrownChunks);
         allChunkPos.addAll(this.confirmedGrownChunks);
         List<ChunkPos> chunkList = new ArrayList<>(allChunkPos);
         List<SusChunkFinder.GeodeStructure> structures = new ArrayList<>();
         Set<ChunkPos> visited = new HashSet<>();

         for (ChunkPos start : chunkList) {
            if (!visited.contains(start)) {
               List<ChunkPos> group = new ArrayList<>();
               Queue<ChunkPos> queue = new ArrayDeque<>();
               queue.add(start);
               visited.add(start);
               int minCx = start.x;
               int maxCx = start.x;
               int minCz = start.z;
               int maxCz = start.z;
               int totalHits = 0;
               int maxHits = 0;
               int totalVisBudding = 0;

               while (!queue.isEmpty()) {
                  ChunkPos curr = queue.poll();
                  group.add(curr);
                  minCx = Math.min(minCx, curr.x);
                  maxCx = Math.max(maxCx, curr.x);
                  minCz = Math.min(minCz, curr.z);
                  maxCz = Math.max(maxCz, curr.z);
                  int hits = this.geodeChunkHits.getOrDefault(curr, 0);
                  totalHits += hits;
                  maxHits = Math.max(maxHits, hits);
                  totalVisBudding += this.visibleBuddingHits.getOrDefault(curr, 0);

                  for (ChunkPos other : chunkList) {
                     if (!visited.contains(other)
                        && Math.abs(curr.x - other.x) <= 1
                        && Math.abs(curr.z - other.z) <= 1
                        && Math.max(maxCx, other.x) - Math.min(minCx, other.x) <= 1
                        && Math.max(maxCz, other.z) - Math.min(minCz, other.z) <= 1) {
                        visited.add(other);
                        queue.add(other);
                     }
                  }
               }

               boolean isGrown = maxHits >= thresh || totalHits >= thresh;

               for (ChunkPos cp : group) {
                  if (this.confirmedGrownChunks.contains(cp)) {
                     isGrown = true;
                     break;
                  }
               }

               structures.add(new SusChunkFinder.GeodeStructure(minCx, maxCx, minCz, maxCz, group, totalHits, maxHits, totalVisBudding, isGrown));
            }
         }

         List<SusChunkFinder.GeodeStructure> grownList = new ArrayList<>();
         List<SusChunkFinder.GeodeStructure> ungrownList = new ArrayList<>();
         Set<ChunkPos> newMarked = new HashSet<>();
         Set<ChunkPos> newUngrown = new HashSet<>();

         for (SusChunkFinder.GeodeStructure s : structures) {
            if (s.isGrown) {
               grownList.add(s);
               newMarked.addAll(s.chunks);
               this.confirmedGrownChunks.addAll(s.chunks);
            } else {
               ungrownList.add(s);
               newUngrown.addAll(s.chunks);
            }
         }

         this.markedChunks.clear();
         this.markedChunks.addAll(newMarked);
         this.ungrownChunks.clear();
         this.ungrownChunks.addAll(newUngrown);
         int grownCount = grownList.size();
         if (grownCount == 0) {
            return Collections.emptyList();
         } else {
            List<int[]> candidateBoxes = new ArrayList<>();
            List<Integer> candidateGeodeCounts = new ArrayList<>();
            if (grownCount == 1) {
               SusChunkFinder.GeodeStructure sx = grownList.get(0);
               candidateBoxes.add(new int[]{sx.centerCx - simDist, sx.centerCz - simDist, sx.centerCx + simDist, sx.centerCz + simDist});
               candidateGeodeCounts.add(1);
            } else {
               boolean[][] adj = new boolean[grownCount][grownCount];

               for (int i = 0; i < grownCount; i++) {
                  SusChunkFinder.GeodeStructure s1 = grownList.get(i);

                  for (int j = i + 1; j < grownCount; j++) {
                     SusChunkFinder.GeodeStructure s2 = grownList.get(j);
                     int dx = Math.abs(s1.centerCx - s2.centerCx);
                     int dz = Math.abs(s1.centerCz - s2.centerCz);
                     if (dx <= 2 * simDist && dz <= 2 * simDist) {
                        adj[i][j] = true;
                        adj[j][i] = true;
                     }
                  }
               }

               List<Set<Integer>> cliques = new ArrayList<>();
               Set<Integer> p = new HashSet<>();

               for (int i = 0; i < grownCount; i++) {
                  p.add(i);
               }

               bronKerbosch(new HashSet<>(), p, new HashSet<>(), adj, cliques);
               Set<Integer> inClique = new HashSet<>();

               for (Set<Integer> clique : cliques) {
                  if (clique.size() > 1) {
                     int minX = Integer.MIN_VALUE;
                     int maxX = Integer.MAX_VALUE;
                     int minZ = Integer.MIN_VALUE;
                     int maxZ = Integer.MAX_VALUE;

                     for (int idx : clique) {
                        SusChunkFinder.GeodeStructure sx = grownList.get(idx);
                        minX = Math.max(minX, sx.centerCx - simDist);
                        maxX = Math.min(maxX, sx.centerCx + simDist);
                        minZ = Math.max(minZ, sx.centerCz - simDist);
                        maxZ = Math.min(maxZ, sx.centerCz + simDist);
                     }

                     if (minX <= maxX && minZ <= maxZ) {
                        candidateBoxes.add(new int[]{minX, minZ, maxX, maxZ});
                        candidateGeodeCounts.add(clique.size());
                        inClique.addAll(clique);
                     }
                  }
               }

               for (int i = 0; i < grownCount; i++) {
                  if (!inClique.contains(i)) {
                     SusChunkFinder.GeodeStructure sx = grownList.get(i);
                     candidateBoxes.add(new int[]{sx.centerCx - simDist, sx.centerCz - simDist, sx.centerCx + simDist, sx.centerCz + simDist});
                     candidateGeodeCounts.add(1);
                  }
               }
            }

            List<SusChunkFinder.SusRegion> regions = new ArrayList<>();
            Set<String> regionKeys = new HashSet<>();

            for (int ix = 0; ix < candidateBoxes.size(); ix++) {
               int[] box = candidateBoxes.get(ix);
               int minX = box[0];
               int minZ = box[1];
               int maxX = box[2];
               int maxZ = box[3];
               int geodeCount = candidateGeodeCounts.get(ix);
               int width = maxX - minX + 1;
               int height = maxZ - minZ + 1;
               if (width > 0 && height > 0) {
                  List<SusChunkFinder.GeodeStructure> conflictingUngrown = new ArrayList<>();

                  for (SusChunkFinder.GeodeStructure ug : ungrownList) {
                     int ugMinX = ug.centerCx - simDist;
                     int ugMaxX = ug.centerCx + simDist;
                     int ugMinZ = ug.centerCz - simDist;
                     int ugMaxZ = ug.centerCz + simDist;
                     if (ugMinX <= maxX && ugMaxX >= minX && ugMinZ <= maxZ && ugMaxZ >= minZ) {
                        conflictingUngrown.add(ug);
                     }
                  }

                  if (conflictingUngrown.isEmpty()) {
                     String key = minX + ":" + minZ + ":" + maxX + ":" + maxZ;
                     if (regionKeys.add(key)) {
                        regions.add(new SusChunkFinder.SusRegion(minX, minZ, maxX, maxZ, geodeCount, simDist));
                     }
                  } else {
                     boolean[][] valid = new boolean[width][height];
                     int validCount = 0;

                     for (int dx = 0; dx < width; dx++) {
                        int cx = minX + dx;

                        for (int dz = 0; dz < height; dz++) {
                           int cz = minZ + dz;
                           boolean coveredByUngrown = false;

                           for (SusChunkFinder.GeodeStructure ugx : conflictingUngrown) {
                              if (cx >= ugx.centerCx - simDist && cx <= ugx.centerCx + simDist && cz >= ugx.centerCz - simDist && cz <= ugx.centerCz + simDist) {
                                 coveredByUngrown = true;
                                 break;
                              }
                           }

                           valid[dx][dz] = !coveredByUngrown;
                           if (!coveredByUngrown) {
                              validCount++;
                           }
                        }
                     }

                     if (validCount == 0) {
                        String key = minX + ":" + minZ + ":" + maxX + ":" + maxZ;
                        if (regionKeys.add(key)) {
                           regions.add(new SusChunkFinder.SusRegion(minX, minZ, maxX, maxZ, geodeCount, simDist));
                        }
                     } else {
                        for (int dz = 0; dz < height; dz++) {
                           for (int dx = 0; dx < width; dx++) {
                              if (valid[dx][dz]) {
                                 int rw = 0;

                                 while (dx + rw < width && valid[dx + rw][dz]) {
                                    rw++;
                                 }

                                 int rh;
                                 for (rh = 1; dz + rh < height; rh++) {
                                    boolean fullRow = true;

                                    for (int k = 0; k < rw; k++) {
                                       if (!valid[dx + k][dz + rh]) {
                                          fullRow = false;
                                          break;
                                       }
                                    }

                                    if (!fullRow) {
                                       break;
                                    }
                                 }

                                 for (int rj = 0; rj < rh; rj++) {
                                    for (int ri = 0; ri < rw; ri++) {
                                       valid[dx + ri][dz + rj] = false;
                                    }
                                 }

                                 int rMinX = minX + dx;
                                 int rMaxX = minX + dx + rw - 1;
                                 int rMinZ = minZ + dz;
                                 int rMaxZ = minZ + dz + rh - 1;
                                 String key = rMinX + ":" + rMinZ + ":" + rMaxX + ":" + rMaxZ;
                                 if (regionKeys.add(key)) {
                                    regions.add(new SusChunkFinder.SusRegion(rMinX, rMinZ, rMaxX, rMaxZ, geodeCount, simDist));
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }

            return regions;
         }
      }
   }

   private static void bronKerbosch(Set<Integer> r, Set<Integer> p, Set<Integer> x, boolean[][] adj, List<Set<Integer>> cliques) {
      if (p.isEmpty() && x.isEmpty()) {
         if (!r.isEmpty()) {
            cliques.add(new HashSet<>(r));
         }
      } else {
         for (int v : new ArrayList<>(p)) {
            Set<Integer> nextR = new HashSet<>(r);
            nextR.add(v);
            Set<Integer> nextP = new HashSet<>();

            for (int u : p) {
               if (adj[v][u]) {
                  nextP.add(u);
               }
            }

            Set<Integer> nextX = new HashSet<>();

            for (int ux : x) {
               if (adj[v][ux]) {
                  nextX.add(ux);
               }
            }

            bronKerbosch(nextR, nextP, nextX, adj, cliques);
            p.remove(v);
            x.add(v);
         }
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         List<SusChunkFinder.SusRegion> regions = this.cachedRegions;
         Set<ChunkPos> growth = this.growthCells;
         this.areaRenderer.begin();
         if (regions != null && !regions.isEmpty() || !growth.isEmpty()) {
            int col = this.chunkColor.getValue();
            int a = Math.round(this.alpha.getValue());
            int colorWithAlpha = ColorUtil.replAlpha(col, a);
            Set<ChunkPos> cells = new HashSet<>(growth);
            if (regions != null) {
               for (SusChunkFinder.SusRegion region : regions) {
                  for (int cx = region.minChunkX(); cx <= region.maxChunkX(); cx++) {
                     for (int cz = region.minChunkZ(); cz <= region.maxChunkZ(); cz++) {
                        cells.add(new ChunkPos(cx, cz));
                     }
                  }
               }
            }

            this.areaRenderer.addCells(this, cells, 60.0, colorWithAlpha, true);
         }

         this.areaRenderer.draw(event.getMatrixStack());
      }
   }

   @Environment(EnvType.CLIENT)
   public static class GeodeStructure {
      public final int minCx;
      public final int maxCx;
      public final int minCz;
      public final int maxCz;
      public final int centerCx;
      public final int centerCz;
      public final List<ChunkPos> chunks;
      public final int totalHits;
      public final int maxHits;
      public final int totalVisibleBudding;
      public final boolean isGrown;

      public GeodeStructure(
         int minCx, int maxCx, int minCz, int maxCz, List<ChunkPos> chunks, int totalHits, int maxHits, int totalVisibleBudding, boolean isGrown
      ) {
         this.minCx = minCx;
         this.maxCx = maxCx;
         this.minCz = minCz;
         this.maxCz = maxCz;
         this.centerCx = (int)Math.round((minCx + maxCx) / 2.0);
         this.centerCz = (int)Math.round((minCz + maxCz) / 2.0);
         this.chunks = chunks;
         this.totalHits = totalHits;
         this.maxHits = maxHits;
         this.totalVisibleBudding = totalVisibleBudding;
         this.isGrown = isGrown;
      }
   }

   private static final class LightCache {
      private final ChunkLightingView view;
      private long key = Long.MIN_VALUE;
      private ChunkNibbleArray section;

      LightCache(World world) {
         this.view = world.getLightingProvider().get(LightType.BLOCK);
      }

      int get(BlockPos pos) {
         int x = pos.getX();
         int y = pos.getY();
         int z = pos.getZ();
         long k = ChunkSectionPos.asLong(x >> 4, y >> 4, z >> 4);
         if (k != this.key) {
            this.key = k;
            this.section = this.view.getLightSection(ChunkSectionPos.from(k));
         }

         return this.section == null ? 0 : this.section.get(x & 15, y & 15, z & 15);
      }
   }

   private record Part(int hits, Set<BlockPos> cluster, int budding) {
      static final SusChunkFinder.Part NONE = new SusChunkFinder.Part(0, null, 0);
   }

   private record Raw(SusChunkFinder.Part standard, SusChunkFinder.Part light) {
   }

   @Environment(EnvType.CLIENT)
   public record SusRegion(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ, int geodeCount, int radiusUsed) {
      public double minBlockX() {
         return this.minChunkX * 16.0;
      }

      public double maxBlockX() {
         return (this.maxChunkX + 1) * 16.0;
      }

      public double minBlockZ() {
         return this.minChunkZ * 16.0;
      }

      public double maxBlockZ() {
         return (this.maxChunkZ + 1) * 16.0;
      }
   }
}
