package ru.avdeeeeeva.module.impl.render;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.BlockView;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.util.math.BlockPos.Mutable;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Holes ESP",
   category = Category.OTHER,
   subcategory = Subcategory.TRACKERS,
   desc = "Highlights 1x1 (purple) and 3x1 (dark purple) holes."
)
@Environment(EnvType.CLIENT)
public final class HolesEsp extends Module {
   private static final int PRUNE_TICKS = 20;
   private static final int MIN_HOLE_DEPTH = 4;
   private static final int COLOR_1x1_RGB = 10494192;
   private static final int COLOR_3x1_RGB = 4718722;
   public final SliderSetting opacity = new SliderSetting(this, "Opacity", 60.0F, 0.0F, 255.0F, 1.0F);
   public final ColorSetting color1x1 = new ColorSetting(this, "1x1 Color", -6283024);
   public final ColorSetting color3x1 = new ColorSetting(this, "3x1 Color", -12058494);
   private final ConcurrentHashMap<BlockPos, Integer> holeCache = new ConcurrentHashMap<>();
   private ExecutorService scanner;
   private int pruneTimer = 0;

   @Override
   protected void onEnable() {
      this.holeCache.clear();
      this.pruneTimer = 0;
      this.scanner = Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(r, "Goobaa-HolesESP-Scanner");
         t.setDaemon(true);
         return t;
      });
      if (mc.world != null && mc.player != null) {
         int radius = (Integer)mc.options.getViewDistance().getValue();
         ChunkPos center = mc.player.getChunkPos();

         for (int cx = center.x - radius; cx <= center.x + radius; cx++) {
            for (int cz = center.z - radius; cz <= center.z + radius; cz++) {
               if (mc.world.isChunkLoaded(cx, cz)) {
                  WorldChunk chunk = mc.world.getChunk(cx, cz);
                  if (chunk != null) {
                     this.submitScan(chunk);
                  }
               }
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      if (this.scanner != null) {
         this.scanner.shutdownNow();

         try {
            this.scanner.awaitTermination(1L, TimeUnit.SECONDS);
         } catch (InterruptedException var2) {
         }

         this.scanner = null;
      }

      this.holeCache.clear();
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (mc.world != null) {
         BlockPos pos = event.getPos();

         for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
               for (int dy = -1; dy <= 4; dy++) {
                  BlockPos p = pos.add(dx, dy, dz).toImmutable();
                  this.holeCache.remove(p);
                  this.checkAndAddMainThread(p);
               }
            }
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && ++this.pruneTimer >= 20) {
         this.pruneTimer = 0;
         int viewDist = (Integer)mc.options.getViewDistance().getValue();
         ChunkPos player = mc.player.getChunkPos();
         this.holeCache.keySet().removeIf(p -> outOfRange(p, player, viewDist));
      }
   }

   private static boolean outOfRange(BlockPos pos, ChunkPos player, int dist) {
      return Math.abs((pos.getX() >> 4) - player.x) > dist || Math.abs((pos.getZ() >> 4) - player.z) > dist;
   }

   private void submitScan(WorldChunk chunk) {
      if (this.scanner != null && !this.scanner.isShutdown()) {
         this.scanner.submit(() -> this.scanChunk(chunk));
      }
   }

   private void scanChunk(WorldChunk chunk) {
      if (chunk != null && !chunk.isEmpty()) {
         int startX = chunk.getPos().getStartX();
         int startZ = chunk.getPos().getStartZ();
         int bottomY = chunk.getBottomY();
         int topY = bottomY + chunk.getHeight();
         Mutable pos = new Mutable();

         for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
               for (int y = bottomY; y < topY; y++) {
                  pos.set(x, y, z);
                  if (this.isPassable(chunk, pos)) {
                     if (this.isValidHoleSection(chunk, pos)) {
                        Mutable cur = new Mutable(x, y, z);

                        while (this.isValidHoleSection(chunk, cur)) {
                           cur.move(Direction.UP);
                        }

                        if (cur.getY() - y >= 4) {
                           this.holeCache.putIfAbsent(new BlockPos(x, y, z), 0);
                        }
                     }

                     if (this.isValid3x1X(chunk, pos)) {
                        Mutable cur = new Mutable(x, y, z);

                        while (this.isValid3x1X(chunk, cur)) {
                           cur.move(Direction.UP);
                        }

                        if (cur.getY() - y >= 4) {
                           this.holeCache.putIfAbsent(new BlockPos(x, y, z), 1);
                        }
                     }

                     if (this.isValid3x1Z(chunk, pos)) {
                        Mutable cur = new Mutable(x, y, z);

                        while (this.isValid3x1Z(chunk, cur)) {
                           cur.move(Direction.UP);
                        }

                        if (cur.getY() - y >= 4) {
                           this.holeCache.putIfAbsent(new BlockPos(x, y, z), 2);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isValidHoleSection(WorldChunk chunk, BlockPos pos) {
      return this.isPassable(chunk, pos)
         && !this.isPassable(chunk, pos.north())
         && !this.isPassable(chunk, pos.south())
         && !this.isPassable(chunk, pos.east())
         && !this.isPassable(chunk, pos.west());
   }

   private boolean isValid3x1X(WorldChunk chunk, BlockPos pos) {
      return this.isPassable(chunk, pos)
         && this.isPassable(chunk, pos.east(1))
         && this.isPassable(chunk, pos.east(2))
         && !this.isPassable(chunk, pos.north())
         && !this.isPassable(chunk, pos.south())
         && !this.isPassable(chunk, pos.east(3))
         && !this.isPassable(chunk, pos.west())
         && !this.isPassable(chunk, pos.east(1).north())
         && !this.isPassable(chunk, pos.east(1).south())
         && !this.isPassable(chunk, pos.east(2).north())
         && !this.isPassable(chunk, pos.east(2).south());
   }

   private boolean isValid3x1Z(WorldChunk chunk, BlockPos pos) {
      return this.isPassable(chunk, pos)
         && this.isPassable(chunk, pos.south(1))
         && this.isPassable(chunk, pos.south(2))
         && !this.isPassable(chunk, pos.east())
         && !this.isPassable(chunk, pos.west())
         && !this.isPassable(chunk, pos.south(3))
         && !this.isPassable(chunk, pos.north())
         && !this.isPassable(chunk, pos.south(1).east())
         && !this.isPassable(chunk, pos.south(1).west())
         && !this.isPassable(chunk, pos.south(2).east())
         && !this.isPassable(chunk, pos.south(2).west());
   }

   private boolean isPassable(WorldChunk chunk, BlockPos pos) {
      BlockState state = this.worldGetState(chunk, pos);
      VoxelShape shape = state.getCollisionShape((BlockView)(mc.world != null ? mc.world : chunk.getWorld()), pos);
      return shape.isEmpty() || !VoxelShapes.fullCube().equals(shape);
   }

   private BlockState worldGetState(WorldChunk chunk, BlockPos pos) {
      int cx = pos.getX() >> 4;
      int cz = pos.getZ() >> 4;
      if (cx == chunk.getPos().x && cz == chunk.getPos().z) {
         return chunk.getBlockState(pos);
      } else {
         return mc.world != null ? mc.world.getBlockState(pos) : Blocks.AIR.getDefaultState();
      }
   }

   private void checkAndAddMainThread(BlockPos pos) {
      if (mc.world != null && this.isPassableWorld(pos) && this.isValidHoleSectionWorld(pos)) {
         Mutable cur = new Mutable(pos.getX(), pos.getY(), pos.getZ());

         while (this.isValidHoleSectionWorld(cur)) {
            cur.move(Direction.UP);
         }

         if (cur.getY() - pos.getY() >= 4) {
            this.holeCache.putIfAbsent(pos, 0);
         }
      }
   }

   private boolean isPassableWorld(BlockPos pos) {
      if (mc.world == null) {
         return false;
      } else {
         BlockState state = mc.world.getBlockState(pos);
         VoxelShape shape = state.getCollisionShape(mc.world, pos);
         return shape.isEmpty() || !VoxelShapes.fullCube().equals(shape);
      }
   }

   private boolean isValidHoleSectionWorld(BlockPos pos) {
      return this.isPassableWorld(pos)
         && !this.isPassableWorld(pos.north())
         && !this.isPassableWorld(pos.south())
         && !this.isPassableWorld(pos.east())
         && !this.isPassableWorld(pos.west());
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null && !this.holeCache.isEmpty()) {
         int alpha = Math.max(0, Math.min(255, Math.round(this.opacity.getValue())));
         if (alpha != 0) {
            int viewDist = (Integer)mc.options.getViewDistance().getValue();
            ChunkPos playerChunk = mc.player.getChunkPos();
            int c1 = alpha << 24 | this.color1x1.getValue() & 16777215;
            int c3 = alpha << 24 | this.color3x1.getValue() & 16777215;
            EspRenderUtil.begin();
            this.holeCache.forEach((pos, type) -> {
               if (!outOfRange(pos, playerChunk, viewDist)) {
                  double bx = pos.getX();
                  double by = pos.getY();
                  double bz = pos.getZ();

                  Box box = switch (type) {
                     case 0 -> new Box(bx, by, bz, bx + 1.0, by + 4.0, bz + 1.0);
                     case 1 -> new Box(bx, by, bz, bx + 3.0, by + 4.0, bz + 1.0);
                     case 2 -> new Box(bx, by, bz, bx + 1.0, by + 4.0, bz + 3.0);
                     default -> new Box(bx, by, bz, bx + 1.0, by + 4.0, bz + 1.0);
                  };
                  int color = type == 0 ? c1 : c3;
                  EspRenderUtil.add(box, color, false);
               }
            });
            EspRenderUtil.draw(event.getMatrixStack());
         }
      }
   }
}
