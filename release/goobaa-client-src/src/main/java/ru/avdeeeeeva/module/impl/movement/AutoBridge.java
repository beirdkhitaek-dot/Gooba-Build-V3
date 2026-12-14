package ru.avdeeeeeva.module.impl.movement;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.block.BlockState;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.option.StickyKeyBinding;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.goobaa.HumanAim;
import ru.avdeeeeeva.goobaa.InputControl;
import ru.avdeeeeeva.goobaa.port.GModule;
import ru.avdeeeeeva.goobaa.port.Setting;
import ru.avdeeeeeva.mixin.GoobaaKeyAccessor;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Auto Bridge",
   desc = "Speed, god and telly bridging on a held key; hold space to bridge upwards",
   category = Category.OTHER,
   subcategory = Subcategory.BASE
)
@Environment(EnvType.CLIENT)
public final class AutoBridge extends GModule {
   private final Setting.Mode mode = this.add(
      new Setting.Mode("Mode", "Speed: crouch at the edge. God: never crouches, never stops. Telly: jump and flick back", 0, "Speed", "God", "Telly")
   );
   private final Setting.Key activation = this.add(new Setting.Key("Activation key", "Bridges while this key is held", 82));
   private final Setting.Key targetKey = this.add(new Setting.Key("Target key", "Marks where you look as the bridge's goal (again to clear)", 66));
   private final Setting.Bool silent = this.add(new Setting.Bool("Silent aim", "Your screen keeps looking ahead; only the server sees the bridge aim", false));
   private final Setting.Bool autoSwitch = this.add(new Setting.Bool("Auto switch blocks", "Picks blocks from your hotbar while bridging", true));
   private final Setting.Slider humanize = this.add(
      new Setting.Slider("Humanize", "How much timing and aim vary, like a real player", 60.0, 0.0, 100.0, 5.0, "%")
   );
   private final Setting.Slider turnSpeed = this.add(new Setting.Slider("Turn speed", "How fast the camera moves", 70.0, 30.0, 100.0, 5.0, "%"));
   private final Setting.Slider cps = this.add(new Setting.Slider("Max CPS", "Fastest right-click rate", 13.0, 6.0, 20.0, 1.0, ""))
      .visibleWhen(() -> !this.mode.is("Telly"));
   private final Setting.Slider edgeMargin = this.add(new Setting.Slider("Crouch early", "How early before the edge you crouch", 0.06, 0.0, 0.3, 0.01, " b"))
      .visibleWhen(() -> this.mode.is("Speed"));
   private final Setting.Slider releaseDelay = this.add(new Setting.Slider("Uncrouch delay", "Ticks to stay crouched after placing", 1.0, 0.0, 4.0, 1.0, " t"))
      .visibleWhen(() -> this.mode.is("Speed"));
   private final Setting.Slider tellyDelay = this.add(new Setting.Slider("Telly delay", "Ticks in the air before turning", 0.0, 0.0, 5.0, 1.0, " t"))
      .visibleWhen(() -> this.mode.is("Telly"));
   private final Setting.Bool stopOnDamage = this.add(new Setting.Bool("Stop when hit", "Stops (safely) when you take damage", true));
   private final Setting.Slider minHealth = this.add(
      new Setting.Slider("Stop below health", "Stops (safely) when your health drops below this", 6.0, 0.0, 20.0, 1.0, " hp")
   );
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final Random rnd = new Random();
   private final HumanAim hand = new HumanAim();
   private final HumanAim.Virtual server = new HumanAim.Virtual();
   private boolean active;
   private int bridgeY;
   private long tick;
   private long nextClickTick;
   private double clickCarry;
   private BlockPos lastClickPos;
   private long lastClickTick = -100L;
   private int switchCooldown;
   private float runYaw;
   private double lineX;
   private double lineZ;
   private Float aimYaw;
   private Float aimPitch;
   private String stopReason;
   private int graceTicks;
   private BlockPos goal;
   private boolean targetKeyDown;
   private float lastHealth = -1.0F;
   private int lastHurt;
   private boolean crouching;
   private long releaseAt = -1L;
   private int edgeSince = -1;
   private AutoBridge.Phase phase = AutoBridge.Phase.GROUND;
   private int airTicks;
   private int turnAfter;
   private int groundTicks = 10;
   private Float returnYaw;
   private Float returnPitch;
   private float tellyBase = Float.NaN;
   private float sideAdj;
   private float godAdj;
   private double aimMinDur;
   private boolean aimAbsolute;
   private AutoBridge.Phase prevPhase = AutoBridge.Phase.GROUND;
   private float camYaw;
   private float camPitch;
   private boolean swapped;
   private final Map<KeyBinding, Boolean> saved = new HashMap<>();
   public static volatile boolean forceActive;
   public static volatile boolean debug;
   public static final Set<KeyBinding> demoHeld = ConcurrentHashMap.newKeySet();
   private long framesSeen;
   private long framesAtTick;
   private int calmTicks;
   private static final int GRACE = 40;
   public static int godSaves;
   public static float godDiagPitch = Float.parseFloat(System.getProperty("goobaa.godDiagPitch", "75.5"));
   public static int godCoasts;
   private double godPrevX;
   private double godPrevZ;
   private double godPrevVel;
   private double godPush = 0.1;
   private int godPrevInput;
   private int godStill;
   private long godPrevTick = -10L;
   public static int godCrouches;
   private static final float GOD_PITCH = 83.7F;
   private static final float SPEED_PITCH = 81.8F;
   private int towerBase = Integer.MIN_VALUE;
   public static int nudges;
   public static double nudgeDeg;
   private boolean climbing;
   private BlockPos climbStep;
   private int climbLevel;
   public static int climbSteps;
   public static int climbSaves;
   public static int towers;
   public static int tellySaves;
   public static double heldMotion;
   public static int heldTicks;
   private float lastYawStat = Float.NaN;
   private float lastPitchStat = Float.NaN;
   public static double tellyPitchTravel;
   public static int tellyTurnsRight;
   public static int tellyTurnsLeft;
   private float lastTurnPitch = Float.NaN;
   private final Map<BlockPos, Long> pending = new HashMap<>();
   public static int tellyBrakes;

   @Override
   protected void onDisable() {
      this.stop(false);
      this.stopReason = null;
   }

   @Override
   public void onPreTick() {
      this.tick++;
      ClientPlayerEntity p = this.mc.player;
      if (p != null && this.mc.world != null) {
         this.pollTargetKey(p);
         if (this.active && this.framesSeen == this.framesAtTick && !this.silent.value) {
            this.frameStep(0.05F);
         }

         this.framesAtTick = this.framesSeen;
         boolean held = this.mc.currentScreen == null && this.activationHeld() && !p.getAbilities().flying && !p.isSpectator();
         if (!held) {
            if (this.active) {
               this.stop(true);
            }

            if (this.stopReason != null) {
               this.stopReason = null;
               ((GoobaaKeyAccessor)this.mc.options.sneakKey).goobaa$setPressed(this.physical(this.mc.options.sneakKey));
               this.graceTicks = 40;
               this.calmTicks = 0;
            }

            this.graceTick(p);
         } else if (this.stopReason != null) {
            this.holdSafe(p);
         } else {
            if (!this.hasBlocks(p)) {
               if (this.autoSwitch.value && this.switchCooldown <= 0) {
                  this.pickBlocks(p);
               }

               if (!this.hasBlocks(p)) {
                  if (this.active) {
                     this.halt(p, "Out of blocks");
                  }

                  return;
               }
            }

            if (this.switchCooldown > 0) {
               this.switchCooldown--;
            }

            if (!this.active) {
               this.graceTick(p);
               Float dir = this.wantedDirection(p);
               if (dir == null && this.physical(this.mc.options.jumpKey)) {
                  dir = p.getYaw();
               }

               if (dir == null) {
                  return;
               }

               if (this.goal == null && !this.physical(this.mc.options.jumpKey) && !this.gapAhead(p, snap45(dir), this.mode.is("Telly") ? 1.2 : 2.2)) {
                  return;
               }

               this.graceTicks = 0;
               this.start(p, dir);
            }

            if (this.silent.value) {
               this.beginSilent(p);
               this.frameStep(0.05F);
            }

            if (p.isOnGround() && (!this.mode.is("Telly") || this.phase == AutoBridge.Phase.GROUND)) {
               this.bridgeY = standLevel(p);
            }

            if (!this.dangerCheck(p)) {
               if (debug) {
                  this.log(p);
               }

               if (this.goal == null
                  && p.isOnGround()
                  && !this.crouching
                  && !this.physical(this.mc.options.jumpKey)
                  && (!this.mode.is("Telly") || this.phase == AutoBridge.Phase.GROUND)
                  && !this.gapAhead(p, this.runYaw, 3.2)
                  && this.pastEdge(p) < -1.0) {
                  this.stop(true);
               } else {
                  this.followGoal(p);
                  boolean moving = this.goal != null || this.anyMoveKey();
                  boolean finishing = this.mode.is("Telly")
                     && this.goal != null
                     && this.phase == AutoBridge.Phase.GROUND
                     && p.isOnGround()
                     && this.legRemaining(p) < 4.5;
                  boolean jumpHeld = this.physical(this.mc.options.jumpKey);
                  boolean climb = jumpHeld
                     && this.anyMoveKey()
                     && !this.diagonal()
                     && (!this.mode.is("Telly") || this.phase == AutoBridge.Phase.GROUND || this.climbing);
                  if (climb) {
                     this.climbTick(p);
                  } else {
                     this.climbing = false;
                     boolean tower = jumpHeld
                        && (this.mode.is("Telly") ? this.phase == AutoBridge.Phase.GROUND && !this.anyMoveKey() : !this.anyMoveKey() || this.diagonal());
                     if (tower) {
                        this.towerTick(p);
                     } else {
                        boolean cruising = this.goal != null
                           && p.isOnGround()
                           && (!this.mode.is("Telly") || this.phase == AutoBridge.Phase.GROUND)
                           && !this.gapAhead(p, this.runYaw, this.mode.is("Telly") ? 1.2 : 2.2)
                           && this.pastEdge(p) < -1.0;
                        if (cruising) {
                           this.cruiseTick(p);
                        } else {
                           String var9 = finishing ? "Speed" : this.mode.get();
                           switch (var9) {
                              case "Speed":
                                 this.speedTick(p, moving);
                                 break;
                              case "God":
                                 this.godTick(p, moving);
                                 break;
                              default:
                                 this.tellyTick(p, moving);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void onTick() {
      if (debug && this.active && this.lastClickPos != null && this.tick - this.lastClickTick <= 1L) {
         HitResult ct = this.mc.crosshairTarget;
         String cs = ct instanceof BlockHitResult b
            ? b.getBlockPos().toShortString() + " " + b.getSide()
            : String.valueOf(ct == null ? null : ct.getType());
         GModule.LOGGER
            .info(
               "[ab] end t{} crosshair {} placed={} body {} {}",
               new Object[]{
                  this.tick,
                  cs,
                  !this.mc.world.getBlockState(this.lastClickPos).isAir(),
                  f(this.mc.player.getYaw()),
                  f(this.mc.player.getPitch())
               }
            );
      }

      this.endSilent();
   }

   private void start(ClientPlayerEntity p, float dir) {
      this.active = true;
      this.runYaw = snap45(dir);
      this.bridgeY = standLevel(p);
      BlockPos under = this.supportBlock(p, this.bridgeY);
      this.lineX = under.getX() + 0.5;
      this.lineZ = under.getZ() + 0.5;
      this.crouching = false;
      this.releaseAt = -1L;
      this.edgeSince = -1;
      this.phase = AutoBridge.Phase.GROUND;
      this.groundTicks = 10;
      this.tellyBase = Float.NaN;
      this.climbing = false;
      this.climbStep = null;
      this.aimAbsolute = false;
      this.aimYaw = this.aimPitch = null;
      this.nextClickTick = this.tick;
      this.lastClickPos = null;
      this.server.yaw = p.getYaw();
      this.server.pitch = p.getPitch();
      this.hand.look = HumanAim.CAMERA;
      InputControl.lockCamera(!this.silent.value);
      this.lastHealth = p.getHealth();
      this.lastHurt = p.hurtTime;
   }

   private void stop(boolean safe) {
      boolean wasActive = this.active;
      this.active = false;
      this.aimYaw = this.aimPitch = null;
      this.hand.stop();
      InputControl.lockCamera(false);
      this.endSilent();
      this.restoreKeys();
      this.phase = AutoBridge.Phase.GROUND;
      if (safe && wasActive) {
         this.graceTicks = 40;
         this.calmTicks = 0;
      }
   }

   private void restoreKeys() {
      for (Entry<KeyBinding, Boolean> e : this.saved.entrySet()) {
         KeyBinding k = e.getKey();
         InputControl.release(k);
         boolean restore = isSticky(k) ? e.getValue() : this.physical(k);
         ((GoobaaKeyAccessor)k).goobaa$setPressed(restore);
      }

      this.saved.clear();
   }

   private void graceTick(ClientPlayerEntity p) {
      if (this.graceTicks > 0) {
         this.graceTicks--;
         GoobaaKeyAccessor a = (GoobaaKeyAccessor)this.mc.options.sneakKey;
         if (!p.isOnGround()) {
            if (p.getVelocity().y > 0.2) {
               this.graceTicks = 0;
               a.goobaa$setPressed(this.physical(this.mc.options.sneakKey));
            }
         } else if (this.physical(this.mc.options.jumpKey)) {
            this.graceTicks = 0;
            a.goobaa$setPressed(this.physical(this.mc.options.sneakKey));
         } else {
            int lvl = standLevel(p);
            Vec3d v = p.getVelocity();
            Vec3d push = this.keyPush(p).multiply(0.1);
            boolean danger = false;

            for (int t = 1; t <= 3 && !danger; t++) {
               double x = p.getX() + (v.x + push.x) * t * 1.2;
               double z = p.getZ() + (v.z + push.z) * t * 1.2;
               if (!this.footprintSupported(x, z, lvl) && !this.groundBelow(x, z, lvl)) {
                  danger = true;
               }
            }

            if (danger && !this.keyPush(p).equals(Vec3d.ZERO) && this.groundAhead(p, this.keyPush(p), lvl)) {
               danger = false;
            }

            if (danger) {
               this.graceTicks = Math.max(this.graceTicks, 2);
            }

            a.goobaa$setPressed(danger || this.physical(this.mc.options.sneakKey));
            if (danger
               || !this.footprintSupported(p.getX() + 1.2, p.getZ(), lvl)
               || !this.footprintSupported(p.getX() - 1.2, p.getZ(), lvl)
               || !this.footprintSupported(p.getX(), p.getZ() + 1.2, lvl)
               || !this.footprintSupported(p.getX(), p.getZ() - 1.2, lvl)) {
               this.calmTicks = 0;
            } else if (++this.calmTicks > 20) {
               this.graceTicks = 0;
               a.goobaa$setPressed(this.physical(this.mc.options.sneakKey));
            }
         }
      }
   }

   private boolean groundBelow(double x, double z, int lvl) {
      for (int dy = 1; dy <= 3; dy++) {
         if (this.footprintSupported(x, z, lvl - dy)) {
            return true;
         }
      }

      return false;
   }

   private boolean groundAhead(ClientPlayerEntity p, Vec3d dir, int lvl) {
      for (double d = 1.0; d <= 4.0; d += 0.25) {
         double x = p.getX() + dir.x * d;
         double z = p.getZ() + dir.z * d;

         for (int dy = 1; dy >= -3; dy--) {
            if (this.footprintSupported(x, z, lvl + dy) && (dy != 1 || !(d > 3.0))) {
               return true;
            }
         }
      }

      return false;
   }

   private Vec3d keyPush(ClientPlayerEntity p) {
      GameOptions o = this.mc.options;
      double f = (this.physical(o.forwardKey) ? 1 : 0) - (this.physical(o.backKey) ? 1 : 0);
      double s = (this.physical(o.leftKey) ? 1 : 0) - (this.physical(o.rightKey) ? 1 : 0);
      if (f == 0.0 && s == 0.0) {
         return Vec3d.ZERO;
      } else {
         double rad = Math.toRadians(p.getYaw());
         double sin = Math.sin(rad);
         double cos = Math.cos(rad);
         double x = s * cos - f * sin;
         double z = f * cos + s * sin;
         double l = Math.hypot(x, z);
         return new Vec3d(x / l, 0.0, z / l);
      }
   }

   private boolean footprintSupported(double x, double z, int lvl) {
      for (double ox : new double[]{-0.299, 0.299}) {
         for (double oz : new double[]{-0.299, 0.299}) {
            BlockPos pos = BlockPos.ofFloored(x + ox, lvl, z + oz);
            BlockState st = this.mc.world.getBlockState(pos);
            if (!st.isReplaceable() && !st.getCollisionShape(this.mc.world, pos).isEmpty()) {
               return true;
            }
         }
      }

      return false;
   }

   private void halt(ClientPlayerEntity p, String why) {
      this.stopReason = why;
      GModule.LOGGER.info("[Goobaa] Auto Bridge stopped: {}", why);
      p.sendMessage(Text.literal("§dAuto Bridge §7stopped: §f" + why), true);
      this.stop(false);
      this.holdSafe(p);
   }

   private void holdSafe(ClientPlayerEntity p) {
      GoobaaKeyAccessor a = (GoobaaKeyAccessor)this.mc.options.sneakKey;
      int lvl = standLevel(p);
      boolean atEdge = p.isOnGround()
         && (
            !this.footprintSupported(p.getX() + 0.35, p.getZ(), lvl)
               || !this.footprintSupported(p.getX() - 0.35, p.getZ(), lvl)
               || !this.footprintSupported(p.getX(), p.getZ() + 0.35, lvl)
               || !this.footprintSupported(p.getX(), p.getZ() - 0.35, lvl)
         );
      a.goobaa$setPressed(atEdge || this.physical(this.mc.options.sneakKey));
   }

   private boolean dangerCheck(ClientPlayerEntity p) {
      if (!this.mode.is("Telly") || p.isOnGround() && this.phase == AutoBridge.Phase.GROUND) {
         if (p.getY() < this.bridgeY - 0.6 && !this.mode.is("Telly")) {
            this.halt(p, "Fell");
            return true;
         } else if (this.stopOnDamage.value && p.hurtTime > 0 && this.lastHurt == 0) {
            this.halt(p, "Took damage");
            return true;
         } else {
            this.lastHurt = p.hurtTime;
            if (p.getHealth() < this.minHealth.value && this.minHealth.value > 0.0) {
               this.halt(p, "Low health");
               return true;
            } else if (p.isOnGround() && this.blockedAhead(p)) {
               this.halt(p, "Something is in the way");
               return true;
            } else if (this.goal != null && this.reachedGoal(p)) {
               p.sendMessage(Text.literal("§dAuto Bridge §7reached the target"), true);
               this.goal = null;
               this.halt(p, "Target reached");
               return true;
            } else {
               return false;
            }
         }
      } else {
         this.lastHurt = Math.max(this.lastHurt, p.hurtTime);
         return false;
      }
   }

   private void speedTick(ClientPlayerEntity p, boolean moving) {
      if (!this.diagonal()) {
         this.aimBackwards(p, 1.4);
      }

      this.steer(p, moving);
      double margin = this.edgeMargin.value * (1.0 + this.h() * (this.rnd.nextDouble() - 0.5) * 0.6);
      boolean edge = moving && this.aboutToLeave(p, margin);
      if (edge) {
         if (this.edgeSince < 0) {
            this.edgeSince = 0;
         } else {
            this.edgeSince++;
         }

         this.releaseAt = -1L;
         this.crouching = true;
      } else {
         this.edgeSince = -1;
         if (this.crouching && this.releaseAt < 0L) {
            this.releaseAt = this.tick + this.releaseDelay.intValue() + (this.rnd.nextDouble() < this.h() * 0.5 ? 1 : 0);
         }

         if (this.crouching && this.releaseAt >= 0L && this.tick >= this.releaseAt) {
            this.crouching = false;
            this.releaseAt = -1L;
         }
      }

      boolean safety = !moving && p.isOnGround() && this.aboutToLeave(p, 0.1);
      this.hold(this.mc.options.sneakKey, this.crouching || safety);
      if (this.diagonal()) {
         if (this.crouching || this.edgeSince >= 0) {
            this.tryPlace(p, 1.6, true, true);
         }

         this.aimDiagonal(p, 1.6);
      } else {
         if (this.crouching && this.edgeSince >= 1) {
            this.tryPlace(p, 1.4, true, false);
         }

         this.aimBackwards(p, 1.4);
      }
   }

   private void godTick(ClientPlayerEntity p, boolean moving) {
      if (this.diagonal()) {
         if (this.aimPitch == null) {
            this.aimPitch = godDiagPitch;
            this.godAdj = 0.0F;
         }

         this.aimYaw = this.runYaw + 180.0F + this.godAdj;
         boolean placed = this.tryPlace(p, 1.9, true, this.crouching);
         if (this.crouching && !placed) {
            AutoBridge.Target tg = this.target(p, 1.9);
            float[] rot = tg == null ? null : this.solveAim(p, p.getEyePos(), tg.place, this.look().yaw(), this.look().pitch());
            if (rot != null) {
               this.aimYaw = rot[0];
               this.aimPitch = rot[1];
            }
         } else if (!this.diagonalPitch(p, placed)) {
            AutoBridge.Target tg = this.target(p, 1.9);
            if (tg != null) {
               Vec3d e = p.getEyePos();
               Vec3d d = this.runDir();
               double side = (tg.aim.x - e.x) * d.z - (tg.aim.z - e.z) * d.x;
               this.godAdj = side >= 0.0 ? 4.0F : -4.0F;
            }
         }

         int input = moving ? 1 : 0;
         boolean behind = p.isOnGround() && this.target(p, 1.9) != null;
         boolean save = false;
         if (!moving || !behind || this.stepSafe(p, 1)) {
            this.godStill = 0;
         } else if (this.godStill == 0 && this.stepSafe(p, 0) && this.stepSafeScaled(p, 0, 1.25)) {
            input = 0;
            this.godStill = 1;
         } else {
            save = true;
         }

         this.crouchSave(save, placed, save ? 0.2 : -1.0);
         this.steerInput(p, input);
         if (input != 1 && moving) {
            godCoasts++;
         }

         this.hold(this.mc.options.sneakKey, this.crouching || !moving && p.isOnGround() && this.aboutToLeave(p, 0.1));
         if (this.crouching) {
            godCrouches++;
         }
      } else {
         double cosOff = 1.0;
         this.aimYaw = this.runYaw + 180.0F;
         if (this.aimPitch == null) {
            this.aimPitch = 82.0F;
         }

         boolean placedx = this.tryPlace(p, 1.9, true, true);
         double e = this.pastEdge(p);
         if (placedx) {
            e--;
         }

         Vec3d d = this.runDir();
         Vec3d v = p.getVelocity();
         double vel = v.x * d.x + v.z * d.z;
         double moved = (p.getX() - this.godPrevX) * d.x + (p.getZ() - this.godPrevZ) * d.z;
         if (this.godPrevInput == 1 && p.isOnGround() && this.tick - this.godPrevTick == 1L) {
            double a = moved - this.godPrevVel;
            if (a > 0.04 && a < 0.25) {
               this.godPush = this.godPush + (a - this.godPush) * 0.35;
            }
         }

         this.godPush = MathHelper.clamp(this.godPush, 0.06, 0.2);
         double push = this.godPush;
         this.aimMinDur = 0.0;
         if (moving && p.isOnGround()) {
            this.edgeAim(p, e, vel, push, cosOff, false);
         }

         boolean savex = moving && p.isOnGround() && !placedx && e > -0.1 && e + vel + push > 0.295;
         this.crouchSave(savex, placedx, e);
         this.steerInput(p, moving ? 1 : 0);
         this.godPrevX = p.getX();
         this.godPrevZ = p.getZ();
         this.godPrevVel = vel;
         this.godPrevInput = moving ? 1 : 0;
         this.godPrevTick = this.tick;
         this.hold(this.mc.options.sneakKey, this.crouching || !moving && p.isOnGround() && this.aboutToLeave(p, 0.1));
         if (this.crouching) {
            godCrouches++;
         }
      }
   }

   private void edgeAim(ClientPlayerEntity p, double e, double vel, double push, double cosOff, boolean earliest) {
      double eyeH = p.getEyeY() - (this.bridgeY + 1);
      float cur = this.look().pitch();
      if (this.crouching) {
         this.aimPitch = pitchBand(MathHelper.clamp(e, 0.06, 0.29), eyeH, cosOff, cur);
      } else {
         double ee = e;
         double vv = vel;
         float bestPitch = Float.NaN;
         double bestCost = Double.MAX_VALUE;
         int bestK = -1;

         for (int k = 1; k <= 14; k++) {
            ee += vv + push;
            vv = (vv + push) * 0.546;
            if (ee > 0.295) {
               break;
            }

            if (!(ee < 0.035)) {
               float need = pitchBand(ee, eyeH, cosOff, cur);
               double cost = Math.abs(need - cur) + k * (earliest ? 2.0 : 0.12);
               if (cost < bestCost) {
                  bestCost = cost;
                  bestPitch = need;
                  bestK = k;
               }
            }
         }

         if (bestK > 0) {
            this.aimPitch = bestPitch;
            this.aimMinDur = Math.max(0.0, (bestK - 1) * 0.05 - 0.02);
         }
      }
   }

   private static float pitchBand(double e, double eyeH, double cosOff, float cur) {
      double ee = Math.max(0.01, e);
      float lo = (float)Math.toDegrees(Math.atan2((eyeH + 0.24) * cosOff, ee));
      float hi = (float)Math.toDegrees(Math.atan2((eyeH + 0.76) * cosOff, ee));
      return MathHelper.clamp(MathHelper.clamp(cur, lo, hi), 55.0F, 89.9F);
   }

   private void crouchSave(boolean save, boolean placed, double e) {
      if (save) {
         if (!this.crouching) {
            godSaves++;
         }

         this.crouching = true;
         this.releaseAt = -1L;
      } else if (this.crouching && (placed || e < -0.05)) {
         if (this.releaseAt < 0L) {
            this.releaseAt = this.tick + 1L + (this.rnd.nextDouble() < this.h() * 0.6 ? 1 : 0);
         }

         if (this.tick >= this.releaseAt) {
            this.crouching = false;
            this.releaseAt = -1L;
         }
      }
   }

   private float pitchKeep(double e, double eyeH) {
      double ee = Math.max(0.01, e);
      float lo = (float)Math.toDegrees(Math.atan2(eyeH + 0.22, ee));
      float hi = (float)Math.toDegrees(Math.atan2(eyeH + 0.78, ee));
      float cur = this.aimPitch == null ? pitchFor(e, eyeH) : this.aimPitch;
      return MathHelper.clamp(MathHelper.clamp(cur, lo, hi), 60.0F, 89.9F);
   }

   private static float pitchFor(double e, double eyeH) {
      double drop = eyeH + 0.42;
      return (float)MathHelper.clamp(Math.toDegrees(Math.atan2(drop, Math.max(0.01, e))), 60.0, 89.9);
   }

   private void aimBackwards(ClientPlayerEntity p, double ahead) {
      this.aimYaw = this.runYaw + 180.0F;
      this.aimPitch = this.mode.is("God") ? 83.7F : 81.8F;
   }

   private double pastEdge(ClientPlayerEntity p) {
      Vec3d d = this.runDir();

      for (double a = 1.5; a >= -2.5; a -= 0.05) {
         double x = p.getX() + d.x * a;
         double z = p.getZ() + d.z * a;
         if (this.solidAt(x, z)) {
            BlockPos b = BlockPos.ofFloored(x, this.bridgeY, z);
            double edge = (b.getX() + 0.5 + d.x * 0.5 - p.getX()) * d.x
               + (b.getZ() + 0.5 + d.z * 0.5 - p.getZ()) * d.z;
            return -edge;
         }
      }

      return 0.0;
   }

   private void towerTick(ClientPlayerEntity p) {
      if (p.isOnGround()) {
         this.towerBase = standLevel(p);
      }

      BlockPos col = BlockPos.ofFloored(p.getX(), p.getY(), p.getZ());
      double cx = col.getX() + 0.5 - p.getX();
      double cz = col.getZ() + 0.5 - p.getZ();
      GameOptions o = this.mc.options;
      double rad = Math.toRadians(p.getYaw());
      double fx = -Math.sin(rad);
      double fz = Math.cos(rad);
      double f = cx * fx + cz * fz;
      double l = cx * fz - cz * fx;
      this.hold(o.forwardKey, f > 0.12);
      this.hold(o.backKey, f < -0.12);
      this.hold(o.leftKey, l > 0.12);
      this.hold(o.rightKey, l < -0.12);
      this.hold(o.sneakKey, false);
      this.hold(o.jumpKey, p.isOnGround());
      this.aimYaw = this.look().yaw();
      this.aimPitch = 89.5F;
      if (this.towerBase != Integer.MIN_VALUE) {
         BlockPos place = new BlockPos(col.getX(), this.towerBase + 1, col.getZ());
         if (!(p.getY() < this.towerBase + 2.0) && this.mc.world.getBlockState(place).isReplaceable()) {
            Vec3d eye = p.getEyePos();
            BlockHitResult hit = this.mc
               .world
               .raycast(
                  new RaycastContext(
                     eye,
                     eye.add(Vec3d.fromPolar(this.look().pitch(), this.look().yaw()).multiply(p.getBlockInteractionRange())),
                     ShapeType.OUTLINE,
                     FluidHandling.NONE,
                     p
                  )
               );
            if (hit.getType() == HitResult.Type.BLOCK
               && hit.getSide() == Direction.UP
               && hit.getBlockPos().up().equals(place)
               && !p.getBoundingBox().intersects(new Box(place))
               && this.tick - this.lastClickTick >= 2L) {
               KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(this.mc.options.useKey));
               this.lastClickTick = this.tick;
               this.lastClickPos = place;
               towers++;
            }
         }
      }
   }

   private void climbTick(ClientPlayerEntity p) {
      if (!this.climbing) {
         this.climbing = true;
         this.climbStep = null;
         this.crouching = false;
         this.releaseAt = -1L;
         BlockPos under = this.supportBlock(p, this.bridgeY);
         this.lineX = under.getX() + 0.5;
         this.lineZ = under.getZ() + 0.5;
      }

      this.hold(this.mc.options.sprintKey, false);
      this.phase = AutoBridge.Phase.GROUND;
      float yawBack = this.runYaw + 180.0F;
      this.aimYaw = yawBack;
      this.aimAbsolute = false;
      if (this.aimPitch == null || this.aimPitch < 50.0F) {
         this.aimPitch = 82.0F;
      }

      Vec3d d = this.runDir();
      this.steerInput(p, 1);
      if (!p.isOnGround()) {
         this.hold(this.mc.options.jumpKey, false);
         this.hold(this.mc.options.sneakKey, false);
         if (this.climbStep != null) {
            BlockPos step = this.climbStep.up();
            BlockPos after = step.add((int)Math.round(d.x), 0, (int)Math.round(d.z));
            BlockPos want = this.replaceable(this.mc.world, step) ? step : (this.replaceable(this.mc.world, after) ? after : null);
            if (want != null) {
               Float pitch = this.climbPitch(p, this.eyeAhead(p, 1.0), want, yawBack, this.look().pitch());
               this.aimMinDur = 0.0;
               if (pitch != null) {
                  this.aimPitch = pitch;
               } else {
                  Vec3d c = want.equals(step)
                     ? Vec3d.ofCenter(this.climbStep).add(0.0, 0.5, 0.0)
                     : Vec3d.ofCenter(step).add(d.multiply(0.5));
                  this.aimPitch = MathHelper.clamp(rotationTo(this.eyeAhead(p, 1.0), c)[1], 40.0F, 89.9F);
               }

               this.climbClick(p, want);
            }
         }
      } else {
         int lvl = standLevel(p);
         if (this.climbStep != null && lvl > this.climbLevel) {
            climbSteps++;
         }

         this.climbStep = null;
         boolean placed = this.tryPlace(p, 1.9, true, true);
         double e = this.pastEdge(p);
         if (placed) {
            e--;
         }

         Vec3d v = p.getVelocity();
         double vel = v.x * d.x + v.z * d.z;
         this.aimMinDur = 0.0;
         this.edgeAim(p, e, vel, 0.1, 1.0, true);
         this.crouchSave(!placed && e > -0.1 && e + vel + 0.1 > 0.295, placed, e);
         boolean fresh = this.lastClickPos != null
            && this.lastClickPos.getY() == lvl
            && this.tick - this.lastClickTick <= 3L
            && e <= -0.6
            && e >= -1.05;
         boolean jump = placed || fresh;
         if (jump) {
            this.climbStep = this.lastClickPos;
            this.climbLevel = lvl;
            this.crouching = false;
            this.releaseAt = -1L;
         }

         this.hold(this.mc.options.jumpKey, jump);
         this.hold(this.mc.options.sneakKey, this.crouching);
         if (this.crouching) {
            climbSaves++;
         }
      }
   }

   private void climbClick(ClientPlayerEntity p, BlockPos want) {
      if (!p.getBoundingBox().intersects(new Box(want))) {
         BlockHitResult hit = this.rayAt(p, p.getEyePos(), this.look().yaw(), this.look().pitch());
         if (!places(hit, want)) {
            Float now = this.climbPitch(p, p.getEyePos(), want, this.look().yaw(), this.look().pitch());
            if (now == null || Math.abs(now - this.look().pitch()) > 2.0F) {
               return;
            }

            nudges++;
            nudgeDeg = nudgeDeg + Math.abs(now - this.look().pitch());
            this.hand.nudge(this.look().yaw(), now);
            hit = this.rayAt(p, p.getEyePos(), this.look().yaw(), this.look().pitch());
            if (!places(hit, want)) {
               return;
            }
         }

         this.click(hit, true);
      }
   }

   private BlockHitResult rayAt(ClientPlayerEntity p, Vec3d eye, float yaw, float pitch) {
      Vec3d dir = Vec3d.fromPolar(pitch, yaw);
      return this.mc
         .world
         .raycast(new RaycastContext(eye, eye.add(dir.multiply(p.getBlockInteractionRange() - 0.05)), ShapeType.OUTLINE, FluidHandling.NONE, p));
   }

   private static boolean places(BlockHitResult hit, BlockPos want) {
      return hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().offset(hit.getSide()).equals(want);
   }

   private Float climbPitch(ClientPlayerEntity p, Vec3d eye, BlockPos want, float yaw, float cur) {
      Float best = null;
      double bestCost = Double.MAX_VALUE;

      for (float pitch = 30.0F; pitch <= 90.0F; pitch += 0.25F) {
         if (places(this.rayAt(p, eye, yaw, pitch), want)) {
            double cost = Math.abs(pitch - cur);
            if (cost < bestCost) {
               bestCost = cost;
               best = pitch;
            }
         }
      }

      if (best == null) {
         return null;
      } else {
         float lo = best;
         float hi = best;

         while (lo - 0.25F >= 30.0F && places(this.rayAt(p, eye, yaw, lo - 0.25F), want)) {
            lo -= 0.25F;
         }

         while (hi + 0.25F <= 90.0F && places(this.rayAt(p, eye, yaw, hi + 0.25F), want)) {
            hi += 0.25F;
         }

         return (lo + hi) / 2.0F;
      }
   }

   private void cruiseTick(ClientPlayerEntity p) {
      this.aimYaw = this.runYaw;
      this.aimPitch = 15.0F;
      this.steer(p, true);
      this.hold(this.mc.options.sprintKey, true);
      this.hold(this.mc.options.sneakKey, false);
      this.hold(this.mc.options.jumpKey, false);
      this.phase = AutoBridge.Phase.GROUND;
      this.groundTicks = 10;
   }

   private void tellyTick(ClientPlayerEntity p, boolean moving) {
      AutoBridge.Phase before = this.phase;
      this.tellyStep(p, moving);
      this.prevPhase = before;
      GoobaaKeyAccessor jump = (GoobaaKeyAccessor)this.mc.options.jumpKey;
      if (p.isOnGround() && !jump.goobaa$pressed()) {
         Vec3d v = p.getVelocity();
         int lvl = standLevel(p);
         boolean off = !this.footprintSupported(p.getX() + v.x * 1.6, p.getZ() + v.z * 1.6, lvl);
         if (off) {
            this.hold(this.mc.options.sneakKey, true);
            tellySaves++;
         }
      }
   }

   private void tellyStep(ClientPlayerEntity p, boolean moving) {
      float restPitch = 20.0F;
      switch (this.phase) {
         case GROUND:
            this.groundTicks++;
            this.aimAbsolute = !Float.isNaN(this.tellyBase) && this.groundTicks < 6;
            this.aimYaw = this.aimAbsolute ? this.tellyBase : this.runYaw;
            this.aimPitch = restPitch;
            this.hold(this.mc.options.sprintKey, true);
            this.steer(p, moving);
            boolean facing = Math.abs(MathHelper.wrapDegrees(this.look().yaw() - this.runYaw)) < 35.0F;
            boolean go = moving && p.isOnGround() && facing;
            boolean save = p.isOnGround() && (!facing || !moving) && this.aboutToLeave(p, 0.05);
            this.hold(this.mc.options.sneakKey, save);
            if (p.isOnGround() && (!facing || save)) {
               this.tryPlace(p, 1.6, true);
            }

            if (go && !save && this.tellyDelay.intValue() == 0) {
               this.phase = AutoBridge.Phase.TURN;
               this.groundTicks = 0;
               this.airTicks = 0;
               this.hold(this.mc.options.jumpKey, true);
               return;
            }

            this.hold(this.mc.options.jumpKey, go && !save);
            if (!p.isOnGround() && p.getVelocity().y > 0.0) {
               this.phase = AutoBridge.Phase.AIR;
               this.groundTicks = 0;
               this.airTicks = 0;
               this.turnAfter = this.tellyDelay.intValue() + (this.rnd.nextDouble() < this.h() * 0.5 ? 1 : 0);
               this.hold(this.mc.options.jumpKey, false);
            }
            break;
         case AIR:
            this.hold(this.mc.options.jumpKey, false);
            this.steer(p, true);
            if (this.airTicks >= this.turnAfter) {
               this.phase = AutoBridge.Phase.TURN;
               this.tellyStep(p, moving);
               return;
            }

            this.airTicks++;
            if (p.isOnGround()) {
               this.phase = AutoBridge.Phase.GROUND;
            }
            break;
         case TURN:
            this.airTicks++;
            this.hold(this.mc.options.jumpKey, p.isOnGround() && this.airTicks <= 1);
            if (this.prevPhase == AutoBridge.Phase.GROUND || Float.isNaN(this.tellyBase)) {
               this.tellyBase = this.look().yaw() + MathHelper.wrapDegrees(this.runYaw - this.look().yaw());
               this.sideAdj = 0.0F;
            }

            if (this.diagonal()) {
               this.tellyDiagonal(p);
               return;
            }

            this.tryPlace(p, 3.0, true);
            AutoBridge.Target t = this.target(p, 3.0);
            if (t != null) {
               Vec3d e = this.eyeAhead(p, 1.0);
               Vec3d d = this.runDir();
               double side = (t.aim.x - e.x) * d.z - (t.aim.z - e.z) * d.x;
               double back = Math.max(1.2, -((t.aim.x - e.x) * d.x + (t.aim.z - e.z) * d.z));
               float want = (float)MathHelper.clamp(Math.toDegrees(Math.atan2(side, back)), -20.0, 20.0);
               this.sideAdj = this.sideAdj + (want - this.sideAdj) * 0.35F;
            }

            float yawBack = this.tellyBase + 180.0F + this.sideAdj;
            this.aimYaw = yawBack;
            this.aimAbsolute = true;
            if (t == null) {
               if (this.aimPitch == null || this.aimPitch < 50.0F) {
                  this.aimPitch = 75.0F;
               }
            } else {
               double rch = p.getBlockInteractionRange() - 0.05;
               boolean still = !this.diagonal()
                  && this.aimPitch != null
                  && this.aimPitch > 40.0F
                  && this.hitsPlace(p, this.mc.world, this.eyeAhead(p, 1.0), yawBack, this.aimPitch, t.place, rch)
                  && this.hitsPlace(p, this.mc.world, p.getEyePos(), yawBack, this.aimPitch, t.place, rch);
               if (this.diagonal()
                  && this.aimPitch != null
                  && this.hitsPlace(p, this.mc.world, this.eyeAhead(p, 1.0), yawBack, this.aimPitch, t.place, rch)
                  && this.hitsPlace(p, this.mc.world, p.getEyePos(), yawBack, this.aimPitch, t.place, rch)) {
                  still = true;
               }

               if (!still) {
                  Float pitch = this.solvePitch(p, this.eyeAhead(p, 1.0), t.place, yawBack, this.look().pitch());
                  if (pitch == null) {
                     pitch = rotationTo(this.eyeAhead(p, 1.0), t.aim)[1];
                  }

                  float from = this.aimPitch != null && !(this.aimPitch < 40.0F) ? this.aimPitch : pitch;
                  this.aimPitch = from + MathHelper.clamp(pitch - from, -9.0F, 9.0F);
               }
            }

            int land = this.ticksToLand(p);
            boolean covered = this.landingCovered(p, land) && this.landingCovered(p, land + 2);
            boolean landedShort = p.isOnGround() && this.airTicks > 3 && !covered;
            this.steerInput(p, this.airInput(p, landedShort && this.aboutToLeave(p, 0.05) ? 0 : 1, land));
            this.hold(this.mc.options.sneakKey, !covered && land <= 1 && this.airTicks > 3 || landedShort);
            if (covered && land <= 6 + (this.rnd.nextDouble() < this.h() * 0.4 ? 1 : 0) || p.isOnGround() && this.airTicks > 3 && covered) {
               this.phase = AutoBridge.Phase.RETURN;
            }
            break;
         case RETURN:
            if (this.prevPhase != AutoBridge.Phase.RETURN) {
               this.returnYaw = null;
            }

            this.airTicks++;
            this.hold(this.mc.options.jumpKey, false);
            if (this.airTicks <= 1 || this.returnYaw == null) {
               this.returnYaw = (Float.isNaN(this.tellyBase) ? this.runYaw : this.tellyBase) + (float)((this.rnd.nextDouble() - 0.5) * 2.0 * this.h());
               this.returnPitch = restPitch + (float)((this.rnd.nextDouble() - 0.5) * 1.5 * this.h());
            }

            this.aimYaw = this.returnYaw;
            this.aimPitch = this.returnPitch;
            this.aimAbsolute = !Float.isNaN(this.tellyBase);
            this.tryPlace(p, 3.0, true);
            int land2 = this.ticksToLand(p);
            this.steerInput(p, this.airInput(p, 1, land2));
            boolean covered2 = this.landingCovered(p, land2) && this.landingCovered(p, land2 + 2);
            this.hold(this.mc.options.sneakKey, !covered2 && land2 <= 1);
            if (p.isOnGround()) {
               this.phase = AutoBridge.Phase.GROUND;
               this.groundTicks = 0;
            }
      }
   }

   private void steer(ClientPlayerEntity p, boolean moving) {
      GameOptions o = this.mc.options;
      if (!moving) {
         this.hold(o.forwardKey, false);
         this.hold(o.backKey, false);
         this.hold(o.leftKey, false);
         this.hold(o.rightKey, false);
      } else {
         double side = this.lateralOffset(p);
         double fix = MathHelper.clamp(-side * 1.4, -0.7, 0.7);
         double wantYaw = this.runYaw - Math.toDegrees(Math.atan(fix));
         double rel = Math.toRadians(MathHelper.wrapDegrees((float)(wantYaw - p.getYaw())));
         double f = Math.cos(rel);
         double left = -Math.sin(rel);
         this.hold(o.forwardKey, f > 0.38);
         this.hold(o.backKey, f < -0.38);
         this.hold(o.leftKey, left > 0.38);
         this.hold(o.rightKey, left < -0.38);
      }
   }

   private void steerInput(ClientPlayerEntity p, int input) {
      if (input == 1) {
         this.steer(p, true);
      } else {
         GameOptions o = this.mc.options;
         if (input == 0) {
            this.hold(o.forwardKey, false);
            this.hold(o.backKey, false);
            this.hold(o.leftKey, false);
            this.hold(o.rightKey, false);
         } else {
            double rel = Math.toRadians(MathHelper.wrapDegrees(this.runYaw + 180.0F - p.getYaw()));
            double f = Math.cos(rel);
            double left = -Math.sin(rel);
            this.hold(o.forwardKey, f > 0.38);
            this.hold(o.backKey, f < -0.38);
            this.hold(o.leftKey, left > 0.38);
            this.hold(o.rightKey, left < -0.38);
         }
      }
   }

   private double lateralOffset(ClientPlayerEntity p) {
      double rad = Math.toRadians(this.runYaw);
      double dx = -Math.sin(rad);
      double dz = Math.cos(rad);
      double ox = p.getX() - this.lineX;
      double oz = p.getZ() - this.lineZ;
      return ox * dz - oz * dx;
   }

   private Vec3d runDir() {
      double rad = Math.toRadians(this.runYaw);
      return new Vec3d(-Math.sin(rad), 0.0, Math.cos(rad));
   }

   private Float wantedDirection(ClientPlayerEntity p) {
      if (this.goal != null) {
         return this.goalYaw(p);
      } else {
         GameOptions o = this.mc.options;
         double f = (this.physical(o.forwardKey) ? 1 : 0) - (this.physical(o.backKey) ? 1 : 0);
         double s = (this.physical(o.leftKey) ? 1 : 0) - (this.physical(o.rightKey) ? 1 : 0);
         if (f == 0.0 && s == 0.0) {
            return null;
         } else {
            double rad = Math.toRadians(p.getYaw());
            double sin = Math.sin(rad);
            double cos = Math.cos(rad);
            double x = s * cos - f * sin;
            double z = f * cos + s * sin;
            return (float)Math.toDegrees(Math.atan2(-x, z));
         }
      }
   }

   private boolean anyMoveKey() {
      GameOptions o = this.mc.options;
      return this.physical(o.forwardKey) || this.physical(o.backKey) || this.physical(o.leftKey) || this.physical(o.rightKey);
   }

   private static float snap45(float yaw) {
      return Math.round(yaw / 45.0F) * 45.0F;
   }

   private boolean diagonal() {
      Vec3d d = this.runDir();
      return Math.abs(d.x) > 0.3 && Math.abs(d.z) > 0.3;
   }

   private void aimDiagonal(ClientPlayerEntity p, double ahead) {
      float back = this.runYaw + 180.0F;
      AutoBridge.Target t = this.target(p, ahead);
      if (t != null) {
         Vec3d eye = this.eyeAhead(p, 1.0);
         double reach = p.getBlockInteractionRange() - 0.05;
         if (this.aimYaw == null
            || this.aimPitch == null
            || !(Math.abs(MathHelper.wrapDegrees(this.aimYaw - back)) < 40.0F)
            || !this.hitsPlace(p, this.mc.world, eye, this.aimYaw, this.aimPitch, t.place, reach)
            || !this.hitsPlace(p, this.mc.world, p.getEyePos(), this.aimYaw, this.aimPitch, t.place, reach)) {
            if (p.getVelocity().horizontalLengthSquared() < 0.0025) {
               eye = p.getEyePos();
            }

            float[] rot = this.solveAim(p, eye, t.place, this.look().yaw(), this.look().pitch());
            if (rot == null) {
               rot = this.preAim(p, t);
            }

            if (rot == null) {
               rot = new float[]{back, 80.0F};
            }

            this.aimYaw = back + MathHelper.clamp(MathHelper.wrapDegrees(rot[0] - back), -40.0F, 40.0F);
            this.aimPitch = rot[1];
         }
      } else if (this.aimYaw == null || this.aimPitch == null) {
         this.aimYaw = back;
         this.aimPitch = 80.0F;
      }
   }

   private boolean aboutToLeave(ClientPlayerEntity p, double margin) {
      if (!p.isOnGround()) {
         return false;
      } else {
         Vec3d dir = this.runDir();
         Vec3d v = p.getVelocity();
         double speed = Math.max(0.0, v.x * dir.x + v.z * dir.z);
         boolean diagonal = Math.abs(dir.x) > 0.3 && Math.abs(dir.z) > 0.3;
         double ahead = -(diagonal ? 0.42 : 0.3) + speed * 1.6 + 0.06 + margin;
         return !this.solidAt(p.getX() + dir.x * ahead, p.getZ() + dir.z * ahead);
      }
   }

   private boolean supportedAt(double x, double z) {
      for (double ox : new double[]{-0.299, 0.299}) {
         for (double oz : new double[]{-0.299, 0.299}) {
            if (this.solidAt(x + ox, z + oz)) {
               return true;
            }
         }
      }

      return false;
   }

   private BlockPos supportBlock(ClientPlayerEntity p, int lvl) {
      BlockPos c = BlockPos.ofFloored(p.getX(), lvl, p.getZ());
      if (!this.mc.world.getBlockState(c).isReplaceable()) {
         return c;
      } else {
         BlockPos best = c;
         double bd = Double.MAX_VALUE;

         for (double ox : new double[]{-0.299, 0.299}) {
            for (double oz : new double[]{-0.299, 0.299}) {
               BlockPos b = BlockPos.ofFloored(p.getX() + ox, lvl, p.getZ() + oz);
               if (!this.mc.world.getBlockState(b).isReplaceable()) {
                  double d = Math.hypot(b.getX() + 0.5 - p.getX(), b.getZ() + 0.5 - p.getZ());
                  if (d < bd) {
                     bd = d;
                     best = b;
                  }
               }
            }
         }

         return best;
      }
   }

   private boolean gapAhead(ClientPlayerEntity p, float yaw, double dist) {
      double rad = Math.toRadians(yaw);
      double dx = -Math.sin(rad);
      double dz = Math.cos(rad);
      int lvl = p.isOnGround() ? standLevel(p) : this.bridgeY;

      for (double a = 0.0; a <= dist; a += 0.25) {
         BlockPos pos = BlockPos.ofFloored(p.getX() + dx * a, lvl, p.getZ() + dz * a);
         if (this.mc.world.getBlockState(pos).isReplaceable()) {
            return true;
         }
      }

      return false;
   }

   private boolean blockedAhead(ClientPlayerEntity p) {
      Vec3d d = this.runDir();
      Box box = p.getBoundingBox().offset(d.x * 0.6, 0.05, d.z * 0.6);
      return !this.mc.world.isSpaceEmpty(p, box);
   }

   private void pollTargetKey(ClientPlayerEntity p) {
      int code = this.targetKey.code;
      boolean down = this.mc.currentScreen == null && code >= 0 && InputUtil.isKeyPressed(this.mc.getWindow(), code);
      if (down && !this.targetKeyDown) {
         if (this.goal != null) {
            this.goal = null;
            p.sendMessage(Text.literal("§dAuto Bridge §7target cleared"), true);
         } else {
            HitResult r = p.raycast(256.0, 1.0F, false);
            Vec3d at = r.getType() == HitResult.Type.BLOCK
               ? Vec3d.ofCenter(((BlockHitResult)r).getBlockPos())
               : p.getEyePos().add(p.getRotationVec(1.0F).multiply(64.0));
            this.goal = BlockPos.ofFloored(at);
            int dist = (int)Math.sqrt(p.squaredDistanceTo(Vec3d.ofCenter(this.goal)));
            p.sendMessage(
               Text.literal(
                  "§dAuto Bridge §7target set: §f"
                     + this.goal.getX()
                     + " "
                     + this.goal.getY()
                     + " "
                     + this.goal.getZ()
                     + " §7("
                     + dist
                     + " blocks). Hold the activation key to go."
               ),
               true
            );
         }
      }

      this.targetKeyDown = down;
   }

   private float goalYaw(ClientPlayerEntity p) {
      double dx = this.goal.getX() + 0.5 - p.getX();
      double dz = this.goal.getZ() + 0.5 - p.getZ();
      double ax = Math.abs(dx);
      double az = Math.abs(dz);
      double x = 0.0;
      double z = 0.0;
      boolean onX = Math.abs(MathHelper.wrapDegrees(this.runYaw - 90.0F)) < 1.0F || Math.abs(MathHelper.wrapDegrees(this.runYaw + 90.0F)) < 1.0F;
      if (this.active && onX && ax > 0.45) {
         x = Math.signum(dx);
      } else if (this.active && !onX && az > 0.45) {
         z = Math.signum(dz);
      } else if (ax >= az && ax > 0.45) {
         x = Math.signum(dx);
      } else if (az > 0.45) {
         z = Math.signum(dz);
      } else {
         x = Math.signum(dx);
      }

      return (float)Math.toDegrees(Math.atan2(-x, z));
   }

   private void followGoal(ClientPlayerEntity p) {
      if (this.goal != null && p.isOnGround()) {
         float want = snap45(this.goalYaw(p));
         if (Math.abs(MathHelper.wrapDegrees(want - this.runYaw)) > 1.0F) {
            this.runYaw = want;
            this.phase = AutoBridge.Phase.GROUND;
            this.groundTicks = 10;
            BlockPos under = this.supportBlock(p, this.bridgeY);
            this.lineX = under.getX() + 0.5;
            this.lineZ = under.getZ() + 0.5;
         }
      }
   }

   private double legRemaining(ClientPlayerEntity p) {
      Vec3d d = this.runDir();
      return (this.goal.getX() + 0.5 - p.getX()) * d.x + (this.goal.getZ() + 0.5 - p.getZ()) * d.z;
   }

   private double goalDistance(ClientPlayerEntity p) {
      return Math.hypot(this.goal.getX() + 0.5 - p.getX(), this.goal.getZ() + 0.5 - p.getZ());
   }

   private boolean reachedGoal(ClientPlayerEntity p) {
      double dx = this.goal.getX() + 0.5 - p.getX();
      double dz = this.goal.getZ() + 0.5 - p.getZ();
      return dx * dx + dz * dz < 0.36;
   }

   @Override
   public void onFrame(float dt) {
      this.framesSeen++;
      if (!this.silent.value) {
         this.frameStep(dt);
      }
   }

   private void frameStep(float dt) {
      ClientPlayerEntity p = this.mc.player;
      if (this.active && p != null && !(dt <= 0.0F)) {
         if (this.mode.is("Telly")
            && this.phase == AutoBridge.Phase.TURN
            && !Float.isNaN(this.lastTurnPitch)
            && Math.abs(MathHelper.wrapDegrees(this.look().yaw() - (this.runYaw + 180.0F))) < 30.0F) {
            tellyPitchTravel = tellyPitchTravel + Math.abs(this.look().pitch() - this.lastTurnPitch);
         }

         this.lastTurnPitch = this.look().pitch();
         if (!this.mode.is("Telly")
            && this.aimYaw != null
            && !Float.isNaN(this.lastYawStat)
            && Math.abs(MathHelper.wrapDegrees(this.look().yaw() - this.aimYaw)) < 0.5F
            && Math.abs(this.look().pitch() - this.aimPitch) < 0.5F) {
            heldMotion = heldMotion
               + (Math.abs(MathHelper.wrapDegrees(this.look().yaw() - this.lastYawStat)) + Math.abs(this.look().pitch() - this.lastPitchStat));
            heldTicks++;
         }

         this.lastYawStat = this.look().yaw();
         this.lastPitchStat = this.look().pitch();
         if (this.mc.currentScreen == null || this.silent.value) {
            this.hand.look = HumanAim.CAMERA;
            this.hand.humanize = this.h();
            double base = 0.8 + 1.6 * this.turnSpeed.value / 100.0;
            this.hand.speed = this.mode.is("Telly") && this.phase != AutoBridge.Phase.GROUND ? base * 1.5 : base;
            this.hand.minDuration = (this.mode.is("God") || this.climbing) && !this.diagonal() ? this.aimMinDur : 0.0;
            if (this.aimYaw != null) {
               this.hand.aim(this.aimYaw, this.aimPitch, this.aimAbsolute && this.mode.is("Telly"));
            }

            this.hand.update(dt);
         }
      }
   }

   private HumanAim.Look look() {
      return HumanAim.CAMERA;
   }

   private void beginSilent(ClientPlayerEntity p) {
      if (!this.swapped) {
         this.camYaw = p.getYaw();
         this.camPitch = p.getPitch();
         p.setYaw(this.server.yaw);
         p.setPitch(this.server.pitch);
         this.swapped = true;
      }
   }

   private void endSilent() {
      ClientPlayerEntity p = this.mc.player;
      if (this.swapped && p != null) {
         this.server.yaw = p.getYaw();
         this.server.pitch = p.getPitch();
         p.setYaw(this.camYaw);
         p.setPitch(this.camPitch);
         p.lastYaw = this.camYaw;
         p.lastPitch = this.camPitch;
         this.swapped = false;
      } else {
         this.swapped = false;
      }
   }

   private AutoBridge.Target target(ClientPlayerEntity p, double ahead) {
      ClientWorld w = this.mc.world;
      Vec3d along = this.runDir();
      double side = this.lateralOffset(p);
      double rad = Math.toRadians(this.runYaw);
      double baseX = p.getX() - side * Math.cos(rad);
      double baseZ = p.getZ() - side * Math.sin(rad);

      for (double d = -1.25; d <= ahead; d += 0.25) {
         BlockPos under = BlockPos.ofFloored(baseX + along.x * d, this.bridgeY, baseZ + along.z * d);
         if (this.replaceable(w, under)) {
            AutoBridge.Target t = this.supported(w, under);
            if (t != null) {
               return t;
            }

            AutoBridge.Target best = null;
            double bestOff = Double.MAX_VALUE;

            for (Direction s : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
               BlockPos c = under.offset(s);
               if (this.replaceable(w, c)) {
                  AutoBridge.Target ct = this.supported(w, c);
                  if (ct != null) {
                     double cx = c.getX() + 0.5 - this.lineX;
                     double cz = c.getZ() + 0.5 - this.lineZ;
                     double off = Math.abs(cx * along.z - cz * along.x);
                     if (off < bestOff) {
                        bestOff = off;
                        best = ct;
                     }
                  }
               }
            }

            return best;
         }
      }

      return null;
   }

   private AutoBridge.Target supported(ClientWorld w, BlockPos place) {
      for (Direction s : new Direction[]{
         Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN
      }) {
         BlockPos sp = place.offset(s);
         if (!this.replaceable(w, sp)) {
            Direction face = s.getOpposite();
            Vec3d c = Vec3d.ofCenter(sp).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5 + 0.12, face.getOffsetZ() * 0.5);
            return new AutoBridge.Target(place, c);
         }
      }

      return null;
   }

   private float[] solveAim(ClientPlayerEntity p, Vec3d eye, BlockPos place, float curYaw, float curPitch) {
      ClientWorld w = this.mc.world;
      double reach = p.getBlockInteractionRange() - 0.05;
      float[] best = null;
      double bestCost = Double.MAX_VALUE;
      double[] grid = new double[]{-0.4, -0.27, -0.13, 0.0, 0.13, 0.27, 0.4};
      float prefer = this.runYaw + 180.0F;

      for (Direction s : new Direction[]{
         Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN
      }) {
         BlockPos sp = place.offset(s);
         if (!w.getBlockState(sp).isReplaceable()) {
            Direction face = s.getOpposite();
            Vec3d n = new Vec3d(face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
            Vec3d c = Vec3d.ofCenter(sp).add(n.multiply(0.5));
            if (!(eye.subtract(c).dotProduct(n) <= 0.01)) {
               Vec3d u = face.getAxis() == Axis.X ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(1.0, 0.0, 0.0);
               Vec3d v = face.getAxis() == Axis.Y ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(0.0, 1.0, 0.0);

               for (double a : grid) {
                  for (double b : grid) {
                     Vec3d pt = c.add(u.multiply(a)).add(v.multiply(b));
                     if (!(eye.distanceTo(pt) > reach)) {
                        float[] rot = rotationTo(eye, pt);
                        Vec3d dir = Vec3d.fromPolar(rot[1], rot[0]);
                        BlockHitResult hit = w.raycast(
                           new RaycastContext(eye, eye.add(dir.multiply(reach + 0.5)), ShapeType.OUTLINE, FluidHandling.NONE, p)
                        );
                        if (hit.getType() == HitResult.Type.BLOCK
                           && hit.getBlockPos().equals(sp)
                           && hit.getSide() == face
                           && !(eye.distanceTo(hit.getPos()) > reach)) {
                           double cost = Math.abs(MathHelper.wrapDegrees(rot[0] - curYaw)) * 0.5
                              + Math.abs(rot[1] - curPitch)
                              + Math.abs(MathHelper.wrapDegrees(rot[0] - prefer)) * 1.5
                              + (Math.abs(a) + Math.abs(b)) * 2.0
                              + (s == Direction.DOWN ? 8 : 0);
                           if (cost < bestCost) {
                              bestCost = cost;
                              best = new float[]{curYaw + MathHelper.wrapDegrees(rot[0] - curYaw), rot[1]};
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private Float solvePitch(ClientPlayerEntity p, Vec3d eye, BlockPos place, float yaw, float cur) {
      ClientWorld w = this.mc.world;
      double reach = p.getBlockInteractionRange() - 0.05;
      Float best = null;
      double bestCost = Double.MAX_VALUE;

      for (float pitch = 20.0F; pitch <= 89.9F; pitch += 0.25F) {
         Vec3d dir = Vec3d.fromPolar(pitch, yaw);
         BlockHitResult hit = w.raycast(new RaycastContext(eye, eye.add(dir.multiply(reach)), ShapeType.OUTLINE, FluidHandling.NONE, p));
         if (hit.getType() == HitResult.Type.BLOCK
            && hit.getSide() != Direction.UP
            && hit.getBlockPos().offset(hit.getSide()).equals(place)) {
            double cost = Math.abs(pitch - cur);
            if (cost < bestCost) {
               bestCost = cost;
               best = pitch;
            }
         }
      }

      if (best != null) {
         float lo = best;
         float hi = best;

         while (lo - 0.25F >= 20.0F && this.hitsPlace(p, w, eye, yaw, lo - 0.25F, place, reach)) {
            lo -= 0.25F;
         }

         while (hi + 0.25F <= 89.9F && this.hitsPlace(p, w, eye, yaw, hi + 0.25F, place, reach)) {
            hi += 0.25F;
         }

         best = (lo + hi) / 2.0F;
      }

      return best;
   }

   private boolean hitsPlace(ClientPlayerEntity p, ClientWorld w, Vec3d eye, float yaw, float pitch, BlockPos place, double reach) {
      Vec3d dir = Vec3d.fromPolar(pitch, yaw);
      BlockHitResult hit = w.raycast(new RaycastContext(eye, eye.add(dir.multiply(reach)), ShapeType.OUTLINE, FluidHandling.NONE, p));
      return hit.getType() == HitResult.Type.BLOCK
         && hit.getSide() != Direction.UP
         && hit.getBlockPos().offset(hit.getSide()).equals(place);
   }

   private float[] preAim(ClientPlayerEntity p, AutoBridge.Target t) {
      Vec3d d = this.runDir();
      Vec3d eye = p.getEyePos();
      Vec3d c = Vec3d.ofCenter(t.place);
      double faceAlong = (c.x - d.x * 0.5 - eye.x) * d.x
         + (c.z - d.z * 0.5 - eye.z) * d.z;
      double move = faceAlong + 0.12;
      Vec3d futureEye = eye.add(d.multiply(Math.max(0.0, move)));
      float[] rot = this.solveAim(p, futureEye, t.place, this.look().yaw(), this.look().pitch());
      return rot != null ? rot : rotationTo(futureEye, t.aim);
   }

   private boolean tryPlace(ClientPlayerEntity p, double ahead, boolean urgent) {
      return this.tryPlace(p, ahead, urgent, true);
   }

   private boolean tryPlace(ClientPlayerEntity p, double ahead, boolean urgent, boolean allowNudge) {
      BlockHitResult hit = this.validHit(p, ahead);
      if (hit == null) {
         if (!allowNudge) {
            return false;
         }

         AutoBridge.Target t = this.target(p, ahead);
         if (t == null) {
            return false;
         }

         float[] rot;
         if ((this.mode.is("God") || this.mode.is("Speed")) && !this.diagonal()) {
            Float pitch = this.solvePitch(p, p.getEyePos(), t.place, this.look().yaw(), this.look().pitch());
            rot = pitch == null ? null : new float[]{this.look().yaw(), pitch};
         } else {
            rot = this.solveAim(p, p.getEyePos(), t.place, this.look().yaw(), this.look().pitch());
         }

         if (rot == null) {
            return false;
         }

         double off = Math.abs(MathHelper.wrapDegrees(rot[0] - this.look().yaw())) + Math.abs(rot[1] - this.look().pitch());
         double maxOff = this.diagonal() ? 6.0 : (this.mode.is("God") ? 0.7 : 2.5);
         if (off > maxOff) {
            return false;
         }

         nudges++;
         nudgeDeg += off;
         this.hand.nudge(this.look().yaw(), rot[1]);
         hit = this.validHit(p, ahead);
         if (hit == null) {
            return false;
         }
      }

      return this.click(hit, urgent);
   }

   private BlockHitResult validHit(ClientPlayerEntity p, double ahead) {
      Vec3d eye = p.getEyePos();
      double reach = p.getBlockInteractionRange();
      Vec3d dir = Vec3d.fromPolar(this.look().pitch(), this.look().yaw());
      BlockHitResult hit = this.mc
         .world
         .raycast(new RaycastContext(eye, eye.add(dir.multiply(reach)), ShapeType.OUTLINE, FluidHandling.NONE, p));
      if (hit.getType() != HitResult.Type.BLOCK) {
         return null;
      } else {
         Direction side = hit.getSide();
         if (side == Direction.UP) {
            return null;
         } else {
            BlockPos place = hit.getBlockPos().offset(side);
            if (place.getY() == this.bridgeY && this.mc.world.getBlockState(place).isReplaceable() && !this.pending.containsKey(place)) {
               Vec3d d = this.runDir();
               double cx = place.getX() + 0.5 - this.lineX;
               double cz = place.getZ() + 0.5 - this.lineZ;
               double sideOff = Math.abs(cx * d.z - cz * d.x);
               boolean diagonal = Math.abs(d.x) > 0.3 && Math.abs(d.z) > 0.3;
               if (sideOff > (diagonal ? 0.9 : 0.75)) {
                  return null;
               } else {
                  double px = place.getX() + 0.5 - p.getX();
                  double pz = place.getZ() + 0.5 - p.getZ();
                  double along = px * d.x + pz * d.z;
                  if (!(along > ahead + 0.75) && !(along < -3.0)) {
                     return p.getBoundingBox().intersects(new Box(place)) ? null : hit;
                  } else {
                     return null;
                  }
               }
            } else {
               return null;
            }
         }
      }
   }

   private boolean click(BlockHitResult hit, boolean urgent) {
      BlockPos place = hit.getBlockPos().offset(hit.getSide());
      if (place.equals(this.lastClickPos) && this.tick - this.lastClickTick < 4L) {
         return true;
      } else {
         boolean burst = this.mode.is("Telly") && this.phase != AutoBridge.Phase.GROUND;
         if (burst) {
            if (this.tick - this.lastClickTick < 1L) {
               return false;
            }
         } else if (this.tick < this.nextClickTick && (!urgent || this.tick - this.lastClickTick < (this.diagonal() ? 1 : 2))) {
            return false;
         }

         Hand hand = isBridgeBlock(this.mc.player.getMainHandStack()) ? Hand.MAIN_HAND : Hand.OFF_HAND;
         ActionResult r = this.mc.interactionManager.interactBlock(this.mc.player, hand, hit);
         boolean ok = r instanceof Success;
         if (r instanceof Success sx && sx.swingSource() == SwingSource.CLIENT) {
            this.mc.player.swingHand(hand);
         }

         if (debug) {
            GModule.LOGGER.info("[ab] click -> {} {}", place.toShortString(), ok ? "placed" : "FAILED " + r);
         }

         if (!ok) {
            return false;
         } else {
            this.lastClickPos = place;
            this.lastClickTick = this.tick;
            this.pending.put(place, this.tick);
            this.pending.values().removeIf(t -> this.tick - t > 3L);
            double interval = 20.0 / this.cps.value;
            interval *= 1.0 + this.h() * (this.rnd.nextGaussian() * 0.18);
            interval = Math.max(1.0, interval);
            this.clickCarry += interval;
            long whole = (long)this.clickCarry;
            this.clickCarry -= whole;
            this.nextClickTick = this.tick + Math.max(1L, whole);
            return true;
         }
      }
   }

   private double h() {
      return this.humanize.value / 100.0;
   }

   private static int standLevel(ClientPlayerEntity p) {
      return MathHelper.floor(p.getY() - 0.001);
   }

   private boolean replaceable(ClientWorld w, BlockPos pos) {
      Long at = this.pending.get(pos);
      return at != null && this.tick - at <= 3L ? false : w.getBlockState(pos).isReplaceable();
   }

   private boolean solidAt(double x, double z) {
      BlockPos pos = BlockPos.ofFloored(x, this.bridgeY, z);
      BlockState s = this.mc.world.getBlockState(pos);
      return !s.isReplaceable() && !s.getCollisionShape(this.mc.world, pos).isEmpty();
   }

   private Vec3d eyeAhead(ClientPlayerEntity p, double ticks) {
      Vec3d v = p.getVelocity();
      return p.getEyePos().add(v.x * ticks, p.isOnGround() ? 0.0 : v.y * ticks, v.z * ticks);
   }

   private static float[] rotationTo(Vec3d eye, Vec3d target) {
      Vec3d d = target.subtract(eye);
      double hd = Math.sqrt(d.x * d.x + d.z * d.z);
      float yaw = (float)Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(d.y, hd)));
      return new float[]{yaw, MathHelper.clamp(pitch, -90.0F, 90.0F)};
   }

   private boolean landingCovered(ClientPlayerEntity p, int ticks) {
      Vec3d v = p.getVelocity();
      return this.supportedAt(p.getX() + v.x * ticks * 0.98, p.getZ() + v.z * ticks * 0.98);
   }

   private void tellyDiagonal(ClientPlayerEntity p) {
      this.aimYaw = this.tellyBase + 180.0F;
      this.aimAbsolute = true;
      boolean placed = this.tryPlace(p, 3.0, true, false);
      this.diagonalPitch(p, placed);
      int land = this.ticksToLand(p);
      boolean covered = this.landingCovered(p, land) && this.landingCovered(p, land + 2);
      boolean landedShort = p.isOnGround() && this.airTicks > 3 && !covered;
      this.steerInput(p, this.airInput(p, landedShort && this.aboutToLeave(p, 0.05) ? 0 : 1, land));
      this.hold(this.mc.options.sneakKey, !covered && land <= 1 && this.airTicks > 3 || landedShort);
      if (p.isOnGround() && this.airTicks > 3 && covered) {
         this.phase = AutoBridge.Phase.RETURN;
      }
   }

   private boolean diagonalPitch(ClientPlayerEntity p, boolean placed) {
      Vec3d eye = this.eyeAhead(p, 1.0);
      float cur = this.aimPitch == null ? this.look().pitch() : this.aimPitch;
      if (!placed && this.lineHit(p, eye, this.aimYaw, cur)) {
         return true;
      } else {
         Float best = null;

         for (float pt = 50.0F; pt <= 89.9F; pt += 0.25F) {
            if (this.lineHit(p, eye, this.aimYaw, pt)) {
               float hi = pt;

               while (hi + 0.25F <= 89.9F && this.lineHit(p, eye, this.aimYaw, hi + 0.25F)) {
                  hi += 0.25F;
               }

               float mid = (pt + hi) / 2.0F;
               if (best == null || Math.abs(mid - cur) < Math.abs(best - cur)) {
                  best = mid;
               }

               pt = hi;
            }
         }

         boolean found = best != null;
         if (best == null) {
            double h = eye.y - (this.bridgeY + 1);
            best = (float)Math.toDegrees(Math.atan2(h + 0.4, 0.6));
         }

         this.aimPitch = MathHelper.clamp(cur + MathHelper.clamp(best - cur, -7.0F, 7.0F), 50.0F, 89.9F);
         return found;
      }
   }

   private boolean stepSafe(ClientPlayerEntity p, int input) {
      Vec3d v = p.getVelocity();
      Vec3d d = this.runDir();
      double push = MathHelper.clamp(this.godPush, 0.06, 0.2);
      double vx = v.x + d.x * push * input;
      double vz = v.z + d.z * push * input;
      double x1 = p.getX() + vx;
      double z1 = p.getZ() + vz;
      if (!this.footprintSupported(x1, z1, this.bridgeY)) {
         return false;
      } else {
         double x2 = x1 + vx * 0.546 - d.x * push;
         double z2 = z1 + vz * 0.546 - d.z * push;
         return this.footprintSupported(x2, z2, this.bridgeY) || this.footprintSupported(x1 + vx * 0.546, z1 + vz * 0.546, this.bridgeY);
      }
   }

   private boolean stepSafeScaled(ClientPlayerEntity p, int input, double scale) {
      Vec3d v = p.getVelocity();
      Vec3d d = this.runDir();
      double push = MathHelper.clamp(this.godPush, 0.06, 0.2);
      double vx = (v.x + d.x * push * input) * scale;
      double vz = (v.z + d.z * push * input) * scale;
      return this.footprintSupported(p.getX() + vx, p.getZ() + vz, this.bridgeY)
         && this.footprintSupported(p.getX() + vx * 1.546, p.getZ() + vz * 1.546, this.bridgeY);
   }

   private boolean lineHit(ClientPlayerEntity p, Vec3d eye, float yaw, float pitch) {
      double reach = p.getBlockInteractionRange() - 0.05;
      BlockHitResult hit = this.mc
         .world
         .raycast(
            new RaycastContext(eye, eye.add(Vec3d.fromPolar(pitch, yaw).multiply(reach)), ShapeType.OUTLINE, FluidHandling.NONE, p)
         );
      if (hit.getType() == HitResult.Type.BLOCK && hit.getSide() != Direction.UP) {
         BlockPos place = hit.getBlockPos().offset(hit.getSide());
         if (place.getY() == this.bridgeY && this.replaceable(this.mc.world, place)) {
            Vec3d d = this.runDir();
            double cx = place.getX() + 0.5 - this.lineX;
            double cz = place.getZ() + 0.5 - this.lineZ;
            if (Math.abs(cx * d.z - cz * d.x) > 0.9) {
               return false;
            } else {
               Vec3d at = eye.subtract(0.0, p.getStandingEyeHeight(), 0.0);
               return !new Box(at.x - 0.3, at.y, at.z - 0.3, at.x + 0.3, at.y + 1.8, at.z + 0.3)
                  .intersects(new Box(place));
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private int airInput(ClientPlayerEntity p, int input, int land) {
      if (input != 1 || !this.diagonal() || p.isOnGround() || p.getVelocity().y >= 0.0) {
         return input;
      } else if (this.landsOn(p, land, 1)) {
         return 1;
      } else {
         tellyBrakes++;
         return this.landsOn(p, land, 0) ? 0 : -1;
      }
   }

   private boolean landsOn(ClientPlayerEntity p, int ticks, int input) {
      Vec3d d = this.runDir();
      Vec3d v = p.getVelocity();
      double x = p.getX();
      double z = p.getZ();
      double vx = v.x;
      double vz = v.z;
      double acc = 0.026 * input;

      for (int i = 0; i < Math.max(1, ticks); i++) {
         vx += d.x * acc;
         vz += d.z * acc;
         x += vx;
         z += vz;
         vx *= 0.91;
         vz *= 0.91;
      }

      return this.supportedAt(x, z);
   }

   private int ticksToLand(ClientPlayerEntity p) {
      double y = p.getY();
      double vy = p.getVelocity().y;
      double floor = this.bridgeY + 1;

      for (int i = 0; i < 40; i++) {
         if (y <= floor && vy <= 0.0) {
            return i;
         }

         y += vy;
         vy = (vy - 0.08) * 0.98;
      }

      return 40;
   }

   private boolean hasBlocks(ClientPlayerEntity p) {
      return isBridgeBlock(p.getMainHandStack()) || isBridgeBlock(p.getOffHandStack());
   }

   private static boolean isBridgeBlock(ItemStack s) {
      if (!s.isEmpty() && s.getItem() instanceof BlockItem bi) {
         BlockState st = bi.getBlock().getDefaultState();
         return !st.isAir() && st.isOpaque() && !st.hasBlockEntity() && !st.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).isEmpty();
      } else {
         return false;
      }
   }

   private void pickBlocks(ClientPlayerEntity p) {
      int best = -1;
      int count = 0;

      for (int i = 0; i < 9; i++) {
         ItemStack s = p.getInventory().getStack(i);
         if (isBridgeBlock(s) && s.getCount() > count) {
            best = i;
            count = s.getCount();
         }
      }

      if (best >= 0 && best != p.getInventory().getSelectedSlot()) {
         p.getInventory().setSelectedSlot(best);
         this.switchCooldown = 3 + this.rnd.nextInt(2);
      }
   }

   private boolean activationHeld() {
      if (forceActive) {
         return true;
      } else {
         int code = this.activation.code;
         long win = this.mc.getWindow().getHandle();
         return code <= -100 ? GLFW.glfwGetMouseButton(win, -100 - code) == 1 : code >= 0 && InputUtil.isKeyPressed(this.mc.getWindow(), code);
      }
   }

   private boolean physical(KeyBinding k) {
      if (demoHeld.contains(k)) {
         return true;
      } else {
         Key key = KeyBindingHelper.getBoundKeyOf(k);
         if (key != null && key.getCode() >= 0) {
            long win = this.mc.getWindow().getHandle();
            if (key.getCategory() == Type.MOUSE) {
               return GLFW.glfwGetMouseButton(win, key.getCode()) == 1;
            } else {
               return key.getCategory() == Type.KEYSYM ? InputUtil.isKeyPressed(this.mc.getWindow(), key.getCode()) : false;
            }
         } else {
            return false;
         }
      }
   }

   private static boolean isSticky(KeyBinding k) {
      return k instanceof StickyKeyBinding;
   }

   private void hold(KeyBinding k, boolean down) {
      GoobaaKeyAccessor a = (GoobaaKeyAccessor)k;
      this.saved.putIfAbsent(k, a.goobaa$pressed());
      InputControl.take(k);
      a.goobaa$setPressed(down);
   }

   private void log(ClientPlayerEntity p) {
      Vec3d dir = Vec3d.fromPolar(this.look().pitch(), this.look().yaw());
      Vec3d eye = p.getEyePos();
      BlockHitResult r = this.mc
         .world
         .raycast(new RaycastContext(eye, eye.add(dir.multiply(p.getBlockInteractionRange())), ShapeType.OUTLINE, FluidHandling.NONE, p));
      String hs = r.getType() == HitResult.Type.BLOCK ? r.getBlockPos().toShortString() + " " + r.getSide() : "-";
      GModule.LOGGER
         .info(
            "[ab] t{} {} pos {} {} {} g={} v {} {} {} look {} {} cam {} {} crouch={} hit {} by={}",
            new Object[]{
               this.tick,
               this.mode.is("Telly") ? this.phase : this.mode.get(),
               f(p.getX()),
               f(p.getY()),
               f(p.getZ()),
               p.isOnGround(),
               f(p.getVelocity().x),
               f(p.getVelocity().y),
               f(p.getVelocity().z),
               f(this.look().yaw()),
               f(this.look().pitch()),
               f(this.swapped ? this.camYaw : p.getYaw()),
               f(this.swapped ? this.camPitch : p.getPitch()),
               this.crouching,
               hs,
               this.bridgeY
            }
         );
   }

   private static String f(double v) {
      return String.format(Locale.ROOT, "%.2f", v);
   }

   public boolean isBridging() {
      return this.active;
   }

   public void testMode(String m) {
      for (int i = 0; i < this.mode.modes.length; i++) {
         if (this.mode.modes[i].equals(m)) {
            this.mode.index = i;
         }
      }
   }

   public void testSilent(boolean on) {
      this.silent.value = on;
   }

   public void testGoal(BlockPos g) {
      this.goal = g;
   }

   private static enum Phase {
      GROUND,
      AIR,
      TURN,
      RETURN;
   }

   private record Target(BlockPos place, Vec3d aim) {
   }
}
