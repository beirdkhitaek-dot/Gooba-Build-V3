package ru.avdeeeeeva.module.impl.donut;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.ClientLayers;

@ModuleInfo(
   name = "Direction Finder",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "Points you to the direction where to fly to after doing relog method"
)
@Environment(EnvType.CLIENT)
public class PrimeChunkFinder extends Module {
   private static final int UPDATES_NEEDED = 5;
   private static final double TARGET_Y = 64.0;
   private static final int GREEN = 2883418;
   private static final int CORE = 13172690;
   public final BooleanSetting arrows = new BooleanSetting(this, "Arrows", true);
   public final BooleanSetting showArea = new BooleanSetting(this, "Show Area", true);
   public final BooleanSetting speedDisplay = new BooleanSetting(this, "Speed Display", true);
   private final Map<ChunkPos, Integer> updates = new ConcurrentHashMap<>();
   private final Map<ChunkPos, Long> candidates = new ConcurrentHashMap<>();
   private final Set<ChunkPos> excluded = ConcurrentHashMap.newKeySet();
   private final Map<ChunkPos, Vec3d> highlights = new ConcurrentHashMap<>();
   private ClientWorld world;

   @Override
   protected void onEnable() {
      this.clear();
      this.world = mc.world;
   }

   @Override
   protected void onDisable() {
      this.clear();
   }

   private void clear() {
      this.updates.clear();
      this.candidates.clear();
      this.excluded.clear();
      this.highlights.clear();
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend() && event.getPacket() instanceof LightUpdateS2CPacket packet) {
         ChunkPos var4 = new ChunkPos(packet.getChunkX(), packet.getChunkZ());
         if (!this.excluded.contains(var4) && this.updates.merge(var4, 1, Integer::sum) >= 5) {
            this.candidates.putIfAbsent(var4, System.currentTimeMillis());
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != this.world) {
         this.world = mc.world;
         this.clear();
      }

      if (mc.player != null) {
         Vec3d v = mc.player.getVelocity();
         double speed = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
         if (this.speedDisplay.getValue() && speed > 10.0) {
            mc.player.sendMessage(Text.literal(String.format("Speed: %.2f bps", speed) + (speed > 18.0 ? "          §cSlow down!" : "")), true);
         }

         if (!(mc.player.getY() <= 30.0) && !this.candidates.isEmpty()) {
            long now = System.currentTimeMillis();
            Iterator<Entry<ChunkPos, Long>> it = this.candidates.entrySet().iterator();

            while (it.hasNext()) {
               Entry<ChunkPos, Long> entry = it.next();
               if (now - entry.getValue() >= 1000L) {
                  it.remove();
                  ChunkPos pos = entry.getKey();
                  if (this.excluded.add(pos)) {
                     ChunkPos marked = new ChunkPos(
                        pos.x + ThreadLocalRandom.current().nextInt(-1, 2), pos.z + ThreadLocalRandom.current().nextInt(-1, 2)
                     );
                     this.highlights.put(marked, mc.player.getEntityPos().add(0.0, 1.0, 0.0));
                     NotificationManager.post(
                        "Direction Finder", "X: " + (marked.x * 16 + 8) + " Z: " + (marked.z * 16 + 8), "A", -16711936, 2500L
                     );

                     for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                           ChunkPos n = new ChunkPos(pos.x + dx, pos.z + dz);
                           this.excluded.add(n);
                           this.candidates.remove(n);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onRender(EventRender3D event) {
      if (mc.world != null && mc.player != null && !this.highlights.isEmpty()) {
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         int pcx = mc.player.getBlockX() >> 4;
         int pcz = mc.player.getBlockZ() >> 4;
         Matrix4f m = event.getMatrixStack().peek().getPositionMatrix();
         Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
         VertexConsumer vc = immediate.getBuffer(ClientLayers.GLOW);
         float time = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;

         for (Entry<ChunkPos, Vec3d> e : this.highlights.entrySet()) {
            ChunkPos pos = e.getKey();
            if (Math.abs(pos.x - pcx) <= 50 && Math.abs(pos.z - pcz) <= 50) {
               if (this.showArea.getValue()) {
                  this.plate(vc, m, cam, pos);
               }

               if (this.arrows.getValue()) {
                  this.arrow(vc, m, cam, e.getValue(), new Vec3d(pos.x * 16 + 8, 64.0, pos.z * 16 + 8), time);
               }
            }
         }

         immediate.draw(ClientLayers.GLOW);
      }
   }

   private void plate(VertexConsumer vc, Matrix4f m, Vec3d cam, ChunkPos pos) {
      float x0 = (float)((pos.x - 1) * 16 - cam.x);
      float x1 = x0 + 48.0F;
      float z0 = (float)((pos.z - 1) * 16 - cam.z);
      float z1 = z0 + 48.0F;
      float y = (float)(63.05 - cam.y);
      quad(vc, m, x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, 2883418, 0.1F);
      float r = 0.35F;
      quad(vc, m, x0, y, z0, x1, y, z0, x1, y, z0 + r, x0, y, z0 + r, 2883418, 0.55F);
      quad(vc, m, x0, y, z1 - r, x1, y, z1 - r, x1, y, z1, x0, y, z1, 2883418, 0.55F);
      quad(vc, m, x0, y, z0, x0 + r, y, z0, x0 + r, y, z1, x0, y, z1, 2883418, 0.55F);
      quad(vc, m, x1 - r, y, z0, x1, y, z0, x1, y, z1, x1 - r, y, z1, 2883418, 0.55F);
   }

   private void arrow(VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d from, Vec3d to, float time) {
      double dist = from.distanceTo(to);
      if (!(dist < 2.0)) {
         double lift = Math.max(6.0, Math.min(60.0, dist * 0.22));
         Vec3d ctrl = from.add(to).multiply(0.5).add(0.0, lift, 0.0);
         int steps = 56;
         double head = Math.min(6.0, Math.max(2.5, dist * 0.05));
         double shaftEnd = 1.0 - Math.min(0.3, head / Math.max(1.0, dist * 1.15));
         Vec3d[] pts = new Vec3d[steps + 1];

         for (int i = 0; i <= steps; i++) {
            pts[i] = bezier(from, ctrl, to, shaftEnd * i / steps);
         }

         float[][] shells = new float[][]{{2.2F, 0.07F}, {1.0F, 0.16F}, {0.42F, 0.38F}, {0.14F, 0.95F}};

         for (int s = 0; s < shells.length; s++) {
            int color = s == shells.length - 1 ? 13172690 : 2883418;

            for (int i = 0; i < steps; i++) {
               Vec3d a = pts[i];
               Vec3d b = pts[i + 1];
               float ta = (float)i / steps;
               float tb = (float)(i + 1) / steps;
               float wa = widthAt(a, cam, shells[s][0]);
               float wb = widthAt(b, cam, shells[s][0]);
               float aa = shells[s][1] * pulse(ta, time);
               float ab = shells[s][1] * pulse(tb, time);
               Vec3d side = side(a, b, cam);
               ribbon(vc, m, cam, a, b, side, wa, wb, color, aa, ab);
            }
         }

         Vec3d base = pts[steps];
         Vec3d dir = to.subtract(base);
         if (!(dir.lengthSquared() < 1.0E-6)) {
            Vec3d side = side(base, to, cam);

            for (int s = 0; s < shells.length; s++) {
               int color = s == shells.length - 1 ? 13172690 : 2883418;
               float spread = widthAt(base, cam, 1.0F) * (1.4F + shells[s][0] * 0.9F);
               float alpha = shells[s][1] * pulse(1.0F, time) * 1.2F;
               Vec3d l = base.add(side.multiply(spread));
               Vec3d r = base.subtract(side.multiply(spread));
               Vec3d tip = to.add(dir.normalize().multiply(shells[s][0] * 0.35));
               quad(
                  vc,
                  m,
                  (float)(l.x - cam.x),
                  (float)(l.y - cam.y),
                  (float)(l.z - cam.z),
                  (float)(tip.x - cam.x),
                  (float)(tip.y - cam.y),
                  (float)(tip.z - cam.z),
                  (float)(tip.x - cam.x),
                  (float)(tip.y - cam.y),
                  (float)(tip.z - cam.z),
                  (float)(r.x - cam.x),
                  (float)(r.y - cam.y),
                  (float)(r.z - cam.z),
                  color,
                  Math.min(1.0F, alpha)
               );
            }
         }
      }
   }

   private static Vec3d bezier(Vec3d p0, Vec3d p1, Vec3d p2, double t) {
      double u = 1.0 - t;
      return p0.multiply(u * u).add(p1.multiply(2.0 * u * t)).add(p2.multiply(t * t));
   }

   private static float widthAt(Vec3d p, Vec3d cam, float base) {
      return base * (float)(0.25 + p.distanceTo(cam) / 55.0);
   }

   private static float pulse(float t, float time) {
      float wave = (float)Math.sin((t * 9.0F - time * 3.2F) * Math.PI);
      return 0.72F + 0.28F * Math.max(0.0F, wave) + 0.15F * t;
   }

   private static Vec3d side(Vec3d a, Vec3d b, Vec3d cam) {
      Vec3d t = b.subtract(a);
      Vec3d toCam = cam.subtract(a);
      Vec3d s = t.crossProduct(toCam);
      double len = s.length();
      return len < 1.0E-6 ? new Vec3d(0.0, 1.0, 0.0) : s.multiply(1.0 / len);
   }

   private static void ribbon(
      VertexConsumer vc, Matrix4f m, Vec3d cam, Vec3d a, Vec3d b, Vec3d side, float wa, float wb, int color, float aa, float ab
   ) {
      float r = (color >> 16 & 0xFF) / 255.0F;
      float g = (color >> 8 & 0xFF) / 255.0F;
      float bl = (color & 0xFF) / 255.0F;
      vc.vertex(
            m,
            (float)(a.x + side.x * wa - cam.x),
            (float)(a.y + side.y * wa - cam.y),
            (float)(a.z + side.z * wa - cam.z)
         )
         .color(r, g, bl, aa);
      vc.vertex(
            m,
            (float)(b.x + side.x * wb - cam.x),
            (float)(b.y + side.y * wb - cam.y),
            (float)(b.z + side.z * wb - cam.z)
         )
         .color(r, g, bl, ab);
      vc.vertex(
            m,
            (float)(b.x - side.x * wb - cam.x),
            (float)(b.y - side.y * wb - cam.y),
            (float)(b.z - side.z * wb - cam.z)
         )
         .color(r, g, bl, ab);
      vc.vertex(
            m,
            (float)(a.x - side.x * wa - cam.x),
            (float)(a.y - side.y * wa - cam.y),
            (float)(a.z - side.z * wa - cam.z)
         )
         .color(r, g, bl, aa);
   }

   private static void quad(
      VertexConsumer vc,
      Matrix4f m,
      float x0,
      float y0,
      float z0,
      float x1,
      float y1,
      float z1,
      float x2,
      float y2,
      float z2,
      float x3,
      float y3,
      float z3,
      int color,
      float alpha
   ) {
      float r = (color >> 16 & 0xFF) / 255.0F;
      float g = (color >> 8 & 0xFF) / 255.0F;
      float b = (color & 0xFF) / 255.0F;
      vc.vertex(m, x0, y0, z0).color(r, g, b, alpha);
      vc.vertex(m, x1, y1, z1).color(r, g, b, alpha);
      vc.vertex(m, x2, y2, z2).color(r, g, b, alpha);
      vc.vertex(m, x3, y3, z3).color(r, g, b, alpha);
   }
}
