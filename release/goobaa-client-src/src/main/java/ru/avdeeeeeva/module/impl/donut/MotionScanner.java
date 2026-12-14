package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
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
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.other.ScanOrder;
import ru.avdeeeeeva.utils.other.SeedTerrain;
import ru.avdeeeeeva.utils.render.ClientLayers;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Motion Scanner",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Finds chunks with possible motion in (DonutSMP)"
)
@Environment(EnvType.CLIENT)
public class MotionScanner extends Module {
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final int CORES = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
   private static final String SEED = "6608149111735331168";
   private static final int VILLAGE_RADIUS = 12;
   private static final int CHUNK_COLOR = 38655;
   public final SliderSetting sensitivity = new SliderSetting(this, "Sensitivity", 6.0F, 1.0F, 50.0F, 1.0F);
   public final SliderSetting maxY = new SliderSetting(this, "Below Y", 40.0F, -64.0F, 320.0F, 1.0F);
   public final BooleanSetting deepslateCheck = new BooleanSetting(this, "Deepslate Check", true);
   public final BooleanSetting noHoles = new BooleanSetting(this, "No Holes", false);
   public final SliderSetting threads = new SliderSetting(this, "Threads", Math.max(1, Runtime.getRuntime().availableProcessors() / 4), 1.0F, CORES, 1.0F);
   public final BooleanSetting toastNotify = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting chatNotify = new BooleanSetting(this, "Chat Notification", false);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   public final SliderSetting opacity = new SliderSetting(this, "Opacity", 140.0F, 10.0F, 255.0F, 1.0F);
   public final SliderSetting glowStrength = new SliderSetting(this, "Glow Strength", 0.4F, 0.05F, 1.5F, 0.05F);
   private final Set<ChunkPos> flagged = ConcurrentHashMap.newKeySet();
   private final Map<ChunkPos, Long> foundAt = new ConcurrentHashMap<>();
   private final Map<ChunkPos, Long> fading = new HashMap<>();
   private final Set<ChunkPos> lastShown = new HashSet<>();
   private final Set<Long> scanned = ConcurrentHashMap.newKeySet();
   private final Map<ChunkPos, Set<Long>> suspicious = new ConcurrentHashMap<>();
   private final AtomicInteger generation = new AtomicInteger();
   private ThreadPoolExecutor executor;
   private volatile SeedTerrain terrain;
   private ClientWorld lastWorld;
   private String appliedKey = "";
   private int ticks;
   private static final long FADE_IN_MS = 700L;
   private static final long FADE_OUT_MS = 450L;
   private static final long POP_MS = 550L;
   private static final long FLASH_MS = 380L;
   private static final double BOTTOM = -64.0;
   private static final double TOP = 320.0;
   private static final BufferAllocator GLOW_ALLOCATOR = new BufferAllocator(262144);
   private static final float[] STOP_F = new float[]{0.0F, 0.1F, 0.3F, 0.7F, 0.9F, 1.0F};
   private static final float[] STOP_A = new float[]{0.0F, 0.5F, 1.0F, 1.0F, 0.5F, 0.0F};
   private static final float[] RINGS = new float[]{0.25F, 0.4F, 0.55F, 0.7F};

   @Override
   protected void onEnable() {
      this.restart();
   }

   @Override
   protected void onDisable() {
      this.generation.incrementAndGet();
      if (this.executor != null) {
         this.executor.shutdownNow();
      }

      this.executor = null;
      this.clearData();
      this.lastWorld = null;
   }

   public String getInfoString() {
      return Integer.toString(this.flagged.size());
   }

   private void clearData() {
      this.flagged.clear();
      this.foundAt.clear();
      this.scanned.clear();
      this.suspicious.clear();
   }

   private int minBlocks() {
      return Math.max(1, Math.round(this.sensitivity.getValue()));
   }

   private int topY() {
      return Math.round(this.maxY.getValue()) - 1;
   }

   private String key() {
      return this.minBlocks()
         + "|"
         + this.topY()
         + "|"
         + this.deepslateCheck.getValue()
         + "|"
         + this.noHoles.getValue()
         + "|"
         + Math.round(this.threads.getValue());
   }

   private void restart() {
      if (this.isEnabled()) {
         int gen = this.generation.incrementAndGet();
         if (this.executor != null) {
            this.executor.shutdownNow();
         }

         int n = Math.max(1, Math.round(this.threads.getValue()));
         this.executor = new ThreadPoolExecutor(n, n, 30L, TimeUnit.SECONDS, new PriorityBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "Goobaa-LegacyChunkFinder");
            t.setDaemon(true);
            t.setPriority(1);
            return t;
         });
         this.executor.allowCoreThreadTimeOut(true);
         this.clearData();
         this.terrain = null;
         this.appliedKey = this.key();

         long parsedSeed;
         try {
            parsedSeed = Long.parseLong("6608149111735331168".trim());
         } catch (NumberFormatException var6) {
            ChatUtils.addChatMessage("Motion Scanner: invalid seed \"6608149111735331168\"");
            return;
         }

         this.executor.execute(new MotionScanner.Task(-1.0, () -> {
            try {
               this.terrain = SeedTerrain.create(parsedSeed);
            } catch (Throwable var5) {
               mc.execute(() -> ChatUtils.addChatMessage("Motion Scanner: couldn't build the terrain from the seed (" + var5.getMessage() + ")"));
               return;
            }

            mc.execute(() -> {
               if (gen == this.generation.get() && this.isOverworld() && mc.player != null) {
                  int r = (Integer)mc.options.getViewDistance().getValue() + 1;
                  ChunkPos c = mc.player.getChunkPos();

                  for (ChunkPos cp : ScanOrder.around(r)) {
                     WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
                     if (chunk != null) {
                        this.queueChunk(chunk);
                     }
                  }
               }
            });
         }));
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != this.lastWorld) {
         boolean hadWorld = this.lastWorld != null;
         this.lastWorld = mc.world;
         if (hadWorld) {
            this.restart();
         }
      }

      if (++this.ticks % 20 == 0 && !this.appliedKey.equals(this.key())) {
         this.restart();
      }
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend() && event.getPacket() instanceof ChunkDataS2CPacket packet) {
         int var5 = packet.getChunkX();
         int z = packet.getChunkZ();
         mc.execute(() -> {
            if (this.isEnabled() && this.isOverworld()) {
               WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(var5, z, false);
               if (chunk != null) {
                  this.queueChunk(chunk);
               }
            }
         });
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      SeedTerrain t = this.terrain;
      if (this.isOverworld() && event.getState() != null && event.getOldState() != null) {
         BlockPos pos = event.getPos().toImmutable();
         BlockState newState = event.getState();
         BlockState oldState = event.getOldState();
         if (oldState.isOf(Blocks.STONE) && !newState.isOf(Blocks.STONE)) {
            Set<Long> blocks = this.suspicious.get(new ChunkPos(pos));
            if (blocks != null) {
               blocks.remove(pos.asLong());
            }
         } else if (this.executor != null
            && t != null
            && newState.isOf(Blocks.STONE)
            && !oldState.isOf(Blocks.STONE)
            && pos.getY() <= this.topY()) {
            MotionScanner.StateGetter world = (x, y, z) -> x == pos.getX() && y == pos.getY() && z == pos.getZ()
               ? newState
               : mc.world.getBlockState(new BlockPos(x, y, z));
            if (this.isCandidate(world, pos.getX(), pos.getY(), pos.getZ()) && !this.isTopInWorld(pos)) {
               ChunkPos cp = new ChunkPos(pos);
               if (!this.flagged.contains(cp)) {
                  int gen = this.generation.get();
                  this.executor
                     .execute(
                        new MotionScanner.Task(
                           0.0,
                           () -> {
                              if (gen == this.generation.get() && mc.world != null && !this.isVillageChunk(t, cp)) {
                                 if (pos.getY() >= 0 || !this.deepslateCheck.getValue()) {
                                    BlockState predicted = t.generator
                                       .getColumnSample(pos.getX(), pos.getZ(), mc.world, t.noiseConfig)
                                       .getState(pos.getY());
                                    if (!isOpen(predicted)) {
                                       return;
                                    }
                                 }

                                 Set<Long> blocks = this.suspicious.computeIfAbsent(cp, k -> ConcurrentHashMap.newKeySet());
                                 blocks.add(pos.asLong());
                                 if (blocks.size() >= this.minBlocks()
                                    && !this.hasHole(
                                       mc.world.getChunk(cp.x, cp.z).getSectionArray(),
                                       mc.world.getChunk(cp.x, cp.z).getBottomSectionCoord()
                                    )) {
                                    this.flag(cp, gen);
                                 }
                              }
                           }
                        )
                     );
               }
            }
         }
      }
   }

   private void queueChunk(WorldChunk chunk) {
      if (this.executor != null && this.terrain != null) {
         ChunkPos cp = chunk.getPos();
         if (!this.flagged.contains(cp) && this.scanned.add(cp.toLong())) {
            int gen = this.generation.get();
            double dist = mc.player == null ? 0.0 : cp.getSquaredDistance(mc.player.getChunkPos());
            this.executor.execute(new MotionScanner.Task(dist, () -> {
               if (gen == this.generation.get()) {
                  try {
                     this.scanChunk(chunk, gen);
                  } catch (Throwable var4x) {
                  }
               }
            }));
         }
      }
   }

   private boolean isVillageChunk(SeedTerrain t, ChunkPos cp) {
      return t.isNearVillage(cp.x, cp.z, 12);
   }

   private void scanChunk(WorldChunk chunk, int gen) {
      ChunkPos cp = chunk.getPos();
      if (!this.isVillageChunk(this.terrain, cp)) {
         ChunkSection[] sections = chunk.getSectionArray();
         int bottomSection = chunk.getBottomSectionCoord();
         int min = this.minBlocks();
         int top = this.topY();
         boolean deepslate = this.deepslateCheck.getValue();
         int limit = min;
         int startX = cp.getStartX();
         int startZ = cp.getStartZ();
         Set<Long> found = ConcurrentHashMap.newKeySet();
         MotionScanner.StateGetter local = (xx, yx, zx) -> localState(sections, bottomSection, xx, yx, zx);
         boolean topCheck = true;
         int[] columnTop = new int[256];
         Arrays.fill(columnTop, Integer.MIN_VALUE);
         MotionScanner.CandidateFilter filter = (xx, yx, zx) -> {
            if (yx > top || !this.isCandidate(local, xx, yx, zx)) {
               return false;
            } else if (!topCheck) {
               return true;
            } else {
               int ix = xx << 4 | zx;
               if (columnTop[ix] == Integer.MIN_VALUE) {
                  columnTop[ix] = columnTopY(sections, bottomSection, xx, zx);
               }

               return yx < columnTop[ix];
            }
         };
         boolean[] needsNoise = new boolean[sections.length];
         boolean anyNoise = false;

         label80:
         for (int i = 0; i < sections.length; i++) {
            int baseY = bottomSection + i << 4;
            if (baseY > top) {
               break;
            }

            ChunkSection section = sections[i];
            if (section != null && !section.isEmpty() && section.hasAny(state -> state.isOf(Blocks.STONE))) {
               if (baseY < 0 && deepslate) {
                  int maxLocalY = Math.min(15, top - baseY);

                  for (int y = 0; y <= maxLocalY; y++) {
                     for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                           if (filter.test(x, baseY + y, z)) {
                              found.add(BlockPos.asLong(startX + x, baseY + y, startZ + z));
                              if (found.size() >= limit) {
                                 anyNoise = false;
                                 break label80;
                              }
                           }
                        }
                     }
                  }
               } else {
                  needsNoise[i] = true;
                  anyNoise = true;
               }
            }
         }

         if (anyNoise && found.size() < limit) {
            this.terrain.sampleChunk(cp, chunk, sectionY -> {
               int ix = sectionY - bottomSection;
               return ix >= 0 && ix < needsNoise.length && needsNoise[ix] && gen == this.generation.get();
            }, filter::test, (xx, yx, zx, predicted) -> {
               if (predicted != null && isOpen(predicted)) {
                  found.add(BlockPos.asLong(startX + xx, yx, startZ + zx));
                  return found.size() >= limit;
               } else {
                  return false;
               }
            });
         }

         if (gen == this.generation.get() && !found.isEmpty()) {
            this.suspicious.put(cp, found);
            if (found.size() >= min && !this.hasHole(sections, bottomSection)) {
               this.flag(cp, gen);
            }
         }
      }
   }

   private static boolean isSkyLike(BlockState state) {
      return state.isAir() || state.isIn(BlockTags.LEAVES);
   }

   private static int columnTopY(ChunkSection[] sections, int bottomSection, int x, int z) {
      for (int i = sections.length - 1; i >= 0; i--) {
         ChunkSection section = sections[i];
         if (section != null && !section.isEmpty()) {
            for (int y = 15; y >= 0; y--) {
               if (!isSkyLike(section.getBlockState(x, y, z))) {
                  return (bottomSection + i << 4) + y;
               }
            }
         }
      }

      return -2147483647;
   }

   private boolean isTopInWorld(BlockPos pos) {
      Mutable p = new Mutable(pos.getX(), pos.getY() + 1, pos.getZ());
      int worldTop = mc.world.getTopYInclusive();

      while (p.getY() <= worldTop) {
         if (!isSkyLike(mc.world.getBlockState(p))) {
            return false;
         }

         p.move(0, 1, 0);
      }

      return true;
   }

   private boolean isCandidate(MotionScanner.StateGetter states, int x, int y, int z) {
      BlockState state = states.get(x, y, z);
      if (state != null && state.isOf(Blocks.STONE)) {
         for (Direction dir : DIRECTIONS) {
            BlockState neighbor = states.get(x + dir.getOffsetX(), y + dir.getOffsetY(), z + dir.getOffsetZ());
            if (neighbor != null && (neighbor.isAir() || !neighbor.getFluidState().isEmpty())) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static BlockState localState(ChunkSection[] sections, int bottomSection, int x, int y, int z) {
      if (x >= 0 && x <= 15 && z >= 0 && z <= 15) {
         int i = (y >> 4) - bottomSection;
         return i >= 0 && i < sections.length && sections[i] != null ? sections[i].getBlockState(x, y & 15, z) : null;
      } else {
         return null;
      }
   }

   private boolean hasHole(ChunkSection[] sections, int bottomSection) {
      if (!this.noHoles.getValue()) {
         return false;
      } else {
         int top = this.topY();

         for (int y = bottomSection << 4; y <= top - 3; y++) {
            for (int x = 0; x < 16; x++) {
               for (int z = 0; z < 16; z++) {
                  if (isAirAt(sections, bottomSection, x, y, z)) {
                     for (int axis = 0; axis < 3; axis++) {
                        boolean deep = true;

                        for (int dy = 0; dy < 4 && deep; dy++) {
                           deep = shaftSlice(sections, bottomSection, x, y + dy, z, axis);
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
   }

   private static boolean isAirAt(ChunkSection[] sections, int bottomSection, int x, int y, int z) {
      BlockState s = localState(sections, bottomSection, x, y, z);
      return s != null && s.isAir();
   }

   private static boolean shaftSlice(ChunkSection[] sections, int bottomSection, int x, int y, int z, int axis) {
      int size = axis == 0 ? 1 : 3;
      int ax = axis == 2 ? 0 : 1;
      int az = axis == 2 ? 1 : 0;
      int cx = az;
      int cz = ax;
      if (!isAirAt(sections, bottomSection, x - ax, y, z - az) && !isAirAt(sections, bottomSection, x + ax * size, y, z + az * size)) {
         for (int i = 0; i < size; i++) {
            int qx = x + ax * i;
            int qz = z + az * i;
            if (!isAirAt(sections, bottomSection, qx, y, qz)
               || isAirAt(sections, bottomSection, qx + cx, y, qz + cz)
               || isAirAt(sections, bottomSection, qx - cx, y, qz - cz)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static boolean isOpen(BlockState predicted) {
      return predicted.isAir() || !predicted.getFluidState().isEmpty();
   }

   private void flag(ChunkPos cp, int gen) {
      if (gen == this.generation.get() && this.flagged.add(cp)) {
         this.foundAt.put(cp, System.currentTimeMillis());
         mc.execute(() -> {
            if (this.isEnabled() && mc.player != null) {
               String coords = cp.getCenterX() + ", " + cp.getCenterZ();
               if (this.toastNotify.getValue()) {
                  NotificationManager.send("Motion Scanner found at " + coords, NotificationManager.Type.INFO, new ItemStack(Blocks.CHEST), 5000L);
               }

               if (this.chatNotify.getValue()) {
                  ChatUtils.addFoundMessage("Motion Scanner", null, coords);
               }

               if (this.sound.getValue()) {
                  mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.2F, 1.2F);
               }
            }
         });
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         long now = System.currentTimeMillis();
         List<ChunkPos> shown = new ArrayList<>();

         for (ChunkPos cp : this.flagged) {
            if (ScanOrder.inRenderDistance(cp)) {
               shown.add(cp);
            }
         }

         for (ChunkPos cpx : this.lastShown) {
            if (!shown.contains(cpx)) {
               this.fading.putIfAbsent(cpx, now);
            }
         }

         this.lastShown.clear();
         this.lastShown.addAll(shown);

         for (ChunkPos cpxx : shown) {
            this.fading.remove(cpxx);
         }

         this.fading.values().removeIf(start -> now - start > 450L);
         if (!shown.isEmpty() || !this.fading.isEmpty()) {
            float base = Math.round(this.opacity.getValue()) / 255.0F * this.glowStrength.getValue();
            double t = now / 1000.0;
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f m = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(GLOW_ALLOCATOR);
            VertexConsumer glow = immediate.getBuffer(ClientLayers.GLOW);

            for (Entry<ChunkPos, Long> e : this.fading.entrySet()) {
               float out = 1.0F - (float)(now - e.getValue()) / 450.0F;
               this.column(glow, m, cam, e.getKey(), 1.0F, 1.0F, base * out * out, t);
            }

            for (ChunkPos cpxx : shown) {
               long age = now - this.foundAt.getOrDefault(cpxx, 0L);
               float in = Math.min(1.0F, (float)age / 700.0F);
               in = 1.0F - (1.0F - in) * (1.0F - in) * (1.0F - in);
               float pop = popScale(Math.min(1.0F, (float)age / 550.0F));
               float flash = Math.max(0.0F, 1.0F - (float)age / 380.0F);
               this.column(glow, m, cam, cpxx, in, pop, base * in * (1.0F + 1.4F * flash * flash), t);
            }

            immediate.draw(ClientLayers.GLOW);
         }
      }
   }

   private static float popScale(float p) {
      float c1 = 2.2F;
      float c3 = c1 + 1.0F;
      float k = p - 1.0F;
      float back = 1.0F + c3 * k * k * k + c1 * k * k;
      return 0.4F + 0.6F * back;
   }

   private void column(VertexConsumer b, Matrix4f m, Vec3d cam, ChunkPos cp, float rise, float scale, float alpha, double t) {
      if (!(alpha <= 0.004F)) {
         double seed = (cp.x * 31 + cp.z * 17 & 1023) * 0.37;
         float pulse = (float)Math.sin(t * Math.PI * 2.0 / 2.4 + seed);
         float breath = 0.8F + 0.2F * (0.5F + 0.5F * pulse);
         int rgb = 38655;
         int bright = ColorUtil.interpolateColor(38655, 16777215, 0.25F) & 16777215;
         float cx = (float)(cp.getStartX() + 8.0 - cam.x);
         float cz = (float)(cp.getStartZ() + 8.0 - cam.z);
         float hw = 8.0F * scale;
         float x0 = cx - hw;
         float z0 = cz - hw;
         float x1 = cx + hw;
         float z1 = cz + hw;
         float yb = (float)(-64.0 - cam.y);
         float yt = (float)(-64.0 + 384.0 * rise - cam.y);
         float wall = alpha * 0.45F * breath;
         wall(b, m, x0, z0, x1, z0, yb, yt, rgb, wall);
         wall(b, m, x1, z0, x1, z1, yb, yt, rgb, wall);
         wall(b, m, x1, z1, x0, z1, yb, yt, rgb, wall);
         wall(b, m, x0, z1, x0, z0, yb, yt, rgb, wall);
         float halo = alpha * 0.12F * breath;
         float ho = 0.7F;
         wall(b, m, x0 - ho, z0 - ho, x1 + ho, z0 - ho, yb, yt, rgb, halo);
         wall(b, m, x1 + ho, z0 - ho, x1 + ho, z1 + ho, yb, yt, rgb, halo);
         wall(b, m, x1 + ho, z1 + ho, x0 - ho, z1 + ho, yb, yt, rgb, halo);
         wall(b, m, x0 - ho, z1 + ho, x0 - ho, z0 - ho, yb, yt, rgb, halo);
         float off = 0.45F * pulse;
         float line = alpha * (0.75F + 0.25F * pulse);
         float lw = 0.06F;
         float[][] corners = new float[][]{{x0 - off, z0 - off}, {x1 + off, z0 - off}, {x1 + off, z1 + off}, {x0 - off, z1 + off}};

         for (float[] c : corners) {
            wall(b, m, c[0] - lw, c[1], c[0] + lw, c[1], yb, yt, bright, line);
            wall(b, m, c[0], c[1] - lw, c[0], c[1] + lw, yb, yt, bright, line);
         }

         float h = yt - yb;
         float band = (float)(0.5 - 0.5 * Math.cos(t * Math.PI * 2.0 / 6.0 + seed));
         float by = yb + h * band;
         if (h > 6.0F) {
            float ba = alpha * fade(band);
            ring(b, m, x0, z0, x1, z1, by, 1.2F, rgb, ba * 0.6F);
            ring(b, m, x0, z0, x1, z1, by, 0.16F, bright, Math.min(1.0F, ba * 1.5F));
         }
      }
   }

   private static float fade(float f) {
      for (int i = 1; i < STOP_F.length; i++) {
         if (f <= STOP_F[i]) {
            float k = (f - STOP_F[i - 1]) / (STOP_F[i] - STOP_F[i - 1]);
            return STOP_A[i - 1] + (STOP_A[i] - STOP_A[i - 1]) * k;
         }
      }

      return 0.0F;
   }

   private static int argb(int rgb, float alpha) {
      int a = (int)(alpha * 255.0F + 0.5F);
      return (a < 0 ? 0 : (a > 255 ? 255 : a)) << 24 | rgb;
   }

   private static void quad(VertexConsumer b, Matrix4f m, float ax, float az, float bx, float bz, float y0, float y1, int c0, int c1) {
      EspRenderUtil.vertex(b, m, ax, y0, az, c0);
      EspRenderUtil.vertex(b, m, bx, y0, bz, c0);
      EspRenderUtil.vertex(b, m, bx, y1, bz, c1);
      EspRenderUtil.vertex(b, m, ax, y1, az, c1);
      EspRenderUtil.vertex(b, m, ax, y1, az, c1);
      EspRenderUtil.vertex(b, m, bx, y1, bz, c1);
      EspRenderUtil.vertex(b, m, bx, y0, bz, c0);
      EspRenderUtil.vertex(b, m, ax, y0, az, c0);
   }

   private static void wall(VertexConsumer b, Matrix4f m, float ax, float az, float bx, float bz, float yb, float yt, int rgb, float alpha) {
      if (!(alpha <= 0.003F) && !(yt <= yb)) {
         float h = yt - yb;

         for (int i = 0; i < STOP_F.length - 1; i++) {
            quad(b, m, ax, az, bx, bz, yb + h * STOP_F[i], yb + h * STOP_F[i + 1], argb(rgb, alpha * STOP_A[i]), argb(rgb, alpha * STOP_A[i + 1]));
         }
      }
   }

   private static void band(VertexConsumer b, Matrix4f m, float ax, float az, float bx, float bz, float y, float half, int rgb, float alpha) {
      if (!(alpha <= 0.003F)) {
         quad(b, m, ax, az, bx, bz, y - half, y, argb(rgb, 0.0F), argb(rgb, alpha));
         quad(b, m, ax, az, bx, bz, y, y + half, argb(rgb, alpha), argb(rgb, 0.0F));
      }
   }

   private static void ring(VertexConsumer b, Matrix4f m, float x0, float z0, float x1, float z1, float y, float half, int rgb, float alpha) {
      band(b, m, x0, z0, x1, z0, y, half, rgb, alpha);
      band(b, m, x1, z0, x1, z1, y, half, rgb, alpha);
      band(b, m, x1, z1, x0, z1, y, half, rgb, alpha);
      band(b, m, x0, z1, x0, z0, y, half, rgb, alpha);
   }

   private boolean isOverworld() {
      return mc.world != null && mc.world.getRegistryKey() == World.OVERWORLD;
   }

   private interface CandidateFilter {
      boolean test(int var1, int var2, int var3);
   }

   private interface StateGetter {
      BlockState get(int var1, int var2, int var3);
   }

   private record Task(double priority, Runnable action) implements Runnable, Comparable<MotionScanner.Task> {
      @Override
      public void run() {
         this.action.run();
      }

      public int compareTo(MotionScanner.Task other) {
         return Double.compare(this.priority, other.priority);
      }
   }
}
