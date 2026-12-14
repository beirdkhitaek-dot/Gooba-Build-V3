package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ServerInfo;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

final class ChunkGrowthTracker implements IMinecraft {
   private final Map<ChunkPos, ChunkGrowthTracker.TrackedChunk> chunks = new HashMap<>();
   private final List<ChunkPos> flagged = new ArrayList<>();
   private ClientWorld world;
   private boolean donut;
   private long tick;

   List<ChunkPos> flagged() {
      return this.flagged;
   }

   void tick(int radius, float sensitivity, boolean forceDonutKelp) {
      if (mc.world != null && mc.player != null) {
         boolean specialKelp = forceDonutKelp || this.isDonutServer();
         if (this.world != mc.world || this.donut != specialKelp) {
            this.reset(mc.world, specialKelp);
         }

         this.tick++;
         ChunkPos center = mc.player.getChunkPos();
         int scanRadius = radius + 2;
         this.chunks.entrySet().removeIf(entry -> {
            ChunkPos posx = entry.getKey();
            return separation(center, posx) > scanRadius || this.loadedChunk(posx) != entry.getValue().chunk;
         });
         ChunkGrowthTracker.TrackedChunk next = null;

         for (int x = center.x - scanRadius; x <= center.x + scanRadius; x++) {
            for (int z = center.z - scanRadius; z <= center.z + scanRadius; z++) {
               ChunkPos pos = new ChunkPos(x, z);
               ChunkGrowthTracker.TrackedChunk tracked = this.chunks.get(pos);
               if (tracked == null) {
                  WorldChunk chunk = this.loadedChunk(pos);
                  if (chunk == null) {
                     continue;
                  }

                  tracked = new ChunkGrowthTracker.TrackedChunk(chunk);
                  this.chunks.put(pos, tracked);
                  this.dirtyAround(pos);
               }

               if (tracked.dirty && (next == null || tracked.scannedAt < next.scannedAt)) {
                  next = tracked;
               }
            }
         }

         if (next != null) {
            next.evidence = GrowthEvidence.scan(this.world, next.chunk, this.donut, next.kelpGrowth.size());
            next.dirty = false;
            next.scannedAt = this.tick;
         }

         if (this.tick % 5L == 0L) {
            this.updateFlags(center, radius, sensitivity);
         }
      } else {
         this.reset(null, false);
      }
   }

   void onBlockUpdate(BlockUpdateEvent event) {
      if (this.world != null && this.world == mc.world && mc.isOnThread()) {
         BlockPos at = event.getPos();
         ChunkPos pos = new ChunkPos(at);
         ChunkGrowthTracker.TrackedChunk tracked = this.chunks.get(pos);
         if (this.donut
            && tracked != null
            && event.getOldState().isOf(Blocks.KELP)
            && event.getState().isOf(Blocks.KELP_PLANT)
            && tracked.kelpGrowth.size() < 8) {
            tracked.kelpGrowth.add(at.toImmutable());
         }

         if (tracked != null) {
            tracked.dirty = true;
         }

         if ((at.getX() & 15) == 0 || (at.getX() & 15) == 15 || (at.getZ() & 15) == 0 || (at.getZ() & 15) == 15) {
            this.dirtyAround(pos);
         }
      }
   }

   private void updateFlags(ChunkPos center, int radius, float sensitivity) {
      this.flagged.clear();

      for (Entry<ChunkPos, ChunkGrowthTracker.TrackedChunk> entry : this.chunks.entrySet()) {
         ChunkPos pos = entry.getKey();
         GrowthEvidence evidence = entry.getValue().evidence;
         if (evidence != null && separation(center, pos) <= radius) {
            boolean excluded = false;
            EnumMap<GrowthEvidence.Kind, GrowthEvidence.Sample> nearby = new EnumMap<>(GrowthEvidence.Kind.class);

            for (Entry<ChunkPos, ChunkGrowthTracker.TrackedChunk> neighbor : this.chunks.entrySet()) {
               int gap = separation(pos, neighbor.getKey());
               if (gap <= radius + 2) {
                  GrowthEvidence baseline = neighbor.getValue().evidence;
                  if (baseline != null) {
                     if (gap <= radius && baseline.unspreadDirt()) {
                        excluded = true;
                        break;
                     }

                     if (gap != 0) {
                        baseline.addTo(nearby);
                     }
                  }
               }
            }

            if (!excluded && evidence.differenceFrom(nearby) + 1.0E-9 >= sensitivity) {
               this.flagged.add(pos);
            }
         }
      }
   }

   private boolean isDonutServer() {
      ServerInfo server = mc.getCurrentServerEntry();
      if (server == null) {
         return false;
      } else {
         String host = server.address.toLowerCase(Locale.ROOT).split(":", 2)[0];
         return host.equals("donutsmp.net") || host.endsWith(".donutsmp.net");
      }
   }

   private WorldChunk loadedChunk(ChunkPos pos) {
      return this.world.getChunkManager().getChunk(pos.x, pos.z, ChunkStatus.FULL, false);
   }

   private void dirtyAround(ChunkPos pos) {
      for (int x = pos.x - 1; x <= pos.x + 1; x++) {
         for (int z = pos.z - 1; z <= pos.z + 1; z++) {
            ChunkGrowthTracker.TrackedChunk tracked = this.chunks.get(new ChunkPos(x, z));
            if (tracked != null) {
               tracked.dirty = true;
            }
         }
      }
   }

   private static int separation(ChunkPos first, ChunkPos second) {
      return Math.max(Math.abs(first.x - second.x), Math.abs(first.z - second.z));
   }

   void reset(ClientWorld nextWorld, boolean nextDonut) {
      this.chunks.clear();
      this.flagged.clear();
      this.world = nextWorld;
      this.donut = nextDonut;
      this.tick = 0L;
   }

   private static final class TrackedChunk {
      final WorldChunk chunk;
      final Set<BlockPos> kelpGrowth = new HashSet<>();
      GrowthEvidence evidence;
      long scannedAt;
      boolean dirty = true;

      TrackedChunk(WorldChunk chunk) {
         this.chunk = chunk;
      }
   }
}
