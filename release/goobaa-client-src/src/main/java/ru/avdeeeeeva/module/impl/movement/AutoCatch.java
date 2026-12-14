package ru.avdeeeeeva.module.impl.movement;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.FallingBlock;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.BlockState;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.goobaa.port.GModule;
import ru.avdeeeeeva.goobaa.port.Setting;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Auto Catch",
   desc = "Knocked off an edge? Lays blocks out to under you so you do not fall",
   category = Category.OTHER,
   subcategory = Subcategory.BASE
)
@Environment(EnvType.CLIENT)
public final class AutoCatch extends GModule {
   private final Setting.Bool silent = this.add(new Setting.Bool("Silent", "Your camera does not move; only the server sees where each click looks", true));
   private final Setting.Slider minDrop = this.add(new Setting.Slider("Catch drops over", "Only falls deeper than this are caught", 3.0, 1.0, 10.0, 1.0, " b"));
   private final Setting.Slider perTick = this.add(
      new Setting.Slider("Blocks per tick", "How many blocks it may put in each tick while catching (a big knockback needs 2 or 3)", 3.0, 1.0, 4.0, 1.0, "")
   );
   private final Setting.Bool onlyWhenHit = this.add(new Setting.Bool("Only after a hit", "Only when you were knocked back, not when you walk off", false));
   private final Setting.Bool switchBack = this.add(new Setting.Bool("Switch back", "Goes back to what you held once you are caught", true));
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private double groundFeet = Double.NaN;
   private boolean catching;
   private int savedSlot = -1;
   private long tick;
   private long hitAt = -1000L;
   private final Map<BlockPos, Long> placed = new HashMap<>();
   public static int catches;
   public static int blocksPlaced;
   public static volatile boolean debug;
   private static final Direction[] BFS_ORDER = new Direction[]{
      Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.DOWN, Direction.UP
   };

   @Override
   protected void onDisable() {
      if (this.mc.player != null) {
         this.endCatch(this.mc.player);
      }
   }

   @Override
   public void onPreTick() {
      this.tick++;
      ClientPlayerEntity p = this.mc.player;
      if (p != null && this.mc.world != null) {
         if (p.hurtTime >= 9) {
            this.hitAt = this.tick;
         }

         if (p.isOnGround()) {
            this.groundFeet = p.getY();
            if (this.catching) {
               this.endCatch(p);
            }

            this.preCatch(p);
         } else if (!p.getAbilities().flying
            && !p.isSpectator()
            && !p.isTouchingWater()
            && !p.isInLava()
            && !p.isClimbing()
            && !p.hasVehicle()
            && !p.isGliding()
            && !Double.isNaN(this.groundFeet)) {
            AutoBridge ab = Client.get() == null ? null : Client.get().moduleManager().get(AutoBridge.class);
            if (ab == null || !ab.isEnabled() || !ab.isBridging()) {
               this.placed.values().removeIf(t -> this.tick - t > 6L);
               if (!this.catching) {
                  if (this.onlyWhenHit.value && this.tick - this.hitAt > 20L) {
                     return;
                  }

                  if (p.getVelocity().lengthSquared() < 1.0E-6) {
                     return;
                  }

                  if (!this.dangerousFall(p)) {
                     return;
                  }

                  this.catching = true;
                  catches++;
                  this.savedSlot = p.getInventory().getSelectedSlot();
                  if (debug) {
                     LOGGER.info(
                        "[catch] start at {} {} {} v {} ground {}",
                        new Object[]{f(p.getX()), f(p.getY()), f(p.getZ()), p.getVelocity(), f(this.groundFeet)}
                     );
                  }
               } else if (!this.dangerousFall(p)) {
                  return;
               }

               if (this.holdBlocks(p)) {
                  for (int i = 0; i < this.perTick.intValue(); i++) {
                     BlockPos next = this.plan(p);
                     if (next == null || !this.place(p, next) || !this.dangerousFall(p)) {
                        break;
                     }
                  }
               }
            }
         } else if (this.catching) {
            this.endCatch(p);
         }
      }
   }

   private void preCatch(ClientPlayerEntity p) {
      Vec3d v = p.getVelocity();
      if (!(v.horizontalLengthSquared() < 1.0E-4)) {
         int level = MathHelper.floor(this.groundFeet + 0.001) - 1;
         double nx = p.getX() + v.x * 1.6;
         double nz = p.getZ() + v.z * 1.6;
         if (!this.footprintSolid(nx, nz, level) && this.deepBelow(nx, nz, level) && (!this.onlyWhenHit.value || this.tick - this.hitAt <= 20L)) {
            AutoBridge ab = Client.get() == null ? null : Client.get().moduleManager().get(AutoBridge.class);
            if (ab == null || !ab.isEnabled() || !ab.isBridging()) {
               Box body = p.getBoundingBox();

               for (double ox : new double[]{-0.3, 0.3}) {
                  for (double oz : new double[]{-0.3, 0.3}) {
                     BlockPos c = BlockPos.ofFloored(nx + ox, level, nz + oz);
                     if (this.free(c) && !body.intersects(new Box(c)) && this.hasSupport(c) && this.clickFor(p, p.getEyePos(), c) != null) {
                        int slot = p.getInventory().getSelectedSlot();
                        if (!this.holdBlocks(p)) {
                           return;
                        }

                        if (!this.place(p, c)) {
                           if (slot != p.getInventory().getSelectedSlot()) {
                              p.getInventory().setSelectedSlot(slot);
                           }
                        } else if (this.switchBack.value && slot != p.getInventory().getSelectedSlot()) {
                           this.savedSlot = slot;
                           this.catching = true;
                        }

                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean deepBelow(double x, double z, int level) {
      int bottom = this.mc.world.getBottomY();

      for (int ly = level - 1; ly >= Math.max(bottom, level - (int)this.minDrop.value - 1); ly--) {
         if (this.footprintSolid(x, z, ly)) {
            return false;
         }
      }

      return true;
   }

   private void endCatch(ClientPlayerEntity p) {
      if (this.catching && this.switchBack.value && this.savedSlot >= 0 && this.savedSlot != p.getInventory().getSelectedSlot()) {
         p.getInventory().setSelectedSlot(this.savedSlot);
      }

      this.catching = false;
      this.savedSlot = -1;
      this.placed.clear();
   }

   private boolean dangerousFall(ClientPlayerEntity p) {
      double x = p.getX();
      double y = p.getY();
      double z = p.getZ();
      Vec3d v = p.getVelocity();
      double vx = v.x;
      double vy = v.y;
      double vz = v.z;
      int bottom = this.mc.world.getBottomY();

      for (int k = 1; k <= 80; k++) {
         double ny = y + vy;
         double nx = x + vx;
         double nz = z + vz;
         if (vy < 0.0) {
            for (int ly = MathHelper.floor(y - 1.0E-4); ly >= MathHelper.floor(ny); ly--) {
               if (this.footprintSolid(nx, nz, ly)) {
                  double drop = this.groundFeet - (ly + 1);
                  return drop > this.minDrop.value;
               }
            }
         }

         x = nx;
         y = ny;
         z = nz;
         vx *= 0.91;
         vz *= 0.91;
         vy = (vy - 0.08) * 0.98;
         if (ny < bottom - 2) {
            return true;
         }
      }

      return this.groundFeet - y > this.minDrop.value;
   }

   private BlockPos plan(ClientPlayerEntity p) {
      double x = p.getX();
      double y = p.getY();
      double z = p.getZ();
      Vec3d v = p.getVelocity();
      double vx = v.x;
      double vy = v.y;
      double vz = v.z;
      int level = MathHelper.floor(this.groundFeet + 0.001) - 1;
      if (y < level + 1 + 0.2) {
         level = MathHelper.floor(y - 0.5) - 1;
      }

      BlockPos target = null;

      for (int k = 1; k <= 30; k++) {
         x += vx;
         y += vy;
         z += vz;
         vx *= 0.91;
         vz *= 0.91;
         vy = (vy - 0.08) * 0.98;
         if (vy < 0.0 && y <= level + 1 + 1.2) {
            target = BlockPos.ofFloored(x, level, z);
            break;
         }
      }

      if (target == null) {
         target = BlockPos.ofFloored(x, level, z);
      }

      Box body = p.getBoundingBox().expand(0.05);
      Box next = body.offset(p.getVelocity());
      List<BlockPos> path = new ArrayList<>();
      double px = p.getX();
      double py = p.getY();
      double pz = p.getZ();
      double pvx = v.x;
      double pvy = v.y;
      double pvz = v.z;

      for (int kx = 0; kx <= 30; kx++) {
         for (double ox : new double[]{-0.25, 0.25}) {
            for (double oz : new double[]{-0.25, 0.25}) {
               BlockPos c = BlockPos.ofFloored(px + ox, level, pz + oz);
               if (!path.contains(c)) {
                  path.add(c);
               }
            }
         }

         if (BlockPos.ofFloored(px, level, pz).equals(target)) {
            break;
         }

         px += pvx;
         py += pvy;
         pz += pvz;
         pvx *= 0.91;
         pvz *= 0.91;
         pvy = (pvy - 0.08) * 0.98;
      }

      Vec3d eye0 = p.getEyePos();
      boolean attached = false;

      for (int i = path.size() - 1; i >= 0; i--) {
         BlockPos c = path.get(i);
         if (!this.free(c)) {
            if (this.solid(c)) {
               attached = true;
            }
         } else if (this.hasSupport(c)) {
            attached = true;
            if (!body.intersects(new Box(c)) && !next.intersects(new Box(c)) && this.clickFor(p, eye0, c) != null) {
               return c;
            }
         }
      }

      if (attached) {
         return null;
      } else {
         Vec3d eye = p.getEyePos();
         ArrayDeque<BlockPos> queue = new ArrayDeque<>();
         Set<BlockPos> seen = new HashSet<>();
         queue.add(target);
         seen.add(target);
         int minY = level - 2;
         int maxY = level;

         while (!queue.isEmpty() && seen.size() < 4000) {
            BlockPos c = queue.poll();
            if (this.free(c)) {
               if (!body.intersects(new Box(c)) && !next.intersects(new Box(c)) && this.hasSupport(c) && this.clickFor(p, eye, c) != null) {
                  return c;
               }

               for (Direction s : BFS_ORDER) {
                  BlockPos n = c.offset(s);
                  if (n.getY() >= minY
                     && n.getY() <= maxY
                     && !seen.contains(n)
                     && Math.abs(n.getX() - target.getX()) <= 14
                     && Math.abs(n.getZ() - target.getZ()) <= 14) {
                     seen.add(n);
                     queue.add(n);
                  }
               }
            }
         }

         return null;
      }
   }

   private boolean place(ClientPlayerEntity p, BlockPos c) {
      Vec3d eye = p.getEyePos();
      Object[] click = this.clickFor(p, eye, c);
      if (click == null) {
         return false;
      } else {
         BlockHitResult hit = (BlockHitResult)click[0];
         float[] rot = (float[])click[1];
         if (this.silent.value) {
            this.mc.getNetworkHandler().sendPacket(new LookAndOnGround(rot[0], rot[1], p.isOnGround(), p.horizontalCollision));
         } else {
            p.setYaw(rot[0]);
            p.setPitch(rot[1]);
         }

         ActionResult r = this.mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
         boolean ok = r instanceof Success;
         if (r instanceof Success sx && sx.swingSource() == SwingSource.CLIENT) {
            p.swingHand(Hand.MAIN_HAND);
         }

         if (debug) {
            LOGGER.info(
               "[catch] t{} place {} -> {} (feet {} {} {})",
               new Object[]{this.tick, c.toShortString(), ok ? "ok" : r, f(p.getX()), f(p.getY()), f(p.getZ())}
            );
         }

         if (ok) {
            this.placed.put(c, this.tick);
            blocksPlaced++;
         }

         return ok;
      }
   }

   private Object[] clickFor(ClientPlayerEntity p, Vec3d eye, BlockPos c) {
      double reach = p.getBlockInteractionRange() - 0.1;
      Object[] best = null;
      double bestD = Double.MAX_VALUE;
      double[] grid = new double[]{-0.3, 0.0, 0.3};

      for (Direction s : Direction.values()) {
         BlockPos n = c.offset(s);
         if (this.solid(n)) {
            Direction face = s.getOpposite();
            Vec3d nrm = new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
            Vec3d center = Vec3d.ofCenter(n).add(nrm.multiply(0.5));
            if (!(eye.subtract(center).dotProduct(nrm) <= 0.01)) {
               Vec3d u = face.getAxis() == Axis.X ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(1.0, 0.0, 0.0);
               Vec3d w = face.getAxis() == Axis.Y ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(0.0, 1.0, 0.0);

               for (double a : grid) {
                  for (double b : grid) {
                     Vec3d pt = center.add(u.multiply(a)).add(w.multiply(b));
                     double d = eye.distanceTo(pt);
                     if (!(d > reach) && !(d >= bestD)) {
                        float[] rot = rotationTo(eye, pt);
                        Vec3d dir = Vec3d.fromPolar(rot[1], rot[0]);
                        BlockHitResult hit = this.mc
                           .world
                           .raycast(new RaycastContext(eye, eye.add(dir.multiply(reach + 0.5)), ShapeType.OUTLINE, FluidHandling.NONE, p));
                        if (hit.getType() == Type.BLOCK
                           && hit.getBlockPos().equals(n)
                           && hit.getSide() == face
                           && !(eye.distanceTo(hit.getPos()) > reach)) {
                           bestD = d;
                           best = new Object[]{hit, rot};
                        }
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private boolean hasSupport(BlockPos c) {
      for (Direction s : Direction.values()) {
         if (this.solid(c.offset(s))) {
            return true;
         }
      }

      return false;
   }

   private boolean free(BlockPos c) {
      return !this.placed.containsKey(c) && this.mc.world.getBlockState(c).isReplaceable() && this.mc.world.getFluidState(c).isEmpty();
   }

   private boolean solid(BlockPos c) {
      if (this.placed.containsKey(c)) {
         return true;
      } else {
         BlockState st = this.mc.world.getBlockState(c);
         return !st.isReplaceable() && !st.getCollisionShape(this.mc.world, c).isEmpty();
      }
   }

   private boolean footprintSolid(double x, double z, int ly) {
      for (double ox : new double[]{-0.299, 0.299}) {
         for (double oz : new double[]{-0.299, 0.299}) {
            if (this.solid(BlockPos.ofFloored(x + ox, ly, z + oz))) {
               return true;
            }
         }
      }

      return false;
   }

   private boolean holdBlocks(ClientPlayerEntity p) {
      if (isBlock(p.getMainHandStack())) {
         return true;
      } else {
         int best = -1;
         int count = 0;

         for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (isBlock(s) && s.getCount() > count) {
               best = i;
               count = s.getCount();
            }
         }

         if (best < 0) {
            return false;
         } else {
            p.getInventory().setSelectedSlot(best);
            return true;
         }
      }
   }

   private static boolean isBlock(ItemStack s) {
      if (!s.isEmpty() && s.getItem() instanceof BlockItem bi) {
         BlockState st = bi.getBlock().getDefaultState();
         return !st.isAir()
            && st.isOpaque()
            && !st.hasBlockEntity()
            && !(bi.getBlock() instanceof FallingBlock)
            && !st.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).isEmpty();
      } else {
         return false;
      }
   }

   private static float[] rotationTo(Vec3d eye, Vec3d target) {
      Vec3d d = target.subtract(eye);
      double hd = Math.sqrt(d.x * d.x + d.z * d.z);
      float yaw = (float)Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(d.y, hd)));
      return new float[]{yaw, MathHelper.clamp(pitch, -90.0F, 90.0F)};
   }

   private static String f(double v) {
      return String.format(Locale.ROOT, "%.2f", v);
   }

   public boolean isCatching() {
      return this.catching;
   }
}
