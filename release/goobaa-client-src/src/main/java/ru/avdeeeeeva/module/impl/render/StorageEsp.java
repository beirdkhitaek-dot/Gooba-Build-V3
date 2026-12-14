package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.block.PistonBlock;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.util.Identifier;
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
import ru.avdeeeeeva.utils.other.ScanOrder;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Storage ESP",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Highlights selected storage and utility blocks"
)
@Environment(EnvType.CLIENT)
public class StorageEsp extends Module {
   private static final List<String> TYPES = List.of(
      "minecraft:chest",
      "minecraft:trapped_chest",
      "minecraft:ender_chest",
      "minecraft:shulker_box",
      "minecraft:barrel",
      "minecraft:hopper",
      "minecraft:dropper",
      "minecraft:dispenser",
      "minecraft:smoker",
      "minecraft:crafter",
      "minecraft:spawner",
      "minecraft:detector_rail",
      "minecraft:powered_rail",
      "minecraft:activator_rail",
      "minecraft:observer",
      "minecraft:redstone_wire",
      "minecraft:redstone_block",
      "minecraft:note_block",
      "minecraft:redstone_lamp",
      "minecraft:redstone_torch",
      "minecraft:repeater",
      "minecraft:comparator",
      "minecraft:iron_door",
      "minecraft:piston",
      "minecraft:sticky_piston"
   );
   private static final Map<String, Integer> COLORS = Map.ofEntries(
      Map.entry("minecraft:chest", -34560),
      Map.entry("minecraft:trapped_chest", -33510),
      Map.entry("minecraft:ender_chest", -12058464),
      Map.entry("minecraft:shulker_box", -4587321),
      Map.entry("minecraft:barrel", -38785),
      Map.entry("minecraft:hopper", -14585603),
      Map.entry("minecraft:dropper", -11184811),
      Map.entry("minecraft:dispenser", -8750470),
      Map.entry("minecraft:smoker", -15466752),
      Map.entry("minecraft:crafter", -23296),
      Map.entry("minecraft:spawner", -65536),
      Map.entry("minecraft:detector_rail", -32908),
      Map.entry("minecraft:powered_rail", -42920),
      Map.entry("minecraft:activator_rail", -36238),
      Map.entry("minecraft:observer", -16711936),
      Map.entry("minecraft:redstone_wire", -42673),
      Map.entry("minecraft:redstone_block", -37541),
      Map.entry("minecraft:note_block", -5554944),
      Map.entry("minecraft:redstone_lamp", -6407168),
      Map.entry("minecraft:redstone_torch", -34439),
      Map.entry("minecraft:repeater", -36495),
      Map.entry("minecraft:comparator", -33925),
      Map.entry("minecraft:iron_door", -1),
      Map.entry("minecraft:piston", -16711919),
      Map.entry("minecraft:sticky_piston", -14635008)
   );
   private static final int CHUNKS_PER_TICK = 32;
   public final BlockListSetting blocks = new BlockListSetting(this, "Block List", TYPES, TYPES);
   public final BooleanSetting belowY0;
   public final BooleanSetting tracers;
   public final SliderSetting tracersAlpha;
   public final SliderSetting espAlpha;
   private final Map<Long, List<StorageEsp.FoundBlock>> found;
   private final Set<Long> scanned;
   private final Map<BlockPos, StorageEsp.FoundBlock> moving;
   private final Map<BlockPos, Long> movingSeen;
   private static final long MOVING_LINGER_MS = 1500L;
   private Map<Block, String> targets;
   private boolean includeShulkers;
   private int targetsHash;
   private boolean lastBelow;
   private int ticks;

   public StorageEsp() {
      COLORS.forEach(this.blocks::defaultColor);
      this.belowY0 = new BooleanSetting(this, "Below Y=0", false);
      this.tracers = new BooleanSetting(this, "Tracers", false);
      this.tracersAlpha = new SliderSetting(this, "Tracers Alpha", 235.0F, 0.0F, 255.0F, 1.0F);
      this.espAlpha = new SliderSetting(this, "ESP Alpha", 120.0F, 0.0F, 255.0F, 1.0F);
      this.found = new ConcurrentHashMap<>();
      this.scanned = ConcurrentHashMap.newKeySet();
      this.moving = new ConcurrentHashMap<>();
      this.movingSeen = new ConcurrentHashMap<>();
      this.targets = Map.of();
   }

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.reset();
   }

   private void reset() {
      this.found.clear();
      this.scanned.clear();
      this.moving.clear();
      this.movingSeen.clear();
      this.targetsHash = 0;
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      BlockPos pos = event.getPos();
      this.scanned.remove(ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4));
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend()) {
         if (event.getPacket() instanceof ChunkDataS2CPacket chunk) {
            this.scanned.remove(ChunkPos.toLong(chunk.getChunkX(), chunk.getChunkZ()));
         } else if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket delta) {
            delta.visitUpdates((pos, state) -> this.scanned.remove(ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4)));
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         this.refreshTargets();
         int radius = Math.max(2, mc.options.getClampedViewDistance());
         if (this.ticks % 40 == 20) {
            ChunkPos here = mc.player.getChunkPos();

            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  this.scanned.remove(ChunkPos.toLong(here.x + dx, here.z + dz));
               }
            }
         }

         if (++this.ticks % 40 == 0) {
            ChunkPos c = mc.player.getChunkPos();
            int limit = radius + 2;
            this.found
               .keySet()
               .removeIf(k -> Math.max(Math.abs(ChunkPos.getPackedX(k) - c.x), Math.abs(ChunkPos.getPackedZ(k) - c.z)) > limit);
            this.scanned
               .removeIf(k -> Math.max(Math.abs(ChunkPos.getPackedX(k) - c.x), Math.abs(ChunkPos.getPackedZ(k) - c.z)) > limit);
         }

         int done = 0;
         long deadline = System.nanoTime() + 3000000L;

         for (ChunkPos cp : ScanOrder.around(radius)) {
            if (done >= 32 || System.nanoTime() > deadline) {
               break;
            }

            long key = cp.toLong();
            if (!this.scanned.contains(key) && mc.world.isChunkLoaded(cp.x, cp.z)) {
               WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
               if (chunk != null) {
                  this.scanned.add(key);
                  done++;
                  List<StorageEsp.FoundBlock> list = this.scan(chunk);
                  if (list.isEmpty()) {
                     this.found.remove(key);
                  } else {
                     this.found.put(key, list);
                  }
               }
            }
         }
      }
   }

   private void refreshTargets() {
      int hash = this.blocks.getIds().hashCode() * 31 + Boolean.hashCode(this.belowY0.getValue());
      if (hash != this.targetsHash || this.lastBelow != this.belowY0.getValue()) {
         this.targetsHash = hash;
         this.lastBelow = this.belowY0.getValue();
         Map<Block, String> ids = new HashMap<>();

         for (String id : this.blocks.getIds()) {
            Identifier identifier = Identifier.tryParse(id);
            if (identifier != null) {
               Registries.BLOCK.getOptionalValue(identifier).ifPresent(block -> ids.put(block, id));
            }
         }

         if (ids.containsValue("minecraft:redstone_torch")) {
            ids.put(Blocks.REDSTONE_WALL_TORCH, "minecraft:redstone_torch");
         }

         if (ids.containsKey(Blocks.PISTON) || ids.containsKey(Blocks.STICKY_PISTON)) {
            String pistonId = ids.containsKey(Blocks.PISTON) ? "minecraft:piston" : "minecraft:sticky_piston";
            ids.put(Blocks.MOVING_PISTON, pistonId);
         }

         this.targets = ids;
         this.includeShulkers = this.blocks.getIds().contains("minecraft:shulker_box");
         this.found.clear();
         this.scanned.clear();
      }
   }

   private boolean isTarget(BlockState state) {
      Block block = state.getBlock();
      return block != Blocks.PISTON && block != Blocks.STICKY_PISTON
         ? this.targets.containsKey(block) || this.includeShulkers && block instanceof ShulkerBoxBlock
         : this.targets.containsKey(block) && state.contains(PistonBlock.EXTENDED) && (Boolean)state.get(PistonBlock.EXTENDED);
   }

   private List<StorageEsp.FoundBlock> scan(WorldChunk chunk) {
      List<StorageEsp.FoundBlock> out = new ArrayList<>();
      if (this.targets.isEmpty() && !this.includeShulkers) {
         return out;
      } else {
         ChunkSection[] sections = chunk.getSectionArray();
         int startX = chunk.getPos().getStartX();
         int startZ = chunk.getPos().getStartZ();
         boolean below = this.belowY0.getValue();

         for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section != null && !section.isEmpty() && section.hasAny(this::isTarget)) {
               int startY = chunk.getBottomY() + (i << 4);
               if (!below || startY < 0) {
                  for (int y = 0; y < 16; y++) {
                     int wy = startY + y;
                     if (below && wy >= 0) {
                        break;
                     }

                     for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                           BlockState state = section.getBlockState(x, y, z);
                           if (this.isTarget(state)) {
                              Block block = state.getBlock();
                              String id = this.targets.get(block);
                              if (id == null) {
                                 id = "minecraft:shulker_box";
                              }

                              BlockPos at = new BlockPos(startX + x, wy, startZ + z);
                              if (block == Blocks.MOVING_PISTON) {
                                 this.moving.put(at, new StorageEsp.FoundBlock(at, id));
                              }

                              out.add(new StorageEsp.FoundBlock(at, id));
                           }
                        }
                     }
                  }
               }
            }
         }

         return out;
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.world != null && mc.player != null && (!this.found.isEmpty() || !this.moving.isEmpty() || !this.movingSeen.isEmpty())) {
         int alpha = Math.max(0, Math.min(255, Math.round(this.espAlpha.getValue())));
         int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
         boolean tracer = this.tracers.getValue();
         double range = (mc.options.getClampedViewDistance() + 1) * 16.0;
         double px = mc.player.getX();
         double pz = mc.player.getZ();
         EspRenderUtil.begin();
         boolean any = false;

         for (List<StorageEsp.FoundBlock> list : this.found.values()) {
            for (StorageEsp.FoundBlock fb : list) {
               BlockPos pos = fb.pos;
               double dx = pos.getX() + 0.5 - px;
               double dz = pos.getZ() + 0.5 - pz;
               if (!(Math.abs(dx) > range) && !(Math.abs(dz) > range)) {
                  int rgb = this.color(fb.id) & 16777215;
                  EspRenderUtil.add(
                     new Box(
                        pos.getX() + 0.1,
                        pos.getY() + 0.05,
                        pos.getZ() + 0.1,
                        pos.getX() + 0.9,
                        pos.getY() + 0.85,
                        pos.getZ() + 0.9
                     ),
                     alpha << 24 | rgb,
                     tAlpha,
                     tracer
                  );
                  any = true;
               }
            }
         }

         long now = System.currentTimeMillis();

         for (Entry<BlockPos, StorageEsp.FoundBlock> e : this.moving.entrySet()) {
            this.movingSeen.putIfAbsent(e.getKey(), now);
         }

         this.moving.clear();
         this.movingSeen.entrySet().removeIf(ex -> now - ex.getValue() > 1500L);
         if (this.blocks.getIds().contains("minecraft:piston") || this.blocks.getIds().contains("minecraft:sticky_piston")) {
            String pid = this.blocks.getIds().contains("minecraft:piston") ? "minecraft:piston" : "minecraft:sticky_piston";

            for (Entry<BlockPos, Long> e : this.movingSeen.entrySet()) {
               BlockPos pos = e.getKey();
               float left = 1.0F - (float)(now - e.getValue()) / 1500.0F;
               int rgb = this.color(pid) & 16777215;
               int a = Math.round(alpha * Math.max(0.0F, left));
               EspRenderUtil.add(
                  new Box(
                     pos.getX() + 0.1,
                     pos.getY() + 0.05,
                     pos.getZ() + 0.1,
                     pos.getX() + 0.9,
                     pos.getY() + 0.85,
                     pos.getZ() + 0.9
                  ),
                  a << 24 | rgb,
                  Math.round(tAlpha * Math.max(0.0F, left)),
                  tracer
               );
               any = true;
            }
         }

         if (any) {
            EspRenderUtil.draw(event.getMatrixStack());
         }
      }
   }

   private int color(String id) {
      return this.blocks.getColor(id);
   }

   @Environment(EnvType.CLIENT)
   private record FoundBlock(BlockPos pos, String id) {
   }
}
