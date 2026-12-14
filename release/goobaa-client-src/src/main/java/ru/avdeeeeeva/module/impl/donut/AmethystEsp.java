package ru.avdeeeeeva.module.impl.donut;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.LightType;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.util.math.BlockPos.Mutable;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.other.ScanOrder;
import ru.avdeeeeeva.utils.render.ChunkAreaRenderer;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Amethyst ESP",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Detects grown amethyst geodes, highlights clusters and marks the chunk purple"
)
@Environment(EnvType.CLIENT)
public class AmethystEsp extends Module {
   private static final int MIN_Y = -64;
   private static final int MAX_Y = 64;
   private static final int CHUNKS_PER_TICK = 16;
   private static final int MAX_HITS_PER_CHUNK = 9000;
   private static final int[][] NEIGHBORS = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
   public final SliderSetting sensitivity = new SliderSetting(this, "Sensitivity", 25.0F, 1.0F, 100.0F, 1.0F);
   public final BooleanSetting newAc = new BooleanSetting(this, "New AC", false);
   private static final int CHUNK_COLOR = 10181046;
   public final SliderSetting alpha = new SliderSetting(this, "Chunk Alpha", 255.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting highlightClusters = new BooleanSetting(this, "Highlight Clusters", true);
   public final ColorSetting clusterColor = new ColorSetting(this, "Cluster Color", 13073919);
   public final SliderSetting clusterAlpha = new SliderSetting(this, "Cluster Alpha", 80.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting showTracers = new BooleanSetting(this, "Show Tracers", false);
   public final BooleanSetting chatNotify = new BooleanSetting(this, "Chat Notification", false);
   public final BooleanSetting toastNotify = new BooleanSetting(this, "HUD Notification", true);
   private final Map<ChunkPos, Integer> detectedChunks = new ConcurrentHashMap<>();
   private final Map<ChunkPos, Set<BlockPos>> clusterPositions = new ConcurrentHashMap<>();
   private final Set<ChunkPos> notifiedChunks = ConcurrentHashMap.newKeySet();
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private final LinkedBlockingQueue<ChunkPos> scanQueue = new LinkedBlockingQueue<>();
   private final Set<ChunkPos> queued = ConcurrentHashMap.newKeySet();
   private final Map<ChunkPos, Integer> lastScan = new ConcurrentHashMap<>();
   private static final int RESCAN_TICKS = 200;
   private int tickCounter;

   @Override
   protected void onEnable() {
      this.clear();
      this.enqueueFullScan();
   }

   @Override
   protected void onDisable() {
      this.clear();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.clear();
   }

   private void clear() {
      this.scanQueue.clear();
      this.queued.clear();
      this.detectedChunks.clear();
      this.clusterPositions.clear();
      this.notifiedChunks.clear();
      this.lastScan.clear();
      this.tickCounter = 0;
   }

   private int scanRadius() {
      return Math.max(2, (Integer)mc.options.getViewDistance().getValue());
   }

   private void enqueueFullScan() {
      if (mc.player != null && mc.world != null) {
         this.scanQueue.clear();
         this.queued.clear();

         for (ChunkPos cp : ScanOrder.around(this.scanRadius())) {
            Integer last = this.lastScan.get(cp);
            if (last == null || this.tickCounter - last > 200) {
               this.enqueueChunk(cp.x, cp.z);
            }
         }
      }
   }

   private void enqueueChunk(int x, int z) {
      ChunkPos cp = new ChunkPos(x, z);
      if (this.queued.add(cp)) {
         this.scanQueue.offer(cp);
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (mc.world != null && (isAmethyst(event.getState()) || isAmethyst(event.getOldState()))) {
         ChunkPos cp = new ChunkPos(event.getPos());
         this.enqueueChunk(cp.x, cp.z);
      }
   }

   private static boolean isAmethyst(BlockState state) {
      return state != null
         && (
            state.isOf(Blocks.AMETHYST_BLOCK)
               || state.isOf(Blocks.BUDDING_AMETHYST)
               || state.isOf(Blocks.AMETHYST_CLUSTER)
               || state.isOf(Blocks.LARGE_AMETHYST_BUD)
               || state.isOf(Blocks.MEDIUM_AMETHYST_BUD)
               || state.isOf(Blocks.SMALL_AMETHYST_BUD)
         );
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         int scanned = 0;

         ChunkPos cp;
         while (scanned < 16 && (cp = this.scanQueue.poll()) != null) {
            this.queued.remove(cp);
            if (mc.world.isChunkLoaded(cp.x, cp.z)) {
               this.scanChunk(mc.world.getChunk(cp.x, cp.z));
               this.lastScan.put(cp, this.tickCounter);
               scanned++;
            }
         }

         if (++this.tickCounter % 20 == 0) {
            this.pruneFar();
            this.enqueueFullScan();
         }
      }
   }

   private void pruneFar() {
      ChunkPos c = mc.player.getChunkPos();
      int max = this.scanRadius() + 4;
      this.detectedChunks.keySet().removeIf(cp -> Math.max(Math.abs(cp.x - c.x), Math.abs(cp.z - c.z)) > max);
      this.clusterPositions.keySet().removeIf(cp -> Math.max(Math.abs(cp.x - c.x), Math.abs(cp.z - c.z)) > max);
      this.notifiedChunks.removeIf(cp -> Math.max(Math.abs(cp.x - c.x), Math.abs(cp.z - c.z)) > max);
      this.lastScan.keySet().removeIf(cp -> Math.max(Math.abs(cp.x - c.x), Math.abs(cp.z - c.z)) > max);
   }

   private void scanChunk(WorldChunk chunk) {
      if (mc.world != null && chunk != null && !chunk.isEmpty()) {
         ChunkPos cp = chunk.getPos();
         Set<BlockPos> hits = this.realClusters(chunk);
         if (hits.size() < 9000) {
            hits.addAll(this.scanClusterHits(chunk));
         }

         BlockPos leak = null;
         if (!this.newAc.getValue()) {
            if (hits.size() < 9000) {
               AmethystLeakScan.hiddenBuds(mc.world, chunk, hits, 9000);
            }

            leak = AmethystLeakScan.paletteLeak(chunk);
            if (leak != null) {
               hits.add(leak);
            }
         }

         int count = hits.size();
         if (count < Math.round(this.sensitivity.getValue()) && leak == null) {
            this.clusterPositions.remove(cp);
            this.detectedChunks.remove(cp);
         } else {
            this.clusterPositions.put(cp, hits);
            Integer old = this.detectedChunks.put(cp, count);
            if (old == null && this.notifiedChunks.add(cp)) {
               this.notifyFound(cp, count);
            }
         }
      }
   }

   private boolean nearNotified(ChunkPos cp) {
      for (ChunkPos n : this.notifiedChunks) {
         if (!n.equals(cp) && Math.max(Math.abs(n.x - cp.x), Math.abs(n.z - cp.z)) <= 1) {
            return true;
         }
      }

      return false;
   }

   private int geodeTotal(ChunkPos cp) {
      int total = 0;

      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            total += this.detectedChunks.getOrDefault(new ChunkPos(cp.x + dx, cp.z + dz), 0);
         }
      }

      return total;
   }

   private Set<BlockPos> realClusters(WorldChunk chunk) {
      Set<BlockPos> hits = new HashSet<>();
      ChunkPos cp = chunk.getPos();
      ChunkSection[] sections = chunk.getSectionArray();
      int bottomY = chunk.getBottomY();

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         int sectionY = bottomY + (i << 4);
         if (section != null
            && !section.isEmpty()
            && sectionY <= 64
            && sectionY + 15 >= -64
            && section.hasAny(sx -> sx.isOf(Blocks.AMETHYST_CLUSTER) || sx.isOf(Blocks.LARGE_AMETHYST_BUD))) {
            for (int ly = 0; ly < 16; ly++) {
               for (int lx = 0; lx < 16; lx++) {
                  for (int lz = 0; lz < 16; lz++) {
                     BlockState s = section.getBlockState(lx, ly, lz);
                     if (s.isOf(Blocks.AMETHYST_CLUSTER) || s.isOf(Blocks.LARGE_AMETHYST_BUD)) {
                        hits.add(new BlockPos(cp.getStartX() + lx, sectionY + ly, cp.getStartZ() + lz));
                     }
                  }
               }
            }
         }
      }

      return hits;
   }

   private Set<BlockPos> scanClusterHits(WorldChunk chunk) {
      Set<BlockPos> hits = new HashSet<>();
      BlockPos center = this.findGeodeCenter(chunk);
      if (center != null && mc.world != null) {
         Mutable pos = new Mutable();
         Mutable nb = new Mutable();
         Mutable nb2 = new Mutable();

         for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
               for (int dz = -8; dz <= 8; dz++) {
                  pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                  BlockState state = mc.world.getBlockState(pos);
                  if ((state.isOf(Blocks.AIR) || state.isOf(Blocks.AMETHYST_CLUSTER))
                     && mc.world.getLightLevel(LightType.BLOCK, pos) == 0) {
                     boolean high = false;
                     int qx = Integer.MIN_VALUE;
                     int qy = 0;
                     int qz = 0;

                     for (int[] d : NEIGHBORS) {
                        nb.set(pos.getX() + d[0], pos.getY() + d[1], pos.getZ() + d[2]);
                        int light = mc.world.getLightLevel(LightType.BLOCK, nb);
                        if (light > 4) {
                           high = true;
                           break;
                        }

                        if (qx == Integer.MIN_VALUE && light == 4 && mc.world.getBlockState(nb).isOf(Blocks.AIR)) {
                           qx = nb.getX();
                           qy = nb.getY();
                           qz = nb.getZ();
                        }
                     }

                     if (!high && qx != Integer.MIN_VALUE) {
                        boolean neighborHigh = false;

                        for (int[] d : NEIGHBORS) {
                           nb2.set(qx + d[0], qy + d[1], qz + d[2]);
                           if (mc.world.getLightLevel(LightType.BLOCK, nb2) > 4) {
                              neighborHigh = true;
                              break;
                           }
                        }

                        if (!neighborHigh) {
                           hits.add(pos.toImmutable());
                           if (hits.size() >= 9000) {
                              return hits;
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return hits;
   }

   private BlockPos findGeodeCenter(WorldChunk chunk) {
      long sx = 0L;
      long sy = 0L;
      long sz = 0L;
      int count = 0;
      ChunkPos cp = chunk.getPos();
      ChunkSection[] sections = chunk.getSectionArray();
      int bottomY = chunk.getBottomY();

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         int sectionY = bottomY + (i << 4);
         if (section != null
            && !section.isEmpty()
            && sectionY <= 64
            && sectionY + 15 >= -64
            && section.hasAny(sxx -> sxx.isOf(Blocks.AMETHYST_BLOCK) || sxx.isOf(Blocks.BUDDING_AMETHYST))) {
            for (int ly = 0; ly < 16; ly++) {
               for (int lx = 0; lx < 16; lx++) {
                  for (int lz = 0; lz < 16; lz++) {
                     BlockState s = section.getBlockState(lx, ly, lz);
                     if (s.isOf(Blocks.AMETHYST_BLOCK) || s.isOf(Blocks.BUDDING_AMETHYST)) {
                        sx += cp.getStartX() + lx;
                        sy += sectionY + ly;
                        sz += cp.getStartZ() + lz;
                        count++;
                     }
                  }
               }
            }
         }
      }

      return count == 0 ? null : new BlockPos((int)(sx / count), (int)(sy / count), (int)(sz / count));
   }

   private void notifyFound(ChunkPos cp, int clusters) {
      mc.execute(
         () -> {
            if (mc.player != null) {
               String label = clusters + (clusters == 1 ? " Cluster Found" : " Clusters Found");
               if (this.toastNotify.getValue()) {
                  NotificationManager.send(label, NotificationManager.Type.INFO, new ItemStack(Blocks.AMETHYST_CLUSTER), 5000L);
               }

               if (this.chatNotify.getValue()) {
                  ChatUtils.addFoundMessage(
                     "Amethyst ESP", clusters + (clusters == 1 ? " cluster" : " clusters"), String.format("%d, %d", cp.getStartX() + 8, cp.getStartZ() + 8)
                  );
               }
            }
         }
      );
   }

   public String getInfoString() {
      return Integer.toString(this.detectedChunks.size());
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && !this.detectedChunks.isEmpty()) {
         int colorWithAlpha = ColorUtil.replAlpha(10181046, Math.round(this.alpha.getValue()));
         boolean tracers = this.showTracers.getValue();
         EspRenderUtil.begin();
         this.areaRenderer.begin();
         this.areaRenderer.addCells(this, new HashSet<>(this.detectedChunks.keySet()), 60.0, colorWithAlpha);
         if (tracers) {
            for (ChunkPos cp : this.detectedChunks.keySet()) {
               if (ScanOrder.inRenderDistance(cp)) {
                  Box box = new Box(cp.getStartX(), 60.0, cp.getStartZ(), cp.getStartX() + 16.0, 60.05, cp.getStartZ() + 16.0);
                  EspRenderUtil.add(box, ColorUtil.replAlpha(colorWithAlpha, 0), 235, true);
               }
            }
         }

         if (this.highlightClusters.getValue()) {
            int clusterFill = ColorUtil.replAlpha(this.clusterColor.getValue(), Math.round(this.clusterAlpha.getValue()));

            for (Entry<ChunkPos, Set<BlockPos>> entry : this.clusterPositions.entrySet()) {
               for (BlockPos pos : entry.getValue()) {
                  Box box = new Box(
                     pos.getX() + 0.0625,
                     pos.getY(),
                     pos.getZ() + 0.0625,
                     pos.getX() + 0.9375,
                     pos.getY() + 0.875,
                     pos.getZ() + 0.9375
                  );
                  EspRenderUtil.add(box, clusterFill, false);
               }
            }
         }

         this.areaRenderer.draw(event.getMatrixStack());
         EspRenderUtil.draw(event.getMatrixStack());
      }
   }
}
