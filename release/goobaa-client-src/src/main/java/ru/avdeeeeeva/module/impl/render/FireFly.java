package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ClientLayers;

@ModuleInfo(
   name = "FireFly",
   desc = "Fireflies with thin laser trails floating around the player",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class FireFly extends Module {
   public final SliderSetting count = new SliderSetting(this, "Count", 25.0F, 5.0F, 120.0F, 1.0F);
   public final BooleanSetting themeColor = new BooleanSetting(this, "Theme Color", true);
   private static final float SPEED = 0.42F;
   private static final float SPAWN_RADIUS = 35.0F;
   private static final int TRAIL_LENGTH = 22;
   private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
   private final List<FireFly.Fly> flies = new ArrayList<>();
   private final List<FireFly.Spark> sparks = new ArrayList<>();
   private final Random random = new Random();
   private BufferAllocator allocator;
   private Immediate imm;

   @Override
   protected void onDisable() {
      this.flies.clear();
      this.sparks.clear();
      if (this.allocator != null) {
         this.allocator.close();
         this.allocator = null;
         this.imm = null;
      }
   }

   @EventHandler
   public void onTick(EventTick e) {
      if (mc.player != null && mc.world != null) {
         Vec3d playerPos = mc.player.getEntityPos();
         float maxSpeed = 0.63F;
         boolean useTheme = this.themeColor.getValue();

         for (FireFly.Fly f : this.flies) {
            int color = useTheme ? ColorUtil.getClientColor1(f.idIndex * 35) : f.baseRandomColor;
            f.var59(0.42F, maxSpeed, playerPos, this.sparks, color);
         }

         this.flies.removeIf(FireFly.Fly::var60);

         for (FireFly.Spark s : this.sparks) {
            s.var50(0.05);
         }

         this.sparks.removeIf(FireFly.Spark::var51);
         int target = this.count.getValue().intValue();
         int activeCount = 0;

         for (FireFly.Fly f : this.flies) {
            if (!f.isDying) {
               activeCount++;
            }
         }

         if (activeCount > target) {
            for (FireFly.Fly fx : this.flies) {
               if (!fx.isDying) {
                  fx.var58();
                  if (--activeCount <= target) {
                     break;
                  }
               }
            }
         } else {
            while (activeCount < target) {
               this.var66(playerPos);
               activeCount++;
            }
         }
      }
   }

   private void var66(Vec3d playerPos) {
      double dist = this.random.nextDouble() * 27.0 + 5.0;
      double yaw = Math.toRadians(this.random.nextDouble() * 360.0);
      double pitch = Math.toRadians((this.random.nextDouble() - 0.5) * 60.0);
      double velX = -Math.sin(yaw) * Math.cos(pitch) * 0.42F;
      double velY = Math.sin(pitch) * 0.42F * 0.5;
      double velZ = Math.cos(yaw) * Math.cos(pitch) * 0.42F;
      int[] palette = new int[]{-10496, -256, -16711936, -16711681, -38476, -23296, -16728065};
      int color = palette[this.random.nextInt(palette.length)];
      this.flies
         .add(
            new FireFly.Fly(
               playerPos.x - Math.sin(yaw) * dist,
               playerPos.y + (this.random.nextDouble() - 0.3) * 6.0 + 1.0,
               playerPos.z + Math.cos(yaw) * dist,
               velX,
               velY,
               velZ,
               color,
               this.random.nextInt(100)
            )
         );
   }

   @EventHandler
   public void onRender(EventRender3D event) {
      if (mc.player != null && mc.world != null && (!this.flies.isEmpty() || !this.sparks.isEmpty())) {
         if (this.allocator == null) {
            this.allocator = new BufferAllocator(1048576);
            this.imm = VertexConsumerProvider.immediate(this.allocator);
         }

         Camera camera = mc.gameRenderer.getCamera();
         Vec3d camPos = camera.getCameraPos();
         float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
         boolean useTheme = this.themeColor.getValue();
         MatrixStack stack = event.getMatrixStack();
         stack.push();
         stack.translate(-camPos.x, -camPos.y, -camPos.z);
         Matrix4f globalMat = stack.peek().getPositionMatrix();
         RenderLayer glowLayer = ClientLayers.PARTICLES.apply(GLOW_TEXTURE);
         VertexConsumer buf = this.imm.getBuffer(glowLayer);

         for (FireFly.Fly fly : this.flies) {
            float alpha = fly.var61();
            if (!(alpha <= 0.001F)) {
               int segCount = fly.trailCount;
               int baseColor = useTheme ? ColorUtil.getClientColor1(fly.idIndex * 35) : fly.baseRandomColor;
               if (segCount >= 2) {
                  double currX = fly.var55(tickDelta);
                  double currY = fly.var56(tickDelta);
                  double currZ = fly.var57(tickDelta);

                  for (int i = 0; i < segCount - 1; i++) {
                     double nextX = i == 0 ? fly.prevX : fly.var63(i);
                     double nextY = i == 0 ? fly.prevY : fly.var64(i);
                     double nextZ = i == 0 ? fly.prevZ : fly.var65(i);
                     float t1 = (float)i / segCount;
                     float t2 = (float)(i + 1) / segCount;
                     float w1 = 0.009F * (1.0F - t1);
                     float w2 = 0.009F * (1.0F - t2);
                     float a1 = i == 0 ? 0.85F * alpha : pow25(1.0F - t1) * alpha;
                     float a2 = pow25(1.0F - t2) * alpha;
                     double dirX = nextX - currX;
                     double dirY = nextY - currY;
                     double dirZ = nextZ - currZ;
                     double lenSq = dirX * dirX + dirY * dirY + dirZ * dirZ;
                     if (!(lenSq < 1.0E-4)) {
                        double invLen = 1.0 / Math.sqrt(lenSq);
                        dirX *= invLen;
                        dirY *= invLen;
                        dirZ *= invLen;
                        double camDirX = currX - camPos.x;
                        double camDirY = currY - camPos.y;
                        double camDirZ = currZ - camPos.z;
                        double camLenInv = 1.0 / Math.sqrt(camDirX * camDirX + camDirY * camDirY + camDirZ * camDirZ);
                        camDirX *= camLenInv;
                        camDirY *= camLenInv;
                        camDirZ *= camLenInv;
                        double sideX = dirY * camDirZ - dirZ * camDirY;
                        double sideY = dirZ * camDirX - dirX * camDirZ;
                        double sideZ = dirX * camDirY - dirY * camDirX;
                        int col1 = ColorUtil.replAlpha(baseColor, (int)(a1 * 255.0F));
                        int col2 = ColorUtil.replAlpha(baseColor, (int)(a2 * 255.0F));
                        buf.vertex(globalMat, (float)(currX + sideX * w1), (float)(currY + sideY * w1), (float)(currZ + sideZ * w1))
                           .texture(0.5F, 0.0F)
                           .color(col1);
                        buf.vertex(globalMat, (float)(currX - sideX * w1), (float)(currY - sideY * w1), (float)(currZ - sideZ * w1))
                           .texture(0.5F, 1.0F)
                           .color(col1);
                        buf.vertex(globalMat, (float)(nextX - sideX * w2), (float)(nextY - sideY * w2), (float)(nextZ - sideZ * w2))
                           .texture(0.5F, 1.0F)
                           .color(col2);
                        buf.vertex(globalMat, (float)(nextX + sideX * w2), (float)(nextY + sideY * w2), (float)(nextZ + sideZ * w2))
                           .texture(0.5F, 0.0F)
                           .color(col2);
                        currX = nextX;
                        currY = nextY;
                        currZ = nextZ;
                     }
                  }
               }
            }
         }

         for (FireFly.Spark s : this.sparks) {
            float alpha = s.var53();
            if (!(alpha <= 0.001F)) {
               float currentSize = s.var54();
               if (!(currentSize <= 1.0E-4F)) {
                  double sx = s.var55(tickDelta);
                  double sy = s.var56(tickDelta);
                  double sz = s.var57(tickDelta);
                  stack.push();
                  stack.translate(sx, sy, sz);
                  stack.multiply(camera.getRotation());
                  Matrix4f mat = stack.peek().getPositionMatrix();
                  var67(buf, mat, currentSize * 2.0F, ColorUtil.replAlpha(s.color, (int)(alpha * 0.45F * 255.0F)));
                  var67(buf, mat, currentSize * 0.65F, ColorUtil.replAlpha(-1, (int)(alpha * 0.9F * 255.0F)));
                  stack.pop();
               }
            }
         }

         for (FireFly.Fly flyx : this.flies) {
            float alpha = flyx.var61();
            if (!(alpha <= 0.001F)) {
               int baseColor = useTheme ? ColorUtil.getClientColor1(flyx.idIndex * 35) : flyx.baseRandomColor;
               float p = flyx.var62() * alpha;
               double px = flyx.var55(tickDelta);
               double py = flyx.var56(tickDelta);
               double pz = flyx.var57(tickDelta);
               stack.push();
               stack.translate(px, py, pz);
               stack.multiply(camera.getRotation());
               Matrix4f mat = stack.peek().getPositionMatrix();
               var67(buf, mat, 0.7F, ColorUtil.replAlpha(baseColor, (int)(p * 0.15F * 255.0F)));
               var67(buf, mat, 0.3F, ColorUtil.replAlpha(baseColor, (int)(p * 0.5F * 255.0F)));
               var67(buf, mat, 0.12F, ColorUtil.replAlpha(-1, (int)(p * 0.95F * 255.0F)));
               stack.pop();
            }
         }

         stack.pop();
         this.imm.draw(glowLayer);
      }
   }

   private static void var67(VertexConsumer buf, Matrix4f mat, float size, int argb) {
      float h = size * 0.5F;
      int r = argb >> 16 & 0xFF;
      int g = argb >> 8 & 0xFF;
      int b = argb & 0xFF;
      int a = argb >>> 24;
      buf.vertex(mat, -h, -h, 0.0F).texture(0.0F, 1.0F).color(r, g, b, a);
      buf.vertex(mat, h, -h, 0.0F).texture(1.0F, 1.0F).color(r, g, b, a);
      buf.vertex(mat, h, h, 0.0F).texture(1.0F, 0.0F).color(r, g, b, a);
      buf.vertex(mat, -h, h, 0.0F).texture(0.0F, 0.0F).color(r, g, b, a);
   }

   private static float pow25(float x) {
      return x <= 0.0F ? 0.0F : x * x * (float)Math.sqrt(x);
   }

   @Environment(EnvType.CLIENT)
   private static class Fly {
      double x;
      double y;
      double z;
      double prevX;
      double prevY;
      double prevZ;
      double velX;
      double velY;
      double velZ;
      double targetVelX;
      double targetVelY;
      double targetVelZ;
      final int baseRandomColor;
      final int idIndex;
      final long spawnTime = System.currentTimeMillis();
      final long maxLifeTime;
      long lastDirectionChange = System.currentTimeMillis();
      final double[] trailX = new double[22];
      final double[] trailY = new double[22];
      final double[] trailZ = new double[22];
      int trailHead = 0;
      int trailCount = 0;
      boolean isDying = false;
      long deathStartTime = 0L;
      final Random rng = new Random();

      Fly(double x, double y, double z, double velX, double velY, double velZ, int baseRandomColor, int idIndex) {
         this.x = this.prevX = x;
         this.y = this.prevY = y;
         this.z = this.prevZ = z;
         this.velX = this.targetVelX = velX;
         this.velY = this.targetVelY = velY;
         this.velZ = this.targetVelZ = velZ;
         this.baseRandomColor = baseRandomColor;
         this.idIndex = idIndex;
         this.maxLifeTime = 10000 + this.rng.nextInt(7000);
      }

      void var58() {
         if (!this.isDying) {
            this.isDying = true;
            this.deathStartTime = System.currentTimeMillis();
         }
      }

      void var59(float speedMult, float maxSpeed, Vec3d playerPos, List<FireFly.Spark> sparks, int color) {
         this.prevX = this.x;
         this.prevY = this.y;
         this.prevZ = this.z;
         long now = System.currentTimeMillis();
         if (!this.isDying) {
            double ddx = this.x - playerPos.x;
            double ddy = this.y - playerPos.y;
            double ddz = this.z - playerPos.z;
            if (ddx * ddx + ddy * ddy + ddz * ddz > 3600.0 || now - this.spawnTime > this.maxLifeTime) {
               this.var58();
            }
         }

         if (now - this.lastDirectionChange > 1500 + this.rng.nextInt(1500)) {
            double angle = Math.toRadians(this.rng.nextDouble() * 360.0);
            double pitch = Math.toRadians((this.rng.nextDouble() - 0.5) * 40.0);
            this.targetVelX = -Math.sin(angle) * Math.cos(pitch) * speedMult;
            this.targetVelY = Math.sin(pitch) * speedMult * 0.3;
            this.targetVelZ = Math.cos(angle) * Math.cos(pitch) * speedMult;
            this.lastDirectionChange = now;
         }

         double dx = playerPos.x - this.x;
         double dy = playerPos.y + 1.0 - this.y;
         double dz = playerPos.z - this.z;
         double distSq = dx * dx + dy * dy + dz * dz;
         if (distSq > 1225.0) {
            double dist = Math.sqrt(distSq);
            this.targetVelX += dx / dist * speedMult * 0.15;
            this.targetVelY += dy / dist * speedMult * 0.15;
            this.targetVelZ += dz / dist * speedMult * 0.15;
         }

         double lerpF = 0.025;
         this.velX = this.velX + (this.targetVelX - this.velX) * lerpF;
         this.velY = this.velY + (this.targetVelY - this.velY) * lerpF;
         this.velZ = this.velZ + (this.targetVelZ - this.velZ) * lerpF;
         double wobble = 0.025;
         this.velX = this.velX + (this.rng.nextDouble() - 0.5) * wobble;
         this.velY = this.velY + (this.rng.nextDouble() - 0.5) * wobble;
         this.velZ = this.velZ + (this.rng.nextDouble() - 0.5) * wobble;
         this.velX = MathHelper.clamp(this.velX, -maxSpeed, maxSpeed);
         this.velY = MathHelper.clamp(this.velY, -maxSpeed, maxSpeed);
         this.velZ = MathHelper.clamp(this.velZ, -maxSpeed, maxSpeed);
         this.x = this.x + this.velX;
         this.y = this.y + this.velY;
         this.z = this.z + this.velZ;
         this.trailX[this.trailHead] = this.x;
         this.trailY[this.trailHead] = this.y;
         this.trailZ[this.trailHead] = this.z;
         this.trailHead = (this.trailHead + 1) % 22;
         if (this.trailCount < 22) {
            this.trailCount++;
         }

         if (!this.isDying && this.rng.nextFloat() < 0.7F) {
            double svx = (this.rng.nextDouble() - 0.5) * 0.03 - this.velX * 0.08;
            double svy = (this.rng.nextDouble() - 0.5) * 0.03 - this.velY * 0.08;
            double svz = (this.rng.nextDouble() - 0.5) * 0.03 - this.velZ * 0.08;
            float size = 0.06F + this.rng.nextFloat() * 0.08F;
            long life = 500 + this.rng.nextInt(500);
            sparks.add(new FireFly.Spark(this.x, this.y, this.z, svx, svy, svz, size, color, life));
         }

         if (!this.isDying && this.trailCount > 2) {
            int sparkCount = 2 + this.rng.nextInt(3);

            for (int s = 0; s < sparkCount; s++) {
               int i1 = this.rng.nextInt(this.trailCount);
               int i2 = (i1 + 1) % this.trailCount;
               double lerpFactor = this.rng.nextDouble();
               double tx = MathHelper.lerp(lerpFactor, this.var63(i1), this.var63(i2));
               double ty = MathHelper.lerp(lerpFactor, this.var64(i1), this.var64(i2));
               double tz = MathHelper.lerp(lerpFactor, this.var65(i1), this.var65(i2));
               double angle = this.rng.nextDouble() * Math.PI * 2.0;
               double pitch = (this.rng.nextDouble() - 0.5) * Math.PI;
               double sparkSpeed = 0.015 + this.rng.nextDouble() * 0.035;
               double svx = Math.cos(angle) * Math.cos(pitch) * sparkSpeed;
               double svy = Math.sin(pitch) * sparkSpeed;
               double svz = Math.sin(angle) * Math.cos(pitch) * sparkSpeed;
               float sparkSize = 0.05F + this.rng.nextFloat() * 0.07F;
               long life = 450 + this.rng.nextInt(550);
               sparks.add(new FireFly.Spark(tx, ty, tz, svx, svy, svz, sparkSize, color, life));
            }
         }
      }

      boolean var60() {
         return this.isDying && System.currentTimeMillis() - this.deathStartTime >= 1000L;
      }

      double var55(float td) {
         return MathHelper.lerp(td, this.prevX, this.x);
      }

      double var56(float td) {
         return MathHelper.lerp(td, this.prevY, this.y);
      }

      double var57(float td) {
         return MathHelper.lerp(td, this.prevZ, this.z);
      }

      float var61() {
         long now = System.currentTimeMillis();
         if (this.isDying) {
            float fade = 1.0F - (float)(now - this.deathStartTime) / 1000.0F;
            return MathHelper.clamp(fade, 0.0F, 1.0F);
         } else {
            long age = now - this.spawnTime;
            return age < 1000L ? (float)age / 1000.0F : 1.0F;
         }
      }

      float var62() {
         return (float)(0.9 + 0.1 * Math.sin((System.currentTimeMillis() - this.spawnTime) / 140.0));
      }

      double var63(int i) {
         return this.trailX[(this.trailHead - 1 - i + 22) % 22];
      }

      double var64(int i) {
         return this.trailY[(this.trailHead - 1 - i + 22) % 22];
      }

      double var65(int i) {
         return this.trailZ[(this.trailHead - 1 - i + 22) % 22];
      }
   }

   @Environment(EnvType.CLIENT)
   private static class Spark {
      double x;
      double y;
      double z;
      double prevX;
      double prevY;
      double prevZ;
      double vx;
      double vy;
      double vz;
      final long spawnTime = System.currentTimeMillis();
      final long maxAge;
      final float baseSize;
      final int color;

      Spark(double x, double y, double z, double vx, double vy, double vz, float baseSize, int color, long maxAge) {
         this.x = this.prevX = x;
         this.y = this.prevY = y;
         this.z = this.prevZ = z;
         this.vx = vx;
         this.vy = vy;
         this.vz = vz;
         this.baseSize = baseSize;
         this.color = color;
         this.maxAge = maxAge;
      }

      void var50(double dt) {
         this.prevX = this.x;
         this.prevY = this.y;
         this.prevZ = this.z;
         this.x = this.x + this.vx * dt * 20.0;
         this.y = this.y + this.vy * dt * 20.0;
         this.z = this.z + this.vz * dt * 20.0;
         this.vy += 6.0E-4 * dt * 20.0;
         double damping = Math.pow(0.91, dt * 20.0);
         this.vx *= damping;
         this.vy *= damping;
         this.vz *= damping;
      }

      boolean var51() {
         return System.currentTimeMillis() - this.spawnTime >= this.maxAge;
      }

      float var52() {
         long age = System.currentTimeMillis() - this.spawnTime;
         return MathHelper.clamp((float)age / (float)this.maxAge, 0.0F, 1.0F);
      }

      float var53() {
         float p = this.var52();
         if (!(p <= 0.0F) && !(p >= 1.0F)) {
            float fadeIn = MathHelper.clamp(p / 0.15F, 0.0F, 1.0F);
            float fadeOut = 1.0F - p;
            return fadeIn * fadeOut * fadeOut;
         } else {
            return 0.0F;
         }
      }

      float var54() {
         float p = this.var52();
         return this.baseSize * (float)Math.sin(p * Math.PI);
      }

      double var55(float td) {
         return MathHelper.lerp(td, this.prevX, this.x);
      }

      double var56(float td) {
         return MathHelper.lerp(td, this.prevY, this.y);
      }

      double var57(float td) {
         return MathHelper.lerp(td, this.prevZ, this.z);
      }
   }
}
