package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ClientLayers;
import ru.avdeeeeeva.utils.render.TrailsPipeline;

@ModuleInfo(
   name = "Trails",
   desc = "Leaves a shader or classic ribbon trail behind players",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class Trails extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Shader", "Default");
   public final MultiBooleanSetting type = new MultiBooleanSetting(this, "Targets", new BooleanSetting("Self", true), new BooleanSetting("Friends", false));
   public final SliderSetting duration = new SliderSetting(this, "Life Time", 1.8F, 0.4F, 4.0F, 0.1F);
   public final SliderSetting trailHeight = new SliderSetting(this, "Height", 1.5F, 0.2F, 2.5F, 0.1F);
   public final SliderSetting opacity = new SliderSetting(this, "Opacity", 0.6F, 0.1F, 1.0F, 0.05F);
   public final BooleanSetting useCustomColor = new BooleanSetting(this, "Custom Color", false);
   public final ColorSetting colorStart = new ColorSetting(this, "Start", new Color(0, 166, 255).getRGB()).setVisible(() -> this.useCustomColor.getValue());
   public final ColorSetting colorEnd = new ColorSetting(this, "End", new Color(255, 0, 229).getRGB()).setVisible(() -> this.useCustomColor.getValue());
   public final SliderSetting glowIntensity = new SliderSetting(this, "Glow", 1.4F, 0.2F, 3.5F, 0.1F).setVisible(() -> this.mode.is("Shader"));
   public final SliderSetting distortionStrength = new SliderSetting(this, "Distortion", 0.08F, 0.0F, 0.3F, 0.01F).setVisible(() -> this.mode.is("Shader"));
   public final BooleanSetting firstPerson = new BooleanSetting(this, "First Person", true);
   private static final float NEAR_PLANE = 0.05F;
   private final Map<UUID, List<Trails.Point>> trails = new ConcurrentHashMap<>();
   private final Map<UUID, Trails.Point> heads = new ConcurrentHashMap<>();
   private final TrailsPipeline pipeline = new TrailsPipeline();
   private BufferAllocator allocator;
   private Immediate imm;
   private long startMillis = -1L;
   private static final int SHADER_POINTS = 64;

   @Override
   protected void onDisable() {
      this.trails.clear();
      this.heads.clear();
      this.startMillis = -1L;
      if (this.allocator != null) {
         this.allocator.close();
         this.allocator = null;
         this.imm = null;
      }
   }

   @EventHandler(
      priority = 500
   )
   public void onRender(EventRender3D e) {
      if (mc.player != null && mc.world != null) {
         this.var40();
         if (this.mode.is("Default")) {
            this.var41(e.getMatrixStack());
         } else {
            this.var42();
         }
      }
   }

   private void var40() {
      long now = System.currentTimeMillis();
      float maxAge = this.duration.getValue() * 1000.0F;
      float tickDelta = mc.getRenderTickCounter().getTickProgress(true);

      for (PlayerEntity player : mc.world.getPlayers()) {
         boolean isLocal = player == mc.player;
         boolean hidden = isLocal && !this.type.getValue("Self")
            || !isLocal && (!this.type.getValue("Friends") || !Client.get().friendManager().isFriend(player.getGameProfile().name()))
            || isLocal && mc.options.getPerspective().isFirstPerson() && !this.firstPerson.getValue();
         if (hidden) {
            this.trails.remove(player.getUuid());
            this.heads.remove(player.getUuid());
         } else {
            List<Trails.Point> points = this.trails.computeIfAbsent(player.getUuid(), k -> new CopyOnWriteArrayList<>());
            Vec3d currentPos = player.getLerpedPos(tickDelta).add(0.0, 0.05, 0.0);
            if (points.isEmpty() || points.get(points.size() - 1).pos.distanceTo(currentPos) > 0.04) {
               points.add(new Trails.Point(currentPos, now));
            }

            points.removeIf(px -> (float)(now - px.time) > maxAge);

            for (Trails.Point p : points) {
               p.cachedAge = MathHelper.clamp((float)(now - p.time) / maxAge, 0.0F, 1.0F);
            }

            this.heads.put(player.getUuid(), new Trails.Point(currentPos, now));
         }
      }

      this.trails.entrySet().removeIf(en -> en.getValue().isEmpty());
      this.heads.keySet().removeIf(id -> !this.trails.containsKey(id));
   }

   private List<Trails.Point> withHead(Entry<UUID, List<Trails.Point>> entry) {
      List<Trails.Point> points = new ArrayList<>(entry.getValue());
      Trails.Point head = this.heads.get(entry.getKey());
      if (head != null && !points.isEmpty() && points.get(points.size() - 1).pos.distanceTo(head.pos) > 0.001) {
         points.add(head);
      }

      return points;
   }

   private void var41(MatrixStack ms) {
      if (!this.trails.isEmpty()) {
         if (this.allocator == null) {
            this.allocator = new BufferAllocator(1048576);
            this.imm = VertexConsumerProvider.immediate(this.allocator);
         }

         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         VertexConsumer buf = this.imm.getBuffer(ClientLayers.FILL);
         ms.push();
         ms.translate(-cam.x, -cam.y, -cam.z);
         Matrix4f mat = ms.peek().getPositionMatrix();

         for (Entry<UUID, List<Trails.Point>> entry : this.trails.entrySet()) {
            List<Trails.Point> points = this.withHead(entry);
            if (points.size() >= 2) {
               Vec3d head = points.get(points.size() - 1).pos;

               for (int i = 0; i < points.size() - 1; i++) {
                  Trails.Point p1 = points.get(i);
                  Trails.Point p2 = points.get(i + 1);
                  int c1 = fadeNear(this.var44(p1.cachedAge), p1.pos, head);
                  int c2 = fadeNear(this.var44(p2.cachedAge), p2.pos, head);
                  this.var43(buf, mat, p1.pos, p2.pos, this.trailHeight.getValue(), c1, c2);
               }
            }
         }

         ms.pop();
         this.imm.draw();
      }
   }

   private void var42() {
      if (!this.trails.isEmpty()) {
         if (this.startMillis < 0L) {
            this.startMillis = System.currentTimeMillis();
         }

         Framebuffer fb = mc.getFramebuffer();
         if (fb != null) {
            GpuTextureView colorView = fb.getColorAttachmentView();
            GpuTextureView depthView = fb.getDepthAttachmentView();
            if (colorView != null && depthView != null) {
               int fw = fb.textureWidth;
               int fh = fb.textureHeight;
               if (fw > 0 && fh > 0) {
                  float timeSeconds = (float)(System.currentTimeMillis() - this.startMillis) / 1000.0F;
                  Camera cam = mc.gameRenderer.getCamera();
                  Vec3d camPosVec = cam.getCameraPos();
                  Vector3f camPos = new Vector3f((float)camPosVec.x, (float)camPosVec.y, (float)camPosVec.z);
                  float dynamicFov = ((Integer)mc.options.getFov().getValue()).floatValue();

                  try {
                     dynamicFov = mc.gameRenderer.getFov(cam, mc.getRenderTickCounter().getTickProgress(true), true);
                  } catch (Throwable var23) {
                  }

                  float fovRad = (float)Math.toRadians(dynamicFov);
                  float aspect = (float)fw / fh;
                  float farPlane = mc.gameRenderer.getFarPlaneDistance();
                  Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, 0.05F, farPlane);
                  Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation()).invert();
                  Matrix4f invProj = new Matrix4f(projMatrix).invert();
                  Matrix4f invView = new Matrix4f(viewMatrix).invert();
                  int cStart = this.useCustomColor.getValue() ? this.colorStart.getValue() : ColorUtil.getClientColor1(0);
                  int cEnd = this.useCustomColor.getValue() ? this.colorEnd.getValue() : ColorUtil.getClientColor1(180);
                  List<Trails.Point> renderPoints = new ArrayList<>();

                  for (Entry<UUID, List<Trails.Point>> entry : this.trails.entrySet()) {
                     renderPoints.addAll(this.withHead(entry));
                  }

                  renderPoints = spread(renderPoints, 64);
                  if (renderPoints.size() >= 2) {
                     this.pipeline
                        .render(
                           colorView,
                           colorView,
                           depthView,
                           fw,
                           fh,
                           timeSeconds,
                           renderPoints,
                           this.distortionStrength.getValue(),
                           this.glowIntensity.getValue(),
                           this.trailHeight.getValue(),
                           this.opacity.getValue(),
                           cStart,
                           cEnd,
                           projMatrix,
                           viewMatrix,
                           invProj,
                           invView,
                           camPos
                        );
                  }
               }
            }
         }
      }
   }

   private static List<Trails.Point> spread(List<Trails.Point> points, int max) {
      int n = points.size();
      if (n <= max) {
         return points;
      } else {
         List<Trails.Point> out = new ArrayList<>(max);

         for (int i = 0; i < max; i++) {
            out.add(points.get((int)Math.round((double)(i * (n - 1)) / (max - 1))));
         }

         return out;
      }
   }

   private void var43(VertexConsumer buf, Matrix4f mat, Vec3d p1, Vec3d p2, float h, int c1, int c2) {
      int r1 = c1 >> 16 & 0xFF;
      int g1 = c1 >> 8 & 0xFF;
      int b1 = c1 & 0xFF;
      int a1 = c1 >>> 24;
      int r2 = c2 >> 16 & 0xFF;
      int g2 = c2 >> 8 & 0xFF;
      int b2 = c2 & 0xFF;
      int a2 = c2 >>> 24;
      buf.vertex(mat, (float)p1.x, (float)p1.y, (float)p1.z).color(r1, g1, b1, a1);
      buf.vertex(mat, (float)p2.x, (float)p2.y, (float)p2.z).color(r2, g2, b2, a2);
      buf.vertex(mat, (float)p2.x, (float)p2.y + h, (float)p2.z).color(r2, g2, b2, a2);
      buf.vertex(mat, (float)p1.x, (float)p1.y + h, (float)p1.z).color(r1, g1, b1, a1);
      buf.vertex(mat, (float)p1.x, (float)p1.y + h, (float)p1.z).color(r1, g1, b1, a1);
      buf.vertex(mat, (float)p2.x, (float)p2.y + h, (float)p2.z).color(r2, g2, b2, a2);
      buf.vertex(mat, (float)p2.x, (float)p2.y, (float)p2.z).color(r2, g2, b2, a2);
      buf.vertex(mat, (float)p1.x, (float)p1.y, (float)p1.z).color(r1, g1, b1, a1);
   }

   private static int fadeNear(int color, Vec3d at, Vec3d head) {
      double dx = at.x - head.x;
      double dz = at.z - head.z;
      double k = MathHelper.clamp((Math.sqrt(dx * dx + dz * dz) - 0.35) / 0.6, 0.0, 1.0);
      k = k * k * (3.0 - 2.0 * k);
      return ColorUtil.replAlpha(color, (int)Math.round((color >>> 24) * k));
   }

   private int var44(float age) {
      int base;
      if (this.useCustomColor.getValue()) {
         base = ColorUtil.interpolateColor2(this.colorStart.getValue(), this.colorEnd.getValue(), age);
      } else {
         base = ColorUtil.getClientColor1((int)(age * 180.0F));
      }

      float alphaFactor = (1.0F - age) * this.opacity.getValue();
      int alpha = MathHelper.clamp((int)(alphaFactor * 255.0F), 0, 255);
      return ColorUtil.replAlpha(base, alpha);
   }

   @Environment(EnvType.CLIENT)
   public class Point implements TrailsPipeline.PointData {
      private final Vec3d pos;
      private final long time;
      private float cachedAge = 0.0F;

      public Point(Vec3d pos, long time) {
         this.pos = pos;
         this.time = time;
      }

      @Override
      public Vector3f var33() {
         return new Vector3f((float)this.pos.x, (float)this.pos.y, (float)this.pos.z);
      }

      @Override
      public float var34() {
         return this.cachedAge;
      }
   }
}
