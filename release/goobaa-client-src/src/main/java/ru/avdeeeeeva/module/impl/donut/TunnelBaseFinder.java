package ru.avdeeeeeva.module.impl.donut;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.FallingBlock;
import net.minecraft.util.math.Direction;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnchantingTableBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.FurnaceBlockEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.hit.HitResult.Type;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.module.api.settings.impl.BlockListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.module.impl.display.hud.DiscordProfile;
import ru.avdeeeeeva.module.impl.render.BlockEsp;

@ModuleInfo(
   name = "Tunnel Base Finder",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Digs a tunnel in the way you're facing, avoids lava and caves, and stops when it finds a base.",
   hidden = true
)
@Environment(EnvType.CLIENT)
public class TunnelBaseFinder extends Module {
   public final ModeSetting tool = new ModeSetting(this, "Tool", "Pickaxe", "Drill");
   public final BooleanSetting avoidCaves = new BooleanSetting(this, "Avoid Caves", true);
   public final ModeSetting digTo = new ModeSetting(this, "Dig To", "Straight", "Sus Chunk V2", "Sus Chunks");
   public final ModeSetting detect = new ModeSetting(this, "Detect", "Storage", "Block ESP", "Both");
   public final BooleanSetting belowZero = new BooleanSetting(this, "Below Y=0", true);
   public final SliderSetting minimumStorage = new SliderSetting(this, "Minimum Storage", 100.0F, 1.0F, 500.0F, 1.0F);
   public final BooleanSetting spawners = new BooleanSetting(this, "Spawners", true);
   public final BooleanSetting logout = new BooleanSetting(this, "Log Out On Find", true);
   public final BooleanSetting logoutPlayer = new BooleanSetting(this, "Log Out On Player", true);
   public final BooleanSetting totemCheck = new BooleanSetting(this, "Totem Check", true);
   public final SliderSetting totemCheckTime = new SliderSetting(this, "Totem Check Time", 20.0F, 1.0F, 120.0F, 1.0F);
   public final BooleanSetting autoMend = new BooleanSetting(this, "Auto XP", false);
   public final SliderSetting xpSlot = new SliderSetting(this, "XP Bottle Slot", 9.0F, 1.0F, 9.0F, 1.0F);
   public final BooleanSetting autoBuyXp = new BooleanSetting(this, "Auto Buy XP", true);
   public final SliderSetting xpStacks = new SliderSetting(this, "XP Stacks To Buy", 4.0F, 1.0F, 16.0F, 1.0F);
   public final StringSetting webhook = new StringSetting(this, "Webhook URL", "");
   public final StringSetting pingId = new StringSetting(this, "Discord ID", "");
   private static final int SCAN_TICKS = 10;
   private static final int SPAWNER_SCANS = 3;
   private static final int DETOUR_BLOCKS = 6;
   private static final float LOOK_DOWN = 9.0F;
   private static final float DRILL_PITCH = 8.0F;
   private static final int DRILL_LEFTOVER_TICKS = 30;
   private static final int DRILL_SETTLE_TICKS = 14;
   private static final int HOP_LOOP = 4;
   private final Random random = new Random();
   private Direction mainDirection = Direction.NORTH;
   private Direction direction = Direction.NORTH;
   private String status = "Stopped";
   private int blocksDug;
   private int storageSeen;
   private int detour;
   private int wait;
   private int spawnerScans;
   private int scanIn;
   private int missingTotem;
   private boolean mending;
   private boolean buying;
   private boolean buyFailed;
   private int buyTimer;
   private int buyTries;
   private int buyClicks;
   private int orbWait;
   private int stuckTicks;
   private float turnFrom;
   private float turnBy;
   private float turnPitch;
   private float turnOver;
   private float turnArc;
   private float turnSkew = 1.0F;
   private float turnWobble;
   private float turnPhase;
   private float lastTurnSpan = -9.0F;
   private int turnPause;
   private float turnLength;
   private int turnTick;
   private int hopIn = -1;
   private int hopTicks;
   private int stillTicks;
   private int leftoverTicks;
   private int headOpenTicks;
   private boolean hopping;
   private static TunnelBaseFinder active;
   private float viewFromYaw;
   private float viewFromPitch;
   private float viewToYaw;
   private float viewToPitch;
   private long viewStart;
   private boolean viewMoving;
   private Boolean pauseWas;
   private Vec3d hopAim;
   private int hopFloor;
   private BlockPos hopSpot;
   private int hopCount;
   private int nudgeIn;
   private int steerIn;
   private float nudgeYaw;
   private float nudgePitch;
   private ChunkPos goal;
   private final Set<ChunkPos> visited = new HashSet<>();
   private int mendingSlot;
   private BlockPos digging;
   private BlockPos lastFeet;
   private float turnSpeed = 1.0F;
   private float wander;

   public List<Setting<?>> quickSettings() {
      return List.of(
         this.tool,
         this.digTo,
         this.detect,
         this.avoidCaves,
         this.belowZero,
         this.minimumStorage,
         this.spawners,
         this.logout,
         this.logoutPlayer,
         this.totemCheck,
         this.totemCheckTime,
         this.autoMend,
         this.xpSlot,
         this.autoBuyXp,
         this.xpStacks,
         this.webhook,
         this.pingId
      );
   }

   public TunnelBaseFinder() {
      active = this;
   }

   public List<String> storageBlocks() {
      return List.of("Chest", "Trapped Chest", "Ender Chest", "Shulker Box", "Furnace", "Barrel", "Enchanting Table");
   }

   public List<String> espBlocks() {
      BlockEsp esp = BlockEsp.getInstance();
      return esp == null ? List.of() : esp.blocks.getIds().stream().map(id -> {
         StringBuilder name = new StringBuilder();

         for (String word : BlockListSetting.shortName(id).split("_")) {
            if (!word.isEmpty()) {
               if (!name.isEmpty()) {
                  name.append(' ');
               }

               name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
         }

         return name.toString();
      }).toList();
   }

   public String status() {
      return this.isEnabled() ? this.status + " · " + this.blocksDug + " dug · " + this.storageSeen + " storage" : "Stopped";
   }

   @Override
   protected void onEnable() {
      if (mc.player == null) {
         this.setEnabled(false, false);
      } else {
         if (this.pauseWas == null) {
            this.pauseWas = mc.options.pauseOnLostFocus;
         }

         mc.options.pauseOnLostFocus = false;
         this.mainDirection = this.direction = mc.player.getHorizontalFacing();
         this.status = "Starting";
         this.blocksDug = this.storageSeen = this.detour = this.spawnerScans = this.missingTotem = 0;
         this.wait = 12 + this.random.nextInt(10);
         this.mending = this.buying = this.buyFailed = false;
         this.digging = null;
         this.hopping = false;
         this.hopIn = -1;
         this.hopSpot = null;
         this.hopCount = 0;
         this.stillTicks = this.leftoverTicks = 0;
         this.lastFeet = mc.player.getBlockPos();
         this.goal = null;
         this.visited.clear();
         this.steerIn = 0;
         Module finder = (Module)(this.digTo.is("Sus Chunk V2")
            ? Client.get().moduleManager().get(SusChunkV2.class)
            : (this.digTo.is("Sus Chunks") ? Client.get().moduleManager().get(SusChunkFinder.class) : null));
         if (finder != null && !finder.isEnabled()) {
            finder.setEnabled(true, false);
         }

         BlockEsp esp = BlockEsp.getInstance();
         if (esp != null && !this.detect.is("Storage") && !esp.isEnabled()) {
            esp.setEnabled(true, false);
         }
      }
   }

   @Override
   protected void onDisable() {
      this.settleView();
      if (this.pauseWas != null) {
         mc.options.pauseOnLostFocus = this.pauseWas;
         this.pauseWas = null;
      }

      this.releaseKeys();
      if (mc.interactionManager != null) {
         mc.interactionManager.cancelBlockBreaking();
      }

      this.digging = null;
      this.status = "Stopped";
   }

   private void releaseKeys() {
      if (mc.options != null) {
         mc.options.forwardKey.setPressed(false);
         mc.options.leftKey.setPressed(false);
         mc.options.rightKey.setPressed(false);
         mc.options.attackKey.setPressed(false);
         mc.options.jumpKey.setPressed(false);
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.setEnabled(false, false);
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         if (mc.player.isUsingItem()) {
            this.releaseKeys();
         } else {
            if (--this.scanIn <= 0) {
               this.scanIn = 10;
               if (this.scan()) {
                  return;
               }
            }

            if (!this.checkTotem() && !this.buyXp()) {
               if (mc.currentScreen != null) {
                  this.releaseKeys();
               } else if (!this.mend()) {
                  this.holdPickaxe();
                  this.dig();
               }
            }
         }
      }
   }

   private boolean look(float yaw, float pitch) {
      if (--this.nudgeIn <= 0) {
         this.nudgeIn = 50 + this.random.nextInt(130);
         this.nudgeYaw = (float)this.random.nextGaussian() * 0.45F;
         this.nudgePitch = (float)this.random.nextGaussian() * 0.5F;
      }

      float dy = MathHelper.wrapDegrees(yaw + this.nudgeYaw - mc.player.getYaw());
      float dp = pitch + this.nudgePitch - mc.player.getPitch();
      this.turnSpeed = this.turnSpeed + (0.75F + this.random.nextFloat() * 0.6F - this.turnSpeed) * 0.2F;
      float yawStep = Math.signum(dy) * Math.min(Math.abs(dy), Math.max(0.05F, Math.min(13.0F, Math.abs(dy) * 0.2F) * this.turnSpeed));
      float pitchStep = Math.signum(dp) * Math.min(Math.abs(dp), Math.max(0.05F, Math.min(7.0F, Math.abs(dp) * 0.22F) * this.turnSpeed));
      boolean turning = Math.abs(dy) > 6.0F;
      this.wander = turning ? this.wander * 0.8F + (float)this.random.nextGaussian() * 0.16F : this.wander * 0.7F;
      this.aim(mc.player.getYaw() + yawStep + this.wander, mc.player.getPitch() + pitchStep + this.wander * 0.5F);
      return Math.abs(dy) < 3.0F && Math.abs(dp) < 3.5F;
   }

   private boolean lookAt(BlockPos pos) {
      boolean upper = pos.getY() > mc.player.getBlockPos().getY();
      Vec3d point = Vec3d.ofCenter(pos)
         .add(this.direction.getOffsetX() * -0.5, upper ? -0.38 : 0.38, this.direction.getOffsetZ() * -0.5);
      Vec3d to = point.subtract(mc.player.getEyePos());
      float yaw = (float)Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0F;
      float pitch = (float)(-Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
      return this.look(yaw, pitch);
   }

   private void aim(float yaw, float pitch) {
      this.settleView();
      float count = mouseCount();
      float dy = Math.round((yaw - mc.player.getYaw()) / count) * count;
      float dp = Math.round((MathHelper.clamp(pitch, -90.0F, 90.0F) - mc.player.getPitch()) / count) * count;
      this.viewFromYaw = mc.player.getYaw();
      this.viewFromPitch = mc.player.getPitch();
      this.viewToYaw = this.viewFromYaw + dy;
      this.viewToPitch = MathHelper.clamp(this.viewFromPitch + dp, -90.0F, 90.0F);
      this.viewStart = System.nanoTime();
      this.viewMoving = true;
   }

   private static float mouseCount() {
      float speed = ((Double)mc.options.getMouseSensitivity().getValue()).floatValue() * 0.6F + 0.2F;
      return speed * speed * speed * 8.0F * 0.15F;
   }

   private void settleView() {
      if (this.viewMoving && mc.player != null) {
         this.viewMoving = false;
         mc.player.setYaw(this.viewToYaw);
         mc.player.setPitch(this.viewToPitch);
      }
   }

   public static void frame() {
      TunnelBaseFinder bot = active;
      if (bot != null && bot.viewMoving && mc.player != null) {
         float t = Math.min(1.0F, (float)(System.nanoTime() - bot.viewStart) / 5.0E7F);
         if (t >= 1.0F) {
            bot.settleView();
         } else {
            float count = mouseCount();
            mc.player.setYaw(bot.viewFromYaw + Math.round((bot.viewToYaw - bot.viewFromYaw) * t / count) * count);
            mc.player.setPitch(bot.viewFromPitch + Math.round((bot.viewToPitch - bot.viewFromPitch) * t / count) * count);
         }
      }
   }

   private static boolean open(BlockState state, BlockPos pos) {
      return state.getCollisionShape(mc.world, pos).isEmpty() && state.getFluidState().isEmpty();
   }

   private static boolean liquid(BlockPos pos) {
      return !mc.world.getBlockState(pos).getFluidState().isEmpty();
   }

   private boolean drill() {
      return this.tool.is("Drill");
   }

   private boolean safe(Direction way) {
      BlockPos feet = mc.player.getBlockPos();
      Direction right = way.rotateYClockwise();
      boolean wide = this.drill();
      int side = wide ? 1 : 0;
      int top = wide ? 2 : 1;
      int reach = wide ? 3 : 2;

      for (int step = 1; step <= reach; step++) {
         BlockPos base = feet.offset(way, step);

         for (int across = -side - 1; across <= side + 1; across++) {
            for (int up = -2; up <= top + 1; up++) {
               if (liquid(base.offset(right, across).up(up))) {
                  return false;
               }
            }
         }

         for (int across = -side; across <= side; across++) {
            if (mc.world.getBlockState(base.offset(right, across).up(top + 1)).getBlock() instanceof FallingBlock) {
               return false;
            }

            for (int upx = 0; upx <= top; upx++) {
               BlockPos pos = base.offset(right, across).up(upx);
               if (mc.world.getBlockState(pos).getHardness(mc.world, pos) < 0.0F) {
                  return false;
               }
            }
         }

         BlockPos floor = base.down();
         boolean drop = open(mc.world.getBlockState(floor), floor);
         if (drop
            && open(mc.world.getBlockState(floor.down()), floor.down())
            && open(mc.world.getBlockState(floor.down(2)), floor.down(2))) {
            return false;
         }

         if (this.avoidCaves.getValue()
            && this.blocksDug >= 3
            && step <= (wide ? 3 : 2)
            && (drop || step > (wide ? 1 : 0) && this.cave(base, right, side, top))) {
            return false;
         }
      }

      return true;
   }

   private boolean cave(BlockPos base, Direction right, int side, int top) {
      for (int up = 0; up <= top; up++) {
         BlockPos left = base.offset(right, -side - 1).up(up);
         BlockPos far = base.offset(right, side + 1).up(up);
         if (open(mc.world.getBlockState(left), left) || open(mc.world.getBlockState(far), far)) {
            return true;
         }
      }

      for (int across = -side; across <= side; across++) {
         BlockPos roof = base.offset(right, across).up(top + 1);
         if (open(mc.world.getBlockState(roof), roof)) {
            return true;
         }
      }

      return false;
   }

   private void drillAhead(BlockPos feet) {
      BlockPos low = feet.offset(this.direction);
      BlockPos high = low.up();
      boolean blocked = !open(mc.world.getBlockState(low), low) || !open(mc.world.getBlockState(high), high);
      this.stuckTicks = blocked ? this.stuckTicks + 1 : 0;
      if (this.stuckTicks > 400) {
         this.stop("Not getting through: is your drill in your hand?", feet, false);
      } else {
         this.status = blocked ? "Drilling" : "Tunneling";
         if (this.leftoverTicks > 30) {
            this.leftoverTicks = 0;
            this.avoid();
         } else {
            this.look(this.direction.getPositiveHorizontalDegrees(), 8.0F);
            mc.options.forwardKey.setPressed(true);
            this.keepCentered();
            this.drillAttack(feet.getY());
         }
      }
   }

   private void drillAttack(int floor) {
      HitResult hit = mc.crosshairTarget;
      boolean onRow = hit instanceof BlockHitResult block
         && block.getType() == Type.BLOCK
         && block.getSide().getAxis() != Axis.Y
         && block.getBlockPos().getY() > floor;
      mc.options.attackKey.setPressed(onRow);
      if (onRow && !mc.mouse.isCursorLocked()) {
         BlockHitResult blockx = (BlockHitResult)hit;
         if (mc.interactionManager.updateBlockBreakingProgress(blockx.getBlockPos(), blockx.getSide())) {
            mc.player.swingHand(Hand.MAIN_HAND);
         }
      }
   }

   private Collection<ChunkPos> susChunks() {
      if (this.digTo.is("Sus Chunk V2")) {
         SusChunkV2 finder = Client.get().moduleManager().get(SusChunkV2.class);
         return finder == null ? List.of() : finder.flaggedChunks();
      } else {
         SusChunkFinder finder = Client.get().moduleManager().get(SusChunkFinder.class);
         return (Collection<ChunkPos>)(finder == null ? List.of() : finder.flaggedChunks());
      }
   }

   private boolean steer() {
      if (!this.digTo.is("Straight") && --this.steerIn <= 0) {
         this.steerIn = 20;
         ChunkPos here = mc.player.getChunkPos();
         Collection<ChunkPos> found = this.susChunks();
         if (found.contains(here)) {
            this.visited.add(here);
         }

         if (here.equals(this.goal)) {
            this.goal = null;
         }

         if (this.goal == null || !found.contains(this.goal)) {
            this.goal = null;
            double best = Double.MAX_VALUE;

            for (ChunkPos chunk : found) {
               if (!this.visited.contains(chunk)) {
                  double dx = chunk.x - here.x;
                  double dz = chunk.z - here.z;
                  double gap = dx * dx + dz * dz;
                  if (gap < best) {
                     best = gap;
                     this.goal = chunk;
                  }
               }
            }
         }

         if (this.goal == null) {
            return false;
         } else {
            int dx = this.goal.getCenterX() - mc.player.getBlockX();
            int dz = this.goal.getCenterZ() - mc.player.getBlockZ();
            boolean alongX = this.mainDirection.getAxis() == Axis.X;
            boolean useX = alongX ? Math.abs(dx) > 7 : Math.abs(dz) <= 7;
            Direction want = useX ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
            if (want == this.mainDirection) {
               return false;
            } else {
               boolean onLine = this.direction == this.mainDirection;
               this.mainDirection = want;
               if (onLine && this.safe(want)) {
                  this.turnTo(want);
                  return true;
               } else {
                  return false;
               }
            }
         }
      } else {
         return false;
      }
   }

   private void dig() {
      if (this.wait > 0) {
         this.wait--;
         this.releaseKeys();
         if (!this.turnStep()) {
            this.look(this.direction.getPositiveHorizontalDegrees(), this.drill() ? 8.0F : 9.0F);
         }
      } else {
         BlockPos feet = mc.player.getBlockPos();
         if (!feet.equals(this.lastFeet)) {
            boolean walked = feet.getX() != this.lastFeet.getX() || feet.getZ() != this.lastFeet.getZ();
            this.lastFeet = feet;
            if (walked) {
               this.blocksDug++;
               if (this.direction != this.mainDirection && ++this.detour >= 6 && this.safe(this.mainDirection)) {
                  this.turnTo(this.mainDirection);
               }
            }
         }

         if (!this.steer()) {
            if (!this.safe(this.direction)) {
               this.avoid();
            } else if (!this.hop(feet)) {
               if (this.drill()) {
                  this.drillAhead(feet);
               } else {
                  BlockPos low = feet.offset(this.direction);
                  BlockPos high = low.up();
                  BlockPos target = !open(mc.world.getBlockState(high), high) ? high : (!open(mc.world.getBlockState(low), low) ? low : null);
                  if (target == null) {
                     this.status = this.direction == this.mainDirection ? "Tunneling" : "Going around";
                     this.stopBreaking();
                     this.look(this.direction.getPositiveHorizontalDegrees(), 9.0F);
                     mc.options.forwardKey.setPressed(true);
                     this.keepCentered();
                  } else {
                     mc.options.forwardKey.setPressed(true);
                     this.keepCentered();
                     this.status = "Digging";
                     if (!target.equals(this.digging)) {
                        this.stopBreaking();
                        this.digging = target;
                     }

                     this.lookAt(target);
                     HitResult hit = mc.crosshairTarget;
                     boolean onIt = hit instanceof BlockHitResult block && block.getBlockPos().equals(target);
                     mc.options.attackKey.setPressed(onIt);
                     if (onIt && !mc.mouse.isCursorLocked()) {
                        Direction side = ((BlockHitResult)hit).getSide();
                        if (mc.interactionManager.updateBlockBreakingProgress(target, side)) {
                           mc.player.swingHand(Hand.MAIN_HAND);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void stopBreaking() {
      mc.options.attackKey.setPressed(false);
      if (this.digging != null) {
         mc.interactionManager.cancelBlockBreaking();
      }

      this.digging = null;
   }

   private void avoid() {
      this.stopBreaking();

      for (Direction way : new Direction[]{this.direction.rotateYClockwise(), this.direction.rotateYCounterclockwise(), this.direction.getOpposite()}) {
         if (this.safe(way)) {
            this.turnTo(way);
            return;
         }
      }

      this.status = "Stuck";
      this.stop("Nowhere safe to dig", mc.player.getBlockPos(), false);
   }

   private void turnTo(Direction way) {
      this.direction = way;
      this.detour = 0;
      this.stuckTicks = 0;
      this.stillTicks = this.leftoverTicks = 0;
      this.hopIn = -1;
      this.status = "Turning";
      this.releaseKeys();
      mc.options.attackKey.setPressed(false);
      this.settleView();
      this.turnFrom = mc.player.getYaw();
      this.turnBy = MathHelper.wrapDegrees(way.getPositiveHorizontalDegrees() - this.turnFrom);
      this.turnPitch = mc.player.getPitch();
      this.turnPause = 2 + this.random.nextInt(5);

      float span;
      do {
         span = 4.0F + this.random.nextFloat() * 8.0F;
      } while (Math.abs(span - this.lastTurnSpan) < 1.0F);

      this.lastTurnSpan = span;
      this.turnLength = Math.abs(this.turnBy) / 90.0F * span + 4.0F;
      this.turnSkew = 0.8F + this.random.nextFloat() * 0.45F;
      this.turnWobble = (this.random.nextFloat() - 0.5F) * 0.12F;
      this.turnPhase = this.random.nextFloat() * (float) (Math.PI * 2);
      this.turnOver = Math.signum(this.turnBy) * (0.6F + this.random.nextFloat() * 2.4F);
      this.turnArc = (float)this.random.nextGaussian() * 2.2F;
      this.turnTick = 0;
      this.wait = this.turnPause + MathHelper.ceil(this.turnLength) + 3 + this.random.nextInt(5);
   }

   private boolean turnStep() {
      if (this.turnLength <= 0.0F) {
         return false;
      } else {
         this.turnTick++;
         if (this.turnTick <= this.turnPause) {
            return true;
         } else {
            float t = Math.min(1.0F, (this.turnTick - this.turnPause) / this.turnLength);
            float s = (float)Math.pow(t, this.turnSkew);
            s = MathHelper.clamp(s + this.turnWobble * (float)Math.sin((Math.PI * 2) * s + this.turnPhase) * s * (1.0F - s) * 4.0F, 0.0F, 1.0F);
            float eased = s * s * s * (s * (6.0F * s - 15.0F) + 10.0F);
            float past = (float)Math.sin(Math.PI * Math.max(0.0F, (t - 0.55F) / 0.45F));
            this.wander = this.wander * 0.75F + (float)this.random.nextGaussian() * 0.09F;
            this.aim(
               this.turnFrom + this.turnBy * eased + this.turnOver * past + this.wander,
               this.turnPitch + this.turnArc * (float)Math.sin(Math.PI * t) + this.wander * 0.4F
            );
            if (t >= 1.0F) {
               this.turnLength = 0.0F;
            }

            return true;
         }
      }
   }

   private boolean hop(BlockPos feet) {
      float pitch = this.drill() ? 8.0F : 9.0F;
      float yaw = this.direction.getPositiveHorizontalDegrees();
      if (this.hopping) {
         mc.options.jumpKey.setPressed(false);
         mc.options.forwardKey.setPressed(true);
         this.trackHopAim(yaw);
         if (this.drill()) {
            this.drillAttack(this.hopFloor);
         }

         if (++this.hopTicks > 2 && mc.player.isOnGround()) {
            this.hopping = false;
         }

         return true;
      } else {
         BlockPos low = feet.offset(this.direction);
         BlockPos high = low.up();
         boolean lowOpen = open(mc.world.getBlockState(low), low);
         boolean highOpen = open(mc.world.getBlockState(high), high);
         this.leftoverTicks = !lowOpen && highOpen ? this.leftoverTicks + 1 : 0;
         this.headOpenTicks = highOpen ? this.headOpenTicks + 1 : 0;
         boolean room = open(mc.world.getBlockState(feet.up(2)), feet.up(2));
         boolean still = mc.player.getVelocity().horizontalLengthSquared() < 1.0E-4;
         this.stillTicks = lowOpen && highOpen && still ? this.stillTicks + 1 : 0;
         boolean step = false;
         if (!lowOpen && highOpen && room && open(mc.world.getBlockState(high.up()), high.up()) && !liquid(high.up(2))) {
            VoxelShape shape = mc.world.getBlockState(low).getCollisionShape(mc.world, low);
            step = !shape.isEmpty()
               && shape.getMax(Axis.Y) > 0.6
               && shape.getMax(Axis.Y) <= 1.0
               && (!this.drill() || this.headOpenTicks > 14);
         }

         boolean wedged = lowOpen && highOpen && room && this.stillTicks > 12;
         if (!step && !wedged) {
            this.hopIn = -1;
            return false;
         } else {
            if (this.drill()) {
               this.drillAttack(feet.getY());
            } else {
               this.stopBreaking();
            }

            if (this.hopIn < 0) {
               this.hopIn = 1 + this.random.nextInt(2);
            }

            this.status = "Climbing";
            mc.options.forwardKey.setPressed(true);
            this.keepCentered();
            this.look(yaw, pitch);
            if (--this.hopIn <= 0 && mc.player.isOnGround()) {
               int dx = this.hopSpot == null ? 99 : feet.getX() - this.hopSpot.getX();
               int dz = this.hopSpot == null ? 99 : feet.getZ() - this.hopSpot.getZ();
               if (dx * dx + dz * dz <= 4) {
                  if (++this.hopCount >= 4) {
                     this.hopSpot = null;
                     this.hopCount = 0;
                     this.hopIn = -1;
                     this.avoid();
                     return true;
                  }
               } else {
                  this.hopSpot = feet;
                  this.hopCount = 1;
               }

               this.hopFloor = feet.getY();
               HitResult hit = mc.crosshairTarget;
               this.hopAim = hit != null && hit.getType() == Type.BLOCK
                  ? hit.getPos()
                  : mc.player.getEyePos().add(mc.player.getRotationVec(1.0F).multiply(3.0));
               mc.options.jumpKey.setPressed(true);
               this.hopping = true;
               this.hopTicks = 0;
               this.stillTicks = 0;
               this.hopIn = -1;
            }

            return true;
         }
      }
   }

   private void trackHopAim(float yaw) {
      Vec3d to = this.hopAim.subtract(mc.player.getEyePos());
      double ahead = Math.max(0.7, to.x * this.direction.getOffsetX() + to.z * this.direction.getOffsetZ());
      float want = MathHelper.clamp((float)(-Math.toDegrees(Math.atan2(to.y, ahead))), -30.0F, 55.0F);
      float dp = MathHelper.clamp(want - mc.player.getPitch(), -14.0F, 14.0F);
      float dy = MathHelper.wrapDegrees(yaw - mc.player.getYaw());
      this.aim(mc.player.getYaw() + dy * 0.3F, mc.player.getPitch() + dp);
   }

   private void keepCentered() {
      Direction right = this.direction.rotateYClockwise();
      double offX = Math.floor(mc.player.getX()) + 0.5 - mc.player.getX();
      double offZ = Math.floor(mc.player.getZ()) + 0.5 - mc.player.getZ();
      double off = offX * right.getOffsetX() + offZ * right.getOffsetZ();
      mc.options.rightKey.setPressed(off > 0.14);
      mc.options.leftKey.setPressed(off < -0.14);
   }

   private void holdPickaxe() {
      if (!mc.player.getMainHandStack().isIn(ItemTags.PICKAXES)) {
         for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isIn(ItemTags.PICKAXES)) {
               mc.player.getInventory().setSelectedSlot(i);
               return;
            }
         }
      }
   }

   private boolean scan() {
      boolean onlyBelow = this.belowZero.getValue();
      if (this.logoutPlayer.getValue()) {
         for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && !Client.get().friendManager().isFriend(player.getName().getString())) {
               this.leave("Player nearby: " + player.getName().getString(), player.getBlockPos());
               return true;
            }
         }
      }

      int storage = 0;
      BlockPos spawner = null;
      int view = mc.options.getClampedViewDistance();
      int cx = mc.player.getChunkPos().x;
      int cz = mc.player.getChunkPos().z;

      for (int x = cx - view; x <= cx + view; x++) {
         for (int z = cz - view; z <= cz + view; z++) {
            WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(x, z);
            if (chunk != null) {
               for (BlockEntity entity : chunk.getBlockEntities().values()) {
                  if (!(entity instanceof ChestBlockEntity)
                     && !(entity instanceof EnderChestBlockEntity)
                     && !(entity instanceof ShulkerBoxBlockEntity)
                     && !(entity instanceof FurnaceBlockEntity)
                     && !(entity instanceof BarrelBlockEntity)
                     && !(entity instanceof EnchantingTableBlockEntity)) {
                     if (this.spawners.getValue()
                        && entity instanceof MobSpawnerBlockEntity mob
                        && (!onlyBelow || entity.getPos().getY() < 0)
                        && !dungeon(mob)) {
                        spawner = entity.getPos();
                     }
                  } else if (!onlyBelow || entity.getPos().getY() < 0) {
                     storage++;
                  }
               }
            }
         }
      }

      BlockEsp esp = BlockEsp.getInstance();
      int espFound = esp != null && !this.detect.is("Storage") ? esp.foundCount(onlyBelow) : 0;
      storage = this.detect.is("Block ESP") ? espFound : (this.detect.is("Both") ? storage + espFound : storage);
      this.storageSeen = storage;
      this.spawnerScans = spawner != null ? this.spawnerScans + 1 : 0;
      if (this.spawnerScans >= 3) {
         this.stop("Found a spawner", spawner, true);
         return true;
      } else if (storage >= this.minimumStorage.getValue()) {
         this.stop("Found a base (" + storage + " storage)", mc.player.getBlockPos(), true);
         return true;
      } else {
         return false;
      }
   }

   private static boolean dungeon(MobSpawnerBlockEntity spawner) {
      Entity shown = spawner.getLogic().getRenderedEntity(mc.world, spawner.getPos());
      return shown != null && (shown.getType() == EntityType.SPIDER || shown.getType() == EntityType.CAVE_SPIDER);
   }

   private boolean checkTotem() {
      if (!this.totemCheck.getValue()) {
         return false;
      } else {
         this.missingTotem = !mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) && !this.mending ? this.missingTotem + 1 : 0;
         if (this.missingTotem > this.totemCheckTime.getValue()) {
            this.stop("No totem in your off hand", mc.player.getBlockPos(), true);
            return true;
         } else {
            return false;
         }
      }
   }

   private int slot(SliderSetting setting) {
      return Math.round(setting.getValue()) - 1;
   }

   private int xpCount() {
      int total = 0;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.isOf(Items.EXPERIENCE_BOTTLE)) {
            total += stack.getCount();
         }
      }

      return total;
   }

   private int hotbarXp() {
      int chosen = this.slot(this.xpSlot);
      if (mc.player.getInventory().getStack(chosen).isOf(Items.EXPERIENCE_BOTTLE)) {
         return chosen;
      } else {
         for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) {
               return i;
            }
         }

         return -1;
      }
   }

   private boolean refillFromInventory() {
      for (int i = 9; i < 36; i++) {
         if (mc.player.getInventory().getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) {
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, i, this.slot(this.xpSlot), SlotActionType.SWAP, mc.player);
            this.status = "Refilling XP";
            this.wait = 8 + this.random.nextInt(9);
            return true;
         }
      }

      return false;
   }

   private void startBuying() {
      this.stopBreaking();
      this.buying = true;
      this.buyTimer = 0;
      this.buyTries = 0;
      this.buyClicks = 0;
   }

   private boolean buyXp() {
      if (!this.buying) {
         return false;
      } else {
         this.releaseKeys();
         this.status = "Buying XP";
         if (this.xpCount() >= Math.round(this.xpStacks.getValue()) * 64) {
            this.finishBuying();
            return false;
         } else if (++this.buyTimer % 14 != 1) {
            return true;
         } else if (++this.buyTries <= 40 && (this.buyTries <= 8 || mc.player.currentScreenHandler instanceof GenericContainerScreenHandler)) {
            ScreenHandler handler = mc.player.currentScreenHandler;
            if (!(handler instanceof GenericContainerScreenHandler container && container.getRows() == 3)) {
               mc.getNetworkHandler().sendChatCommand("shop");
            } else if (handler.getSlot(11).getStack().isOf(Items.END_STONE)) {
               this.click(13);
            } else if (handler.getSlot(16).getStack().isOf(Items.EXPERIENCE_BOTTLE)) {
               this.click(16);
            } else if (handler.getSlot(17).getStack().isOf(Items.LIME_STAINED_GLASS_PANE) && this.buyClicks++ % 3 != 2) {
               this.click(17);
            } else if (handler.getSlot(23).getStack().isOf(Items.LIME_STAINED_GLASS_PANE)) {
               this.click(23);
            } else {
               mc.getNetworkHandler().sendChatCommand("shop");
            }

            return true;
         } else {
            this.buyFailed = true;
            this.finishBuying();
            mc.player.sendMessage(Text.literal("[Base Finder] Couldn't buy XP from /shop"), false);
            return false;
         }
      }
   }

   private void finishBuying() {
      this.buying = false;
      if (mc.currentScreen != null) {
         mc.player.closeHandledScreen();
      }
   }

   private void click(int slot) {
      mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
   }

   private boolean canBuy() {
      return this.autoBuyXp.getValue() && !this.buyFailed;
   }

   private boolean mend() {
      if (!this.autoMend.getValue()) {
         return false;
      } else {
         ItemStack held = mc.player.getMainHandStack();
         if (!this.mending) {
            if (!held.isIn(ItemTags.PICKAXES) || !mending(held) || held.getMaxDamage() - held.getDamage() >= 100) {
               return false;
            } else if (this.xpCount() != 0) {
               this.stopBreaking();
               this.mending = true;
               this.mendingSlot = mc.player.getInventory().getSelectedSlot();
               this.swapOffhand();
               this.wait = 10;
               return true;
            } else if (this.canBuy()) {
               this.startBuying();
               return true;
            } else {
               if (held.getMaxDamage() - held.getDamage() < 15) {
                  this.stop("Pickaxe nearly broken and no XP", mc.player.getBlockPos(), true);
               }

               return false;
            }
         } else {
            this.releaseKeys();
            this.status = "Mending";
            if (this.wait > 0) {
               this.wait--;
               return true;
            } else {
               if (mc.player.getOffHandStack().getDamage() > 0) {
                  int orbs = mc.world.getEntitiesByClass(ExperienceOrbEntity.class, mc.player.getBoundingBox().expand(8.0), orb -> true).size();
                  if ((orbs > 12 || orbs > 0 && this.xpCount() == 0) && ++this.orbWait < 240) {
                     return true;
                  }

                  this.orbWait = 0;
                  if (this.xpCount() == 0 && this.canBuy()) {
                     this.startBuying();
                     return true;
                  }

                  int bottles = this.hotbarXp();
                  if (bottles >= 0) {
                     mc.player.getInventory().setSelectedSlot(bottles);
                     if (this.look(mc.player.getYaw(), 72.0F)) {
                        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                     }

                     this.wait = 1;
                     return true;
                  }

                  if (this.refillFromInventory()) {
                     return true;
                  }
               }

               mc.player.getInventory().setSelectedSlot(this.mendingSlot);
               this.swapOffhand();
               this.mending = false;
               mc.interactionManager.cancelBlockBreaking();
               this.wait = 12;
               return true;
            }
         }
      }
   }

   private void swapOffhand() {
      mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, 36 + this.mendingSlot, 40, SlotActionType.SWAP, mc.player);
   }

   private static boolean mending(ItemStack stack) {
      return stack.getEnchantments().getEnchantments().stream().anyMatch(entry -> entry.matchesKey(Enchantments.MENDING));
   }

   private String findMessage(String what, String where) {
      String id = this.pingId.getValue() == null ? "" : this.pingId.getValue().trim();
      String who = id.matches("\\d+") ? "<@" + id + ">" : "@" + DiscordProfile.name(false);
      return "You found a " + what + " at (" + where + ") using Goobaa Client!!\n" + who + " Good Luck!!";
   }

   private void stop(String reason, BlockPos pos, boolean leave) {
      String where = pos.getX() + " " + pos.getY() + " " + pos.getZ();
      this.send(
         reason.startsWith("Found a base")
            ? this.findMessage("base", where)
            : (reason.startsWith("Found a spawner") ? this.findMessage("spawner", where) : reason + " at " + where)
      );
      this.setEnabled(false, false);
      if (leave && this.logout.getValue() && mc.getNetworkHandler() != null) {
         mc.getNetworkHandler().getConnection().disconnect(Text.literal("[Base Finder] " + reason + " at " + where));
      } else if (mc.player != null) {
         mc.player.sendMessage(Text.literal("[Base Finder] " + reason + " at " + where), false);
      }
   }

   private void leave(String reason, BlockPos pos) {
      String where = pos.getX() + " " + pos.getY() + " " + pos.getZ();
      this.send(reason + " at " + where);
      this.setEnabled(false, false);
      if (mc.getNetworkHandler() != null) {
         mc.getNetworkHandler().getConnection().disconnect(Text.literal("[Base Finder] " + reason + " at " + where));
      }
   }

   private void send(String message) {
      // Webhook delivery is disabled in this source release.
   }
}
