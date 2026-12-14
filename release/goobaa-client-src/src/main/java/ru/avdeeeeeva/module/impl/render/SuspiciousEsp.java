package ru.avdeeeeeva.module.impl.render;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap.KeySetView;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.block.BeehiveBlock;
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
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.BlockScanUtil;
import ru.avdeeeeeva.utils.render.ChunkAreaRenderer;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Suspicious ESP",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Highlights suspicious grown blocks."
)
@Environment(EnvType.CLIENT)
public final class SuspiciousEsp extends Module {
   private static final int KELP_MIN_COLUMNS = 10;
   private static final int KELP_MIN_HEIGHT = 8;
   private static final int KELP_TOP_Y = 62;
   private static final double KELP_TOP_RATIO = 0.6;
   private static final int VINE_MIN_HEIGHT = 30;
   private static final int BAMBOO_MIN_HEIGHT = 15;
   private static final int PRUNE_TICKS = 20;
   private static final int COLOR_BEEHIVE = 16766720;
   private static final int COLOR_BAMBOO = 8308816;
   private static final int COLOR_KELP = 3066993;
   private static final int COLOR_VINE = 25600;
   public final BooleanSetting beehives = new BooleanSetting(this, "Beehives", true);
   public final BooleanSetting bamboo = new BooleanSetting(this, "Bamboo", true);
   public final BooleanSetting kelp = new BooleanSetting(this, "Kelp", true);
   public final BooleanSetting vines = new BooleanSetting(this, "Vines", true);
   public final BooleanSetting notify = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 70.0F, 0.0F, 255.0F, 1.0F);
   public final SliderSetting alpha = new SliderSetting(this, "Alpha", 80.0F, 0.0F, 255.0F, 1.0F);
   private final ConcurrentHashMap<BlockPos, Integer> blockCache = new ConcurrentHashMap<>();
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private final ConcurrentHashMap<ChunkPos, SuspiciousEsp.KelpResult> kelpCache = new ConcurrentHashMap<>();
   private final KeySetView<ChunkPos, Boolean> vineCache = ConcurrentHashMap.newKeySet();
   private final KeySetView<ChunkPos, Boolean> bambooCache = ConcurrentHashMap.newKeySet();
   private final Set<ChunkPos> scannedChunks = ConcurrentHashMap.newKeySet();
   private final Set<String> notified = ConcurrentHashMap.newKeySet();
   private final ConcurrentHashMap<String, Long> pendingNotifications = new ConcurrentHashMap<>();
   private ExecutorService blockScanner;
   private int pruneTimer = 0;

   private void clearAll() {
      this.blockCache.clear();
      this.kelpCache.clear();
      this.vineCache.clear();
      this.bambooCache.clear();
      this.scannedChunks.clear();
      this.notified.clear();
      this.pendingNotifications.clear();
      this.pruneTimer = 0;
   }

   private void ensureScanner() {
      if (this.blockScanner == null || this.blockScanner.isShutdown()) {
         this.blockScanner = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Goobaa-SuspiciousESP-BlockScanner");
            t.setDaemon(true);
            t.setPriority(1);
            return t;
         });
      }
   }

   @Override
   protected void onEnable() {
      this.clearAll();
      this.ensureScanner();
   }

   @Override
   protected void onDisable() {
      if (this.blockScanner != null) {
         this.blockScanner.shutdownNow();

         try {
            this.blockScanner.awaitTermination(500L, TimeUnit.MILLISECONDS);
         } catch (InterruptedException var2) {
         }

         this.blockScanner = null;
      }

      this.clearAll();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.clearAll();
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      BlockPos pos = event.getPos();
      BlockState state = event.getState();
      Integer type = this.typeForBlock(state);
      if (type != null) {
         if (this.blockCache.put(pos.toImmutable(), type) == null) {
            this.queueNotification("beehive:" + pos.asLong(), "Full beehive");
         }
      } else {
         this.blockCache.remove(pos);
      }

      ChunkPos cp = new ChunkPos(pos);
      if (this.kelp.getValue() && (state.isOf(Blocks.KELP) || state.isOf(Blocks.KELP_PLANT))) {
         this.submit(cp, this::scanKelpChunk);
      }

      if (this.vines.getValue() && state.isOf(Blocks.VINE)) {
         this.submit(cp, this::scanVineChunk);
      }

      if (this.bamboo.getValue() && (state.isOf(Blocks.BAMBOO) || state.isOf(Blocks.BAMBOO_SAPLING))) {
         this.submit(cp, this::scanBambooChunk);
      }
   }

   private void submit(ChunkPos cp, Consumer<WorldChunk> task) {
      if (mc.world != null && mc.world.isChunkLoaded(cp.x, cp.z)) {
         WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
         if (chunk != null && this.blockScanner != null && !this.blockScanner.isShutdown()) {
            this.blockScanner.submit(() -> {
               try {
                  task.accept(chunk);
               } catch (Throwable var3x) {
               }
            });
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         this.ensureScanner();
         int vd = (Integer)mc.options.getViewDistance().getValue();
         ChunkPos player = mc.player.getChunkPos();
         if (++this.pruneTimer >= 20) {
            this.pruneTimer = 0;
            this.blockCache.keySet().removeIf(p -> outOfRange(p, player, vd));
            this.kelpCache.keySet().removeIf(cpx -> Math.abs(cpx.x - player.x) > vd || Math.abs(cpx.z - player.z) > vd);
            this.vineCache.removeIf(cpx -> Math.abs(cpx.x - player.x) > vd || Math.abs(cpx.z - player.z) > vd);
            this.bambooCache.removeIf(cpx -> Math.abs(cpx.x - player.x) > vd || Math.abs(cpx.z - player.z) > vd);
            this.scannedChunks.removeIf(cpx -> Math.abs(cpx.x - player.x) > vd + 2 || Math.abs(cpx.z - player.z) > vd + 2);
         }

         int submitted = 0;

         for (int d = 0; d <= vd && submitted < 4; d++) {
            for (int dx = -d; dx <= d && submitted < 4; dx++) {
               for (int dz = -d; dz <= d && submitted < 4; dz++) {
                  if (Math.max(Math.abs(dx), Math.abs(dz)) == d) {
                     ChunkPos cp = new ChunkPos(player.x + dx, player.z + dz);
                     if (!this.scannedChunks.contains(cp) && mc.world.isChunkLoaded(cp.x, cp.z)) {
                        WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
                        if (chunk != null) {
                           this.scannedChunks.add(cp);
                           this.submitBlockScan(chunk);
                           submitted++;
                        }
                     }
                  }
               }
            }
         }

         this.flushNotifications();
      }
   }

   private void submitBlockScan(WorldChunk chunk) {
      if (this.blockScanner != null && !this.blockScanner.isShutdown()) {
         this.blockScanner.submit(() -> {
            try {
               this.scanBlockChunk(chunk);
            } catch (Throwable var3) {
            }
         });
      }
   }

   private void scanBlockChunk(WorldChunk chunk) {
      if (chunk != null && !chunk.isEmpty()) {
         int startX = chunk.getPos().getStartX();
         int startZ = chunk.getPos().getStartZ();
         int bottomY = chunk.getBottomY();
         int topY = bottomY + chunk.getHeight();
         Mutable mut = new Mutable();
         boolean anyTyped = BlockScanUtil.chunkHasAny(chunk, s -> this.typeForBlock(s) != null);

         for (int x = startX; anyTyped && x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
               for (int y = bottomY; y < topY; y++) {
                  mut.set(x, y, z);
                  BlockState state = chunk.getBlockState(mut);
                  Integer type = this.typeForBlock(state);
                  if (type != null) {
                     BlockPos immutable = mut.toImmutable();
                     if (this.blockCache.put(immutable, type) == null) {
                        this.queueNotification("beehive:" + immutable.asLong(), "Full beehive");
                     }
                  }
               }
            }
         }

         this.scanKelpChunk(chunk);
         this.scanVineChunk(chunk);
         this.scanBambooChunk(chunk);
      }
   }

   private void scanKelpChunk(WorldChunk chunk) {
      if (this.kelp.getValue() && chunk != null && !chunk.isEmpty()) {
         ChunkPos cp = chunk.getPos();
         if (!BlockScanUtil.chunkHasAny(chunk, s -> s.isOf(Blocks.KELP) || s.isOf(Blocks.KELP_PLANT))) {
            this.kelpCache.remove(cp);
            return;
         }

         int startX = cp.getStartX();
         int startZ = cp.getStartZ();
         int bottomY = chunk.getBottomY();
         int topY = bottomY + chunk.getHeight();
         int kelpColumns = 0;
         int kelpTopsAt62 = 0;
         Mutable mut = new Mutable();

         for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
               int bottom = -1;
               int top = -1;

               for (int y = bottomY; y < topY; y++) {
                  mut.set(x, y, z);
                  BlockState state = chunk.getBlockState(mut);
                  if (state.isOf(Blocks.KELP) || state.isOf(Blocks.KELP_PLANT)) {
                     if (bottom < 0) {
                        bottom = y;
                     }

                     top = y;
                  }
               }

               if (bottom >= 0 && top - bottom + 1 >= 8) {
                  kelpColumns++;
                  if (top == 62) {
                     kelpTopsAt62++;
                  }
               }
            }
         }

         if (kelpColumns >= 10 && (double)kelpTopsAt62 / kelpColumns >= 0.6) {
            if (this.kelpCache.put(cp, new SuspiciousEsp.KelpResult(kelpColumns, kelpTopsAt62)) == null) {
               this.queueNotification("kelp:" + cp.toLong(), "Grown kelp farm");
            }
         } else {
            this.kelpCache.remove(cp);
         }
      }
   }

   private void scanVineChunk(WorldChunk chunk) {
      if (this.vines.getValue() && chunk != null && !chunk.isEmpty()) {
         ChunkPos cp = chunk.getPos();
         if (!BlockScanUtil.chunkHasAny(chunk, s -> s.isOf(Blocks.VINE))) {
            this.vineCache.remove(cp);
            return;
         }

         int startX = cp.getStartX();
         int startZ = cp.getStartZ();
         int bottomY = chunk.getBottomY();
         int topY = bottomY + chunk.getHeight();
         Mutable mut = new Mutable();
         boolean tallVine = false;

         label49:
         for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
               int run = 0;

               for (int y = bottomY; y < topY; y++) {
                  mut.set(x, y, z);
                  if (chunk.getBlockState(mut).isOf(Blocks.VINE)) {
                     if (++run >= 30) {
                        tallVine = true;
                        break label49;
                     }
                  } else {
                     run = 0;
                  }
               }
            }
         }

         if (tallVine) {
            if (this.vineCache.add(cp)) {
               this.queueNotification("vine:" + cp.toLong(), "Grown vines");
            }
         } else {
            this.vineCache.remove(cp);
         }
      }
   }

   private void scanBambooChunk(WorldChunk chunk) {
      if (this.bamboo.getValue() && chunk != null && !chunk.isEmpty()) {
         ChunkPos cp = chunk.getPos();
         if (!BlockScanUtil.chunkHasAny(chunk, s -> s.isOf(Blocks.BAMBOO) || s.isOf(Blocks.BAMBOO_SAPLING))) {
            this.bambooCache.remove(cp);
            return;
         }

         int startX = cp.getStartX();
         int startZ = cp.getStartZ();
         int bottomY = chunk.getBottomY();
         int topY = bottomY + chunk.getHeight();
         Mutable mut = new Mutable();
         boolean tallBamboo = false;

         label54:
         for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
               int run = 0;

               for (int y = bottomY; y < topY; y++) {
                  mut.set(x, y, z);
                  BlockState state = chunk.getBlockState(mut);
                  if (!state.isOf(Blocks.BAMBOO) && !state.isOf(Blocks.BAMBOO_SAPLING)) {
                     run = 0;
                  } else if (++run >= 15) {
                     tallBamboo = true;
                     break label54;
                  }
               }
            }
         }

         if (tallBamboo) {
            if (this.bambooCache.add(cp)) {
               this.queueNotification("bamboo:" + cp.toLong(), "Grown bamboo");
            }
         } else {
            this.bambooCache.remove(cp);
         }
      }
   }

   private void queueNotification(String key, String label) {
      if (this.notified.add(key)) {
         this.pendingNotifications.merge(label, 1L, Long::sum);
      }
   }

   private void flushNotifications() {
      if (!this.pendingNotifications.isEmpty()) {
         boolean playSound = false;

         for (String label : this.pendingNotifications.keySet().toArray(new String[0])) {
            Long count = this.pendingNotifications.remove(label);
            if (count != null) {
               if (this.notify.getValue()) {
                  NotificationManager.send(
                     "Suspicious ESP: " + label + (count > 1L ? " x" + count : ""), NotificationManager.Type.WARNING, new ItemStack(iconFor(label))
                  );
               }

               playSound = true;
            }
         }

         if (playSound && this.sound.getValue() && mc.player != null) {
            mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0F, 1.4F);
         }
      }
   }

   private static Block iconFor(String label) {
      if (label.contains("kelp")) {
         return Blocks.KELP;
      } else if (label.contains("vine")) {
         return Blocks.VINE;
      } else {
         return label.contains("bamboo") ? Blocks.BAMBOO : Blocks.BEEHIVE;
      }
   }

   private Integer typeForBlock(BlockState state) {
      if (state == null) {
         return null;
      } else {
         return this.beehives.getValue()
               && (state.isOf(Blocks.BEEHIVE) || state.isOf(Blocks.BEE_NEST))
               && state.get(BeehiveBlock.HONEY_LEVEL) >= 5
            ? 0
            : null;
      }
   }

   private static int rgbFor(int type) {
      return switch (type) {
         case 0 -> 16766720;
         default -> 16777215;
         case 2 -> 8308816;
         case 3 -> 3066993;
         case 4 -> 25600;
      };
   }

   private static boolean outOfRange(BlockPos pos, ChunkPos player, int dist) {
      return Math.abs((pos.getX() >> 4) - player.x) > dist || Math.abs((pos.getZ() >> 4) - player.z) > dist;
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null
         && mc.world != null
         && (!this.blockCache.isEmpty() || !this.kelpCache.isEmpty() || !this.vineCache.isEmpty() || !this.bambooCache.isEmpty())) {
         int viewDist = (Integer)mc.options.getViewDistance().getValue();
         ChunkPos playerChunk = mc.player.getChunkPos();
         int alphaValue = Math.round(this.alpha.getValue());
         EspRenderUtil.begin();
         this.areaRenderer.begin();
         this.blockCache
            .forEach(
               (pos, type) -> {
                  if (!outOfRange(pos, playerChunk, viewDist)) {
                     int rgb = rgbFor(type);
                     int fillColor = alphaValue << 24 | rgb;
                     Box boxx = new Box(
                        pos.getX() + 0.05,
                        pos.getY() + 0.05,
                        pos.getZ() + 0.05,
                        pos.getX() + 0.95,
                        pos.getY() + 0.95,
                        pos.getZ() + 0.95
                     );
                     EspRenderUtil.add(boxx, fillColor, this.tracers.getValue());
                  }
               }
            );
         if (this.kelp.getValue() && !this.kelpCache.isEmpty()) {
            int kelpFill = alphaValue << 24 | 3066993;
            this.kelpCache.forEach((cpxx, result) -> {
               if (Math.abs(cpxx.x - playerChunk.x) <= viewDist && Math.abs(cpxx.z - playerChunk.z) <= viewDist) {
                  Box boxx = new Box(cpxx.getStartX(), 63.0, cpxx.getStartZ(), cpxx.getStartX() + 16.0, 63.05, cpxx.getStartZ() + 16.0);
                  this.areaRenderer.add(new SuspiciousEsp.AreaKey("kelp", cpxx), boxx, kelpFill);
               }
            });
         }

         if (this.vines.getValue() && !this.vineCache.isEmpty()) {
            int vineFill = alphaValue << 24 | 25600;

            for (ChunkPos cp : this.vineCache) {
               if (Math.abs(cp.x - playerChunk.x) <= viewDist && Math.abs(cp.z - playerChunk.z) <= viewDist) {
                  Box box = new Box(cp.getStartX(), 63.0, cp.getStartZ(), cp.getStartX() + 16.0, 63.05, cp.getStartZ() + 16.0);
                  this.areaRenderer.add(new SuspiciousEsp.AreaKey("vine", cp), box, vineFill);
               }
            }
         }

         if (this.bamboo.getValue() && !this.bambooCache.isEmpty()) {
            int bambooFill = alphaValue << 24 | 8308816;

            for (ChunkPos cpx : this.bambooCache) {
               if (Math.abs(cpx.x - playerChunk.x) <= viewDist && Math.abs(cpx.z - playerChunk.z) <= viewDist) {
                  Box box = new Box(cpx.getStartX(), 63.0, cpx.getStartZ(), cpx.getStartX() + 16.0, 63.05, cpx.getStartZ() + 16.0);
                  this.areaRenderer.add(new SuspiciousEsp.AreaKey("bamboo", cpx), box, bambooFill);
               }
            }
         }

         this.areaRenderer.draw(event.getMatrixStack());
         EspRenderUtil.draw(event.getMatrixStack());
      }
   }

   @Environment(EnvType.CLIENT)
   private record AreaKey(String type, ChunkPos pos) {
   }

   @Environment(EnvType.CLIENT)
   private record KelpResult(int columns, int topsAt62) {
   }
}
