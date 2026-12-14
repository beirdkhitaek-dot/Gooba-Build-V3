package ru.avdeeeeeva.goobaa.dig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Block;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.FallingBlock;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.block.LoomBlock;
import net.minecraft.block.MagmaBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.fluid.FluidState;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.CartographyTableBlock;
import net.minecraft.block.CampfireBlock;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.goobaa.HumanAim;
import ru.avdeeeeeva.goobaa.HumanModel;
import ru.avdeeeeeva.goobaa.InputControl;
import ru.avdeeeeeva.mixin.GoobaaKeyAccessor;

public final class DigEngine {
   private final DigEngine.Config cfg;
   private boolean paused;
   private static final boolean DEBUG = Boolean.getBoolean("goobaa.dig.debug");
   private static final Set<Item> FILLER = Set.of(
      Items.COBBLESTONE,
      Items.COBBLED_DEEPSLATE,
      Items.DIRT,
      Items.COARSE_DIRT,
      Items.NETHERRACK,
      Items.STONE,
      Items.DEEPSLATE,
      Items.ANDESITE,
      Items.DIORITE,
      Items.GRANITE,
      Items.TUFF,
      Items.CALCITE,
      Items.BLACKSTONE,
      Items.END_STONE,
      Items.SANDSTONE,
      Items.MOSSY_COBBLESTONE,
      Items.ROOTED_DIRT,
      Items.BASALT,
      Items.SMOOTH_BASALT,
      Items.MUD
   );
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final Random rnd = new Random();
   private final HumanAim aim = new HumanAim();
   private DigEngine.State state = DigEngine.State.IDLE;
   private final boolean[] wasDown = new boolean[3];
   private DigPlan plan;
   private List<int[]> path = new ArrayList<>();
   private int pi;
   private boolean reversed;
   private int band;
   private List<Integer> bands = new ArrayList<>();
   private int targetFeet;
   private long startTick;
   private long tickN;
   private int approachIdx;
   private BlockPos work;
   private int[] stand;
   private List<int[]> route;
   private int[] walkOrder;
   private final Set<Long> unreachable = new HashSet<>();
   private final Map<Long, Integer> workFails = new HashMap<>();
   private final Set<BlockPos> kept = new HashSet<>();
   private final Map<BlockPos, Integer> fills = new HashMap<>();
   private final Map<BlockPos, Long> fluidSince = new HashMap<>();
   private final Map<BlockPos, Long> fluidSkip = new HashMap<>();
   private BlockPos fluidJob;
   private long fluidJobStart;
   private long waitSince = -1L;
   private int placeCooldown;
   private boolean wFwd;
   private boolean wBack;
   private boolean wLeft;
   private boolean wRight;
   private boolean wSneak;
   private boolean wJump;
   private boolean wAttack;
   private final Map<KeyBinding, Boolean> held = new HashMap<>();
   private boolean placing;
   private boolean aimValid;
   private Vec3d aimBase = Vec3d.ZERO;
   private Vec3d axU = Vec3d.ZERO;
   private Vec3d axV = Vec3d.ZERO;
   private double driftScale = 1.0;
   private final HumanModel.Ou du = new HumanModel.Ou();
   private final HumanModel.Ou dv = new HumanModel.Ou();
   private double spotU;
   private double spotV;
   private double aimRoomU = 0.4;
   private double aimRoomV = 0.4;
   public long finishedAt;
   private final Set<BlockPos> allowed = new HashSet<>();
   private Direction requiredFace;
   private Vec3d lastProgressPos = Vec3d.ZERO;
   private long lastProgressTick;
   private int fullTicks;
   private double resumeAt;
   private int leftovers;
   public static int placedBlocks;
   public static int spongesUsed;
   public static int climbs;
   public static int fails;
   public static String lastFail = "";
   private static int shardDown = 1;
   private static boolean shardLearned;
   private BlockPos probeTop;
   private BlockPos probeBelow;
   private int probeTicks;
   private boolean pillaring;
   private int[] descentCell;
   private int descentBlocked;
   private double descentForward = -1.0;
   private Vec3d descentHeading = Vec3d.ZERO;
   private int noDescentTicks;
   private static final int[][] AROUND = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private int[] bfsDist;
   private int[] bfsPrev;
   private int climbTicks;
   private int[] climbStep;
   private int climbFrom;
   private long climbStepStart;
   private BlockPos pillarAt;
   private int pillarTicks;
   private int[] climbSpot;
   private int climbSpotTicks;
   private boolean cleanup;
   private ItemStack shardStack = ItemStack.EMPTY;
   private int cleanupRounds;
   private int endSettle;
   private double hesitateUntil;
   private int stepCell = Integer.MIN_VALUE;
   private double stepU;
   private double stepV;
   private static final int LIQUID_NONE = 0;
   private static final int LIQUID_WAIT = 1;
   private static final int LIQUID_BUSY = 2;
   private static final int SWAPPING = -2;
   private BlockPos shardAimAt;
   private int shardAimTicks;
   private final Set<BlockPos> shardSkip = new HashSet<>();
   private int mismatchTicks;
   private int lastLeft = -1;
   private int skips;
   private long lastDigTick;
   private long lastGuardCall;
   public static double camPeak;
   public static int camSnaps;
   public static int camFrames;

   public DigEngine(DigEngine.Config cfg) {
      this.cfg = cfg;
   }

   public boolean running() {
      return this.state != DigEngine.State.IDLE;
   }

   public boolean isPaused() {
      return this.paused;
   }

   public void setPaused(boolean on) {
      this.paused = on;
      if (on) {
         this.wFwd = this.wBack = this.wLeft = this.wRight = this.wSneak = this.wJump = this.wAttack = false;
         this.applyKeys();
         if (this.mc.interactionManager != null) {
            this.mc.interactionManager.cancelBlockBreaking();
         }
      }
   }

   public void stop() {
      this.stopRun();
   }

   public float progress() {
      return this.state != DigEngine.State.IDLE && !this.bands.isEmpty()
         ? MathHelper.clamp((this.band + (this.path.isEmpty() ? 0.0F : (float)this.pi / this.path.size())) / this.bands.size(), 0.0F, 1.0F)
         : 0.0F;
   }

   public String phase() {
      return this.state == DigEngine.State.IDLE ? "idle" : (this.cleanup ? "clean-up" : this.band + 1 + "/" + this.bands.size());
   }

   public DigPlan plan() {
      return this.plan;
   }

   public int keptCount() {
      return this.kept.size();
   }

   private void stopRun() {
      this.state = DigEngine.State.IDLE;
      this.paused = false;
      this.aim.stop();
      this.aimValid = false;
      this.allowed.clear();
      InputControl.lockCamera(false);
      this.wFwd = this.wBack = this.wLeft = this.wRight = this.wSneak = this.wJump = this.wAttack = false;
      this.applyKeys();
      if (this.mc.interactionManager != null) {
         this.mc.interactionManager.cancelBlockBreaking();
      }

      this.resetRecovery();
   }

   private void resetRecovery() {
      this.climbStep = null;
      this.pillarAt = null;
      this.climbTicks = 0;
   }

   private void say(String s) {
      if (this.mc.player != null) {
         this.mc.player.sendMessage(Text.literal(s), true);
      }
   }

   private void fail(String why) {
      if (DEBUG) {
         System.out.println("[dig dbg] FAIL " + why);
      }

      fails++;
      lastFail = why;
      this.say("§cArea Dig §7stopped: " + why);
      this.stopRun();
   }

   public void tick() {
      ClientPlayerEntity p = this.mc.player;
      if (p != null && this.mc.world != null) {
         this.tickN++;
         double now = HumanModel.now();
         if (this.mc.currentScreen != null) {
            this.wFwd = this.wBack = this.wLeft = this.wRight = this.wSneak = this.wJump = this.wAttack = false;
            this.applyKeys();
         } else if (this.state != DigEngine.State.IDLE) {
            if (!p.isDead() && !p.hasVehicle() && !p.isGliding()) {
               this.wFwd = this.wBack = this.wLeft = this.wRight = this.wSneak = this.wJump = this.wAttack = false;
               this.aimValid = false;
               this.allowed.clear();
               this.requiredFace = null;
               this.placing = false;
               if (this.placeCooldown > 0) {
                  this.placeCooldown--;
               }

               if (this.paused || now < this.resumeAt) {
                  this.applyKeys();
               } else if (!this.pickaxeAround(p)) {
                  this.applyKeys();
               } else {
                  boolean busy = this.unstuckHead(p);
                  if (!busy && this.pillarAt != null && !p.isOnGround() && !p.isTouchingWater()) {
                     this.climb(p, this.feetY(p));
                     busy = true;
                  }

                  if (!busy && this.state != DigEngine.State.APPROACH && this.liquids(p) == 2) {
                     busy = true;
                     this.waitSince = -1L;
                  }

                  if (!busy && (this.pillarAt != null || this.climbStep != null)) {
                     this.climb(p, this.feetY(p));
                     busy = true;
                  }

                  if (!busy && this.state != DigEngine.State.APPROACH) {
                     int lq = this.liquids(p);
                     if (lq == 2) {
                        busy = true;
                        this.waitSince = -1L;
                     } else if (lq == 1 && (this.state == DigEngine.State.FOLLOW || this.state == DigEngine.State.DESCEND)) {
                        if (this.waitSince < 0L) {
                           this.waitSince = this.tickN;
                        }

                        if (this.tickN - this.waitSince < 100L) {
                           this.keepLook();
                           busy = true;
                        }
                     } else {
                        this.waitSince = -1L;
                     }
                  }

                  if (!busy) {
                     switch (this.state) {
                        case APPROACH:
                           this.approach(p);
                           break;
                        case DESCEND:
                           this.descendNormal(p);
                           break;
                        case FOLLOW:
                           this.followNormal(p);
                     }
                  }

                  if (this.state != DigEngine.State.IDLE) {
                     this.progressGuard(p);
                     this.stallGuard();
                     if (this.state != DigEngine.State.IDLE) {
                        if (DEBUG && this.tickN % 10L == 0L) {
                           Object ch = this.mc.crosshairTarget instanceof BlockHitResult bh0 && bh0.getType() == HitResult.Type.BLOCK
                              ? bh0.getBlockPos().toShortString() + " " + bh0.getSide()
                              : "-";
                           System.out
                              .println(
                                 "[dig dbg] "
                                    + this.state
                                    + " pi="
                                    + this.pi
                                    + " pos="
                                    + String.format("%.2f,%.2f,%.2f", p.getX(), p.getY(), p.getZ())
                                    + " fy="
                                    + MathHelper.floor(p.getY() + 0.001)
                                    + " tf="
                                    + this.targetFeet
                                    + " keys="
                                    + (this.wFwd ? "W" : "")
                                    + (this.wBack ? "S" : "")
                                    + (this.wLeft ? "A" : "")
                                    + (this.wRight ? "D" : "")
                                    + (this.wJump ? "J" : "")
                                    + " atk="
                                    + this.wAttack
                                    + " allowed="
                                    + this.allowed
                                    + " face="
                                    + this.requiredFace
                                    + " cross="
                                    + ch
                                    + " work="
                                    + (this.work == null ? "-" : this.work.toShortString())
                                    + " stand="
                                    + (this.stand == null ? "-" : this.stand[0] + "," + this.stand[1])
                                    + (this.placing ? " PLACING" : "")
                                    + (this.fluidJob != null ? " fluid=" + this.fluidJob.toShortString() : "")
                              );
                        }

                        this.holdTool(p);
                        this.decideAttack(p);
                        this.applyKeys();
                     }
                  }
               }
            } else {
               this.stopRun();
            }
         }
      } else {
         this.stopRun();
      }
   }

   private boolean keepLook() {
      if (this.aimBase.lengthSquared() > 0.0) {
         this.aimValid = true;
      }

      return this.aimValid;
   }

   private int pickaxeSlot(ClientPlayerEntity p) {
      if (this.plan != null && this.plan.shard && !this.shardStack.isEmpty()) {
         if (this.cleanup) {
            return this.otherPickaxe(p);
         }

         for (int i = 0; i < 9; i++) {
            if (this.isShard(p.getInventory().getStack(i))) {
               return i;
            }
         }
      }

      if (p.getMainHandStack().isIn(ItemTags.PICKAXES)) {
         return p.getInventory().getSelectedSlot();
      } else {
         for (int ix = 0; ix < 9; ix++) {
            if (p.getInventory().getStack(ix).isIn(ItemTags.PICKAXES)) {
               return ix;
            }
         }

         return -1;
      }
   }

   private boolean pickaxeAround(ClientPlayerEntity p) {
      int slot = this.pickaxeSlot(p);
      if (slot < 0) {
         if (this.tickN % 60L == 0L) {
            this.say("§cArea Dig §7waiting: put a pickaxe in the hotbar");
         }

         return false;
      } else {
         ItemStack s = p.getInventory().getStack(slot);
         if (s.isDamageable() && s.getMaxDamage() - s.getDamage() <= 2) {
            this.fail("the pickaxe is about to break");
            return false;
         } else {
            return true;
         }
      }
   }

   private void holdTool(ClientPlayerEntity p) {
      if (this.placing) {
         this.wAttack = false;
         this.allowed.clear();
      } else {
         int slot = this.pickaxeSlot(p);
         if (slot < 0 || slot != p.getInventory().getSelectedSlot()) {
            if (slot >= 0) {
               p.getInventory().setSelectedSlot(slot);
            }

            this.allowed.clear();
         }
      }
   }

   public boolean start(BlockPos a, BlockPos b, boolean drill) {
      ClientPlayerEntity p = this.mc.player;
      if (p == null || this.mc.world == null) {
         return false;
      } else if (a != null && b != null) {
         DigPlan pl = new DigPlan(a, b, drill);
         String problem = pl.problem();
         if (problem != null) {
            this.say("§cArea Dig §7" + problem);
            return false;
         } else {
            this.plan = pl;
            this.kept.clear();
            this.fills.clear();
            this.fluidSince.clear();
            this.fluidSkip.clear();
            this.fluidJob = null;
            List<Integer> sched = this.schedule(pl);
            if (sched == null) {
               this.say("§bArea Dig §7nothing to dig in that area");
               this.plan = null;
               return false;
            } else {
               this.bands = sched;
               this.cleanup = false;
               this.cleanupRounds = 0;
               this.shardStack = ItemStack.EMPTY;
               if (pl.shard) {
                  if (p.getMainHandStack().isIn(ItemTags.PICKAXES)) {
                     this.shardStack = p.getMainHandStack().copy();
                  } else {
                     for (int i = 0; i < 9 && this.shardStack.isEmpty(); i++) {
                        if (p.getInventory().getStack(i).isIn(ItemTags.PICKAXES)) {
                           this.shardStack = p.getInventory().getStack(i).copy();
                        }
                     }
                  }
               }

               this.reversed = pl.contains(p.getBlockX(), Math.min(Math.max(p.getBlockY(), pl.y0), pl.y1), p.getBlockZ())
                  && p.getBlockY() <= pl.y1 + 1;
               this.band = 0;
               this.path = pl.path(this.reversed);
               this.buildWalkOrder();
               this.pi = 0;
               this.approachIdx = 0;
               this.targetFeet = this.bands.get(0);
               this.leftovers = 0;
               this.unreachable.clear();
               this.work = null;
               this.resetRecovery();
               this.lastLeft = -1;
               this.skips = 0;
               this.lastDigTick = this.tickN;
               this.paused = false;
               this.resumeAt = 0.0;
               this.lastProgressTick = this.tickN;
               this.lastProgressPos = p.getEntityPos();
               this.startTick = this.tickN;
               this.state = DigEngine.State.APPROACH;
               this.aim.stop();
               InputControl.lockCamera(true);
               this.say(
                  "§bArea Dig §7starting: "
                     + pl.sizeX()
                     + " x "
                     + pl.sizeY()
                     + " x "
                     + pl.sizeZ()
                     + ", "
                     + this.bands.size()
                     + " band"
                     + (this.bands.size() == 1 ? "" : "s")
               );
               if (DEBUG) {
                  System.out.println("[dig dbg] bands " + this.bands);
               }

               return true;
            }
         }
      } else {
         this.say("§cArea Dig §7choose the area first");
         return false;
      }
   }

   private List<Integer> schedule(DigPlan pl) {
      int top = Integer.MIN_VALUE;

      label110:
      for (int y = pl.y1; y >= pl.y0; y--) {
         for (int x = pl.x0; x <= pl.x1; x++) {
            for (int z = pl.z0; z <= pl.z1; z++) {
               BlockPos q = new BlockPos(x, y, z);
               if (this.mineable(q) || !this.mc.world.getFluidState(q).isEmpty()) {
                  top = y;
                  break label110;
               }
            }
         }
      }

      if (top == Integer.MIN_VALUE) {
         return null;
      } else {
         List<Integer> out = new ArrayList<>();
         if (!pl.shard) {
            int f = Math.max(pl.y0, top - 1);

            while (true) {
               out.add(f);
               if (f == pl.y0) {
                  return out;
               }

               f = Math.max(pl.y0, f - 2);
            }
         } else {
            int f1 = Integer.MIN_VALUE;

            for (int f : new int[]{top - 2, top - 1, top}) {
               if (f >= pl.y0 && this.facesFit(pl, f)) {
                  f1 = f;
                  break;
               }
            }

            if (f1 == Integer.MIN_VALUE) {
               f1 = Math.max(pl.y0, top - 2);
            }

            if (shardDown == 1) {
               int fx = f1;

               while (true) {
                  out.add(fx);
                  if (fx == pl.y0) {
                     return out;
                  }

                  fx = Math.max(pl.y0, fx - 3);
               }
            } else {
               List<Integer> steps = shardSteps(f1 - pl.y0);
               if (steps == null && f1 - 1 >= pl.y0 && this.facesFit(pl, f1 - 1)) {
                  f1--;
                  steps = shardSteps(f1 - pl.y0);
               }

               out.add(f1);
               int fx = f1;
               if (steps != null) {
                  for (int st : steps) {
                     fx -= st;
                     out.add(fx);
                  }
               } else {
                  while (fx - 3 > pl.y0) {
                     fx -= 3;
                     out.add(fx);
                  }
               }

               return out;
            }
         }
      }
   }

   private boolean facesFit(DigPlan pl, int f) {
      for (int y = f; y <= f + 2; y++) {
         if (y > pl.y1 && !this.rowEmpty(pl, y)) {
            return false;
         }
      }

      return true;
   }

   private boolean rowEmpty(DigPlan pl, int y) {
      for (int x = pl.x0; x <= pl.x1; x++) {
         for (int z = pl.z0; z <= pl.z1; z++) {
            if (!this.harmlessAbove(new BlockPos(x, y, z), pl)) {
               return false;
            }
         }
      }

      return true;
   }

   private boolean harmlessAbove(BlockPos q, DigPlan pl) {
      BlockState s = this.mc.world.getBlockState(q);
      if (s.isAir() || s.getHardness(this.mc.world, q) < 0.0F) {
         return true;
      } else if (!s.getFluidState().isEmpty()) {
         return false;
      } else {
         return !s.isReplaceable() && !s.getCollisionShape(this.mc.world, q).isEmpty()
            ? q.getY() > pl.y1 && s.getBlock() instanceof FallingBlock
            : true;
      }
   }

   private static List<Integer> shardSteps(int d) {
      if (d == 0) {
         return List.of();
      } else if (d >= 2 && d != 3) {
         int rest = d - 2;
         int threes = rest / 3;
         int rem = rest % 3;
         if (rem == 1) {
            threes--;
            rem = 4;
         }

         List<Integer> s = new ArrayList<>();

         for (int i = 0; i < threes; i++) {
            s.add(3);
         }

         if (rem == 2) {
            s.add(2);
         }

         if (rem == 4) {
            s.add(2);
            s.add(2);
         }

         s.add(2);
         return s;
      } else {
         return null;
      }
   }

   private static Direction dirOf(int dx, int dz) {
      if (dx > 0) {
         return Direction.EAST;
      } else if (dx < 0) {
         return Direction.WEST;
      } else {
         return dz > 0 ? Direction.SOUTH : Direction.NORTH;
      }
   }

   private double hum() {
      return this.cfg.humanize() / 100.0;
   }

   private int feetY(ClientPlayerEntity p) {
      return MathHelper.floor(p.getY() + 0.001);
   }

   private boolean inFoot(int x, int z) {
      return x >= this.plan.x0 && x <= this.plan.x1 && z >= this.plan.z0 && z <= this.plan.z1;
   }

   private int footIdx(int x, int z) {
      return (x - this.plan.x0) * this.plan.sizeZ() + (z - this.plan.z0);
   }

   private int[] footCell(int i) {
      return new int[]{this.plan.x0 + i / this.plan.sizeZ(), this.plan.z0 + i % this.plan.sizeZ()};
   }

   private void buildWalkOrder() {
      this.walkOrder = new int[this.plan.sizeX() * this.plan.sizeZ()];
      Arrays.fill(this.walkOrder, Integer.MAX_VALUE);

      for (int i = 0; i < this.path.size(); i++) {
         int[] c = this.path.get(i);
         int k = this.footIdx(c[0], c[1]);
         if (this.walkOrder[k] == Integer.MAX_VALUE) {
            this.walkOrder[k] = i;
         }
      }
   }

   private boolean mineable(BlockPos bp) {
      BlockState s = this.mc.world.getBlockState(bp);
      return !s.isAir()
         && s.getFluidState().isEmpty()
         && s.getHardness(this.mc.world, bp) >= 0.0F
         && !s.getOutlineShape(this.mc.world, bp).isEmpty();
   }

   private boolean holdsLiquid(BlockPos q) {
      for (Direction d : Direction.values()) {
         BlockPos n = q.offset(d);
         if (!this.plan.contains(n.getX(), n.getY(), n.getZ()) && !this.mc.world.getFluidState(n).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   private boolean isTarget(BlockPos q) {
      if (this.plan.contains(q.getX(), q.getY(), q.getZ()) && this.mineable(q)) {
         return this.kept.contains(q) ? false : !this.fills.containsKey(q) || !this.touchesLiquid(q);
      } else {
         return false;
      }
   }

   private boolean nearLiquid(BlockPos q) {
      return !this.mc.world.getFluidState(q).isEmpty() || this.touchesLiquid(q);
   }

   private boolean dryColumn(int[] c, int L, int y) {
      for (int h = L; h <= y; h++) {
         if (this.nearLiquid(new BlockPos(c[0], h, c[1]))) {
            return false;
         }
      }

      return true;
   }

   private boolean touchesLiquid(BlockPos q) {
      for (Direction d : Direction.values()) {
         if (!this.mc.world.getFluidState(q.offset(d)).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   private boolean solidAt(BlockPos q) {
      BlockState s = this.mc.world.getBlockState(q);
      return !s.getCollisionShape(this.mc.world, q).isEmpty();
   }

   private boolean floorOk(BlockPos f) {
      BlockState s = this.mc.world.getBlockState(f);
      if (s.getFluidState().isEmpty() && !s.getCollisionShape(this.mc.world, f).isEmpty()) {
         Block b = s.getBlock();
         return !(b instanceof MagmaBlock) && !(b instanceof CampfireBlock);
      } else {
         return false;
      }
   }

   private boolean bodyClear(BlockPos q) {
      BlockState s = this.mc.world.getBlockState(q);
      return walkableFluid(s.getFluidState()) && s.getCollisionShape(this.mc.world, q).isEmpty();
   }

   private static boolean walkableFluid(FluidState f) {
      return f.isEmpty() || f.isIn(FluidTags.WATER) && !f.isStill();
   }

   private boolean bodyClearOrOurs(BlockPos q) {
      BlockState s = this.mc.world.getBlockState(q);
      return !walkableFluid(s.getFluidState()) ? false : s.getCollisionShape(this.mc.world, q).isEmpty() || this.isTarget(q);
   }

   private void approach(ClientPlayerEntity p) {
      int fy = this.feetY(p);
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      if (!p.isOnGround() && !p.isTouchingWater()) {
         this.keepLook();
      } else if (this.inFoot(mx, mz)) {
         if (fy < this.targetFeet && this.band == 0 && fy >= this.plan.y0) {
            this.rebase(fy);
         }

         this.descentForward = -1.0;
         this.state = DigEngine.State.DESCEND;
      } else {
         this.walkTo(p, MathHelper.clamp(mx, this.plan.x0, this.plan.x1) + 0.5, MathHelper.clamp(mz, this.plan.z0, this.plan.z1) + 0.5);
      }
   }

   private void rebase(int fy) {
      int step = this.shardHits() ? 3 : 2;
      List<Integer> nb = new ArrayList<>();
      int f = fy;

      while (true) {
         nb.add(f);
         if (f == this.plan.y0) {
            this.bands = nb;
            this.band = 0;
            this.targetFeet = nb.get(0);
            if (DEBUG) {
               System.out.println("[dig dbg] bands from where we stand " + this.bands);
            }

            return;
         }

         f = Math.max(this.plan.y0, f - step);
      }
   }

   private void enterBand() {
      this.probeTop = this.probeBelow = null;
      this.shardSkip.clear();
      this.work = null;
      this.route = null;
      this.pillaring = false;
      this.descentForward = -1.0;
      this.descentHeading = Vec3d.ZERO;
      this.state = DigEngine.State.FOLLOW;
   }

   private boolean descendable(int[] c, int fy) {
      if (this.shardHits()) {
         if (c[0] - 1 < this.plan.x0 || c[0] + 1 > this.plan.x1 || c[1] - 1 < this.plan.z0 || c[1] + 1 > this.plan.z1) {
            return false;
         }

         for (int y = this.targetFeet - 1; y <= fy - 1; y++) {
            for (int x = c[0] - 2; x <= c[0] + 2; x++) {
               for (int z = c[1] - 2; z <= c[1] + 2; z++) {
                  if (!walkableFluid(this.mc.world.getFluidState(new BlockPos(x, y, z)))) {
                     return false;
                  }
               }
            }
         }

         for (int y = this.targetFeet; y <= fy - 1; y++) {
            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  for (int k = 0; k < shardDown; k++) {
                     if (!this.hitSafe(new BlockPos(c[0] + dx, y - k, c[1] + dz), true)) {
                        return false;
                     }
                  }
               }
            }
         }
      }

      for (int y = this.targetFeet - 1; y <= fy - 1; y++) {
         BlockPos q = new BlockPos(c[0], y, c[1]);
         if (!walkableFluid(this.mc.world.getFluidState(q))) {
            return false;
         }

         if (y >= this.targetFeet && !this.bodyClear(q) && !this.isTarget(q)) {
            return false;
         }

         if (y >= this.targetFeet) {
            for (Direction d : Type.HORIZONTAL) {
               if (this.mc.world.getFluidState(q.offset(d)).isIn(FluidTags.LAVA)) {
                  return false;
               }
            }
         }
      }

      return this.floorOk(new BlockPos(c[0], this.targetFeet - 1, c[1]));
   }

   private void descendNormal(ClientPlayerEntity p) {
      int fy = this.feetY(p);
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      int[] c = new int[]{mx, mz};
      if (!p.isOnGround()) {
         if (!this.keepLook()) {
            this.aimAtFloor(new BlockPos(mx, fy - 1, mz));
         }
      } else if (fy < this.targetFeet) {
         if (!this.toClimbSpot(p, fy)) {
            this.climb(p, fy);
         }
      } else if (fy == this.targetFeet) {
         this.enterBand();
      } else if (this.inFoot(mx, mz) && this.descendable(c, fy)) {
         BlockPos floor = new BlockPos(mx, fy - 1, mz);
         boolean gone = this.mc.world.getBlockState(floor).getCollisionShape(this.mc.world, floor).isEmpty() && !this.mineable(floor);
         if (Math.hypot(p.getX() - (mx + 0.5), p.getZ() - (mz + 0.5)) > (gone ? 0.1 : 0.2)) {
            this.walkTo(p, mx + 0.5, mz + 0.5);
         } else {
            if (this.descentForward < 0.0) {
               this.descentForward = 0.1 + this.rnd.nextDouble() * 0.3;
            }

            if (this.shardHits() && this.probeTop != null && !this.mineable(this.probeTop)) {
               if (this.probeTicks++ < 12) {
                  this.aimAtFloor(floor);
                  return;
               }

               int depth = !this.mc.world.getBlockState(this.probeBelow).isAir() && shardDown != 2 ? 1 : 2;
               if (DEBUG) {
                  System.out.println("[dig dbg] shard digs " + depth + " deep from above");
               }

               shardDown = depth;
               shardLearned = true;
               this.probeTop = this.probeBelow = null;
            }

            if (gone) {
               this.aimAtFloor(floor);
            } else {
               this.allowed.add(floor);
               if (this.shardHits()) {
                  this.requiredFace = Direction.UP;
                  if (!shardLearned && this.probeTop == null && this.mineable(floor.down())) {
                     this.probeTop = floor;
                     this.probeBelow = floor.down();
                     this.probeTicks = 0;
                  }
               }

               this.aimAtFloor(floor);
            }
         }
      } else {
         int[] to = this.nearestDescent(p, fy);
         if (to == null) {
            if (++this.noDescentTicks < 240) {
               this.keepLook();
            } else {
               this.noDescentTicks = 0;
               if (DEBUG) {
                  System.out.println("[dig dbg] nowhere to dig down from feet " + fy + ": going on");
               }

               this.bandDone(p);
            }
         } else {
            this.noDescentTicks = 0;
            this.walkCells(p, to, fy);
         }
      }
   }

   private int[] nearestDescent(ClientPlayerEntity p, int fy) {
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      if (!this.inFoot(mx, mz)) {
         return null;
      } else {
         this.bfs(fy, mx, mz);
         int best = -1;
         int bestD = Integer.MAX_VALUE;

         for (int i = 0; i < this.bfsDist.length; i++) {
            if (this.bfsDist[i] >= 0 && this.bfsDist[i] < bestD && this.descendable(this.footCell(i), fy)) {
               best = i;
               bestD = this.bfsDist[i];
            }
         }

         return best < 0 ? null : this.footCell(best);
      }
   }

   private boolean shardSafe(BlockPos q) {
      if (this.plan.contains(q.getX(), q.getY(), q.getZ())) {
         return true;
      } else {
         BlockState s = this.mc.world.getBlockState(q);
         return !s.isAir()
               && (s.getFluidState().isEmpty() || !s.getCollisionShape(this.mc.world, q).isEmpty())
               && !(s.getHardness(this.mc.world, q) < 0.0F)
            ? q.getY() > this.plan.y1 && this.harmlessAbove(q, this.plan)
            : true;
      }
   }

   private void pillar(ClientPlayerEntity p, BlockPos at) {
      int slot = this.fillerSlot(p);
      if (slot == -2) {
         this.placing = true;
      } else if (slot < 0) {
         this.fail("no blocks to place: keep some cobblestone or dirt in the inventory");
      } else {
         this.pillaring = true;
         this.placing = true;
         if (p.getInventory().getSelectedSlot() != slot) {
            p.getInventory().setSelectedSlot(slot);
         }

         BlockPos against = at.down();
         this.setAim(Vec3d.ofCenter(against).add(0.0, 0.5, 0.0), new Vec3d(1.0, 0.0, 0.0), new Vec3d(0.0, 0.0, 1.0), 0.3, 0.2, 0.2);
         if (p.isOnGround()) {
            if (p.getPitch() > 60.0F) {
               this.wJump = true;
            }
         } else if (p.getY() >= at.getY() + 1.0) {
            this.placeOn(p, against, Direction.UP, true);
         } else {
            this.wJump = true;
         }
      }
   }

   private boolean placeOn(ClientPlayerEntity p, BlockPos against, Direction side, boolean blind) {
      if (this.placeCooldown > 0) {
         return false;
      } else {
         BlockHitResult hit = null;
         if (this.mc.crosshairTarget instanceof BlockHitResult bh
            && bh.getType() == HitResult.Type.BLOCK
            && bh.getBlockPos().equals(against)
            && bh.getSide() == side) {
            hit = bh;
         } else if (blind) {
            hit = new BlockHitResult(
               Vec3d.ofCenter(against).add(side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5),
               side,
               against,
               false
            );
         }

         if (hit == null) {
            return false;
         } else {
            ActionResult r = this.mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
            if (!r.isAccepted()) {
               return false;
            } else {
               p.swingHand(Hand.MAIN_HAND);
               this.placeCooldown = 4 + this.rnd.nextInt(3);
               placedBlocks++;
               return true;
            }
         }
      }
   }

   private void followNormal(ClientPlayerEntity p) {
      int L = this.targetFeet;
      int fy = this.feetY(p);
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      if (p.isTouchingWater() && !p.isOnGround()) {
         this.wJump = true;
         this.keepLook();
      } else if (!p.isOnGround()) {
         this.keepLook();
      } else if (fy < L) {
         if (!this.toClimbSpot(p, fy)) {
            this.climb(p, fy);
         }
      } else {
         this.climbTicks = 0;
         if (!this.inFoot(mx, mz)) {
            this.walkTo(p, MathHelper.clamp(mx, this.plan.x0, this.plan.x1) + 0.5, MathHelper.clamp(mz, this.plan.z0, this.plan.z1) + 0.5);
         } else if (fy > L) {
            this.state = DigEngine.State.DESCEND;
            this.descentForward = -1.0;
         } else {
            if (this.work == null || !this.isTarget(this.work)) {
               this.pickWork(p);
            }

            if (this.work == null) {
               if (++this.endSettle < 10) {
                  this.keepLook();
               } else {
                  this.endSettle = 0;
                  this.bandDone(p);
               }
            } else {
               this.endSettle = 0;
               if (mx == this.stand[0] && mz == this.stand[1]) {
                  for (int y = L + 6; y >= L; y--) {
                     BlockPos q = new BlockPos(this.work.getX(), y, this.work.getZ());
                     if (this.isTarget(q) && this.aimTarget(p, q)) {
                        return;
                     }
                  }

                  if (!this.shardHits()
                     && this.work.getY() >= L + 2
                     && (this.stand[0] != this.work.getX() || this.stand[1] != this.work.getZ())
                     && this.dryColumn(new int[]{this.work.getX(), this.work.getZ()}, L, this.work.getY())) {
                     this.bfs(L, mx, mz);
                     int ci = this.footIdx(this.work.getX(), this.work.getZ());
                     List<int[]> way = this.bfsDist[ci] >= 0 ? this.wayTo(ci) : null;
                     if (way != null) {
                        this.stand = new int[]{this.work.getX(), this.work.getZ()};
                        this.route = way;
                        return;
                     }
                  }

                  this.unreachable.add(this.work.asLong());
                  this.work = null;
               } else {
                  int at = -1;

                  for (int i = 0; i < this.route.size(); i++) {
                     if (this.route.get(i)[0] == mx && this.route.get(i)[1] == mz) {
                        at = i;
                        break;
                     }
                  }

                  if (at >= 0 && at + 1 < this.route.size()) {
                     int[] nx = this.route.get(at + 1);
                     this.stepInto(p, nx, L);
                  } else {
                     this.work = null;
                  }
               }
            }
         }
      }
   }

   private void stepInto(ClientPlayerEntity p, int[] nx, int L) {
      for (int y = L + 1; y >= L; y--) {
         BlockPos q = new BlockPos(nx[0], y, nx[1]);
         if (!this.bodyClear(q)) {
            if (this.isTarget(q) && this.aimTarget(p, q)) {
               return;
            }

            if (this.work != null && this.workFails.merge(this.work.asLong(), 1, Integer::sum) >= 3) {
               this.unreachable.add(this.work.asLong());
            }

            this.work = null;
            return;
         }
      }

      if (!this.floorOk(new BlockPos(nx[0], L - 1, nx[1]))) {
         this.work = null;
      } else if (this.hesitate()) {
         this.aimAhead(p, nx, dirOf(nx[0] - MathHelper.floor(p.getX()), nx[1] - MathHelper.floor(p.getZ())));
      } else {
         int key = nx[0] * 31 + nx[1];
         if (this.stepCell != key) {
            this.stepCell = key;
            this.stepU = (this.rnd.nextDouble() * 2.0 - 1.0) * 0.18;
            this.stepV = (this.rnd.nextDouble() * 2.0 - 1.0) * 0.18;
         }

         this.walkTo(p, nx[0] + 0.5 + this.stepU, nx[1] + 0.5 + this.stepV);
      }
   }

   private void walkCells(ClientPlayerEntity p, int[] to, int L) {
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      if (mx == to[0] && mz == to[1]) {
         this.walkTo(p, to[0] + 0.5, to[1] + 0.5);
      } else {
         this.bfs(L, mx, mz);
         List<int[]> way = this.wayTo(this.footIdx(to[0], to[1]));
         if (way != null && way.size() >= 2) {
            this.stepInto(p, way.get(1), L);
         } else {
            this.walkTo(p, to[0] + 0.5, to[1] + 0.5);
         }
      }
   }

   private void pickWork(ClientPlayerEntity p) {
      this.work = null;
      this.route = null;
      int L = this.targetFeet;
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      this.bfs(L, mx, mz);

      for (int i = 0; i < this.path.size(); i++) {
         int[] c = this.path.get(i);
         if (this.walkOrder[this.footIdx(c[0], c[1])] == i) {
            for (int y = L + 6; y >= L; y--) {
               BlockPos q = new BlockPos(c[0], y, c[1]);
               if (!this.unreachable.contains(q.asLong()) && this.isTarget(q) && (y <= L + this.bandRows() - 1 || this.headReach(c, y, L))) {
                  int best = -1;
                  double bestCost = Double.MAX_VALUE;

                  for (int[] o : AROUND) {
                     int sx = c[0] + o[0];
                     int sz = c[1] + o[1];
                     if (this.inFoot(sx, sz)) {
                        int si = this.footIdx(sx, sz);
                        if (this.bfsDist[si] >= 0) {
                           boolean diagonal = o[0] != 0 && o[1] != 0;
                           if (diagonal && (best >= 0 || this.shardHits())) {
                              break;
                           }

                           Direction d = diagonal ? null : Direction.fromVector(o[0], 0, o[1], null);
                           if (!this.shardHits() || this.shardCanHit(q, d.getOpposite(), L)) {
                              double cost = this.bfsDist[si] + (this.walkOrder[si] == i - 1 ? 0.0 : 0.5) + (diagonal ? 0.6 : 0.0);
                              if (this.shardHits()) {
                                 cost += (this.plan.alongX ? sz == c[1] : sx == c[0]) ? 0.0 : 0.7;
                              }

                              if (cost < bestCost) {
                                 bestCost = cost;
                                 best = si;
                              }
                           }
                        }
                     }
                  }

                  int ci = this.footIdx(c[0], c[1]);
                  if (!this.shardHits() && y >= L + 3 && this.bfsDist[ci] >= 0 && this.dryColumn(c, L, y)) {
                     bestCost = this.bfsDist[ci];
                     best = ci;
                  } else if (y >= L + 2 && this.bfsDist[ci] >= 0 && this.bfsDist[ci] < bestCost && (!this.shardHits() || this.shardCanHit(q, null, L))) {
                     bestCost = this.bfsDist[ci];
                     best = ci;
                  }

                  if (best >= 0) {
                     this.work = q;
                     this.stand = this.footCell(best);
                     this.route = this.wayTo(best);
                     this.pi = i;
                     return;
                  }

                  this.unreachable.add(q.asLong());
               }
            }
         }
      }
   }

   private int bandRows() {
      return this.shardHits() ? 3 : 2;
   }

   private boolean shardHits() {
      return this.plan != null && this.plan.shard && !this.cleanup;
   }

   private boolean headReach(int[] c, int y, int L) {
      return y - (L + 1.62) < 4.42 && this.bodyClear(new BlockPos(c[0], y - 1, c[1]));
   }

   private void bfs(int L, int sx, int sz) {
      int n = this.plan.sizeX() * this.plan.sizeZ();
      this.bfsDist = new int[n];
      this.bfsPrev = new int[n];
      Arrays.fill(this.bfsDist, -1);
      if (this.inFoot(sx, sz)) {
         int[] cost = new int[n];
         Arrays.fill(cost, Integer.MAX_VALUE);
         PriorityQueue<int[]> q = new PriorityQueue<>((a, b) -> Integer.compare(a[0], b[0]));
         int s = this.footIdx(sx, sz);
         cost[s] = 0;
         this.bfsPrev[s] = -1;
         q.add(new int[]{0, s});

         while (!q.isEmpty()) {
            int[] e = q.poll();
            int c = e[1];
            if (e[0] <= cost[c] && this.bfsDist[c] < 0) {
               this.bfsDist[c] = e[0];
               int[] cc = this.footCell(c);

               for (Direction d : Type.HORIZONTAL) {
                  int nx = cc[0] + d.getOffsetX();
                  int nz = cc[1] + d.getOffsetZ();
                  if (this.inFoot(nx, nz)) {
                     int ni = this.footIdx(nx, nz);
                     if (this.bfsDist[ni] < 0) {
                        int step = this.stepCost(nx, nz, L);
                        if (step > 1 && this.shardHits() && !this.shardCanClear(nx, nz, d, L)) {
                           step = -1;
                        }

                        if (step >= 0) {
                           int nc = e[0] + step;
                           if (nc < cost[ni]) {
                              cost[ni] = nc;
                              this.bfsPrev[ni] = c;
                              q.add(new int[]{nc, ni});
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private int stepCost(int x, int z, int L) {
      if (!this.floorOk(new BlockPos(x, L - 1, z))) {
         return -1;
      } else {
         int c = 1;

         for (int y = L; y <= L + 1; y++) {
            BlockPos q = new BlockPos(x, y, z);
            if (!this.bodyClear(q)) {
               if (!this.bodyClearOrOurs(q)) {
                  return -1;
               }

               c += 3;
            }
         }

         return c;
      }
   }

   private boolean shardCanHit(BlockPos q, Direction d, int L) {
      if (d != null) {
         BlockPos mid = new BlockPos(q.getX(), L + 1, q.getZ());
         if (Math.abs(q.getY() - mid.getY()) <= 1 && this.mineable(mid) && !this.shardSkip.contains(mid) && this.allHitSafe(mid, d)) {
            return true;
         }
      }

      if (q.getY() <= L) {
         for (BlockPos h : this.verticalHits(q)) {
            if (!this.shardSkip.contains(h) && this.allHitSafe(h, Direction.DOWN)) {
               return true;
            }
         }
      }

      if (q.getY() >= L + 2) {
         for (BlockPos hx : this.verticalHits(q)) {
            if (!this.shardSkip.contains(hx) && this.allHitSafe(hx, Direction.UP)) {
               return true;
            }
         }
      }

      return false;
   }

   private List<BlockPos> verticalHits(BlockPos q) {
      List<BlockPos> out = new ArrayList<>(9);
      out.add(q);

      for (int r = 1; r <= 2; r++) {
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               if (Math.abs(dx) + Math.abs(dz) == r) {
                  BlockPos h = q.add(dx, 0, dz);
                  if (this.plan.contains(h.getX(), h.getY(), h.getZ()) && this.mineable(h)) {
                     out.add(h);
                  }
               }
            }
         }
      }

      return out;
   }

   private boolean allHitSafe(BlockPos h, Direction look) {
      for (BlockPos f : this.footprint(h, look)) {
         if (!this.hitSafe(f, false)) {
            return false;
         }
      }

      return true;
   }

   private boolean shardCanClear(int x, int z, Direction d, int L) {
      for (int y = L; y <= L + 1; y++) {
         BlockPos q = new BlockPos(x, y, z);
         if (!this.bodyClear(q) && !this.shardCanHit(q, d, L)) {
            return false;
         }
      }

      return true;
   }

   private List<int[]> wayTo(int target) {
      if (this.bfsDist != null && this.bfsDist[target] >= 0) {
         List<int[]> way = new ArrayList<>();

         for (int i = target; i != -1; i = this.bfsPrev[i]) {
            way.add(0, this.footCell(i));
         }

         return way;
      } else {
         return null;
      }
   }

   private boolean toClimbSpot(ClientPlayerEntity p, int fy) {
      if (this.climbSpot != null && this.pillarAt == null && this.climbStep == null) {
         int mx = MathHelper.floor(p.getX());
         int mz = MathHelper.floor(p.getZ());
         if ((mx != this.climbSpot[0] || mz != this.climbSpot[1]) && ++this.climbSpotTicks <= 300) {
            this.walkCells(p, this.climbSpot, fy);
            return true;
         } else {
            if (DEBUG) {
               System.out
                  .println("[dig dbg] climb spot " + this.climbSpot[0] + "," + this.climbSpot[1] + (this.climbSpotTicks > 300 ? " not reached" : " reached"));
            }

            this.climbSpot = null;
            return false;
         }
      } else {
         return false;
      }
   }

   private void climb(ClientPlayerEntity p, int fy) {
      if (this.climbTicks++ == 0) {
         climbs++;
      }

      if (this.climbTicks > 500) {
         this.resetRecovery();
         this.bandDone(p);
      } else {
         int mx = MathHelper.floor(p.getX());
         int mz = MathHelper.floor(p.getZ());
         if ((this.pillarAt != null || this.climbStep != null) && p.isOnGround() && !this.bodyClear(new BlockPos(mx, fy + 2, mz))) {
            this.pillarAt = null;
            this.climbStep = null;
         }

         if (this.pillarAt != null && ++this.pillarTicks > 40) {
            this.pillarAt = null;
            this.pillarTicks = 0;
         } else if (this.pillarAt != null) {
            if (p.isOnGround() && fy > this.pillarAt.getY()) {
               this.pillarAt = null;
               this.pillarTicks = 0;
            } else if (p.isOnGround() && (this.solidAt(this.pillarAt) || mx != this.pillarAt.getX() || mz != this.pillarAt.getZ())) {
               this.pillarAt = null;
            } else {
               this.pillar(p, this.pillarAt);
            }
         } else if (this.climbStep == null) {
            if (!p.isOnGround()) {
               this.keepLook();
            } else if (fy < this.targetFeet) {
               BlockPos headUp = new BlockPos(mx, fy + 2, mz);
               BlockPos knock = BlockPos.ofFloored(p.getX(), p.getY() + 1.9, p.getZ());
               if (this.bodyClear(headUp) && !this.bodyClear(knock)) {
                  headUp = knock;
               }

               if (!this.bodyClear(headUp)) {
                  if (!this.isTarget(headUp) || !this.aimTarget(p, headUp)) {
                     if (!this.mc.world.getFluidState(headUp).isEmpty()) {
                        this.keepLook();
                     } else {
                        this.resetRecovery();
                        this.bandDone(p);
                     }
                  }
               } else {
                  int[] best = null;
                  int bestDig = 99;

                  for (Direction d : Type.HORIZONTAL) {
                     int nx = mx + d.getOffsetX();
                     int nz = mz + d.getOffsetZ();
                     if (this.floorOk(new BlockPos(nx, fy, nz))) {
                        BlockPos b1 = new BlockPos(nx, fy + 1, nz);
                        BlockPos b2 = new BlockPos(nx, fy + 2, nz);
                        if (this.bodyClearOrOurs(b1) && this.bodyClearOrOurs(b2)) {
                           int dig = (this.bodyClear(b1) ? 0 : 1) + (this.bodyClear(b2) ? 0 : 1) + (this.inFoot(nx, nz) ? 0 : 3);
                           if (dig < bestDig) {
                              bestDig = dig;
                              best = new int[]{nx, nz};
                           }
                        }
                     }
                  }

                  if (best != null) {
                     for (int y = fy + 2; y >= fy + 1; y--) {
                        BlockPos q = new BlockPos(best[0], y, best[1]);
                        if (!this.bodyClear(q)) {
                           this.aimTarget(p, q);
                           return;
                        }
                     }

                     this.climbStep = best;
                     this.climbFrom = fy;
                     this.climbStepStart = this.tickN;
                     if (DEBUG) {
                        System.out.println("[dig dbg] climb: step up to " + best[0] + "," + best[1] + " from feet " + fy);
                     }
                  } else {
                     if (DEBUG) {
                        System.out.println("[dig dbg] climb: pillar at feet " + fy);
                     }

                     this.pillarAt = new BlockPos(mx, fy, mz);
                     this.pillarTicks = 0;
                     this.pillar(p, this.pillarAt);
                  }
               }
            }
         } else {
            double cx = this.climbStep[0] + 0.5;
            double cz = this.climbStep[1] + 0.5;
            boolean onIt = mx == this.climbStep[0] && mz == this.climbStep[1] && fy > this.climbFrom;
            if (!p.isOnGround() || !onIt && this.tickN - this.climbStepStart <= 50L) {
               this.walkTo(p, cx, cz);
               if ((p.isOnGround() || p.isTouchingWater())
                  && Math.hypot(cx - p.getX(), cz - p.getZ()) < 1.3
                  && (this.wFwd || this.wLeft || this.wRight)) {
                  this.wJump = true;
               }
            } else {
               this.climbStep = null;
            }
         }
      }
   }

   private void bandDone(ClientPlayerEntity p) {
      this.leftovers = this.leftovers + this.unreachable.size();
      if (this.band + 1 >= this.bands.size()) {
         if (!this.startCleanup()) {
            this.finish();
         }
      } else {
         this.band++;
         this.targetFeet = this.bands.get(this.band);
         this.reversed = !this.reversed;
         this.path = this.plan.path(this.reversed);
         this.buildWalkOrder();
         this.pi = 0;
         this.unreachable.clear();
         this.workFails.clear();
         this.work = null;
         this.route = null;
         this.descentForward = -1.0;
         this.descentHeading = Vec3d.ZERO;
         this.descentCell = null;
         this.state = DigEngine.State.DESCEND;
      }
   }

   private boolean startCleanup() {
      if (this.cleanupRounds >= 3) {
         return false;
      } else {
         int top = Integer.MIN_VALUE;
         int left = 0;

         for (int x = this.plan.x0; x <= this.plan.x1; x++) {
            for (int y = this.plan.y0; y <= this.plan.y1; y++) {
               for (int z = this.plan.z0; z <= this.plan.z1; z++) {
                  BlockPos q = new BlockPos(x, y, z);
                  if (this.mineable(q) && !this.kept.contains(q)) {
                     left++;
                     top = Math.max(top, y);
                  }
               }
            }
         }

         if (left == 0) {
            return false;
         } else if (this.plan.shard && !this.hasOtherPickaxe(this.mc.player)) {
            return false;
         } else {
            this.climbSpot = null;
            this.climbSpotTicks = 0;
            double near = Double.MAX_VALUE;

            for (int x = this.plan.x0; x <= this.plan.x1; x++) {
               for (int zx = this.plan.z0; zx <= this.plan.z1; zx++) {
                  BlockPos q = new BlockPos(x, top, zx);
                  if (this.mineable(q) && !this.kept.contains(q)) {
                     for (Direction d : Type.HORIZONTAL) {
                        int sx = x + d.getOffsetX();
                        int sz = zx + d.getOffsetZ();
                        if (this.inFoot(sx, sz)) {
                           double dist = Math.hypot(sx + 0.5 - this.mc.player.getX(), sz + 0.5 - this.mc.player.getZ());
                           if (dist < near) {
                              near = dist;
                              this.climbSpot = new int[]{sx, sz};
                           }
                        }
                     }
                  }
               }
            }

            this.cleanupRounds++;
            this.cleanup = true;
            List<Integer> nb = new ArrayList<>();
            int f = Math.max(this.plan.y0, top - 1);

            while (true) {
               nb.add(f);
               if (f == this.plan.y0) {
                  this.bands = nb;
                  this.band = 0;
                  this.targetFeet = nb.get(0);
                  this.unreachable.clear();
                  this.workFails.clear();
                  this.resetRecovery();
                  this.work = null;
                  this.route = null;
                  this.descentForward = -1.0;
                  this.state = DigEngine.State.DESCEND;
                  this.say("§bArea Dig §7going over what is left (" + left + " block" + (left == 1 ? "" : "s") + ")");
                  if (DEBUG) {
                     System.out.println("[dig dbg] clean-up " + left + " left, bands " + this.bands);
                  }

                  return true;
               }

               f = Math.max(this.plan.y0, f - 2);
            }
         }
      }
   }

   private int otherPickaxe(ClientPlayerEntity p) {
      for (int i = 0; i < 9; i++) {
         ItemStack s = p.getInventory().getStack(i);
         if (s.isIn(ItemTags.PICKAXES) && !this.isShard(s)) {
            return i;
         }
      }

      for (int ix = 9; ix < 36; ix++) {
         ItemStack s = p.getInventory().getStack(ix);
         if (s.isIn(ItemTags.PICKAXES) && !this.isShard(s)) {
            return this.toHotbar(p, ix);
         }
      }

      return -1;
   }

   private boolean hasOtherPickaxe(ClientPlayerEntity p) {
      for (int i = 0; i < 36; i++) {
         ItemStack s = p.getInventory().getStack(i);
         if (s.isIn(ItemTags.PICKAXES) && !this.isShard(s)) {
            return true;
         }
      }

      return false;
   }

   private boolean isShard(ItemStack s) {
      if (!this.shardStack.isEmpty() && s.isOf(this.shardStack.getItem())) {
         ItemStack a = s.copy();
         ItemStack b = this.shardStack.copy();
         a.setDamage(0);
         b.setDamage(0);
         return ItemStack.areItemsAndComponentsEqual(a, b);
      } else {
         return false;
      }
   }

   private void finish() {
      if (DEBUG) {
         System.out.println("[dig dbg] finish from " + Thread.currentThread().getStackTrace()[2]);
      }

      this.state = DigEngine.State.DONE;
      int left = 0;

      for (int x = this.plan.x0; x <= this.plan.x1; x++) {
         for (int y = this.plan.y0; y <= this.plan.y1; y++) {
            for (int z = this.plan.z0; z <= this.plan.z1; z++) {
               if (this.mineable(new BlockPos(x, y, z))) {
                  left++;
               }
            }
         }
      }

      int wall = 0;

      for (BlockPos q : this.kept) {
         if (this.mineable(q)) {
            wall++;
         }
      }

      String msg = "§aArea Dig §7done";
      if (left > 0) {
         msg = msg
            + " §7("
            + left
            + " block"
            + (left == 1 ? "" : "s")
            + " left"
            + (
               this.plan.shard && !this.hasOtherPickaxe(this.mc.player)
                  ? ": the drill's 3 x 3 cannot take those without breaking outside the area, keep a normal pickaxe in the inventory and it does them too"
                  : ""
            )
            + ")";
      }

      this.say(msg);
      if (DEBUG) {
         System.out.println("[dig dbg] DONE left=" + left + " kept=" + wall);
      }

      this.finishedAt = System.currentTimeMillis();
      InputControl.lockCamera(false);
      this.aimValid = false;
      this.wFwd = this.wBack = this.wLeft = this.wRight = this.wSneak = this.wJump = this.wAttack = false;
      this.applyKeys();
      this.mc.interactionManager.cancelBlockBreaking();
      this.state = DigEngine.State.IDLE;
   }

   private void aimAtFloor(BlockPos floor) {
      if (this.descentHeading.lengthSquared() < 0.5) {
         int[] a = this.path.get(0);
         if (this.path.size() > 1) {
            int[] b = this.path.get(1);
            this.descentHeading = new Vec3d(Integer.signum(b[0] - a[0]), 0.0, Integer.signum(b[1] - a[1]));
         } else {
            this.descentHeading = new Vec3d(
               -Math.sin(Math.toRadians(this.mc.player.getYaw())), 0.0, Math.cos(Math.toRadians(this.mc.player.getYaw()))
            );
         }
      }

      Vec3d top = Vec3d.ofCenter(floor).add(0.0, 0.5, 0.0);
      Vec3d flat = this.descentHeading;
      double ahead = Math.min(0.4, Math.max(this.plan != null && this.shardHits() ? 0.45 : 0.32, this.descentForward));
      this.setAim(
         top.add(flat.multiply(ahead)), new Vec3d(-flat.z, 0.0, flat.x), flat, 0.35, 0.38, Math.max(0.04, 0.44 - ahead)
      );
   }

   private boolean hesitate() {
      double now = HumanModel.now();
      if (now < this.hesitateUntil) {
         return true;
      } else if (this.rnd.nextDouble() < 0.012 * (0.3 + this.hum())) {
         this.hesitateUntil = now + HumanModel.logNormal(this.rnd, 0.35, 0.5);
         return true;
      } else {
         return false;
      }
   }

   private void aimAhead(ClientPlayerEntity p, int[] b, Direction d) {
      Vec3d pt = new Vec3d(b[0] + 0.5 + d.getOffsetX() * 1.5, p.getEyeY() - 0.2, b[1] + 0.5 + d.getOffsetZ() * 1.5);
      this.setAim(pt, new Vec3d(-d.getOffsetZ(), 0.0, d.getOffsetX()), new Vec3d(0.0, 1.0, 0.0), 0.7);
   }

   private int liquids(ClientPlayerEntity p) {
      Vec3d eye = p.getEyePos();
      int ex = MathHelper.floor(eye.x);
      int ey = MathHelper.floor(eye.y);
      int ez = MathHelper.floor(eye.z);
      int px = MathHelper.floor(p.getX());
      int pz = MathHelper.floor(p.getZ());
      int fy = this.feetY(p);
      DigEngine.Place best = null;
      double bestScore = Double.MAX_VALUE;
      int water = 0;
      boolean running = false;

      for (int x = ex - 5; x <= ex + 5; x++) {
         for (int z = ez - 5; z <= ez + 5; z++) {
            for (int y = ey - 5; y <= ey + 3; y++) {
               if (this.plan.contains(x, y, z)
                  || x >= this.plan.x0 - 1
                     && x <= this.plan.x1 + 1
                     && y >= this.plan.y0 - 1
                     && y <= this.plan.y1 + 1
                     && z >= this.plan.z0 - 1
                     && z <= this.plan.z1 + 1) {
                  BlockPos q = new BlockPos(x, y, z);
                  FluidState f = this.mc.world.getFluidState(q);
                  if (f.isEmpty()) {
                     this.fluidSince.remove(q);
                  } else {
                     BlockState s = this.mc.world.getBlockState(q);
                     if (s.isReplaceable()) {
                        boolean lava = f.isIn(FluidTags.LAVA);
                        if (!lava) {
                           water++;
                        }

                        long since = this.fluidSince.computeIfAbsent(q.toImmutable(), k -> this.tickN);
                        Long skip = this.fluidSkip.get(q);
                        if (skip == null || this.tickN >= skip) {
                           boolean atFeet = Math.abs(x - px) <= 1 && Math.abs(z - pz) <= 1 && y >= fy - 1 && y <= fy + 1;
                           boolean breach = !f.isStill() && this.holdsLiquid(q);
                           boolean urgent = f.isStill()
                              || breach
                              || lava && (atFeet || Math.abs(x - px) <= 2 && Math.abs(z - pz) <= 2 || this.tickN - since > 70L);
                           if (!urgent) {
                              if (lava) {
                                 running = true;
                              }
                           } else if (p.getBoundingBox().intersects(new Box(q))) {
                              running = true;
                           } else {
                              DigEngine.Place pl = this.placeFace(p, q);
                              if (pl == null) {
                                 running |= atFeet;
                              } else {
                                 double score = eye.distanceTo(Vec3d.ofCenter(q)) + (!f.isStill() && !breach ? 3 : 0) - (lava ? 1.5 : 0.0);
                                 if (score < bestScore) {
                                    bestScore = score;
                                    best = pl;
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      if (best == null) {
         if (this.fluidJob != null) {
            this.fluidJob = null;
         }

         return running ? 1 : 0;
      } else {
         if (this.fluidJob == null || !this.fluidJob.equals(best.into())) {
            this.fluidJob = best.into();
            this.fluidJobStart = this.tickN;
         }

         if (this.tickN - this.fluidJobStart > 80L) {
            this.fluidSkip.put(this.fluidJob, this.tickN + 200L);
            this.fluidJob = null;
            return 1;
         } else {
            boolean isWater = this.mc.world.getFluidState(best.into()).isIn(FluidTags.WATER);
            int slot = -1;
            boolean sponge = false;
            if (isWater && water >= 3 && this.cfg.useSponges()) {
               slot = this.itemSlot(p, Items.SPONGE);
               sponge = slot >= 0 || slot == -2;
            }

            if (!sponge) {
               slot = this.fillerSlot(p);
            }

            this.placing = true;
            if (slot == -2) {
               return 2;
            } else if (slot < 0) {
               if (this.tickN % 100L == 0L) {
                  this.say("§cArea Dig §7no blocks to plug the " + (isWater ? "water" : "lava") + " with: keep cobblestone or dirt in the inventory");
               }

               this.placing = false;
               return 0;
            } else {
               if (p.getInventory().getSelectedSlot() != slot) {
                  p.getInventory().setSelectedSlot(slot);
               }

               this.setAim(best.hit(), best.u(), best.v(), 0.25, 0.14, 0.14);
               if (this.placeOn(p, best.against(), best.side(), false)) {
                  if (sponge) {
                     spongesUsed++;
                  }

                  int n = this.fills.merge(best.into(), 1, Integer::sum);
                  if (n >= 3) {
                     this.kept.add(best.into());
                  }

                  if (DEBUG) {
                     System.out.println("[dig dbg] plugged " + best.into().toShortString() + (sponge ? " with a sponge" : "") + " x" + n);
                  }

                  this.fluidJob = null;
               }

               return 2;
            }
         }
      }
   }

   private DigEngine.Place placeFace(ClientPlayerEntity p, BlockPos q) {
      Vec3d eye = p.getEyePos();
      DigEngine.Place best = null;
      double bestD = Double.MAX_VALUE;

      for (Direction dir : Direction.values()) {
         BlockPos n = q.offset(dir);
         BlockState s = this.mc.world.getBlockState(n);
         Direction side = dir.getOpposite();
         if (!s.isReplaceable() && !s.hasBlockEntity() && !clickable(s.getBlock()) && s.isSideSolidFullSquare(this.mc.world, n, side)) {
            Vec3d nrm = new Vec3d(side.getOffsetX(), side.getOffsetY(), side.getOffsetZ());
            Vec3d c = Vec3d.ofCenter(n).add(nrm.multiply(0.5));
            if (!(eye.subtract(c).dotProduct(nrm) < 0.1)) {
               double d = eye.distanceTo(c);
               if (!(d > 4.3)) {
                  BlockHitResult r = this.mc
                     .world
                     .raycast(new RaycastContext(eye, c.subtract(nrm.multiply(0.03)), ShapeType.OUTLINE, FluidHandling.NONE, p));
                  if (r.getType() == HitResult.Type.BLOCK && r.getBlockPos().equals(n) && r.getSide() == side && d < bestD) {
                     Vec3d[] ax = faceAxes(side);
                     best = new DigEngine.Place(q.toImmutable(), n.toImmutable(), side, c, ax[0], ax[1]);
                     bestD = d;
                  }
               }
            }
         }
      }

      return best;
   }

   private static boolean clickable(Block b) {
      return b instanceof CraftingTableBlock || b instanceof NoteBlock || b instanceof LoomBlock || b instanceof CartographyTableBlock || b instanceof RespawnAnchorBlock;
   }

   private static Vec3d[] faceAxes(Direction side) {
      return switch (side.getAxis()) {
         case Y -> new Vec3d[]{new Vec3d(1.0, 0.0, 0.0), new Vec3d(0.0, 0.0, 1.0)};
         case X -> new Vec3d[]{new Vec3d(0.0, 0.0, 1.0), new Vec3d(0.0, 1.0, 0.0)};
         default -> new Vec3d[]{new Vec3d(1.0, 0.0, 0.0), new Vec3d(0.0, 1.0, 0.0)};
      };
   }

   private boolean unstuckHead(ClientPlayerEntity p) {
      if (!p.isInsideWall()) {
         return false;
      } else {
         BlockPos eyeBlock = BlockPos.ofFloored(p.getEyePos());
         BlockState s = this.mc.world.getBlockState(eyeBlock);
         if (!this.plan.contains(eyeBlock.getX(), eyeBlock.getY(), eyeBlock.getZ())) {
            return false;
         } else if (!s.getCollisionShape(this.mc.world, eyeBlock).isEmpty() && !(s.getHardness(this.mc.world, eyeBlock) < 0.0F)) {
            this.allowed.add(eyeBlock);
            Vec3d f = p.getRotationVector();
            this.setAim(p.getEyePos().add(f.multiply(0.4)), new Vec3d(1.0, 0.0, 0.0), new Vec3d(0.0, 1.0, 0.0), 0.2, 0.1, 0.1);
            return true;
         } else {
            return false;
         }
      }
   }

   private int fillerSlot(ClientPlayerEntity p) {
      for (int i = 0; i < 9; i++) {
         if (FILLER.contains(p.getInventory().getStack(i).getItem())) {
            return i;
         }
      }

      for (int ix = 9; ix < 36; ix++) {
         if (FILLER.contains(p.getInventory().getStack(ix).getItem())) {
            return this.toHotbar(p, ix);
         }
      }

      return -1;
   }

   private int itemSlot(ClientPlayerEntity p, Item item) {
      for (int i = 0; i < 9; i++) {
         if (p.getInventory().getStack(i).isOf(item)) {
            return i;
         }
      }

      for (int ix = 9; ix < 36; ix++) {
         if (p.getInventory().getStack(ix).isOf(item)) {
            return this.toHotbar(p, ix);
         }
      }

      return -1;
   }

   private int toHotbar(ClientPlayerEntity p, int i) {
      int hb = -1;

      for (int k = 8; k >= 0 && hb < 0; k--) {
         if (p.getInventory().getStack(k).isEmpty()) {
            hb = k;
         }
      }

      for (int kx = 8; kx >= 0 && hb < 0; kx--) {
         ItemStack s = p.getInventory().getStack(kx);
         if (!s.isIn(ItemTags.PICKAXES) && !s.isDamageable() && !s.isOf(Items.SPONGE)) {
            hb = kx;
         }
      }

      for (int kxx = 8; kxx >= 0 && hb < 0; kxx--) {
         if (!p.getInventory().getStack(kxx).isIn(ItemTags.PICKAXES)) {
            hb = kxx;
         }
      }

      if (hb < 0) {
         return -1;
      } else {
         this.mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i, hb, SlotActionType.SWAP, p);
         return -2;
      }
   }

   private void walkTo(ClientPlayerEntity p, double x, double z) {
      double dx = x - p.getX();
      double dz = z - p.getZ();
      double dist = Math.hypot(dx, dz);
      if (!(dist < 0.06)) {
         float yaw = p.getYaw();
         double fx = -Math.sin(Math.toRadians(yaw));
         double fz = Math.cos(Math.toRadians(yaw));
         double rx = -fz;
         double along = dx * fx + dz * fz;
         double side = dx * rx + dz * fx;
         double want = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
         double off = Math.abs(MathHelper.wrapDegrees((float)(want - yaw)));
         if (off < 45.0) {
            if (along > 0.12) {
               this.wFwd = true;
            } else if (along < -0.12) {
               this.wBack = true;
            }

            if (side > 0.18) {
               this.wRight = true;
            } else if (side < -0.18) {
               this.wLeft = true;
            }
         }

         Vec3d ahead = new Vec3d(x + dx / dist * 1.1, p.getY() + 1.05, z + dz / dist * 1.1);
         this.setAim(ahead, new Vec3d(-dz / dist, 0.0, dx / dist), new Vec3d(0.0, 1.0, 0.0), 0.7);
      }
   }

   private void strafeTo(ClientPlayerEntity p, double x, double z) {
      double dx = x - p.getX();
      double dz = z - p.getZ();
      if (!(Math.hypot(dx, dz) < 0.08)) {
         float yaw = p.getYaw();
         double fx = -Math.sin(Math.toRadians(yaw));
         double fz = Math.cos(Math.toRadians(yaw));
         double along = dx * fx + dz * fz;
         double side = dx * -fz + dz * fx;
         if (along > 0.1) {
            this.wFwd = true;
         } else if (along < -0.1) {
            this.wBack = true;
         }

         if (side > 0.1) {
            this.wRight = true;
         } else if (side < -0.1) {
            this.wLeft = true;
         }
      }
   }

   private boolean aimMine(ClientPlayerEntity p, BlockPos q) {
      Vec3d eye = p.getEyePos();
      BlockState s = this.mc.world.getBlockState(q);
      VoxelShape sh = s.getOutlineShape(this.mc.world, q);
      if (sh.isEmpty()) {
         return false;
      } else {
         Box bb = sh.getBoundingBox().offset(q);
         Vec3d mid = bb.getCenter();
         Direction bestD = null;
         Vec3d bestC = null;
         double bestScore = -Double.MAX_VALUE;

         for (Direction dir : Direction.values()) {
            Vec3d n = new Vec3d(dir.getOffsetX(), dir.getOffsetY(), dir.getOffsetZ());
            Vec3d c = new Vec3d(
               dir.getOffsetX() > 0 ? bb.maxX : (dir.getOffsetX() < 0 ? bb.minX : mid.x),
               dir.getOffsetY() > 0 ? bb.maxY : (dir.getOffsetY() < 0 ? bb.minY : mid.y),
               dir.getOffsetZ() > 0 ? bb.maxZ : (dir.getOffsetZ() < 0 ? bb.minZ : mid.z)
            );
            Vec3d toEye = eye.subtract(c);
            double facing = toEye.dotProduct(n);
            if (!(facing < 0.05)) {
               double dist = toEye.length();
               if (!(dist > 4.4)) {
                  BlockHitResult r = this.mc
                     .world
                     .raycast(new RaycastContext(eye, c.subtract(n.multiply(0.02)), ShapeType.OUTLINE, FluidHandling.NONE, p));
                  if (r.getType() == HitResult.Type.BLOCK && r.getBlockPos().equals(q)) {
                     double score = facing / dist - (dir == Direction.DOWN ? 0.25 : 0.0);
                     if (score > bestScore) {
                        bestScore = score;
                        bestD = dir;
                        bestC = c;
                     }
                  }
               }
            }
         }

         if (bestD == null) {
            return false;
         } else {
            Vec3d[] ax = faceAxes(bestD);
            double ru = Math.abs(ax[0].x) * bb.getLengthX()
               + Math.abs(ax[0].y) * bb.getLengthY()
               + Math.abs(ax[0].z) * bb.getLengthZ();
            double rv = Math.abs(ax[1].x) * bb.getLengthX()
               + Math.abs(ax[1].y) * bb.getLengthY()
               + Math.abs(ax[1].z) * bb.getLengthZ();
            this.setAim(bestC, ax[0], ax[1], 0.8, Math.min(0.38, ru * 0.4), Math.min(0.38, rv * 0.4));
            return true;
         }
      }
   }

   private boolean aimTarget(ClientPlayerEntity p, BlockPos q) {
      if (!this.shardHits()) {
         if (!this.aimMine(p, q)) {
            return false;
         } else {
            this.allowed.add(q);
            return true;
         }
      } else {
         return this.aimShard(p, q);
      }
   }

   private boolean aimShard(ClientPlayerEntity p, BlockPos q) {
      int L = this.targetFeet;
      int mx = MathHelper.floor(p.getX());
      int mz = MathHelper.floor(p.getZ());
      int dx = q.getX() - mx;
      int dz = q.getZ() - mz;
      Direction d = dx == 0 && dz == 0
         ? null
         : (
            Math.abs(dx) >= Math.abs(dz)
               ? (dx > 0 ? Direction.EAST : Direction.WEST)
               : (dz > 0 ? Direction.SOUTH : Direction.NORTH)
         );
      List<BlockPos> hs = new ArrayList<>();
      List<Direction> fs = new ArrayList<>();
      if (d != null && Math.abs(dx) + Math.abs(dz) == 1) {
         BlockPos mid = new BlockPos(q.getX(), L + 1, q.getZ());
         if (Math.abs(q.getY() - mid.getY()) <= 1 && this.isTarget(mid) && !this.shardSkip.contains(mid)) {
            hs.add(mid);
            fs.add(d.getOpposite());
         }
      }

      if (q.getY() <= L || q.getY() >= L + 2) {
         Direction face = q.getY() <= L ? Direction.UP : Direction.DOWN;

         for (BlockPos h : this.verticalHits(q)) {
            if (!this.shardSkip.contains(h)
               && this.allHitSafe(h, face.getOpposite())
               && (face != Direction.UP || Math.abs(h.getX() - mx) + Math.abs(h.getZ() - mz) == 1)) {
               hs.add(h);
               fs.add(face);
               break;
            }
         }
      }

      Vec3d eye = p.getEyePos();

      for (int i = 0; i < hs.size(); i++) {
         BlockPos hx = hs.get(i);
         Direction face = fs.get(i);
         Direction look = face.getOpposite();
         boolean safe = true;

         for (BlockPos f : this.footprint(hx, look)) {
            if (!this.hitSafe(f, false)) {
               safe = false;
               break;
            }
         }

         if (safe) {
            Vec3d n = new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
            Vec3d fc = Vec3d.ofCenter(hx).add(n.multiply(0.5));
            int hdx = hx.getX() - mx;
            int hdz = hx.getZ() - mz;
            Direction hd = hdx == 0 && hdz == 0
               ? null
               : (
                  Math.abs(hdx) >= Math.abs(hdz)
                     ? (hdx > 0 ? Direction.EAST : Direction.WEST)
                     : (hdz > 0 ? Direction.SOUTH : Direction.NORTH)
               );
            if (face.getAxis().isVertical() && hd != null) {
               fc = fc.add(-hd.getOffsetX() * 0.33, 0.0, -hd.getOffsetZ() * 0.33);
            }

            BlockHitResult r = this.mc
               .world
               .raycast(new RaycastContext(eye, fc.subtract(n.multiply(0.02)), ShapeType.OUTLINE, FluidHandling.NONE, p));
            if (r.getType() == HitResult.Type.BLOCK && r.getBlockPos().equals(hx)) {
               if (!hx.equals(this.shardAimAt)) {
                  this.shardAimAt = hx;
                  this.shardAimTicks = 0;
               }

               if (++this.shardAimTicks <= 40) {
                  Vec3d to = fc.subtract(eye);
                  double along = Math.abs(
                     face.getAxis() == Axis.X
                        ? to.x
                        : (face.getAxis() == Axis.Y ? to.y : to.z)
                  );
                  double across = face.getAxis() == Axis.X
                     ? Math.max(Math.abs(to.y), Math.abs(to.z))
                     : (
                        face.getAxis() == Axis.Y
                           ? Math.max(Math.abs(to.x), Math.abs(to.z))
                           : Math.max(Math.abs(to.x), Math.abs(to.y))
                     );
                  if (along < across * 1.3) {
                     if (face.getAxis().isHorizontal()) {
                        this.strafeTo(
                           p,
                           face.getAxis() == Axis.X ? p.getX() : mx + 0.5,
                           face.getAxis() == Axis.Z ? p.getZ() : mz + 0.5
                        );
                     } else if (hd != null) {
                        this.strafeTo(p, mx + 0.5 + hd.getOffsetX() * 0.27, mz + 0.5 + hd.getOffsetZ() * 0.27);
                     }
                  }

                  Vec3d[] ax = faceAxes(face);
                  this.setAim(fc, ax[0], ax[1], 0.2, 0.08, 0.08);
                  this.allowed.add(hx);
                  this.requiredFace = face;
                  return true;
               }

               this.shardSkip.add(hx);
               this.shardAimAt = null;
            }
         }
      }

      return false;
   }

   private List<BlockPos> footprint(BlockPos h, Direction look) {
      List<BlockPos> out = new ArrayList<>(18);

      for (int a = -1; a <= 1; a++) {
         for (int b = -1; b <= 1; b++) {
            if (look.getAxis() == Axis.Y) {
               for (int k = 0; k < shardDown; k++) {
                  out.add(h.add(a, k * look.getOffsetY(), b));
               }
            } else if (look.getAxis() == Axis.X) {
               out.add(h.add(0, a, b));
            } else {
               out.add(h.add(a, b, 0));
            }
         }
      }

      return out;
   }

   private boolean hitSafe(BlockPos q, boolean digDown) {
      BlockState s = this.mc.world.getBlockState(q);
      if (!s.isAir() && !(s.getHardness(this.mc.world, q) < 0.0F)) {
         if (!this.plan.contains(q.getX(), q.getY(), q.getZ())) {
            return this.shardSafe(q);
         } else if (!s.getFluidState().isEmpty() && s.getCollisionShape(this.mc.world, q).isEmpty()) {
            return true;
         } else if (this.kept.contains(q)) {
            return false;
         } else if (this.fills.containsKey(q) && this.touchesLiquid(q)) {
            return false;
         } else {
            if (!digDown && this.mc.player != null) {
               Box feet = this.mc.player.getBoundingBox();
               if (q.getY() == this.feetY(this.mc.player) - 1 && feet.intersects(new Box(q).expand(0.0, 0.5, 0.0))) {
                  return false;
               }
            }

            return true;
         }
      } else {
         return true;
      }
   }

   private void setAim(Vec3d base, Vec3d u, Vec3d v, double scale) {
      this.setAim(base, u, v, scale, 0.4, 0.4);
   }

   private void setAim(Vec3d base, Vec3d u, Vec3d v, double scale, double roomU, double roomV) {
      this.aimRoomU = roomU;
      this.aimRoomV = roomV;
      if (this.aimBase.squaredDistanceTo(base) > 0.25) {
         this.spotU = (this.rnd.nextDouble() * 2.0 - 1.0) * 0.75;
         this.spotV = (this.rnd.nextDouble() * 2.0 - 1.0) * 0.75;
      }

      this.aimBase = base;
      this.axU = u;
      this.axV = v;
      this.driftScale = scale;
      this.aimValid = true;
   }

   private void stallGuard() {
      if (this.tickN - this.lastGuardCall > 1L) {
         this.lastDigTick = this.lastDigTick + (this.tickN - this.lastGuardCall - 1L);
      }

      this.lastGuardCall = this.tickN;
      if (this.tickN % 100L == 0L) {
         int left = 0;

         for (int x = this.plan.x0; x <= this.plan.x1; x++) {
            for (int y = this.plan.y0; y <= this.plan.y1; y++) {
               for (int z = this.plan.z0; z <= this.plan.z1; z++) {
                  if (this.mineable(new BlockPos(x, y, z))) {
                     left++;
                  }
               }
            }
         }

         if (left != this.lastLeft) {
            this.lastLeft = left;
            this.lastDigTick = this.tickN;
            this.skips = 0;
         } else if (this.tickN - this.lastDigTick >= 900L) {
            this.lastDigTick = this.tickN;
            if (DEBUG) {
               System.out.println("[dig dbg] nothing dug for a while in " + this.state + ": going on");
            }

            if (++this.skips >= 2) {
               this.finish();
            } else {
               this.resetRecovery();
               this.bandDone(this.mc.player);
            }
         }
      }
   }

   private void progressGuard(ClientPlayerEntity p) {
      boolean tryingToMove = this.wFwd || this.wBack || this.wLeft || this.wRight;
      Vec3d pos = p.getEntityPos();
      if (tryingToMove && !(pos.squaredDistanceTo(this.lastProgressPos) > 0.04)) {
         long stuck = this.tickN - this.lastProgressTick;
         if (stuck == 24L && p.isOnGround()) {
            this.wJump = true;
         }

         if (stuck == 60L) {
            this.work = null;
            this.route = null;
         }

         if (stuck > 200L) {
            if (this.work != null) {
               this.unreachable.add(this.work.asLong());
            }

            this.work = null;
            this.route = null;
            this.resetRecovery();
            this.lastProgressTick = this.tickN;
         }
      } else {
         this.lastProgressPos = pos;
         this.lastProgressTick = this.tickN;
      }
   }

   private void decideAttack(ClientPlayerEntity p) {
      if (!this.allowed.isEmpty() && this.mc.crosshairTarget instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
         if (!this.allowed.contains(bh.getBlockPos())) {
            BlockPos b = bh.getBlockPos();
            if (this.shardHits() || this.state != DigEngine.State.FOLLOW || b.getY() < this.targetFeet || !this.isTarget(b) || this.nearLiquid(b)) {
               return;
            }
         } else if (this.requiredFace != null && bh.getSide() != this.requiredFace) {
            return;
         }

         if (this.plan != null && this.shardHits()) {
            Vec3d look = p.getRotationVector();
            Direction ld = Direction.getFacing(look.x, look.y, look.z);
            if (bh.getSide().getAxis() != ld.getAxis()) {
               return;
            }

            boolean digDown = this.state == DigEngine.State.DESCEND && ld == Direction.DOWN;

            for (BlockPos f : this.footprint(bh.getBlockPos(), ld)) {
               if (!this.hitSafe(f, digDown)) {
                  return;
               }
            }
         }

         this.wAttack = true;
         if (!this.mc.mouse.isCursorLocked() && this.mc.interactionManager.updateBlockBreakingProgress(bh.getBlockPos(), bh.getSide())) {
            p.swingHand(Hand.MAIN_HAND);
         }
      }
   }

   public void frame(float dt) {
      ClientPlayerEntity p = this.mc.player;
      if (p != null && this.state != DigEngine.State.IDLE && this.mc.currentScreen == null) {
         double h = this.hum();
         if (this.aimValid) {
            this.du.step(this.rnd, dt, 0.9, this.driftScale * 0.2 * (0.3 + h));
            this.dv.step(this.rnd, dt, 1.1, this.driftScale * 0.16 * (0.3 + h));
            double uu = MathHelper.clamp(this.spotU * this.aimRoomU + this.du.x * 0.6, -this.aimRoomU, this.aimRoomU);
            double vv = MathHelper.clamp(this.spotV * this.aimRoomV + this.dv.x * 0.6, -this.aimRoomV, this.aimRoomV);
            Vec3d pt = this.aimBase.add(this.axU.multiply(uu)).add(this.axV.multiply(vv));
            Vec3d eye = p.getEyePos();
            double dx = pt.x - eye.x;
            double dy = pt.y - eye.y;
            double dz = pt.z - eye.z;
            double desY = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
            double desP = MathHelper.clamp(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), -90.0, 90.0);
            this.aim.humanize = h;
            this.aim.speed = 0.6;
            this.aim.aim((float)desY, (float)desP);
            float y0 = p.getYaw();
            float p0 = p.getPitch();
            this.aim.update(dt);
            if (dt > 0.0F) {
               double speed = Math.hypot(MathHelper.wrapDegrees(p.getYaw() - y0), p.getPitch() - p0) / dt;
               camPeak = Math.max(camPeak, speed);
               if (speed > 300.0) {
                  camSnaps++;
               }

               camFrames++;
            }
         }
      }
   }

   private void applyKeys() {
      this.set(this.mc.options.forwardKey, this.wFwd);
      this.set(this.mc.options.backKey, this.wBack);
      this.set(this.mc.options.leftKey, this.wLeft);
      this.set(this.mc.options.rightKey, this.wRight);
      this.set(this.mc.options.sneakKey, this.wSneak);
      this.set(this.mc.options.jumpKey, this.wJump);
      this.set(this.mc.options.attackKey, this.wAttack);
   }

   private void set(KeyBinding k, boolean on) {
      GoobaaKeyAccessor a = (GoobaaKeyAccessor)k;
      if (on) {
         InputControl.take(k);
         a.goobaa$setPressed(true);
         this.held.put(k, true);
      } else if (this.held.remove(k) != null) {
         InputControl.release(k);
         a.goobaa$setPressed(this.physical(k));
      }
   }

   private boolean physical(KeyBinding k) {
      Key key = KeyBindingHelper.getBoundKeyOf(k);
      if (key != null && key.getCode() >= 0 && this.mc.getWindow() != null) {
         long win = this.mc.getWindow().getHandle();
         if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(win, key.getCode()) == 1;
         } else {
            return key.getCategory() == InputUtil.Type.KEYSYM ? InputUtil.isKeyPressed(this.mc.getWindow(), key.getCode()) : false;
         }
      } else {
         return false;
      }
   }

   public interface Config {
      boolean useSponges();

      double humanize();
   }

   private record Place(BlockPos into, BlockPos against, Direction side, Vec3d hit, Vec3d u, Vec3d v) {
   }

   private static enum State {
      IDLE,
      APPROACH,
      DESCEND,
      FOLLOW,
      DONE;
   }
}
