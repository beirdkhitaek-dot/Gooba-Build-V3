package ru.avdeeeeeva.module.impl.render;

import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos.Mutable;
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
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.BlockScanUtil;
import ru.avdeeeeeva.utils.render.ElectricBeamRenderer;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Spawner Notifier",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Notifies you when a mob spawner is found."
)
@Environment(EnvType.CLIENT)
public final class SpawnerNotifier extends Module {
   private static final long TOAST_BATCH_DELAY_MS = 250L;
   private static final double SPAWNER_BEAM_WIDTH = 0.25;
   private static final double SPAWNER_BEAM_TOP_Y = 320.0;
   private static final int DEFAULT_SPAWNER_BEAM_COLOR = 1350574335;
   private static final double AUTO_REMOVE_DISTANCE = 1024.0;
   public final BooleanSetting toast = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting chatFeedback = new BooleanSetting(this, "Chat Feedback", false);
   public final BooleanSetting useSound = new BooleanSetting(this, "Sound", true);
   public final SliderSetting soundPitch = new SliderSetting(this, "Pitch", 0.5F, 0.0F, 2.0F, 0.1F);
   public final BooleanSetting esp = new BooleanSetting(this, "ESP", true);
   public final ColorSetting spawnerColor = new ColorSetting(this, "Spawner ESP Color", -58854).setVisible(() -> this.esp.getValue());
   public final SliderSetting espAlpha = new SliderSetting(this, "ESP Alpha", 128.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 235.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting spawnerBeams = new BooleanSetting(this, "Spawner Beams", true);
   public final ModeSetting beamStyle = new ModeSetting(this, "Beam Style", "Electric", "Classic").setVisible(() -> this.spawnerBeams.getValue());
   public final ColorSetting beamColor = new ColorSetting(this, "Beams Color", -58854).setVisible(() -> this.spawnerBeams.getValue());
   public final SliderSetting beamSpeed = new SliderSetting(this, "Beam Speed", 1.0F, 0.2F, 3.0F, 0.1F)
      .setVisible(() -> this.spawnerBeams.getValue() && this.beamStyle.is("Electric"));
   public final BooleanSetting beamFromSky = new BooleanSetting(this, "Beam From Sky", true)
      .setVisible(() -> this.spawnerBeams.getValue() && this.beamStyle.is("Electric"));
   public final SliderSetting beamHeight = new SliderSetting(this, "Beam Height", 80.0F, 10.0F, 300.0F, 5.0F)
      .setVisible(() -> this.spawnerBeams.getValue() && this.beamStyle.is("Electric") && !this.beamFromSky.getValue());
   private final ElectricBeamRenderer electricBeam = new ElectricBeamRenderer();
   private final Map<BlockPos, String> detectedSpawners = new ConcurrentHashMap<>();
   private final Set<ChunkPos> scannedChunks = ConcurrentHashMap.newKeySet();
   private int recheckTicks;
   private final Object toastLock = new Object();
   private ExecutorService scanner;
   private String pendingToastName;
   private int pendingToastCount;
   private long toastDeadlineMs;
   private boolean pendingSound;
   private long soundDeadlineMs;

   public Map<BlockPos, String> getDetectedSpawners() {
      return this.detectedSpawners;
   }

   @Override
   protected void onEnable() {
      this.detectedSpawners.clear();
      this.scannedChunks.clear();
      this.resetPendingToast();
      this.ensureScanner();
   }

   private void ensureScanner() {
      if (this.scanner == null || this.scanner.isShutdown()) {
         int threads = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 2));
         this.scanner = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "SpawnerNotifier-Scanner");
            t.setDaemon(true);
            return t;
         });
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.detectedSpawners.clear();
      this.scannedChunks.clear();
      this.resetPendingToast();
   }

   @Override
   protected void onDisable() {
      this.resetPendingToast();
      this.detectedSpawners.clear();
      this.scannedChunks.clear();
      if (this.scanner != null) {
         this.scanner.shutdownNow();

         try {
            this.scanner.awaitTermination(1L, TimeUnit.SECONDS);
         } catch (InterruptedException var2) {
         }

         this.scanner = null;
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      BlockPos pos = event.getPos();
      BlockPos immutable = pos.toImmutable();
      if (event.getState().isOf(Blocks.SPAWNER)) {
         String mobType = this.extractMobTypeFromWorld(pos);
         this.processSpawner(immutable, mobType);
      } else {
         this.detectedSpawners.remove(immutable);
      }
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend()) {
         if (event.getPacket() instanceof ChunkDataS2CPacket chunk) {
            ChunkPos cp = new ChunkPos(chunk.getChunkX(), chunk.getChunkZ());
            this.scannedChunks.remove(cp);
            mc.execute(() -> mc.execute(() -> this.scanNow(cp)));
         } else if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket delta) {
            delta.visitUpdates((pos, state) -> {
               if (state.isOf(Blocks.SPAWNER)) {
                  this.scannedChunks.remove(new ChunkPos(pos));
               }
            });
         }
      }
   }

   private void scanNow(ChunkPos cp) {
      if (this.isEnabled() && mc.world != null && mc.world.isChunkLoaded(cp.x, cp.z) && !this.scannedChunks.contains(cp)) {
         WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
         if (chunk != null) {
            this.ensureScanner();
            this.scannedChunks.add(cp);
            this.scanner.submit(() -> {
               try {
                  this.scanChunk(chunk);
               } catch (Throwable var3) {
               }
            });
         }
      }
   }

   public boolean isSpawnerPresent(BlockPos pos) {
      return mc.world != null
         && mc.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
         && mc.world.getBlockState(pos).isOf(Blocks.SPAWNER);
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null) {
         this.ensureScanner();
         int viewDist = (Integer)mc.options.getViewDistance().getValue();
         ChunkPos center = mc.player.getChunkPos();
         int submitted = 0;
         if (++this.recheckTicks >= 40) {
            this.recheckTicks = 0;

            for (int rx = -1; rx <= 1; rx++) {
               for (int rz = -1; rz <= 1; rz++) {
                  this.scannedChunks.remove(new ChunkPos(center.x + rx, center.z + rz));
               }
            }
         }

         for (int d = 0; d <= viewDist && submitted < 64; d++) {
            for (int dx = -d; dx <= d && submitted < 64; dx++) {
               for (int dz = -d; dz <= d && submitted < 64; dz++) {
                  if (Math.max(Math.abs(dx), Math.abs(dz)) == d) {
                     int cx = center.x + dx;
                     int cz = center.z + dz;
                     ChunkPos cp = new ChunkPos(cx, cz);
                     if (!this.scannedChunks.contains(cp) && mc.world.isChunkLoaded(cx, cz)) {
                        WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz, false);
                        if (chunk != null) {
                           this.scannedChunks.add(cp);
                           this.scanner.submit(() -> {
                              try {
                                 this.scanChunk(chunk);
                              } catch (Throwable var3x) {
                              }
                           });
                           submitted++;
                        }
                     }
                  }
               }
            }
         }

         double maxDistSq = 1048576.0;
         this.detectedSpawners
            .keySet()
            .removeIf(
               pos -> {
                  double dxx = mc.player.getX() - (pos.getX() + 0.5);
                  double dy = mc.player.getY() - (pos.getY() + 0.5);
                  double dzx = mc.player.getZ() - (pos.getZ() + 0.5);
                  boolean tooFar = dxx * dxx + dy * dy + dzx * dzx > maxDistSq;
                  boolean removed = mc.world != null
                     && mc.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
                     && !this.isSpawnerPresent(pos);
                  return tooFar || removed;
               }
            );
         this.scannedChunks.removeIf(cpx -> {
            int dxx = Math.abs(cpx.x - mc.player.getChunkPos().x);
            int dzx = Math.abs(cpx.z - mc.player.getChunkPos().z);
            return dxx > (Integer)mc.options.getViewDistance().getValue() + 2 || dzx > (Integer)mc.options.getViewDistance().getValue() + 2;
         });

         for (Entry<BlockPos, String> entry : this.detectedSpawners.entrySet()) {
            if ("Unknown".equals(entry.getValue())) {
               String mobType = this.extractMobTypeFromWorld(entry.getKey());
               if (!"Unknown".equals(mobType)) {
                  entry.setValue(mobType);
               }
            }
         }

         this.renderTick();
      }
   }

   private void renderTick() {
      boolean playSound = false;
      String displayName;
      int count;
      synchronized (this.toastLock) {
         long now = System.currentTimeMillis();
         if (this.pendingToastCount > 0 && now >= this.toastDeadlineMs) {
            displayName = this.pendingToastName;
            count = this.pendingToastCount;
            this.pendingToastName = null;
            this.pendingToastCount = 0;
            this.toastDeadlineMs = 0L;
         } else {
            displayName = null;
            count = 0;
         }

         if (this.pendingSound && now >= this.soundDeadlineMs) {
            this.pendingSound = false;
            this.soundDeadlineMs = 0L;
            playSound = true;
         }
      }

      if (displayName != null && this.toast.getValue()) {
         NotificationManager.send(
            displayName + " Found!: " + count + " Spawner(s) detected", NotificationManager.Type.INFO, new ItemStack(Blocks.SPAWNER)
         );
      }

      if (playSound && this.useSound.getValue() && mc.player != null) {
         try {
            mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0F, this.soundPitch.getValue());
         } catch (Exception var8) {
         }
      }
   }

   private void scanChunk(WorldChunk chunk) {
      if (chunk != null && !chunk.isEmpty() && mc.world != null) {
         ChunkPos chunkPos = chunk.getPos();
         int bottomY = chunk.getBottomY();
         int topY = bottomY + chunk.getHeight();
         int startX = chunkPos.getStartX();
         int startZ = chunkPos.getStartZ();
         Mutable mutable = new Mutable();
         Predicate<BlockState> isSpawner = s -> s.isOf(Blocks.SPAWNER);
         if (!BlockScanUtil.chunkHasAny(chunk, isSpawner)) {
            return;
         }

         for (int section = 0; section < chunk.getSectionArray().length; section++) {
            if (BlockScanUtil.sectionHasAny(chunk, section, isSpawner)) {
               int sy = bottomY + (section << 4);

               for (int y = sy; y < Math.min(topY, sy + 16); y++) {
                  for (int x = 0; x < 16; x++) {
                     for (int z = 0; z < 16; z++) {
                        mutable.set(startX + x, y, startZ + z);
                        if (chunk.getBlockState(mutable).isOf(Blocks.SPAWNER)) {
                           BlockPos immutable = mutable.toImmutable();
                           String mobType = this.extractMobTypeFromBlockEntity(chunk.getBlockEntity(immutable));
                           this.processSpawner(immutable, mobType);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void processSpawner(BlockPos pos, String mobType) {
      if (mobType == null) {
         mobType = "Unknown";
      }

      if (!this.detectedSpawners.containsKey(pos)) {
         this.detectedSpawners.put(pos, mobType);
         String displayName = this.getDisplayLabel(mobType);
         if (this.isEnabled()) {
            if (this.toast.getValue()) {
               this.queueToast(displayName);
            }

            if (this.chatFeedback.getValue()) {
               NotificationManager.send(
                  "Found " + displayName + " at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), NotificationManager.Type.INFO
               );
            }

            if (this.useSound.getValue()) {
               this.queueSound();
            }
         }
      } else if (!"Unknown".equals(mobType)) {
         this.detectedSpawners.put(pos, mobType);
      }
   }

   private void queueToast(String displayName) {
      synchronized (this.toastLock) {
         if (this.pendingToastCount == 0) {
            this.pendingToastName = displayName;
         }

         this.pendingToastCount++;
         this.toastDeadlineMs = System.currentTimeMillis() + 250L;
      }
   }

   private void resetPendingToast() {
      synchronized (this.toastLock) {
         this.pendingToastName = null;
         this.pendingToastCount = 0;
         this.toastDeadlineMs = 0L;
         this.pendingSound = false;
         this.soundDeadlineMs = 0L;
      }
   }

   private void queueSound() {
      synchronized (this.toastLock) {
         this.pendingSound = true;
         this.soundDeadlineMs = System.currentTimeMillis() + 250L;
      }
   }

   public String getDisplayLabel(String mobType) {
      return !"Unknown".equals(mobType) ? mobType : "Spawner";
   }

   private String extractMobTypeFromWorld(BlockPos pos) {
      if (mc.world == null) {
         return "Unknown";
      } else {
         try {
            BlockEntity be = mc.world.getBlockEntity(pos);
            return this.extractMobTypeFromBlockEntity(be);
         } catch (Exception var31) {
            return "Unknown";
         }
      }
   }

   private String extractMobTypeFromBlockEntity(BlockEntity blockEntity) {
      if (blockEntity instanceof MobSpawnerBlockEntity spawnerEntity && mc.world != null) {
         try {
            NbtCompound nbt = spawnerEntity.createNbt(mc.world.getRegistryManager());
            return this.extractMobTypeFromNbt(nbt);
         } catch (Exception var41) {
            return "Unknown";
         }
      } else {
         return "Unknown";
      }
   }

   private String extractMobTypeFromNbt(NbtCompound nbt) {
      if (nbt == null) {
         return "Unknown";
      } else {
         try {
            if (nbt.contains("SpawnData")) {
               NbtCompound spawnData = (NbtCompound)nbt.getCompound("SpawnData").orElse(null);
               if (spawnData != null && spawnData.contains("entity")) {
                  NbtCompound entity = (NbtCompound)spawnData.getCompound("entity").orElse(null);
                  if (entity != null && entity.contains("id")) {
                     String id = (String)entity.getString("id").orElse(null);
                     if (id != null) {
                        return this.formatMobId(id);
                     }
                  }
               }
            }

            if (nbt.contains("SpawnPotentials")) {
               NbtList potentials = (NbtList)nbt.getList("SpawnPotentials").orElse(null);
               if (potentials != null && !potentials.isEmpty()) {
                  NbtElement first = (NbtElement)potentials.get(0);
                  if (first instanceof NbtCompound firstComp && firstComp.contains("data")) {
                     NbtCompound data = (NbtCompound)firstComp.getCompound("data").orElse(null);
                     if (data != null && data.contains("entity")) {
                        NbtCompound entity = (NbtCompound)data.getCompound("entity").orElse(null);
                        if (entity != null && entity.contains("id")) {
                           String id = (String)entity.getString("id").orElse(null);
                           if (id != null) {
                              return this.formatMobId(id);
                           }
                        }
                     }
                  }
               }
            }
         } catch (Exception var8) {
         }

         return "Unknown";
      }
   }

   private String formatMobId(String id) {
      if (id != null && !id.isEmpty()) {
         String name = id;
         int colonIdx = id.indexOf(58);
         if (colonIdx >= 0) {
            name = id.substring(colonIdx + 1);
         }

         String[] words = name.split("_");
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < words.length; i++) {
            if (i > 0) {
               sb.append(' ');
            }

            if (!words[i].isEmpty()) {
               sb.append(Character.toUpperCase(words[i].charAt(0)));
               if (words[i].length() > 1) {
                  sb.append(words[i].substring(1));
               }
            }
         }

         String result = sb.toString().trim();
         return result.isEmpty() ? "Unknown" : result;
      } else {
         return "Unknown";
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null && !this.detectedSpawners.isEmpty()) {
         int baseAlpha = Math.max(0, Math.min(255, Math.round(this.espAlpha.getValue())));
         int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
         int baseColor = baseAlpha << 24 | this.spawnerColor.getValue() & 16777215;
         boolean electric = this.spawnerBeams.getValue() && this.beamStyle.is("Electric");
         EspRenderUtil.begin();
         if (electric) {
            this.electricBeam.begin(event.getMatrixStack());
         }

         for (BlockPos pos : this.detectedSpawners.keySet()) {
            if (this.isSpawnerPresent(pos)) {
               if (this.esp.getValue()) {
                  Box box = new Box(
                     pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0
                  );
                  EspRenderUtil.add(box, baseColor, tAlpha, this.tracers.getValue());
               }

               if (electric) {
                  float height = this.beamFromSky.getValue() ? Math.max(10, 640 - (pos.getY() + 1)) : this.beamHeight.getValue();
                  this.electricBeam.beam(pos, this.beamColor.getValue(), this.beamSpeed.getValue(), height, this.beamFromSky.getValue());
               } else if (this.spawnerBeams.getValue()) {
                  double halfWidth = 0.125;
                  double centerX = pos.getX() + 0.5;
                  double centerZ = pos.getZ() + 0.5;
                  Box beamBox = new Box(
                     centerX - halfWidth, pos.getY() + 1.0, centerZ - halfWidth, centerX + halfWidth, 320.0, centerZ + halfWidth
                  );
                  EspRenderUtil.add(beamBox, this.beamColor.getValue(), false);
               }
            }
         }

         EspRenderUtil.draw(event.getMatrixStack());
         if (electric) {
            this.electricBeam.draw();
         }
      }
   }
}
