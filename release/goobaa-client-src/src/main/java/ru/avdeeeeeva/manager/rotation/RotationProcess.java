package ru.avdeeeeeva.manager.rotation;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Util;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.avdeeeeeva.manager.event_impl.EventMoveInput;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.aura.GCDUtil;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.MathUtil;
import ru.avdeeeeeva.utils.player.MoveUtil;

@Environment(EnvType.CLIENT)
public class RotationProcess extends Component {
   public static RotationProcess.RotationTask currentTask = RotationProcess.RotationTask.IDLE;
   public static float currentYawSpeed;
   public static float currentPitchSpeed;
   public static float currentYawReturnSpeed;
   public static float currentPitchReturnSpeed;
   public static int currentPriority;
   public static int currentTimeout;
   public static int idleTicks;
   public static Rotation targetRotation;
   private final BufferAllocator boxAllocator = new BufferAllocator(262144);
   private float animationNurik = 0.0F;
   private long currentTimeSpirits = 0L;
   public LivingEntity target = null;
   public Animation alpha = new Animation();
   public Animation alpha_2 = new Animation();
   public static final RenderPipeline ROMB_ESP_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation("pipeline/wtex")
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
         .withSampler("Sampler0")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .build()
   );
   public static final Function<Identifier, RenderLayer> ROMB_ESP = Util.memoize(texture -> {
      RenderSetup setup = RenderSetup.builder(ROMB_ESP_PIPELINE).texture("Sampler0", texture).translucent().expectedBufferSize(1536).build();
      return RenderLayer.of("wtex", setup);
   });
   private static final RenderPipeline RING_FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "ring_esp_fill"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderPipeline RING_LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "ring_esp_line"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer RING_FILL_LAYER = RenderLayer.of(
      "ring_esp_fill", RenderSetup.builder(RING_FILL_PIPELINE).expectedBufferSize(65536).build()
   );
   private static final RenderLayer RING_LINE_LAYER = RenderLayer.of(
      "ring_esp_line", RenderSetup.builder(RING_LINE_PIPELINE).expectedBufferSize(16384).build()
   );
   private final RotationProcess.JitterPreset[] jitterPresets = new RotationProcess.JitterPreset[]{new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.sin(t / 80.0) + Math.cos(t / 35.0) * 0.35) * 13.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos(t / 95.0) + Math.sin(t / 42.0) * 0.4) * 11.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin(t / 55.0 + Math.sin(t / 350.0)) * 15.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)(Math.cos(t / 65.0 + Math.cos(t / 280.0)) * 14.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.cos(t / 42.0) * 0.7 + Math.sin(t / 120.0)) * 17.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.sin(t / 58.0) * 0.5 + Math.cos(t / 140.0)) * 12.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin(t / 25.0) * (9.0 + Math.sin(t / 300.0) * 4.0));
      }

      @Override
      public float getPitch(long t) {
         return (float)(Math.cos(t / 48.0) * (13.0 + Math.cos(t / 250.0) * 3.0));
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.sin(t / 70.0) + Math.sin(t / 17.0) * 0.25) * 16.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos(t / 90.0) + Math.cos(t / 23.0) * 0.2) * 13.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.cos(t / 110.0) * 0.8 + Math.sin(t / 38.0) * 0.6) * 12.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.sin(t / 100.0) * 0.7 + Math.cos(t / 29.0) * 0.4) * 15.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin(t / 170.0 + 1.2) * 21.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos(t / 52.0) + Math.sin(t / 240.0)) * 10.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.cos(t / 36.0) * 0.45 + Math.sin(t / 145.0)) * 18.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.sin(t / 44.0) * 0.35 + Math.cos(t / 180.0)) * 14.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)(Math.sin(t / 60.0 + Math.cos(t / 180.0)) * 14.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)(Math.cos(t / 73.0 + Math.sin(t / 210.0)) * 17.0);
      }
   }, new RotationProcess.JitterPreset() {
      @Override
      public float getYaw(long t) {
         return (float)((Math.sin(t / 48.0) * 0.9 + Math.cos(t / 140.0) * 0.5) * 15.0);
      }

      @Override
      public float getPitch(long t) {
         return (float)((Math.cos(t / 84.0) * 0.8 + Math.sin(t / 32.0) * 0.3) * 12.0);
      }
   }};
   private final RotationProcess.SpeedPreset[] speedPresets = new RotationProcess.SpeedPreset[]{new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 40.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 12.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 55.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 15.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 30.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 10.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 48.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 18.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 60.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 14.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 35.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 16.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 50.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 13.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 44.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 17.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 58.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 11.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 32.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 19.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 46.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 12.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 53.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 15.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 37.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 18.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 42.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 13.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 57.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 16.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 34.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 11.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 49.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 20.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 62.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 14.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 39.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 17.0F;
      }
   }, new RotationProcess.SpeedPreset() {
      @Override
      public float getYawSpeed() {
         return 52.0F;
      }

      @Override
      public float getPitchSpeed() {
         return 12.0F;
      }
   }};
   private float currentSpeedYaw = 0.0F;
   private float currentSpeedPitch = 0.0F;
   float jitterIntensity = 0.0F;
   private long jitterSwitchTime = ThreadLocalRandom.current().nextLong(1000L, 2001L);
   private long nextJitterSwitch = System.currentTimeMillis() + this.jitterSwitchTime;
   private int currentJitterPreset = 0;
   private int nextJitterPreset = 1;
   private long speedSwitchTime = ThreadLocalRandom.current().nextLong(2000L, 4001L);
   private long nextSpeedSwitch = System.currentTimeMillis() + this.speedSwitchTime;
   private int currentSpeedPreset = 0;
   private int nextSpeedPreset = 1;
   private static final long JITTER_SWITCH_TIME = 1000L;
   private float lastYawJitter;
   private float lastPitchJitter;
   private static final long SPEED_SWITCH_TIME = 2500L;
   private float lastYawSpeed;
   private float lastPitchSpeed;
   int tick;

   public static boolean isRotating() {
      return !currentTask.equals(RotationProcess.RotationTask.IDLE);
   }

   private void resetRotation() {
      Rotation targetRotation = new Rotation(FreeLookUtil.freeYaw, FreeLookUtil.freePitch);
      if (updateRotation(targetRotation, currentYawReturnSpeed, currentPitchReturnSpeed)) {
         this.stopRotation();
      }
   }

   public static void resetParentTimeout() {
      currentTimeout = 0;
      currentTask = RotationProcess.RotationTask.IDLE;
      currentPriority = 0;
      FreeLookUtil.setActive(false);
   }

   @EventHandler
   public void onEventMovement(EventMoveInput eventMoveInput) {
      if (currentTask.equals(RotationProcess.RotationTask.RESET)) {
         MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), FreeLookUtil.viewYaw());
      }
   }

   @EventHandler
   public void onEvent(EventTick event) {
      if (currentTask.equals(RotationProcess.RotationTask.AIM) && idleTicks > currentTimeout) {
         currentTask = RotationProcess.RotationTask.RESET;
      }

      if (currentTask.equals(RotationProcess.RotationTask.RESET)) {
         this.resetRotation();
      }

      idleTicks++;
   }

   public static void update(
      Rotation target, float yawSpeed, float pitchSpeed, float yawReturnSpeed, float pitchReturnSpeed, int timeout, int priority, boolean clientRotation
   ) {
      if (currentPriority <= priority) {
         if (currentTask.equals(RotationProcess.RotationTask.IDLE) && !clientRotation) {
            FreeLookUtil.active = true;
         }

         currentYawSpeed = yawSpeed;
         currentPitchSpeed = pitchSpeed;
         currentYawReturnSpeed = yawReturnSpeed;
         currentPitchReturnSpeed = pitchReturnSpeed;
         currentTimeout = timeout;
         currentPriority = priority;
         currentTask = RotationProcess.RotationTask.AIM;
         targetRotation = target;
         updateRotation(target, yawSpeed, pitchSpeed);
      }
   }

   public static void update(Rotation targetRotation, float turnSpeed, float returnSpeed, int timeout, int priority) {
      update(targetRotation, turnSpeed, turnSpeed, returnSpeed, returnSpeed, timeout, priority, false);
   }

   static boolean updateRotation(Rotation targetRotation, float yawSpeed, float pitchSpeed) {
      if (mc.player == null) {
         return false;
      } else {
         Rotation currentRotation = new Rotation(mc.player);
         float pitchDelta = targetRotation.pitch - currentRotation.pitch;
         float yawDelta = MathHelper.wrapDegrees(targetRotation.yaw - currentRotation.yaw);
         float clampedYaw = Math.min(Math.abs(yawDelta), yawSpeed);
         float clampedPitch = Math.min(Math.abs(pitchDelta), pitchSpeed);
         mc.player
            .setYaw(
               mc.player.headYaw = mc.player.headYaw + GCDUtil.getSensitivity(MathHelper.clamp(yawDelta, -clampedYaw, clampedYaw))
            );
         mc.player
            .setPitch(
               MathHelper.clamp(
                  mc.player.getPitch() + GCDUtil.getSensitivity(MathHelper.clamp(pitchDelta, -clampedPitch, clampedPitch)), -90.0F, 90.0F
               )
            );
         idleTicks = 0;
         return new Rotation(mc.player).getDelta(targetRotation) < 1.0F;
      }
   }

   public void stopRotation() {
      currentTask = RotationProcess.RotationTask.IDLE;
      currentPriority = 0;
      FreeLookUtil.setActive(false);
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.boxAllocator.clear();
   }

   private void renderCorner(
      MatrixStack matrices, VertexConsumer consumer, float x, float y, float rotation, float scale, int c1, int c2, int c3, int c4, float alpha
   ) {
      matrices.push();
      matrices.translate(x, y, 0.0F);
      matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotation));
      matrices.scale(scale * 0.6F, scale * 0.6F, 1.0F);
      Matrix4f mat = matrices.peek().getPositionMatrix();
      drawGradientQuad(consumer, mat, c1, c2, c3, c4, (int)(255.0F * alpha));
      matrices.pop();
   }

   @EventHandler(
      priority = -250
   )
   public void onEventMovement(EventRender3D e) {
      AttackAura aura = AttackAura.get();
      this.alpha.update();
      LivingEntity currentTarget = AttackAura.target;
      if (currentTarget != null) {
         this.target = currentTarget;
      }

      if (mc.world != null && mc.player != null) {
         this.alpha.run(currentTarget != null ? 1.0 : 0.0, 0.2F, Easings.SINE_OUT);
         float alphaPC = this.alpha.get();
         Immediate immediate = VertexConsumerProvider.immediate(this.boxAllocator);
         if (alphaPC > 0.001F && this.target != null && aura.typeTargetESP.is("Image")) {
            int hurtTicks = this.target.hurtTime;
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            this.alpha_2.update();
            this.alpha_2.run(hurtPC, 0.12F, Easings.SINE_OUT);
            int redColor = ColorUtil.getColor(185, 80, 80, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(0), alphaPC), redColor, this.alpha_2.get());
            int color2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(90), alphaPC), redColor, this.alpha_2.get());
            int color3 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(180), alphaPC), redColor, this.alpha_2.get());
            int color4 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(360), alphaPC), redColor, this.alpha_2.get());
            MatrixStack matrices = e.getMatrixStack();
            VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/union.png")));
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            double x = lerpedPos.x;
            double y = lerpedPos.y;
            double z = lerpedPos.z;
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            matrices.push();
            matrices.translate(x - cameraPos.x, y - cameraPos.y + this.target.getHeight() / 1.75F, z - cameraPos.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
            long currentTimeMillis = System.currentTimeMillis();
            float rotate = (float)MathUtil.clamps(0.0, 720.0, (Math.sin(currentTimeMillis / 1000.0) + 1.0) / 2.0 * 360.0 * 2.0);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotate));
            Matrix4f bloomMatrix = matrices.peek().getPositionMatrix();
            float size = 0.7F;
            float offset = 0.3F * size;
            float hitAnim = this.alpha_2.get();
            long time = System.currentTimeMillis();
            float rotation = 0.0F;
            float sizeA = 0.1F;
            float xan = 0.2F - 0.2F * alphaPC;
            this.renderCorner(
               matrices, consumer, offset + sizeA * hitAnim + xan, offset + sizeA * hitAnim + xan, 135.0F, size, color, color2, color3, color4, alphaPC
            );
            this.renderCorner(
               matrices, consumer, -offset - sizeA * hitAnim - xan, offset + sizeA * hitAnim + xan, -135.0F, size, color, color2, color3, color4, alphaPC
            );
            this.renderCorner(
               matrices, consumer, -offset - sizeA * hitAnim - xan, -offset - sizeA * hitAnim - xan, -45.0F, size, color, color2, color3, color4, alphaPC
            );
            this.renderCorner(
               matrices, consumer, offset + sizeA * hitAnim + xan, -offset - sizeA * hitAnim - xan, 45.0F, size, color, color2, color3, color4, alphaPC
            );
            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && aura.typeTargetESP.is("Ring")) {
            int hurtTicks = this.target.hurtTime;
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 10));
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            double duration = 1200.0;
            double elapsed = System.currentTimeMillis() % duration;
            boolean side = elapsed > duration / 2.0;
            double raw = elapsed / (duration / 2.0);
            raw = side ? raw - 1.0 : 1.0 - raw;
            double progress = raw < 0.5 ? 2.0 * raw * raw : 1.0 - Math.pow(-2.0 * raw + 2.0, 2.0) / 2.0;
            float height2 = this.target.getHeight();
            double eased = height2 / 1.7 * (progress > 0.5 ? 1.0 - progress : progress) * (side ? -1 : 1) / 0.7;
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            matrices.push();
            matrices.translate(
               lerpedPos.x - cameraPos.x, lerpedPos.y - cameraPos.y, lerpedPos.z - cameraPos.z
            );
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            float radius = this.target.getWidth() - 0.1F + 0.35F - 0.35F * alphaPC;
            float yBase = (float)(height2 * progress);
            float yTop = (float)(height2 * progress + eased);
            VertexConsumer fillBuf = immediate.getBuffer(RING_FILL_LAYER);

            for (int seg = 0; seg < 360; seg++) {
               float a0 = (float)Math.toRadians(seg);
               float a1 = (float)Math.toRadians(seg + 1);
               int c0 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(seg), alphaPC), redColor, hurtPC);
               int c1 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(seg), alphaPC), redColor, hurtPC);
               float x0 = (float)(Math.cos(a0) * radius);
               float z0 = (float)(Math.sin(a0) * radius);
               float x1 = (float)(Math.cos(a1) * radius);
               float z1 = (float)(Math.sin(a1) * radius);
               fillBuf.vertex(matrix, x0, yBase, z0).color(ColorUtil.replAlpha(c0, (int)(120.0F * alphaPC)));
               fillBuf.vertex(matrix, x1, yBase, z1).color(ColorUtil.replAlpha(c1, (int)(120.0F * alphaPC)));
               fillBuf.vertex(matrix, x1, yTop, z1).color(ColorUtil.replAlpha(c1, 0));
               fillBuf.vertex(matrix, x0, yTop, z0).color(ColorUtil.replAlpha(c0, 0));
            }

            VertexConsumer lineBuf = immediate.getBuffer(RING_LINE_LAYER);

            for (int seg = 0; seg < 360; seg++) {
               float a0 = (float)Math.toRadians(seg);
               float a1 = (float)Math.toRadians(seg + 1);
               int c = ColorUtil.multAlpha(ColorUtil.overCol(ColorUtil.multBright(ColorUtil.fade(1), 0.7F), redColor, hurtPC), alphaPC);
               lineBuf.vertex(matrix, (float)(Math.cos(a0) * radius), yBase, (float)(Math.sin(a0) * radius))
                  .color(ColorUtil.replAlpha(c, (int)(150.0F * alphaPC)));
               lineBuf.vertex(matrix, (float)(Math.cos(a1) * radius), yBase, (float)(Math.sin(a1) * radius))
                  .color(ColorUtil.replAlpha(c, (int)(150.0F * alphaPC)));
            }

            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && aura.typeTargetESP.is("Spirits")) {
            long currentTime = System.currentTimeMillis();
            if (this.currentTimeSpirits == 0L) {
               this.currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - this.currentTimeSpirits;
            if (timeDiff > 0L) {
               this.animationNurik += (float)(5L * timeDiff) / 700.0F;
            }

            this.currentTimeSpirits = currentTime;
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            double x = lerpedPos.x - cameraPos.x;
            double y = lerpedPos.y - cameraPos.y;
            double z = lerpedPos.z - cameraPos.z;
            alphaPC = (float)this.alpha.getValue();
            this.alpha_2.update();
            int hurtTicks = this.target.hurtTime;
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            this.alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            float atts = this.alpha_2.get();
            int fadeColor = ColorUtil.fade(1);
            int redColor = ColorUtil.getColor(200, 70, 70, (int)(255.0F * alphaPC));
            int baseColor = ColorUtil.overCol(ColorUtil.multAlpha(fadeColor, alphaPC), redColor, atts);
            int n2 = 3;
            int n3 = 12;
            int n4 = 3 * n2;
            matrices.push();
            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < n4; i += n2) {
               for (int j = 0; j < n3; j++) {
                  float f2 = this.animationNurik + j * 0.1F;
                  float f3 = 0.6F;
                  float f4 = 0.4F;
                  int n5 = (int)Math.pow(i, 2.0);
                  matrices.push();
                  double particleX = x + f3 * Math.sin(f2 + n5);
                  double particleY = y + f4 + 0.3F * Math.sin(this.animationNurik + j * 0.2F) + 0.2F * i;
                  double particleZ = z + f3 * Math.cos(f2 - n5);
                  matrices.translate(particleX, particleY, particleZ);
                  float scale = (0.005F + j / 2000.0F) * alphaPC;
                  matrices.scale(scale, scale, scale);
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
                  Matrix4f matrix = matrices.peek().getPositionMatrix();
                  VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));
                  int n7 = -20;
                  int n8 = 35;
                  consumer.vertex(matrix, n7, n7 + n8, 0.0F)
                     .color(baseColor)
                     .texture(0.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7 + n8, 0.0F)
                     .color(baseColor)
                     .texture(1.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7, 0.0F)
                     .color(baseColor)
                     .texture(1.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7, n7, 0.0F)
                     .color(baseColor)
                     .texture(0.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  int var143 = -50;
                  int var144 = 95;
                  consumer.vertex(matrix, var143, var143 + var144, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * 0.1F))
                     .texture(0.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, var143 + var144, var143 + var144, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * 0.1F))
                     .texture(1.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, var143 + var144, var143, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * 0.1F))
                     .texture(1.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, var143, var143, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * 0.1F))
                     .texture(0.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  matrices.pop();
               }
            }

            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && aura.typeTargetESP.is("Cubes")) {
            int hurtTicks = this.target.hurtTime;
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 10));
            this.alpha_2.update();
            this.alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(1), alphaPC), redColor, this.alpha_2.get());
            MatrixStack matrices = e.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d targetPos = this.target.getLerpedPos(e.getTickDelta());
            long speed_f = 40L;
            long currentTimex = System.currentTimeMillis();
            if (this.currentTimeSpirits == 0L) {
               this.currentTimeSpirits = currentTimex;
            }

            long timeDiff = currentTimex - this.currentTimeSpirits;
            if (timeDiff > 0L) {
               this.animationNurik += (float)(5L * timeDiff) / (float)speed_f;
            }

            this.currentTimeSpirits = currentTimex;
            float time = this.animationNurik - 12.0F * this.alpha_2.get();
            int cound = 12;
            float width = this.target.getWidth() * 1.5F;
            float sizeFI = (1.0F - 0.3F * this.alpha_2.get()) * alphaPC;
            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < 360; i += cound) {
               float val = 0.70000005F;
               float sin = (float)(Math.sin((float)Math.toRadians(i + time)) * width * val);
               float cos = (float)(Math.cos((float)Math.toRadians(i + time)) * width * val);
               double x = targetPos.x + sin;
               double z = targetPos.z + cos;
               double y = targetPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(i));
               matrices.push();
               matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
               matrices.multiply(camera.getRotation());
               float gs = 0.6F * sizeFI;
               matrices.scale(gs, gs, gs);
               drawGradientQuad(
                  immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_1.png"))),
                  matrices.peek().getPositionMatrix(),
                  ColorUtil.multAlpha(color, 0.3F),
                  ColorUtil.multAlpha(color, 0.3F),
                  ColorUtil.multAlpha(color, 0.3F),
                  ColorUtil.multAlpha(color, 0.3F),
                  (int)(alphaPC * 0.35F * 255.0F)
               );
               matrices.pop();
            }

            for (int i = 0; i < 360; i += cound) {
               float val = 0.70000005F;
               float sin = (float)(Math.sin((float)Math.toRadians(i + time)) * width * val);
               float cos = (float)(Math.cos((float)Math.toRadians(i + time)) * width * val);
               double x = targetPos.x + sin;
               double z = targetPos.z + cos;
               double y = targetPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(i));
               Vec3d cubePos = new Vec3d(x, y, z);
               Vector3f directionToTarget = new Vector3f(
                     (float)(targetPos.x - cubePos.x),
                     (float)(targetPos.y - cubePos.y),
                     (float)(targetPos.z - cubePos.z)
                  )
                  .normalize();
               matrices.push();
               matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
               matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), directionToTarget));
               Matrix4f matrix = matrices.peek().getPositionMatrix();
               float size = 0.06F * sizeFI;
               drawCubeFillTESP(immediate.getBuffer(RING_FILL_LAYER), matrix, size, ColorUtil.replAlpha(color, (int)(alphaPC * 0.2F * 255.0F)));
               matrices.pop();
            }

            for (int i = 0; i < 360; i += cound) {
               float val = 0.70000005F;
               float sin = (float)(Math.sin((float)Math.toRadians(i + time)) * width * val);
               float cos = (float)(Math.cos((float)Math.toRadians(i + time)) * width * val);
               double x = targetPos.x + sin;
               double z = targetPos.z + cos;
               double y = targetPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(i));
               Vec3d cubePos = new Vec3d(x, y, z);
               Vector3f directionToTarget = new Vector3f(
                     (float)(targetPos.x - cubePos.x),
                     (float)(targetPos.y - cubePos.y),
                     (float)(targetPos.z - cubePos.z)
                  )
                  .normalize();
               matrices.push();
               matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
               matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), directionToTarget));
               Matrix4f matrix = matrices.peek().getPositionMatrix();
               float size = 0.06F * sizeFI;
               drawCubeOutlineTESP(immediate.getBuffer(RING_LINE_LAYER), matrix, size, ColorUtil.replAlpha(color, (int)(alphaPC * 255.0F)));
               matrices.pop();
            }
         }

         if (aura.typeTargetESP.is("Cube")) {
            aura.renderTargetCubeFragments(e, immediate);
            if (alphaPC > 0.001F && this.target != null) {
               aura.renderTargetCube(e, this.target, alphaPC, immediate);
            }
         }

         immediate.draw();
      }
   }

   private static void drawCubeFillTESP(VertexConsumer buf, Matrix4f m, float s, int color) {
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
   }

   private static void drawCubeOutlineTESP(VertexConsumer buf, Matrix4f m, float s, int color) {
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
   }

   private static void drawGradientQuad(VertexConsumer buffer, Matrix4f matrix, int color, int color2, int color3, int color4, int alpha) {
      buffer.vertex(matrix, -0.5F, -0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color, alpha))
         .texture(0.0F, 1.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
      buffer.vertex(matrix, 0.5F, -0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color2, alpha))
         .texture(1.0F, 1.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
      buffer.vertex(matrix, 0.5F, 0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color3, alpha))
         .texture(1.0F, 0.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
      buffer.vertex(matrix, -0.5F, 0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color4, alpha))
         .texture(0.0F, 0.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
   }

   @Environment(EnvType.CLIENT)
   private interface JitterPreset {
      float getYaw(long var1);

      float getPitch(long var1);
   }

   @Environment(EnvType.CLIENT)
   public static enum RotationTask {
      AIM,
      RESET,
      IDLE;
   }

   @Environment(EnvType.CLIENT)
   private interface SpeedPreset {
      float getYawSpeed();

      float getPitchSpeed();
   }
}
