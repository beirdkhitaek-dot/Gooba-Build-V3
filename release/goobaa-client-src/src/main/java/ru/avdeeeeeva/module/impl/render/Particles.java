package ru.avdeeeeeva.module.impl.render;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.AttackEvent;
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
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ClientLayers;

@ModuleInfo(
   name = "Particles",
   desc = "Particles",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class Particles extends Module {
   private static final Identifier STAR_TEXTURE = Identifier.of("client", "textures/particles/particle_star.png");
   private static final Identifier HEART_TEXTURE = Identifier.of("client", "textures/particles/particle_heart.png");
   private static final Identifier DOLLAR_TEXTURE = Identifier.of("client", "textures/particles/particle_dollar.png");
   private static final Identifier BLOOM_TEXTURE = Identifier.of("client", "textures/particles/particle_bloom.png");
   private static final Identifier SPARKLE_TEXTURE = Identifier.of("client", "textures/particles/particle_sparkle.png");
   public final ModeSetting type = new ModeSetting(this, "Particle Type", "Stars", "Hearts", "Dollars", "Bloom", "Sparkle");
   public final ModeSetting formation = new ModeSetting(this, "Formation", "Burst", "Ring", "Sphere", "Spiral", "Helix", "Fountain", "Rain");
   public final MultiBooleanSetting reason = new MultiBooleanSetting(
      this,
      "Spawn Reason",
      new BooleanSetting("Idle", false),
      new BooleanSetting("Running", false),
      new BooleanSetting("Attack", true),
      new BooleanSetting("Pearl Flight", false),
      new BooleanSetting("Trident Flight", false),
      new BooleanSetting("Totem Pop", true),
      new BooleanSetting("Around", false)
   );
   public final SliderSetting count = new SliderSetting(this, "Count", 10.0F, 2.0F, 40.0F, 1.0F);
   public final SliderSetting worldRadius = new SliderSetting(this, "Radius", 12.0F, 4.0F, 32.0F, 1.0F).setVisible(() -> this.reason.getValue("Around"));
   public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
   public final BooleanSetting themeColor = new BooleanSetting(this, "Theme Color", true);
   public final ColorSetting color = new ColorSetting(this, "Color", new Color(0, 180, 255, 255).getRGB()).setVisible(() -> !this.themeColor.getValue());
   private final ArrayList<Particles.ParticleData> particles = new ArrayList<>();
   private final Random rnd = new Random();
   private BufferAllocator allocator;
   private Immediate imm;

   @Override
   protected void onDisable() {
      synchronized (this.particles) {
         this.particles.clear();
      }

      if (this.allocator != null) {
         this.allocator.close();
         this.allocator = null;
         this.imm = null;
      }
   }

   private Identifier getTexture() {
      String var1 = this.type.getValue();

      return switch (var1) {
         case "Hearts" -> HEART_TEXTURE;
         case "Dollars" -> DOLLAR_TEXTURE;
         case "Bloom" -> BLOOM_TEXTURE;
         case "Sparkle" -> SPARKLE_TEXTURE;
         default -> STAR_TEXTURE;
      };
   }

   private int particleColor() {
      return this.themeColor.getValue() ? ColorUtil.getClientColor1(0) : this.color.getValue();
   }

   private boolean isPositionInBlock(Vec3d position) {
      if (mc.world != null && mc.player != null) {
         BlockPos blockPos = BlockPos.ofFloored(position);
         if (mc.world.getBlockState(blockPos).isSolidBlock(mc.world, blockPos)) {
            return true;
         } else {
            RaycastContext context = new RaycastContext(mc.player.getEyePos(), position, ShapeType.COLLIDER, FluidHandling.NONE, mc.player);
            BlockHitResult result = mc.world.raycast(context);
            return result.getType() == Type.BLOCK;
         }
      } else {
         return true;
      }
   }

   private float random(float min, float max) {
      return min + this.rnd.nextFloat() * (max - min);
   }

   private boolean isMoving() {
      if (mc.player != null && mc.player.input != null) {
         Vec2f move = mc.player.input.getMovementInput();
         return move.x != 0.0F || move.y != 0.0F;
      } else {
         return false;
      }
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (mc.player != null && mc.world != null && this.reason.getValue("Attack")) {
         Entity target = event.getTarget();
         if (target != null) {
            if (!this.formation.is("Burst")) {
               this.spawnFormation(target.getX(), target.getY(), target.getZ(), target.getHeight(), 35, -1, 1100L, 0.5F);
            } else {
               for (int i = 0; i < 35; i++) {
                  double targetX = target.getX() + this.random(-0.4F, 0.4F);
                  double targetY = target.getY() + this.random(-0.4F, target.getHeight() + 0.4F);
                  double targetZ = target.getZ() + this.random(-0.4F, 0.4F);
                  if (!this.isPositionInBlock(new Vec3d(targetX, targetY, targetZ))) {
                     float baseMx = this.random(-0.8F, 0.8F) * 2.0F;
                     float baseMy = this.random(-0.25F, 1.4F);
                     float baseMz = this.random(-0.8F, 0.8F) * 2.0F;
                     Vec3d velocity = new Vec3d(baseMx * 0.075F, baseMy * 0.075F, baseMz * 0.075F);
                     long life = (long)this.random(1000.0F, 1200.0F);
                     this.addParticle(targetX, targetY, targetZ, velocity, this.particleColor(), 0.3F, life, 0.5F, 7.0E-4);
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      if (mc.world != null
         && mc.player != null
         && !e.isSend()
         && this.reason.getValue("Totem Pop")
         && e.getPacket() instanceof EntityStatusS2CPacket packet
         && packet.getStatus() == 35) {
         Entity entity = packet.getEntity(mc.world);
         if (entity == null) {
            return;
         }

         double centerX = entity.getX();
         double centerY = entity.getY() + entity.getHeight() / 2.0;
         double centerZ = entity.getZ();
         if (!this.formation.is("Burst")) {
            this.spawnFormation(entity.getX(), entity.getY(), entity.getZ(), entity.getHeight(), 50, -2, 1750L, 2.0F);
            return;
         }

         for (int i = 0; i < 50; i++) {
            double theta = this.rnd.nextDouble() * 2.0 * Math.PI;
            double phi = this.rnd.nextDouble() * Math.PI;
            double speed = (this.rnd.nextDouble() * 0.5 + 0.5) * 0.1;
            double vx = Math.sin(phi) * Math.cos(theta) * speed;
            double vy = Math.sin(phi) * Math.sin(theta) * speed;
            double vz = Math.cos(phi) * speed;
            double spawnX = centerX + this.random(-0.3F, 0.3F);
            double spawnY = centerY + this.random(-0.3F, 0.3F);
            double spawnZ = centerZ + this.random(-0.3F, 0.3F);
            if (!this.isPositionInBlock(new Vec3d(spawnX, spawnY, spawnZ))) {
               int popColor = this.rnd.nextDouble() < 0.7 ? -16711936 : -256;
               long life = (long)this.random(1500.0F, 2000.0F);
               this.addParticle(spawnX, spawnY, spawnZ, new Vec3d(vx, vy, vz), popColor, 0.3F, life, 2.0F, 5.0E-5);
            }
         }
      }
   }

   @EventHandler
   public void onUpdate(EventTick e) {
      if (mc.player != null && mc.world != null) {
         if (this.reason.getValue("Around")) {
            this.spawnAmbient();
         }

         int particleCount = this.count.getValue().intValue();
         if (this.reason.getValue("Idle")) {
            Vec3d base = new Vec3d(
               mc.player.getX(), mc.player.getY() + mc.player.getHeight() / 2.0, mc.player.getZ()
            );

            for (int i = 0; i < particleCount; i++) {
               double distance = this.random(7.0F, 35.0F);
               double angle = Math.toRadians(this.random(0.0F, 360.0F));
               double height = this.random(-7.0F, 25.0F);
               double spawnX = base.x + Math.cos(angle) * distance;
               double spawnY = base.y + height;
               double spawnZ = base.z + Math.sin(angle) * distance;
               if (!this.isPositionInBlock(new Vec3d(spawnX, spawnY, spawnZ))) {
                  long life = (long)this.random(1500.0F, 2000.0F);
                  double speed = this.rnd.nextDouble() < 0.8 ? this.random(0.015F, 0.03F) : 0.125;
                  double phi = Math.toRadians(this.random(0.0F, 360.0F));
                  Vec3d velocity = new Vec3d(Math.cos(phi) * speed, this.random((float)(-speed * 0.1), (float)(speed * 0.1)), Math.sin(phi) * speed);
                  this.addParticle(spawnX, spawnY, spawnZ, velocity, this.particleColor(), 0.3F, life, 3.0F, 5.0E-5);
               }
            }
         }

         if (this.reason.getValue("Running") && this.isMoving()) {
            Vec3d motion = mc.player.getVelocity();
            double speed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            Vec3d direction;
            if (speed < 0.01) {
               direction = mc.player.getRotationVector().multiply(-1.0);
            } else if (mc.player.isGliding()) {
               direction = motion.normalize().multiply(-1.0);
            } else {
               direction = new Vec3d(-motion.x / speed, 0.0, -motion.z / speed);
            }

            double distanceBehind = (mc.player.isGliding() ? 1.2 : 0.5) + (speed > 0.1 ? speed * 1.5 : 0.0);
            double offsetX = this.random(-0.35F, 0.35F);
            double offsetZ = this.random(-0.35F, 0.35F);
            double posX = mc.player.getX() + direction.x * distanceBehind + offsetX;
            double posY = mc.player.isGliding()
               ? mc.player.getY() + mc.player.getHeight() / 2.0 + direction.y * distanceBehind + this.random(-0.35F, 0.35F)
               : mc.player.getY() + this.random(0.2F, mc.player.getHeight() + 0.1F);
            double posZ = mc.player.getZ() + direction.z * distanceBehind + offsetZ;
            if (!this.isPositionInBlock(new Vec3d(posX, posY, posZ))) {
               double baseSpeed = 0.075;
               Vec3d velocity = direction.multiply(baseSpeed)
                  .add(this.random(-0.01F, 0.01F), this.random(-0.05F, 0.01F), this.random(-0.01F, 0.01F))
                  .multiply(0.1);
               long life = (long)this.random(1500.0F, 2000.0F);
               this.addParticle(posX, posY, posZ, velocity, this.particleColor(), 0.3F, life, 3.0F, 5.0E-5);
            }
         }

         boolean trackPearls = this.reason.getValue("Pearl Flight");
         boolean trackTridents = this.reason.getValue("Trident Flight");
         if (trackPearls || trackTridents) {
            Box searchBox = mc.player.getBoundingBox().expand(100.0);

            for (Entity entity : mc.world.getOtherEntities(null, searchBox, entityx -> true)) {
               if (trackPearls && entity instanceof EnderPearlEntity pearl && !pearl.isOnGround()) {
                  this.createProjectileParticles(pearl.getEntityPos(), 1);
               }

               if (trackTridents && entity instanceof TridentEntity trident && trident.getVelocity().lengthSquared() > 0.01) {
                  this.createProjectileParticles(trident.getEntityPos(), 1);
               }
            }
         }
      }
   }

   private void createProjectileParticles(Vec3d position, int cnt) {
      int tint = this.particleColor();

      for (int i = 0; i < cnt * 2.5; i++) {
         double dy = this.random(0.1F, 0.35F);
         Vec3d particlePos = new Vec3d(position.x, position.y + dy, position.z);
         if (!this.isPositionInBlock(particlePos)) {
            float speedMin = this.random(0.015F, 0.0375F);
            float speedMax = this.random(0.05F, 0.075F);
            double speedFinal = this.random(speedMin, speedMax);
            double speedFinalY = speedFinal * 0.4;
            double angleVel = Math.toRadians(this.random(0.0F, 360.0F));
            Vec3d velocity = new Vec3d(
               Math.cos(angleVel) * speedFinal, this.random((float)(-speedFinalY), (float)speedFinalY), Math.sin(angleVel) * speedFinal
            );
            long life = (long)this.random(2400.0F, 2800.0F);
            this.addParticle(particlePos.x, particlePos.y, particlePos.z, velocity, tint, 0.25F, life, 2.0F, 5.0E-5);
         }
      }
   }

   private void spawnAmbient() {
      if (mc.player != null) {
         int perTick = Math.max(1, (int)(this.count.getValue() / 8.0F));
         double radius = this.worldRadius.getValue().floatValue();
         double baseX = mc.player.getX();
         double baseY = mc.player.getY() + mc.player.getHeight() * 0.5;
         double baseZ = mc.player.getZ();

         for (int i = 0; i < perTick; i++) {
            double angle = this.random(0.0F, (float) (Math.PI * 2));
            double dist = this.random((float)(radius * 0.3), (float)radius);
            double spawnX = baseX + Math.cos(angle) * dist;
            double spawnY = baseY + this.random((float)(-radius * 0.45), (float)(radius * 0.6));
            double spawnZ = baseZ + Math.sin(angle) * dist;
            if (!this.isPositionInBlock(new Vec3d(spawnX, spawnY, spawnZ))) {
               Vec3d velocity = new Vec3d(this.random(-0.01F, 0.01F), this.random(0.004F, 0.02F), this.random(-0.01F, 0.01F));
               long life = (long)this.random(2200.0F, 3200.0F);
               this.addParticle(spawnX, spawnY, spawnZ, velocity, this.particleColor(), 0.3F, life, 3.0F, 4.0E-5);
            }
         }
      }
   }

   private void spawnFormation(double x, double y, double z, double height, int n, int tint, long life, float smooth) {
      String shape = this.formation.getValue();
      double golden = Math.PI * (3.0 - Math.sqrt(5.0));

      for (int i = 0; i < n; i++) {
         double f = (double)i / n;
         double gravity = 5.0E-5;
         double ox;
         double oy;
         double oz;
         double vx;
         double vy;
         double vz;
         switch (shape) {
            case "Ring": {
               double a = f * Math.PI * 2.0;
               ox = Math.cos(a) * 0.35;
               oy = height * 0.5;
               oz = Math.sin(a) * 0.35;
               vx = Math.cos(a) * 0.11;
               vy = 0.0;
               vz = Math.sin(a) * 0.11;
               break;
            }
            case "Sphere": {
               double py = 1.0 - 2.0 * (i + 0.5) / n;
               double r = Math.sqrt(1.0 - py * py);
               double a = i * golden;
               ox = 0.0;
               oy = height * 0.5;
               oz = 0.0;
               vx = Math.cos(a) * r * 0.09;
               vy = py * 0.09;
               vz = Math.sin(a) * r * 0.09;
               break;
            }
            case "Spiral": {
               double a = f * Math.PI * 4.0;
               double r = 0.25 + f * 0.5;
               ox = Math.cos(a) * r;
               oy = f * height;
               oz = Math.sin(a) * r;
               vx = -Math.sin(a) * 0.05 + Math.cos(a) * 0.02;
               vy = 0.015;
               vz = Math.cos(a) * 0.05 + Math.sin(a) * 0.02;
               break;
            }
            case "Helix": {
               double a = f * Math.PI * 6.0 + i % 2 * Math.PI;
               ox = Math.cos(a) * 0.55;
               oy = f * height * 1.2;
               oz = Math.sin(a) * 0.55;
               vx = 0.0;
               vy = 0.02;
               vz = 0.0;
               break;
            }
            case "Fountain": {
               double a = i * golden;
               ox = 0.0;
               oy = height;
               oz = 0.0;
               vx = Math.cos(a) * (0.03 + 0.03 * (i * 7 % 5) / 4.0);
               vy = 0.16 + 0.04 * (i * 3 % 4) / 3.0;
               vz = Math.sin(a) * (0.03 + 0.03 * (i * 7 % 5) / 4.0);
               gravity = 0.0016;
               break;
            }
            default:
               ox = this.random(-0.9F, 0.9F);
               oy = height + 1.2 + this.random(0.0F, 0.8F);
               oz = this.random(-0.9F, 0.9F);
               vx = 0.0;
               vy = -0.05;
               vz = 0.0;
         }

         double sx = x + ox;
         double sy = y + oy;
         double sz = z + oz;
         if (!this.isPositionInBlock(new Vec3d(sx, sy, sz))) {
            int color = tint == -2 ? (this.rnd.nextDouble() < 0.7 ? -16711936 : -256) : this.particleColor();
            this.addParticle(sx, sy, sz, new Vec3d(vx, vy, vz), color, 0.3F, life + (long)this.random(-100.0F, 100.0F), smooth, gravity);
         }
      }
   }

   private void addParticle(double x, double y, double z, Vec3d velocity, int tint, float size, long lifeTime, float smooth, double gravity) {
      if (Particles.ParticleData.checkCollision(x, y, z, size, mc)) {
         synchronized (this.particles) {
            this.particles.add(new Particles.ParticleData(new Vec3d(x, y, z), velocity, tint, size, lifeTime, smooth, gravity));
         }
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D e) {
      if (mc.player != null && mc.world != null) {
         synchronized (this.particles) {
            this.particles.removeIf(Particles.ParticleData::isDead);
         }

         if (!this.particles.isEmpty()) {
            if (this.allocator == null) {
               this.allocator = new BufferAllocator(1048576);
               this.imm = VertexConsumerProvider.immediate(this.allocator);
            }

            MatrixStack matrices = e.getMatrixStack();
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cam = camera.getCameraPos();
            RenderLayer layer = (this.glow.getValue() ? ClientLayers.PARTICLE_GLOW : ClientLayers.PARTICLE_FLAT).apply(this.getTexture());
            VertexConsumer buffer = this.imm.getBuffer(layer);
            ArrayList<Particles.ParticleData> renderList;
            synchronized (this.particles) {
               renderList = new ArrayList<>(this.particles);
            }

            for (Particles.ParticleData particle : renderList) {
               particle.update(mc);
               double x = particle.position.x - cam.x;
               double y = particle.position.y - cam.y;
               double z = particle.position.z - cam.z;
               matrices.push();
               matrices.translate((float)x, (float)y, (float)z);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
               Matrix4f matrix = matrices.peek().getPositionMatrix();
               float half = particle.size / 2.0F;
               int alpha = (int)(particle.alpha * 255.0F);
               int argb = ColorUtil.replAlpha(particle.color, alpha);
               buffer.vertex(matrix, -half, -half, 0.0F).texture(0.0F, 1.0F).color(argb);
               buffer.vertex(matrix, -half, half, 0.0F).texture(0.0F, 0.0F).color(argb);
               buffer.vertex(matrix, half, half, 0.0F).texture(1.0F, 0.0F).color(argb);
               buffer.vertex(matrix, half, -half, 0.0F).texture(1.0F, 1.0F).color(argb);
               matrices.pop();
            }

            this.imm.draw();
         }
      }
   }

   @Environment(EnvType.CLIENT)
   static class ParticleData {
      Vec3d position;
      Vec3d velocity;
      int color;
      float size;
      long lifeTime;
      long birthTime;
      float alpha = 1.0F;
      float smoothFactor;
      long lastUpdateNs;
      double gravity;

      ParticleData(Vec3d position, Vec3d velocity, int color, float size, long lifeTime, float smooth, double gravity) {
         this.position = position;
         this.velocity = velocity;
         this.color = color;
         this.size = size;
         this.lifeTime = lifeTime;
         this.birthTime = System.currentTimeMillis();
         this.lastUpdateNs = System.nanoTime();
         this.smoothFactor = smooth;
         this.gravity = gravity;
      }

      boolean isDead() {
         return System.currentTimeMillis() - this.birthTime >= this.lifeTime;
      }

      void update(MinecraftClient mc) {
         long nowNs = System.nanoTime();
         double deltaSec = (nowNs - this.lastUpdateNs) / 1.0E9;
         this.lastUpdateNs = nowNs;
         float progress = Math.min(1.0F, (float)(System.currentTimeMillis() - this.birthTime) / (float)this.lifeTime);
         double factor = Math.pow(1.0 - progress, this.smoothFactor);
         double vx = this.velocity.x;
         double vy = this.velocity.y;
         double vz = this.velocity.z;
         double newX = this.position.x;
         double newY = this.position.y;
         double newZ = this.position.z;
         newX += vx * factor * (deltaSec * 60.0);
         if (!checkCollision(newX, this.position.y, this.position.z, this.size, mc)) {
            vx = -vx * 0.8;
            newX = this.position.x;
         }

         newY += vy * factor * (deltaSec * 60.0);
         if (!checkCollision(newX, newY, this.position.z, this.size, mc)) {
            vy = -vy * 1.5;
            newY = this.position.y;
         }

         newZ += vz * factor * (deltaSec * 60.0);
         if (!checkCollision(newX, newY, newZ, this.size, mc)) {
            vz = -vz * 0.8;
            newZ = this.position.z;
         }

         this.position = new Vec3d(newX, newY, newZ);
         this.velocity = new Vec3d(vx * 0.9999, vy * 0.9999 - this.gravity, vz * 0.9999);
         this.alpha = 1.0F - progress;
      }

      static boolean checkCollision(double x, double y, double z, float size, MinecraftClient mc) {
         if (mc.world == null) {
            return false;
         } else {
            double half = size * 0.5;
            int minX = MathHelper.floor(x - half);
            int maxX = MathHelper.floor(x + half);
            int minY = MathHelper.floor(y - half);
            int maxY = MathHelper.floor(y + half);
            int minZ = MathHelper.floor(z - half);
            int maxZ = MathHelper.floor(z + half);
            Mutable pos = new Mutable();

            for (int bx = minX; bx <= maxX; bx++) {
               for (int by = minY; by <= maxY; by++) {
                  for (int bz = minZ; bz <= maxZ; bz++) {
                     pos.set(bx, by, bz);
                     BlockState state = mc.world.getBlockState(pos);
                     if (!state.isAir() && state.isSolidBlock(mc.world, pos)) {
                        return false;
                     }
                  }
               }
            }

            return true;
         }
      }
   }
}
