package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.util.Formatting;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.PolarBearEntity;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.sound.SoundEvents;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.text.MutableText;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.toast.SystemToast.Type;
import org.joml.Matrix4f;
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
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Sus Chunk V2",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Highlights suspicious chunks and their possible simulation area"
)
public final class SusChunkV2 extends Module {
   private static final double CHUNK_THICKNESS = 0.035;
   private static final double MARKER_SIZE = 18.0;
   private static final long COOLDOWN_MS = 50000L;
   private static final long SCAN_INTERVAL_MS = 2000L;
   private static final float SCAN_DURATION_MS = 800.0F;
   private static final int SEAGRASS_THRESHOLD = 70;
   private static final int TALL_SEAGRASS_THRESHOLD = 75;
   private static final int MIN_MARKER_DISTANCE_SQ = 576;
   private static final long MARKER_ANIMATION_MS = 700L;
   private static final int GROWN_FLOWER_THRESHOLD = 6;
   private static final int ROTATED_DEEPSLATE_THRESHOLD = 3;
   private static final int VINES_THRESHOLD = 150;
   private static final Set<Block> LIGHT_SOURCES = Set.of(
      Blocks.TORCH,
      Blocks.WALL_TORCH,
      Blocks.SOUL_TORCH,
      Blocks.SOUL_WALL_TORCH,
      Blocks.LANTERN,
      Blocks.SOUL_LANTERN,
      Blocks.GLOWSTONE,
      Blocks.SHROOMLIGHT,
      Blocks.SEA_LANTERN,
      Blocks.JACK_O_LANTERN,
      Blocks.CAMPFIRE,
      Blocks.SOUL_CAMPFIRE,
      Blocks.REDSTONE_LAMP,
      Blocks.END_ROD,
      Blocks.CRYING_OBSIDIAN,
      Blocks.OCHRE_FROGLIGHT,
      Blocks.VERDANT_FROGLIGHT,
      Blocks.PEARLESCENT_FROGLIGHT
   );
   public final BooleanSetting growthDetection = new BooleanSetting(this, "Growth Detection", true);
   private final ChunkGrowthTracker growth = new ChunkGrowthTracker();
   public final SliderSetting sensitivity = new SliderSetting(this, "Sens", 3.0F, 1.0F, 5.0F, 1.0F);
   public final BooleanSetting simulationArea = new BooleanSetting(this, "Simulation Area", true);
   public final SliderSetting simulationRadius = new SliderSetting(this, "Simulation Distance", 4.0F, 2.0F, 16.0F, 1.0F)
      .setVisible(this.simulationArea::getValue);
   public final SliderSetting markerY = new SliderSetting(this, "Marker Y", 63.0F, -64.0F, 320.0F, 1.0F);
   public final ColorSetting gridColor = new ColorSetting(this, "Grid Color", -7911).setVisible(this.simulationArea::getValue);
   public final SliderSetting areaAlpha = new SliderSetting(this, "Area Alpha", 190.0F, 0.0F, 255.0F, 1.0F).setVisible(this.simulationArea::getValue);
   public final ColorSetting detectedColor = new ColorSetting(this, "Detected Chunk Color", -4697857);
   public final SliderSetting detectedAlpha = new SliderSetting(this, "Detected Chunk Alpha", 230.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", false);
   public final ColorSetting markerColor = new ColorSetting(this, "Tracer Color", 2018574080).setVisible(this.tracers::getValue);
   public final BooleanSetting chatAlert = new BooleanSetting(this, "Chat Alert", true);
   public final BooleanSetting toastAlert = new BooleanSetting(this, "Toast Alert", true);
   public final BooleanSetting playSound = new BooleanSetting(this, "Play Sound", true);
   private final ConcurrentHashMap<ChunkPos, String> markedChunks = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<ChunkPos, Long> markerCreatedAt = new ConcurrentHashMap<>();
   private final Set<Long> processedDetections = ConcurrentHashMap.newKeySet();
   private final Set<Long> acceptedMarkerChunks = ConcurrentHashMap.newKeySet();
   private final AtomicBoolean scanning = new AtomicBoolean(false);
   private ExecutorService executor;
   private volatile int scanGeneration;
   private final ThreadLocal<Integer> workerGeneration = new ThreadLocal<>();
   private long lastMarkTime = 0L;
   private long lastScanTime = 0L;
   private long scanStartTime = 0L;
   private boolean scanActive = false;

   public List<ChunkPos> flaggedChunks() {
      return List.copyOf(this.markedChunks.keySet());
   }

   @EventHandler
   private void onLeave(WorldLoadEvent event) {
      this.onDisable();
   }

   @Override
   public void onEnable() {
      this.scanGeneration++;
      this.markedChunks.clear();
      this.markerCreatedAt.clear();
      this.processedDetections.clear();
      this.acceptedMarkerChunks.clear();
      this.lastMarkTime = 0L;
      this.lastScanTime = 0L;
      this.scanActive = false;
   }

   @Override
   public void onDisable() {
      this.growth.reset(null, false);
      this.scanGeneration++;
      this.markedChunks.clear();
      this.markerCreatedAt.clear();
      this.processedDetections.clear();
      this.acceptedMarkerChunks.clear();
      if (this.executor != null) {
         this.executor.shutdownNow();
         this.executor = null;
      }

      this.scanning.set(false);
      this.scanActive = false;
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (this.growthDetection.getValue()) {
         this.growth.onBlockUpdate(event);
      }
   }

   @EventHandler
   private void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         if (this.growthDetection.getValue()) {
            int growthRange = 4;
            float growthThreshold = 25.0F + (this.sensitivity.getValue() - 3.0F) * 5.0F;
            this.growth.tick(growthRange, growthThreshold, false);

            for (ChunkPos chunk : this.growth.flagged()) {
               this.applyDetection(chunk, "growth");
            }
         } else {
            this.growth.reset(null, false);
         }

         int simDist = (Integer)mc.options.getSimulationDistance().getValue();
         ChunkPos playerChunk = mc.player.getChunkPos();
         this.markedChunks.keySet().removeIf(cpx -> {
            if (Math.abs(cpx.x - playerChunk.x) <= simDist && Math.abs(cpx.z - playerChunk.z) <= simDist) {
               WorldChunk wc = mc.world.getChunk(cpx.x, cpx.z);
               return wc == null || wc.isEmpty();
            } else {
               return true;
            }
         });
         this.markerCreatedAt.keySet().removeIf(cpx -> !this.markedChunks.containsKey(cpx));
         this.processedDetections.removeIf(key -> {
            int cx = (int)key.longValue();
            int cz = (int)(key >> 32);
            return Math.abs(cx - playerChunk.x) > simDist || Math.abs(cz - playerChunk.z) > simDist;
         });
         if (this.scanActive && (float)(System.currentTimeMillis() - this.scanStartTime) > 800.0F) {
            this.scanActive = false;
         }

         long now;
         if ((now = System.currentTimeMillis()) - this.lastScanTime >= 2000L && this.scanning.compareAndSet(false, true)) {
            this.ensureExecutor();
            this.lastScanTime = now;
            this.scanActive = true;
            this.scanStartTime = now;
            ChunkPos center = mc.player.getChunkPos();
            ArrayList<ChunkPos> unsortedPos = new ArrayList<>();
            ArrayList<WorldChunk> unsortedChunks = new ArrayList<>();

            for (int cx = -3; cx <= 3; cx++) {
               for (int cz = -3; cz <= 3; cz++) {
                  ChunkPos cp = new ChunkPos(center.x + cx, center.z + cz);
                  WorldChunk chunk = mc.world.getChunk(cp.x, cp.z);
                  if (chunk != null && !chunk.isEmpty()) {
                     unsortedPos.add(cp);
                     unsortedChunks.add(chunk);
                  }
               }
            }

            Vec3d vel = mc.player.getVelocity();
            double speed = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            double moveZ;
            double moveX;
            if (speed > 0.05) {
               moveX = vel.x / speed;
               moveZ = vel.z / speed;
            } else {
               float yaw = mc.player.getYaw();
               moveX = -Math.sin(Math.toRadians(yaw));
               moveZ = Math.cos(Math.toRadians(yaw));
            }

            Integer[] indices = new Integer[unsortedPos.size()];

            for (int i = 0; i < indices.length; i++) {
               indices[i] = i;
            }

            Arrays.sort(indices, (a, b) -> {
               double dotA = (unsortedPos.get(a).x - center.x) * moveX + (unsortedPos.get(a).z - center.z) * moveZ;
               double dotB = (unsortedPos.get(b).x - center.x) * moveX + (unsortedPos.get(b).z - center.z) * moveZ;
               return Double.compare(dotB, dotA);
            });
            ArrayList<ChunkPos> finalPositions = new ArrayList<>(unsortedPos.size());
            ArrayList<WorldChunk> finalChunks = new ArrayList<>(unsortedChunks.size());
            Integer[] integerArray = indices;
            int n = indices.length;

            for (int i = 0; i < n; i++) {
               int idx = integerArray[i];
               finalPositions.add(unsortedPos.get(idx));
               finalChunks.add(unsortedChunks.get(idx));
            }

            try {
               int generation = this.scanGeneration;
               float evidence = 1.0F + (this.sensitivity.getValue() - 3.0F) * 0.2F;
               int tallSeagrass = Math.round(75.0F * evidence);
               int vines = Math.round(150.0F * evidence);
               int seagrass = Math.round(70.0F * evidence);
               int flowers = Math.round(6.0F * evidence);
               this.executor
                  .submit(
                     () -> {
                        this.workerGeneration.set(generation);

                        try {
                           for (int i = 0; i < finalPositions.size(); i++) {
                              if (countTallSeagrass(finalChunks.get(i), tallSeagrass) >= tallSeagrass) {
                                 this.markDetection(finalPositions.get(i), "tall_seagrass");
                                 return;
                              }
                           }

                           ChunkPos lightChunk = null;

                           label440:
                           for (int ix = 0; ix < finalPositions.size(); ix++) {
                              WorldChunk chunkxxx = finalChunks.get(ix);
                              ChunkSection[] sections = chunkxxx.getSectionArray();
                              int minY = chunkxxx.getBottomY();

                              for (int si = 0; si < sections.length; si++) {
                                 int sectionBottomY = minY + si * 16;
                                 ChunkSection section;
                                 if (sectionBottomY <= 1
                                    && sectionBottomY + 16 >= -1
                                    && (section = sections[si]) != null
                                    && !section.isEmpty()
                                    && section.hasAny(bs -> LIGHT_SOURCES.contains(bs.getBlock()))) {
                                    for (int lx = 0; lx < 16; lx++) {
                                       for (int lz = 0; lz < 16; lz++) {
                                          for (int ly = 0; ly < 16; ly++) {
                                             int worldY = sectionBottomY + ly;
                                             if (worldY >= -1 && worldY <= 1 && LIGHT_SOURCES.contains(section.getBlockState(lx, ly, lz).getBlock())) {
                                                lightChunk = finalPositions.get(ix);
                                                break label440;
                                             }
                                          }
                                       }
                                    }
                                 }
                              }
                           }

                           if (lightChunk != null) {
                              this.markDetection(lightChunk, "light");
                              return;
                           }

                           ChunkPos glowLichenChunk = null;

                           label605:
                           for (int ix = 0; ix < finalPositions.size(); ix++) {
                              ChunkPos glcp = finalPositions.get(ix);
                              if (Math.abs(glcp.x - center.x) <= 7 && Math.abs(glcp.z - center.z) <= 7) {
                                 WorldChunk chunkxx = finalChunks.get(ix);
                                 ChunkSection[] sections = chunkxx.getSectionArray();
                                 int minY = chunkxx.getBottomY();

                                 for (int six = 0; six < sections.length; six++) {
                                    ChunkSection section = sections[six];
                                    if (section != null && !section.isEmpty() && section.hasAny(bs -> bs.isOf(Blocks.GLOW_LICHEN))) {
                                       int sectionBottomY = minY + six * 16;

                                       for (int lx = 0; lx < 16; lx++) {
                                          for (int lz = 0; lz < 16; lz++) {
                                             for (int lyx = 0; lyx < 16; lyx++) {
                                                if (section.getBlockState(lx, lyx, lz).isOf(Blocks.GLOW_LICHEN)) {
                                                   double lichenX = glcp.getStartX() + lx + 0.5;
                                                   double lichenZ = glcp.getStartZ() + lz + 0.5;
                                                   double glowRangeSq = 12544.0;
                                                   if (mc.world != null) {
                                                      for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                                                         double pdz;
                                                         double pdx;
                                                         if (p != mc.player
                                                            && (pdx = p.getX() - lichenX) * pdx + (pdz = p.getZ() - lichenZ) * pdz
                                                               <= glowRangeSq) {
                                                            glowLichenChunk = glcp;
                                                            break label605;
                                                         }
                                                      }
                                                   }
                                                }
                                             }
                                          }
                                       }
                                    }
                                 }
                              }
                           }

                           if (glowLichenChunk != null) {
                              this.markDetection(glowLichenChunk, "glow_lichen");
                              return;
                           }

                           ChunkPos polarBearChunk = this.checkPolarBears();
                           if (polarBearChunk != null) {
                              this.markDetection(polarBearChunk, "polar_bear");
                              return;
                           }

                           ChunkPos matched = null;
                           String matchedType = "normal";

                           for (int ixx = 0; ixx < finalPositions.size(); ixx++) {
                              ChunkPos cpx = finalPositions.get(ixx);
                              WorldChunk chunkx = finalChunks.get(ixx);
                              boolean hasHive = false;

                              for (BlockEntity be : new ArrayList<BlockEntity>(chunkx.getBlockEntities().values())) {
                                 BlockState state = chunkx.getBlockState(be.getPos());
                                 BeehiveBlockEntity hive;
                                 if ((state.isOf(Blocks.BEEHIVE) || state.isOf(Blocks.BEE_NEST))
                                    && be instanceof BeehiveBlockEntity
                                    && (hive = (BeehiveBlockEntity)be).getBeeCount() > 0) {
                                    hasHive = true;
                                    break;
                                 }
                              }

                              boolean hasVines = false;
                              if (!hasHive) {
                                 int count = 0;

                                 for (ChunkSection section : chunkx.getSectionArray()) {
                                    if (section != null && !section.isEmpty() && section.hasAny(bs -> bs.isOf(Blocks.VINE))) {
                                       for (int lx = 0; lx < 16; lx++) {
                                          for (int lz = 0; lz < 16; lz++) {
                                             for (int lyxx = 0; lyxx < 16; lyxx++) {
                                                if (section.getBlockState(lx, lyxx, lz).isOf(Blocks.VINE)) {
                                                   if (++count >= vines) {
                                                      hasVines = true;
                                                      break;
                                                   }
                                                }
                                             }
                                          }
                                       }
                                    }
                                 }
                              }

                              boolean hasSea = false;
                              boolean hasGrownFlowers = false;
                              if (!hasHive && !hasVines) {
                                 int seaCount = 0;
                                 int flowerCount = 0;
                                 ChunkSection[] sections = chunkx.getSectionArray();
                                 int minY = chunkx.getBottomY();

                                 label503:
                                 for (int si2 = 0; si2 < sections.length && minY + si2 * 16 <= 16; si2++) {
                                    ChunkSection sectionx = sections[si2];
                                    if (sectionx != null
                                       && !sectionx.isEmpty()
                                       && sectionx.hasAny(
                                          bs -> bs.isOf(Blocks.SEAGRASS)
                                             || bs.isOf(Blocks.TALL_SEAGRASS)
                                             || bs.isIn(BlockTags.FLOWERS)
                                       )) {
                                       for (int lx2 = 0; lx2 < 16; lx2++) {
                                          for (int lz = 0; lz < 16; lz++) {
                                             for (int ly2 = 0; ly2 < 16; ly2++) {
                                                BlockState bs3 = sectionx.getBlockState(lx2, ly2, lz);
                                                if (bs3.isOf(Blocks.SEAGRASS) || bs3.isOf(Blocks.TALL_SEAGRASS)) {
                                                   if (++seaCount >= seagrass) {
                                                      hasSea = true;
                                                   }
                                                } else if (bs3.isIn(BlockTags.FLOWERS)) {
                                                   if (++flowerCount >= flowers) {
                                                      hasGrownFlowers = true;
                                                   }
                                                }

                                                if (hasSea || hasGrownFlowers) {
                                                   break label503;
                                                }
                                             }
                                          }
                                       }
                                    }
                                 }
                              }

                              if (hasHive || hasVines || hasSea || hasGrownFlowers) {
                                 matched = cpx;
                                 matchedType = "normal";
                                 break;
                              }
                           }

                           if (matched == null) {
                              return;
                           }

                           boolean canFlag = System.currentTimeMillis() - this.lastMarkTime >= 50000L;
                           if (!canFlag) {
                              return;
                           }

                           this.markDetection(matched, matchedType);
                        } finally {
                           this.scanning.set(false);
                        }
                     }
                  );
            } catch (Throwable var27) {
               this.scanning.set(false);
            }
         }
      }
   }

   private void markDetection(ChunkPos actual, String type) {
      Integer generation = this.workerGeneration.get();
      mc.execute(() -> {
         if (this.isEnabled() && generation != null && generation == this.scanGeneration) {
            this.applyDetection(actual, type);
         }
      });
   }

   private void applyDetection(ChunkPos actual, String type) {
      long actualKey = actual.toLong();
      if (!this.processedDetections.contains(actualKey) && this.hasMinimumMarkerDistance(actual)) {
         this.processedDetections.add(actualKey);
         this.acceptedMarkerChunks.add(actualKey);
         if (!"growth".equals(type)) {
            this.lastMarkTime = System.currentTimeMillis();
         }

         this.markedChunks.put(actual, type);
         this.markerCreatedAt.put(actual, System.currentTimeMillis());
         mc.execute(
            () -> {
               if (this.playSound.getValue() && mc.player != null) {
                  mc.player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
               }

               if (this.chatAlert.getValue()) {
                  mc.player
                     .sendMessage(
                        Text.literal(
                           String.format(
                              "(Sus Chunk V2) Detected %s at chunk [%d, %d] (X: %d, Z: %d)",
                              type,
                              actual.x,
                              actual.z,
                              actual.getStartX(),
                              actual.getStartZ()
                           )
                        ),
                        false
                     );
               }

               if (this.toastAlert.getValue()) {
                  try {
                     MutableText title = Text.literal("Sus Chunk V2").formatted(Formatting.GREEN);
                     MutableText body = Text.literal(String.format("X: %d, Z: %d", actual.getStartX(), actual.getStartZ()));
                     SystemToast.add(mc.getToastManager(), Type.PERIODIC_NOTIFICATION, title, body);
                  } catch (Throwable var5) {
                  }
               }
            }
         );
      }
   }

   private boolean hasMinimumMarkerDistance(ChunkPos candidate) {
      for (long packed : this.acceptedMarkerChunks) {
         long dx = (long)candidate.x - (int)packed;
         long dz;
         if (dx * dx + (dz = (long)candidate.z - (int)(packed >> 32)) * dz < 576L) {
            return false;
         }
      }

      return true;
   }

   private ChunkPos checkPolarBears() {
      if (mc.world != null && mc.player != null) {
         Box searchBox = mc.player.getBoundingBox().expand(48.0, 128.0, 48.0);
         List<PolarBearEntity> bears = mc.world.getEntitiesByClass(PolarBearEntity.class, searchBox, LivingEntity::isAlive);
         if (bears.size() < 2) {
            return null;
         } else {
            for (PolarBearEntity bear : bears) {
               BlockPos pos = bear.getBlockPos();
               RegistryEntry biomeEntry = mc.world.getBiome(pos);
               if (biomeEntry != null) {
                  if (biomeEntry.isIn(BiomeTags.IS_OCEAN)
                     || biomeEntry.isIn(BiomeTags.SPAWNS_SNOW_FOXES)
                     || biomeEntry.isIn(BiomeTags.POLAR_BEARS_SPAWN_ON_ALTERNATE_BLOCKS)) {
                     return new ChunkPos(pos);
                  }

                  int iceCount = 0;

                  for (int dx = -3; dx <= 3; dx++) {
                     for (int dz = -3; dz <= 3; dz++) {
                        Block block = mc.world.getBlockState(pos.add(dx, 0, dz)).getBlock();
                        if (block == Blocks.ICE
                           || block == Blocks.PACKED_ICE
                           || block == Blocks.BLUE_ICE
                           || block == Blocks.SNOW_BLOCK
                           || block == Blocks.POWDER_SNOW) {
                           iceCount++;
                        }
                     }
                  }

                  if (iceCount >= 5) {
                     return new ChunkPos(pos);
                  }
               }
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private static int countTallSeagrass(WorldChunk chunk, int stopAt) {
      if (chunk != null && !chunk.isEmpty()) {
         int count = 0;

         for (ChunkSection section : chunk.getSectionArray()) {
            if (section != null && !section.isEmpty() && section.hasAny(state -> state.isOf(Blocks.TALL_SEAGRASS))) {
               for (int lx = 0; lx < 16; lx++) {
                  for (int lz = 0; lz < 16; lz++) {
                     for (int ly = 0; ly < 16; ly++) {
                        if (section.getBlockState(lx, ly, lz).isOf(Blocks.TALL_SEAGRASS)) {
                           if (++count >= stopAt) {
                              return count;
                           }
                        }
                     }
                  }
               }
            }
         }

         return count;
      } else {
         return 0;
      }
   }

   private void ensureExecutor() {
      if (this.executor == null || this.executor.isShutdown()) {
         this.executor = Executors.newSingleThreadExecutor(t -> {
            Thread th = new Thread(t, "ogchunk-scan");
            th.setDaemon(true);
            return th;
         });
      }
   }

   @EventHandler
   public void onRender3d(EventRender3D event) {
      if (mc.world != null && mc.player != null && !this.markedChunks.isEmpty()) {
         int radius = this.simulationArea.getValue() ? this.simulationRadius.getValue().intValue() : 0;
         double height = this.markerY.getValue().floatValue();
         int areaRgb = this.gridColor.getValue() & 16777215;
         int detectedRgb = this.detectedColor.getValue() & 16777215;
         int areaOpacity = this.areaAlpha.getValue().intValue();
         int detectedOpacity = this.detectedAlpha.getValue().intValue();
         long now = System.currentTimeMillis();
         EspRenderUtil.drawCustom(
            event.getMatrixStack(),
            (matrix, fills, lines, camera) -> {
               float y = (float)(height - camera.y);
               if (radius > 0 && areaOpacity > 0) {
                  for (ChunkPos chunk : this.markedChunks.keySet()) {
                     int line = areaRgb | Math.round(areaOpacity * this.markerFade(chunk, now)) << 24;
                     drawGrid(
                        matrix,
                        fills,
                        lines,
                        (float)(chunk.getStartX() - camera.x - radius * 16),
                        y,
                        (float)(chunk.getStartZ() - camera.z - radius * 16),
                        (2 * radius + 1) * 16,
                        line,
                        4
                     );
                  }
               }

               for (ChunkPos chunk : this.markedChunks.keySet()) {
                  float x = (float)(chunk.getStartX() - camera.x);
                  float z = (float)(chunk.getStartZ() - camera.z);
                  if (detectedOpacity > 0) {
                     int line = detectedRgb | Math.round(detectedOpacity * this.markerFade(chunk, now)) << 24;
                     drawGrid(matrix, fills, lines, x, y + 0.03F, z, 16, line, 2);
                  }

                  if (this.tracers.getValue()) {
                     Vec3d start = EspRenderUtil.tracerOrigin(camera);
                     int color = this.markerColor.getValue();
                     EspRenderUtil.vertex(lines, matrix, (float)start.x, (float)start.y, (float)start.z, color);
                     EspRenderUtil.vertex(lines, matrix, x + 8.0F, y, z + 8.0F, color);
                  }
               }
            }
         );
      }
   }

   private float markerFade(ChunkPos chunk, long now) {
      float progress = Math.clamp((float)(now - this.markerCreatedAt.getOrDefault(chunk, now)) / 700.0F, 0.0F, 1.0F);
      float remaining = 1.0F - progress;
      return 1.0F - remaining * remaining * remaining;
   }

   private static void drawGrid(Matrix4f matrix, VertexConsumer fills, VertexConsumer lines, float x, float y, float z, int width, int line, int fillDivisor) {
      int fill = line & 16777215 | (line >>> 24) / fillDivisor << 24;
      EspRenderUtil.vertex(fills, matrix, x, y, z, fill);
      EspRenderUtil.vertex(fills, matrix, x + width, y, z, fill);
      EspRenderUtil.vertex(fills, matrix, x + width, y, z + width, fill);
      EspRenderUtil.vertex(fills, matrix, x, y, z + width, fill);

      for (int offset = 0; offset <= width; offset += 16) {
         EspRenderUtil.vertex(lines, matrix, x + offset, y, z, line);
         EspRenderUtil.vertex(lines, matrix, x + offset, y, z + width, line);
         EspRenderUtil.vertex(lines, matrix, x, y, z + offset, line);
         EspRenderUtil.vertex(lines, matrix, x + width, y, z + offset, line);
      }
   }
}
