package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Projection;
import ru.avdeeeeeva.utils.render.ItemRender;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Fonts;

@ModuleInfo(
   name = "Trajectories",
   desc = "Shows the path, item icon, and impact point of pearls, arrows, and tridents",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class Trajectories extends Module {
   private static final int MAX_STEPS = 200;
   public final MultiBooleanSetting items = new MultiBooleanSetting(
      this, "Items", BooleanSetting.of("ender pearl", true), BooleanSetting.of("Arrows", true), BooleanSetting.of("Trident", true)
   );
   public final BooleanSetting fromHand = new BooleanSetting(this, "Held Projectile", true);
   public final BooleanSetting flying = new BooleanSetting(this, "Flying projectiles", true);
   public final BooleanSetting showLine = new BooleanSetting(this, "Trajectory line", true);
   public final BooleanSetting glow = new BooleanSetting(this, "Glow line", false).setVisible(() -> this.showLine.getValue());
   public final BooleanSetting showIcon = new BooleanSetting(this, "Item icon", true);
   public final BooleanSetting showTime = new BooleanSetting(this, "Time to Impact", true);
   public final SliderSetting lineWidth = new SliderSetting(this, "Line thickness", 2.0F, 1.0F, 5.0F, 0.5F).setVisible(() -> this.showLine.getValue());
   public final SliderSetting indicatorSize = new SliderSetting(this, "Impact Marker Size", 0.5F, 0.1F, 2.0F, 0.1F);
   private static final int HELD_KEY = 0;
   private final BufferAllocator allocator = new BufferAllocator(131072);
   private final Map<Integer, Trajectories.SmoothedState> smoothed = new LinkedHashMap<>();
   private final List<Trajectories.SmoothedState> renderStates = new ArrayList<>();
   private long lastFrameNs = 0L;
   private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "trajectories_line"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "trajectories_fill"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LINE_LAYER = RenderLayer.of(
      "trajectories_line", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(16384).build()
   );
   private static final RenderLayer FILL_LAYER = RenderLayer.of(
      "trajectories_fill", RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(4096).build()
   );
   private static final RenderPipeline RIBBON_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "trajectories_ribbon"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.TRANSLUCENT)
         .build()
   );
   private static final RenderLayer RIBBON_LAYER = RenderLayer.of(
      "trajectories_ribbon", RenderSetup.builder(RIBBON_PIPELINE).expectedBufferSize(32768).build()
   );
   private static final RenderPipeline GLOW_RIBBON_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "trajectories_glow_ribbon"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer GLOW_RIBBON_LAYER = RenderLayer.of(
      "trajectories_glow_ribbon", RenderSetup.builder(GLOW_RIBBON_PIPELINE).expectedBufferSize(32768).build()
   );

   @Override
   protected void onDisable() {
      this.smoothed.clear();
      this.renderStates.clear();
      this.lastFrameNs = 0L;
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (mc.player != null && mc.world != null) {
         float partial = e.getTickDelta();
         long now = System.nanoTime();
         float dt = this.lastFrameNs == 0L ? 0.05F : Math.min(0.1F, (float)(now - this.lastFrameNs) / 1.0E9F);
         this.lastFrameNs = now;
         this.updateSmoothedPredictions(partial, dt);
         if (!this.renderStates.isEmpty()) {
            MatrixStack stack = e.getMatrixStack();
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f matrix = stack.peek().getPositionMatrix();
            Immediate immediate = VertexConsumerProvider.immediate(this.allocator);
            if (this.showLine.getValue()) {
               List<Trajectories.RibbonData> ribbons = new ArrayList<>(this.renderStates.size());

               for (Trajectories.SmoothedState state : this.renderStates) {
                  Trajectories.RibbonData data = this.buildRibbon(state, cam);
                  if (data != null) {
                     ribbons.add(data);
                  }
               }

               if (this.glow.getValue()) {
                  VertexConsumer glowBuf = immediate.getBuffer(GLOW_RIBBON_LAYER);

                  for (Trajectories.RibbonData data : ribbons) {
                     emitGlowRibbon(glowBuf, matrix, data);
                  }
               }

               VertexConsumer ribbonBuf = immediate.getBuffer(RIBBON_LAYER);

               for (Trajectories.RibbonData data : ribbons) {
                  emitRibbon(ribbonBuf, matrix, data);
               }
            }

            VertexConsumer fill = immediate.getBuffer(FILL_LAYER);

            for (Trajectories.SmoothedState statex : this.renderStates) {
               this.drawLandingMarkerFill(fill, matrix, cam, statex);
            }

            VertexConsumer lines = immediate.getBuffer(LINE_LAYER);

            for (Trajectories.SmoothedState statex : this.renderStates) {
               this.drawLandingMarkerLines(lines, matrix, cam, statex);
            }

            immediate.draw();
         }
      }
   }

   @EventHandler
   public void onDisplay(EventDisplay e) {
      if (mc.player != null && !this.renderStates.isEmpty() && (this.showIcon.getValue() || this.showTime.getValue())) {
         for (Trajectories.SmoothedState state : this.renderStates) {
            Vec3d screen = Projection.worldSpaceToScreenSpace(state.impact.add(0.0, 0.25, 0.0));
            if (!(screen.z <= 0.0) && !(screen.z >= 1.0)) {
               float centerX = (float)screen.x;
               float centerY = (float)screen.y;
               float iconSize = 10.0F;
               float boxSize = iconSize + 4.0F;
               if (this.showIcon.getValue() && !state.icon.isEmpty()) {
                  RenderUtil.Render2D.rect(centerX - boxSize / 2.0F, centerY - boxSize / 2.0F, boxSize, boxSize, ColorUtil.getColor(11, 11, 11, 140), 4.0F);
                  ItemRender.drawItemWithContext(e.getDrawContext(), state.icon, centerX - iconSize / 2.0F, centerY - iconSize / 2.0F, iconSize / 16.0F, 1.0F);
               }

               if (this.showTime.getValue()) {
                  String text = String.format(Locale.ROOT, "%.1fs", state.ticks / 20.0F);
                  float fontSize = 6.0F;
                  float textWidth = Fonts.sf_regular.getWidth(text, fontSize) + 6.0F;
                  float textX = centerX - textWidth / 2.0F;
                  float textY = centerY + boxSize / 2.0F + 2.0F;
                  RenderUtil.Render2D.rect(textX, textY, textWidth, fontSize + 3.0F, ColorUtil.getColor(0, 0, 0, 128), 3.0F);
                  Fonts.sf_regular.draw(text, textX + 3.0F, textY + 1.5F, fontSize, ColorUtil.getColor(255));
               }
            }
         }
      }
   }

   private void updateSmoothedPredictions(float partial, float dt) {
      for (Trajectories.SmoothedState state : this.smoothed.values()) {
         state.active = false;
      }

      if (this.fromHand.getValue()) {
         this.collectFromHand(partial, dt);
      }

      if (this.flying.getValue()) {
         this.collectFlying(partial, dt);
      }

      this.smoothed.entrySet().removeIf(entry -> !entry.getValue().active);
      this.renderStates.clear();
      this.renderStates.addAll(this.smoothed.values());
   }

   private void pushRaw(int key, Trajectories.Prediction raw, float dt) {
      if (raw != null) {
         Trajectories.SmoothedState state = this.smoothed.get(key);
         if (state == null) {
            state = Trajectories.SmoothedState.from(raw);
            this.smoothed.put(key, state);
         } else {
            state.blendToward(raw, dt, raw.icon().isOf(Items.ENDER_PEARL) ? 18.0F : 100.0F);
         }

         state.active = true;
      }
   }

   private void collectFromHand(float partial, float dt) {
      ItemStack main = mc.player.getMainHandStack();
      ItemStack off = mc.player.getOffHandStack();
      if (this.items.getValue("ender pearl")) {
         if (main.isOf(Items.ENDER_PEARL)) {
            this.pushRaw(0, this.simulateThrow(main, partial, 1.5, 0.03, false), dt);
         } else if (off.isOf(Items.ENDER_PEARL)) {
            this.pushRaw(0, this.simulateThrow(off, partial, 1.5, 0.03, true), dt);
         }
      }

      if (this.items.getValue("Arrows")) {
         if (mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == Items.BOW) {
            float pull = BowItem.getPullProgress(mc.player.getItemUseTime());
            if (pull >= 0.1F) {
               boolean offHand = mc.player.getActiveHand() == Hand.OFF_HAND;
               this.pushRaw(0, this.simulateThrow(new ItemStack(Items.ARROW), partial, pull * 3.0, 0.05, offHand), dt);
            }
         } else {
            ItemStack crossbow = null;
            boolean crossbowOffHand = false;
            if (main.isOf(Items.CROSSBOW)) {
               crossbow = main;
            } else if (off.isOf(Items.CROSSBOW)) {
               crossbow = off;
               crossbowOffHand = true;
            }

            if (crossbow != null && isCrossbowCharged(crossbow)) {
               this.pushRaw(0, this.simulateThrow(this.getCrossbowProjectile(crossbow), partial, 3.15, 0.05, crossbowOffHand), dt);
            }
         }
      }

      if (this.items.getValue("Trident") && mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == Items.TRIDENT) {
         int useTime = mc.player.getItemUseTime();
         if (useTime > 0) {
            float force = Math.min(useTime / 10.0F, 1.0F);
            if (force < 0.1F) {
               force = 0.1F;
            }

            boolean offHand = mc.player.getActiveHand() == Hand.OFF_HAND;
            this.pushRaw(0, this.simulateThrow(new ItemStack(Items.TRIDENT), partial, 2.5 * force, 0.05, offHand), dt);
         }
      }
   }

   private ItemStack getCrossbowProjectile(ItemStack crossbow) {
      ChargedProjectilesComponent charged = (ChargedProjectilesComponent)crossbow.get(DataComponentTypes.CHARGED_PROJECTILES);
      return charged != null && !charged.getProjectiles().isEmpty() ? (ItemStack)charged.getProjectiles().getFirst() : new ItemStack(Items.ARROW);
   }

   private void collectFlying(float partial, float dt) {
      for (Entity entity : mc.world.getEntities()) {
         if (!(entity.getVelocity().lengthSquared() < 4.0E-4)) {
            double gravity;
            ItemStack icon;
            if (entity instanceof EnderPearlEntity) {
               if (!this.items.getValue("ender pearl")) {
                  continue;
               }

               gravity = 0.03;
               icon = new ItemStack(Items.ENDER_PEARL);
            } else if (entity instanceof TridentEntity trident) {
               if (!this.items.getValue("Trident") || trident.isOnGround() || trident.isNoClip()) {
                  continue;
               }

               gravity = 0.05;
               icon = new ItemStack(Items.TRIDENT);
            } else {
               if (!(entity instanceof ArrowEntity) && !(entity instanceof PersistentProjectileEntity)
                  || !this.items.getValue("Arrows")
                  || entity instanceof ArrowEntity arrow && arrow.isOnGround()) {
                  continue;
               }

               gravity = 0.05;
               icon = new ItemStack(Items.ARROW);
            }

            Vec3d pos = entity.getLerpedPos(partial);
            Vec3d vel = entity.getVelocity();
            Entity owner = entity instanceof ProjectileEntity projectile ? projectile.getOwner() : null;
            this.pushRaw(entity.getId(), this.simulate(pos, vel, gravity, entity, owner, icon), dt);
         }
      }
   }

   private Trajectories.Prediction simulateThrow(ItemStack icon, float partial, double speed, double gravity, boolean offHand) {
      float yaw = mc.player.getYaw(partial);
      float pitch = mc.player.getPitch(partial);
      double dx = -MathHelper.sin(yaw * (float) (Math.PI / 180.0)) * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
      double dy = -MathHelper.sin(pitch * (float) (Math.PI / 180.0));
      double dz = MathHelper.cos(yaw * (float) (Math.PI / 180.0)) * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
      Vec3d velocity = new Vec3d(dx, dy, dz).normalize().multiply(speed);
      Vec3d playerVel = mc.player.getVelocity();
      velocity = velocity.add(playerVel.x, mc.player.isOnGround() ? 0.0 : playerVel.y, playerVel.z);
      Vec3d lerped = mc.player.getLerpedPos(partial);
      double eyeY = lerped.y + mc.player.getStandingEyeHeight();
      Vec3d start = new Vec3d(lerped.x, eyeY, lerped.z).add(new Vec3d(dx, dy, dz).normalize().multiply(0.2));
      Trajectories.Prediction prediction = this.simulate(start, velocity, gravity, mc.player, mc.player, icon);
      if (prediction == null) {
         return null;
      } else {
         Vec3d forward = new Vec3d(dx, dy, dz).normalize();
         Vec3d right = Vec3d.fromPolar(0.0F, yaw + 90.0F);
         if (offHand) {
            right = right.multiply(-1.0);
         }

         Vec3d handOffset = right.multiply(0.32).add(0.0, -0.18, 0.0).add(forward.multiply(0.25));
         List<Vec3d> points = prediction.points;
         int blend = Math.min(10, points.size());

         for (int i = 0; i < blend; i++) {
            float w = 1.0F - (float)i / blend;
            w *= w;
            points.set(i, points.get(i).add(handOffset.multiply(w)));
         }

         return prediction;
      }
   }

   private Trajectories.Prediction simulate(Vec3d pos, Vec3d vel, double gravity, Entity ignore, Entity owner, ItemStack icon) {
      List<Vec3d> points = new ArrayList<>(128);
      points.add(pos);
      double step = 0.25;
      double drag = Math.pow(0.99, step);
      double stepGravity = gravity * step;

      for (int tick = 0; tick < 200; tick++) {
         for (int sub = 0; sub < 4; sub++) {
            Vec3d next = pos.add(vel.multiply(step));
            HitResult blockHit = mc.world.raycast(new RaycastContext(pos, next, ShapeType.COLLIDER, FluidHandling.NONE, ignore));
            Vec3d segmentEnd = blockHit.getType() == Type.BLOCK ? ((BlockHitResult)blockHit).getPos() : next;
            Entity hitEntity = null;
            Vec3d entityImpact = null;
            double closest = Double.MAX_VALUE;
            Box sweep = new Box(pos, segmentEnd).expand(0.25);

            for (Entity ent : mc.world
               .getOtherEntities(ignore, sweep, other -> other instanceof LivingEntity && other.isAlive() && other != owner && !other.isSpectator())) {
               Vec3d clip = (Vec3d)ent.getBoundingBox().expand(0.25).raycast(pos, segmentEnd).orElse(null);
               if (clip != null) {
                  double dist = clip.squaredDistanceTo(pos);
                  if (dist < closest) {
                     closest = dist;
                     hitEntity = ent;
                     entityImpact = clip;
                  }
               }
            }

            if (hitEntity != null) {
               points.add(entityImpact);
               return new Trajectories.Prediction(densify(points), entityImpact, tick + 1, hitEntity, icon);
            }

            if (blockHit.getType() == Type.BLOCK) {
               points.add(segmentEnd);
               return new Trajectories.Prediction(densify(points), segmentEnd, tick + 1, null, icon);
            }

            points.add(next);
            pos = next;
            vel = vel.multiply(drag).subtract(0.0, stepGravity, 0.0);
            if (next.y < mc.world.getBottomY() - 16) {
               return null;
            }
         }
      }

      return null;
   }

   private static List<Vec3d> densify(List<Vec3d> points) {
      if (points.size() < 2) {
         return points;
      } else {
         List<Vec3d> out = new ArrayList<>(points.size() * 2);
         out.add(points.getFirst());

         for (int i = 0; i + 1 < points.size(); i++) {
            Vec3d a = points.get(i);
            Vec3d b = points.get(i + 1);
            out.add(a.lerp(b, 0.33));
            out.add(a.lerp(b, 0.66));
            out.add(b);
         }

         return out;
      }
   }

   private Trajectories.RibbonData buildRibbon(Trajectories.SmoothedState state, Vec3d cam) {
      List<Vec3d> points = state.points;
      int start = 0;

      while (points.size() - start > 2 && points.get(start).squaredDistanceTo(cam) < 0.16) {
         start++;
      }

      int n = points.size() - start;
      if (n < 2) {
         return null;
      } else {
         boolean livingHit = state.hitEntity instanceof LivingEntity;
         int baseColor = livingHit ? ColorUtil.getColor(64, 255, 64, 255) : ColorUtil.fade(1);
         Trajectories.RibbonData data = new Trajectories.RibbonData();
         data.cr = channel(baseColor, 16);
         data.cg = channel(baseColor, 8);
         data.cb = channel(baseColor, 0);
         data.rel = new Vec3d[n];
         data.side = new Vec3d[n];
         data.alpha = new float[n];
         data.halfW = new float[n];
         double tanHalfFov = Math.tan(Math.toRadians(((Integer)mc.options.getFov().getValue()).floatValue()) / 2.0);
         double pxToWorld = 2.0 * tanHalfFov / Math.max(1, mc.getWindow().getFramebufferHeight());
         float widthPx = this.lineWidth.getValue();

         for (int i = 0; i < n; i++) {
            data.rel[i] = points.get(start + i).subtract(cam);
         }

         double dist = 0.0;
         Vec3d prevSide = new Vec3d(0.0, 1.0, 0.0);

         for (int i = 0; i < n; i++) {
            Vec3d tangent = data.rel[Math.min(i + 1, n - 1)].subtract(data.rel[Math.max(i - 1, 0)]);
            Vec3d s = tangent.crossProduct(data.rel[i]);
            if (s.lengthSquared() < 1.0E-8) {
               s = prevSide;
            } else {
               s = s.normalize();
            }

            prevSide = s;
            data.side[i] = s;
            data.halfW[i] = (float)(0.5 * widthPx * data.rel[i].length() * pxToWorld);
            if (i > 0) {
               dist += points.get(start + i).distanceTo(points.get(start + i - 1));
            }

            data.alpha[i] = (float)MathHelper.clamp((dist - 0.1) / 0.55, 0.0, 1.0);
         }

         return data;
      }
   }

   private static void emitRibbon(VertexConsumer buf, Matrix4f m, Trajectories.RibbonData d) {
      int n = d.rel.length;

      for (int i = 0; i < n - 1; i++) {
         int a1 = (int)(d.alpha[i] * 255.0F);
         int a2 = (int)(d.alpha[i + 1] * 255.0F);
         if (a1 > 0 || a2 > 0) {
            float t1 = (float)i / (n - 1);
            float t2 = (float)(i + 1) / (n - 1);
            int r1 = lighten(d.cr, t1);
            int g1 = lighten(d.cg, t1);
            int b1 = lighten(d.cb, t1);
            int r2 = lighten(d.cr, t2);
            int g2 = lighten(d.cg, t2);
            int b2 = lighten(d.cb, t2);
            Vec3d c1 = d.rel[i];
            Vec3d c2 = d.rel[i + 1];
            Vec3d o1 = d.side[i].multiply(d.halfW[i]);
            Vec3d o2 = d.side[i + 1].multiply(d.halfW[i + 1]);
            Vec3d i1 = o1.multiply(0.7);
            Vec3d i2 = o2.multiply(0.7);
            vtx(buf, m, c1.subtract(i1), r1, g1, b1, a1);
            vtx(buf, m, c2.subtract(i2), r2, g2, b2, a2);
            vtx(buf, m, c2.add(i2), r2, g2, b2, a2);
            vtx(buf, m, c1.add(i1), r1, g1, b1, a1);
            vtx(buf, m, c1.add(i1), r1, g1, b1, a1);
            vtx(buf, m, c2.add(i2), r2, g2, b2, a2);
            vtx(buf, m, c2.add(o2), r2, g2, b2, 0);
            vtx(buf, m, c1.add(o1), r1, g1, b1, 0);
            vtx(buf, m, c1.subtract(i1), r1, g1, b1, a1);
            vtx(buf, m, c2.subtract(i2), r2, g2, b2, a2);
            vtx(buf, m, c2.subtract(o2), r2, g2, b2, 0);
            vtx(buf, m, c1.subtract(o1), r1, g1, b1, 0);
         }
      }
   }

   private static void emitGlowRibbon(VertexConsumer buf, Matrix4f m, Trajectories.RibbonData d) {
      int n = d.rel.length;

      for (int i = 0; i < n - 1; i++) {
         int a1 = (int)(d.alpha[i] * 0.3F * 255.0F);
         int a2 = (int)(d.alpha[i + 1] * 0.3F * 255.0F);
         if (a1 > 0 || a2 > 0) {
            Vec3d c1 = d.rel[i];
            Vec3d c2 = d.rel[i + 1];
            Vec3d o1 = d.side[i].multiply(d.halfW[i] * 3.0F);
            Vec3d o2 = d.side[i + 1].multiply(d.halfW[i + 1] * 3.0F);
            vtx(buf, m, c1, d.cr, d.cg, d.cb, a1);
            vtx(buf, m, c2, d.cr, d.cg, d.cb, a2);
            vtx(buf, m, c2.add(o2), d.cr, d.cg, d.cb, 0);
            vtx(buf, m, c1.add(o1), d.cr, d.cg, d.cb, 0);
            vtx(buf, m, c1, d.cr, d.cg, d.cb, a1);
            vtx(buf, m, c2, d.cr, d.cg, d.cb, a2);
            vtx(buf, m, c2.subtract(o2), d.cr, d.cg, d.cb, 0);
            vtx(buf, m, c1.subtract(o1), d.cr, d.cg, d.cb, 0);
         }
      }
   }

   private static int lighten(int c, float t) {
      return c + (int)((255 - c) * 0.45F * t);
   }

   private static void vtx(VertexConsumer buf, Matrix4f m, Vec3d v, int r, int g, int b, int a) {
      buf.vertex(m, (float)v.x, (float)v.y, (float)v.z).color(r, g, b, a);
   }

   private void drawLandingMarkerFill(VertexConsumer fill, Matrix4f matrix, Vec3d cam, Trajectories.SmoothedState state) {
      float radius = this.indicatorSize.getValue();
      if (!(radius <= 0.01F)) {
         Vec3d impact = state.impact;
         boolean livingHit = state.hitEntity instanceof LivingEntity;
         int baseColor = livingHit ? ColorUtil.getColor(64, 255, 64, 160) : ColorUtil.multAlpha(ColorUtil.fade(1), 0.6F);
         int edgeColor = livingHit ? ColorUtil.getColor(64, 255, 64, 40) : ColorUtil.multAlpha(ColorUtil.fade(1), 0.15F);
         float cx = (float)(impact.x - cam.x);
         float cy = (float)(impact.y - cam.y) + 0.02F;
         float cz = (float)(impact.z - cam.z);
         int cr = channel(baseColor, 16);
         int cg = channel(baseColor, 8);
         int cb = channel(baseColor, 0);
         int ca = alphaOf(baseColor);
         int er = channel(edgeColor, 16);
         int eg = channel(edgeColor, 8);
         int eb = channel(edgeColor, 0);
         int ea = alphaOf(edgeColor);

         for (int i = 0; i < 24; i++) {
            double a0 = (Math.PI * 2) * i / 24.0;
            double a1 = (Math.PI * 2) * (i + 1) / 24.0;
            float x0 = cx + (float)(Math.cos(a0) * radius);
            float z0 = cz + (float)(Math.sin(a0) * radius);
            float x1 = cx + (float)(Math.cos(a1) * radius);
            float z1 = cz + (float)(Math.sin(a1) * radius);
            fill.vertex(matrix, cx, cy, cz).color(cr, cg, cb, ca);
            fill.vertex(matrix, x0, cy, z0).color(er, eg, eb, ea);
            fill.vertex(matrix, x1, cy, z1).color(er, eg, eb, ea);
            fill.vertex(matrix, cx, cy, cz).color(cr, cg, cb, ca);
         }
      }
   }

   private void drawLandingMarkerLines(VertexConsumer lines, Matrix4f matrix, Vec3d cam, Trajectories.SmoothedState state) {
      float radius = this.indicatorSize.getValue();
      if (!(radius <= 0.01F)) {
         Vec3d impact = state.impact;
         boolean livingHit = state.hitEntity instanceof LivingEntity;
         int baseColor = livingHit ? ColorUtil.getColor(64, 255, 64, 160) : ColorUtil.multAlpha(ColorUtil.fade(1), 0.6F);
         int crossColor = livingHit ? ColorUtil.getColor(64, 255, 64, 200) : ColorUtil.multAlpha(baseColor, 1.0F);
         float cx = (float)(impact.x - cam.x);
         float cy = (float)(impact.y - cam.y) + 0.02F;
         float cz = (float)(impact.z - cam.z);
         int xcr = channel(crossColor, 16);
         int xcg = channel(crossColor, 8);
         int xcb = channel(crossColor, 0);
         int xca = alphaOf(crossColor);
         float cross = Math.max(0.15F, radius * 0.35F);
         drawLine(lines, matrix, cx - cross, cy, cz, cx + cross, cy, cz, xcr, xcg, xcb, xca);
         drawLine(lines, matrix, cx, cy, cz - cross, cx, cy, cz + cross, xcr, xcg, xcb, xca);
      }
   }

   private static void drawLine(VertexConsumer buffer, Matrix4f matrix, float x0, float y0, float z0, float x1, float y1, float z1, int r, int g, int b, int a) {
      buffer.vertex(matrix, x0, y0, z0).color(r, g, b, a);
      buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a);
   }

   private static int channel(int color, int shift) {
      return color >> shift & 0xFF;
   }

   private static int alphaOf(int color) {
      int a = color >> 24 & 0xFF;
      return a == 0 ? 255 : a;
   }

   private static boolean isCrossbowCharged(ItemStack stack) {
      ChargedProjectilesComponent charged = (ChargedProjectilesComponent)stack.get(DataComponentTypes.CHARGED_PROJECTILES);
      return charged != null && !charged.isEmpty();
   }

   @Environment(EnvType.CLIENT)
   private record Prediction(List<Vec3d> points, Vec3d impact, int ticks, Entity hitEntity, ItemStack icon) {
   }

   @Environment(EnvType.CLIENT)
   private static final class RibbonData {
      Vec3d[] rel;
      Vec3d[] side;
      float[] alpha;
      float[] halfW;
      int cr;
      int cg;
      int cb;
   }

   @Environment(EnvType.CLIENT)
   private static final class SmoothedState {
      List<Vec3d> points = new ArrayList<>();
      Vec3d impact = Vec3d.ZERO;
      int ticks;
      Entity hitEntity;
      ItemStack icon = ItemStack.EMPTY;
      boolean active;

      static Trajectories.SmoothedState from(Trajectories.Prediction raw) {
         Trajectories.SmoothedState state = new Trajectories.SmoothedState();
         state.points = new ArrayList<>(raw.points());
         state.impact = raw.impact();
         state.ticks = raw.ticks();
         state.hitEntity = raw.hitEntity();
         state.icon = raw.icon().copy();
         return state;
      }

      void blendToward(Trajectories.Prediction raw, float dt, float speed) {
         float k = 1.0F - (float)Math.exp(-dt * speed);
         if (this.impact.squaredDistanceTo(raw.impact()) > 4096.0) {
            this.points = new ArrayList<>(raw.points());
            this.impact = raw.impact();
         } else {
            this.impact = this.impact.lerp(raw.impact(), k);
            this.blendPoints(raw.points(), k);
         }

         this.ticks = raw.ticks();
         this.hitEntity = raw.hitEntity();
         this.icon = raw.icon().copy();
      }

      private void blendPoints(List<Vec3d> target, float k) {
         if (target.isEmpty()) {
            this.points.clear();
         } else {
            int count = Math.max(this.points.size(), target.size());
            if (count <= 1) {
               this.points = new ArrayList<>(target);
            } else {
               List<Vec3d> from = resample(this.points, count);
               List<Vec3d> to = resample(target, count);
               this.points = new ArrayList<>(count);

               for (int i = 0; i < count; i++) {
                  float weight = k * (0.15F + 0.85F * i / (count - 1));
                  this.points.add(from.get(i).lerp(to.get(i), weight));
               }
            }
         }
      }

      private static List<Vec3d> resample(List<Vec3d> src, int count) {
         if (src.isEmpty()) {
            return new ArrayList<>();
         } else if (src.size() != 1 && count > 1) {
            double total = 0.0;

            for (int i = 0; i + 1 < src.size(); i++) {
               total += src.get(i).distanceTo(src.get(i + 1));
            }

            List<Vec3d> out = new ArrayList<>(count);
            out.add(src.getFirst());

            for (int i = 1; i < count - 1; i++) {
               out.add(sampleAtDistance(src, total * i / (count - 1)));
            }

            out.add(src.getLast());
            return out;
         } else {
            List<Vec3d> out = new ArrayList<>(count);
            Vec3d only = src.getFirst();

            for (int i = 0; i < count; i++) {
               out.add(only);
            }

            return out;
         }
      }

      private static Vec3d sampleAtDistance(List<Vec3d> src, double dist) {
         double walked = 0.0;

         for (int i = 0; i + 1 < src.size(); i++) {
            Vec3d a = src.get(i);
            Vec3d b = src.get(i + 1);
            double seg = a.distanceTo(b);
            if (walked + seg >= dist) {
               double t = seg <= 1.0E-8 ? 0.0 : (dist - walked) / seg;
               return a.lerp(b, t);
            }

            walked += seg;
         }

         return src.getLast();
      }
   }
}
