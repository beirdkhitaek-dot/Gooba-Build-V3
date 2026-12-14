package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos.Mutable;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.other.ScanOrder;
import ru.avdeeeeeva.utils.render.ChunkAreaRenderer;
import ru.avdeeeeeva.utils.render.ChunkPillarRenderer;
import ru.avdeeeeeva.utils.render.EspRenderUtil;
import ru.avdeeeeeva.utils.render.SkinCache;

@ModuleInfo(
   name = "Chunk Finder",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Scans For Chunks where there is likely to be a base at"
)
@Environment(EnvType.CLIENT)
public class ChunkFinder extends Module {
   private static final int RADIUS = 32;
   private static final int RESCAN_TICKS = 200;
   private static final int CHUNKS_PER_TICK = 64;
   private static final long SCAN_BUDGET_NS = 2000000L;
   private static final Predicate<BlockState> TARGET_PALETTE = state -> targetBlock(state.getBlock());
   private static final int CHUNK_COLOR = 41471;
   public final SliderSetting chunkAlpha = new SliderSetting(this, "Chunk Alpha", 200.0F, 0.0F, 255.0F, 1.0F);
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Mode 1", "Mode 2", "Mode 3");
   public final BooleanSetting noHoles = new BooleanSetting(this, "No Holes", false);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 255.0F, 0.0F, 255.0F, 1.0F).setVisible(() -> this.tracers.getValue());
   public final BooleanSetting chatNotify = new BooleanSetting(this, "Chat Notification", true);
   public final BooleanSetting toastNotify = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private ChunkFinder.ScanCursor cursor;
   private final Map<ChunkPos, ChunkFinder.Flag> flagged = new HashMap<>();
   private final Map<ChunkPos, Integer> scanned = new HashMap<>();
   private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
   private final Set<ChunkPos> queued = new HashSet<>();
   private ClientWorld world;
   private ChunkPos center;
   private int ticks;
   private boolean lastNoHoles;
   private String lastMode = "";

   @Override
   protected void onEnable() {
      this.reset();
      SkinCache.texture("GoofyGoobaa");
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   public String getInfoString() {
      return Integer.toString(this.flagged.size());
   }

   private void reset() {
      this.flagged.clear();
      this.scanned.clear();
      this.queue.clear();
      this.queued.clear();
      this.cursor = null;
      this.center = null;
      this.world = mc.world;
      this.ticks = 0;
      this.lastNoHoles = this.noHoles.getValue();
      this.lastMode = this.scanKey();
   }

   private String scanKey() {
      return this.mode.getValue();
   }

   private int minVeinLength() {
      if (this.mode.is("Mode 2")) {
         return 4;
      } else {
         return this.mode.is("Mode 3") ? 5 : 3;
      }
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend() && event.getPacket() instanceof ChunkDataS2CPacket chunkPacket) {
         ClientWorld var4 = mc.world;
         mc.execute(() -> {
            if (this.isEnabled() && var4 != null && mc.world == var4) {
               if (this.world != var4) {
                  this.reset();
               }

               ChunkPos cp = new ChunkPos(chunkPacket.getChunkX(), chunkPacket.getChunkZ());
               if (this.inRange(cp) && !this.flagged.containsKey(cp) && (this.cursor == null || !this.cursor.cp.equals(cp))) {
                  this.scanned.remove(cp);
                  if (this.queued.add(cp)) {
                     this.queue.addFirst(cp);
                  }
               }
            }
         });
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != this.world || this.lastNoHoles != this.noHoles.getValue()) {
         this.reset();
      }

      if (mc.world != null && mc.player != null) {
         if (!this.lastMode.equals(this.scanKey())) {
            this.lastMode = this.scanKey();
            this.flagged.clear();
            this.scanned.clear();
            this.queue.clear();
            this.queued.clear();
            this.cursor = null;
            if (this.center != null) {
               this.rebuild();
            }
         }

         this.ticks++;
         if (this.ticks % 20 == 0) {
            this.flagged.keySet().removeIf(cpx -> !mc.world.isChunkLoaded(cpx.x, cpx.z));
            this.scanned.keySet().removeIf(cpx -> !mc.world.isChunkLoaded(cpx.x, cpx.z));
         }

         ChunkPos current = mc.player.getChunkPos();
         if (!current.equals(this.center)) {
            this.center = current;
            this.flagged.keySet().removeIf(cpx -> !this.inRange(cpx));
            this.scanned.keySet().removeIf(cpx -> !this.inRange(cpx));
            if (this.cursor != null && !this.inRange(this.cursor.cp)) {
               this.cursor = null;
            }

            this.rebuild();
         } else if (this.queue.isEmpty() && this.cursor == null && this.ticks % 5 == 0) {
            this.rebuild();
         }

         long deadline = System.nanoTime() + 2000000L;
         int completed = 0;

         while (completed < 64 && System.nanoTime() < deadline) {
            if (this.cursor == null) {
               ChunkPos cp = this.queue.pollFirst();
               if (cp == null) {
                  break;
               }

               this.queued.remove(cp);
               if (this.flagged.containsKey(cp) || !this.inRange(cp) || !mc.world.isChunkLoaded(cp.x, cp.z)) {
                  continue;
               }

               this.cursor = new ChunkFinder.ScanCursor(mc.world.getChunk(cp.x, cp.z));
            }

            if (mc.world.isChunkLoaded(this.cursor.cp.x, this.cursor.cp.z)
               && mc.world.getChunk(this.cursor.cp.x, this.cursor.cp.z) == this.cursor.chunk) {
               if (!this.cursor.advance(deadline)) {
                  break;
               }

               this.scanned.put(this.cursor.cp, this.ticks);
               if (this.cursor.dig != null && !this.cursor.hole) {
                  this.flag(this.cursor.cp, this.cursor.dig);
               }

               this.cursor = null;
               completed++;
            } else {
               this.cursor = null;
            }
         }
      }
   }

   private static boolean targetBlock(Block b) {
      return b == Blocks.DIORITE || b == Blocks.ANDESITE || b == Blocks.GRAVEL || b == Blocks.SAND;
   }

   private boolean enclosed(WorldChunk chunk, Mutable probe, int x, int y, int z, Block target, int required) {
      if (this.blockAt(chunk, probe, x, y + 1, z) == target) {
         return false;
      } else {
         for (int depth = 1; depth < required; depth++) {
            if (this.blockAt(chunk, probe, x, y - depth, z) != target) {
               return false;
            }
         }

         int length = required;

         while (length <= 21 && this.blockAt(chunk, probe, x, y - length, z) == target) {
            length++;
         }

         for (int depthx = 0; depthx < length; depthx++) {
            int level = y - depthx;
            if (this.blockAt(chunk, probe, x - 1, level, z) != Blocks.STONE
               || this.blockAt(chunk, probe, x + 1, level, z) != Blocks.STONE
               || this.blockAt(chunk, probe, x, level, z - 1) != Blocks.STONE
               || this.blockAt(chunk, probe, x, level, z + 1) != Blocks.STONE) {
               return false;
            }
         }

         return true;
      }
   }

   private Block blockAt(WorldChunk chunk, Mutable probe, int x, int y, int z) {
      return this.state(chunk, probe.set(x, y, z)).getBlock();
   }

   private BlockState state(WorldChunk chunk, BlockPos pos) {
      if (pos.getY() < chunk.getBottomY() || pos.getY() >= chunk.getBottomY() + chunk.getHeight()) {
         return Blocks.AIR.getDefaultState();
      } else if (pos.getX() >> 4 == chunk.getPos().x && pos.getZ() >> 4 == chunk.getPos().z) {
         return chunk.getBlockState(pos);
      } else {
         return !mc.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            ? Blocks.AIR.getDefaultState()
            : mc.world.getBlockState(pos);
      }
   }

   private boolean passable(WorldChunk chunk, BlockPos pos) {
      if (!mc.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
         return true;
      } else {
         VoxelShape shape = this.state(chunk, pos).getCollisionShape(mc.world, pos);
         return shape.isEmpty() || !VoxelShapes.fullCube().equals(shape);
      }
   }

   private boolean holeSection(WorldChunk chunk, BlockPos p, int axis) {
      Direction along = axis == 2 ? Direction.SOUTH : Direction.EAST;
      Direction across = axis == 2 ? Direction.EAST : Direction.SOUTH;
      int size = axis == 0 ? 1 : 3;
      if (!this.passable(chunk, p.offset(along, -1)) && !this.passable(chunk, p.offset(along, size))) {
         for (int i = 0; i < size; i++) {
            BlockPos q = p.offset(along, i);
            if (!this.passable(chunk, q) || this.passable(chunk, q.offset(across)) || this.passable(chunk, q.offset(across, -1))) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private boolean hasFourDeepHole(WorldChunk chunk, BlockPos pos) {
      for (int axis = 0; axis < 3; axis++) {
         boolean found = true;

         for (int dy = 0; dy < 4; dy++) {
            if (!this.holeSection(chunk, pos.up(dy), axis)) {
               found = false;
               break;
            }
         }

         if (found) {
            return true;
         }
      }

      return false;
   }

   private boolean inRange(ChunkPos cp) {
      int r = radius();
      return this.center != null && Math.abs(cp.x - this.center.x) <= r && Math.abs(cp.z - this.center.z) <= r;
   }

   private static int radius() {
      int view = mc.options == null ? 32 : (Integer)mc.options.getViewDistance().getValue();
      return Math.max(32, view + 1);
   }

   private void rebuild() {
      this.queue.removeIf(cpx -> !this.inRange(cpx) || this.flagged.containsKey(cpx) || !mc.world.isChunkLoaded(cpx.x, cpx.z));
      this.queued.clear();
      this.queued.addAll(this.queue);
      List<ChunkPos> next = new ArrayList<>();
      int r = radius();

      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            ChunkPos cp = new ChunkPos(this.center.x + dx, this.center.z + dz);
            if (!this.queued.contains(cp)
               && !this.flagged.containsKey(cp)
               && this.ticks - this.scanned.getOrDefault(cp, -200) >= 200
               && mc.world.isChunkLoaded(cp.x, cp.z)) {
               next.add(cp);
            }
         }
      }

      next.sort(Comparator.comparingInt(cpx -> Math.abs(cpx.x - this.center.x) + Math.abs(cpx.z - this.center.z)));
      this.queue.addAll(next);
      this.queued.addAll(next);
   }

   private void flag(ChunkPos cp, BlockPos dig) {
      if (this.flagged.putIfAbsent(cp, new ChunkFinder.Flag(cp, dig, System.currentTimeMillis())) == null) {
         this.notifyFlag(dig);
      }
   }

   private void notifyFlag(BlockPos dig) {
      if (mc.player != null) {
         String coords = dig.getX() + ", " + dig.getY() + ", " + dig.getZ();
         if (this.toastNotify.getValue()) {
            NotificationManager.sendHead("Chunk Found", "GoofyGoobaa", 5000L);
         }

         if (this.chatNotify.getValue()) {
            ChatUtils.addFoundMessage("Chunk Finder", null, coords);
         }

         if (this.sound.getValue()) {
            mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.2F, 1.2F);
         }
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null && mc.world == this.world && !this.flagged.isEmpty()) {
         this.renderArea(event, ColorUtil.replAlpha(41471, Math.round(this.chunkAlpha.getValue())));
      }
   }

   private void renderArea(EventRender3D event, int veinColor) {
      Set<ChunkPos> cells = new HashSet<>();
      List<ChunkPillarRenderer.Pillar> centres = new ArrayList<>();
      List<ChunkPos> corners = new ArrayList<>();

      for (ChunkFinder.Flag flag : this.flagged.values()) {
         if (ScanOrder.inRenderDistance(flag.cp)) {
            int minX = (flag.dig.getX() & 15) < 8 ? flag.cp.x - 1 : flag.cp.x;
            int minZ = (flag.dig.getZ() & 15) < 8 ? flag.cp.z - 1 : flag.cp.z;

            for (int dx = 0; dx <= 1; dx++) {
               for (int dz = 0; dz <= 1; dz++) {
                  cells.add(new ChunkPos(minX + dx, minZ + dz));
               }
            }

            ChunkPos corner = new ChunkPos(minX, minZ);
            corners.add(corner);
            centres.add(new ChunkPillarRenderer.Pillar(corner, 60, flag.foundAt));
         }
      }

      this.areaRenderer.begin();
      this.areaRenderer.addCells(this, cells, 60.0, veinColor);
      this.areaRenderer.draw(event.getMatrixStack());
      ChunkPillarRenderer.renderVortex(event.getMatrixStack(), centres, 41471, 16.0F);
      if (this.tracers.getValue()) {
         int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
         EspRenderUtil.begin();

         for (ChunkPos c : corners) {
            Box area = new Box(c.getStartX(), 60.0, c.getStartZ(), c.getStartX() + 32.0, 60.05, c.getStartZ() + 32.0);
            EspRenderUtil.add(area, ColorUtil.replAlpha(41471, 0), tAlpha, true);
         }

         EspRenderUtil.draw(event.getMatrixStack());
      }
   }

   private record Flag(ChunkPos cp, BlockPos dig, long foundAt) {
   }

   private final class ScanCursor {
      final WorldChunk chunk;
      final ChunkPos cp;
      final ChunkSection[] sections;
      final int bottom;
      final int top;
      final Mutable probe = new Mutable();
      final Mutable anchor = new Mutable();
      final int veinLength = ChunkFinder.this.minVeinLength();
      int sectionIndex;
      int blockIndex;
      int holeIndex;
      boolean sectionChecked;
      BlockPos dig;
      boolean hole;

      ScanCursor(WorldChunk chunk) {
         this.chunk = chunk;
         this.cp = chunk.getPos();
         this.sections = chunk.getSectionArray();
         this.bottom = chunk.getBottomY();
         this.top = this.bottom + chunk.getHeight();
         this.sectionIndex = this.sections.length - 1;
      }

      boolean advance(long deadline) {
         if (this.dig != null) {
            return this.checkHoles(deadline);
         } else {
            while (this.sectionIndex >= 0) {
               if (System.nanoTime() >= deadline) {
                  return false;
               }

               ChunkSection section = this.sections[this.sectionIndex];
               if (!this.sectionChecked) {
                  if (section == null || section.isEmpty() || !section.hasAny(ChunkFinder.TARGET_PALETTE)) {
                     this.sectionIndex--;
                     continue;
                  }

                  this.sectionChecked = true;
               }

               while (true) {
                  if (this.blockIndex < 4096) {
                     if ((this.blockIndex & 31) == 0 && System.nanoTime() >= deadline) {
                        return false;
                     }

                     int index = this.blockIndex++;
                     int lx = index & 15;
                     int lz = index >> 4 & 15;
                     int ly = 15 - (index >> 8);
                     Block block = section.getBlockState(lx, ly, lz).getBlock();
                     if (!ChunkFinder.targetBlock(block)) {
                        continue;
                     }

                     int x = this.cp.getStartX() + lx;
                     int y = this.bottom + this.sectionIndex * 16 + ly;
                     int z = this.cp.getStartZ() + lz;
                     if (block == Blocks.SAND && y >= 50 || !ChunkFinder.this.enclosed(this.chunk, this.probe, x, y, z, block, this.veinLength)) {
                        continue;
                     }

                     this.anchor.set(x, y, z);
                     if (block == Blocks.SAND && IMinecraft.mc.world.getBiome(this.anchor).matchesKey(BiomeKeys.DESERT)) {
                        continue;
                     }

                     this.dig = this.anchor.toImmutable();
                     return !ChunkFinder.this.noHoles.getValue() || this.checkHoles(deadline);
                  }

                  this.sectionIndex--;
                  this.blockIndex = 0;
                  this.sectionChecked = false;
                  break;
               }
            }

            return true;
         }
      }

      private boolean checkHoles(long deadline) {
         while (this.holeIndex < (this.top - this.bottom - 3) * 256) {
            if ((this.holeIndex & 15) == 0 && System.nanoTime() >= deadline) {
               return false;
            }

            int index = this.holeIndex++;
            this.anchor.set(this.cp.getStartX() + (index & 15), this.bottom + (index >> 8), this.cp.getStartZ() + (index >> 4 & 15));
            if (ChunkFinder.this.hasFourDeepHole(this.chunk, this.anchor)) {
               this.hole = true;
               return true;
            }
         }

         return true;
      }
   }
}
