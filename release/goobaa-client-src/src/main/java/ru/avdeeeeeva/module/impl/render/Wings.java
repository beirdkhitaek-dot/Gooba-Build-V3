package ru.avdeeeeeva.module.impl.render;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.cosmetic.WingFlight;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.render.ClientLayers;

@ModuleInfo(
   name = "Digital Wings",
   desc = "Draws animated wings behind players",
   category = Category.COSMETICS,
   subcategory = Subcategory.BASE
)
@Environment(EnvType.CLIENT)
public class Wings extends Module {
   public final MultiBooleanSetting type = new MultiBooleanSetting(
      this, "Targets", new BooleanSetting("Self", true), new BooleanSetting("Friends", false), new BooleanSetting("Others", false)
   );
   public final BooleanSetting useCustomColor = new BooleanSetting(this, "Custom Color", false);
   public final ColorSetting color = new ColorSetting(this, "Color", new Color(0, 180, 255, 255).getRGB()).setVisible(() -> this.useCustomColor.getValue());
   public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.5F, 2.0F, 0.05F);
   public final SliderSetting fillAlpha = new SliderSetting(this, "Fill Alpha", 100.0F, 5.0F, 255.0F, 1.0F);
   private static final Wings.Point[] WING_SHAPE = new Wings.Point[]{
      new Wings.Point(0.08F, 0.1F),
      new Wings.Point(0.28F, 0.34F),
      new Wings.Point(0.56F, 0.82F),
      new Wings.Point(0.86F, 0.3F),
      new Wings.Point(1.14F, 0.46F),
      new Wings.Point(1.24F, 0.04F),
      new Wings.Point(1.02F, -0.18F),
      new Wings.Point(1.18F, -0.64F),
      new Wings.Point(0.86F, -0.46F),
      new Wings.Point(0.8F, -0.98F),
      new Wings.Point(0.54F, -0.74F),
      new Wings.Point(0.3F, -1.16F),
      new Wings.Point(0.1F, -0.54F)
   };
   private final Map<UUID, Wings.State> animationStates = new HashMap<>();
   private BufferAllocator allocator;
   private Immediate imm;
   private static final float HINGE = 0.55F;

   @Override
   protected void onDisable() {
      this.animationStates.clear();
      if (this.allocator != null) {
         this.allocator.close();
         this.allocator = null;
         this.imm = null;
      }
   }

   @EventHandler
   public void onRender(EventRender3D e) {
      if (mc.world != null && mc.player != null) {
         if (this.allocator == null) {
            this.allocator = new BufferAllocator(524288);
            this.imm = VertexConsumerProvider.immediate(this.allocator);
         }

         MatrixStack stack = e.getMatrixStack();
         float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();

         for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            Freecam freecam = Freecam.get();
            boolean ownBodyVisible = !mc.options.getPerspective().isFirstPerson() || freecam != null && freecam.isActive() && freecam.isShowPlayerModel();
            if (this.var27(player) && (player != mc.player || ownBodyVisible)) {
               this.var28(stack, player, tickDelta, cam);
            }
         }

         this.imm.draw();
      }
   }

   public boolean showsInPreview() {
      return this.isEnabled() && this.type.getValue("Self");
   }

   public void renderPreview(MatrixStack stack, OrderedRenderCommandQueue queue) {
      Wings.Pose pose = new Wings.Pose(0.0F, 0.0F, 1.0F, 1.0F, 0.18F, 4.5F, 0.06F, 0.02F, -11.0F, -4.0F, 0.12F);
      Wings.State state = new Wings.State();
      float spread = 8.0F + (float)Math.sin(System.currentTimeMillis() / 1000.0 * 20.0 * pose.flapFrequency) * pose.flapStrength;
      int base = this.useCustomColor.getValue() ? this.color.getValue() : ColorUtil.getClientColor1(0);
      int fillArgb = ColorUtil.replAlpha(base, this.fillAlpha.getValue().intValue());
      int lineArgb = ColorUtil.replAlpha(base, 255);
      stack.push();
      stack.translate(0.0F, 1.501F, 0.0F);
      stack.scale(-1.0F, -1.0F, 1.0F);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
      stack.translate(0.0F, 1.17F, -0.15F);
      float scale = this.size.getValue() * pose.scaleFactor;
      stack.scale(scale, scale, scale);

      for (float dir = -1.0F; dir <= 1.0F; dir += 2.0F) {
         float side = dir;
         stack.push();
         this.placeWing(stack, side, spread, pose, state);
         queue.submitCustom(stack, ClientLayers.FILL, (entry, consumer) -> this.wingFill(entry.getPositionMatrix(), consumer, side, fillArgb));
         queue.submitCustom(stack, ClientLayers.OUTLINE, (entry, consumer) -> {
            Matrix4f m = entry.getPositionMatrix();
            consumer.vertex(m, side * WING_SHAPE[0].x, WING_SHAPE[0].y, 0.0F).color(lineArgb & 16777215);
            this.wingLine(m, consumer, side, lineArgb);
            consumer.vertex(m, side * WING_SHAPE[0].x, WING_SHAPE[0].y, 0.0F).color(lineArgb & 16777215);
         });
         stack.pop();
      }

      stack.pop();
   }

   public static boolean replacesElytra(AbstractClientPlayerEntity player) {
      Wings wings = Instance.get(Wings.class);
      return wings != null && wings.isEnabled() && wings.var27(player);
   }

   private static boolean wearingElytra(PlayerEntity player) {
      return player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
   }

   private boolean var27(AbstractClientPlayerEntity player) {
      if (player == mc.player) {
         return this.type.getValue("Self");
      } else {
         return Client.get().friendManager().isFriend(player.getName().getString()) ? this.type.getValue("Friends") : this.type.getValue("Others");
      }
   }

   private void var28(MatrixStack stack, AbstractClientPlayerEntity player, float tickDelta, Vec3d cam) {
      Wings.State state = this.animationStates.computeIfAbsent(player.getUuid(), uuid -> new Wings.State());
      double ix = MathHelper.lerp(tickDelta, player.lastX, player.getX());
      double iy = MathHelper.lerp(tickDelta, player.lastY, player.getY());
      double iz = MathHelper.lerp(tickDelta, player.lastZ, player.getZ());
      float smoothYaw = this.var31(player, tickDelta, state);
      float move = MathHelper.clamp(player.limbAnimator.getSpeed(), 0.0F, 1.0F);
      float targetWater = player.isTouchingWater() ? 1.0F : 0.0F;
      state.waterAnim = state.waterAnim + (targetWater - state.waterAnim) * 0.08F;
      float bodyYawRad = (float)Math.toRadians(-smoothYaw);
      float motionX = (float)(player.getX() - player.lastX);
      float motionZ = (float)(player.getZ() - player.lastZ);
      float targetForward = (float)(motionX * Math.sin(bodyYawRad) + motionZ * Math.cos(bodyYawRad));
      state.forwardAnim = state.forwardAnim + (MathHelper.clamp(targetForward * 22.0F, -1.0F, 1.0F) - state.forwardAnim) * 0.08F;
      state.glideAnim = state.glideAnim + ((player.isGliding() ? 1.0F : 0.0F) - state.glideAnim) * 0.1F;
      float glide = state.glideAnim * state.glideAnim * (3.0F - 2.0F * state.glideAnim);
      Wings.Pose pose = Wings.Pose.lerp(this.restPose(), this.var32(player), glide);
      pose.pitchRotation = pose.pitchRotation + (25.0F - pose.pitchRotation) * state.waterAnim;
      pose.scaleFactor = pose.scaleFactor + (0.9F - pose.scaleFactor) * state.waterAnim;
      pose.opennessMultiplier = pose.opennessMultiplier + (0.85F - pose.opennessMultiplier) * state.waterAnim;
      float targetElytra = player.isGliding() && wearingElytra(player) ? 1.0F : 0.0F;
      state.elytraAnim = state.elytraAnim + (targetElytra - state.elytraAnim) * 0.12F;
      state.flapAnim = state.flapAnim + (pose.flapStrength + move * 6.0F + state.elytraAnim * 16.0F - state.flapAnim) * 0.08F;
      float flapAngle = (float)Math.sin((player.age + tickDelta) * pose.flapFrequency) * state.flapAnim;
      state.flapWave = flapAngle;
      float spread = (8.0F + flapAngle + move * pose.motionSpreadBonus * 1.8F) * pose.opennessMultiplier;
      float dynamicSpread = spread + state.forwardAnim * 16.0F;
      WingFlight.State fl = WingFlight.update(player);
      float fly = fl.flight * fl.flight * (3.0F - 2.0F * fl.flight);
      if (fly > 0.001F) {
         float beat = WingFlight.stroke(fl.phase);
         float flySpread = 10.0F + 40.0F * fl.amp * beat + 32.0F * fl.dive;
         dynamicSpread += (flySpread - dynamicSpread) * fly;
         state.flapWave *= 1.0F - fly;
         pose.sideRollAngle = pose.sideRollAngle + (-16.0F - pose.sideRollAngle) * fly;
      }

      state.flightFold = WingFlight.fold(fl.phase) * fl.amp * fly;
      float lagBeat = WingFlight.stroke(fl.phase - 0.1F) - WingFlight.stroke(fl.phase);
      float t = (player.age + tickDelta) * pose.flapFrequency;
      float idleLag = ((float)Math.sin(t - 0.9F) - (float)Math.sin(t)) * state.flapAnim * 0.6F;
      state.bend = lagBeat * 24.0F * fl.amp * fly + idleLag * (1.0F - fly);
      int base = this.useCustomColor.getValue() ? this.color.getValue() : ColorUtil.getClientColor1(0);
      int fillArgb = ColorUtil.replAlpha(base, this.fillAlpha.getValue().intValue());
      int lineArgb = ColorUtil.replAlpha(base, 255);
      stack.push();
      stack.translate(ix - cam.x, iy - cam.y + player.getHeight() * 0.65F, iz - cam.z);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-smoothYaw));
      boolean isSwimming = player.isSwimming();
      float leaning = Math.max(player.getLeaningPitch(tickDelta), glide);
      if (leaning > 0.01F) {
         float pitch = player.getPitch(tickDelta);
         float dynamicPitch = leaning * (pitch - 90.0F);
         stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(dynamicPitch));
         float offsetY = 0.18F * leaning;
         float offsetZ = -0.08F * leaning;
         if (glide > 0.001F) {
            float lookDownFactor = MathHelper.clamp(pitch / 90.0F, 0.0F, 1.0F);
            offsetY += -0.54999995F * glide;
            offsetZ += 0.25F * lookDownFactor * glide;
         }

         if (glide < 0.5F && (isSwimming || player.isTouchingWater())) {
            offsetY += 0.15F * leaning;
            offsetZ += 0.75F * leaning;
            stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-45.0F * leaning));
         }

         stack.translate(0.0F, offsetY, offsetZ);
      } else if (player.isSneaking()) {
         stack.translate(0.0F, -0.15F, 0.08F);
         stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(28.0F));
      }

      stack.translate(0.0F, -0.25F * fly, 0.0F);
      stack.translate(0.0F, 0.0F, -0.15F);
      float fScale = this.size.getValue() * pose.scaleFactor;
      stack.scale(fScale, fScale, fScale);
      if (pose.pitchRotation != 0.0F) {
         stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose.pitchRotation));
      }

      if (pose.rollRotation != 0.0F) {
         stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(pose.rollRotation));
      }

      this.var29(this.imm, stack, -1.0F, dynamicSpread, fillArgb, lineArgb, pose, state);
      this.var29(this.imm, stack, 1.0F, dynamicSpread, fillArgb, lineArgb, pose, state);
      stack.pop();
   }

   private void var29(VertexConsumerProvider provider, MatrixStack stack, float dir, float spread, int fillCol, int lineCol, Wings.Pose pose, Wings.State state) {
      stack.push();
      this.placeWing(stack, dir, spread, pose, state);
      Matrix4f m = stack.peek().getPositionMatrix();
      this.wingFill(m, provider.getBuffer(ClientLayers.FILL), dir, fillCol, state.bend);
      this.wingLine(m, provider.getBuffer(ClientLayers.OUTLINE), dir, lineCol, state.bend);
      stack.pop();
   }

   private static float[] point(float px, float py, float dir, float bend) {
      if (!(px <= 0.55F) && bend != 0.0F) {
         float d = px - 0.55F;
         float a = (float)Math.toRadians(bend) * Math.min(1.0F, d / 0.6F);
         return new float[]{dir * (0.55F + d * (float)Math.cos(a)), py, -d * (float)Math.sin(a)};
      } else {
         return new float[]{dir * px, py, 0.0F};
      }
   }

   private void wingFill(Matrix4f m, VertexConsumer vc, float dir, int fillCol, float bend) {
      float cx = 0.0F;
      float cy = 0.0F;

      for (Wings.Point p : WING_SHAPE) {
         cx += p.x;
         cy += p.y;
      }

      cx /= WING_SHAPE.length;
      cy /= WING_SHAPE.length;
      int inner = ColorUtil.replAlpha(fillCol, (int)(ColorUtil.alpha(fillCol) * 0.45F));
      float[] c = point(cx, cy, dir, bend);

      for (int i = 0; i < WING_SHAPE.length; i++) {
         Wings.Point p1 = WING_SHAPE[i];
         Wings.Point p2 = WING_SHAPE[(i + 1) % WING_SHAPE.length];
         float[] a = point(p1.x, p1.y, dir, bend);
         float[] b = point(p2.x, p2.y, dir, bend);
         vc.vertex(m, c[0], c[1], c[2]).color(inner);
         vc.vertex(m, a[0], a[1], a[2]).color(fillCol);
         vc.vertex(m, b[0], b[1], b[2]).color(fillCol);
         vc.vertex(m, b[0], b[1], b[2]).color(fillCol);
      }
   }

   private void wingLine(Matrix4f m, VertexConsumer vc, float dir, int lineCol, float bend) {
      float[] start = point(WING_SHAPE[0].x, WING_SHAPE[0].y, dir, bend);
      vc.vertex(m, start[0], start[1], start[2]).color(lineCol & 16777215);

      for (int i = 0; i <= WING_SHAPE.length; i++) {
         Wings.Point p = WING_SHAPE[i % WING_SHAPE.length];
         float[] q = point(p.x, p.y, dir, bend);
         vc.vertex(m, q[0], q[1], q[2]).color(lineCol);
      }

      int rib = ColorUtil.replAlpha(lineCol, 90);
      int none = lineCol & 16777215;
      float[] root = point(WING_SHAPE[0].x, WING_SHAPE[0].y, dir, bend);
      int[] tips = new int[]{2, 4, 7, 9, 11};

      for (int i : tips) {
         float[] tip = point(WING_SHAPE[i].x * 0.9F + WING_SHAPE[0].x * 0.1F, WING_SHAPE[i].y * 0.9F + WING_SHAPE[0].y * 0.1F, dir, bend);
         vc.vertex(m, root[0], root[1], root[2]).color(none);
         vc.vertex(m, root[0], root[1], root[2]).color(rib);
         vc.vertex(m, tip[0], tip[1], tip[2]).color(rib);
         vc.vertex(m, tip[0], tip[1], tip[2]).color(none);
      }

      float[] s = point(WING_SHAPE[0].x, WING_SHAPE[0].y, dir, bend);
      vc.vertex(m, s[0], s[1], s[2]).color(none);
   }

   private void placeWing(MatrixStack stack, float dir, float spread, Wings.Pose pose, Wings.State state) {
      stack.translate(dir * pose.sideOffset, 0.0F, pose.sideDepthOffset);
      stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dir * spread));
      stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dir * pose.sideRollAngle));
      stack.multiply(
         RotationAxis.POSITIVE_X
            .rotationDegrees(pose.sidePitchAngle + state.forwardAnim * 10.0F + state.flapWave * state.elytraAnim * 0.9F - state.flightFold * 16.0F)
      );
      if (state.elytraAnim > 0.01F) {
         stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dir * state.flapWave * state.elytraAnim * 1.4F));
      }
   }

   private void wingFill(Matrix4f m, VertexConsumer vcFill, float dir, int fillCol) {
      float centerX = 0.0F;
      float centerY = 0.0F;

      for (Wings.Point p : WING_SHAPE) {
         centerX += p.x;
         centerY += p.y;
      }

      centerX /= WING_SHAPE.length;
      centerY /= WING_SHAPE.length;

      for (int i = 0; i < WING_SHAPE.length; i++) {
         Wings.Point p1 = WING_SHAPE[i];
         Wings.Point p2 = WING_SHAPE[(i + 1) % WING_SHAPE.length];
         vcFill.vertex(m, dir * centerX, centerY, 0.0F).color(fillCol);
         vcFill.vertex(m, dir * p1.x, p1.y, 0.0F).color(fillCol);
         vcFill.vertex(m, dir * p2.x, p2.y, 0.0F).color(fillCol);
         vcFill.vertex(m, dir * p2.x, p2.y, 0.0F).color(fillCol);
      }
   }

   private void wingLine(Matrix4f m, VertexConsumer vcOutline, float dir, int lineCol) {
      for (int i = 0; i <= WING_SHAPE.length; i++) {
         Wings.Point p = WING_SHAPE[i % WING_SHAPE.length];
         vcOutline.vertex(m, dir * p.x, p.y, 0.0F).color(lineCol);
      }
   }

   private float var31(PlayerEntity player, float delta, Wings.State state) {
      float target = MathHelper.lerpAngleDegrees(delta, player.lastBodyYaw, player.bodyYaw);
      if (!state.yawInitialized) {
         state.smoothYaw = target;
         state.yawInitialized = true;
      }

      float diff = MathHelper.wrapDegrees(target - state.smoothYaw);
      state.smoothYaw = state.smoothYaw + MathHelper.clamp(diff, -14.0F, 14.0F);
      return state.smoothYaw;
   }

   private Wings.Pose restPose() {
      return new Wings.Pose(0.0F, 0.0F, 1.0F, 1.0F, 0.18F, 4.5F, 0.06F, 0.02F, -11.0F, -4.0F, 0.12F);
   }

   private Wings.Pose var32(PlayerEntity p) {
      return wearingElytra(p)
         ? new Wings.Pose(0.0F, 0.0F, 1.05F, 0.95F, 0.1F, 2.5F, 0.05F, 0.06F, -45.0F, 0.0F, 0.28F)
         : new Wings.Pose(0.0F, 0.0F, 0.75F, 0.85F, 0.1F, 1.5F, 0.05F, 0.06F, -45.0F, 0.0F, 0.06F);
   }

   @Environment(EnvType.CLIENT)
   private record Point(float x, float y) {
   }

   @Environment(EnvType.CLIENT)
   private static class Pose {
      float pitchRotation;
      float rollRotation;
      float opennessMultiplier;
      float scaleFactor;
      float motionSpreadBonus;
      float flapStrength;
      float sideOffset;
      float sideDepthOffset;
      float sideRollAngle;
      float sidePitchAngle;
      float flapFrequency;

      static Wings.Pose lerp(Wings.Pose a, Wings.Pose b, float t) {
         return new Wings.Pose(
            a.pitchRotation + (b.pitchRotation - a.pitchRotation) * t,
            a.rollRotation + (b.rollRotation - a.rollRotation) * t,
            a.opennessMultiplier + (b.opennessMultiplier - a.opennessMultiplier) * t,
            a.scaleFactor + (b.scaleFactor - a.scaleFactor) * t,
            a.motionSpreadBonus + (b.motionSpreadBonus - a.motionSpreadBonus) * t,
            a.flapStrength + (b.flapStrength - a.flapStrength) * t,
            a.sideOffset + (b.sideOffset - a.sideOffset) * t,
            a.sideDepthOffset + (b.sideDepthOffset - a.sideDepthOffset) * t,
            a.sideRollAngle + (b.sideRollAngle - a.sideRollAngle) * t,
            a.sidePitchAngle + (b.sidePitchAngle - a.sidePitchAngle) * t,
            a.flapFrequency + (b.flapFrequency - a.flapFrequency) * t
         );
      }

      Pose(float pitch, float roll, float open, float scale, float mSpread, float flapS, float sOff, float sDOff, float sRoll, float sPitch, float flapFreq) {
         this.pitchRotation = pitch;
         this.rollRotation = roll;
         this.opennessMultiplier = open;
         this.scaleFactor = scale;
         this.motionSpreadBonus = mSpread;
         this.flapStrength = flapS;
         this.sideOffset = sOff;
         this.sideDepthOffset = sDOff;
         this.sideRollAngle = sRoll;
         this.sidePitchAngle = sPitch;
         this.flapFrequency = flapFreq;
      }
   }

   @Environment(EnvType.CLIENT)
   private static class State {
      float smoothYaw;
      float forwardAnim;
      float flapAnim;
      float flapWave;
      float elytraAnim;
      float waterAnim;
      float flightFold;
      float glideAnim;
      float bend;
      boolean yawInitialized;
   }
}
