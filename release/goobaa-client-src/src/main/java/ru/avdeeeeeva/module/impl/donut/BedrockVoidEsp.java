package ru.avdeeeeeva.module.impl.donut;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.registry.RegistryKey;
import net.minecraft.client.world.ClientWorld;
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
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Bedrock Void ESP",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Finds enclosed gaps in the overworld and nether bedrock layers"
)
@Environment(EnvType.CLIENT)
public class BedrockVoidEsp extends Module {
   private static final int[] OVERWORLD_LEVELS = new int[]{-64, -63, -62, -61, -60};
   private static final int[] NETHER_LEVELS = new int[]{0, 1, 2, 3, 4, 123, 124, 125, 126, 127};
   private static final int MAX_GROUP = 200;
   public final SliderSetting minimumSize = new SliderSetting(this, "Minimum Void Size", 2.0F, 1.0F, 50.0F, 1.0F);
   public final ModeSetting renderMode = new ModeSetting(this, "Render Mode", "Box", "Outline", "Both");
   public final ColorSetting color = new ColorSetting(this, "Color", 15750480);
   public final SliderSetting alpha = new SliderSetting(this, "Alpha", 100.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", false);
   public final BooleanSetting chatFeedback = new BooleanSetting(this, "Chat Notification", true);
   public final BooleanSetting hudNotification = new BooleanSetting(this, "HUD Notification", true);
   private final Set<BlockPos> voidBlocks = new HashSet<>();
   private final Map<Long, Set<BlockPos>> voidsByChunk = new HashMap<>();
   private final Set<BlockPos> announced = new HashSet<>();
   private final ArrayDeque<Long> scanQueue = new ArrayDeque<>();
   private final Set<Long> queued = new HashSet<>();
   private final Set<Long> scanned = new HashSet<>();
   private ClientWorld world;
   private int ticks;
   private ClientWorld levelsWorld;
   private int[] levelsCache = new int[0];
   private final ArrayDeque<Long> urgent = new ArrayDeque<>();
   private final Set<Long> urgentSet = new HashSet<>();
   private final boolean[] solid = new boolean[NETHER_LEVELS.length * 256];
   private final int[] groupOf = new int[NETHER_LEVELS.length * 256];
   private final int[] stack = new int[NETHER_LEVELS.length * 256];
   private final int[] members = new int[NETHER_LEVELS.length * 256];
   private final Mutable probe = new Mutable();
   private boolean geomDirty = true;
   private float[] fillGeom = new float[0];
   private float[] lineGeom = new float[0];
   private double anchorX;
   private double anchorY;
   private double anchorZ;

   @Override
   protected void onEnable() {
      this.reset();
      this.world = mc.world;
      this.enqueueLoaded();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   private void reset() {
      this.voidBlocks.clear();
      this.geomDirty = true;
      this.voidsByChunk.clear();
      this.announced.clear();
      this.scanQueue.clear();
      this.queued.clear();
      this.scanned.clear();
      this.urgent.clear();
      this.urgentSet.clear();
      this.levelsWorld = null;
      this.ticks = 0;
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend() && event.getPacket() instanceof ChunkDataS2CPacket packet) {
         int x = packet.getChunkX();
         int z = packet.getChunkZ();
         mc.execute(() -> this.enqueueFirst(x, z));
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         if (mc.world != this.world) {
            this.reset();
            this.world = mc.world;
         }

         this.ticks++;
         if (this.ticks % 20 == 1) {
            this.enqueueLoaded();
         }

         long deadline = System.nanoTime() + 1500000L;

         while ((!this.urgent.isEmpty() || !this.scanQueue.isEmpty()) && System.nanoTime() < deadline) {
            this.scanNext();
         }

         if (this.ticks % 40 == 0) {
            this.pruneUnloaded();
         }
      } else {
         this.reset();
      }
   }

   private int[] levels() {
      if (mc.world != this.levelsWorld) {
         this.levelsWorld = mc.world;
         RegistryKey<World> key = mc.world.getRegistryKey();
         this.levelsCache = key == World.OVERWORLD ? OVERWORLD_LEVELS : (key == World.NETHER ? NETHER_LEVELS : new int[0]);
      }

      return this.levelsCache;
   }

   private void enqueueLoaded() {
      ChunkPos center = mc.player.getChunkPos();
      int r = Math.max(2, mc.options.getClampedViewDistance()) + 1;
      List<long[]> list = new ArrayList<>();

      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            int cx = center.x + dx;
            int cz = center.z + dz;
            if (mc.world.getChunkManager().getWorldChunk(cx, cz, false) != null) {
               list.add(new long[]{Math.max(Math.abs(dx), Math.abs(dz)), cx, cz});
            }
         }
      }

      list.sort((a, b) -> Long.compare(a[0], b[0]));

      for (long[] c : list) {
         this.enqueue((int)c[1], (int)c[2]);
      }
   }

   private void enqueue(int x, int z) {
      long key = ChunkPos.toLong(x, z);
      if (!this.scanned.contains(key) && this.queued.add(key)) {
         this.scanQueue.offer(key);
      }
   }

   private void scanNext() {
      Long key = this.urgent.poll();
      if (key != null) {
         this.urgentSet.remove(key);
      } else {
         key = this.scanQueue.poll();
         if (key == null) {
            return;
         }

         this.queued.remove(key);
         if (this.scanned.contains(key)) {
            return;
         }
      }

      this.scanned.add(key);
      int cx = ChunkPos.getPackedX(key);
      int cz = ChunkPos.getPackedZ(key);
      WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz, false);
      if (chunk == null) {
         this.removeChunk(key);
      } else {
         this.scanChunk(chunk, key);
      }
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      if (mc.world != null && this.world == mc.world) {
         int y = event.getPos().getY();
         int[] levels = this.levels();
         if (levels.length != 0 && y >= levels[0] - 1 && y <= levels[levels.length - 1] + 1) {
            boolean near = false;

            for (int level : levels) {
               if (Math.abs(level - y) <= 1) {
                  near = true;
                  break;
               }
            }

            if (near) {
               int cx = event.getPos().getX() >> 4;
               int cz = event.getPos().getZ() >> 4;
               int lx = event.getPos().getX() & 15;
               int lz = event.getPos().getZ() & 15;
               this.enqueueFirst(cx, cz);
               if (lx == 0) {
                  this.enqueueFirst(cx - 1, cz);
               }

               if (lx == 15) {
                  this.enqueueFirst(cx + 1, cz);
               }

               if (lz == 0) {
                  this.enqueueFirst(cx, cz - 1);
               }

               if (lz == 15) {
                  this.enqueueFirst(cx, cz + 1);
               }
            }
         }
      }
   }

   private void enqueueFirst(int x, int z) {
      long key = ChunkPos.toLong(x, z);
      this.scanned.remove(key);
      if (this.urgentSet.add(key)) {
         this.urgent.addLast(key);
      }
   }

   private static int layer(int[] levels, int y) {
      for (int i = 0; i < levels.length; i++) {
         if (levels[i] == y) {
            return i;
         }
      }

      return -1;
   }

   private static boolean isBedrock(WorldChunk chunk, int lx, int y, int lz) {
      int si = y - chunk.getBottomY() >> 4;
      ChunkSection[] sections = chunk.getSectionArray();
      if (si >= 0 && si < sections.length) {
         ChunkSection s = sections[si];
         return s != null && !s.isEmpty() && s.getBlockState(lx, y & 15, lz).isOf(Blocks.BEDROCK);
      } else {
         return false;
      }
   }

   private void scanChunk(WorldChunk chunk, long key) {
      Set<BlockPos> old = this.voidsByChunk.remove(key);
      if (old != null && this.voidBlocks.removeAll(old)) {
         this.geomDirty = true;
      }

      int[] levels = this.levels();
      if (levels.length != 0) {
         int cells = levels.length * 256;

         for (int li = 0; li < levels.length; li++) {
            int y = levels[li];

            for (int lz = 0; lz < 16; lz++) {
               for (int lx = 0; lx < 16; lx++) {
                  this.solid[li << 8 | lz << 4 | lx] = isBedrock(chunk, lx, y, lz);
               }
            }
         }

         Arrays.fill(this.groupOf, 0, cells, 0);
         Set<BlockPos> found = new HashSet<>();
         int min = Math.round(this.minimumSize.getValue());
         int sx = chunk.getPos().getStartX();
         int sz = chunk.getPos().getStartZ();
         int group = 0;

         for (int start = 0; start < cells; start++) {
            if (!this.solid[start] && this.groupOf[start] == 0) {
               group++;
               int size = 0;
               int top = 0;
               boolean sealed = true;
               this.groupOf[start] = group;
               this.stack[top++] = start;

               while (top > 0) {
                  int c = this.stack[--top];
                  this.members[size++] = c;
                  int li = c >> 8;
                  int lz = c >> 4 & 15;
                  int lx = c & 15;
                  int y = levels[li];

                  for (int d = 0; d < 6; d++) {
                     int nx = lx;
                     int nz = lz;
                     int ny = y;
                     switch (d) {
                        case 0:
                           nx = lx - 1;
                           break;
                        case 1:
                           nx = lx + 1;
                           break;
                        case 2:
                           nz = lz - 1;
                           break;
                        case 3:
                           nz = lz + 1;
                           break;
                        case 4:
                           ny = y - 1;
                           break;
                        default:
                           ny = y + 1;
                     }

                     int nl = layer(levels, ny);
                     if (nx >= 0 && nx <= 15 && nz >= 0 && nz <= 15 && nl >= 0) {
                        int n = nl << 8 | nz << 4 | nx;
                        if (!this.solid[n] && this.groupOf[n] == 0) {
                           this.groupOf[n] = group;
                           this.stack[top++] = n;
                        }
                     } else if (sealed && !mc.world.getBlockState(this.probe.set(sx + nx, ny, sz + nz)).isOf(Blocks.BEDROCK)) {
                        sealed = false;
                     }
                  }
               }

               if (sealed && size <= 200 && size >= min) {
                  BlockPos first = null;

                  for (int i = 0; i < size; i++) {
                     int c = this.members[i];
                     BlockPos p = new BlockPos(sx + (c & 15), levels[c >> 8], sz + (c >> 4 & 15));
                     if (first == null) {
                        first = p;
                     }

                     found.add(p);
                  }

                  if (this.announced.add(first) && mc.player != null) {
                     String where = first.getX() + ", " + first.getY() + ", " + first.getZ();
                     if (this.chatFeedback.getValue()) {
                        mc.player.sendMessage(Text.literal("§d[Bedrock Void ESP] §fVoid found: " + size + " blocks at " + where), false);
                     }

                     if (this.hudNotification.getValue()) {
                        NotificationManager.post("Bedrock Void", size + " blocks at " + where, "B", -1026736, 3000L);
                     }
                  }
               }
            }
         }

         if (!found.isEmpty()) {
            this.voidsByChunk.put(key, Set.copyOf(found));
         }

         if (this.voidBlocks.addAll(found)) {
            this.geomDirty = true;
         }

         this.announced.retainAll(this.voidBlocks);
      }
   }

   private void pruneUnloaded() {
      for (Long key : new ArrayList<>(this.voidsByChunk.keySet())) {
         if (mc.world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key), false) == null) {
            this.removeChunk(key);
         }
      }
   }

   private void removeChunk(long key) {
      Set<BlockPos> old = this.voidsByChunk.remove(key);
      if (old != null && this.voidBlocks.removeAll(old)) {
         this.geomDirty = true;
      }

      this.scanned.remove(key);
      this.queued.remove(key);
   }

   @EventHandler
   public void onRender(EventRender3D event) {
      if (mc.world != null && !this.voidBlocks.isEmpty()) {
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         Matrix4f m = event.getMatrixStack().peek().getPositionMatrix();
         Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
         int rgb = this.color.getValue() & 16777215;
         int a = Math.round(this.alpha.getValue());
         boolean fill = !this.renderMode.is("Outline") && a > 0;
         boolean outline = !this.renderMode.is("Box");
         int lineRgb = Math.min(255, (rgb >> 16 & 0xFF) + 15) << 16 | Math.min(255, (rgb >> 8 & 0xFF) + 15) << 8 | Math.min(255, (rgb & 0xFF) + 15);
         int lineColor = Math.max(160, a) << 24 | lineRgb;
         boolean tracer = this.tracers.getValue();
         if (this.geomDirty) {
            this.buildGeometry();
         }

         float[] fillGeom = this.fillGeom;
         float[] lineGeom = this.lineGeom;
         EspRenderUtil.drawCustom(
            event.getMatrixStack(),
            (mat, fills, lines, camera) -> {
               float r = (rgb >> 16 & 0xFF) / 255.0F;
               float g = (rgb >> 8 & 0xFF) / 255.0F;
               float b = (rgb & 0xFF) / 255.0F;
               float al = a / 255.0F;
               float lr = (lineRgb >> 16 & 0xFF) / 255.0F;
               float lg = (lineRgb >> 8 & 0xFF) / 255.0F;
               float lb = (lineRgb & 0xFF) / 255.0F;
               float la = (lineColor >>> 24) / 255.0F;
               float ox = (float)(this.anchorX - camera.x);
               float oy = (float)(this.anchorY - camera.y);
               float oz = (float)(this.anchorZ - camera.z);
               if (fill) {
                  for (int i = 0; i < fillGeom.length; i += 3) {
                     fills.vertex(mat, fillGeom[i] + ox, fillGeom[i + 1] + oy, fillGeom[i + 2] + oz).color(r, g, b, al);
                  }
               }

               if (outline) {
                  for (int i = 0; i < lineGeom.length; i += 3) {
                     lines.vertex(mat, lineGeom[i] + ox, lineGeom[i + 1] + oy, lineGeom[i + 2] + oz).color(lr, lg, lb, la);
                  }
               }

               if (tracer) {
                  Vec3d origin = EspRenderUtil.tracerOrigin(camera);

                  for (BlockPos p : this.voidBlocks) {
                     lines.vertex(mat, (float)origin.x, (float)origin.y, (float)origin.z).color(lr, lg, lb, la);
                     lines.vertex(
                           mat,
                           (float)(p.getX() + 0.5 - camera.x),
                           (float)(p.getY() + 0.5 - camera.y),
                           (float)(p.getZ() + 0.5 - camera.z)
                        )
                        .color(lr, lg, lb, la);
                  }
               }
            }
         );
      }
   }

   private static float[][] faceCorners(Vec3d cam, BlockPos p, Direction f) {
      double e = 0.002;
      double x0 = p.getX() - e - cam.x;
      double y0 = p.getY() - e - cam.y;
      double z0 = p.getZ() - e - cam.z;
      double x1 = p.getX() + 1 + e - cam.x;
      double y1 = p.getY() + 1 + e - cam.y;
      double z1 = p.getZ() + 1 + e - cam.z;

      return switch (f) {
         case DOWN -> new float[][]{
            {(float)x0, (float)y0, (float)z0}, {(float)x1, (float)y0, (float)z0}, {(float)x1, (float)y0, (float)z1}, {(float)x0, (float)y0, (float)z1}
         };
         case UP -> new float[][]{
            {(float)x0, (float)y1, (float)z0}, {(float)x0, (float)y1, (float)z1}, {(float)x1, (float)y1, (float)z1}, {(float)x1, (float)y1, (float)z0}
         };
         case NORTH -> new float[][]{
            {(float)x0, (float)y0, (float)z0}, {(float)x0, (float)y1, (float)z0}, {(float)x1, (float)y1, (float)z0}, {(float)x1, (float)y0, (float)z0}
         };
         case SOUTH -> new float[][]{
            {(float)x0, (float)y0, (float)z1}, {(float)x1, (float)y0, (float)z1}, {(float)x1, (float)y1, (float)z1}, {(float)x0, (float)y1, (float)z1}
         };
         case WEST -> new float[][]{
            {(float)x0, (float)y0, (float)z0}, {(float)x0, (float)y0, (float)z1}, {(float)x0, (float)y1, (float)z1}, {(float)x0, (float)y1, (float)z0}
         };
         case EAST -> new float[][]{
            {(float)x1, (float)y0, (float)z0}, {(float)x1, (float)y1, (float)z0}, {(float)x1, (float)y1, (float)z1}, {(float)x1, (float)y0, (float)z1}
         };
         default -> throw new MatchException(null, null);
      };
   }

   private void buildGeometry() {
      this.geomDirty = false;
      FloatArrayList fills = new FloatArrayList();
      FloatArrayList lines = new FloatArrayList();
      BlockPos first = this.voidBlocks.isEmpty() ? BlockPos.ORIGIN : this.voidBlocks.iterator().next();
      this.anchorX = first.getX();
      this.anchorY = first.getY();
      this.anchorZ = first.getZ();
      Vec3d anchor = new Vec3d(this.anchorX, this.anchorY, this.anchorZ);

      for (BlockPos p : this.voidBlocks) {
         for (Direction f : Direction.values()) {
            if (!this.voidBlocks.contains(p.offset(f))) {
               float[][] c = faceCorners(anchor, p, f);

               for (float[] v : c) {
                  fills.addElements(fills.size(), v, 0, 3);
               }

               for (int i = 0; i < 4; i++) {
                  float[] v0 = c[i];
                  float[] v1 = c[(i + 1) % 4];
                  double mx = (v0[0] + v1[0]) * 0.5 + anchor.x - (p.getX() + 0.5);
                  double my = (v0[1] + v1[1]) * 0.5 + anchor.y - (p.getY() + 0.5);
                  double mz = (v0[2] + v1[2]) * 0.5 + anchor.z - (p.getZ() + 0.5);
                  mx -= f.getOffsetX() * 0.5;
                  my -= f.getOffsetY() * 0.5;
                  mz -= f.getOffsetZ() * 0.5;
                  BlockPos n = p.add((int)Math.round(mx * 2.0), (int)Math.round(my * 2.0), (int)Math.round(mz * 2.0));
                  if (!this.voidBlocks.contains(n) || this.voidBlocks.contains(n.offset(f))) {
                     lines.addElements(lines.size(), v0, 0, 3);
                     lines.addElements(lines.size(), v1, 0, 3);
                  }
               }
            }
         }
      }

      this.fillGeom = fills.toFloatArray();
      this.lineGeom = lines.toFloatArray();
   }

   private static void edges(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
      float[][] c = new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
      int[][] e = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

      for (int[] edge : e) {
         vc.vertex(m, c[edge[0]][0], c[edge[0]][1], c[edge[0]][2]).color(r, g, b, a);
         vc.vertex(m, c[edge[1]][0], c[edge[1]][1], c[edge[1]][2]).color(r, g, b, a);
      }
   }

   private static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
      quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
      quad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
      quad(vc, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);
      quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
      quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
      quad(vc, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, a);
   }

   private static void quad(
      VertexConsumer vc,
      Matrix4f m,
      float ax,
      float ay,
      float az,
      float bx,
      float by,
      float bz,
      float cx,
      float cy,
      float cz,
      float dx,
      float dy,
      float dz,
      float r,
      float g,
      float b,
      float a
   ) {
      vc.vertex(m, ax, ay, az).color(r, g, b, a);
      vc.vertex(m, bx, by, bz).color(r, g, b, a);
      vc.vertex(m, cx, cy, cz).color(r, g, b, a);
      vc.vertex(m, dx, dy, dz).color(r, g, b, a);
   }
}
