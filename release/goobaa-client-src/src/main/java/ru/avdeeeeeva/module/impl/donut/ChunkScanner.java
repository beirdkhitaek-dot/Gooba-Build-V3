package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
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
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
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
import ru.avdeeeeeva.utils.render.ChunkBloomRenderer;
import ru.avdeeeeeva.utils.render.ChunkPillarRenderer;
import ru.avdeeeeeva.utils.render.ChunkSwirlRenderer;
import ru.avdeeeeeva.utils.render.EspRenderUtil;
import ru.avdeeeeeva.utils.render.SkinCache;

@ModuleInfo(
   name = "Chunk Scanner",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Finds patched shafts dug through ore blobs (Chunk Finder V2)"
)
@Environment(EnvType.CLIENT)
public class ChunkScanner extends Module {
   private static final int RADIUS = 32;
   private static final int RESCAN_TICKS = 200;
   private static final int CHUNKS_PER_TICK = 64;
   private static final long SCAN_BUDGET_NS = 4000000L;
   private static final Predicate<BlockState> TARGET_PALETTE = state -> targetBlock(state.getBlock());
   private static final int CHUNK_COLOR = 10223406;
   public final SliderSetting chunkAlpha = new SliderSetting(this, "Chunk Alpha", 200.0F, 0.0F, 255.0F, 1.0F);
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Mode 1", "Mode 2", "Mode 3");
   public final BooleanSetting noHoles = new BooleanSetting(this, "No Holes", false);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 255.0F, 0.0F, 255.0F, 1.0F).setVisible(() -> this.tracers.getValue());
   public final BooleanSetting chatNotify = new BooleanSetting(this, "Chat Notification", true);
   public final BooleanSetting toastNotify = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private final ChunkSwirlRenderer swirlRenderer = new ChunkSwirlRenderer();
   private ChunkScanner.ScanCursor cursor;
   private final Map<ChunkPos, ChunkScanner.Flag> flagged = new HashMap<>();
   private final Map<ChunkPos, Integer> scanned = new HashMap<>();
   private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
   private final Set<ChunkPos> queued = new HashSet<>();
   private ClientWorld world;
   private ChunkPos center;
   private int ticks;
   private boolean lastNoHoles;
   private String lastMode = "";
   private static final int V2_MIN_Y = 0;
   private static final int V2_MAX_Y = 32;
   private static final int GW = 19;
   private static final int GH = 35;
   private static final byte G_OTHER = 0;
   private static final byte G_AIR = 1;
   private static final byte G_STONE = 2;
   private static final byte G_DEEPSLATE = 3;
   private static final byte G_DIORITE = 4;
   private static final byte G_ANDESITE = 5;
   private static final byte G_GRAVEL = 6;
   private static final byte G_DIRT = 7;
   private static final byte G_GRANITE = 8;
   private static final byte G_CLAY = 9;
   private static final ThreadLocal<ChunkScanner.V2Scan> V2_SCAN = ThreadLocal.withInitial(ChunkScanner.V2Scan::new);
   private static final int V2_WORKERS = Math.max(2, Math.min(6, Runtime.getRuntime().availableProcessors() - 2));
   private static final ExecutorService V2_POOL = Executors.newFixedThreadPool(V2_WORKERS, r -> {
      Thread t = new Thread(r, "Goobaa-ChunkScanner");
      t.setDaemon(true);
      t.setPriority(4);
      return t;
   });
   private static final int V2_IN_FLIGHT = 512;
   private final ConcurrentLinkedQueue<ChunkScanner.V2Result> v2Results = new ConcurrentLinkedQueue<>();
   private final Set<ChunkPos> v2Pending = new HashSet<>();
   private final AtomicInteger v2Epoch = new AtomicInteger();
   private final Set<ChunkPos> v2Dirty = new HashSet<>();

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
      this.dropV2Work();
   }

   private void dropV2Work() {
      this.v2Epoch.incrementAndGet();
      this.v2Pending.clear();
      this.v2Results.clear();
      this.v2Dirty.clear();
   }

   private String scanKey() {
      return this.mode.getValue();
   }

   private boolean v2() {
      return true;
   }

   private int minVeinLength() {
      if (this.mode.is("Mode 2")) {
         return 4;
      } else {
         return this.mode.is("Mode 3") ? 5 : 3;
      }
   }

   private int minShaftHeight() {
      if (this.mode.is("Mode 2")) {
         return 3;
      } else {
         return this.mode.is("Mode 3") ? 4 : 2;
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

               if (this.v2()) {
                  for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                     ChunkPos n = new ChunkPos(cp.x + d[0], cp.z + d[1]);
                     if (this.inRange(n) && !this.flagged.containsKey(n) && this.scanned.remove(n) != null && this.queued.add(n)) {
                        this.queue.addLast(n);
                     }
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
            this.dropV2Work();
            if (this.center != null) {
               this.rebuild();
            }
         }

         this.ticks++;
         boolean v2 = this.v2();
         if (this.ticks % 20 == 0) {
            if (v2) {
               this.flagged.keySet().removeIf(cpx -> !ScanOrder.inRenderDistance(cpx));
            } else {
               this.flagged.keySet().removeIf(cpx -> !mc.world.isChunkLoaded(cpx.x, cpx.z));
            }

            this.scanned.keySet().removeIf(cpx -> !mc.world.isChunkLoaded(cpx.x, cpx.z));
         }

         ChunkPos current = mc.player.getChunkPos();
         if (!current.equals(this.center)) {
            this.center = current;
            if (!v2) {
               this.flagged.keySet().removeIf(cpx -> !this.inRange(cpx));
            }

            this.scanned.keySet().removeIf(cpx -> !this.inRange(cpx));
            if (this.cursor != null && !this.inRange(this.cursor.cp)) {
               this.cursor = null;
            }

            this.rebuild();
         } else if (this.queue.isEmpty() && this.cursor == null && this.ticks % (v2 ? 2 : 5) == 0) {
            this.rebuild();
         }

         if (v2) {
            this.tickV2();
         } else {
            long deadline = System.nanoTime() + 4000000L;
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

                  this.cursor = new ChunkScanner.ScanCursor(mc.world.getChunk(cp.x, cp.z));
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

   private static byte code(Block b) {
      if (b == Blocks.STONE) {
         return 2;
      } else if (b == Blocks.DEEPSLATE) {
         return 3;
      } else if (b == Blocks.DIORITE) {
         return 4;
      } else if (b == Blocks.ANDESITE) {
         return 5;
      } else if (b == Blocks.GRAVEL) {
         return 6;
      } else if (b == Blocks.DIRT) {
         return 7;
      } else if (b == Blocks.GRANITE) {
         return 8;
      } else {
         return b == Blocks.CLAY ? 9 : (byte)(b != Blocks.AIR && b != Blocks.CAVE_AIR && b != Blocks.VOID_AIR ? 0 : 1);
      }
   }

   private static boolean blob(byte b) {
      return b >= 4;
   }

   private static boolean carriesStone(byte b) {
      return b == 2 || b == 3;
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (this.v2()) {
         BlockPos pos = event.getPos();
         if (pos.getY() >= -1 && pos.getY() <= 33) {
            int cx = pos.getX() >> 4;
            int cz = pos.getZ() >> 4;
            int lx = pos.getX() & 15;
            int lz = pos.getZ() & 15;
            this.v2Dirty.add(new ChunkPos(cx, cz));
            if (lx <= 1) {
               this.v2Dirty.add(new ChunkPos(cx - 1, cz));
            }

            if (lx >= 14) {
               this.v2Dirty.add(new ChunkPos(cx + 1, cz));
            }

            if (lz <= 1) {
               this.v2Dirty.add(new ChunkPos(cx, cz - 1));
            }

            if (lz >= 14) {
               this.v2Dirty.add(new ChunkPos(cx, cz + 1));
            }
         }
      }
   }

   private void tickV2() {
      int epoch = this.v2Epoch.get();
      if (!this.v2Dirty.isEmpty()) {
         Iterator<ChunkPos> it = this.v2Dirty.iterator();

         while (it.hasNext()) {
            ChunkPos cp = it.next();
            if (!this.v2Pending.contains(cp)) {
               it.remove();
               if (!this.flagged.containsKey(cp) && this.inRange(cp)) {
                  this.scanned.remove(cp);
                  if (!this.queued.add(cp)) {
                     this.queue.remove(cp);
                  }

                  this.queue.addFirst(cp);
               }
            }
         }
      }

      ChunkScanner.V2Result r;
      while ((r = this.v2Results.poll()) != null) {
         if (r.epoch == epoch) {
            this.v2Pending.remove(r.cp);
            this.scanned.put(r.cp, this.ticks);
            if (r.dig != null && this.inRange(r.cp)) {
               this.flag(r.cp, r.dig);
            }
         }
      }

      int need = this.minShaftHeight();
      boolean noHoles = this.noHoles.getValue();

      while (this.v2Pending.size() < 512) {
         ChunkPos cp = this.queue.pollFirst();
         if (cp == null) {
            break;
         }

         this.queued.remove(cp);
         if (!this.flagged.containsKey(cp) && !this.v2Pending.contains(cp) && this.inRange(cp) && mc.world.isChunkLoaded(cp.x, cp.z)) {
            WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
            if (chunk != null) {
               this.v2Pending.add(cp);
               V2_POOL.execute(() -> {
                  BlockPos dig = null;

                  try {
                     ChunkScanner.V2Scan scan = V2_SCAN.get();
                     dig = scan.findPatchedShaft(chunk, need);
                     if (dig != null && noHoles && scan.hasOpenShaft()) {
                        dig = null;
                     }
                  } catch (Throwable var8x) {
                  }

                  this.v2Results.add(new ChunkScanner.V2Result(epoch, cp, dig));
               });
            }
         }
      }
   }

   private void flag(ChunkPos cp, BlockPos dig) {
      if (this.flagged.putIfAbsent(cp, new ChunkScanner.Flag(cp, dig, System.currentTimeMillis())) == null) {
         this.notifyFlag(dig);
      }
   }

   private void notifyFlag(BlockPos dig) {
      if (mc.player != null) {
         String coords = dig.getX() + ", " + dig.getY() + ", " + dig.getZ();
         if (this.toastNotify.getValue() && this.v2()) {
            NotificationManager.sendHead("Chunk Found", "GoofyGoobaa", 5000L);
         } else if (this.toastNotify.getValue()) {
            NotificationManager.send("Chunk Finder found at " + coords, NotificationManager.Type.INFO, new ItemStack(Blocks.CHEST), 5000L);
         }

         if (this.chatNotify.getValue()) {
            ChatUtils.addFoundMessage("Chunk Scanner", null, coords);
         }

         if (this.sound.getValue()) {
            mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.2F, 1.2F);
         }
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null && mc.world == this.world && !this.flagged.isEmpty()) {
         int veinColor = ColorUtil.replAlpha(10223406, Math.round(this.chunkAlpha.getValue()));
         if (this.v2()) {
            this.renderV2(event, veinColor);
         } else {
            Set<ChunkPos> veins = new HashSet<>();

            for (ChunkScanner.Flag flag : this.flagged.values()) {
               if (mc.world.isChunkLoaded(flag.cp.x, flag.cp.z) && ScanOrder.inRenderDistance(flag.cp)) {
                  veins.add(flag.cp);
               }
            }

            this.areaRenderer.begin();
            this.areaRenderer.addCells(this, veins, 60.0, veinColor);
            this.areaRenderer.draw(event.getMatrixStack());
            this.swirlRenderer.begin(event.getMatrixStack());

            for (ChunkPos cp : veins) {
               this.swirlRenderer.swirl(cp, 60.0, 10223406);
            }

            this.swirlRenderer.draw();
            if (this.tracers.getValue()) {
               int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
               EspRenderUtil.begin();

               for (ChunkPos cp : veins) {
                  EspRenderUtil.add(chunkBox(cp), ColorUtil.replAlpha(10223406, 0), tAlpha, true);
               }

               EspRenderUtil.draw(event.getMatrixStack());
            }
         }
      }
   }

   private void renderV2(EventRender3D event, int veinColor) {
      Set<ChunkPos> cells = new HashSet<>();
      List<ChunkPillarRenderer.Pillar> centres = new ArrayList<>();
      List<ChunkPos> corners = new ArrayList<>();

      for (ChunkScanner.Flag flag : this.flagged.values()) {
         if (ScanOrder.inRenderDistance(flag.cp)) {
            int minX = flag.cp.x - 1;
            int minZ = flag.cp.z - 1;

            for (int dx = 0; dx <= 2; dx++) {
               for (int dz = 0; dz <= 2; dz++) {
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
      ChunkBloomRenderer.render(event.getMatrixStack(), centres, 10223406, 24.0F);
      if (this.tracers.getValue()) {
         int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
         EspRenderUtil.begin();

         for (ChunkPos c : corners) {
            Box area = new Box(c.getStartX(), 60.0, c.getStartZ(), c.getStartX() + 48.0, 60.05, c.getStartZ() + 48.0);
            EspRenderUtil.add(area, ColorUtil.replAlpha(10223406, 0), tAlpha, true);
         }

         EspRenderUtil.draw(event.getMatrixStack());
      }
   }

   private static Box chunkBox(ChunkPos cp) {
      return new Box(cp.getStartX(), 60.0, cp.getStartZ(), cp.getStartX() + 16.0, 60.05, cp.getStartZ() + 16.0);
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
                  if (section == null || section.isEmpty() || !section.hasAny(ChunkScanner.TARGET_PALETTE)) {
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
                     if (!ChunkScanner.targetBlock(block)) {
                        continue;
                     }

                     int x = this.cp.getStartX() + lx;
                     int y = this.bottom + this.sectionIndex * 16 + ly;
                     int z = this.cp.getStartZ() + lz;
                     if (block == Blocks.SAND && y >= 50
                        || !ChunkScanner.this.enclosed(this.chunk, this.probe, x, y, z, block, ChunkScanner.this.minVeinLength())) {
                        continue;
                     }

                     this.anchor.set(x, y, z);
                     if (block == Blocks.SAND && IMinecraft.mc.world.getBiome(this.anchor).matchesKey(BiomeKeys.DESERT)) {
                        continue;
                     }

                     this.dig = this.anchor.toImmutable();
                     return !ChunkScanner.this.noHoles.getValue() || this.checkHoles(deadline);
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
            if (ChunkScanner.this.hasFourDeepHole(this.chunk, this.anchor)) {
               this.hole = true;
               return true;
            }
         }

         return true;
      }
   }

   private record V2Result(int epoch, ChunkPos cp, BlockPos dig) {
   }

   private static final class V2Scan implements IMinecraft {
      private final byte[] grid = new byte[12635];
      private final WorldChunk[] around = new WorldChunk[9];

      private byte g(int lx, int y, int lz) {
         int gy = y - -1;
         return lx >= -1 && lx <= 17 && lz >= -1 && lz <= 17 && gy >= 0 && gy < 35 ? this.grid[(gy * 19 + lz + 1) * 19 + lx + 1] : 1;
      }

      private boolean fillGrid(WorldChunk chunk) {
         int bottom = chunk.getBottomY();
         ChunkSection[] own = chunk.getSectionArray();
         boolean stone = false;
         boolean blob = false;

         for (int y = 0; y <= 32 && (!stone || !blob); y += 16) {
            int i = y - bottom >> 4;
            if (i >= 0 && i < own.length && own[i] != null && !own[i].isEmpty()) {
               stone |= own[i].hasAny(st -> st.isOf(Blocks.STONE));
               blob |= own[i].hasAny(st -> ChunkScanner.blob(ChunkScanner.code(st.getBlock())));
            }
         }

         int topSection = Math.min(32, bottom + chunk.getHeight() - 1) - bottom >> 4;
         if (topSection >= 0 && topSection < own.length && own[topSection] != null) {
            stone |= own[topSection].hasAny(st -> st.isOf(Blocks.STONE));
            blob |= own[topSection].hasAny(st -> ChunkScanner.blob(ChunkScanner.code(st.getBlock())));
         }

         if (stone && blob) {
            ChunkPos cp = chunk.getPos();

            for (int dz = -1; dz <= 1; dz++) {
               for (int dx = -1; dx <= 1; dx++) {
                  this.around[(dz + 1) * 3 + dx + 1] = dx == 0 && dz == 0
                     ? chunk
                     : mc.world.getChunkManager().getWorldChunk(cp.x + dx, cp.z + dz, false);
               }
            }

            for (int gy = 0; gy < 35; gy++) {
               int yx = -1 + gy;
               int si = yx - bottom >> 4;

               for (int lz = -1; lz <= 17; lz++) {
                  int cz = lz < 0 ? 0 : (lz > 15 ? 2 : 1);

                  for (int lx = -1; lx <= 17; lx++) {
                     int cx = lx < 0 ? 0 : (lx > 15 ? 2 : 1);
                     WorldChunk c = this.around[cz * 3 + cx];
                     byte v = 1;
                     if (c != null && yx >= bottom && yx < bottom + c.getHeight()) {
                        ChunkSection s = c.getSectionArray()[si];
                        if (s != null && !s.isEmpty()) {
                           v = ChunkScanner.code(s.getBlockState(lx & 15, yx & 15, lz & 15).getBlock());
                        }
                     }

                     this.grid[(gy * 19 + lz + 1) * 19 + lx + 1] = v;
                  }
               }
            }

            return true;
         } else {
            return false;
         }
      }

      BlockPos findPatchedShaft(WorldChunk chunk, int need) {
         if (!this.fillGrid(chunk)) {
            return null;
         } else {
            int startX = chunk.getPos().getStartX();
            int startZ = chunk.getPos().getStartZ();
            int[] lastY = new int[256];
            int[] shapeOf = new int[256];
            byte[] wallOf = new byte[256];
            int[] height = new int[256];
            Arrays.fill(lastY, Integer.MIN_VALUE);

            for (int y = 0; y <= 32; y++) {
               for (int lz = 0; lz < 16; lz++) {
                  for (int lx = 0; lx < 16; lx++) {
                     if (this.g(lx, y, lz) == 2) {
                        byte west = this.g(lx - 1, y, lz);
                        if (ChunkScanner.blob(west) && this.g(lx, y, lz - 1) == west) {
                           int shape = this.stoneGroup(lx, y, lz, west);
                           if (shape != 0) {
                              int i = lz << 4 | lx;
                              boolean onTop = lastY[i] == y - 1 && shapeOf[i] == shape && wallOf[i] == west;
                              height[i] = onTop ? height[i] + 1 : 1;
                              lastY[i] = y;
                              shapeOf[i] = shape;
                              wallOf[i] = west;
                              int required = west == 7 ? Math.max(need, 5) : need;
                              if (height[i] >= required && this.continues(lx, y + 1, lz, shape) && this.continues(lx, y - height[i], lz, shape)) {
                                 return new BlockPos(startX + lx, y - height[i] + 1, startZ + lz);
                              }
                           }
                        }
                     }
                  }
               }
            }

            return null;
         }
      }

      private int stoneGroup(int x, int y, int z, byte wall) {
         int shape = 0;

         for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
               if (this.g(x + dx, y, z + dz) == 2) {
                  shape |= 1 << dx * 2 + dz;
               }
            }
         }

         if ((shape & 8) != 0 && (shape & 2) == 0 && (shape & 4) == 0) {
            shape &= -9;
         }

         for (int dx = -1; dx <= 2; dx++) {
            for (int dzx = -1; dzx <= 2; dzx++) {
               boolean inside = dx >= 0 && dx <= 1 && dzx >= 0 && dzx <= 1 && (shape & 1 << dx * 2 + dzx) != 0;
               if (inside) {
                  if (this.g(x + dx, y + 1, z + dzx) == 1 || this.g(x + dx, y - 1, z + dzx) == 1) {
                     return 0;
                  }
               } else {
                  boolean touches = false;

                  for (int ox = -1; ox <= 1 && !touches; ox++) {
                     for (int oz = -1; oz <= 1 && !touches; oz++) {
                        int gx = dx + ox;
                        int gz = dzx + oz;
                        if (gx >= 0 && gx <= 1 && gz >= 0 && gz <= 1 && (shape & 1 << gx * 2 + gz) != 0) {
                           touches = true;
                        }
                     }
                  }

                  if (touches && this.g(x + dx, y, z + dzx) != wall) {
                     return 0;
                  }
               }
            }
         }

         return shape;
      }

      private boolean continues(int x, int y, int z, int shape) {
         for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
               if ((shape & 1 << dx * 2 + dz) != 0 && !ChunkScanner.carriesStone(this.g(x + dx, y, z + dz))) {
                  return false;
               }
            }
         }

         return true;
      }

      boolean hasOpenShaft() {
         for (int y = 0; y <= 29; y++) {
            for (int lz = 0; lz < 16; lz++) {
               for (int lx = 0; lx < 16; lx++) {
                  if (this.g(lx, y, lz) == 1) {
                     for (int axis = 0; axis < 3; axis++) {
                        boolean deep = true;

                        for (int dy = 0; dy < 4 && deep; dy++) {
                           deep = this.holeSlice(lx, y + dy, lz, axis);
                        }

                        if (deep) {
                           return true;
                        }
                     }
                  }
               }
            }
         }

         return false;
      }

      private boolean holeSlice(int x, int y, int z, int axis) {
         int size = axis == 0 ? 1 : 3;
         int ax = axis == 2 ? 0 : 1;
         int az = axis == 2 ? 1 : 0;
         int cx = az;
         int cz = ax;
         if (this.g(x - ax, y, z - az) != 1 && this.g(x + ax * size, y, z + az * size) != 1) {
            for (int i = 0; i < size; i++) {
               int qx = x + ax * i;
               int qz = z + az * i;
               if (this.g(qx, y, qz) != 1 || this.g(qx + cx, y, qz + cz) == 1 || this.g(qx - cx, y, qz - cz) == 1) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      }
   }
}
