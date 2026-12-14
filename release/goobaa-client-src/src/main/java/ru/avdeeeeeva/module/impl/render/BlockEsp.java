package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.registry.Registries;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BlockListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Block ESP",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Highlights selected blocks through walls"
)
@Environment(EnvType.CLIENT)
public class BlockEsp extends Module {
   private static final int MAX_CHUNKS_PER_TICK = 6;
   public final BlockListSetting blocks = new BlockListSetting(this, "Block List");
   public final BooleanSetting belowY0 = new BooleanSetting(this, "Below Y=0", false);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 255.0F, 0.0F, 255.0F, 1.0F);
   public final SliderSetting espAlpha = new SliderSetting(this, "ESP Alpha", 70.0F, 0.0F, 255.0F, 1.0F);
   private static BlockEsp instance;
   private final Map<ChunkPos, List<BlockEsp.Found>> chunkResults = new ConcurrentHashMap<>();
   private final Set<ChunkPos> scanned = ConcurrentHashMap.newKeySet();
   private final Set<ChunkPos> pending = ConcurrentHashMap.newKeySet();
   private final Set<ChunkPos> dirty = ConcurrentHashMap.newKeySet();
   private volatile Set<Block> targets = Set.of();
   private volatile int targetsHash;
   private ExecutorService scanner;
   private int pruneTicks;

   public BlockEsp() {
      instance = this;
   }

   public static BlockEsp getInstance() {
      return instance;
   }

   public int foundCount(boolean onlyBelowZero) {
      int total = 0;

      for (List<BlockEsp.Found> positions : this.chunkResults.values()) {
         for (BlockEsp.Found found : positions) {
            if (!onlyBelowZero || found.pos.getY() < 0) {
               total++;
            }
         }
      }

      return total;
   }

   public boolean addBlock(Block block) {
      boolean changed = this.blocks.addId(Registries.BLOCK.getId(block).toString());
      if (changed) {
         this.rescan();
      }

      return changed;
   }

   public boolean removeBlock(Block block) {
      boolean changed = this.blocks.getIds().remove(Registries.BLOCK.getId(block).toString());
      if (changed) {
         this.rescan();
      }

      return changed;
   }

   public int clearBlocks() {
      int count = this.blocks.getIds().size();
      this.blocks.getIds().clear();
      this.rescan();
      return count;
   }

   public Set<Block> getTargetBlocks() {
      return new HashSet<>(this.blocks.resolveBlocks());
   }

   public void rescan() {
      this.chunkResults.clear();
      this.scanned.clear();
      this.pending.clear();
      this.dirty.clear();
   }

   @Override
   protected void onEnable() {
      this.rescan();
      this.ensureScanner();
   }

   @Override
   protected void onDisable() {
      this.rescan();
      if (this.scanner != null) {
         this.scanner.shutdownNow();

         try {
            this.scanner.awaitTermination(500L, TimeUnit.MILLISECONDS);
         } catch (InterruptedException var2) {
         }

         this.scanner = null;
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.rescan();
   }

   private void ensureScanner() {
      if (this.scanner == null || this.scanner.isShutdown()) {
         this.scanner = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Goobaa-BlockESP-Scanner");
            t.setDaemon(true);
            t.setPriority(1);
            return t;
         });
      }
   }

   private void refreshTargets() {
      Set<Block> resolved = this.getTargetBlocks();
      int hash = resolved.hashCode();
      if (hash != this.targetsHash || resolved.size() != this.targets.size()) {
         this.targets = resolved;
         this.targetsHash = hash;
         this.rescan();
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (mc.world != null) {
         BlockState state = event.getState();
         BlockState old = event.getOldState();
         Set<Block> current = this.targets;
         boolean matters = state != null && current.contains(state.getBlock()) || old != null && current.contains(old.getBlock());
         if (matters) {
            ChunkPos cp = new ChunkPos(event.getPos());
            this.dirty.add(cp);
         }
      }
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend()) {
         if (event.getPacket() instanceof ChunkDataS2CPacket chunk) {
            this.dirty.add(new ChunkPos(chunk.getChunkX(), chunk.getChunkZ()));
         } else if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket delta) {
            delta.visitUpdates((pos, state) -> this.dirty.add(new ChunkPos(pos)));
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         this.refreshTargets();
         if (this.targets.isEmpty()) {
            if (!this.chunkResults.isEmpty()) {
               this.rescan();
            }
         } else {
            this.ensureScanner();
            ChunkPos center = mc.player.getChunkPos();
            int radius = Math.max(2, mc.options.getClampedViewDistance()) + 2;
            if (this.pruneTicks == 20) {
               for (int dx = -1; dx <= 1; dx++) {
                  for (int dz = -1; dz <= 1; dz++) {
                     this.dirty.add(new ChunkPos(center.x + dx, center.z + dz));
                  }
               }
            }

            if (++this.pruneTicks >= 40) {
               this.pruneTicks = 0;
               int limit = radius + 2;
               this.chunkResults
                  .keySet()
                  .removeIf(cpx -> Math.abs(cpx.x - center.x) > limit || Math.abs(cpx.z - center.z) > limit);
               this.scanned.removeIf(cpx -> Math.abs(cpx.x - center.x) > limit || Math.abs(cpx.z - center.z) > limit);
            }

            int submitted = 0;

            for (ChunkPos cp : new ArrayList<>(this.dirty)) {
               if (!this.pending.contains(cp)) {
                  this.dirty.remove(cp);
                  if (this.submit(cp)) {
                     submitted++;
                  }

                  if (submitted >= 6) {
                     return;
                  }
               }
            }

            for (int d = 0; d <= radius && submitted < 6; d++) {
               for (int dx = -d; dx <= d && submitted < 6; dx++) {
                  for (int dz = -d; dz <= d && submitted < 6; dz++) {
                     if (Math.max(Math.abs(dx), Math.abs(dz)) == d) {
                        ChunkPos cpx = new ChunkPos(center.x + dx, center.z + dz);
                        if (!this.scanned.contains(cpx) && !this.pending.contains(cpx) && this.submit(cpx)) {
                           submitted++;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean submit(ChunkPos cp) {
      if (mc.world != null && mc.world.isChunkLoaded(cp.x, cp.z)) {
         WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
         if (chunk == null || this.scanner == null || this.scanner.isShutdown()) {
            return false;
         } else if (!this.pending.add(cp)) {
            return false;
         } else {
            Set<Block> current = this.targets;
            this.scanner.submit(() -> {
               try {
                  List<BlockEsp.Found> found = scanChunk(chunk, current);
                  if (found.isEmpty()) {
                     this.chunkResults.remove(cp);
                  } else {
                     this.chunkResults.put(cp, found);
                  }

                  this.scanned.add(cp);
               } catch (Throwable var8) {
               } finally {
                  this.pending.remove(cp);
               }
            });
            return true;
         }
      } else {
         return false;
      }
   }

   private static List<BlockEsp.Found> scanChunk(WorldChunk chunk, Set<Block> targets) {
      List<BlockEsp.Found> found = new ArrayList<>();
      ChunkSection[] sections = chunk.getSectionArray();
      int startX = chunk.getPos().getStartX();
      int startZ = chunk.getPos().getStartZ();

      for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
         ChunkSection section = sections[sectionIndex];
         if (section != null && !section.isEmpty() && section.hasAny(statex -> targets.contains(statex.getBlock()))) {
            int startY = chunk.getBottomY() + (sectionIndex << 4);

            for (int localY = 0; localY < 16; localY++) {
               for (int localX = 0; localX < 16; localX++) {
                  for (int localZ = 0; localZ < 16; localZ++) {
                     BlockState state = section.getBlockState(localX, localY, localZ);
                     if (!state.isAir() && targets.contains(state.getBlock())) {
                        found.add(new BlockEsp.Found(new BlockPos(startX + localX, startY + localY, startZ + localZ), state.getBlock()));
                     }
                  }
               }
            }

            if (Thread.currentThread().isInterrupted()) {
               return found;
            }
         }
      }

      return found;
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.world != null && mc.player != null && !this.chunkResults.isEmpty()) {
         int alpha = Math.max(0, Math.min(255, Math.round(this.espAlpha.getValue())));
         int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
         boolean onlyBelow = this.belowY0.getValue();
         boolean drawTracers = this.tracers.getValue();
         Map<Block, Integer> colorCache = new HashMap<>();
         EspRenderUtil.begin();

         for (List<BlockEsp.Found> positions : this.chunkResults.values()) {
            for (BlockEsp.Found f : positions) {
               BlockPos pos = f.pos;
               if (!onlyBelow || pos.getY() < 0) {
                  Block block = f.block;
                  int blockColor = colorCache.computeIfAbsent(block, b -> this.blocks.getColor(Registries.BLOCK.getId(b).toString()));
                  int rgb = blockColor & 16777215;
                  float opacity = (blockColor >>> 24) / 255.0F;
                  EspRenderUtil.add(
                     new Box(
                        pos.getX() + 0.1,
                        pos.getY() + 0.05,
                        pos.getZ() + 0.1,
                        pos.getX() + 0.9,
                        pos.getY() + 0.85,
                        pos.getZ() + 0.9
                     ),
                     Math.round(alpha * opacity) << 24 | rgb,
                     Math.round(tAlpha * opacity),
                     drawTracers
                  );
               }
            }
         }

         EspRenderUtil.draw(event.getMatrixStack());
      }
   }

   private record Found(BlockPos pos, Block block) {
   }
}
