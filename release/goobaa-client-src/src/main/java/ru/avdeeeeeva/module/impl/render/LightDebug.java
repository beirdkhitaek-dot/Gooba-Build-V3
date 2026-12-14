package ru.avdeeeeeva.module.impl.render;

import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.LightType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Light Debug",
   category = Category.DONUT,
   subcategory = Subcategory.OTHER,
   desc = "Visualizes block light levels underground."
)
@Environment(EnvType.CLIENT)
public final class LightDebug extends Module {
   private static final int FIXED_MIN_Y = -64;
   private static final int RESCAN_INTERVAL = 16;
   public final SliderSetting maxY = new SliderSetting(this, "Max Y", -50.0F, -64.0F, 16.0F, 1.0F);
   public final SliderSetting chunkRadius = new SliderSetting(this, "Chunk Radius", 8.0F, 1.0F, 12.0F, 1.0F);
   public final SliderSetting alpha = new SliderSetting(this, "Alpha", 160.0F, 0.0F, 255.0F, 1.0F);
   private final ConcurrentHashMap<Long, Integer> litBlocks = new ConcurrentHashMap<>();
   private ExecutorService executor;
   private final AtomicBoolean scanning = new AtomicBoolean(false);
   private ChunkPos lastPlayerChunk = null;
   private int tickCounter = 0;

   @Override
   protected void onEnable() {
      this.executor = Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(r, "Goobaa-LightDebug-Scanner");
         t.setDaemon(true);
         return t;
      });
      this.litBlocks.clear();
      this.lastPlayerChunk = null;
      this.tickCounter = 0;
      this.triggerScan();
   }

   @Override
   protected void onDisable() {
      if (this.executor != null) {
         this.executor.shutdownNow();

         try {
            this.executor.awaitTermination(1L, TimeUnit.SECONDS);
         } catch (InterruptedException var2) {
         }

         this.executor = null;
      }

      this.litBlocks.clear();
      this.lastPlayerChunk = null;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         this.tickCounter++;
         ChunkPos current = mc.player.getChunkPos();
         boolean moved = !current.equals(this.lastPlayerChunk);
         if (moved || this.tickCounter % 16 == 0) {
            this.lastPlayerChunk = current;
            this.triggerScan();
         }
      }
   }

   private void triggerScan() {
      if (this.executor != null && !this.executor.isShutdown() && mc.world != null && mc.player != null && this.scanning.compareAndSet(false, true)) {
         this.executor.submit(() -> {
            try {
               this.doScan();
            } catch (Exception var5) {
            } finally {
               this.scanning.set(false);
            }
         });
      }
   }

   private void doScan() {
      if (mc.world != null && mc.player != null) {
         ChunkPos center = mc.player.getChunkPos();
         int radius = MathHelper.clamp(this.chunkRadius.getValue().intValue(), 1, 12);
         int scanMaxY = MathHelper.clamp(this.maxY.getValue().intValue(), -64, 16);
         ConcurrentHashMap<Long, Integer> newBlocks = new ConcurrentHashMap<>();
         Mutable pos = new Mutable();

         for (int cx = center.x - radius; cx <= center.x + radius; cx++) {
            for (int cz = center.z - radius; cz <= center.z + radius; cz++) {
               if (mc.world != null && mc.world.isChunkLoaded(cx, cz)) {
                  WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz, false);
                  if (chunk != null) {
                     int startX = cx << 4;
                     int startZ = cz << 4;

                     for (int x = startX; x < startX + 16; x++) {
                        for (int z = startZ; z < startZ + 16; z++) {
                           for (int y = -64; y <= scanMaxY; y++) {
                              pos.set(x, y, z);
                              int blockLight = mc.world.getLightLevel(LightType.BLOCK, pos);
                              if (blockLight > 0) {
                                 int skyLight = mc.world.getLightLevel(LightType.SKY, pos);
                                 if (blockLight > skyLight) {
                                    newBlocks.put(BlockPos.asLong(x, y, z), blockLight);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         this.litBlocks.clear();
         this.litBlocks.putAll(newBlocks);
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.world != null && mc.player != null && !this.litBlocks.isEmpty()) {
         int a = MathHelper.clamp(this.alpha.getValue().intValue(), 0, 255);
         if (a > 0) {
            EspRenderUtil.begin();

            for (Entry<Long, Integer> entry : this.litBlocks.entrySet()) {
               long key = entry.getKey();
               int lightLevel = entry.getValue();
               int x = BlockPos.unpackLongX(key);
               int y = BlockPos.unpackLongY(key);
               int z = BlockPos.unpackLongZ(key);
               int color = lightLevelColor(lightLevel, a);
               EspRenderUtil.add(new Box(x, y, z, x + 1.0, y + 1.0, z + 1.0), color, false);
            }

            EspRenderUtil.draw(event.getMatrixStack());
         }
      }
   }

   private static int lightLevelColor(int level, int a) {
      float t = MathHelper.clamp(level / 15.0F, 0.0F, 1.0F);
      int r = Math.round(MathHelper.lerp(t, 50.0F, 200.0F));
      int g = Math.round(MathHelper.lerp(t, 0.0F, 130.0F));
      int b = Math.round(MathHelper.lerp(t, 70.0F, 255.0F));
      return a << 24 | r << 16 | g << 8 | b;
   }
}
