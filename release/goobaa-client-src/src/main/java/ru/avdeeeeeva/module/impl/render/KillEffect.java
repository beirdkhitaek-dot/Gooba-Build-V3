package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.manager.event_impl.AttackEvent;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Kill Effect",
   desc = "Glowing effects where the players you kill die",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class KillEffect extends Module {
   public final ModeSetting effect = new ModeSetting(this, "Effect", "Afterglow", "Scan Dissipate", "Vortex", "Ascend");
   public final SliderSetting length = new SliderSetting(this, "Length", 1.0F, 0.5F, 2.5F, 0.05F);
   public final SliderSetting brightness = new SliderSetting(this, "Brightness", 1.0F, 0.3F, 2.0F, 0.05F);
   public final BooleanSetting hideBody = new BooleanSetting(this, "Hide Body", true);
   public final BooleanSetting onlyMyKills = new BooleanSetting(this, "Only My Kills", true);
   public final BooleanSetting playersOnly = new BooleanSetting(this, "Players Only", true);
   public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Custom");
   public final ColorSetting customColor = new ColorSetting(this, "Custom Color", -4956929).setVisible(() -> this.colorMode.is("Custom"));
   public final BooleanSetting gradientMix = new BooleanSetting(this, "Gradient Mix", true).setVisible(() -> this.colorMode.is("Theme"));
   private static final double[][] PLAYER_PARTS = new double[][]{
      {-4.0, 0.0, 0.0, 12.0, -2.0, 2.0},
      {0.0, 4.0, 0.0, 12.0, -2.0, 2.0},
      {-4.0, 4.0, 12.0, 24.0, -2.0, 2.0},
      {-8.0, -4.0, 12.0, 24.0, -2.0, 2.0},
      {4.0, 8.0, 12.0, 24.0, -2.0, 2.0},
      {-4.0, 4.0, 24.0, 32.0, -4.0, 4.0}
   };
   private static final int ROUND = 18;
   private final Map<Integer, Long> hitTimes = new HashMap<>();
   private final Set<Integer> done = new HashSet<>();
   private final List<KillEffect.Fx> effects = new CopyOnWriteArrayList<>();
   private static final RenderPipeline PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "kill_effect"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer LAYER = RenderLayer.of("goobaa_kill_effect", RenderSetup.builder(PIPELINE).expectedBufferSize(262144).build());
   private final BufferAllocator allocator = new BufferAllocator(1048576);
   public static long testNow = -1L;

   private static long now() {
      return testNow >= 0L ? testNow : System.currentTimeMillis();
   }

   public void testKill(LivingEntity living) {
      this.trigger(living);
   }

   @Override
   protected void onDisable() {
      this.effects.clear();
      this.hitTimes.clear();
      this.done.clear();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.onDisable();
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (event.getTarget() instanceof LivingEntity target) {
         this.hitTimes.put(target.getId(), System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.world != null && mc.player != null) {
         long now = System.currentTimeMillis();
         this.hitTimes.values().removeIf(time -> now - time > 6000L);

         for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof LivingEntity living
               && entity != mc.player
               && !this.done.contains(entity.getId())
               && (!this.playersOnly.getValue() || entity instanceof PlayerEntity)) {
               boolean mine = this.hitTimes.containsKey(entity.getId());
               if ((!this.onlyMyKills.getValue() || mine)
                  && (this.onlyMyKills.getValue() || !(entity.squaredDistanceTo(mc.player) > 4096.0))
                  && (living.isDead() || living.getHealth() <= 0.0F)) {
                  this.done.add(entity.getId());
                  this.hitTimes.remove(entity.getId());
                  this.trigger(living);
               }
            }
         }

         this.done.removeIf(id -> mc.world.getEntityById(id) == null);
      }
   }

   private void trigger(LivingEntity living) {
      KillEffect.Body body = new KillEffect.Body(
         living.getEntityPos(),
         living.bodyYaw,
         living.headYaw,
         Math.max(0.5, (double)living.getHeight()),
         Math.max(0.3, (double)living.getWidth()),
         living instanceof PlayerEntity
      );
      String type = this.effect.getValue();
      double scale = this.length.getValue().floatValue();
      Random random = new Random();

      KillEffect.Spark[] sparks = switch (type) {
         case "Afterglow" -> this.afterglowSparks(body, random, scale);
         case "Scan Dissipate" -> this.scanSparks(body, random, scale);
         case "Vortex" -> this.vortexSparks(body, random, scale);
         default -> this.ascendSparks(body, random, scale);
      };

      double duration = switch (type) {
         case "Vortex", "Ascend" -> 2.0;
         default -> 1.8;
      } * scale;
      PixelDissolve.Body pixels = type.equals("Afterglow") ? PixelDissolve.capture(living, mc.getRenderTickCounter().getTickProgress(true), scale) : null;
      if (pixels != null) {
         duration = Math.max(duration, pixels.duration() + 0.2);
      }

      this.effects.add(new KillEffect.Fx(type, body, duration, sparks, pixels));
      if (this.hideBody.getValue() && mc.world != null) {
         mc.world.removeEntity(living.getId(), RemovalReason.DISCARDED);
      }
   }

   private KillEffect.Spark[] afterglowSparks(KillEffect.Body body, Random r, double scale) {
      KillEffect.Spark[] sparks = new KillEffect.Spark[150];

      for (int i = 0; i < sparks.length; i++) {
         Vec3d start = body.sample(r);
         Vec3d out = new Vec3d(start.x - body.feet.x, 0.0, start.z - body.feet.z)
            .normalize()
            .multiply(0.15 + r.nextDouble() * 0.3);
         sparks[i] = new KillEffect.Spark(
            start,
            out.add(0.0, 0.45 + r.nextDouble() * 0.7, 0.0),
            r.nextDouble() * 0.5 * scale,
            (0.8 + r.nextDouble() * 0.7) * scale,
            0.06 + r.nextDouble() * 0.09,
            r.nextFloat(),
            r.nextDouble() * 6.28
         );
      }

      return sparks;
   }

   private KillEffect.Spark[] scanSparks(KillEffect.Body body, Random r, double scale) {
      KillEffect.Spark[] sparks = new KillEffect.Spark[170];
      double scanTime = 0.9900000000000001 * scale;

      for (int i = 0; i < sparks.length; i++) {
         double when = r.nextDouble() * scanTime;
         double y = body.height * (1.0 - easeInOut(when / scanTime));
         double angle = r.nextDouble() * Math.PI * 2.0;
         double radius = body.width * (0.25 + r.nextDouble() * 0.45);
         Vec3d start = body.feet.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
         Vec3d velocity = new Vec3d(Math.cos(angle) * 0.25, 0.35 + r.nextDouble() * 0.6, Math.sin(angle) * 0.25);
         sparks[i] = new KillEffect.Spark(start, velocity, when, (0.45 + r.nextDouble() * 0.45) * scale, 0.05 + r.nextDouble() * 0.07, r.nextFloat(), angle);
      }

      return sparks;
   }

   private KillEffect.Spark[] vortexSparks(KillEffect.Body body, Random r, double scale) {
      KillEffect.Spark[] sparks = new KillEffect.Spark[160];

      for (int i = 0; i < sparks.length; i++) {
         double angle = r.nextDouble() * Math.PI * 2.0;
         double radius = body.width * (0.6 + r.nextDouble() * 0.9);
         Vec3d start = new Vec3d(angle, r.nextDouble() * body.height * 0.6, radius);
         sparks[i] = new KillEffect.Spark(
            start,
            new Vec3d(3.5 + r.nextDouble() * 3.5, 0.5 + r.nextDouble() * 0.9, 0.0),
            r.nextDouble() * 0.5 * scale,
            (1.1 + r.nextDouble() * 0.5) * scale,
            0.05 + r.nextDouble() * 0.07,
            r.nextFloat(),
            angle
         );
      }

      return sparks;
   }

   private KillEffect.Spark[] ascendSparks(KillEffect.Body body, Random r, double scale) {
      KillEffect.Spark[] sparks = new KillEffect.Spark[70];

      for (int i = 0; i < sparks.length; i++) {
         Vec3d start = body.sample(r);
         sparks[i] = new KillEffect.Spark(
            start,
            new Vec3d((r.nextDouble() - 0.5) * 0.3, -0.2 - r.nextDouble() * 0.4, (r.nextDouble() - 0.5) * 0.3),
            r.nextDouble() * 1.4 * scale,
            (0.6 + r.nextDouble() * 0.5) * scale,
            0.04 + r.nextDouble() * 0.06,
            r.nextFloat(),
            r.nextDouble() * 6.28
         );
      }

      return sparks;
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      this.effects.removeIf(fxx -> fxx.t() > fxx.duration);
      if (!this.effects.isEmpty() && mc.gameRenderer != null) {
         Camera camera = mc.gameRenderer.getCamera();
         KillEffect.Draw d = new KillEffect.Draw();
         d.camera = camera.getCameraPos();
         d.m = event.getMatrixStack().peek().getPositionMatrix();
         Vector3f right = camera.getRotation().transform(new Vector3f(1.0F, 0.0F, 0.0F));
         Vector3f up = camera.getRotation().transform(new Vector3f(0.0F, 1.0F, 0.0F));
         d.right = new Vec3d(right.x, right.y, right.z);
         d.up = new Vec3d(up.x, up.y, up.z);
         boolean custom = this.colorMode.is("Custom");
         d.base = (custom ? this.customColor.getValue() : ColorUtil.getClientColor1(0)) & 16777215;
         InterFace hud = InterFace.getInstance();
         boolean mix = !custom && this.gradientMix.getValue() && hud != null && hud.gradient.getValue();
         d.second = mix ? hud.gradientColor.getValue() & 16777215 : d.base;
         d.mixAmount = mix ? Math.min(1.0F, hud.gradientStrength.getValue() / 50.0F) : 0.0F;
         d.bright = this.brightness.getValue();
         Immediate immediate = VertexConsumerProvider.immediate(this.allocator);
         d.b = immediate.getBuffer(LAYER);

         for (KillEffect.Fx fx : this.effects) {
            double t = fx.t();
            double p = MathHelper.clamp(t / fx.duration, 0.0, 1.0);
            String var16 = fx.type;
            switch (var16) {
               case "Afterglow":
                  this.afterglow(d, fx, t, p);
                  break;
               case "Scan Dissipate":
                  this.scan(d, fx, t, p);
                  break;
               case "Vortex":
                  this.vortex(d, fx, t, p);
                  break;
               default:
                  this.ascend(d, fx, t, p);
            }
         }

         immediate.draw(LAYER);
      }
   }

   private void afterglow(KillEffect.Draw d, KillEffect.Fx fx, double t, double p) {
      if (fx.pixels != null) {
         int burn = KillEffect.Draw.pastel(Palette.soft(d.base), 0.4F);
         PixelDissolve.render(fx.pixels, t, d.m, d.camera, burn, d.bright, (at, size, rgb, alpha) -> d.glow(at, size, rgb, alpha));
      } else {
         double fade = Math.max(0.0, 1.0 - p / 0.35);
         if (fade > 0.0) {
            this.body(d, fx.body, 0.0, Double.MAX_VALUE, (float)(0.6 * fade * fade), 0.0F);
         }
      }

      for (KillEffect.Spark s : fx.sparks) {
         double tau = t - s.delay;
         if (!(tau <= 0.0) && !(tau >= s.life)) {
            double q = tau / s.life;
            double swirl = Math.sin(tau * 3.0 + s.phase) * 0.12;
            Vec3d pos = s.start.add(s.velocity.multiply(tau)).add(swirl, 0.0, Math.cos(tau * 3.0 + s.phase) * 0.12);
            d.glow(pos, s.size * (1.0 - q * 0.6), d.color(s.mix), (float)Math.sin(Math.PI * Math.min(1.0, q * 1.4 + 0.15)));
         }
      }
   }

   private void scan(KillEffect.Draw d, KillEffect.Fx fx, double t, double p) {
      KillEffect.Body body = fx.body;
      double split = 0.55;
      double radius = body.width * 0.75;
      if (p < split) {
         double q = easeInOut(p / split);
         double lineY = body.height * (1.0 - q);
         this.body(d, body, 0.0, lineY, 0.42F, 0.0F);
         d.band(body.feet.add(0.0, lineY, 0.0), radius, 0.03, d.base, 1.0F);
         d.band(body.feet.add(0.0, lineY, 0.0), radius + 0.02, 0.12, d.base, 0.35F);
         d.disc(body.feet.add(0.0, lineY, 0.0), radius * 1.6, d.base, 0.35F);
      } else {
         double q = (p - split) / (1.0 - split);

         for (int i = 0; i < 2; i++) {
            double qi = q - i * 0.18;
            if (!(qi <= 0.0)) {
               double r = 0.3 + easeOut(qi) * 3.2;
               d.ring(body.feet.add(0.0, 0.02, 0.0), r, 0.22, d.color(i * 0.8F), (float)(Math.pow(1.0 - qi, 1.4) * (i == 0 ? 1.0 : 0.6)));
            }
         }

         d.disc(body.feet.add(0.0, 0.02, 0.0), 1.0, d.base, (float)(0.5 * (1.0 - q) * (1.0 - q)));
      }

      this.drift(d, fx, t);
   }

   private void vortex(KillEffect.Draw d, KillEffect.Fx fx, double t, double p) {
      KillEffect.Body body = fx.body;
      double fade = Math.max(0.0, 1.0 - p / 0.45);
      if (fade > 0.0) {
         this.body(d, body, 0.0, Double.MAX_VALUE, (float)(0.45 * fade), 0.0F);
      }

      for (KillEffect.Spark s : fx.sparks) {
         double tau = t - s.delay;
         if (!(tau <= 0.0) && !(tau >= s.life)) {
            double q = tau / s.life;
            double angle = s.start.x + s.velocity.x * tau;
            double radius = s.start.z * (1.0 - 0.75 * q);
            double y = s.start.y + s.velocity.y * tau * (1.0 + q);
            Vec3d pos = body.feet.add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            d.glow(pos, s.size, d.color(s.mix), (float)Math.sin(Math.PI * Math.min(1.0, q * 1.2 + 0.1)));
         }
      }

      if (p > 0.7) {
         double q = (p - 0.7) / 0.3;
         Vec3d top = body.feet.add(0.0, body.height + 0.6, 0.0);
         d.glow(top, 0.4 + q * 1.4, d.base, (float)(Math.sin(Math.PI * q) * 0.9));
         d.glow(top, 0.15 + q * 0.4, 16777215, (float)(Math.sin(Math.PI * q) * 0.6));
      }
   }

   private void ascend(KillEffect.Draw d, KillEffect.Fx fx, double t, double p) {
      KillEffect.Body body = fx.body;
      double lift = 2.4 * easeInOut(p);
      float alpha = (float)(Math.min(1.0, p / 0.12) * Math.pow(1.0 - p, 1.3));
      int ghost = KillEffect.Draw.pastel(d.base, 0.35F);
      this.body(d, body, lift, Double.MAX_VALUE, 0.24F * alpha, ghost, false);
      Vec3d halo = body.feet.add(0.0, body.height + 0.32 + lift, 0.0);
      int ring = KillEffect.Draw.pastel(d.base, 0.55F);
      d.band(halo, body.width * 0.5, 0.022, ring, alpha * 0.9F);
      d.band(halo, body.width * 0.5 + 0.02, 0.08, d.base, alpha * 0.25F);

      for (KillEffect.Spark s : fx.sparks) {
         double tau = t - s.delay;
         if (!(tau <= 0.0) && !(tau >= s.life)) {
            double q = tau / s.life;
            double liftThen = 2.4 * easeInOut(Math.min(1.0, s.delay / fx.duration));
            Vec3d pos = s.start.add(0.0, liftThen, 0.0).add(s.velocity.multiply(tau));
            d.glow(pos, s.size * 0.85, ghost, (float)(Math.sin(Math.PI * q) * 0.6));
         }
      }
   }

   private void drift(KillEffect.Draw d, KillEffect.Fx fx, double t) {
      for (KillEffect.Spark s : fx.sparks) {
         double tau = t - s.delay;
         if (!(tau <= 0.0) && !(tau >= s.life)) {
            double q = tau / s.life;
            Vec3d pos = s.start.add(s.velocity.multiply(tau));
            d.glow(pos, s.size * (1.0 - q * 0.5), d.color(s.mix), (float)(Math.sin(Math.PI * Math.min(1.0, q + 0.2)) * 0.9));
         }
      }
   }

   private void body(KillEffect.Draw d, KillEffect.Body body, double lift, double clipY, float alpha, float mix) {
      this.body(d, body, lift, clipY, alpha, d.color(mix), true);
   }

   private void body(KillEffect.Draw d, KillEffect.Body body, double lift, double clipY, float alpha, int color, boolean halo) {
      if (!(alpha <= 0.01F)) {
         BodySilhouette s = BodySilhouette.of(body.feet.add(0.0, lift, 0.0), body.bodyYaw, body.headYaw, body.height, body.width, body.player, d.camera);
         if (s != null) {
            double clip = clipY == Double.MAX_VALUE ? Double.MAX_VALUE : clipY / body.height;
            s.fill(d, color, alpha, clip);
            s.contour(d, color, 0.008, 0.03, Math.min(1.0F, alpha * 1.3F), false, clip);
            if (halo) {
               s.contour(d, color, 0.035, 0.08, alpha * 0.4F, false, clip);
            }
         }
      }
   }

   private static double easeOut(double x) {
      x = MathHelper.clamp(x, 0.0, 1.0);
      return 1.0 - Math.pow(1.0 - x, 3.0);
   }

   private static double easeInOut(double x) {
      x = MathHelper.clamp(x, 0.0, 1.0);
      return x * x * (3.0 - 2.0 * x);
   }

   private record Body(Vec3d feet, float bodyYaw, float headYaw, double height, double width, boolean player) {
      double px() {
         return this.height / 32.0;
      }

      double[][] parts() {
         if (this.player) {
            return KillEffect.PLAYER_PARTS;
         } else {
            double w = this.width * 0.5 / this.px();
            return new double[][]{{-w, w, 0.0, 32.0, -w, w}};
         }
      }

      float yawOf(int part) {
         return this.player && part == KillEffect.PLAYER_PARTS.length - 1 ? this.headYaw : this.bodyYaw;
      }

      Vec3d sample(Random random) {
         double[][] parts = this.parts();
         int index = random.nextInt(parts.length);
         double[] p = parts[index];
         double x = MathHelper.lerp(random.nextDouble(), p[0], p[1]) * this.px();
         double y = MathHelper.lerp(random.nextDouble(), p[2], p[3]) * this.px();
         double z = MathHelper.lerp(random.nextDouble(), p[4], p[5]) * this.px();
         double rad = Math.toRadians(this.yawOf(index));
         double fx = -Math.sin(rad);
         double fz = Math.cos(rad);
         return this.feet.add(-fz * x + fx * z, y, fx * x + fz * z);
      }
   }

   private static final class Draw implements BodySilhouette.Pen {
      VertexConsumer b;
      Matrix4f m;
      Vec3d camera;
      Vec3d right;
      Vec3d up;
      int base;
      int second;
      float mixAmount;
      float bright;

      int color(float mix) {
         float t = mix * this.mixAmount;
         int r = Math.round((this.base >> 16 & 0xFF) + ((this.second >> 16 & 0xFF) - (this.base >> 16 & 0xFF)) * t);
         int g = Math.round((this.base >> 8 & 0xFF) + ((this.second >> 8 & 0xFF) - (this.base >> 8 & 0xFF)) * t);
         int bl = Math.round((this.base & 0xFF) + ((this.second & 0xFF) - (this.base & 0xFF)) * t);
         return r << 16 | g << 8 | bl;
      }

      @Override
      public int argb(int rgb, float alpha) {
         return MathHelper.clamp(Math.round(alpha * this.bright * 255.0F), 0, 255) << 24 | rgb;
      }

      @Override
      public void v(Vec3d world, int c) {
         this.b
            .vertex(
               this.m,
               (float)(world.x - this.camera.x),
               (float)(world.y - this.camera.y),
               (float)(world.z - this.camera.z)
            )
            .color(c);
      }

      @Override
      public void ribbon(Vec3d a, Vec3d b, double width, int rgb, float alpha, boolean core) {
         Vec3d side = b.subtract(a).crossProduct(a.add(b).multiply(0.5).subtract(this.camera));
         double length = side.length();
         if (!(length < 1.0E-9)) {
            Vec3d s = side.multiply(width / length);
            int mid = this.argb(rgb, alpha);
            this.v(a.subtract(s), rgb);
            this.v(b.subtract(s), rgb);
            this.v(b, mid);
            this.v(a, mid);
            this.v(a, mid);
            this.v(b, mid);
            this.v(b.add(s), rgb);
            this.v(a.add(s), rgb);
         }
      }

      void glow(Vec3d at, double size, int rgb, float alpha) {
         if (!(alpha <= 0.01F)) {
            this.disk(at, size * 0.7, rgb, alpha * 0.45F);
            this.disk(at, size * 0.26, lerpWhite(rgb), alpha * 0.6F);
         }
      }

      private void disk(Vec3d at, double size, int rgb, float alpha) {
         double[] radius = new double[]{0.0, 0.3, 0.62, 1.0};
         float[] falloff = new float[]{1.0F, 0.72F, 0.22F, 0.0F};

         for (int i = 0; i < 18; i++) {
            double a0 = i * Math.PI * 2.0 / 18.0;
            double a1 = (i + 1) * Math.PI * 2.0 / 18.0;
            Vec3d d0 = this.right.multiply(Math.cos(a0)).add(this.up.multiply(Math.sin(a0)));
            Vec3d d1 = this.right.multiply(Math.cos(a1)).add(this.up.multiply(Math.sin(a1)));

            for (int k = 0; k < radius.length - 1; k++) {
               int cIn = this.argb(rgb, alpha * falloff[k]);
               int cOut = this.argb(rgb, alpha * falloff[k + 1]);
               this.v(at.add(d0.multiply(radius[k] * size)), cIn);
               this.v(at.add(d0.multiply(radius[k + 1] * size)), cOut);
               this.v(at.add(d1.multiply(radius[k + 1] * size)), cOut);
               this.v(at.add(d1.multiply(radius[k] * size)), cIn);
            }
         }
      }

      static int pastel(int rgb, float amount) {
         int r = Math.round((rgb >> 16 & 0xFF) + (255 - (rgb >> 16 & 0xFF)) * amount);
         int g = Math.round((rgb >> 8 & 0xFF) + (255 - (rgb >> 8 & 0xFF)) * amount);
         int b = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * amount);
         return r << 16 | g << 8 | b;
      }

      private static int lerpWhite(int rgb) {
         int r = ((rgb >> 16 & 0xFF) + 255) / 2;
         int g = ((rgb >> 8 & 0xFF) + 255) / 2;
         int b = ((rgb & 0xFF) + 255) / 2;
         return r << 16 | g << 8 | b;
      }

      void band(Vec3d center, double radius, double half, int rgb, float alpha) {
         this.wall(center.add(0.0, -half, 0.0), center, radius, rgb, 0.0F, alpha);
         this.wall(center, center.add(0.0, half, 0.0), radius, rgb, alpha, 0.0F);
      }

      private void wall(Vec3d bottom, Vec3d top, double radius, int rgb, float alphaBottom, float alphaTop) {
         int c0 = this.argb(rgb, alphaBottom);
         int c1 = this.argb(rgb, alphaTop);
         int segments = 40;

         for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0 / segments;
            double a1 = (i + 1) * Math.PI * 2.0 / segments;
            this.v(bottom.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius), c0);
            this.v(bottom.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius), c0);
            this.v(top.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius), c1);
            this.v(top.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius), c1);
         }
      }

      void ring(Vec3d center, double radius, double width, int rgb, float alpha) {
         this.ringIn(center, new Vec3d(1.0, 0.0, 0.0), new Vec3d(0.0, 0.0, 1.0), radius, width, rgb, alpha);
      }

      void ringIn(Vec3d center, Vec3d u, Vec3d w, double radius, double width, int rgb, float alpha) {
         if (!(alpha <= 0.01F)) {
            int mid = this.argb(rgb, alpha);
            int segments = 56;
            double inner = Math.max(0.0, radius - width);
            double outer = radius + width;

            for (int i = 0; i < segments; i++) {
               double a0 = i * Math.PI * 2.0 / segments;
               double a1 = (i + 1) * Math.PI * 2.0 / segments;
               Vec3d d0 = u.multiply(Math.cos(a0)).add(w.multiply(Math.sin(a0)));
               Vec3d d1 = u.multiply(Math.cos(a1)).add(w.multiply(Math.sin(a1)));
               this.v(center.add(d0.multiply(inner)), rgb);
               this.v(center.add(d1.multiply(inner)), rgb);
               this.v(center.add(d1.multiply(radius)), mid);
               this.v(center.add(d0.multiply(radius)), mid);
               this.v(center.add(d0.multiply(radius)), mid);
               this.v(center.add(d1.multiply(radius)), mid);
               this.v(center.add(d1.multiply(outer)), rgb);
               this.v(center.add(d0.multiply(outer)), rgb);
            }
         }
      }

      void disc(Vec3d center, double radius, int rgb, float alpha) {
         if (!(alpha <= 0.01F)) {
            int mid = this.argb(rgb, alpha);
            int segments = 40;

            for (int i = 0; i < segments; i++) {
               double a0 = i * Math.PI * 2.0 / segments;
               double a1 = (i + 1) * Math.PI * 2.0 / segments;
               this.v(center, mid);
               this.v(center.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius), rgb);
               this.v(center.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius), rgb);
               this.v(center, mid);
            }
         }
      }
   }

   private static final class Fx {
      final String type;
      final KillEffect.Body body;
      final long start;
      final double duration;
      final KillEffect.Spark[] sparks;
      final PixelDissolve.Body pixels;

      Fx(String type, KillEffect.Body body, double duration, KillEffect.Spark[] sparks, PixelDissolve.Body pixels) {
         this.type = type;
         this.body = body;
         this.start = KillEffect.now();
         this.duration = duration;
         this.sparks = sparks;
         this.pixels = pixels;
      }

      double t() {
         return (KillEffect.now() - this.start) / 1000.0;
      }
   }

   private record Spark(Vec3d start, Vec3d velocity, double delay, double life, double size, float mix, double phase) {
   }
}
