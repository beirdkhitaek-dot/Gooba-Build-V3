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
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.util.Identifier;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.util.BufferAllocator;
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
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.ChunkAreaRenderer;
import ru.avdeeeeeva.utils.render.ClientLayers;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Velocity Detector",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Finds Previously built bases due to suspicious area"
)
@Environment(EnvType.CLIENT)
public class VelocityDetector extends Module {
   private static final int MIN_Y = 0;
   private static final int MAX_Y = 42;
   private static final int RESCAN_TICKS = 200;
   private static final int COLOR = 16765471;
   public final SliderSetting sensitivity = new SliderSetting(this, "Sensitivity", 1.0F, 1.0F, 10.0F, 1.0F);
   public final BooleanSetting noHoles = new BooleanSetting(this, "No Holes", false);
   public final SliderSetting chunkAlpha = new SliderSetting(this, "Chunk Alpha", 255.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 255.0F, 0.0F, 255.0F, 1.0F).setVisible(() -> this.tracers.getValue());
   public final BooleanSetting chatNotify = new BooleanSetting(this, "Chat Notification", true);
   public final BooleanSetting toastNotify = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   private final Map<ChunkPos, VelocityDetector.Flag> flagged = new HashMap<>();
   private final Map<ChunkPos, Integer> scanned = new HashMap<>();
   private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
   private final Set<ChunkPos> queued = new HashSet<>();
   private final Set<ChunkPos> pending = new HashSet<>();
   private final Set<ChunkPos> dirty = new HashSet<>();
   private final ConcurrentLinkedQueue<VelocityDetector.Result> results = new ConcurrentLinkedQueue<>();
   private final AtomicInteger epoch = new AtomicInteger();
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private ClientWorld world;
   private ChunkPos center;
   private int ticks;
   private String lastKey = "";
   private static final int B = 2;
   private static final int GW = 20;
   private static final int GY0 = -1;
   private static final int GH = 45;
   private static final byte C_SOLID = 0;
   private static final byte C_AIR = 1;
   private static final byte C_MISSING = 2;
   private static final byte C_STONE = 3;
   private static final byte C_DEEPSLATE = 4;
   private static final byte V_DIORITE = 10;
   private static final byte V_ANDESITE = 11;
   private static final byte V_GRANITE = 12;
   private static final byte V_DIRT = 13;
   private static final byte V_CLAY = 14;
   private static final byte V_GRAVEL = 15;
   private static final int WORKERS = Math.max(2, Math.min(6, Runtime.getRuntime().availableProcessors() - 2));
   private static final ExecutorService POOL = Executors.newFixedThreadPool(WORKERS, r -> {
      Thread t = new Thread(r, "Goobaa-VelocityDetector");
      t.setDaemon(true);
      t.setPriority(2);
      return t;
   });
   private static final int IN_FLIGHT = 768;
   private static final ThreadLocal<VelocityDetector.Scan> SCAN = ThreadLocal.withInitial(VelocityDetector.Scan::new);
   private static final int[] SIDE_X = new int[]{1, -1, 0, 0};
   private static final int[] SIDE_Z = new int[]{0, 0, 1, -1};
   private static final int[] CORNER_X = new int[]{1, 1, -1, -1};
   private static final int[] CORNER_Z = new int[]{1, -1, 1, -1};
   private static final double AREA_Y = 60.0;
   private static final int ARMS = 3;
   private static final BufferAllocator GLOW_ALLOCATOR = new BufferAllocator(262144);

   @Override
   protected void onEnable() {
      this.reset();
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
      this.pending.clear();
      this.dirty.clear();
      this.results.clear();
      this.epoch.incrementAndGet();
      this.center = null;
      this.world = mc.world;
      this.ticks = 0;
      this.lastKey = this.scanKey();
   }

   private String scanKey() {
      return Math.round(this.sensitivity.getValue()) + "|" + this.noHoles.getValue();
   }

   private static int radius() {
      int view = mc.options == null ? 32 : (Integer)mc.options.getViewDistance().getValue();
      return Math.max(32, view + 1);
   }

   private static boolean keep(ChunkPos cp) {
      if (mc.player == null) {
         return false;
      } else {
         int view = mc.options == null ? 32 : (Integer)mc.options.getViewDistance().getValue();
         int r = Math.max(64, view * 2);
         ChunkPos at = mc.player.getChunkPos();
         return Math.abs(cp.x - at.x) <= r && Math.abs(cp.z - at.z) <= r;
      }
   }

   private boolean inRange(ChunkPos cp) {
      int r = radius();
      return this.center != null && Math.abs(cp.x - this.center.x) <= r && Math.abs(cp.z - this.center.z) <= r;
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend() && event.getPacket() instanceof ChunkDataS2CPacket packet) {
         ClientWorld var4 = mc.world;
         mc.execute(() -> {
            if (this.isEnabled() && var4 != null && mc.world == var4) {
               for (int dx = -1; dx <= 1; dx++) {
                  for (int dz = -1; dz <= 1; dz++) {
                     this.dirty.add(new ChunkPos(packet.getChunkX() + dx, packet.getChunkZ() + dz));
                  }
               }
            }
         });
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      BlockPos pos = event.getPos();
      if (pos.getY() >= -1 && pos.getY() <= 43) {
         for (int cx = pos.getX() - 2 >> 4; cx <= pos.getX() + 2 >> 4; cx++) {
            for (int cz = pos.getZ() - 2 >> 4; cz <= pos.getZ() + 2 >> 4; cz++) {
               this.dirty.add(new ChunkPos(cx, cz));
            }
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != this.world) {
         this.reset();
      }

      if (mc.world != null && mc.player != null) {
         if (!this.lastKey.equals(this.scanKey())) {
            this.reset();
         }

         this.ticks++;
         if (this.ticks % 20 == 0) {
            this.flagged.keySet().removeIf(cpx -> !keep(cpx));
            this.scanned.keySet().removeIf(cpx -> !mc.world.isChunkLoaded(cpx.x, cpx.z));
         }

         ChunkPos current = mc.player.getChunkPos();
         if (!current.equals(this.center)) {
            this.center = current;
            this.scanned.keySet().removeIf(cpx -> !this.inRange(cpx));
            this.rebuild();
         } else if (this.queue.isEmpty() && this.ticks % 20 == 0) {
            this.rebuild();
         }

         Iterator<ChunkPos> it = this.dirty.iterator();

         while (it.hasNext()) {
            ChunkPos cp = it.next();
            if (!this.pending.contains(cp)) {
               it.remove();
               if (!this.flagged.containsKey(cp) && this.inRange(cp) && mc.world.isChunkLoaded(cp.x, cp.z)) {
                  this.scanned.remove(cp);
                  if (!this.queued.add(cp)) {
                     this.queue.remove(cp);
                  }

                  this.queue.addFirst(cp);
               }
            }
         }

         int ep = this.epoch.get();

         VelocityDetector.Result r;
         while ((r = this.results.poll()) != null) {
            if (r.epoch == ep) {
               this.pending.remove(r.cp);
               if (!r.unsure) {
                  this.scanned.put(r.cp, this.ticks);
               }

               if (r.hit != null && this.inRange(r.cp)) {
                  this.flag(r.cp, r.hit, r.what);
               }
            }
         }

         int need = Math.round(this.sensitivity.getValue()) + 1;
         boolean noHoles = this.noHoles.getValue();

         while (this.pending.size() < 768) {
            ChunkPos cp = this.queue.pollFirst();
            if (cp == null) {
               break;
            }

            this.queued.remove(cp);
            if (!this.flagged.containsKey(cp) && !this.pending.contains(cp) && this.inRange(cp) && mc.world.isChunkLoaded(cp.x, cp.z)) {
               WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
               if (chunk != null) {
                  this.pending.add(cp);
                  POOL.execute(() -> {
                     VelocityDetector.Result result = new VelocityDetector.Result(ep, cp, null, null, false);

                     try {
                        result = SCAN.get().scan(chunk, need, noHoles, ep);
                     } catch (Throwable var8x) {
                     }

                     this.results.add(result);
                  });
               }
            }
         }
      }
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
               && !this.pending.contains(cp)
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

   private void flag(ChunkPos cp, BlockPos hit, String what) {
      if (this.flagged.putIfAbsent(cp, new VelocityDetector.Flag(cp, hit, what, System.currentTimeMillis())) == null && mc.player != null) {
         String coords = hit.getX() + ", " + hit.getY() + ", " + hit.getZ();
         if (this.toastNotify.getValue()) {
            NotificationManager.sendIcon("Chunk detected at " + coords, Identifier.ofVanilla("textures/mob_effect/speed.png"), 5000L);
         }

         if (this.chatNotify.getValue()) {
            ChatUtils.addChatMessage("Chunk detected at " + coords);
         }

         if (this.sound.getValue()) {
            mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.2F, 1.6F);
         }
      }
   }

   private static byte code(BlockState s) {
      Block b = s.getBlock();
      if (b == Blocks.STONE) {
         return 3;
      } else if (b == Blocks.DEEPSLATE) {
         return 4;
      } else if (b == Blocks.DIORITE) {
         return 10;
      } else if (b == Blocks.ANDESITE) {
         return 11;
      } else if (b == Blocks.GRANITE) {
         return 12;
      } else if (b == Blocks.DIRT) {
         return 13;
      } else if (b == Blocks.CLAY) {
         return 14;
      } else {
         return b == Blocks.GRAVEL ? 15 : (byte)(s.isAir() ? 1 : 0);
      }
   }

   private static boolean vein(byte c) {
      return c >= 10;
   }

   private static boolean veinState(BlockState s) {
      return vein(code(s));
   }

   private static boolean filler(byte c) {
      return c == 3;
   }

   private static boolean carries(byte c) {
      return c == 3 || c == 4;
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         List<ChunkPos> corners = new ArrayList<>();
         List<Long> found = new ArrayList<>();
         this.areaRenderer.begin();
         if (mc.world == this.world) {
            int color = ColorUtil.replAlpha(16765471, Math.round(this.chunkAlpha.getValue()));

            for (VelocityDetector.Flag flag : this.flagged.values()) {
               if (keep(flag.cp)) {
                  ChunkPos corner = new ChunkPos(flag.cp.x - 1, flag.cp.z - 1);
                  corners.add(corner);
                  found.add(flag.foundAt);
                  List<ChunkPos> cells = new ArrayList<>(9);

                  for (int dx = 0; dx < 3; dx++) {
                     for (int dz = 0; dz < 3; dz++) {
                        cells.add(new ChunkPos(corner.x + dx, corner.z + dz));
                     }
                  }

                  this.areaRenderer.addCells("velocity:" + corner.toLong(), cells, 60.0, color, true);
               }
            }
         }

         this.areaRenderer.draw(event.getMatrixStack());
         if (!corners.isEmpty()) {
            long now = System.currentTimeMillis();
            double t = now / 1000.0;
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f m = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(GLOW_ALLOCATOR);
            VertexConsumer glow = immediate.getBuffer(ClientLayers.GLOW);
            int bright = ColorUtil.interpolateColor(16765471, 16777215, 0.4F);

            for (int k = 0; k < corners.size(); k++) {
               ChunkPos corner = corners.get(k);
               float grow = Math.min(1.0F, (float)(now - found.get(k)) / 900.0F);
               grow = 1.0F - (1.0F - grow) * (1.0F - grow) * (1.0F - grow);
               float cx = (float)(corner.getStartX() + 24.0 - cam.x);
               float cz = (float)(corner.getStartZ() + 24.0 - cam.z);
               float y = (float)(60.0 - cam.y) + 0.06F;
               double seed = (corner.x * 31 + corner.z * 17 & 1023) * 0.37;
               double spin = t * 0.35 + seed;

               for (int arm = 0; arm < 3; arm++) {
                  double start = spin + arm * Math.PI * 2.0 / 3.0;
                  softArm(glow, m, cx, cz, y, start, 20.0F * grow, 3.2F * grow, 16765471, 0.25F * grow);
                  softArm(glow, m, cx, cz, y + 0.01F, start, 19.0F * grow, 1.1F * grow, bright, 0.36F * grow);
               }

               softRing(glow, m, cx, cz, y, 21.5F * grow, 2.6F * grow, 16765471, 0.18F * grow);
               softDisc(glow, m, cx, cz, y + 0.02F, 9.0F * grow, 16765471, 0.22F * grow);
               softDisc(glow, m, cx, cz, y + 0.03F, 3.0F * grow, bright, 0.6F * grow);
            }

            immediate.draw(ClientLayers.GLOW);
            if (this.tracers.getValue()) {
               float tracerA = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue()))) / 255.0F;
               float r = 1.0F;
               float g = 0.8235294F;
               float b = 0.12156863F;
               EspRenderUtil.drawCustom(event.getMatrixStack(), (mat, fills, lines, camera) -> {
                  Vec3d o = EspRenderUtil.tracerOrigin(camera);

                  for (ChunkPos cornerx : corners) {
                     float cx = (float)(cornerx.getStartX() + 24.0 - camera.x);
                     float czx = (float)(cornerx.getStartZ() + 24.0 - camera.z);
                     lines.vertex(mat, (float)o.x, (float)o.y, (float)o.z).color(r, g, b, tracerA);
                     lines.vertex(mat, cx, (float)(60.0 - camera.y), czx).color(r, g, b, tracerA);
                  }
               });
            }
         }
      }
   }

   private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, int color, float alpha) {
      EspRenderUtil.vertex(vc, m, x, y, z, ColorUtil.replAlpha(color, Math.max(0, Math.min(255, Math.round(alpha * 255.0F)))));
   }

   private static void softArm(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, double start, float reach, float width, int color, float alpha) {
      if (!(reach <= 0.5F) && !(alpha <= 0.01F)) {
         int steps = 48;
         float[] px = new float[steps + 1];
         float[] pz = new float[steps + 1];
         float[] nx = new float[steps + 1];
         float[] nz = new float[steps + 1];
         float[] w = new float[steps + 1];
         float[] a = new float[steps + 1];

         for (int i = 0; i <= steps; i++) {
            float f = (float)i / steps;
            float radius = 1.5F + f * reach;
            double angle = start + f * 3.6;
            px[i] = cx + (float)Math.cos(angle) * radius;
            pz[i] = cz + (float)Math.sin(angle) * radius;
            nx[i] = (float)Math.cos(angle);
            nz[i] = (float)Math.sin(angle);
            w[i] = width * (0.35F + 0.65F * (1.0F - f));
            a[i] = alpha * Math.min(1.0F, 0.15F + f / 0.12F) * (1.0F - f * 0.6F);
            if (f > 0.62F) {
               a[i] *= (1.0F - f) / 0.38F;
            }
         }

         for (int ix = 0; ix < steps; ix++) {
            int j = ix + 1;
            v(vc, m, px[ix], y, pz[ix], color, a[ix]);
            v(vc, m, px[ix] + nx[ix] * w[ix], y, pz[ix] + nz[ix] * w[ix], color, 0.0F);
            v(vc, m, px[j] + nx[j] * w[j], y, pz[j] + nz[j] * w[j], color, 0.0F);
            v(vc, m, px[j], y, pz[j], color, a[j]);
            v(vc, m, px[ix], y, pz[ix], color, a[ix]);
            v(vc, m, px[j], y, pz[j], color, a[j]);
            v(vc, m, px[j] - nx[j] * w[j], y, pz[j] - nz[j] * w[j], color, 0.0F);
            v(vc, m, px[ix] - nx[ix] * w[ix], y, pz[ix] - nz[ix] * w[ix], color, 0.0F);
         }
      }
   }

   private static void softRing(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float radius, float width, int color, float alpha) {
      if (!(radius <= width) && !(alpha <= 0.01F)) {
         int seg = 64;
         float in = radius - width;
         float out = radius + width;

         for (int i = 0; i < seg; i++) {
            double a0 = (Math.PI * 2) * i / seg;
            double a1 = (Math.PI * 2) * (i + 1) / seg;
            float c0 = (float)Math.cos(a0);
            float s0 = (float)Math.sin(a0);
            float c1 = (float)Math.cos(a1);
            float s1 = (float)Math.sin(a1);
            v(vc, m, cx + c0 * in, y, cz + s0 * in, color, 0.0F);
            v(vc, m, cx + c0 * radius, y, cz + s0 * radius, color, alpha);
            v(vc, m, cx + c1 * radius, y, cz + s1 * radius, color, alpha);
            v(vc, m, cx + c1 * in, y, cz + s1 * in, color, 0.0F);
            v(vc, m, cx + c0 * radius, y, cz + s0 * radius, color, alpha);
            v(vc, m, cx + c0 * out, y, cz + s0 * out, color, 0.0F);
            v(vc, m, cx + c1 * out, y, cz + s1 * out, color, 0.0F);
            v(vc, m, cx + c1 * radius, y, cz + s1 * radius, color, alpha);
         }
      }
   }

   private static void softDisc(VertexConsumer vc, Matrix4f m, float cx, float cz, float y, float radius, int color, float alpha) {
      if (!(radius <= 0.0F) && !(alpha <= 0.01F)) {
         int seg = 32;

         for (int i = 0; i < seg; i++) {
            double a0 = (Math.PI * 2) * i / seg;
            double a1 = (Math.PI * 2) * (i + 1) / seg;
            v(vc, m, cx, y, cz, color, alpha);
            v(vc, m, cx + (float)Math.cos(a0) * radius, y, cz + (float)Math.sin(a0) * radius, color, 0.0F);
            v(vc, m, cx + (float)Math.cos(a1) * radius, y, cz + (float)Math.sin(a1) * radius, color, 0.0F);
            v(vc, m, cx, y, cz, color, alpha);
         }
      }
   }

   private record Flag(ChunkPos cp, BlockPos hit, String what, long foundAt) {
   }

   private record Result(int epoch, ChunkPos cp, BlockPos hit, String what, boolean unsure) {
   }

   private static final class Scan implements IMinecraft {
      private final byte[] grid = new byte[18000];
      private final WorldChunk[] around = new WorldChunk[9];
      private final int[] groupX = new int[4];
      private final int[] groupZ = new int[4];
      private int groupSize;
      private byte wall;
      private boolean guessed;
      private final int[] stackTop = new int[256];
      private final int[] stackShape = new int[256];
      private final int[] stackHeight = new int[256];
      private final byte[] stackWall = new byte[256];
      private final boolean[] stackGuessed = new boolean[256];
      private int need;
      private int tallest;
      private BlockPos bottom;
      private boolean unsure;
      private int startX;
      private int startZ;

      private byte g(int lx, int y, int lz) {
         int gy = y - -1;
         return lx >= -2 && lx < 18 && lz >= -2 && lz < 18 && gy >= 0 && gy < 45 ? this.grid[(gy * 20 + lz + 2) * 20 + lx + 2] : 0;
      }

      private static boolean mayHaveVeins(WorldChunk chunk) {
         ChunkSection[] sections = chunk.getSectionArray();
         int bottomY = chunk.getBottomY();

         for (int si = 0 - bottomY >> 4; si <= 42 - bottomY >> 4; si++) {
            if (si >= 0 && si < sections.length) {
               ChunkSection s = sections[si];
               if (s != null && !s.isEmpty() && s.hasAny(VelocityDetector::veinState)) {
                  return true;
               }
            }
         }

         return false;
      }

      private void fill(WorldChunk chunk) {
         ChunkPos cp = chunk.getPos();

         for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
               this.around[(dz + 1) * 3 + dx + 1] = dx == 0 && dz == 0
                  ? chunk
                  : mc.world.getChunkManager().getWorldChunk(cp.x + dx, cp.z + dz, false);
            }
         }

         int bottomY = chunk.getBottomY();

         for (int gy = 0; gy < 45; gy++) {
            int y = -1 + gy;
            int si = y - bottomY >> 4;

            for (int lz = -2; lz < 18; lz++) {
               int cz = lz < 0 ? 0 : (lz > 15 ? 2 : 1);

               for (int lx = -2; lx < 18; lx++) {
                  int cx = lx < 0 ? 0 : (lx > 15 ? 2 : 1);
                  WorldChunk c = this.around[cz * 3 + cx];
                  byte v;
                  if (c == null) {
                     v = 2;
                  } else if (si >= 0 && si < c.getSectionArray().length) {
                     ChunkSection s = c.getSectionArray()[si];
                     v = s != null && !s.isEmpty() ? VelocityDetector.code(s.getBlockState(lx & 15, y & 15, lz & 15)) : 1;
                  } else {
                     v = 0;
                  }

                  this.grid[(gy * 20 + lz + 2) * 20 + lx + 2] = v;
               }
            }
         }

         Arrays.fill(this.around, null);
      }

      VelocityDetector.Result scan(WorldChunk chunk, int need, boolean noHoles, int epoch) {
         ChunkPos cp = chunk.getPos();
         if (!mayHaveVeins(chunk)) {
            return new VelocityDetector.Result(epoch, cp, null, null, false);
         } else {
            this.fill(chunk);
            this.startX = cp.getStartX();
            this.startZ = cp.getStartZ();
            this.need = need;
            this.tallest = 0;
            this.bottom = null;
            this.unsure = false;
            Arrays.fill(this.stackTop, Integer.MIN_VALUE);

            for (int y = 0; y <= 42; y++) {
               for (int lz = 0; lz < 16; lz++) {
                  for (int lx = 0; lx < 16; lx++) {
                     if (VelocityDetector.filler(this.g(lx, y, lz)) && this.isArea(lx, y, lz)) {
                        this.stack(lx, y, lz);
                     }
                  }
               }
            }

            for (int i = 0; i < 256; i++) {
               this.keep(i);
            }

            BlockPos hit = this.tallest >= need ? this.bottom : null;
            String what = hit == null ? null : this.tallest + " block vein";
            if (hit != null && noHoles && this.hasOpenShaft()) {
               hit = null;
            }

            return new VelocityDetector.Result(epoch, cp, hit, what, hit == null && this.unsure);
         }
      }

      private byte seen(int x, int y, int z) {
         byte c = this.g(x, y, z);
         if (c != 2) {
            return c;
         } else {
            this.guessed = true;
            return this.wall == 0 ? 10 : this.wall;
         }
      }

      private boolean sameWall(byte c) {
         if (this.wall == 0) {
            this.wall = c;
         }

         return c == this.wall;
      }

      private boolean isArea(int x0, int y, int z0) {
         this.guessed = false;
         this.wall = 0;
         byte w = this.seen(x0 - 1, y, z0);
         if (VelocityDetector.vein(w) && this.sameWall(w)) {
            byte n = this.seen(x0, y, z0 - 1);
            if (VelocityDetector.vein(n) && this.sameWall(n)) {
               this.groupX[0] = x0;
               this.groupZ[0] = z0;
               int size = 1;
               int maxX = x0;
               int minZ = z0;
               int maxZ = z0;

               for (int i = 0; i < size; i++) {
                  for (int side = 0; side < 4; side++) {
                     int x = this.groupX[i] + VelocityDetector.SIDE_X[side];
                     int z = this.groupZ[i] + VelocityDetector.SIDE_Z[side];
                     if (!this.inGroup(x, z, size)) {
                        byte c = this.seen(x, y, z);
                        if (VelocityDetector.vein(c)) {
                           if (!this.sameWall(c)) {
                              return false;
                           }
                        } else {
                           if (!VelocityDetector.filler(c)) {
                              return false;
                           }

                           if (x < x0 || x == x0 && z < z0) {
                              return false;
                           }

                           maxX = Math.max(maxX, x);
                           minZ = Math.min(minZ, z);
                           maxZ = Math.max(maxZ, z);
                           if (maxX - x0 > 1 || maxZ - minZ > 1 || size == 4) {
                              return false;
                           }

                           this.groupX[size] = x;
                           this.groupZ[size] = z;
                           size++;
                        }
                     }
                  }
               }

               for (int i = 0; i < size; i++) {
                  for (int corner = 0; corner < 4; corner++) {
                     int x = this.groupX[i] + VelocityDetector.CORNER_X[corner];
                     int z = this.groupZ[i] + VelocityDetector.CORNER_Z[corner];
                     if (!this.inGroup(x, z, size)) {
                        byte c = this.seen(x, y, z);
                        if (!VelocityDetector.vein(c) || !this.sameWall(c)) {
                           return false;
                        }
                     }
                  }
               }

               for (int i = 0; i < size; i++) {
                  if (this.g(this.groupX[i], y + 1, this.groupZ[i]) == 1 || this.g(this.groupX[i], y - 1, this.groupZ[i]) == 1) {
                     return false;
                  }
               }

               this.groupSize = size;
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }

      private boolean inGroup(int x, int z, int size) {
         for (int i = 0; i < size; i++) {
            if (this.groupX[i] == x && this.groupZ[i] == z) {
               return true;
            }
         }

         return false;
      }

      private int shape(int x0, int z0) {
         int shape = 0;

         for (int i = 0; i < this.groupSize; i++) {
            shape |= 1 << (this.groupX[i] - x0) * 3 + this.groupZ[i] - z0 + 1;
         }

         return shape;
      }

      private void stack(int x, int y, int z) {
         int i = z << 4 | x;
         int shape = this.shape(x, z);
         boolean onTop = this.stackTop[i] == y - 1 && this.stackShape[i] == shape && this.stackWall[i] == this.wall;
         if (!onTop) {
            this.keep(i);
         }

         this.stackTop[i] = y;
         this.stackShape[i] = shape;
         this.stackWall[i] = this.wall;
         this.stackHeight[i] = onTop ? this.stackHeight[i] + 1 : 1;
         this.stackGuessed[i] = this.guessed || onTop && this.stackGuessed[i];
      }

      private void keep(int i) {
         int top = this.stackTop[i];
         int height = this.stackHeight[i];
         if (top != Integer.MIN_VALUE && height >= this.need) {
            this.stackTop[i] = Integer.MIN_VALUE;
            int shape = this.stackShape[i];
            int x = i & 15;
            int z = i >> 4;
            if (this.goesOn(x, top + 1, z, shape) && this.goesOn(x, top - height, z, shape)) {
               if (this.stackGuessed[i]) {
                  this.unsure = true;
               } else {
                  BlockPos lowest = new BlockPos(this.startX + x, top - height + 1, this.startZ + z);
                  if (height > this.tallest || height == this.tallest && this.bottom != null && lowest.getY() < this.bottom.getY()) {
                     this.tallest = height;
                     this.bottom = lowest;
                  }
               }
            }
         }
      }

      private boolean goesOn(int x0, int y, int z0, int shape) {
         for (int bit = 0; bit < 6; bit++) {
            if ((shape >> bit & 1) != 0) {
               byte c = this.g(x0 + bit / 3, y, z0 + bit % 3 - 1);
               if (c == 2) {
                  this.unsure = true;
                  return false;
               }

               if (!VelocityDetector.carries(c)) {
                  return false;
               }
            }
         }

         return true;
      }

      private boolean hasOpenShaft() {
         for (int y = 0; y <= 39; y++) {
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
