package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public final class ChunkAreaRenderer implements IMinecraft {
   private static final float FADE_SPEED = 3.2F;
   private static final float FADE_OUT_SPEED = 2.6F;
   private static final double GROW_RATE = 7.0;
   private static BufferAllocator allocator;
   private static RenderLayer layer;
   private static RenderLayer cellLayer;
   private final Map<Object, Animation> fades = new HashMap<>();
   private final Map<Object, ChunkAreaRenderer.Area> lastAreas = new HashMap<>();
   private final List<ChunkAreaRenderer.Area> areas = new ArrayList<>();
   private final Set<Object> present = new HashSet<>();
   private final Map<Object, ChunkAreaRenderer.Bounds> animatedTargets = new HashMap<>();
   private final Map<Object, ChunkAreaRenderer.Bounds> animatedCurrent = new HashMap<>();
   private long lastFrameNanos;

   private static RenderLayer layer() {
      if (layer == null) {
         allocator = new BufferAllocator(65536);
         RenderPipeline pipeline = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
               .withLocation(Identifier.of("client", "pipeline/chunk_area"))
               .withVertexShader(Identifier.of("client", "core/chunk_area"))
               .withFragmentShader(Identifier.of("client", "core/chunk_area"))
               .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, DrawMode.QUADS)
               .withCull(false)
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .withBlend(BlendFunction.TRANSLUCENT)
               .build()
         );
         layer = RenderLayer.of("goobaa_chunk_area", RenderSetup.builder(pipeline).expectedBufferSize(16384).build());
      }

      return layer;
   }

   private static RenderLayer cellLayer() {
      if (cellLayer == null) {
         layer();
         RenderPipeline pipeline = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
               .withLocation(Identifier.of("client", "pipeline/chunk_cell"))
               .withVertexShader(Identifier.of("client", "core/chunk_cell"))
               .withFragmentShader(Identifier.of("client", "core/chunk_cell"))
               .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, DrawMode.QUADS)
               .withCull(false)
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .withBlend(BlendFunction.TRANSLUCENT)
               .build()
         );
         cellLayer = RenderLayer.of("goobaa_chunk_cell", RenderSetup.builder(pipeline).expectedBufferSize(16384).build());
      }

      return cellLayer;
   }

   public void begin() {
      this.areas.clear();
      this.present.clear();
      this.animatedTargets.clear();
   }

   public void add(Object key, Box box, int color) {
      this.present.add(key);
      this.areas.add(new ChunkAreaRenderer.Area(key, box, color, -1, 0.0F, 0.0F, 1.0F, 1.0F));
   }

   public void addCells(Object owner, Collection<ChunkPos> cells, double y, int color) {
      this.addCells(owner, cells, y, color, false);
   }

   public void addCells(Object owner, Collection<ChunkPos> cells, double y, int color, boolean animated) {
      Set<ChunkPos> set = (Set<ChunkPos>)(cells instanceof Set<ChunkPos> s ? s : new HashSet<>(cells));
      double minX = Double.MAX_VALUE;
      double minZ = Double.MAX_VALUE;
      double maxX = -Double.MAX_VALUE;
      double maxZ = -Double.MAX_VALUE;

      for (ChunkPos cp : set) {
         int mask = 0;
         boolean l = !set.contains(new ChunkPos(cp.x - 1, cp.z));
         boolean r = !set.contains(new ChunkPos(cp.x + 1, cp.z));
         boolean n = !set.contains(new ChunkPos(cp.x, cp.z - 1));
         boolean sx = !set.contains(new ChunkPos(cp.x, cp.z + 1));
         if (l) {
            mask |= 1;
         }

         if (r) {
            mask |= 2;
         }

         if (n) {
            mask |= 4;
         }

         if (sx) {
            mask |= 8;
         }

         if (!set.contains(new ChunkPos(cp.x - 1, cp.z - 1))) {
            mask |= 16;
         }

         if (!set.contains(new ChunkPos(cp.x + 1, cp.z - 1))) {
            mask |= 32;
         }

         if (!set.contains(new ChunkPos(cp.x - 1, cp.z + 1))) {
            mask |= 64;
         }

         if (!set.contains(new ChunkPos(cp.x + 1, cp.z + 1))) {
            mask |= 128;
         }

         Object key = new ChunkAreaRenderer.CellKey(owner, cp, animated);
         this.present.add(key);
         Box box = new Box(cp.getStartX(), y, cp.getStartZ(), cp.getStartX() + 16.0, y + 0.05, cp.getStartZ() + 16.0);
         this.areas.add(new ChunkAreaRenderer.Area(key, box, color, mask, 0.0F, 0.0F, 1.0F, 1.0F));
         minX = Math.min(minX, box.minX);
         minZ = Math.min(minZ, box.minZ);
         maxX = Math.max(maxX, box.maxX);
         maxZ = Math.max(maxZ, box.maxZ);
      }

      if (animated && !set.isEmpty()) {
         this.animatedTargets.put(owner, new ChunkAreaRenderer.Bounds(minX, minZ, maxX, maxZ));
      }
   }

   public void draw(MatrixStack matrices) {
      if (mc.gameRenderer != null) {
         long nanos = System.nanoTime();
         double dt = this.lastFrameNanos == 0L ? 0.016 : Math.min(0.1, (nanos - this.lastFrameNanos) / 1.0E9);
         this.lastFrameNanos = nanos;
         this.updateOutlines(dt);

         for (ChunkAreaRenderer.Area area : this.areas) {
            this.lastAreas.put(area.key, area);
         }

         for (Entry<Object, ChunkAreaRenderer.Area> entry : this.lastAreas.entrySet()) {
            if (!this.present.contains(entry.getKey())) {
               this.areas.add(entry.getValue());
            }
         }

         List<ChunkAreaRenderer.Area> visible = new ArrayList<>();

         for (ChunkAreaRenderer.Area area : this.areas) {
            boolean active = this.present.contains(area.key);
            Animation fade = this.fades.computeIfAbsent(area.key, key -> new Animation().resetSmooth(0.0F));
            boolean animated = area.key instanceof ChunkAreaRenderer.CellKey cell && cell.animated;
            float speed = animated ? (active ? 6.0F : 2.6F) : 3.2F;
            float alpha = Math.max(0.0F, Math.min(1.0F, fade.smooth(active ? 1.0F : 0.0F, speed)));
            if (!(alpha <= 0.001F)) {
               float baseAlpha = (area.color >>> 24) / 255.0F;
               int color = ColorUtil.applyOpacity(area.color, alpha * baseAlpha);
               if (animated && !active) {
                  visible.add(new ChunkAreaRenderer.Area(area.key, area.box, color, area.mask, area.u0, area.v0, area.u1, area.v1));
               } else if (animated) {
                  ChunkAreaRenderer.Area clipped = this.clip(area, this.animatedCurrent.get(((ChunkAreaRenderer.CellKey)area.key).owner), color);
                  if (clipped != null) {
                     visible.add(clipped);
                  }
               } else {
                  visible.add(new ChunkAreaRenderer.Area(area.key, area.box, color, area.mask, area.u0, area.v0, area.u1, area.v1));
               }
            }
         }

         this.fades.entrySet().removeIf(entryx -> !this.present.contains(entryx.getKey()) && entryx.getValue().get() <= 0.001F);
         this.lastAreas.keySet().retainAll(this.fades.keySet());
         this.animatedCurrent
            .keySet()
            .removeIf(
               owner -> !this.animatedTargets.containsKey(owner)
                  && this.fades.keySet().stream().noneMatch(k -> k instanceof ChunkAreaRenderer.CellKey cell && cell.owner.equals(owner))
            );
         if (!visible.isEmpty()) {
            Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(allocator);
            this.emit(immediate, layer(), visible, false, camera, matrix);
            this.emit(immediate, cellLayer(), visible, true, camera, matrix);
         }
      }
   }

   private void updateOutlines(double dt) {
      double k = 1.0 - Math.exp(-7.0 * dt);

      for (Entry<Object, ChunkAreaRenderer.Bounds> e : this.animatedTargets.entrySet()) {
         ChunkAreaRenderer.Bounds target = e.getValue();
         ChunkAreaRenderer.Bounds current = this.animatedCurrent.get(e.getKey());
         if (current == null) {
            double cx = (target.minX + target.maxX) / 2.0;
            double cz = (target.minZ + target.maxZ) / 2.0;
            current = new ChunkAreaRenderer.Bounds(cx, cz, cx, cz);
            this.animatedCurrent.put(e.getKey(), current);
         }

         current.minX = current.minX + (target.minX - current.minX) * k;
         current.minZ = current.minZ + (target.minZ - current.minZ) * k;
         current.maxX = current.maxX + (target.maxX - current.maxX) * k;
         current.maxZ = current.maxZ + (target.maxZ - current.maxZ) * k;
      }
   }

   private ChunkAreaRenderer.Area clip(ChunkAreaRenderer.Area area, ChunkAreaRenderer.Bounds bounds, int color) {
      Box b = area.box;
      if (bounds == null) {
         return null;
      } else {
         double minX = Math.max(b.minX, bounds.minX);
         double maxX = Math.min(b.maxX, bounds.maxX);
         double minZ = Math.max(b.minZ, bounds.minZ);
         double maxZ = Math.min(b.maxZ, bounds.maxZ);
         if (!(maxX - minX <= 0.01) && !(maxZ - minZ <= 0.01)) {
            double w = b.getLengthX();
            double d = b.getLengthZ();
            float u0 = (float)((minX - b.minX) / w);
            float u1 = (float)((maxX - b.minX) / w);
            float v0 = (float)((minZ - b.minZ) / d);
            float v1 = (float)((maxZ - b.minZ) / d);
            return new ChunkAreaRenderer.Area(area.key, new Box(minX, b.minY, minZ, maxX, b.maxY, maxZ), color, area.mask, u0, v0, u1, v1);
         } else {
            return null;
         }
      }
   }

   private void emit(Immediate immediate, RenderLayer renderLayer, List<ChunkAreaRenderer.Area> visible, boolean cells, Vec3d camera, Matrix4f matrix) {
      VertexConsumer consumer = null;

      for (ChunkAreaRenderer.Area areax : visible) {
         if (areax.mask >= 0 == cells) {
            if (consumer == null) {
               consumer = immediate.getBuffer(renderLayer);
            }

            Box box = areax.box.offset(-camera.x, -camera.y, -camera.z);
            int a = cells ? 16 : (int)Math.round(areax.box.getLengthX());
            int b = cells ? areax.mask : (int)Math.round(areax.box.getLengthZ());
            float y = (float)box.maxY;
            consumer.vertex(matrix, (float)box.minX, y, (float)box.minZ)
               .texture(areax.u0, areax.v0)
               .color(areax.color)
               .light(a, b);
            consumer.vertex(matrix, (float)box.minX, y, (float)box.maxZ)
               .texture(areax.u0, areax.v1)
               .color(areax.color)
               .light(a, b);
            consumer.vertex(matrix, (float)box.maxX, y, (float)box.maxZ)
               .texture(areax.u1, areax.v1)
               .color(areax.color)
               .light(a, b);
            consumer.vertex(matrix, (float)box.maxX, y, (float)box.minZ)
               .texture(areax.u1, areax.v0)
               .color(areax.color)
               .light(a, b);
         }
      }

      if (consumer != null) {
         immediate.draw(renderLayer);
      }
   }

   @Environment(EnvType.CLIENT)
   private record Area(Object key, Box box, int color, int mask, float u0, float v0, float u1, float v1) {
   }

   private static final class Bounds {
      double minX;
      double minZ;
      double maxX;
      double maxZ;

      Bounds(double minX, double minZ, double maxX, double maxZ) {
         this.minX = minX;
         this.minZ = minZ;
         this.maxX = maxX;
         this.maxZ = maxZ;
      }

      double size() {
         return Math.max(0.0, this.maxX - this.minX) * Math.max(0.0, this.maxZ - this.minZ);
      }
   }

   @Environment(EnvType.CLIENT)
   private record CellKey(Object owner, ChunkPos pos, boolean animated) {
   }
}
