package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.manager.event_impl.EventJump;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.JumpCircleNewPipeline;
import ru.avdeeeeeva.utils.render.JumpCirclePipeline;

@ModuleInfo(
   name = "Jump Circle",
   desc = "Displays an expanding animated circle whenever you jump",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class JumpCircle extends Module {
   private static final int SHADER_STYLE = 1;
   private static final float ANIM_SPEED = 1.0F;
   private static final float DISTORTION_STRENGTH = 0.25F;
   private static final float EDGE_BRIGHTNESS = 2.0F;
   private static final boolean SHOW_STARS = true;
   private static final long SPAWN_COOLDOWN = 180L;
   private static final float NEAR_PLANE = 0.05F;
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Shockwave", "Ripple", "Vibrant Glow");
   public final ModeSetting trigger = new ModeSetting(this, "Trigger", "Land", "Jump", "Both").setVisible(() -> this.ground());
   public final ModeSetting swShape = new ModeSetting(this, "Shape", "Circle", "Diamond", "Square").setVisible(() -> this.blocks());
   public final SliderSetting swRadius = new SliderSetting(this, "Wave Radius", 7.0F, 3.0F, 14.0F, 0.5F).setVisible(() -> this.blocks());
   public final SliderSetting swDuration = new SliderSetting(this, "Wave Time", 0.9F, 0.4F, 2.0F, 0.05F).setVisible(() -> this.blocks());
   public final SliderSetting swFill = new SliderSetting(this, "Tile Fill", 0.6F, 0.0F, 1.0F, 0.05F).setVisible(() -> this.mode.is("Shockwave"));
   public final SliderSetting swEdge = new SliderSetting(this, "Edge Glow", 1.0F, 0.2F, 2.0F, 0.05F)
      .setVisible(() -> this.mode.is("Shockwave") || this.mode.is("Stomp"));
   public final BooleanSetting swGrid = new BooleanSetting(this, "Tile Lines", true).setVisible(() -> this.mode.is("Shockwave"));
   public final BooleanSetting swBump = new BooleanSetting(this, "Tiles Bump Up", true).setVisible(() -> this.mode.is("Shockwave"));
   public final BooleanSetting swDust = new BooleanSetting(this, "Landing Dust", true).setVisible(() -> this.blocks());
   public final BooleanSetting swTerrain = new BooleanSetting(this, "Follow Terrain", false).setVisible(() -> this.blocks());
   public final BooleanSetting swLift = new BooleanSetting(this, "Lift Blocks", true).setVisible(() -> this.mode.is("Shockwave"));
   public final SliderSetting swLiftHeight = new SliderSetting(this, "Lift Height", 0.22F, 0.05F, 0.6F, 0.01F)
      .setVisible(() -> this.blocks() && (!this.mode.is("Shockwave") || this.swLift.getValue()));
   public final SliderSetting stCracks = new SliderSetting(this, "Cracks", 7.0F, 3.0F, 14.0F, 1.0F).setVisible(() -> this.mode.is("Stomp"));
   public final BooleanSetting fallPower = new BooleanSetting(this, "Bigger On Big Falls", true).setVisible(() -> this.ground());
   public final SliderSetting rpRings = new SliderSetting(this, "Rings", 3.0F, 1.0F, 5.0F, 1.0F).setVisible(() -> this.mode.is("<removed ripple>"));
   public final SliderSetting rpRadius = new SliderSetting(this, "Ripple Radius", 3.0F, 1.0F, 7.0F, 0.25F).setVisible(() -> this.mode.is("<removed ripple>"));
   public final SliderSetting rpDuration = new SliderSetting(this, "Ripple Time", 0.9F, 0.3F, 2.0F, 0.05F).setVisible(() -> this.mode.is("<removed ripple>"));
   public final BooleanSetting groundEveryone = new BooleanSetting(this, "Other Players Too", false).setVisible(() -> this.ground());
   public final BooleanSetting groundTheme = new BooleanSetting(this, "Theme Colors", false).setVisible(() -> this.ground());
   public final ColorSetting groundGlow = new ColorSetting(this, "Glow Color", new Color(200, 80, 255).getRGB())
      .setVisible(() -> this.ground() && !this.groundTheme.getValue());
   public final ColorSetting groundTile = new ColorSetting(this, "Tile Color", new Color(206, 182, 255).getRGB())
      .setVisible(() -> this.mode.is("Shockwave") && !this.groundTheme.getValue());
   public final SliderSetting radiusSize = new SliderSetting(this, "Radius", 1.8F, 0.5F, 4.0F, 0.1F).setVisible(() -> this.mode.is("Ripple"));
   public final SliderSetting lifetime = new SliderSetting(this, "Life Time", 1.2F, 0.3F, 3.0F, 0.1F).setVisible(() -> this.mode.is("Ripple"));
   public final BooleanSetting useCustomColor = new BooleanSetting(this, "Custom Color", false).setVisible(() -> this.mode.is("Ripple"));
   public final ColorSetting color1 = new ColorSetting(this, "Color 1", new Color(180, 60, 255, 255).getRGB())
      .setVisible(() -> this.mode.is("Ripple") && this.useCustomColor.getValue());
   public final ColorSetting color2 = new ColorSetting(this, "Color 2", new Color(110, 20, 240, 255).getRGB())
      .setVisible(() -> this.mode.is("Ripple") && this.useCustomColor.getValue());
   public final BooleanSetting selfOnly = new BooleanSetting(this, "Only Self", true).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final SliderSetting newRadius = new SliderSetting(this, "New Radius", 3.5F, 1.0F, 10.0F, 0.1F).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final SliderSetting newDuration = new SliderSetting(this, "Duration", 0.8F, 0.2F, 3.0F, 0.1F).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final SliderSetting ringWidth = new SliderSetting(this, "Ring Width", 0.35F, 0.05F, 1.5F, 0.05F).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final SliderSetting distortion = new SliderSetting(this, "Distortion", 0.75F, 0.0F, 2.0F, 0.05F).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final SliderSetting glowIntensity = new SliderSetting(this, "Glow", 1.5F, 0.0F, 4.0F, 0.1F).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final BooleanSetting themeColor = new BooleanSetting(this, "Theme Color", true).setVisible(() -> this.mode.is("Vibrant Glow"));
   public final ColorSetting circleColor = new ColorSetting(this, "Circle Color", -9830145)
      .setVisible(() -> this.mode.is("Vibrant Glow") && !this.themeColor.getValue());
   private static JumpCircle instance;
   private final List<JumpCircle.Ring> circles = new CopyOnWriteArrayList<>();
   private final List<JumpCircle.NewRing> newCircles = new CopyOnWriteArrayList<>();
   private final JumpCirclePipeline pipeline = new JumpCirclePipeline();
   private final JumpCircleNewPipeline newPipeline = new JumpCircleNewPipeline();
   private long startMillis = -1L;
   private boolean wasOnGround = true;
   private final List<ShockwaveFx.Wave> waves = new CopyOnWriteArrayList<>();
   private final List<ShockwaveFx.Ripple> ripples = new CopyOnWriteArrayList<>();
   private final Map<Integer, long[]> groundState = new HashMap<>();
   private final Map<Integer, Double> airPeak = new HashMap<>();
   public static long testNow = -1L;

   private boolean ground() {
      return this.blocks() || this.mode.is("<removed ripple>");
   }

   private boolean blocks() {
      return this.mode.is("Shockwave") || this.mode.is("Stomp") || this.mode.is("Ground Ripple") || this.mode.is("Domino");
   }

   private int glowColor() {
      return this.groundTheme.getValue() ? ShockwaveFx.mix(ColorUtil.getClientColor1(0), -29456, 0.35F) : this.groundGlow.getValue();
   }

   private int tileColor() {
      return this.groundTheme.getValue() ? ShockwaveFx.mix(ColorUtil.getClientColor1(0), -4939521, 0.5F) : this.groundTile.getValue();
   }

   private void groundHit(PlayerEntity p, long now) {
      this.groundHit(p, now, 1.0F);
   }

   private void groundHit(PlayerEntity p, long now, float power) {
      long[] st = this.groundState.computeIfAbsent(p.getId(), k -> new long[]{1L, 0L, 0L});
      if (now < st[2] || now - st[2] >= 200L) {
         st[2] = now;
         Vec3d at = p.getEntityPos();
         if (this.blocks()) {
            int shape = this.swShape.is("Diamond") ? 1 : (this.swShape.is("Square") ? 2 : 0);
            int kind = this.mode.is("Stomp") ? 1 : (this.mode.is("Ground Ripple") ? 2 : (this.mode.is("Domino") ? 3 : 0));
            float reach = kind == 1 ? 0.6F : (kind == 3 ? 0.85F : 1.0F);
            float time = kind == 2 ? 1.35F : (kind == 1 ? 1.1F : 1.0F);
            float lift = kind == 0 && !this.swLift.getValue() ? 0.0F : this.swLiftHeight.getValue();
            float big = (float)Math.pow(power, 0.6);
            this.waves
               .add(
                  ShockwaveFx.makeWave(
                     at,
                     now,
                     new ShockwaveFx.Style(
                        kind,
                        this.swRadius.getValue() * reach * big,
                        this.swDuration.getValue() * time * (0.85F + 0.15F * big),
                        shape,
                        this.swFill.getValue(),
                        Math.min(2.0F, this.swEdge.getValue() * (0.8F + 0.2F * power)),
                        this.swGrid.getValue(),
                        this.swBump.getValue(),
                        this.glowColor(),
                        this.tileColor(),
                        this.swTerrain.getValue(),
                        lift * power,
                        Math.round(this.stCracks.getValue())
                     )
                  )
               );
            if (this.swDust.getValue()) {
               ShockwaveFx.dust(at);
            }
         } else {
            this.ripples
               .add(
                  new ShockwaveFx.Ripple(at, now, this.rpRadius.getValue(), this.rpDuration.getValue(), Math.round(this.rpRings.getValue()), this.glowColor())
               );
         }
      }
   }

   private void watchLandings(long now) {
      boolean land = this.trigger.is("Land") || this.trigger.is("Both");

      for (PlayerEntity p : mc.world.getPlayers()) {
         if (p == mc.player || this.groundEveryone.getValue()) {
            long[] st = this.groundState.computeIfAbsent(p.getId(), k -> new long[]{1L, 0L, 0L});
            boolean on = p.isOnGround();
            if (st[0] == 1L && !on) {
               st[1] = now;
               this.airPeak.put(p.getId(), p.getY());
            }

            if (!on) {
               this.airPeak.merge(p.getId(), p.getY(), Math::max);
            }

            if (st[0] == 0L && on && land && now - st[1] >= 150L) {
               double fall = this.airPeak.getOrDefault(p.getId(), p.getY()) - p.getY();
               float power = this.fallPower.getValue() ? (float)Math.max(0.8, Math.min(2.0, 0.8 + (fall - 1.25) / 5.0)) : 1.0F;
               this.groundHit(p, now, power);
            }

            st[0] = on ? 1L : 0L;
         }
      }
   }

   public static void worldPass(Vec3d cam) {
      JumpCircle jc = instance;
      if (jc != null && jc.isEnabled() && jc.ground() && jc.blocks()) {
         ShockwaveFx.lifted(new Matrix4f(), cam, jc.waves, now());
      }
   }

   private static long now() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }

   public void testGroundHit() {
      this.groundState.clear();
      if (mc.player != null) {
         this.groundHit(mc.player, now());
      }
   }

   public JumpCircle() {
      instance = this;
   }

   public static JumpCircle getInstance() {
      return instance;
   }

   @Override
   protected void onDisable() {
      this.startMillis = -1L;
      this.circles.clear();
      this.newCircles.clear();
      this.waves.clear();
      this.ripples.clear();
      this.groundState.clear();
      this.airPeak.clear();
   }

   @EventHandler
   public void onJump(EventJump e) {
      if (this.ground()) {
         if ((this.trigger.is("Jump") || this.trigger.is("Both"))
            && e.getPlayer() != null
            && (e.getPlayer() == mc.player || this.groundEveryone.getValue())) {
            this.groundHit(e.getPlayer(), now());
         }
      } else if (this.mode.is("Vibrant Glow")) {
         this.var141(e);
      } else if (e.getPlayer() == mc.player) {
         this.var15();
      }
   }

   @EventHandler(
      priority = 500
   )
   public void onRender(EventRender3D e) {
      if (mc.player != null && mc.world != null) {
         if (this.ground()) {
            this.circles.clear();
            this.newCircles.clear();
            long now = now();
            this.watchLandings(now);
            this.waves.removeIf(w -> !w.alive(now));
            this.ripples.removeIf(r -> !r.alive(now));
            if (!this.blocks()) {
               this.waves.clear();
            }

            if (!this.mode.is("<removed ripple>")) {
               this.ripples.clear();
            }

            ShockwaveFx.render(e.getMatrixStack().peek().getPositionMatrix(), mc.gameRenderer.getCamera().getCameraPos(), this.waves, this.ripples, now);
            return;
         }

         this.waves.clear();
         this.ripples.clear();
         if (this.mode.is("Vibrant Glow")) {
            this.circles.clear();
            this.var142();
            this.var143();
         } else {
            this.newCircles.clear();
            boolean onGround = mc.player.isOnGround();
            if (this.wasOnGround && !onGround && mc.player.getVelocity().y > 0.02) {
               this.var15();
            }

            this.wasOnGround = onGround;
            this.circles.removeIf(c -> !c.var14());
            this.var16();
         }
      }
   }

   private void var141(EventJump e) {
      if (e.getPlayer() != null && (!this.selfOnly.getValue() || e.getPlayer() == mc.player)) {
         Vec3d pos = e.getPlayer().getEntityPos();
         int color = this.themeColor.getValue() ? ColorUtil.getClientColor1(0) : this.circleColor.getValue();
         this.newCircles
            .add(
               new JumpCircle.NewRing(
                  pos,
                  System.currentTimeMillis(),
                  (long)(this.newDuration.getValue() * 1000.0F),
                  this.newRadius.getValue(),
                  this.ringWidth.getValue(),
                  this.distortion.getValue(),
                  this.glowIntensity.getValue(),
                  color
               )
            );
      }
   }

   private void var142() {
      long now = System.currentTimeMillis();
      this.newCircles.removeIf(c -> now - c.spawnTime >= c.maxLifetime);
   }

   private void var143() {
      if (!this.newCircles.isEmpty()) {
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
                  } catch (Throwable var18) {
                  }

                  float fovRad = (float)Math.toRadians(dynamicFov);
                  float aspect = (float)fw / fh;
                  float farPlane = mc.gameRenderer.getFarPlaneDistance();
                  Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, 0.05F, farPlane);
                  Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation()).invert();
                  Matrix4f invProj = new Matrix4f(projMatrix).invert();
                  Matrix4f invView = new Matrix4f(viewMatrix).invert();
                  this.newPipeline.render(colorView, colorView, depthView, fw, fh, timeSeconds, new ArrayList<>(this.newCircles), invProj, invView, camPos);
               }
            }
         }
      }
   }

   private void var15() {
      if (mc.player != null && mc.world != null) {
         Vec3d pos = mc.player.getEntityPos();
         if (!this.circles.isEmpty()) {
            JumpCircle.Ring last = this.circles.get(this.circles.size() - 1);
            if (System.currentTimeMillis() - last.start < 180L) {
               return;
            }
         }

         double yBelow = this.var17(pos.add(0.0, 0.1, 0.0), 3.5);
         double y = Double.isFinite(yBelow) ? yBelow + 0.015 : pos.y + 0.015;
         this.circles.add(new JumpCircle.Ring(new Vec3d(pos.x, y, pos.z)));
      }
   }

   private void var16() {
      if (!this.circles.isEmpty() && mc.player != null && mc.world != null) {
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
                  } catch (Throwable var18) {
                  }

                  float fovRad = (float)Math.toRadians(dynamicFov);
                  float aspect = (float)fw / fh;
                  float farPlane = mc.gameRenderer.getFarPlaneDistance();
                  Matrix4f projMatrix = new Matrix4f().setPerspective(fovRad, aspect, 0.05F, farPlane);
                  Matrix4f viewMatrix = new Matrix4f().rotation(cam.getRotation()).invert();
                  Matrix4f invProj = new Matrix4f(projMatrix).invert();
                  Matrix4f invView = new Matrix4f(viewMatrix).invert();
                  this.pipeline
                     .render(
                        colorView,
                        colorView,
                        depthView,
                        fw,
                        fh,
                        timeSeconds,
                        this.circles,
                        0.25F,
                        true,
                        1,
                        2.0F,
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

   private double var17(Vec3d origin, double max) {
      if (mc.world == null) {
         return Double.NaN;
      } else {
         for (double dy = 0.0; dy <= max; dy += 0.05) {
            Vec3d p = origin.subtract(0.0, dy, 0.0);
            BlockPos pos = BlockPos.ofFloored(p);
            BlockState state = mc.world.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(mc.world, pos);
            if (!shape.isEmpty()) {
               Box box = shape.getBoundingBox();
               return pos.getY() + box.maxY;
            }
         }

         return Double.NaN;
      }
   }

   @Environment(EnvType.CLIENT)
   public static class NewRing implements JumpCircleNewPipeline.RingData {
      private final Vec3d origin;
      private final long spawnTime;
      private final long maxLifetime;
      private final float maxRadius;
      private final float ringWidth;
      private final float distortion;
      private final float glow;
      private final int color;

      public NewRing(Vec3d origin, long spawnTime, long maxLifetime, float maxRadius, float ringWidth, float distortion, float glow, int color) {
         this.origin = origin;
         this.spawnTime = spawnTime;
         this.maxLifetime = maxLifetime;
         this.maxRadius = maxRadius;
         this.ringWidth = ringWidth;
         this.distortion = distortion;
         this.glow = glow;
         this.color = color;
      }

      @Override
      public Vec3d var130() {
         return this.origin;
      }

      @Override
      public float var131() {
         float p = (float)(System.currentTimeMillis() - this.spawnTime) / (float)this.maxLifetime;
         return MathHelper.clamp(p, 0.0F, 1.0F);
      }

      @Override
      public int var132() {
         return this.color;
      }

      @Override
      public float var133() {
         return this.maxRadius;
      }

      @Override
      public float var134() {
         return this.distortion;
      }

      @Override
      public float var135() {
         return this.glow;
      }

      @Override
      public float var136() {
         return this.ringWidth;
      }
   }

   @Environment(EnvType.CLIENT)
   public class Ring implements JumpCirclePipeline.CircleData {
      private final Vec3d pos;
      private final long start = System.currentTimeMillis();
      private final float startSize = 0.1F;

      public Ring(Vec3d pos) {
         this.pos = pos;
      }

      private long var11() {
         return Math.max(50L, (long)(JumpCircle.this.lifetime.getValue() * 1000.0F / 1.0F));
      }

      private float var12() {
         return Math.min(1.0F, (float)(System.currentTimeMillis() - this.start) / (float)this.var11());
      }

      private float var13(float x) {
         float i = 1.0F - x;
         return 1.0F - i * i * i * i;
      }

      private boolean var14() {
         return System.currentTimeMillis() - this.start <= this.var11();
      }

      @Override
      public Vector3f var1() {
         return new Vector3f((float)this.pos.x, (float)this.pos.y, (float)this.pos.z);
      }

      @Override
      public float var2() {
         return 0.1F + (JumpCircle.this.radiusSize.getValue() - 0.1F) * this.var13(this.var12());
      }

      @Override
      public int var3() {
         return JumpCircle.this.useCustomColor.getValue() ? JumpCircle.this.color1.getValue() : ColorUtil.getClientColor1(0);
      }

      @Override
      public int var4() {
         return JumpCircle.this.useCustomColor.getValue() ? JumpCircle.this.color2.getValue() : ColorUtil.getClientColor1(180);
      }

      @Override
      public float var5() {
         float p = this.var12();
         return (1.0F - p) * (1.0F - p);
      }

      @Override
      public float var6() {
         return this.var12();
      }
   }
}
