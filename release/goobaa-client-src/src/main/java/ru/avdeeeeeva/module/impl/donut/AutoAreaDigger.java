package ru.avdeeeeeva.module.impl.donut;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.FallingBlock;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.entity.EntityPose;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ProjectileItem;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.goobaa.input.BotInput;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Auto Area Digger",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Digs out a selected area with the DonutSMP drill. CANNOT HAVE ANY FLUID IN THE AREA (e.g. lava or water): remove it first.",
   hidden = true
)
@Environment(EnvType.CLIENT)
public class AutoAreaDigger extends Module {
   public final SliderSetting drillSlot = new SliderSetting(this, "Drill Slot", 1.0F, 1.0F, 9.0F, 1.0F);
   public final SliderSetting normalSlot = new SliderSetting(this, "Normal Pickaxe Slot", 0.0F, 0.0F, 9.0F, 1.0F);
   public final ModeSetting travel = new ModeSetting(this, "Dig Along", "Facing", "X", "Z");
   private final Set<BlockPos> minedMiddles = new HashSet<>();
   private boolean eatMore;
   private boolean clearingGravel;
   private BlockPos gravelTarget;
   private BlockPos watchFeet;
   private int watchDone;
   private int watchTicks;
   private int watchTrips;
   private int planKey;
   private int planRepeats;
   private boolean leftoverPass;
   private boolean runsBackAfterSection;
   private int runTool = -1;
   private boolean warnedNoFood;
   public final BooleanSetting autoMend = new BooleanSetting(this, "Auto Mend", true);
   public final SliderSetting mendAt = new SliderSetting(this, "Mend At Durability", 100.0F, 20.0F, 500.0F, 10.0F);
   public final BooleanSetting bridgeBelow = new BooleanSetting(this, "Bridge Under Area", false);
   public final BooleanSetting notify = new BooleanSetting(this, "Discord", true);
   public final BooleanSetting notifyDone = new BooleanSetting(this, "Notify Finished", true);
   public final BooleanSetting notifyTotem = new BooleanSetting(this, "Notify Totem", true);
   public final StringSetting webhook = new StringSetting(this, "Webhook URL", "");
   public final StringSetting pingId = new StringSetting(this, "Discord ID", "");
   public final StringSetting allowedBlocks = new StringSetting(
      this, "Building Blocks", "cobbled_deepslate,cobblestone,deepslate,stone,netherrack,dirt,andesite,diorite,granite,tuff"
   );
   private static final int MIN_Y = -59;
   private static final double REACH = 4.4;
   private static final int MARGIN = 6;
   private static final int ACTIONS_PER_SECTION = 40;
   private static final int TEMP_TRIES = 2;
   private static final int GRAVEL_RANGE = 7;
   private static final int RUN_STUCK = 240;
   private static final int FACE_BLOCKS = 4;
   private static final int SETTLE_TICKS = 8;
   private static final int DRILL_TRIES = 3;
   private static final int MINE_TIMEOUT = 500;
   private static final int LOW_BLOCKS = 24;
   private static final int COLLECT_RANGE = 7;
   private static final float RUN_PITCH = 8.0F;
   private static AutoAreaDigger active;
   private final BotAim aim = new BotAim();
   private final DiggerWebhook discord = new DiggerWebhook();
   private BlockPos corner1;
   private BlockPos corner2;
   private AutoAreaDigger.Stage stage = AutoAreaDigger.Stage.IDLE;
   private boolean selecting;
   private boolean pickedLeft;
   private boolean pickedRight;
   private boolean jobActive;
   private String reason = "";
   private String webhookNote = "";
   private Boolean pauseWas;
   private int minX;
   private int minZ;
   private int maxY;
   private int minY;
   private boolean alongX;
   private int width;
   private int height;
   private int length;
   private int lanes;
   private int layers;
   private int layer;
   private List<Integer> laneOrder = new ArrayList<>();
   private int laneIndex;
   private AutoAreaDigger.Section section;
   private int sectionActions;
   private int drillTries;
   private int tempTries;
   private int sectionsDone;
   private int mendSlot = -1;
   private int mendReturnSlot = -1;
   private boolean mendWarned;
   private int progressCursor;
   private int progressClear;
   private final AreaPreview preview = new AreaPreview();
   private long nextPreviewScan;
   private long startedAt;
   private boolean completeSent;
   private static final int EAT_AT_HUNGER = 14;
   private int foodHotbar = -1;
   private int foodInventory = -1;
   private int foodReturnSlot = -1;
   private int foodRetryTicks;
   private int settle;
   private int idleTicks;
   private int fallWait;
   private BlockPos digOutOf;
   private AutoAreaDigger.Action action;
   private final Map<BlockPos, AutoAreaDigger.Purpose> placed = new HashMap<>();
   private final Set<BlockPos> unconfirmedBridgeSupports = ConcurrentHashMap.newKeySet();
   private volatile AutoAreaDigger.BridgePlacement bridgePlacement;
   private final Map<Integer, Integer> collectTries = new HashMap<>();
   private boolean runsActive;
   private boolean runSide;
   private Direction runWay;
   private AutoAreaDigger.Cell runStop;
   private boolean goingDown;
   private boolean resumeRecovery;
   private BlockPos lastCrawl;
   private int crawlRetries;
   private Direction downWay = Direction.NORTH;
   private final Map<BlockPos, Integer> tempAt = new HashMap<>();
   private final Set<BlockPos> skipped = new HashSet<>();
   private final Set<AutoAreaDigger.Cell> badShafts = new HashSet<>();
   private final Map<BlockPos, Integer> blockedTries = new HashMap<>();
   private final Map<BlockPos, Integer> tempBackoffs = new HashMap<>();
   private boolean warnedNoBlocks;
   private Boolean bobWas;
   private final Map<BlockPos, AutoAreaDigger.BridgePlacement> chainPending = new HashMap<>();
   private long fallIgnoreUntil;
   private String lastChat = "";
   private long lastChatAt;
   static final boolean DIG = true;
   private static final boolean DIG_STDOUT = System.getenv("GOOBAA_DIG") != null;
   private static PrintWriter digLog;
   private static final SimpleDateFormat DIG_TIME = new SimpleDateFormat("HH:mm:ss.SSS");
   private int heartbeat;
   private int autoResumeIn;
   private int autoResumes;
   private long lastAutoPauseAt;
   private boolean autoResuming;
   private final Map<BlockPos, Integer> looseTries = new HashMap<>();
   private final Map<BlockPos, Long> crystalTried = new HashMap<>();
   private final Map<BlockPos, Integer> crystalMisses = new HashMap<>();

   static synchronized void dlog(String msg) {
      if (DIG_STDOUT) {
         System.out.println("[DigTest] " + msg);
      }

      try {
         if (digLog == null) {
            File dir = new File(mc.runDirectory, "logs");
            dir.mkdirs();
            File f = new File(dir, "goobaa-digger.log");
            if (f.length() > 40000000L) {
               File old = new File(dir, "goobaa-digger.old.log");
               old.delete();
               f.renameTo(old);
            }

            digLog = new PrintWriter(new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8), true);
         }

         digLog.println(DIG_TIME.format(new Date()) + " " + msg);
      } catch (Exception var4) {
      }
   }

   private static String where() {
      StackTraceElement[] st = new Throwable().getStackTrace();
      return (st.length > 2 ? st[2].getLineNumber() : -1)
         + "/"
         + (st.length > 3 ? st[3].getLineNumber() : -1)
         + "/"
         + (st.length > 4 ? st[4].getLineNumber() : -1);
   }

   private static String blockName(BlockPos pos) {
      return Registries.BLOCK.getId(mc.world.getBlockState(pos).getBlock()).getPath();
   }

   private String faceDump(BlockPos mid, Direction way) {
      if (way != null && way.getAxis() != Axis.Y) {
         Direction across = way.rotateYClockwise();
         StringBuilder sb = new StringBuilder();

         for (int up = 1; up >= -1; up--) {
            for (int side = -1; side <= 1; side++) {
               BlockPos p = mid.offset(across, side).up(up);
               char c = (char)(!this.inside(p) ? 111 : (clearOfBlocks(p) ? 46 : (this.placed.containsKey(p) ? 84 : (isFalling(p) ? 71 : 35))));
               sb.append(c);
            }

            if (up > -1) {
               sb.append('|');
            }
         }

         return sb.toString();
      } else {
         return "?";
      }
   }

   private String feet() {
      return mc.player == null ? "?" : mc.player.getBlockPos().toShortString();
   }

   public List<Setting<?>> quickSettings() {
      return List.of(
         this.drillSlot,
         this.normalSlot,
         this.travel,
         this.autoMend,
         this.mendAt,
         this.bridgeBelow,
         this.notify,
         this.notifyDone,
         this.notifyTotem,
         this.webhook,
         this.pingId,
         this.allowedBlocks
      );
   }

   public AutoAreaDigger() {
      active = this;
   }

   public AutoAreaDigger.Stage stage() {
      return this.stage;
   }

   public boolean selecting() {
      return this.selecting;
   }

   public boolean running() {
      return this.jobActive && this.stage != AutoAreaDigger.Stage.PAUSED;
   }

   public boolean paused() {
      return this.jobActive && this.stage == AutoAreaDigger.Stage.PAUSED;
   }

   public String reason() {
      return this.reason;
   }

   public String webhookNote() {
      return this.webhookNote;
   }

   public BlockPos corner(int var1) {
      return var1 == 1 ? this.corner1 : this.corner2;
   }

   public AreaPreview preview() {
      long var1 = System.nanoTime();
      if (var1 >= this.nextPreviewScan) {
         this.nextPreviewScan = var1 + 100000000L;
         BlockPos var3 = this.corner1;
         BlockPos var4 = this.corner2;
         AreaDig.Area var5 = var3 != null && var4 != null
            ? new AreaDig.Area(
               Math.min(var3.getX(), var4.getX()),
               Math.min(var3.getY(), var4.getY()),
               Math.min(var3.getZ(), var4.getZ()),
               Math.max(var3.getX(), var4.getX()),
               Math.max(var3.getY(), var4.getY()),
               Math.max(var3.getZ(), var4.getZ())
            )
            : null;
         this.preview.scan(mc.world, var5);
         this.preview.setCorners(var3, var4);
      }

      return this.preview;
   }

   public int progress() {
      return this.progressPercent();
   }

   public String sizeText() {
      if (this.corner1 != null && this.corner2 != null) {
         this.measure();
         return "Width " + this.width + " · Height " + this.height + " · Length " + this.length;
      } else {
         return this.corner1 == null && this.corner2 == null ? "Left click a block, then right click the opposite corner" : "Now pick the other corner";
      }
   }

   public String statusText() {
      String var1 = !this.jobActive && this.stage != AutoAreaDigger.Stage.COMPLETED ? "" : " · " + this.progressPercent() + "% finished";
      return this.stage.label + var1;
   }

   private int progressPercent() {
      return this.stage == AutoAreaDigger.Stage.COMPLETED ? 100 : Math.min(99, this.sectionsDone * 100 / Math.max(1, this.lanes * this.layers * this.length));
   }

   private void countProgress() {
      int var1 = this.lanes * this.layers * this.length;
      if (var1 <= 0) {
         this.sectionsDone = 0;
      } else {
         if (this.progressCursor >= var1) {
            this.progressCursor = 0;
            this.progressClear = 0;
         }

         int var2 = Math.min(var1, 1500);

         for (int var3 = 0; var3 < var2 && this.progressCursor < var1; var3++) {
            int var4 = this.progressCursor++;
            int var5 = var4 % this.length;
            int var6 = var4 / this.length % this.lanes;
            int var7 = var4 / (this.length * this.lanes);
            if (this.remaining(new AutoAreaDigger.Section(var6, var7, var5)).isEmpty()) {
               this.progressClear++;
            }
         }

         if (this.progressCursor >= var1) {
            this.sectionsDone = this.progressClear;
         }
      }
   }

   private void restartProgress() {
      this.progressCursor = 0;
      this.progressClear = 0;
   }

   public void beginSelecting() {
      if (mc.player != null) {
         this.ensureEnabled();
         this.selecting = true;
         this.pickedLeft = this.pickedRight = false;
         if (!this.jobActive) {
            this.stage = AutoAreaDigger.Stage.SELECTING;
         }

         this.reason = "";
      }
   }

   public void stopSelecting() {
      this.selecting = false;
      if (!this.jobActive) {
         this.stage = AutoAreaDigger.Stage.IDLE;
      }
   }

   public void start() {
      if (mc.player != null) {
         this.ensureEnabled();
         this.stage = AutoAreaDigger.Stage.VALIDATING;
         String var1 = this.validate();
         if (var1 == null) {
            var1 = this.startPosition();
         }

         if (var1 != null) {
            this.reason = var1;
            this.stage = this.selecting ? AutoAreaDigger.Stage.SELECTING : AutoAreaDigger.Stage.STOPPED;
         } else {
            this.selecting = false;
            this.jobActive = true;
            this.layer = 0;
            this.leftoverPass = false;
            this.crystalTried.clear();
            this.crystalMisses.clear();
            this.laneIndex = 0;
            this.laneOrder = this.lanesFromPlayer();
            this.runsActive = true;
            this.runSide = false;
            this.runWay = null;
            this.goingDown = false;
            this.resumeRecovery = false;
            this.lastCrawl = null;
            this.crawlRetries = 0;
            this.tempAt.clear();
            this.minedMiddles.clear();
            this.section = null;
            this.sectionsDone = 0;
            this.restartProgress();
            this.placed.clear();
            this.collectTries.clear();
            this.action = null;
            this.settle = 0;
            this.startedAt = System.currentTimeMillis();
            this.completeSent = false;
            this.reason = "";
            this.skipped.clear();
            this.badShafts.clear();
            this.blockedTries.clear();
            this.tempBackoffs.clear();
            this.unconfirmedBridgeSupports.clear();
            this.bridgePlacement = null;
            this.fallIgnoreUntil = 0L;
            this.autoResumes = 0;
            this.autoResumeIn = 0;
            this.holdFocus();
            this.holdBob();
            BotInput.begin();
            this.stage = AutoAreaDigger.Stage.MOVING;
            this.chat("Started digging " + this.width + " x " + this.height + " x " + this.length + ".");
            dlog(
               "=== START "
                  + this.width
                  + "x"
                  + this.height
                  + "x"
                  + this.length
                  + " corners "
                  + this.corner1
                  + " "
                  + this.corner2
                  + " layers="
                  + this.layers
                  + " lanes="
                  + this.lanes
                  + " alongX="
                  + this.alongX
                  + " feet="
                  + this.feet()
            );
         }
      }
   }

   public void pause(String var1) {
      if (this.jobActive) {
         boolean var2 = this.stage == AutoAreaDigger.Stage.PAUSED;
         this.halt();
         BotInput.end();
         this.releaseBob();
         this.stage = AutoAreaDigger.Stage.PAUSED;
         this.reason = var1;
         dlog("PAUSE " + var1 + " from " + where() + " feet=" + this.feet());
         this.autoResumeIn = 0;
         StackTraceElement[] st = new Throwable().getStackTrace();
         boolean mine = st.length > 1 && st[1].getClassName().startsWith(AutoAreaDigger.class.getName());
         if (mine && !needsYou(var1)) {
            long now = System.currentTimeMillis();
            if (now - this.lastAutoPauseAt > 180000L) {
               this.autoResumes = 0;
            }

            this.lastAutoPauseAt = now;
            if (this.autoResumes < 5) {
               this.autoResumes++;
               this.autoResumeIn = 40;
               dlog("AUTO RESUME " + this.autoResumes + "/5 in 2s");
               this.chat("Paused: " + var1 + " Trying again by myself in 2 seconds (" + this.autoResumes + "/5).");
               return;
            }

            dlog("AUTO RESUME used up, staying paused");
            this.chat("Paused: " + var1 + " I tried 5 times by myself, so I'm staying paused until you press Resume.");
            return;
         }

         this.chat((var2 ? "Still paused: " : "Paused: ") + var1 + " I won't continue until you press Resume.");
      }
   }

   private static boolean needsYou(String why) {
      String w = why.toLowerCase(Locale.ROOT);
      return w.contains("died")
         || w.contains("building blocks")
         || w.contains("bedrock")
         || w.contains("hotbar")
         || w.contains("pickaxe in slot")
         || w.contains("normal pickaxe is needed")
         || w.contains("bridge under area")
         || w.contains("can't be broken")
         || w.contains("too far below")
         || w.contains("totem");
   }

   public void resume() {
      if (this.paused() && mc.player != null && mc.world != null && mc.interactionManager != null && !this.drillPickaxeMissing()) {
         int var1 = mc.player.getBlockY();
         int var2 = this.floorOf(this.layer);
         boolean var3 = this.layer + 1 < this.layers && var1 == this.floorOf(this.layer + 1) && this.layerClear(this.layer);
         if (!this.goingDown && var1 < var2 && !var3 && var2 - var1 > 12) {
            this.reason = "Move back onto Y=" + var2 + " before resuming (too far below to tower up).";
            this.chat("Can't resume yet: " + this.reason);
         } else {
            this.reason = "";
            this.action = null;
            this.aim.stop();
            this.section = null;
            this.settle = 0;
            this.sectionActions = 0;
            this.idleTicks = 0;
            this.fallWait = 0;
            this.fallIgnoreUntil = 0L;
            this.tempAt.clear();
            this.minedMiddles.clear();
            this.collectTries.clear();
            this.unconfirmedBridgeSupports.clear();
            this.bridgePlacement = null;
            this.chainPending.clear();
            this.holdFocus();
            this.resumeRecovery = false;
            if (!this.goingDown && this.laneOrder.isEmpty()) {
               this.laneIndex = 0;
               this.laneOrder = this.lanesFromPlayer();
               this.runsActive = true;
               this.runSide = false;
               this.runWay = null;
            }

            this.holdBob();
            this.lastCrawl = null;
            this.crawlRetries = 0;
            BotInput.begin();
            this.stage = AutoAreaDigger.Stage.MOVING;
            dlog("RESUME feet=" + this.feet() + " layer=" + this.layer + " auto=" + this.autoResuming);
            if (!this.autoResuming) {
               this.autoResumes = 0;
            }

            this.autoResumeIn = 0;
            this.chat("Resumed" + (this.skipped.isEmpty() ? "." : " (skipping " + this.skipped.size() + " block(s) that couldn't be cleared)."));
         }
      }
   }

   public void stop() {
      this.autoResumeIn = 0;
      if (this.jobActive) {
         this.chat("Stopped. Not continuing.");
      }

      this.endJob();
      this.stage = AutoAreaDigger.Stage.STOPPED;
      this.reason = "";
   }

   public void resetPoints() {
      this.endJob();
      this.corner1 = this.corner2 = null;
      this.sectionsDone = 0;
      this.restartProgress();
      this.placed.clear();
      this.reason = "";
      this.width = this.height = this.length = 0;
      if (mc.player != null) {
         this.ensureEnabled();
      }

      this.selecting = true;
      this.stage = AutoAreaDigger.Stage.SELECTING;
   }

   public void testWebhook() {
      this.sendDiscord("Test from Auto Area Digger: your webhook works.");
   }

   private void ensureEnabled() {
      if (!this.isEnabled()) {
         this.setEnabled(true, false);
      }
   }

   private void endJob() {
      this.jobActive = false;
      this.halt();
      BotInput.end();
      this.releaseBob();
      this.releaseFocus();
   }

   private void halt() {
      this.finishEating();
      this.finishMend();
      this.action = null;
      this.settle = 0;
      this.aim.stop();
      this.releaseInputs();
      if (mc.interactionManager != null) {
         mc.interactionManager.cancelBlockBreaking();
      }
   }

   private void releaseInputs() {
      BotInput.clear();
      BotInput.sync();
      if (mc.options != null) {
         mc.options.useKey.setPressed(false);
      }
   }

   private void holdFocus() {
      if (this.pauseWas == null) {
         this.pauseWas = mc.options.pauseOnLostFocus;
      }

      mc.options.pauseOnLostFocus = false;
   }

   private void holdBob() {
      if (this.bobWas == null && mc.options != null) {
         this.bobWas = (Boolean)mc.options.getBobView().getValue();
         mc.options.getBobView().setValue(false);
      }
   }

   private void releaseBob() {
      if (this.bobWas != null && mc.options != null) {
         mc.options.getBobView().setValue(this.bobWas);
         this.bobWas = null;
      }
   }

   private void releaseFocus() {
      if (this.pauseWas != null) {
         mc.options.pauseOnLostFocus = this.pauseWas;
         this.pauseWas = null;
      }
   }

   @Override
   protected void onDisable() {
      this.endJob();
      this.selecting = false;
      if (this.stage != AutoAreaDigger.Stage.COMPLETED && this.stage != AutoAreaDigger.Stage.TOTEM_DISCONNECT) {
         this.stage = AutoAreaDigger.Stage.IDLE;
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent var1) {
      this.unconfirmedBridgeSupports.clear();
      this.bridgePlacement = null;
      this.setEnabled(false, false);
   }

   private boolean choosing() {
      return this.isEnabled() && this.selecting && !this.jobActive && mc.currentScreen == null;
   }

   public static boolean onSelectClick(boolean var0) {
      AutoAreaDigger var1 = active;
      if (var1 == null || mc.player == null || !var1.choosing()) {
         return false;
      } else if (!var0 && usableInHand()) {
         return false;
      } else {
         BlockPos var2 = lookedAt();
         if (var2 == null) {
            return false;
         } else {
            if (var0) {
               var1.corner1 = var2;
               var1.pickedLeft = true;
            } else {
               var1.corner2 = var2;
               var1.pickedRight = true;
            }

            var1.reason = "";
            boolean var3 = var1.corner1 != null && var1.corner2 != null;
            if (var3) {
               var1.snapToThrees(var0);
            }

            String var4 = var3 ? var1.validate() : null;
            if (var4 != null) {
               var1.reason = var4;
            }

            if (var4 == null && var1.pickedLeft && var1.pickedRight) {
               var1.stopSelecting();
            }

            mc.player.sendMessage(Text.literal("Auto Area Digger: " + (var4 == null ? var1.sizeText() : var4)), true);
            return true;
         }
      }
   }

   private void snapToThrees(boolean var1) {
      this.measure();
      if (this.width % 3 != 0 || this.height % 3 != 0) {
         BlockPos var2 = var1 ? this.corner1 : this.corner2;
         BlockPos var3 = var1 ? this.corner2 : this.corner1;
         int var4 = var2.getX();
         int var5 = var2.getY();
         int var6 = var2.getZ();
         if (this.width % 3 != 0) {
            int var7 = nearestThree(this.width) - 1;
            if (this.alongX) {
               var6 = var3.getZ() + (var6 >= var3.getZ() ? var7 : -var7);
            } else {
               var4 = var3.getX() + (var4 >= var3.getX() ? var7 : -var7);
            }
         }

         if (this.height % 3 != 0) {
            int var8 = nearestThree(this.height) - 1;
            var5 = var3.getY() + (var5 >= var3.getY() ? var8 : -var8);
            if (var5 < -59) {
               var5 = var3.getY() + var8;
            }
         }

         BlockPos var9 = new BlockPos(var4, var5, var6);
         if (var1) {
            this.corner1 = var9;
         } else {
            this.corner2 = var9;
         }

         this.measure();
      }
   }

   private static int nearestThree(int var0) {
      return Math.max(3, Math.round(var0 / 3.0F) * 3);
   }

   private static BlockPos lookedAt() {
      Camera var0 = mc.gameRenderer.getCamera();
      Vec3d var1 = var0.getCameraPos();
      Vec3d var2 = Vec3d.fromPolar(var0.getPitch(), var0.getYaw());
      BlockHitResult var3 = mc.world
         .raycast(new RaycastContext(var1, var1.add(var2.multiply(160.0)), ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
      return var3 != null && var3.getType() == Type.BLOCK ? var3.getBlockPos().toImmutable() : null;
   }

   private static boolean usableInHand() {
      ItemStack var0 = mc.player.getMainHandStack();
      return !var0.isEmpty() && !(var0.getItem() instanceof BlockItem) && !var0.isIn(ItemTags.PICKAXES)
         ? var0.getItem() instanceof EnderPearlItem || var0.getItem() instanceof ProjectileItem || var0.getUseAction() != UseAction.NONE
         : false;
   }

   public static boolean blocksBreaking() {
      AutoAreaDigger var0 = active;
      return var0 != null && var0.choosing();
   }

   private void measure() {
      this.minX = Math.min(this.corner1.getX(), this.corner2.getX());
      this.minZ = Math.min(this.corner1.getZ(), this.corner2.getZ());
      this.minY = Math.min(this.corner1.getY(), this.corner2.getY());
      this.maxY = Math.max(this.corner1.getY(), this.corner2.getY());
      int var1 = Math.abs(this.corner1.getX() - this.corner2.getX()) + 1;
      int var2 = Math.abs(this.corner1.getZ() - this.corner2.getZ()) + 1;
      this.height = this.maxY - this.minY + 1;
      boolean var3 = mc.player != null && mc.player.getHorizontalFacing().getAxis() == Axis.X;
      this.alongX = this.travel.is("X") || this.travel.is("Facing") && var3;
      if (this.travel.is("Facing") && (this.alongX ? var2 : var1) % 3 != 0 && (this.alongX ? var1 : var2) % 3 == 0) {
         this.alongX = !this.alongX;
      }

      this.length = this.alongX ? var1 : var2;
      this.width = this.alongX ? var2 : var1;
      this.lanes = this.width / 3;
      this.layers = this.height / 3;
   }

   private String validate() {
      if (this.corner1 != null && this.corner2 != null) {
         this.measure();
         if (this.minY < -59) {
            return "The bottom of the area is Y=" + this.minY + ". The whole area must be at Y=-59 and above.";
         } else if (this.width % 3 != 0) {
            return "Width is " + this.width + ". It must be a multiple of 3: try " + nearestThrees(this.width) + ".";
         } else {
            return this.height % 3 != 0 ? "Height is " + this.height + ". It must be a multiple of 3: try " + nearestThrees(this.height) + "." : null;
         }
      } else {
         return "Pick two corners first: left click one block, right click the opposite one.";
      }
   }

   private static String nearestThrees(int var0) {
      return var0 < 3 ? "3" : var0 / 3 * 3 + " or " + (var0 / 3 + 1) * 3;
   }

   private String startPosition() {
      int var1 = this.floorOf(0);
      if (mc.player.getBlockY() != var1) {
         return "Stand with your feet at Y=" + var1 + " (the top layer's floor) to start. You're at Y=" + mc.player.getBlockY() + ".";
      } else {
         AutoAreaDigger.Cell var2 = this.playerCell();
         if (var2.a >= -6 && var2.a < this.width + 6 && var2.k >= -6 && var2.k < this.length + 6) {
            int var3 = (int)this.drillSlot.getValue().floatValue() - 1;
            return !mc.player.getInventory().getStack(var3).isIn(ItemTags.PICKAXES)
               ? "Put your drill pickaxe in hotbar slot " + (var3 + 1) + " (Drill Slot setting)."
               : null;
         } else {
            return "Stand next to the area, or inside it, to start.";
         }
      }
   }

   private int floorOf(int var1) {
      return this.maxY - 2 - var1 * 3;
   }

   private BlockPos at(int var1, int var2, int var3) {
      return this.alongX ? new BlockPos(this.minX + var3, var2, this.minZ + var1) : new BlockPos(this.minX + var1, var2, this.minZ + var3);
   }

   private AutoAreaDigger.Cell cellOf(BlockPos var1) {
      return this.alongX
         ? new AutoAreaDigger.Cell(var1.getZ() - this.minZ, var1.getX() - this.minX)
         : new AutoAreaDigger.Cell(var1.getX() - this.minX, var1.getZ() - this.minZ);
   }

   private AutoAreaDigger.Cell playerCell() {
      return this.cellOf(mc.player.getBlockPos());
   }

   private boolean inside(BlockPos var1) {
      AutoAreaDigger.Cell var2 = this.cellOf(var1);
      return var2.a >= 0 && var2.a < this.width && var2.k >= 0 && var2.k < this.length && var1.getY() >= this.minY && var1.getY() <= this.maxY;
   }

   private Direction travelDirection(int var1) {
      return this.alongX ? (var1 > 0 ? Direction.EAST : Direction.WEST) : (var1 > 0 ? Direction.SOUTH : Direction.NORTH);
   }

   private static boolean clearOfBlocks(BlockPos var0) {
      BlockState var1 = mc.world.getBlockState(var0);
      return var1.getCollisionShape(mc.world, var0).isEmpty();
   }

   private static boolean unbreakable(BlockPos var0) {
      return mc.world.getBlockState(var0).getHardness(mc.world, var0) < 0.0F;
   }

   private boolean standable(BlockPos var1) {
      return !this.unconfirmedBridgeSupports.contains(var1) && solidSupport(var1, mc.world.getBlockState(var1));
   }

   private static boolean solidSupport(BlockPos var0, BlockState var1) {
      return !var1.getCollisionShape(mc.world, var0).isEmpty() && var1.getFluidState().isEmpty();
   }

   private List<BlockPos> remaining(AutoAreaDigger.Section var1) {
      List<BlockPos> var2 = new ArrayList<>(9);
      int var3 = this.floorOf(var1.layer);

      for (int var4 = var1.lane * 3; var4 < var1.lane * 3 + 3; var4++) {
         for (int var5 = var3; var5 < var3 + 3; var5++) {
            BlockPos var6 = this.at(var4, var5, var1.k);
            if (!clearOfBlocks(var6) && !unbreakable(var6) && !this.skipped.contains(var6)) {
               var2.add(var6);
            }
         }
      }

      return var2;
   }

   private BlockPos middle(AutoAreaDigger.Section var1) {
      return this.at(var1.lane * 3 + 1, this.floorOf(var1.layer) + 1, var1.k);
   }

   private boolean walkable(AutoAreaDigger.Cell var1, int var2) {
      BlockPos var3 = this.at(var1.a, var2, var1.k);
      return clearOfBlocks(var3) && clearOfBlocks(var3.up()) && this.standable(var3.down());
   }

   private List<AutoAreaDigger.Cell> route(AutoAreaDigger.Cell var1, AutoAreaDigger.Cell var2, int var3) {
      if (var1.equals(var2)) {
         return new ArrayList<>();
      } else {
         HashMap var4 = new HashMap();
         ArrayDeque var5 = new ArrayDeque();
         var5.add(var1);
         var4.put(var1, var1);
         int[][] var6 = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

         while (!var5.isEmpty()) {
            AutoAreaDigger.Cell var7 = (AutoAreaDigger.Cell)var5.poll();
            if (var7.equals(var2)) {
               break;
            }

            for (int[] var11 : var6) {
               AutoAreaDigger.Cell var12 = new AutoAreaDigger.Cell(var7.a + var11[0], var7.k + var11[1]);
               if (var12.a >= -6
                  && var12.a < this.width + 6
                  && var12.k >= -6
                  && var12.k < this.length + 6
                  && !var4.containsKey(var12)
                  && this.walkable(var12, var3)) {
                  var4.put(var12, var7);
                  var5.add(var12);
               }
            }
         }

         if (!var4.containsKey(var2)) {
            return null;
         } else {
            ArrayList var13 = new ArrayList();

            for (AutoAreaDigger.Cell var14 = var2; !var14.equals(var1); var14 = (AutoAreaDigger.Cell)var4.get(var14)) {
               var13.add(0, var14);
            }

            return var13;
         }
      }
   }

   private List<Integer> lanesFromPlayer() {
      AutoAreaDigger.Cell var1 = this.playerCell();
      int var2 = MathHelper.clamp(var1.a / 3, 0, this.lanes - 1);
      boolean var3 = var2 <= (this.lanes - 1) / 2;
      List<Integer> var4 = new ArrayList<>();

      for (int var5 = 0; var5 < this.lanes; var5++) {
         var4.add(var5);
      }

      var4.sort(Comparator.comparingInt(var1x -> var3 ? var1x : -var1x));
      return var4;
   }

   @EventHandler
   public void onTick(EventTick var1) {
      this.catchFall();
      this.tickJob();
      if (this.jobActive && this.stage != AutoAreaDigger.Stage.PAUSED) {
         BotInput.sync();
      }
   }

   private void catchFall() {
      if (this.jobActive
         && this.stage != AutoAreaDigger.Stage.PAUSED
         && this.stage != AutoAreaDigger.Stage.TOWERING
         && mc.player != null
         && mc.world != null
         && mc.player.isOnGround()
         && !mc.player.isTouchingWater()) {
         int var1 = this.goingDown ? this.floorOf(this.layer + 1) : this.floorOf(this.layer);
         int var2 = mc.player.getBlockY();
         if (var2 < var1) {
            boolean var3 = !this.goingDown && this.layer + 1 < this.layers && var2 == this.floorOf(this.layer + 1) && this.layerClear(this.layer);
            if (!var3) {
               this.finishEating();
               this.action = null;
               this.settle = 0;
               this.releaseInputs();
               this.recoverFromFall(var1);
            }
         }
      }
   }

   private void tickJob() {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         if (!this.jobActive) {
            if (this.selecting && this.corner1 != null && this.corner2 != null) {
               this.measure();
            }
         } else if (this.stage == AutoAreaDigger.Stage.PAUSED) {
            this.countProgress();
            if (this.autoResumeIn > 0 && --this.autoResumeIn == 0) {
               dlog("AUTO RESUME now at " + this.feet());
               this.autoResuming = true;
               this.resume();
               this.autoResuming = false;
            }
         } else if (mc.player.isDead()) {
            this.pause(
               "You died at " + mc.player.getBlockPos().toShortString() + ". Get your tools back, stand on the floor of the layer and press Resume."
            );
         } else {
            this.countProgress();
            if (++this.heartbeat % 100 == 0) {
               dlog(
                  "BEAT stage="
                     + this.stage
                     + " feet="
                     + this.feet()
                     + " y="
                     + String.format("%.2f", mc.player.getY())
                     + " ground="
                     + mc.player.isOnGround()
                     + " layer="
                     + this.layer
                     + "/"
                     + this.layers
                     + " runsActive="
                     + this.runsActive
                     + " runWay="
                     + this.runWay
                     + " runStop="
                     + this.runStop
                     + " section="
                     + this.section
                     + " action="
                     + (this.action != null)
                     + " held="
                     + mc.player.getMainHandStack().getItem()
                     + " leftover="
                     + this.leftoverPass
                     + " skipped="
                     + this.skipped.size()
                     + " "
                     + this.progressPercent()
                     + "%"
               );
            }

            if (mc.currentScreen == null && this.watchdog()) {
               return;
            }

            if (mc.currentScreen != null) {
               if (this.foodHotbar >= 0) {
                  this.finishEating();
                  this.action = null;
                  this.stage = AutoAreaDigger.Stage.MOVING;
               }

               this.releaseInputs();
            } else if (!this.recoverCrawl()
               && (this.stage == AutoAreaDigger.Stage.CRAWL_RECOVERY || !this.digOut() && !this.startEatingIfNeeded() && !this.mendDuringRun())) {
               if (this.settle > 0) {
                  this.settle--;
               } else if (this.action != null) {
                  if (this.action.tick()) {
                     this.action = null;
                     this.releaseInputs();
                  }
               } else {
                  this.decide();
               }
            }
         }
      }
   }

   private boolean crawlingOnLand() {
      return mc.player.getPose() == EntityPose.SWIMMING && !mc.player.isTouchingWater() && !mc.player.isInLava();
   }

   private boolean recoverCrawl() {
      if (this.stage != AutoAreaDigger.Stage.CRAWL_RECOVERY && this.crawlingOnLand()) {
         BlockPos var1 = mc.player.getBlockPos();
         if (this.lastCrawl == null || this.lastCrawl.getManhattanDistance(var1) > 2) {
            this.crawlRetries = 0;
         }

         this.lastCrawl = var1;
         if (++this.crawlRetries > 3) {
            this.pause("Still getting stuck crawling at " + var1.toShortString() + " after three retries.");
            return true;
         } else {
            Direction var2 = this.runWay == null ? mc.player.getHorizontalFacing() : this.runWay;
            BlockPos var3 = var1.offset(var2.getOpposite());
            int var4 = var1.getY();
            if (!this.walkable(this.cellOf(var3), var4)) {
               this.pause("No clear, supported space to back into from " + var1.toShortString() + ".");
               return true;
            } else {
               this.finishEating();
               this.finishMend();
               this.releaseInputs();
               mc.interactionManager.cancelBlockBreaking();
               this.aim.stop();
               this.settle = 0;
               this.stage = AutoAreaDigger.Stage.CRAWL_RECOVERY;
               this.action = this.backOutOfCrawl(var3, var2);
               return true;
            }
         }
      } else {
         return false;
      }
   }

   private AutoAreaDigger.Action backOutOfCrawl(BlockPos var1, Direction var2) {
      int[] var3 = new int[]{0};
      return () -> {
         if (this.walkable(this.cellOf(var1), var1.getY()) && ++var3[0] <= 65) {
            double var4 = (mc.player.getX() - var1.getX() - 0.5) * var2.getOffsetX()
               + (mc.player.getZ() - var1.getZ() - 0.5) * var2.getOffsetZ();
            if (var4 <= 0.18 && !this.crawlingOnLand()) {
               this.releaseInputs();
               this.stage = AutoAreaDigger.Stage.MOVING;
               this.settle = 4;
               return true;
            } else {
               float var6 = var2.getPositiveHorizontalDegrees();
               this.aim.look(var6, 8.0F);
               this.key(1, var4 > 0.18 && Math.abs(MathHelper.wrapDegrees(var6 - mc.player.getYaw())) < 6.0F);
               return false;
            }
         } else {
            this.pause("Couldn't back out of the crawl at " + this.lastCrawl.toShortString() + ".");
            return true;
         }
      };
   }

   private void act(AutoAreaDigger.Stage var1, AutoAreaDigger.Action var2) {
      dlog(
         "ACT "
            + var1
            + " from "
            + where()
            + " feet="
            + this.feet()
            + " layer="
            + this.layer
            + " runWay="
            + this.runWay
            + " leftover="
            + this.leftoverPass
            + " n="
            + this.sectionActions
      );
      this.stage = var1;
      this.action = var2;
      if (++this.sectionActions > 40) {
         this.sectionActions = 0;
         List<BlockPos> var3 = this.section != null ? this.remaining(this.section) : List.of();
         if (var3.isEmpty()) {
            this.chat("Too many retries around " + mc.player.getBlockPos().toShortString() + ". Switching to block-by-block cleanup.");
            this.endRuns();
         } else {
            for (BlockPos var5 : var3) {
               this.skipped.add(var5.toImmutable());
            }

            this.chat("Too many retries around " + var3.get(0).toShortString() + ". Skipping " + var3.size() + " block(s) there and moving on.");
            this.section = null;
         }

         this.action = null;
         this.releaseInputs();
         this.stage = AutoAreaDigger.Stage.MOVING;
      }
   }

   private void decide() {
      if (!this.drillPickaxeMissing() && !this.mendIfNeeded()) {
         if (!this.goingDown && mc.player.isOnGround() && mc.player.getBlockY() < this.floorOf(this.layer)) {
            this.recoverFromFall(this.floorOf(this.layer));
            return;
         }

         if (this.goingDown) {
            this.goDownALayer();
            return;
         }

         if (this.recoverResumedRun()) {
            return;
         }

         if (!this.handleGravel()) {
            if (this.runsActive) {
               this.nextRun();
            } else if (!this.collect() && !this.looseBlocks()) {
               if (this.runsBackAfterSection && this.section != null && this.remaining(this.section).isEmpty()) {
                  this.runsBackAfterSection = false;
                  this.section = null;
                  this.laneIndex = 0;
                  this.laneOrder = this.lanesFromPlayer();
                  this.runsActive = true;
                  return;
               }

               if (this.section == null || this.remaining(this.section).isEmpty()) {
                  this.section = this.pick();
                  this.sectionActions = 0;
                  this.drillTries = 0;
                  this.tempTries = 0;
               }

               if (this.action == null && this.stage != AutoAreaDigger.Stage.PAUSED) {
                  if (this.section == null) {
                     this.nextLaneOrLayer();
                  } else {
                     this.work(this.section);
                  }
               }
            }
         }
      }
   }

   private boolean recoverResumedRun() {
      if (!this.resumeRecovery) {
         return false;
      } else {
         if (this.section == null || this.remaining(this.section).isEmpty()) {
            this.section = null;
            if (!this.resumeRunHasWork()) {
               this.section = this.pick(false);
            }

            if (this.section == null) {
               this.resumeRecovery = false;
               this.sectionActions = 0;
               return false;
            }

            this.sectionActions = 0;
            this.drillTries = 0;
            this.tempTries = 0;
         }

         if (this.standFor(this.section) == null) {
            this.section = null;
            this.resumeRecovery = false;
            this.sectionActions = 0;
            return false;
         } else {
            if (!this.handleGravel()) {
               this.work(this.section);
            }

            return true;
         }
      }
   }

   private boolean resumeRunHasWork() {
      if (this.runWay != null && this.runStop != null) {
         AutoAreaDigger.Cell var1 = this.playerCell();
         boolean var2 = this.runWay.getAxis() == (this.alongX ? Axis.X : Axis.Z);
         AutoAreaDigger.Cell var3 = var2 ? new AutoAreaDigger.Cell(this.runStop.a, var1.k) : new AutoAreaDigger.Cell(var1.a, this.runStop.k);
         BlockPos var4 = this.at(var3.a, this.floorOf(this.layer) + 1, var3.k).offset(this.runWay);
         return this.inside(var4) && this.faceLeft(var4, this.runWay) > 0;
      } else {
         return false;
      }
   }

   private boolean looseBlocks() {
      return this.looseBlocks(-1);
   }

   private void reportLaneTemps(int lane) {
      int floor = this.floorOf(this.layer);

      for (Entry<BlockPos, AutoAreaDigger.Purpose> e : this.placed.entrySet()) {
         BlockPos p = e.getKey();
         if (e.getValue() == AutoAreaDigger.Purpose.DRILL_ACTIVATION
            && p.getY() >= floor
            && p.getY() <= floor + 2
            && this.inside(p)
            && this.cellOf(p).a / 3 == lane
            && !clearOfBlocks(p)) {
            dlog("LANE CHECK temp block still at " + p.toShortString());
         }
      }
   }

   private boolean looseBlocks(int onlyLane) {
      Vec3d var1 = mc.player.getEyePos();
      BlockPos var2 = null;
      double var3 = Double.MAX_VALUE;

      for (int var5 = 0; var5 < this.lanes; var5++) {
         if (onlyLane < 0 || var5 == onlyLane) {
            for (int var6 = 0; var6 < this.length; var6++) {
               List<BlockPos> var7 = this.remaining(new AutoAreaDigger.Section(var5, this.layer, var6));

               for (BlockPos var9 : var7) {
                  if (var7.size() == 1 || amethyst(var9)) {
                     double var10 = var1.squaredDistanceTo(Vec3d.ofCenter(var9));
                     if (var10 < var3) {
                        var3 = var10;
                        var2 = var9;
                     }
                  }
               }
            }
         }
      }

      if (var2 == null) {
         return false;
      } else if (var3 <= 19.360000000000003 && this.looseTries.merge(var2.toImmutable(), 1, Integer::sum) > 10) {
         this.skipped.add(var2.toImmutable());
         dlog("SKIP loose " + var2.toShortString() + " " + mc.world.getBlockState(var2).getBlock());
         return false;
      } else {
         int var19 = this.toolFor(var2);
         if (var19 < 0) {
            return true;
         } else if (var3 <= 19.360000000000003) {
            this.sectionActions = 0;
            this.act(AutoAreaDigger.Stage.CLEANUP, amethyst(var2) ? this.breakCrystalHere(var2, var19) : this.mine(var2, var19, null, 500));
            return true;
         } else {
            int var20 = this.floorOf(this.layer);
            AutoAreaDigger.Cell var21 = this.playerCell();
            AutoAreaDigger.Cell var22 = this.cellOf(var2);

            for (AutoAreaDigger.Cell var12 : new AutoAreaDigger.Cell[]{
               var22,
               new AutoAreaDigger.Cell(var22.a + 1, var22.k),
               new AutoAreaDigger.Cell(var22.a - 1, var22.k),
               new AutoAreaDigger.Cell(var22.a, var22.k + 1),
               new AutoAreaDigger.Cell(var22.a, var22.k - 1)
            }) {
               if (this.walkable(var12, var20)) {
                  List<AutoAreaDigger.Cell> var13 = this.route(var21, var12, var20);
                  if (var13 != null && !var13.isEmpty()) {
                     ArrayList var14 = new ArrayList();
                     Vec3d var15 = Vec3d.ofCenter(var2);

                     for (AutoAreaDigger.Cell var17 : var13) {
                        var14.add(var17);
                        BlockPos var18 = this.at(var17.a, var20, var17.k);
                        if (var15.squaredDistanceTo(var18.getX() + 0.5, var18.getY() + 1.62, var18.getZ() + 0.5) <= 11.559999999999999) {
                           break;
                        }
                     }

                     this.sectionActions = 0;
                     this.act(AutoAreaDigger.Stage.MOVING, this.walk(var14));
                     return true;
                  }
               }
            }

            return false;
         }
      }
   }

   private boolean gravelFace(BlockPos mid, Direction way) {
      if (this.layer != 0) {
         return false;
      } else {
         for (int up = 0; up <= 5; up++) {
            BlockPos above = mid.up(up);
            if (isFalling(above)) {
               return true;
            }

            if (up > 0 && !clearOfBlocks(above)) {
               return false;
            }
         }

         return false;
      }
   }

   private boolean watchdog() {
      BlockPos feet = mc.player.getBlockPos();
      boolean busyOnPurpose = this.stage == AutoAreaDigger.Stage.EATING || this.stage == AutoAreaDigger.Stage.MENDING;
      if (!busyOnPurpose && feet.equals(this.watchFeet) && this.sectionsDone == this.watchDone) {
         if (++this.watchTicks < 400) {
            return false;
         } else {
            this.watchTicks = 0;
            if (++this.watchTrips >= 3) {
               this.watchTrips = 0;
               this.pause("Stuck at " + feet.toShortString() + " during " + this.stage.label + ". Nothing has changed for 20 seconds.");
               return true;
            } else {
               this.chat("Nothing changed for 20 seconds at " + feet.toShortString() + ", trying something else.");
               dlog("watchdog tripped at " + feet.toShortString() + " stage=" + this.stage + " runWay=" + this.runWay + " clearing=" + this.clearingGravel);
               this.action = null;
               this.settle = 0;
               this.clearingGravel = false;
               this.gravelTarget = null;
               this.releaseInputs();
               this.endRuns();
               this.section = null;
               this.laneIndex = 0;
               this.laneOrder = this.lanesFromPlayer();
               this.runsActive = true;
               return true;
            }
         }
      } else {
         this.watchFeet = feet;
         this.watchDone = this.sectionsDone;
         this.watchTicks = 0;
         return false;
      }
   }

   private boolean gravelInTheWay(Direction way) {
      if (this.layer != 0) {
         return false;
      } else {
         BlockPos feet = mc.player.getBlockPos();
         BlockPos low = feet.offset(way);
         BlockPos mid = low.up();
         BlockPos block = this.inside(mid) && isFalling(mid)
            ? mid
            : (
               this.inside(low) && isFalling(low)
                  ? low
                  : (
                     this.inside(feet.down()) && feet.down().getY() >= this.floorOf(this.layer) && isFalling(feet.down())
                        ? feet.down()
                        : null
                  )
            );
         if (block == null) {
            Direction across = way.rotateYClockwise();
            Vec3d eye = mc.player.getEyePos();
            double bestDist = 20.0;

            for (int ahead = 1; ahead <= 2; ahead++) {
               for (int side = -1; side <= 1; side++) {
                  for (int up = -1; up <= 1; up++) {
                     BlockPos piece = feet.offset(way, ahead).offset(across, side).up(up + 1);
                     if (this.inside(piece) && isFalling(piece) && !this.skipped.contains(piece)) {
                        Vec3d point = this.bestMinePoint(piece);
                        if (point != null && eye.squaredDistanceTo(point) < bestDist) {
                           bestDist = eye.squaredDistanceTo(point);
                           block = piece.toImmutable();
                        }
                     }
                  }
               }
            }
         }

         if (block == null && clearOfBlocks(mid)) {
            Direction across = way.rotateYClockwise();

            for (int side = -1; side <= 1 && block == null; side++) {
               for (int upx = 1; upx >= -1 && block == null; upx--) {
                  BlockPos piece = mid.offset(across, side).up(upx);
                  if (this.inside(piece) && isFalling(piece) && !this.skipped.contains(piece) && this.bestMinePoint(piece) != null) {
                     block = piece;
                  }
               }
            }
         }

         if (block != null) {
            if (!block.equals(this.gravelTarget)) {
               dlog("GRAVEL in the way " + block.toShortString() + " feet=" + this.feet() + " way=" + way);
            }

            this.clearingGravel = true;
            this.gravelTarget = block.toImmutable();
         }

         return block != null;
      }
   }

   private boolean properHole(BlockPos mid, Direction way) {
      if (!this.minedMiddles.contains(mid) && clearOfBlocks(mid) && this.faceLeft(mid, way) >= 2) {
         Direction across = way.rotateYClockwise();

         for (int side = -1; side <= 1; side++) {
            for (int up = -1; up <= 1; up++) {
               if (isFalling(mid.offset(across, side).up(up))) {
                  return false;
               }
            }
         }

         return !this.gravelFace(mid, way);
      } else {
         return false;
      }
   }

   private boolean mendDuringRun() {
      if (this.action != null && this.settle <= 0 && mc.player.isOnGround() && this.autoMend.getValue()) {
         switch (this.stage) {
            case MOVING:
            case DRILLING:
            case CLEANUP:
            case TURNING:
               if (this.lowPickaxe() >= 0 && this.xpCount() != 0) {
                  this.action = null;
                  return this.mendIfNeeded();
               }

               return false;
            case COLLECTING:
            case BRIDGING:
            case GRAVEL:
            case TEMP_MIDDLE:
            default:
               return false;
         }
      } else {
         return false;
      }
   }

   private boolean startEatingIfNeeded() {
      if (this.foodRetryTicks > 0) {
         this.foodRetryTicks--;
      }

      if (this.foodHotbar < 0
         && this.foodRetryTicks <= 0
         && this.settle <= 0
         && mc.player.isOnGround()
         && !mc.player.isUsingItem()
         && mc.player.getHungerManager().getFoodLevel() <= (this.eatMore ? 13 : 6)) {
         if (this.action != null) {
            switch (this.stage) {
               case MOVING:
               case COLLECTING:
               case GRAVEL:
               case DRILLING:
               case CLEANUP:
               case TURNING:
                  break;
               case BRIDGING:
               case TEMP_MIDDLE:
               default:
                  return false;
            }
         }

         int var1 = this.findFoodSlot();
         if (var1 < 0) {
            this.foodRetryTicks = 20;
            this.eatMore = false;
            if (!this.warnedNoFood) {
               this.warnedNoFood = true;
               this.chat("Hungry and there's no food in your inventory. Add some and it will eat.");
            }

            return false;
         } else {
            int var2 = var1 < 9 ? var1 : this.freeHotbarSlot();
            if (var2 < 0) {
               this.foodRetryTicks = 20;
               return false;
            } else {
               this.releaseInputs();
               mc.interactionManager.cancelBlockBreaking();
               this.aim.stop();
               PlayerInventory var3 = mc.player.getInventory();
               this.foodReturnSlot = var3.getSelectedSlot();
               this.foodHotbar = var2;
               if (var1 >= 9) {
                  this.foodInventory = var1;
                  mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, var1, var2, SlotActionType.SWAP, mc.player);
               }

               var3.setSelectedSlot(var2);
               this.stage = AutoAreaDigger.Stage.EATING;
               this.action = this.eatAction();
               return true;
            }
         }
      } else {
         if (mc.player != null && mc.player.getHungerManager().getFoodLevel() > 13) {
            this.eatMore = false;
            this.warnedNoFood = false;
         }

         return false;
      }
   }

   private int findFoodSlot() {
      int var1 = -1;
      int var2 = 0;

      for (int var3 = 0; var3 < 36; var3++) {
         ItemStack var4 = mc.player.getInventory().getStack(var3);
         FoodComponent var5 = (FoodComponent)var4.get(DataComponentTypes.FOOD);
         int foodValue = var5 == null ? 0 : (var4.isOf(Items.GOLDEN_APPLE) ? 1 : var5.nutrition());
         if (foodValue > var2) {
            String var6 = Registries.ITEM.getId(var4.getItem()).toString();
            if (!var6.equals("minecraft:rotten_flesh")
               && !var6.equals("minecraft:spider_eye")
               && !var6.equals("minecraft:poisonous_potato")
               && !var6.equals("minecraft:pufferfish")
               && !var6.equals("minecraft:chicken")
               && !var6.equals("minecraft:chorus_fruit")
               && !var6.equals("minecraft:enchanted_golden_apple")) {
               var1 = var3;
               var2 = foodValue;
            }
         }
      }

      return var1;
   }

   private AutoAreaDigger.Action eatAction() {
      int var1 = mc.player.getHungerManager().getFoodLevel();
      int[] var2 = new int[]{0};
      return () -> {
         if (mc.player.getHungerManager().getFoodLevel() <= var1 && ++var2[0] <= 80) {
            if (mc.player.isUsingItem()) {
               mc.options.useKey.setPressed(true);
            } else {
               mc.options.useKey.setPressed(false);
               if (var2[0] % 8 == 1 && mc.player.getMainHandStack().get(DataComponentTypes.FOOD) != null) {
                  mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                  mc.options.useKey.setPressed(mc.player.isUsingItem());
               }
            }

            return false;
         } else {
            this.finishEating();
            this.eatMore = true;
            if (var2[0] > 80) {
               this.foodRetryTicks = 100;
            }

            this.stage = AutoAreaDigger.Stage.MOVING;
            this.settle = mc.player.getHungerManager().getFoodLevel() <= 13 ? 0 : 2;
            return true;
         }
      };
   }

   private void finishEating() {
      if (this.foodHotbar >= 0) {
         mc.options.useKey.setPressed(false);
         if (mc.player != null && mc.interactionManager != null) {
            if (mc.player.isUsingItem()) {
               mc.interactionManager.stopUsingItem(mc.player);
            }

            if (this.foodInventory >= 0 && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
               mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, this.foodInventory, this.foodHotbar, SlotActionType.SWAP, mc.player);
            }

            mc.player.getInventory().setSelectedSlot(this.foodReturnSlot);
         }

         this.foodInventory = this.foodHotbar = this.foodReturnSlot = -1;
         this.foodRetryTicks = 10;
      }
   }

   private boolean mendIfNeeded() {
      if (!this.autoMend.getValue()) {
         return false;
      } else {
         int var1 = this.lowPickaxe();
         if (var1 < 0) {
            this.mendWarned = false;
            return false;
         } else if (this.xpCount() == 0) {
            if (!this.mendWarned) {
               this.mendWarned = true;
               ItemStack var2 = mc.player.getInventory().getStack(var1);
               this.pause(
                  "Pickaxe in slot "
                     + (var1 + 1)
                     + " is down to "
                     + (var2.getMaxDamage() - var2.getDamage())
                     + " durability and there are no XP bottles. Add some and press Resume."
               );
               return true;
            } else {
               return false;
            }
         } else {
            this.releaseInputs();
            mc.interactionManager.cancelBlockBreaking();
            this.aim.stop();
            this.mendReturnSlot = mc.player.getInventory().getSelectedSlot();
            this.mendSlot = var1;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, 36 + var1, 40, SlotActionType.SWAP, mc.player);
            this.stage = AutoAreaDigger.Stage.MENDING;
            this.action = this.mendAction();
            this.settle = 6;
            return true;
         }
      }
   }

   private int lowPickaxe() {
      int var1 = (int)this.drillSlot.getValue().floatValue() - 1;
      int var2 = (int)this.normalSlot.getValue().floatValue() - 1;
      int var3 = Math.round(this.mendAt.getValue());

      for (int var7 = 0; var7 < 9; var7++) {
         if (var7 >= 0 && var7 < 9) {
            ItemStack var8 = mc.player.getInventory().getStack(var7);
            if (var8.isIn(ItemTags.PICKAXES) && var8.isDamageable() && var8.getMaxDamage() - var8.getDamage() < var3 && hasMending(var8)) {
               return var7;
            }
         }
      }

      return -1;
   }

   private AutoAreaDigger.Action mendAction() {
      int[] var1 = new int[]{0, 0, 0, -1};
      return () -> {
         if (var1[0] > 0) {
            var1[0]--;
            return false;
         } else {
            ItemStack var2 = mc.player.getOffHandStack();
            boolean var3 = !var2.isDamageable() || var2.getDamage() == 0;
            int var4 = mc.world.getEntitiesByClass(ExperienceOrbEntity.class, mc.player.getBoundingBox().expand(8.0), var0 -> true).size();
            if (!var3 && (var4 > 12 || var4 > 0 && this.xpCount() == 0) && ++var1[1] < 240) {
               return false;
            } else {
               var1[1] = 0;
               if (!var3 && var2.getDamage() != var1[3]) {
                  var1[3] = var2.getDamage();
                  var1[2] = 0;
               }

               if (!var3 && var1[2] < 40) {
                  int var5 = this.xpSlot();
                  if (var5 >= 0) {
                     this.holdSlot(var5);
                     if (this.aim.look(mc.player.getYaw(), 80.0F)) {
                        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                        var1[2]++;
                     }

                     var1[0] = 1;
                     return false;
                  }
               }

               this.finishMend();
               this.settle = 10;
               return true;
            }
         }
      };
   }

   private int xpSlot() {
      for (int var1 = 0; var1 < 9; var1++) {
         if (var1 != this.mendSlot && mc.player.getInventory().getStack(var1).isOf(Items.EXPERIENCE_BOTTLE)) {
            return var1;
         }
      }

      for (int var3 = 9; var3 < 36; var3++) {
         if (mc.player.getInventory().getStack(var3).isOf(Items.EXPERIENCE_BOTTLE)) {
            int var2 = this.freeHotbarSlot();
            if (var2 >= 0 && var2 != this.mendSlot) {
               mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, var3, var2, SlotActionType.SWAP, mc.player);
               return var2;
            }

            return -1;
         }
      }

      return -1;
   }

   private int xpCount() {
      int var1 = 0;

      for (int var2 = 0; var2 < 36; var2++) {
         ItemStack var3 = mc.player.getInventory().getStack(var2);
         if (var3.isOf(Items.EXPERIENCE_BOTTLE)) {
            var1 += var3.getCount();
         }
      }

      return var1;
   }

   private void finishMend() {
      if (this.mendSlot >= 0 && mc.player != null && mc.interactionManager != null) {
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, 36 + this.mendSlot, 40, SlotActionType.SWAP, mc.player);
         if (this.mendReturnSlot >= 0) {
            mc.player.getInventory().setSelectedSlot(this.mendReturnSlot);
         }
      }

      this.mendSlot = -1;
      this.mendReturnSlot = -1;
   }

   private static boolean hasMending(ItemStack var0) {
      return var0.getEnchantments().getEnchantments().stream().anyMatch(var0x -> var0x.matchesKey(Enchantments.MENDING));
   }

   private boolean drillPickaxeMissing() {
      int var1 = (int)this.drillSlot.getValue().floatValue() - 1;
      if (mc.player.getInventory().getStack(var1).isIn(ItemTags.PICKAXES)) {
         return false;
      } else {
         this.pause("The drill pickaxe isn't in hotbar slot " + (var1 + 1) + ".");
         return true;
      }
   }

   private boolean layerClear(int var1) {
      for (int var2 = 0; var2 < this.lanes; var2++) {
         for (int var3 = 0; var3 < this.length; var3++) {
            if (!this.remaining(new AutoAreaDigger.Section(var2, var1, var3)).isEmpty()) {
               return false;
            }
         }
      }

      return true;
   }

   private AutoAreaDigger.Section pick() {
      return this.pick(true);
   }

   private AutoAreaDigger.Section pick(boolean var1) {
      AutoAreaDigger.Cell var2 = this.playerCell();
      List<AutoAreaDigger.Section> var3 = new ArrayList<>();

      for (int var4 = 0; var4 < this.lanes; var4++) {
         for (int var5 = 0; var5 < this.length; var5++) {
            AutoAreaDigger.Section var6 = new AutoAreaDigger.Section(var4, this.layer, var5);
            if (!this.remaining(var6).isEmpty()) {
               var3.add(var6);
            }
         }
      }

      if (var3.isEmpty()) {
         return null;
      } else {
         var3.sort(Comparator.comparingInt(var1x -> Math.abs(var1x.k - var2.k) + Math.abs(var1x.lane * 3 + 1 - var2.a)));

         for (AutoAreaDigger.Section var9 : var3) {
            if (this.standFor(var9) != null) {
               return var9;
            }
         }

         if (!var1) {
            return null;
         } else {
            AutoAreaDigger.Section var8 = var3.get(0);
            int var10 = var2.k <= (this.length - 1) / 2 ? 0 : this.length - 1;
            this.openTo(new AutoAreaDigger.Cell(var8.lane * 3 + 1, var10));
            return null;
         }
      }
   }

   private AutoAreaDigger.Cell standFor(AutoAreaDigger.Section var1) {
      int var2 = this.floorOf(var1.layer);
      AutoAreaDigger.Cell var3 = this.playerCell();
      int var4 = var1.lane * 3 + 1;
      AutoAreaDigger.Cell var5 = new AutoAreaDigger.Cell(var4, var1.k - 1);
      AutoAreaDigger.Cell var6 = new AutoAreaDigger.Cell(var4, var1.k + 1);
      boolean var7 = Math.abs(var5.k - var3.k) <= Math.abs(var6.k - var3.k);

      for (AutoAreaDigger.Cell var11 : var7 ? new AutoAreaDigger.Cell[]{var5, var6} : new AutoAreaDigger.Cell[]{var6, var5}) {
         if (var11.equals(var3) && mc.player.isOnGround()) {
            return var11;
         }

         if (this.walkable(var11, var2) && this.route(var3, var11, var2) != null) {
            return var11;
         }
      }

      return null;
   }

   private void nextLaneOrLayer() {
      if (this.action == null && this.stage != AutoAreaDigger.Stage.PAUSED) {
         if (!this.layerClear(this.layer)) {
            if (++this.idleTicks > 100) {
               this.idleTicks = 0;
               int var1 = this.skipLayerLeftovers(this.layer);
               this.chat(
                  "Can't reach " + var1 + " block(s) left in this layer from " + mc.player.getBlockPos().toShortString() + ". Skipping them and moving on."
               );
            }
         } else {
            this.idleTicks = 0;
            if (this.layer + 1 < this.layers) {
               this.goDownALayer();
            } else {
               this.finish();
            }
         }
      }
   }

   private void goDownALayer() {
      BlockPos var1 = mc.player.getBlockPos();
      int var2 = this.floorOf(this.layer + 1);
      int var3 = var1.getY();
      if (var3 < var2) {
         if (mc.player.isOnGround()) {
            this.recoverFromFall(var2);
         }
      } else if (mc.player.isOnGround()) {
         if (!this.goingDown && var3 == this.floorOf(this.layer)) {
            AutoAreaDigger.Cell var4 = this.playerCell();
            AutoAreaDigger.Cell var5 = this.pickShaft(var4);
            if (var5 == null) {
               this.pause("Every corner I tried to dig down from was blocked. Dig a way down to Y=" + var2 + " yourself, then press Resume.");
               return;
            }

            int var6 = var5.k;
            if (!var4.equals(var5)) {
               this.openTo(var5);
               return;
            }

            this.downWay = this.travelDirection(var6 == 0 ? 1 : -1);
         }

         if (var3 == var2) {
            this.layer++;
            this.leftoverPass = false;
            this.crystalTried.clear();
            this.crystalMisses.clear();
            this.runsBackAfterSection = false;
            this.goingDown = false;
            this.laneIndex = 0;
            this.laneOrder = this.lanesFromPlayer();
            this.runsActive = true;
            this.runSide = false;
            this.runWay = null;
            this.section = null;
         } else {
            this.goingDown = true;
            if (mc.player.isOnGround()) {
               BlockPos var7 = var1.down();
               if (!clearOfBlocks(var7)) {
                  if (unbreakable(var7)) {
                     this.pause("Bedrock at " + var7.toShortString() + " blocks the way down to the next layer.");
                  } else if (this.skipped.contains(var7)) {
                     this.abandonShaft();
                  } else if (var1.getY() - var2 == 1) {
                     if (this.buildingBlocks() == 0) {
                        this.pause("Building blocks are required to finish going down. Add some, then press Resume.");
                     } else {
                        this.act(AutoAreaDigger.Stage.LAYER_CHANGE, this.tower(var1.getY() + 1));
                     }
                  } else {
                     this.act(AutoAreaDigger.Stage.LAYER_CHANGE, this.drillBelow(var7, this.downWay));
                  }
               }
            }
         }
      }
   }

   private boolean enterExistingDrop(int var1, int var2) {
      AutoAreaDigger.Cell var3 = this.playerCell();
      List<AutoAreaDigger.Cell> var4 = new ArrayList<>();

      for (int var5 = 0; var5 < this.width; var5++) {
         for (int var6 = 0; var6 < this.length; var6++) {
            AutoAreaDigger.Cell var7 = new AutoAreaDigger.Cell(var5, var6);
            if (this.safeDrop(var7, var1, var2)) {
               var4.add(var7);
            }
         }
      }

      if (var4.isEmpty()) {
         return false;
      } else {
         var4.sort(Comparator.comparingInt(var1x -> Math.abs(var1x.a - var3.a) + Math.abs(var1x.k - var3.k)));

         for (AutoAreaDigger.Cell var13 : var4) {
            if (var3.equals(var13)) {
               this.goingDown = true;
               this.act(AutoAreaDigger.Stage.LAYER_CHANGE, this.nudge());
               return true;
            }

            List var14 = null;
            AutoAreaDigger.Cell var8 = null;

            for (AutoAreaDigger.Cell var10 : List.of(
               new AutoAreaDigger.Cell(var13.a - 1, var13.k),
               new AutoAreaDigger.Cell(var13.a + 1, var13.k),
               new AutoAreaDigger.Cell(var13.a, var13.k - 1),
               new AutoAreaDigger.Cell(var13.a, var13.k + 1)
            )) {
               if (this.walkable(var10, var1)) {
                  List var11 = this.route(var3, var10, var1);
                  if (var11 != null && (var14 == null || var11.size() < var14.size())) {
                     var14 = var11;
                     var8 = var10;
                  }
               }
            }

            if (var14 != null) {
               this.goingDown = true;
               if (var14.isEmpty()) {
                  this.act(AutoAreaDigger.Stage.LAYER_CHANGE, this.stepIntoDrop(var8, var13, var1, var2));
               } else {
                  this.act(AutoAreaDigger.Stage.LAYER_CHANGE, this.walk(var14));
               }

               return true;
            }
         }

         return false;
      }
   }

   private boolean safeDrop(AutoAreaDigger.Cell var1, int var2, int var3) {
      if (!this.standable(this.at(var1.a, var3 - 1, var1.k))) {
         return false;
      } else {
         for (int var4 = var3; var4 <= var2 + 1; var4++) {
            BlockPos var5 = this.at(var1.a, var4, var1.k);
            if (!clearOfBlocks(var5) || !mc.world.getBlockState(var5).getFluidState().isEmpty()) {
               return false;
            }
         }

         return true;
      }
   }

   private AutoAreaDigger.Action stepIntoDrop(AutoAreaDigger.Cell var1, AutoAreaDigger.Cell var2, int var3, int var4) {
      Direction var5 = this.stepWay(var1, var2);
      float var6 = var5.getPositiveHorizontalDegrees();
      BlockPos var7 = this.at(var2.a, var3, var2.k);
      int[] var8 = new int[]{0};
      return () -> {
         if (!this.safeDrop(var2, var3, var4)) {
            this.pause("The opening at " + var7.toShortString() + " is blocked or has lost its landing.");
            return true;
         } else if (mc.player.getBlockY() <= var4 && mc.player.isOnGround()) {
            return true;
         } else if (++var8[0] > 100) {
            this.pause("Couldn't enter the opening at " + var7.toShortString() + ".");
            return true;
         } else {
            this.aim.look(var6, 40.0F);
            boolean var8x = Math.abs(MathHelper.wrapDegrees(var6 - mc.player.getYaw())) < 6.0F;
            double var9 = (var7.getX() + 0.5 - mc.player.getX()) * var5.getOffsetX()
               + (var7.getZ() + 0.5 - mc.player.getZ()) * var5.getOffsetZ();
            this.key(0, var8x && var9 > 0.12);
            if (var8x && var9 > 0.12) {
               this.stayCentred(var5);
            }

            return false;
         }
      };
   }

   private AutoAreaDigger.Action drillBelow(BlockPos var1, Direction var2) {
      int var3 = (int)this.drillSlot.getValue().floatValue() - 1;
      float var4 = var2.getPositiveHorizontalDegrees();
      int[] var5 = new int[]{0};
      return () -> {
         if (clearOfBlocks(var1)) {
            this.key(6, false);
            this.settle = 6;
            return true;
         } else if (++var5[0] > 160) {
            this.skip(var1, "the drill couldn't break it");
            return true;
         } else {
            this.holdSlot(var3);
            boolean var7 = this.aim.look(var4, 86.0F);
            HitResult var5x = this.botHit();
            boolean var6;
            if (var7 && var5x instanceof BlockHitResult var8 && var5x.getType() == Type.BLOCK && var8.getBlockPos().equals(var1)) {
               var6 = true;
            } else {
               var6 = false;
            }

            this.key(6, var6);
            return false;
         }
      };
   }

   private AutoAreaDigger.Action pillar(BlockPos var1) {
      return this.tower(var1.getY() + 1);
   }

   private void openTo(AutoAreaDigger.Cell var1) {
      AutoAreaDigger.Cell var2 = this.playerCell();
      int var3 = this.floorOf(this.layer);
      if (!var2.equals(var1)) {
         List var4 = this.route(var2, var1, var3);
         if (var4 != null) {
            this.act(AutoAreaDigger.Stage.MOVING, this.walk(var4));
         } else {
            AutoAreaDigger.Cell var5;
            if (var2.k < 0 || var2.k >= this.length) {
               var5 = new AutoAreaDigger.Cell(var2.a, var2.k + Integer.signum(var1.k - var2.k));
            } else if (var2.a != var1.a) {
               var5 = new AutoAreaDigger.Cell(var2.a + Integer.signum(var1.a - var2.a), var2.k);
            } else {
               var5 = new AutoAreaDigger.Cell(var2.a, var2.k + Integer.signum(var1.k - var2.k));
            }

            BlockPos var6 = this.at(var5.a, var3, var5.k);
            BlockPos var7 = var6.up();

            for (BlockPos var11 : new BlockPos[]{var7, var6}) {
               if (!clearOfBlocks(var11)) {
                  if (!this.inside(var11)) {
                     this.pause("The way in is blocked outside the area at " + var11.toShortString() + ". Clear it, or stand where the area can be reached.");
                     return;
                  }

                  if (unbreakable(var11)) {
                     this.pause("Bedrock at " + var11.toShortString() + " blocks the way.");
                     return;
                  }

                  int var12 = this.toolFor(var11);
                  if (var12 < 0) {
                     return;
                  }

                  this.act(AutoAreaDigger.Stage.CLEANUP, this.mine(var11, var12, null, 500));
                  return;
               }
            }

            if (!this.standable(var6.down())) {
               this.bridge(var5, var3);
            } else {
               ArrayList var13 = new ArrayList();
               var13.add(var5);
               this.act(AutoAreaDigger.Stage.MOVING, this.walk(var13));
            }
         }
      }
   }

   private void work(AutoAreaDigger.Section var1) {
      int var2 = this.floorOf(var1.layer);
      AutoAreaDigger.Cell var3 = this.playerCell();
      AutoAreaDigger.Cell var4 = this.standFor(var1);
      if (var4 == null) {
         AutoAreaDigger.Cell var5 = new AutoAreaDigger.Cell(var1.lane * 3 + 1, var1.k + (var1.k >= var3.k ? -1 : 1));
         if (!this.standable(this.at(var5.a, var2 - 1, var5.k)) && clearOfBlocks(this.at(var5.a, var2, var5.k))) {
            this.bridge(var5, var2);
         } else {
            this.section = null;
         }
      } else if (!var3.equals(var4)) {
         List var12 = this.route(var3, var4, var2);
         if (var12 == null) {
            this.section = null;
         } else {
            this.act(AutoAreaDigger.Stage.MOVING, this.walk(var12));
         }
      } else {
         BlockPos var13 = this.middle(var1);
         Direction var6 = this.travelDirection(Integer.signum(var1.k - var4.k));
         List<BlockPos> var7 = this.remaining(var1);
         boolean var8 = !clearOfBlocks(var13) && !unbreakable(var13);
         if (this.drillTries < 3 && var8) {
            this.drillTries++;
            this.minedMiddles.add(var13.toImmutable());
            this.act(AutoAreaDigger.Stage.DRILLING, this.mine(var13, (int)this.drillSlot.getValue().floatValue() - 1, var6.getOpposite(), 500));
         } else if (this.tempTries < 2 && this.tempAt.getOrDefault(var13, 0) < 2 && !var8 && this.properHole(var13, var6)) {
            if (!mc.player.getBoundingBox().intersects(new Box(var13))) {
               this.tempTries++;
            }

            this.placeTemporaryMiddle(var13, var6);
         } else {
            BlockPos var9 = null;

            for (BlockPos var11 : var7) {
               if (var9 == null
                  || mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(var11))
                     < mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(var9))) {
                  var9 = var11;
               }
            }

            if (var9 != null) {
               int var14 = this.toolFor(var9);
               if (var14 >= 0) {
                  this.act(AutoAreaDigger.Stage.CLEANUP, this.mine(var9, var14, null, 500));
               }
            }
         }
      }
   }

   private Direction acrossDirection(int var1) {
      return this.alongX ? (var1 > 0 ? Direction.SOUTH : Direction.NORTH) : (var1 > 0 ? Direction.EAST : Direction.WEST);
   }

   private void nextRun() {
      this.sectionActions = 0;
      if (this.runWay != null) {
         AutoAreaDigger.Cell var1 = this.playerCell();
         boolean var2 = this.runWay.getAxis() == (this.alongX ? Axis.X : Axis.Z);
         AutoAreaDigger.Cell var3 = var2 ? new AutoAreaDigger.Cell(this.runStop.a, var1.k) : new AutoAreaDigger.Cell(var1.a, this.runStop.k);
         if (!var1.equals(var3)) {
            List var4 = this.route(var1, var3, this.floorOf(this.layer));
            if (var4 == null) {
               this.runFinished();
            } else {
               this.act(AutoAreaDigger.Stage.MOVING, this.walk(var4));
            }
         } else {
            this.act(AutoAreaDigger.Stage.DRILLING, this.run(this.runWay, this.runStop));
         }
      } else if (this.length < 3) {
         this.endRuns();
      } else {
         this.planRun();
      }
   }

   private int[] laneWork(int lane) {
      return this.laneWork(lane, this.leftoverPass ? 2 : 4);
   }

   private int[] laneWork(int lane, int least) {
      int first = -1;
      int last = -1;

      for (int k = 0; k < this.length; k++) {
         if (this.remaining(new AutoAreaDigger.Section(lane, this.layer, k)).size() >= least) {
            if (first < 0) {
               first = k;
            }

            last = k;
         }
      }

      return first < 0 ? null : new int[]{first, last};
   }

   private void planRun() {
      this.minedMiddles.clear();
      AutoAreaDigger.Cell here = this.playerCell();
      int floor = this.floorOf(this.layer);
      int lane = -1;
      int[] work = null;
      int best = Integer.MAX_VALUE;

      for (int candidate = 0; candidate < this.lanes; candidate++) {
         int[] range = this.laneWork(candidate);
         if (range != null) {
            int gap = Math.abs(candidate * 3 + 1 - here.a) * 3 + (here.k < range[0] ? range[0] - here.k : (here.k > range[1] ? here.k - range[1] : 0));
            if (gap < best) {
               best = gap;
               lane = candidate;
               work = range;
            }
         }
      }

      if (lane < 0 && !this.leftoverPass) {
         this.leftoverPass = true;
         this.planRun();
      } else if (lane < 0) {
         this.endRuns();
      } else {
         int centre = lane * 3 + 1;
         int key = (lane * 1000 + work[0]) * 1000 + work[1] + here.a * 7 + here.k * 131;
         this.planRepeats = key == this.planKey ? this.planRepeats + 1 : 0;
         this.planKey = key;
         if (this.planRepeats > 3) {
            this.planRepeats = 0;
            this.endRuns();
            this.runsBackAfterSection = true;
         } else {
            if (here.a == centre) {
               int sign = here.k < work[0] ? 1 : (here.k > work[1] ? -1 : (here.k - work[0] <= work[1] - here.k ? -1 : 1));
               this.runWay = this.travelDirection(sign);
               int stop = sign > 0 ? Math.min(this.length - 2, Math.max(here.k, work[1] - 1)) : Math.max(1, Math.min(here.k, work[0] + 1));
               this.runStop = new AutoAreaDigger.Cell(centre, stop);
            } else {
               int nearEnd = Math.abs(here.k - work[0]) <= Math.abs(here.k - work[1]) ? work[0] : work[1];
               List<AutoAreaDigger.Cell> way = null;

               for (int k : new int[]{work[0] - 1, work[1] + 1}) {
                  AutoAreaDigger.Cell cell = new AutoAreaDigger.Cell(centre, k);
                  if (this.walkable(cell, floor)) {
                     List<AutoAreaDigger.Cell> path = this.route(here, cell, floor);
                     if (path != null && !path.isEmpty() && (way == null || path.size() < way.size())) {
                        way = path;
                     }
                  }
               }

               if (way != null) {
                  this.act(AutoAreaDigger.Stage.MOVING, this.walk(way));
                  return;
               }

               int spot = MathHelper.clamp(nearEnd, 1, this.length - 2);
               if (here.k != spot) {
                  List<AutoAreaDigger.Cell> back = this.route(here, new AutoAreaDigger.Cell(here.a, spot), floor);
                  if (back != null && !back.isEmpty()) {
                     this.act(AutoAreaDigger.Stage.MOVING, this.walk(back));
                     return;
                  }
               }

               this.runWay = this.acrossDirection(Integer.signum(centre - here.a));
               this.runStop = new AutoAreaDigger.Cell(centre, spot);
            }

            this.act(AutoAreaDigger.Stage.DRILLING, this.run(this.runWay, this.runStop));
         }
      }
   }

   private void runFinished() {
      this.runWay = null;
      this.runSide = false;
   }

   private int faceLeft(BlockPos var1, Direction var2) {
      Direction var3 = var2.rotateYClockwise();
      int var4 = 0;

      for (int var5 = -1; var5 <= 1; var5++) {
         for (int var6 = -1; var6 <= 1; var6++) {
            BlockPos var7 = var1.offset(var3, var5).up(var6);
            if (!clearOfBlocks(var7) && !unbreakable(var7) && !this.skipped.contains(var7)) {
               var4++;
            }
         }
      }

      return var4;
   }

   private void endRuns() {
      if (this.runsActive) {
         StackTraceElement[] where = new Throwable().getStackTrace();
         dlog(
            "RUNS END from line "
               + (where.length > 1 ? where[1].getLineNumber() : -1)
               + "/"
               + (where.length > 2 ? where[2].getLineNumber() : -1)
               + " at "
               + mc.player.getBlockPos().toShortString()
               + " leftoverPass="
               + this.leftoverPass
         );
      }

      this.runsActive = false;
      this.runSide = false;
      this.runWay = null;
      this.laneIndex = 0;
   }

   private boolean faceFits(BlockPos var1, Direction var2) {
      Direction var3 = var2.rotateYClockwise();
      return this.inside(var1.offset(var3).up()) && this.inside(var1.offset(var3.getOpposite()).down());
   }

   private void stayCentred(Direction var1) {
      Direction var2 = var1.rotateYClockwise();
      double var3 = Math.floor(mc.player.getX()) + 0.5 - mc.player.getX();
      double var5 = Math.floor(mc.player.getZ()) + 0.5 - mc.player.getZ();
      double var7 = var3 * var2.getOffsetX() + var5 * var2.getOffsetZ();
      this.key(3, var7 > 0.14);
      this.key(2, var7 < -0.14);
   }

   private AutoAreaDigger.Action run(Direction var1, AutoAreaDigger.Cell var2) {
      int var3 = this.floorOf(this.layer);
      int var4 = (int)this.drillSlot.getValue().floatValue() - 1;
      float var5 = var1.getPositiveHorizontalDegrees();
      int[] var6 = new int[]{0, 0, 0, 0};
      long[] var7 = new long[]{-1L};
      int[] var8 = new int[]{0};
      BlockPos[] var9 = new BlockPos[1];
      int[] var10 = new int[]{0, 0};
      double[] var11 = new double[]{mc.player.getX(), mc.player.getZ()};
      BlockPos[] var12 = new BlockPos[]{mc.player.getBlockPos()};
      return () -> {
         var10[0]++;
         if (this.drillPickaxeMissing()) {
            this.releaseInputs();
            return true;
         } else if (this.gravelInTheWay(var1)) {
            this.releaseInputs();
            return true;
         } else if (!this.fallingNear()) {
            this.holdSlot(this.runTool >= 0 ? this.runTool : var4);
            this.aim.look(var5, 8.0F);
            boolean var13 = Math.abs(MathHelper.wrapDegrees(var5 - mc.player.getYaw())) < 6.0F;
            this.stage = var13 ? AutoAreaDigger.Stage.DRILLING : AutoAreaDigger.Stage.TURNING;
            if (!var13) {
               this.releaseInputs();
               return false;
            } else {
               BlockPos var14 = mc.player.getBlockPos();
               BlockPos var15 = var14.offset(var1);
               BlockPos var16 = var15.up();
               if (mc.player.isOnGround()
                  && var14.getY() > var3
                  && var14.getY() <= var3 + 2
                  && this.inside(var14.down())
                  && !clearOfBlocks(var14.down())
                  && !unbreakable(var14.down())) {
                  int downTool = this.normalPickaxe();
                  if (downTool < 0) {
                     return true;
                  } else {
                     dlog("above the floor at " + var14.toShortString() + ", taking the block underfoot");
                     this.releaseInputs();
                     this.action = null;
                     this.act(AutoAreaDigger.Stage.CLEANUP, this.mine(var14.down(), downTool, null, 200));
                     return false;
                  }
               } else {
                  BlockPos crystal = this.amethystAhead(var1);
                  if (crystal != null) {
                     int crystalTool = this.normalPickaxe();
                     if (crystalTool < 0) {
                        return true;
                     } else {
                        dlog("AMETHYST normal pickaxe at " + crystal.toShortString());
                        this.releaseInputs();
                        this.action = null;
                        this.act(AutoAreaDigger.Stage.CLEANUP, this.breakCrystalHere(crystal, crystalTool));
                        return false;
                     }
                  } else {
                     AutoAreaDigger.Cell var17 = this.cellOf(var14);
                     boolean var18 = var1.getAxis() == (this.alongX ? Axis.X : Axis.Z);
                     int var19 = var18 ? (var17.k - var2.k) * var1.getDirection().offset() : (var17.a - var2.a) * var1.getDirection().offset();
                     BlockPos var20 = this.at(var2.a, var3 + 1, var2.k).offset(var1);
                     boolean var21 = var19 < 0 && clearOfBlocks(var15) && !this.standable(var15.down());
                     boolean var22 = var21
                        && this.inside(var16)
                        && this.faceFits(var16, var1)
                        && (this.faceLeft(var16, var1) >= 3 || !clearOfBlocks(var16) && this.faceLeft(var16, var1) > 0)
                        && (!clearOfBlocks(var16) || this.tempAt.getOrDefault(var16, 0) < 2);
                     if (var21 && this.layer + 1 < this.layers && this.layerClear(this.layer)) {
                        this.action = null;
                        this.releaseInputs();
                        this.goDownALayer();
                        return this.action == null;
                     } else {
                        BlockPos gap = var15.down();
                        AutoAreaDigger.TempPlacement fill = var21
                              && var14.getY() == var3
                              && gap.getY() == var3 - 1
                              && this.tempAt.getOrDefault(gap, 0) < 2
                              && this.blockSlot() >= 0
                           ? this.visiblePlacement(gap)
                           : null;
                        if (fill != null) {
                           this.tempAt.merge(gap.toImmutable(), 1, Integer::sum);
                           dlog("filling floor gap at " + gap.toShortString() + " against " + fill.anchor.toShortString() + " " + fill.face);
                           this.releaseInputs();
                           this.action = null;
                           this.placeTemporary(List.of(fill), var5, 8.0F);
                           return false;
                        } else if (var21 && !var22) {
                           this.bridge(this.cellOf(var15), var3);
                           return this.action == null;
                        } else {
                           var6[0] = clearOfBlocks(var16) ? var6[0] + 1 : 0;
                           if (var6[0] > 14
                              && this.minedMiddles.contains(var16)
                              && !clearOfBlocks(var15)
                              && this.inside(var15)
                              && this.faceLeft(var16, var1) >= 2) {
                              this.minedMiddles.remove(var16);
                           }

                           boolean var23 = this.inside(var16) && this.faceFits(var16, var1) && this.properHole(var16, var1);
                           long var24 = var23 ? this.faceSignature(var16, var1) : -1L;
                           var8[0] = var24 == var7[0] ? var8[0] + 1 : 0;
                           var7[0] = var24;
                           boolean var26 = var16.equals(var9[0]) && var10[0] - var10[1] < 40 + 2 * this.holeWaitTicks();
                           boolean var27 = var23 && (var26 || var8[0] < this.faceSettleTicks());
                           boolean var28 = var23 && !var27;
                           if (var27) {
                              this.key(0, !var21 && !clearOfBlocks(var15));
                              this.key(5, var21);
                              this.stayCentred(var1);
                              this.key(6, false);
                              this.key(4, false);
                              return false;
                           } else if (var28 && this.tempAt.getOrDefault(var16, 0) < 2 && !this.placeTempInView(var16, false)) {
                              this.releaseInputs();
                              this.action = null;
                              this.placeTemporaryMiddle(var16, var1);
                              if (this.action == null) {
                                 this.tempAt.put(var16.toImmutable(), 2);
                              }

                              return false;
                           } else if (var28 && this.tempAt.getOrDefault(var16, 0) < 2) {
                              this.key(6, false);
                              this.key(5, false);
                              this.stayCentred(var1);
                              return false;
                           } else if (var19 < 0 || this.inside(var20) && !clearOfBlocks(var20) && !this.skipped.contains(var20)) {
                              HitResult var29 = this.botHit();
                              boolean var30;
                              if (var29 instanceof BlockHitResult var31
                                 && var29.getType() == Type.BLOCK
                                 && var31.getSide() == var1.getOpposite()
                                 && var31.getBlockPos().getY() == var3 + 1
                                 && this.inside(var31.getBlockPos())
                                 && this.faceFits(var31.getBlockPos(), var1)) {
                                 var30 = true;
                              } else {
                                 var30 = false;
                              }

                              if (var30) {
                                 boolean gravelMiddle = this.gravelFace(((BlockHitResult)var29).getBlockPos(), var1);
                                 int faceTool = gravelMiddle ? this.normalPickaxe() : var4;
                                 if (faceTool < 0) {
                                    return true;
                                 }

                                 this.runTool = faceTool;
                                 this.holdSlot(faceTool);
                                 if (!gravelMiddle) {
                                    this.minedMiddles.add(((BlockHitResult)var29).getBlockPos().toImmutable());
                                 }

                                 if (!((BlockHitResult)var29).getBlockPos().equals(var9[0])) {
                                    BlockPos hitMid = ((BlockHitResult)var29).getBlockPos();
                                    dlog(
                                       "RUN DRILL "
                                          + hitMid.toShortString()
                                          + " "
                                          + blockName(hitMid)
                                          + " temp="
                                          + this.placed.containsKey(hitMid)
                                          + " tool="
                                          + faceTool
                                          + " gravelMid="
                                          + gravelMiddle
                                          + " face="
                                          + this.faceDump(hitMid, var1)
                                          + " feet="
                                          + this.feet()
                                    );
                                 }

                                 var9[0] = ((BlockHitResult)var29).getBlockPos().toImmutable();
                                 var10[1] = var10[0];
                              }

                              this.key(0, !var28 && !var21 && var19 < 0 && this.standable(var15.down()));
                              this.key(5, var21);
                              this.stayCentred(var1);
                              this.key(6, var30);
                              boolean var32 = !clearOfBlocks(var15)
                                 && clearOfBlocks(var16)
                                 && clearOfBlocks(var16.up())
                                 && clearOfBlocks(var14.up(2))
                                 && var6[0] > 14
                                 && this.faceLeft(var16, var1) <= 2
                                 && this.tempAt.getOrDefault(var16, 0) >= 2;
                              if (!var32 && var6[0] == 15 && !clearOfBlocks(var15) && clearOfBlocks(var16)) {
                                 dlog(
                                    "open middle at "
                                       + var16.toShortString()
                                       + " left="
                                       + this.faceLeft(var16, var1)
                                       + " mined="
                                       + this.minedMiddles.contains(var16)
                                       + " gravelFace="
                                       + this.gravelFace(var16, var1)
                                       + " fits="
                                       + this.faceFits(var16, var1)
                                       + " tempAt="
                                       + this.tempAt.getOrDefault(var16, 0)
                                 );
                              }

                              this.key(4, var32 && mc.player.isOnGround());
                              if (!var30
                                 && !var32
                                 && var6[0] > (this.faceLeft(var16, var1) <= 1 ? 14 : 60)
                                 && !clearOfBlocks(var15)
                                 && clearOfBlocks(var16)
                                 && this.inside(var15)
                                 && mc.player.isOnGround()) {
                                 int lowTool = this.normalPickaxe();
                                 if (lowTool < 0) {
                                    return true;
                                 } else {
                                    this.releaseInputs();
                                    this.action = null;
                                    this.act(AutoAreaDigger.Stage.CLEANUP, this.mine(var15, lowTool, null, 200));
                                    return false;
                                 }
                              } else {
                                 double var33 = Math.abs(mc.player.getX() - var11[0]) + Math.abs(mc.player.getZ() - var11[1]);
                                 var11[0] = mc.player.getX();
                                 var11[1] = mc.player.getZ();
                                 var6[1] = var33 < 0.005 && !var30 ? var6[1] + 1 : 0;
                                 var6[2] = var30 ? var6[2] + 1 : 0;
                                 var6[3] = var14.equals(var12[0]) ? var6[3] + 1 : 0;
                                 var12[0] = var14;
                                 if (var6[1] <= 70 && var6[2] <= 500 && var6[3] <= 240) {
                                    return false;
                                 } else {
                                    dlog(
                                       "run gave up at "
                                          + var14.toShortString()
                                          + " way="
                                          + var1
                                          + " stop="
                                          + var2
                                          + " ahead="
                                          + mc.world.getBlockState(var20).getBlock()
                                          + " mid="
                                          + mc.world.getBlockState(var16).getBlock()
                                          + " low="
                                          + mc.world.getBlockState(var15).getBlock()
                                          + " on="
                                          + var30
                                          + " cross="
                                          + this.botHit().getPos()
                                          + " pitch="
                                          + mc.player.getPitch()
                                          + " cursor="
                                          + mc.mouse.isCursorLocked()
                                          + " focus="
                                          + mc.isWindowFocused()
                                          + " counters="
                                          + var6[1]
                                          + ","
                                          + var6[2]
                                          + ","
                                          + var6[3]
                                    );
                                    this.runFinished();
                                    return true;
                                 }
                              }
                           } else {
                              this.runFinished();
                              return true;
                           }
                        }
                     }
                  }
               }
            }
         } else {
            this.releaseInputs();
            return true;
         }
      };
   }

   private int normalPickaxe() {
      int var1 = (int)this.drillSlot.getValue().floatValue() - 1;
      int var2 = (int)this.normalSlot.getValue().floatValue() - 1;
      if (var2 >= 0 && var2 != var1 && mc.player.getInventory().getStack(var2).isIn(ItemTags.PICKAXES)) {
         return var2;
      } else {
         if (var2 < 0) {
            for (int var3 = 0; var3 < 9; var3++) {
               if (var3 != var1 && mc.player.getInventory().getStack(var3).isIn(ItemTags.PICKAXES)) {
                  return var3;
               }
            }
         }

         this.pause("A normal pickaxe is needed for leftovers, so the drill can't reach outside the area. Put one in the hotbar (Normal Pickaxe Slot).");
         return -1;
      }
   }

   private Set<String> allowedIds() {
      HashSet var1 = new HashSet();

      for (String var5 : this.allowedBlocks.getValue().split(",")) {
         String var6 = var5.trim().toLowerCase(Locale.ROOT);
         if (!var6.isEmpty()) {
            var1.add(var6.contains(":") ? var6 : "minecraft:" + var6);
         }
      }

      return var1;
   }

   private boolean buildingBlock(ItemStack var1, Set<String> var2) {
      if (!(var1.getItem() instanceof BlockItem var3)) {
         return false;
      } else {
         Block var5 = var3.getBlock();
         return !(var5 instanceof FallingBlock) && !(var5 instanceof BlockEntityProvider)
            ? var2.contains(Registries.ITEM.getId(var1.getItem()).toString())
               && var5.getDefaultState().isFullCube(mc.world, BlockPos.ORIGIN)
            : false;
      }
   }

   private int buildingBlocks() {
      Set var1 = this.allowedIds();
      int var2 = 0;

      for (int var3 = 0; var3 < 36; var3++) {
         ItemStack var4 = mc.player.getInventory().getStack(var3);
         if (this.buildingBlock(var4, var1)) {
            var2 += var4.getCount();
         }
      }

      return var2;
   }

   private int blockSlot() {
      Set var1 = this.allowedIds();

      for (int var2 = 0; var2 < 9; var2++) {
         if (this.buildingBlock(mc.player.getInventory().getStack(var2), var1)) {
            return var2;
         }
      }

      for (int var4 = 9; var4 < 36; var4++) {
         if (this.buildingBlock(mc.player.getInventory().getStack(var4), var1)) {
            int var3 = this.freeHotbarSlot();
            if (var3 < 0) {
               return -1;
            }

            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, var4, var3, SlotActionType.SWAP, mc.player);
            return var3;
         }
      }

      return -1;
   }

   private int freeHotbarSlot() {
      int var1 = (int)this.drillSlot.getValue().floatValue() - 1;
      int var2 = (int)this.normalSlot.getValue().floatValue() - 1;
      int var3 = -1;

      for (int var4 = 8; var4 >= 0; var4--) {
         if (var4 != var1 && var4 != var2) {
            ItemStack var5 = mc.player.getInventory().getStack(var4);
            if (var5.isEmpty()) {
               return var4;
            }

            if (!var5.isIn(ItemTags.PICKAXES) && !var5.isIn(ItemTags.SHOVELS) && var3 < 0) {
               var3 = var4;
            }
         }
      }

      return var3;
   }

   private boolean fallingNear() {
      if (System.currentTimeMillis() < this.fallIgnoreUntil) {
         return false;
      } else {
         Box var1 = mc.player.getBoundingBox().expand(4.0, 8.0, 4.0);
         double var2 = this.floorOf(this.layer) - 1;
         return !mc.world.getEntitiesByClass(FallingBlockEntity.class, var1, var2xx -> var2xx.getY() >= var2).isEmpty();
      }
   }

   private BlockPos loose(int var1) {
      Vec3d var2 = mc.player.getEyePos();
      Vec3d var3 = mc.player.getRotationVec(1.0F);
      AutoAreaDigger.Cell var4 = this.playerCell();
      BlockPos var5 = null;
      double var6 = Double.MAX_VALUE;

      for (int var8 = Math.max(0, var4.a - var1); var8 <= Math.min(this.width - 1, var4.a + var1); var8++) {
         for (int var9 = Math.max(0, var4.k - var1); var9 <= Math.min(this.length - 1, var4.k + var1); var9++) {
            for (int var10 = this.floorOf(0); var10 <= this.maxY; var10++) {
               BlockPos var11 = this.at(var8, var10, var9);
               if (mc.world.getBlockState(var11).getBlock() instanceof FallingBlock
                  && this.inWorkFace(var8, var10, var9, var4)
                  && !this.skipped.contains(var11)) {
                  boolean var12 = false;

                  for (Direction var16 : Direction.values()) {
                     var12 |= clearOfBlocks(var11.offset(var16)) && this.inside(var11.offset(var16));
                  }

                  if (var12) {
                     Vec3d var17 = Vec3d.ofCenter(var11).subtract(var2);
                     double var18 = var17.lengthSquared() * (2.0 - var17.normalize().dotProduct(var3));
                     if (var18 < var6) {
                        var6 = var18;
                        var5 = var11;
                     }
                  }
               }
            }
         }
      }

      return var5;
   }

   private BlockPos buried() {
      Box var1 = mc.player.getBoundingBox().contract(0.02);
      BlockPos var2 = null;

      for (BlockPos var4 : BlockPos.iterate(
         MathHelper.floor(var1.minX),
         MathHelper.floor(var1.minY),
         MathHelper.floor(var1.minZ),
         MathHelper.floor(var1.maxX),
         MathHelper.floor(var1.maxY),
         MathHelper.floor(var1.maxZ)
      )) {
         if (mc.world.getBlockState(var4).getBlock() instanceof FallingBlock
            && var4.getY() >= MathHelper.floor(mc.player.getY() + 0.05)
            && (var2 == null || var4.getY() > var2.getY())) {
            var2 = var4.toImmutable();
         }
      }

      return var2;
   }

   private boolean digOut() {
      BlockPos var1 = this.buried();
      if (var1 == null) {
         this.digOutOf = null;
         return false;
      } else if (this.action != null && var1.equals(this.digOutOf)) {
         return false;
      } else {
         this.finishEating();
         this.action = null;
         this.settle = 0;
         this.releaseInputs();
         int var2 = this.gravelTool();
         if (var2 < 0) {
            return true;
         } else {
            this.digOutOf = var1;
            this.sectionActions = 0;
            this.act(AutoAreaDigger.Stage.GRAVEL, this.digFree(var1, var2));
            return true;
         }
      }
   }

   private AutoAreaDigger.Action digFree(BlockPos block, int tool) {
      int[] ticks = new int[]{0};
      return () -> {
         if (!clearOfBlocks(block) && ++ticks[0] <= 160) {
            this.holdSlot(tool);
            this.aim.at(Vec3d.ofCenter(block));
            HitResult hit = this.botHit();
            this.key(6, hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK && isFalling(blockHit.getBlockPos()));
            return false;
         } else {
            this.key(6, false);
            return true;
         }
      };
   }

   private int workLane() {
      if (this.section != null) {
         return this.section.lane;
      } else {
         return this.runsActive && this.laneIndex < this.laneOrder.size()
            ? this.laneOrder.get(this.laneIndex)
            : MathHelper.clamp(this.playerCell().a / 3, 0, this.lanes - 1);
      }
   }

   private boolean inWorkFace(int var1, int var2, int var3, AutoAreaDigger.Cell var4) {
      int var5 = this.floorOf(this.layer);
      if (var1 / 3 == this.workLane() && var2 >= var5 && var2 <= var5 + 2) {
         return this.section != null ? var3 == this.section.k || var3 == var4.k : Math.abs(var3 - var4.k) <= 1;
      } else {
         return false;
      }
   }

   private boolean handleGravel() {
      if (this.goingDown) {
         return false;
      } else if (this.clearingGravel && this.gravelTarget != null && isFalling(this.gravelTarget)) {
         BlockPos blocking = this.gravelTarget;
         this.gravelTarget = null;
         int shovel = this.gravelTool();
         if (shovel < 0) {
            return true;
         } else {
            this.sectionActions = 0;
            this.act(AutoAreaDigger.Stage.GRAVEL, this.mine(blocking, shovel, null, 200));
            return true;
         }
      } else if (this.runsActive && !this.clearingGravel) {
         if (this.fallingNear()) {
            if (++this.fallWait < 60) {
               this.stage = AutoAreaDigger.Stage.GRAVEL;
               this.releaseInputs();
               this.settle = 2;
               return true;
            }

            this.fallWait = 0;
            this.fallIgnoreUntil = System.currentTimeMillis() + 6000L;
         } else {
            this.fallWait = 0;
         }

         return false;
      } else {
         BlockPos var1 = this.loose(7);
         if (!this.clearingGravel
            || this.fallingNear()
            || var1 != null && !(mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(var1)) > 19.360000000000003)) {
            if (var1 != null
               && mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(var1)) <= 19.360000000000003
               && this.bestMinePoint(var1) == null) {
               if (!this.walkNear(var1)) {
                  this.skip(var1, "it's behind a wall I won't dig through");
               }

               return true;
            } else if (var1 != null && mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(var1)) <= 19.360000000000003) {
               int var2 = this.gravelTool();
               if (var2 < 0) {
                  return true;
               } else {
                  this.fallWait = 0;
                  this.sectionActions = 0;
                  this.act(AutoAreaDigger.Stage.GRAVEL, this.mine(var1, var2, null, 200));
                  return true;
               }
            } else if (!this.fallingNear()) {
               this.fallWait = 0;
               return var1 != null && this.walkNear(var1);
            } else if (++this.fallWait < 60) {
               this.stage = AutoAreaDigger.Stage.GRAVEL;
               this.releaseInputs();
               this.settle = 2;
               return true;
            } else {
               this.fallWait = 0;
               this.fallIgnoreUntil = System.currentTimeMillis() + 6000L;
               this.chat("Falling blocks keep coming down near " + mc.player.getBlockPos().toShortString() + ". Carrying on anyway.");
               return false;
            }
         } else {
            this.clearingGravel = false;
            return false;
         }
      }
   }

   private int shovelSlot() {
      for (int var1 = 0; var1 < 9; var1++) {
         if (mc.player.getInventory().getStack(var1).isIn(ItemTags.SHOVELS)) {
            return var1;
         }
      }

      for (int var3 = 9; var3 < 36; var3++) {
         if (mc.player.getInventory().getStack(var3).isIn(ItemTags.SHOVELS)) {
            int var2 = this.freeHotbarSlot();
            if (var2 < 0) {
               return -1;
            }

            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, var3, var2, SlotActionType.SWAP, mc.player);
            return var2;
         }
      }

      return -1;
   }

   private int gravelTool() {
      int var1 = this.shovelSlot();
      return var1 >= 0 ? var1 : (int)this.drillSlot.getValue().floatValue() - 1;
   }

   private boolean walkNear(BlockPos var1) {
      int var2 = this.floorOf(this.layer);
      AutoAreaDigger.Cell var3 = this.playerCell();
      AutoAreaDigger.Cell var4 = this.cellOf(var1);

      for (AutoAreaDigger.Cell var8 : new AutoAreaDigger.Cell[]{
         var4,
         new AutoAreaDigger.Cell(var4.a + 1, var4.k),
         new AutoAreaDigger.Cell(var4.a - 1, var4.k),
         new AutoAreaDigger.Cell(var4.a, var4.k + 1),
         new AutoAreaDigger.Cell(var4.a, var4.k - 1)
      }) {
         if (this.walkable(var8, var2)) {
            List<AutoAreaDigger.Cell> var9 = this.route(var3, var8, var2);
            if (var9 != null && !var9.isEmpty()) {
               ArrayList var10 = new ArrayList();
               Vec3d var11 = Vec3d.ofCenter(var1);

               for (AutoAreaDigger.Cell var13 : var9) {
                  var10.add(var13);
                  BlockPos var14 = this.at(var13.a, var2, var13.k);
                  if (var11.squaredDistanceTo(var14.getX() + 0.5, var14.getY() + 1.62, var14.getZ() + 0.5) <= 11.559999999999999) {
                     break;
                  }
               }

               this.sectionActions = 0;
               this.act(AutoAreaDigger.Stage.MOVING, this.walk(var10));
               return true;
            }
         }
      }

      return false;
   }

   private boolean collect() {
      if (this.buildingBlocks() >= 24) {
         return false;
      } else {
         AutoAreaDigger.Cell var1 = this.playerCell();
         int var2 = this.floorOf(this.layer);
         Set var3 = this.allowedIds();
         Box var4 = mc.player.getBoundingBox().expand(7.0, 3.0, 7.0);
         ItemEntity var5 = null;
         List var6 = null;

         for (ItemEntity var8 : mc.world.getEntitiesByClass(ItemEntity.class, var4, var2x -> this.buildingBlock(var2x.getStack(), var3))) {
            if (this.collectTries.getOrDefault(var8.getId(), 0) < 2) {
               List var9 = this.route(var1, this.cellOf(var8.getBlockPos()), var2);
               if (var9 != null && !var9.isEmpty() && (var6 == null || var9.size() < var6.size())) {
                  var5 = var8;
                  var6 = var9;
               }
            }
         }

         if (var5 == null) {
            return false;
         } else {
            this.collectTries.merge(var5.getId(), 1, Integer::sum);
            this.act(AutoAreaDigger.Stage.COLLECTING, this.walk(var6));
            return true;
         }
      }
   }

   private void bridge(AutoAreaDigger.Cell var1, int var2) {
      BlockPos var3 = this.at(var1.a, var2 - 1, var1.k);
      this.releaseInputs();
      if (!this.inside(var3) && !this.bridgeBelow.getValue()) {
         this.pause("Gap at " + var3.toShortString() + " is below the selected area. Enable Bridge Under Area or fill it yourself.");
      } else {
         BlockPos var4 = mc.player.getBlockPos().down();
         if (mc.player.isOnGround()
            && solidSupport(var4, mc.world.getBlockState(var4))
            && var4.getY() == var3.getY()
            && var4.getManhattanDistance(var3) == 1) {
            BlockPos var5 = this.at(var1.a, var2, var1.k);

            for (BlockPos var9 : new BlockPos[]{var5.up(), var5}) {
               if (!clearOfBlocks(var9)) {
                  if (!unbreakable(var9) && !this.skipped.contains(var9)) {
                     int var10 = this.toolFor(var9);
                     if (var10 >= 0) {
                        this.act(AutoAreaDigger.Stage.CLEANUP, this.mine(var9, var10, null, 300));
                     }
                  } else {
                     this.pause("Can't bridge the gap at " + var3.toShortString() + ": " + var9.toShortString() + " is in the way and can't be broken.");
                  }

                  return;
               }
            }

            Direction var12 = this.stepWay(this.cellOf(var4), var1);
            ArrayList var13 = new ArrayList();
            AutoAreaDigger.Cell var14 = var1;

            while (var13.size() < 24) {
               BlockPos var15 = this.at(var14.a, var2, var14.k);
               BlockPos var16 = var15.down();
               if (!clearOfBlocks(var15)
                  || !clearOfBlocks(var15.up())
                  || solidSupport(var16, mc.world.getBlockState(var16))
                  || !this.inside(var16) && !this.bridgeBelow.getValue()) {
                  break;
               }

               var13.add(var14);
               BlockPos var11 = var15.offset(var12);
               var14 = this.cellOf(var11);
            }

            if (var13.isEmpty()) {
               var13.add(var1);
            }

            dlog(
               "BRIDGE start from "
                  + String.format("%.2f,%.2f,%.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ())
                  + " gap "
                  + var3.toShortString()
                  + " way "
                  + var12
                  + " cells "
                  + var13.size()
                  + " first "
                  + var1
            );
            if (this.blockSlot() < 0) {
               this.pause("Building blocks are needed to bridge at " + var3.toShortString() + ".");
            } else {
               this.act(AutoAreaDigger.Stage.BRIDGING, this.chainBridge(var13, var12, var2));
            }
         } else {
            this.pause("Stand on solid ground beside the gap at " + var3.toShortString() + " and press Resume.");
         }
      }
   }

   private AutoAreaDigger.Action chainBridge(List<AutoAreaDigger.Cell> var1, Direction var2, int var3) {
      Direction var4 = var2.getOpposite();
      float var5 = var4.getPositiveHorizontalDegrees();
      int var6 = var2.getOffsetX();
      int var7 = var2.getOffsetZ();
      List<AutoAreaDigger.BridgePlacement> var8 = new ArrayList<>();
      ArrayList var9 = new ArrayList();
      int[] var10 = new int[]{0, 0, 0, 0, 0};
      double[] var11 = new double[]{-9.0};
      int[] var12 = new int[]{0};
      int[] settleWait = new int[]{0};
      return () -> {
         ClientPlayerEntity var13x = mc.player;
         var10[4]++;
         if (var10[4] % 5 == 0) {
            dlog(
               "BRIDGE tick state="
                  + var10[0]
                  + " idx="
                  + var10[1]
                  + " pos="
                  + String.format("%.2f,%.2f,%.2f", var13x.getX(), var13x.getY(), var13x.getZ())
                  + " ground="
                  + var13x.isOnGround()
                  + " sneak="
                  + var13x.isSneaking()
                  + " pitch="
                  + var13x.getPitch()
                  + " yaw="
                  + var13x.getYaw()
            );
         }

         this.stage = AutoAreaDigger.Stage.BRIDGING;
         this.key(5, true);
         this.key(0, false);
         this.key(4, false);
         this.key(6, false);
         if (var10[0] == 0) {
            this.key(1, false);
            boolean var31 = this.aim.look(var5, 76.0F)
               || Math.abs(MathHelper.wrapDegrees(var5 - var13x.getYaw())) < 5.0F && var13x.getPitch() > 60.0F;
            if (var31) {
               var10[0] = 1;
            }

            return false;
         } else if (var10[0] == 1) {
            AutoAreaDigger.Cell var30 = var1.get(var10[1]);
            BlockPos var34 = this.at(var30.a, var3 - 1, var30.k);
            BlockPos var37 = var34.offset(var4);
            if (amethyst(var34) && this.normalPickaxe() >= 0) {
               ArrayList rest = new ArrayList<>(var1.subList(var10[1], var1.size()));
               this.key(1, false);
               this.action = this.then(this.breakCrystalHere(var34, this.normalPickaxe()), () -> this.chainBridge(rest, var2, var3));
               return false;
            } else {
               var10[2]++;
               if (solidSupport(var34, mc.world.getBlockState(var34))) {
                  if (this.unconfirmedBridgeSupports.contains(var34) && ++settleWait[0] < 6 + this.holeWaitTicks()) {
                     this.key(1, false);
                     return false;
                  } else {
                     settleWait[0] = 0;
                     if (var10[1] + 1 < var1.size()) {
                        var10[1]++;
                        var10[2] = 0;
                        var10[3] = 0;
                     } else {
                        var10[0] = 2;
                        var10[2] = 0;
                     }

                     return false;
                  }
               } else if (!solidSupport(var37, mc.world.getBlockState(var37))) {
                  if (var10[1] > 0 && var13x.isOnGround()) {
                     dlog("BRIDGE block went at " + var37.toShortString() + ", placing it again");
                     var10[1]--;
                     var10[2] = 0;
                     var10[3] = 0;
                     settleWait[0] = 0;
                     this.key(1, false);
                     return false;
                  } else {
                     this.pause("Lost the block I was bridging from at " + var37.toShortString() + ".");
                     return true;
                  }
               } else {
                  if (var10[2] > 60) {
                     var10[2] = 0;
                     if (++var10[3] >= 3) {
                        this.pause("Couldn't place the bridge block at " + var34.toShortString() + ".");
                        return true;
                     }
                  }

                  Vec3d var17 = var13x.getEyePos();
                  double var18 = (var17.x - (var37.getX() + 0.5)) * var6 + (var17.z - (var37.getZ() + 0.5)) * var7;
                  Vec3d var20 = var18 > 0.52 ? this.visibleFacePoint(var37, var2) : null;
                  BlockPos var21 = var37;
                  Direction var22 = var2;
                  if (var20 == null) {
                     for (Direction var26 : Direction.values()) {
                        BlockPos var27 = var34.offset(var26);
                        if (var26 != Direction.UP && !var27.equals(var37) && solidSupport(var27, mc.world.getBlockState(var27))) {
                           Vec3d var28 = this.visibleFacePoint(var27, var26.getOpposite());
                           if (var28 != null) {
                              var20 = var28;
                              var21 = var27;
                              var22 = var26.getOpposite();
                              break;
                           }
                        }
                     }
                  }

                  if (var20 != null) {
                     this.key(1, false);
                     this.key(2, false);
                     this.key(3, false);
                     this.aim.at(var20);
                     HitResult var39 = this.botHit();
                     if (bridgeHit(var39, var21, var22) && mc.world.getBlockState(var34).isReplaceable()) {
                        int var41 = this.blockSlot();
                        if (var41 < 0) {
                           this.pause("Out of building blocks while bridging at " + var34.toShortString() + ".");
                           return true;
                        }

                        this.holdSlot(var41);
                        AutoAreaDigger.BridgePlacement var43 = new AutoAreaDigger.BridgePlacement(var34.toImmutable());
                        this.chainPending.put(var34.toImmutable(), var43);
                        var8.add(var43);
                        var9.add(var10[4]);
                        this.unconfirmedBridgeSupports.add(var34.toImmutable());
                        this.placed.put(var34.toImmutable(), AutoAreaDigger.Purpose.MOVEMENT_SUPPORT);
                        if (mc.interactionManager.interactBlock(var13x, Hand.MAIN_HAND, (BlockHitResult)var39).isAccepted()) {
                           var13x.swingHand(Hand.MAIN_HAND);
                        }
                     }

                     return false;
                  } else {
                     boolean backingNow = Math.abs(MathHelper.wrapDegrees(var5 - var13x.getYaw())) < 6.0F;
                     var12[0] = !backingNow ? var12[0] : (var18 - var11[0] < 0.004 && var18 < 0.76 ? var12[0] + 1 : 0);
                     if (var12[0] > 10) {
                        dlog(
                           "BRIDGE stuck backing at "
                              + String.format("%.2f,%.2f,%.2f", var13x.getX(), var13x.getY(), var13x.getZ())
                              + " gap "
                              + var34.toShortString()
                              + " progress="
                              + String.format("%.3f", var18)
                        );
                     }

                     var11[0] = var18;
                     if (var12[0] > 10) {
                        this.key(1, false);
                        BlockPos var38 = this.backingBlocker(var13x, var2, var37);
                        if (var38 != null
                           && this.inside(var38)
                           && !unbreakable(var38)
                           && !this.skipped.contains(var38)
                           && this.placed.get(var38) != AutoAreaDigger.Purpose.MOVEMENT_SUPPORT
                           && this.placed.get(var38) != AutoAreaDigger.Purpose.SCAFFOLD) {
                           int var40 = this.toolFor(var38);
                           if (var40 >= 0) {
                              ArrayList var42 = new ArrayList<>(var1.subList(var10[1], var1.size()));
                              this.action = this.then(this.mine(var38, var40, null, 300), () -> this.chainBridge(var42, var2, var3));
                           }

                           return false;
                        } else {
                           this.pause(
                              (var38 != null ? var38.toShortString() : "Something")
                                 + " stops me backing over the edge to bridge the gap at "
                                 + var34.toShortString()
                                 + ". Clear it or fill the gap, then press Resume."
                           );
                           return true;
                        }
                     } else {
                        this.aim.look(var5, 76.0F);
                        boolean facing = Math.abs(MathHelper.wrapDegrees(var5 - var13x.getYaw())) < 6.0F;
                        this.key(1, facing && var18 < 0.76);
                        if (facing) {
                           this.stayCentred(var4);
                        } else {
                           this.key(2, false);
                           this.key(3, false);
                        }

                        return false;
                     }
                  }
               }
            }
         } else if (var10[0] == 2) {
            AutoAreaDigger.Cell var29 = var1.get(var1.size() - 1);
            BlockPos var33 = this.at(var29.a, var3, var29.k);
            double var36 = (var13x.getX() - (var33.getX() + 0.5)) * var6 + (var13x.getZ() - (var33.getZ() + 0.5)) * var7;
            if (!(var36 > -0.15) && ++var10[2] <= 90) {
               this.aim.look(var5, 76.0F);
               boolean facing = Math.abs(MathHelper.wrapDegrees(var5 - var13x.getYaw())) < 6.0F;
               this.key(1, facing);
               if (facing) {
                  this.stayCentred(var4);
               } else {
                  this.key(2, false);
                  this.key(3, false);
               }

               return false;
            } else {
               this.key(1, false);
               this.key(2, false);
               this.key(3, false);
               var10[0] = 3;
               var10[2] = 0;
               return false;
            }
         } else {
            this.key(1, false);
            boolean var14 = false;

            for (int var15 = 0; var15 < var8.size(); var15++) {
               AutoAreaDigger.BridgePlacement var16 = var8.get(var15);
               this.confirmFromWorld(var16, var10[4] - (Integer)var9.get(var15));
               if (var16.state == null) {
                  var14 = true;
               }
            }

            if (var14 && ++var10[2] <= 60) {
               return false;
            } else {
               for (AutoAreaDigger.BridgePlacement var35 : var8) {
                  this.chainPending.remove(var35.target);
                  this.unconfirmedBridgeSupports.remove(var35.target);
               }

               this.releaseInputs();
               this.settle = 2;
               return true;
            }
         }
      };
   }

   private static boolean bridgeHit(HitResult var0, BlockPos var1, Direction var2) {
      return var0 instanceof BlockHitResult var3 && var0.getType() == Type.BLOCK && var3.getBlockPos().equals(var1) && var3.getSide() == var2;
   }

   private void confirmBridge(BlockPos var1, BlockState var2) {
      BlockPos var3 = var1.toImmutable();
      if (this.unconfirmedBridgeSupports.contains(var3)) {
         AutoAreaDigger.BridgePlacement var4 = this.bridgePlacement;
         ClientWorld var5 = mc.world;
         mc.execute(() -> {
            if (var5 != null && mc.world == var5) {
               if (var4 != null && var4 == this.bridgePlacement && var4.target.equals(var3)) {
                  var4.state = var2;
               }

               AutoAreaDigger.BridgePlacement var5x = this.chainPending.get(var3);
               if (var5x != null) {
                  var5x.state = var2;
               }

               if (solidSupport(var3, var2)) {
                  this.unconfirmedBridgeSupports.remove(var3);
               }
            }
         });
      }
   }

   private static Direction visibleSide(BlockPos var0) {
      Vec3d var1 = mc.player.getEyePos();
      Vec3d var2 = var1.subtract(Vec3d.ofCenter(var0));
      Direction var3 = null;
      double var4 = -9.0;

      for (Direction var9 : Direction.values()) {
         if (clearOfBlocks(var0.offset(var9))) {
            double var10 = var2.x * var9.getOffsetX() + var2.y * var9.getOffsetY() + var2.z * var9.getOffsetZ();
            if (var10 > var4) {
               var4 = var10;
               var3 = var9;
            }
         }
      }

      return var3 == null ? Direction.getFacing(var2.x, var2.y, var2.z) : var3;
   }

   private static Vec3d faceCentre(BlockPos var0, Direction var1) {
      return Vec3d.ofCenter(var0).add(var1.getOffsetX() * 0.5, var1.getOffsetY() * 0.5, var1.getOffsetZ() * 0.5);
   }

   private void holdSlot(int var1) {
      if (mc.player.getInventory().getSelectedSlot() != var1) {
         mc.player.getInventory().setSelectedSlot(var1);
      }
   }

   private AutoAreaDigger.Action mine(BlockPos var1, int var2, Direction var3, int var4) {
      int var5 = var3 != null ? Math.min(var4, 160) : Math.min(var4, 300);
      dlog(
         "MINE "
            + var1.toShortString()
            + " "
            + blockName(var1)
            + " slot="
            + var2
            + " ("
            + mc.player.getInventory().getStack(var2).getItem()
            + ") side="
            + var3
            + " temp="
            + this.placed.containsKey(var1)
            + " from "
            + where()
            + " feet="
            + this.feet()
      );
      if (var2 != (int)this.drillSlot.getValue().floatValue() - 1 && !isFalling(var1)) {
         StackTraceElement[] where = new Throwable().getStackTrace();
         dlog(
            "NORMALMINE "
               + var1.toShortString()
               + " from line "
               + (where.length > 1 ? where[1].getLineNumber() : -1)
               + "/"
               + (where.length > 2 ? where[2].getLineNumber() : -1)
               + " stage="
               + this.stage
               + " feet="
               + mc.player.getBlockPos().toShortString()
         );
      }

      int[] var6 = new int[]{0, 0, 0};
      BlockPos[] var7 = new BlockPos[]{var1};
      boolean var8 = var3 == null && var2 == (int)this.drillSlot.getValue().floatValue() - 1;
      Direction[] var9 = new Direction[1];
      return () -> {
         if (clearOfBlocks(var1)) {
            if (var6[1] == 0) {
               dlog("MINE gone " + var1.toShortString() + " after " + var6[0] + " ticks");
            }

            this.key(6, false);
            if (var3 == null && var6[2] < 24 && (this.gravityAbove(var1) || this.fallingInto(var1)) && ++var6[1] <= 40) {
               this.stage = AutoAreaDigger.Stage.GRAVEL;
               return false;
            } else {
               this.settle = var3 != null ? 8 : 0;
               return true;
            }
         } else {
            if (var6[1] > 0) {
               var6[1] = 0;
               var6[2]++;
               var6[0] = 0;
            }

            if (++var6[0] > var5) {
               if (var3 != null) {
                  this.key(6, false);
                  this.chat("The drill couldn't get at " + var1.toShortString() + ". Trying another way.");
               } else {
                  this.skip(var1, "it wouldn't break");
               }

               return true;
            } else if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(var1)) > 31.360000000000007) {
               if (var3 != null) {
                  this.key(6, false);
               } else {
                  this.skip(var1, "it's out of reach");
               }

               return true;
            } else if (unbreakable(var1)) {
               this.skip(var1, "it's unbreakable");
               return true;
            } else {
               if (!var7[0].equals(var1) && (clearOfBlocks(var7[0]) || !this.mayBreakInstead(var7[0]))) {
                  var7[0] = var1;
               }

               BlockPos var9x = var7[0];
               int var10x = var3 == null && isFalling(var9x) ? this.shovelSlot() : -1;
               this.holdSlot(var10x >= 0 ? var10x : var2);
               Vec3d var11;
               if (var3 != null) {
                  var11 = faceCentre(var1, var3);
               } else {
                  var9[0] = null;
                  if (var8) {
                     var9[0] = this.safeDrillSide(var9x, true);
                     var11 = var9[0] != null ? this.visibleFacePoint(var9x, var9[0]) : null;
                     if (var11 == null && isFalling(var9x)) {
                        var11 = this.bestMinePoint(var9x);
                     }
                  } else {
                     var11 = this.bestMinePoint(var9x);
                  }

                  if (var11 == null && var9x.equals(var1)) {
                     BlockPos var12 = this.firstBlockToward(var1);
                     if (var12 == null || var12.equals(var1) || !this.mayBreakInstead(var12) || this.bestMinePoint(var12) == null) {
                        this.key(6, false);
                        boolean var13 = var12 != null && !var12.equals(var1);
                        if (this.blockedTries.merge(var1.toImmutable(), 1, Integer::sum) >= (var13 ? 2 : 3)) {
                           this.skip(var1, var13 ? "it's behind a wall I won't dig through" : "I can't get close enough to it");
                        }

                        this.section = null;
                        return true;
                     }

                     var7[0] = var12;
                     var9x = var12;
                     var9[0] = var8 ? this.safeDrillSide(var12, true) : null;
                     var11 = var9[0] != null ? this.visibleFacePoint(var12, var9[0]) : this.bestMinePoint(var12);
                  } else if (var11 == null) {
                     var7[0] = var1;
                     return false;
                  }
               }

               this.aim.at(var11);
               HitResult var16 = this.botHit();
               Direction var17 = var3 != null ? var3 : var9[0];
               boolean var14 = var16 instanceof BlockHitResult var15
                  && var16.getType() == Type.BLOCK
                  && var15.getBlockPos().equals(var9x)
                  && (var17 == null || var15.getSide() == var17);
               this.key(6, var14);
               return false;
            }
         }
      };
   }

   private boolean mayBreakInstead(BlockPos var1) {
      int var2 = this.floorOf(this.layer);
      AutoAreaDigger.Purpose var3 = this.placed.get(var1);
      return var3 != AutoAreaDigger.Purpose.MOVEMENT_SUPPORT
         && var3 != AutoAreaDigger.Purpose.SCAFFOLD
         && this.inside(var1)
         && var1.getY() >= var2
         && var1.getY() <= var2 + 2
         && !unbreakable(var1)
         && !this.skipped.contains(var1);
   }

   private boolean canPlaceTemporary(BlockPos var1) {
      return this.inside(var1) && mc.world.getBlockState(var1).isReplaceable() && !mc.player.getBoundingBox().intersects(new Box(var1));
   }

   private AutoAreaDigger.TempPlacement visiblePlacement(BlockPos var1) {
      if (!this.canPlaceTemporary(var1)) {
         return null;
      } else {
         for (Direction var5 : Direction.values()) {
            BlockPos var6 = var1.offset(var5);
            Direction var7 = var5.getOpposite();
            if (this.standable(var6) && this.canSeePlacementFace(var6, var7)) {
               return new AutoAreaDigger.TempPlacement(var1, var6, var7);
            }
         }

         return null;
      }
   }

   private boolean canSeePlacementFace(BlockPos var1, Direction var2) {
      return this.visibleFacePoint(var1, var2) != null;
   }

   private void placeTemporaryMiddle(BlockPos var1, Direction var2) {
      dlog(
         "TEMP MIDDLE want "
            + var1.toShortString()
            + " way="
            + var2
            + " face="
            + this.faceDump(var1, var2)
            + " left="
            + this.faceLeft(var1, var2)
            + " tempAt="
            + this.tempAt.getOrDefault(var1, 0)
            + " minedMid="
            + this.minedMiddles.contains(var1)
            + " from "
            + where()
            + " feet="
            + this.feet()
      );
      this.tempAt.merge(var1.toImmutable(), 1, Integer::sum);
      int var3 = this.buildingBlocks();
      if (var3 > 0) {
         this.warnedNoBlocks = false;
      }

      if (var3 == 0) {
         this.tempAt.put(var1.toImmutable(), 2);
         if (!this.warnedNoBlocks) {
            this.warnedNoBlocks = true;
            this.chat("Out of building blocks, so no temp blocks for the drill. Mining faces with the pickaxe until you add some.");
         }
      } else if (!mc.player.getBoundingBox().intersects(new Box(var1)) && !mc.player.getBoundingBox().intersects(new Box(var1.down()))) {
         float var4 = mc.player.getYaw();
         float var5 = mc.player.getPitch();
         List var6 = null;
         AutoAreaDigger.TempPlacement var7 = this.visiblePlacement(var1);
         if (var7 != null) {
            var6 = List.of(var7);
         } else if (this.canPlaceTemporary(var1) && var3 >= 2) {
            Direction var8 = var2.rotateYClockwise();

            for (Direction var10 : List.of(var8, var8.getOpposite(), Direction.UP, Direction.DOWN)) {
               BlockPos var11 = var1.offset(var10);
               AutoAreaDigger.TempPlacement var12 = this.visiblePlacement(var11);
               if (var12 != null) {
                  var6 = List.of(var12, new AutoAreaDigger.TempPlacement(var1, var11, var10.getOpposite()));
                  break;
               }
            }
         }

         if (var6 == null) {
            this.tempAt.put(var1.toImmutable(), 2);
         } else {
            this.placeTemporary(var6, var4, var5);
         }
      } else {
         if (this.tempBackoffs.merge(var1.toImmutable(), 1, Integer::sum) <= 3) {
            this.tempAt.computeIfPresent(var1.toImmutable(), (var0, var1x) -> var1x > 1 ? var1x - 1 : null);
         }

         this.act(AutoAreaDigger.Stage.MOVING, this.backOff(var1.down()));
      }
   }

   private void placeTemporary(List<AutoAreaDigger.TempPlacement> var1, float var2, float var3) {
      this.releaseInputs();
      int[] var4 = new int[]{0, 0, 0};
      AutoAreaDigger.BridgePlacement[] var5 = new AutoAreaDigger.BridgePlacement[1];
      AutoAreaDigger.Action var6 = () -> {
         AutoAreaDigger.TempPlacement var4x = var1.get(var4[0]);
         if (var5[0] != null) {
            var4[2]++;
            this.confirmFromWorld(var5[0], var4[2]);
            if (var5[0].state != null) {
               if (!solidSupport(var4x.target, var5[0].state)) {
                  return this.tempFailed(var4x, "the server removed it");
               } else {
                  this.unconfirmedBridgeSupports.remove(var4x.target);
                  dlog("TEMP PLACED " + var4x.target.toShortString() + " (" + blockName(var4x.target) + ")");
                  this.placed.put(var4x.target, AutoAreaDigger.Purpose.DRILL_ACTIVATION);
                  this.bridgePlacement = null;
                  var5[0] = null;
                  var4[1] = 0;
                  var4[2] = 0;
                  if (++var4[0] == var1.size()) {
                     this.settle = 3;
                     return true;
                  } else {
                     return false;
                  }
               }
            } else {
               return var4[2] > 60 ? this.tempFailed(var4x, "the server never confirmed it") : false;
            }
         } else if (++var4[1] > 60) {
            return this.tempFailed(var4x, "couldn't line up a click on " + var4x.anchor.toShortString());
         } else if (!this.canPlaceTemporary(var4x.target)) {
            if (this.standable(var4x.target)) {
               this.placed.put(var4x.target, AutoAreaDigger.Purpose.DRILL_ACTIVATION);
               var4[1] = 0;
               if (++var4[0] == var1.size()) {
                  this.settle = 3;
                  return true;
               } else {
                  return false;
               }
            } else {
               return this.tempFailed(var4x, "something is in the way");
            }
         } else if (!this.standable(var4x.anchor)) {
            BlockPos var8 = var1.get(var1.size() - 1).target;
            this.tempAt.computeIfPresent(var8, (var0, var1xx) -> var1xx > 1 ? var1xx - 1 : null);
            this.unconfirmedBridgeSupports.remove(var4x.target);
            this.bridgePlacement = null;
            return true;
         } else {
            Vec3d var5x = this.visibleFacePoint(var4x.anchor, var4x.face);
            if (var5x == null) {
               return this.tempFailed(var4x, "the side of " + var4x.anchor.toShortString() + " isn't visible");
            } else {
               this.aim.at(var5x);
               HitResult var6x = this.botHit();
               if (!bridgeHit(var6x, var4x.anchor, var4x.face)) {
                  return false;
               } else {
                  int var7 = this.blockSlot();
                  if (var7 < 0) {
                     return this.tempFailed(var4x, "no building blocks in the hotbar");
                  } else {
                     this.holdSlot(var7);
                     var5[0] = new AutoAreaDigger.BridgePlacement(var4x.target);
                     this.bridgePlacement = var5[0];
                     this.unconfirmedBridgeSupports.add(var4x.target);
                     var4[2] = 0;
                     if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, (BlockHitResult)var6x).isAccepted()) {
                        mc.player.swingHand(Hand.MAIN_HAND);
                     }

                     return false;
                  }
               }
            }
         }
      };
      this.act(AutoAreaDigger.Stage.TEMP_MIDDLE, this.then(var6, () -> this.restoreView(var2, var3)));
   }

   private Direction stepWay(AutoAreaDigger.Cell var1, AutoAreaDigger.Cell var2) {
      return var2.k != var1.k ? this.travelDirection(var2.k - var1.k) : this.acrossDirection(var2.a - var1.a);
   }

   private AutoAreaDigger.Action walk(List<AutoAreaDigger.Cell> var1) {
      return this.walk(var1, this.playerCell());
   }

   private AutoAreaDigger.Action walk(List<AutoAreaDigger.Cell> var1, AutoAreaDigger.Cell var2) {
      int var3 = this.floorOf(this.layer);
      int[] var4 = new int[]{0, 0, 0};
      double[] var5 = new double[]{mc.player.getX(), mc.player.getZ()};
      AutoAreaDigger.Cell[] var6 = new AutoAreaDigger.Cell[]{var2};
      return () -> {
         if (var4[0] >= var1.size()) {
            this.releaseInputs();
            return true;
         } else {
            AutoAreaDigger.Cell var6x = var1.get(var4[0]);
            if (var6x.equals(var6[0])) {
               var4[0]++;
               return false;
            } else {
               Direction var7 = this.stepWay(var6[0], var6x);
               BlockPos var8 = this.at(var6x.a, var3, var6x.k);
               double var9 = (var8.getX() + 0.5 - mc.player.getX()) * var7.getOffsetX()
                  + (var8.getZ() + 0.5 - mc.player.getZ()) * var7.getOffsetZ();
               boolean var11 = var4[0] == var1.size() - 1 || this.stepWay(var6x, var1.get(var4[0] + 1)) != var7;
               if (var9 < (var11 ? 0.18 : 0.45)) {
                  var6[0] = var6x;
                  var4[0]++;
                  if (var11) {
                     this.key(0, false);
                  }

                  return false;
               } else if (!this.walkable(var6x, var3)) {
                  this.releaseInputs();
                  return true;
               } else {
                  float var12 = var7.getPositiveHorizontalDegrees();
                  this.aim.look(var12, 8.0F);
                  boolean var13 = Math.abs(MathHelper.wrapDegrees(var12 - mc.player.getYaw())) < 6.0F;
                  this.stage = var13 ? AutoAreaDigger.Stage.MOVING : AutoAreaDigger.Stage.TURNING;
                  this.key(0, var13);
                  this.key(4, false);
                  if (var13) {
                     this.stayCentred(var7);
                  }

                  double var14 = Math.abs(mc.player.getX() - var5[0]) + Math.abs(mc.player.getZ() - var5[1]);
                  var5[0] = mc.player.getX();
                  var5[1] = mc.player.getZ();
                  var4[1] = var13 && var14 < 0.01 ? var4[1] + 1 : 0;
                  if (var4[1] > 10 && mc.player.isOnGround()) {
                     this.key(4, true);
                     var4[1] = 0;
                     if (++var4[2] > 3) {
                        this.releaseInputs();
                        this.section = null;
                        return true;
                     }
                  }

                  return false;
               }
            }
         }
      };
   }

   private AutoAreaDigger.Action nudge() {
      int[] var1 = new int[]{0};
      return () -> {
         double var2 = Math.floor(mc.player.getX()) + 0.5 - mc.player.getX();
         double var4 = Math.floor(mc.player.getZ()) + 0.5 - mc.player.getZ();
         if ((!(Math.abs(var2) < 0.18) || !(Math.abs(var4) < 0.18)) && ++var1[0] <= 30) {
            double var6 = Math.toRadians(mc.player.getYaw());
            double var8 = -Math.sin(var6) * var2 + Math.cos(var6) * var4;
            double var10 = -Math.cos(var6) * var2 - Math.sin(var6) * var4;
            this.key(0, var8 > 0.12);
            this.key(1, var8 < -0.12);
            this.key(3, var10 > 0.12);
            this.key(2, var10 < -0.12);
            return false;
         } else {
            this.releaseInputs();
            return true;
         }
      };
   }

   private void finish() {
      List<BlockPos> var1 = new ArrayList<>();
      int var2 = 0;

      for (int var3 = 0; var3 < this.width; var3++) {
         for (int var4 = 0; var4 < this.length; var4++) {
            for (int var5 = this.minY; var5 <= this.maxY; var5++) {
               BlockPos var6 = this.at(var3, var5, var4);
               if (!clearOfBlocks(var6) && !this.skipped.contains(var6)) {
                  var1.add(var6);
                  if (unbreakable(var6)) {
                     var2++;
                  }
               }
            }
         }
      }

      if (!var1.isEmpty()) {
         for (BlockPos var9 : var1) {
            this.skipped.add(var9.toImmutable());
         }

         this.chat(
            var1.size()
               + " block(s) are still in the area"
               + (var2 > 0 ? ", " + var2 + " of them unbreakable" : "")
               + " (first at "
               + var1.get(0).toShortString()
               + "). Leaving them."
         );
      }

      this.jobActive = false;
      this.halt();
      this.releaseFocus();
      BotInput.end();
      this.releaseBob();
      this.stage = AutoAreaDigger.Stage.COMPLETED;
      this.reason = "";
      this.chat("Finished" + (this.skipped.isEmpty() ? "." : ". " + this.skipped.size() + " block(s) were skipped and are still there."));
      if (!this.completeSent && this.notifyDone.getValue()) {
         this.completeSent = true;
         BlockPos var8 = mc.player.getBlockPos();
         this.sendDiscord(
            "Area finished digging out.\nPlayer: "
               + mc.player.getName().getString()
               + "\nServer: "
               + serverName()
               + "\nDimension: "
               + dimension()
               + "\nPosition: "
               + var8.toShortString()
               + "\nCorners: "
               + this.corner1.toShortString()
               + " and "
               + this.corner2.toShortString()
               + "\nSize: "
               + this.width
               + " wide, "
               + this.height
               + " high, "
               + this.length
               + " long\nTime: "
               + time(System.currentTimeMillis() - this.startedAt)
         );
      }
   }

   private static String serverName() {
      return mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "Singleplayer";
   }

   private static String dimension() {
      return mc.world == null ? "unknown" : mc.world.getRegistryKey().getValue().toString();
   }

   private static String time(long var0) {
      long var2 = var0 / 1000L;
      return var2 / 3600L + "h " + var2 / 60L % 60L + "m " + var2 % 60L + "s";
   }

   private void sendDiscord(String var1) {
      if (!this.notify.getValue()) {
         this.webhookNote = "Discord is off";
      } else {
         String var2 = this.webhook.getValue();
         if (var2 == null || var2.isBlank()) {
            this.webhookNote = "Paste your Discord webhook link into the Webhook URL box";
         } else if (!DiggerWebhook.validUrl(var2)) {
            this.webhookNote = "That isn't a Discord webhook link";
         } else {
            this.discord.send(var2, this.pingId.getValue(), var1, var1x -> this.webhookNote = var1x);
         }
      }
   }

   @EventHandler
   public void onPacket(EventPacket var1) {
      if (!var1.isSend() && !var1.isCancelled() && !this.unconfirmedBridgeSupports.isEmpty()) {
         if (var1.getPacket() instanceof BlockUpdateS2CPacket var2) {
            this.confirmBridge(var2.getPos(), var2.getState());
         } else if (var1.getPacket() instanceof ChunkDeltaUpdateS2CPacket var3) {
            var3.visitUpdates(this::confirmBridge);
         }
      }

      if (!var1.isSend()
         && this.jobActive
         && mc.player != null
         && mc.world != null
         && var1.getPacket() instanceof EntityStatusS2CPacket var5
         && var5.getStatus() == 35
         && var5.getEntity(mc.world) == mc.player) {
         BlockPos var7 = mc.player.getBlockPos();
         String var9 = "Totem popped — automatic disconnect triggered.\nPlayer: "
            + mc.player.getName().getString()
            + "\nServer: "
            + serverName()
            + "\nDimension: "
            + dimension()
            + "\nPosition: "
            + var7.toShortString()
            + "\nProgress: "
            + this.progressPercent()
            + "%\nCorners: "
            + this.corner1.toShortString()
            + " and "
            + this.corner2.toShortString();
         this.jobActive = false;
         this.stage = AutoAreaDigger.Stage.TOTEM_DISCONNECT;
         mc.execute(() -> {
            this.halt();
            this.releaseFocus();
            if (mc.getNetworkHandler() != null) {
               mc.getNetworkHandler().getConnection().disconnect(Text.literal("[Auto Area Digger] Totem popped at " + var7.toShortString()));
            }
         });
         if (this.notifyTotem.getValue()) {
            this.sendDiscord(var9);
         }
      }
   }

   public static void frame() {
      AutoAreaDigger var0 = active;
      if (var0 != null) {
         var0.aim.frame();
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D var1) {
      if (mc.player != null) {
         BlockPos var2 = this.corner1 != null ? this.corner1 : this.corner2;
         if (var2 != null) {
            BlockPos var3 = this.corner2 != null ? this.corner2 : var2;
            if (this.corner1 != null && this.corner2 == null) {
               var3 = var2;
            }

            Vec3d var4 = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f var5 = var1.getMatrixStack().peek().getPositionMatrix();
            Immediate var6 = mc.getBufferBuilders().getEntityVertexConsumers();
            int var7 = ColorUtil.getClientColor1(0) & 16777215;
            AreaDig.Area var8 = new AreaDig.Area(
               Math.min(var2.getX(), var3.getX()),
               Math.min(var2.getY(), var3.getY()),
               Math.min(var2.getZ(), var3.getZ()),
               Math.max(var2.getX(), var3.getX()),
               Math.max(var2.getY(), var3.getY()),
               Math.max(var2.getZ(), var3.getZ())
            );
            float var9 = (var7 >> 16 & 0xFF) / 255.0F;
            float var10 = (var7 >> 8 & 0xFF) / 255.0F;
            float var11 = (var7 & 0xFF) / 255.0F;
            if (this.corner1 != null && this.corner2 != null) {
               AreaDig.drawBox(var6, var5, var4, var8, var9, var10, var11, 0.04F, 0.8F);
            }

            if (this.corner1 != null) {
               AreaDig.drawOutline(var6, var5, var4, cornerBox(this.corner1), 0.35F, 1.0F, 0.45F);
            }

            if (this.corner2 != null) {
               AreaDig.drawOutline(var6, var5, var4, cornerBox(this.corner2), 1.0F, 0.42F, 0.35F);
            }
         }
      }
   }

   private static AreaDig.Area cornerBox(BlockPos var0) {
      return new AreaDig.Area(var0.getX(), var0.getY(), var0.getZ(), var0.getX(), var0.getY(), var0.getZ());
   }

   private long faceSignature(BlockPos var1, Direction var2) {
      Direction var3 = var2.rotateYClockwise();
      long var4 = 0L;
      int var6 = 0;

      for (int var7 = 0; var7 <= 1; var7++) {
         for (int var8 = -1; var8 <= 1; var8++) {
            for (int var9 = -1; var9 <= 1; var9++) {
               BlockPos var10 = var1.offset(var2, var7).offset(var3, var8).up(var9);
               if (!clearOfBlocks(var10)) {
                  var4 |= 1L << var6;
               }

               var6++;
            }
         }
      }

      return var4;
   }

   private int faceSettleTicks() {
      return this.holeWaitTicks() + 2;
   }

   private int holeWaitTicks() {
      int var1 = 150;
      if (mc.getNetworkHandler() != null && mc.player != null) {
         PlayerListEntry var2 = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
         if (var2 != null && var2.getLatency() > 0) {
            var1 = var2.getLatency();
         }
      }

      return Math.max(3, Math.min(80, var1 * 2 / 50 + 2));
   }

   private boolean placeTempInView(BlockPos var1, boolean var2) {
      HitResult var3 = this.botHit();
      int var4 = this.blockSlot();
      if (var3 instanceof BlockHitResult var5
         && var3.getType() == Type.BLOCK
         && var5.getBlockPos().offset(var5.getSide()).equals(var1)
         && this.standable(var5.getBlockPos())
         && this.canPlaceTemporary(var1)
         && var4 >= 0) {
         this.holdSlot(var4);
         dlog(
            "TEMP IN VIEW at "
               + var1.toShortString()
               + " against "
               + var5.getBlockPos().toShortString()
               + " "
               + var5.getSide()
               + " tempAt="
               + this.tempAt.getOrDefault(var1, 0)
               + " from "
               + where()
               + " feet="
               + this.feet()
         );
         this.tempAt.merge(var1.toImmutable(), 1, Integer::sum);
         if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, var5).isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
         }

         this.placed.put(var1.toImmutable(), AutoAreaDigger.Purpose.DRILL_ACTIVATION);
         return true;
      } else {
         if (var2) {
            this.tempAt.put(var1.toImmutable(), 2);
         }

         return false;
      }
   }

   private void key(int var1, boolean var2) {
      BotInput.set(var1, var2);
   }

   private HitResult botHit() {
      return mc.player.raycast(4.5, 1.0F, false);
   }

   private void chat(String var1) {
      dlog("CHAT " + var1);
      if (mc.player != null) {
         long var2 = System.currentTimeMillis();
         if (!var1.equals(this.lastChat) || var2 - this.lastChatAt > 3000L) {
            this.lastChat = var1;
            this.lastChatAt = var2;
            mc.player.sendMessage(Text.literal("§5[Auto Area Digger]§r " + var1), false);
         }
      }
   }

   private void skip(BlockPos var1, String var2) {
      if (this.skipped.add(var1.toImmutable())) {
         this.chat("Skipping the block at " + var1.toShortString() + " (" + var2 + ") and carrying on.");
      }

      this.key(6, false);
   }

   private int skipLayerLeftovers(int var1) {
      int var2 = 0;

      for (int var3 = 0; var3 < this.lanes; var3++) {
         for (int var4 = 0; var4 < this.length; var4++) {
            for (BlockPos var6 : this.remaining(new AutoAreaDigger.Section(var3, var1, var4))) {
               if (this.skipped.add(var6.toImmutable())) {
                  var2++;
               }
            }
         }
      }

      return var2;
   }

   private int quietPickaxe() {
      int var1 = (int)this.drillSlot.getValue().floatValue() - 1;
      int var2 = (int)this.normalSlot.getValue().floatValue() - 1;
      if (var2 >= 0 && var2 != var1 && mc.player.getInventory().getStack(var2).isIn(ItemTags.PICKAXES)) {
         return var2;
      } else {
         for (int var3 = 0; var3 < 9; var3++) {
            if (var3 != var1 && mc.player.getInventory().getStack(var3).isIn(ItemTags.PICKAXES)) {
               return var3;
            }
         }

         return -1;
      }
   }

   private AutoAreaDigger.Action then(AutoAreaDigger.Action var1, Supplier<AutoAreaDigger.Action> var2) {
      AutoAreaDigger.Action[] var3 = new AutoAreaDigger.Action[]{var1};
      boolean[] var4 = new boolean[]{false};
      return () -> {
         if (var3[0] == null) {
            return true;
         } else {
            boolean var4x = var3[0].tick();
            if (!this.jobActive || this.stage == AutoAreaDigger.Stage.PAUSED) {
               return true;
            } else if (!var4x) {
               return false;
            } else if (var4[0]) {
               return true;
            } else {
               var4[0] = true;
               var3[0] = var2.get();
               return var3[0] == null;
            }
         }
      };
   }

   private AutoAreaDigger.Action restoreView(float var1, float var2) {
      int[] var3 = new int[]{0};
      return () -> {
         this.stage = AutoAreaDigger.Stage.TURNING;
         return this.aim.look(var1, var2) || ++var3[0] > 40;
      };
   }

   private AutoAreaDigger.Action backOff(BlockPos var1) {
      int[] var2 = new int[]{0};
      return () -> {
         ClientPlayerEntity var3 = mc.player;
         if (var3.getBoundingBox().intersects(new Box(var1)) && ++var2[0] <= 25) {
            double var4 = var3.getX() - (var1.getX() + 0.5);
            double var6 = var3.getZ() - (var1.getZ() + 0.5);
            double var8 = Math.toRadians(var3.getYaw());
            double var10 = -Math.sin(var8) * var4 + Math.cos(var8) * var6;
            double var12 = -Math.cos(var8) * var4 - Math.sin(var8) * var6;
            this.key(5, true);
            this.key(0, var10 > 0.05);
            this.key(1, var10 < -0.05);
            this.key(3, var12 > 0.05);
            this.key(2, var12 < -0.05);
            return false;
         } else {
            this.releaseInputs();
            this.settle = 2;
            return true;
         }
      };
   }

   private Vec3d visibleFacePoint(BlockPos var1, Direction var2) {
      Vec3d var3 = mc.player.getEyePos();
      Vec3d var4 = faceCentre(var1, var2);
      Vec3d var5 = new Vec3d(var2.getOffsetX(), var2.getOffsetY(), var2.getOffsetZ());
      if (var3.subtract(var4).dotProduct(var5) <= 0.02) {
         return null;
      } else {
         Vec3d var6 = var2.getAxis() == Axis.X ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(1.0, 0.0, 0.0);
         Vec3d var7 = var2.getAxis() == Axis.Y ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(0.0, 1.0, 0.0);
         double[] var8 = new double[]{0.0, -0.3, 0.3};

         for (double var12 : var8) {
            for (double var17 : var8) {
               Vec3d var19 = var4.add(var6.multiply(var12)).add(var7.multiply(var17));
               if (!(var3.squaredDistanceTo(var19) > 19.36)) {
                  Vec3d var20 = var19.subtract(var5.multiply(0.01));
                  BlockHitResult var21 = mc.world.raycast(new RaycastContext(var3, var20, ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
                  if (bridgeHit(var21, var1, var2)) {
                     return var19;
                  }
               }
            }
         }

         return null;
      }
   }

   private boolean floating(BlockPos var1) {
      for (Direction var5 : Direction.values()) {
         BlockPos var6 = var1.offset(var5);
         if (this.inside(var6) && !clearOfBlocks(var6) && !this.skipped.contains(var6)) {
            return false;
         }
      }

      return true;
   }

   private boolean drillPlaneSafe(BlockPos var1, Direction var2) {
      int var3 = this.floorOf(this.layer);
      Direction[] var4 = var2.getAxis() == Axis.X
         ? new Direction[]{Direction.UP, Direction.SOUTH}
         : (
            var2.getAxis() == Axis.Y
               ? new Direction[]{Direction.EAST, Direction.SOUTH}
               : new Direction[]{Direction.EAST, Direction.UP}
         );

      for (int var5 = -1; var5 <= 1; var5++) {
         for (int var6 = -1; var6 <= 1; var6++) {
            BlockPos var7 = var1.offset(var4[0], var5).offset(var4[1], var6);
            if (!clearOfBlocks(var7)) {
               AutoAreaDigger.Purpose var8 = this.placed.get(var7);
               if (!this.inside(var7)
                  || var7.getY() < var3
                  || var7.getY() > var3 + 2
                  || var8 == AutoAreaDigger.Purpose.MOVEMENT_SUPPORT
                  || var8 == AutoAreaDigger.Purpose.SCAFFOLD) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private Direction safeDrillSide(BlockPos var1, boolean var2) {
      Vec3d var3 = mc.player.getEyePos();
      Direction var4 = null;
      double var5 = Double.MAX_VALUE;
      if (var1.getY() != this.floorOf(this.layer) + 1) {
         return null;
      } else {
         for (Direction var10 : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            if (clearOfBlocks(var1.offset(var10)) && this.drillPlaneSafe(var1, var10) && this.drillPlaneSafe(var1, var10.rotateYClockwise())) {
               Vec3d var11 = var2 ? this.visibleFacePoint(var1, var10) : faceCentre(var1, var10);
               if (var11 != null && var3.squaredDistanceTo(var11) < var5) {
                  var5 = var3.squaredDistanceTo(var11);
                  var4 = var10;
               }
            }
         }

         return var4;
      }
   }

   private int toolFor(BlockPos var1) {
      int var2 = (int)this.drillSlot.getValue().floatValue() - 1;
      if (isFalling(var1)) {
         int var3 = this.shovelSlot();
         return var3 >= 0 ? var3 : var2;
      } else {
         return amethyst(var1) ? this.normalPickaxe() : (!this.floating(var1) && this.safeDrillSide(var1, false) != null ? var2 : this.normalPickaxe());
      }
   }

   private BlockPos backingBlocker(ClientPlayerEntity var1, Direction var2, BlockPos var3) {
      Box var4 = var1.getBoundingBox().offset(var2.getOffsetX() * 0.3, 0.05, var2.getOffsetZ() * 0.3);
      BlockPos var5 = null;

      for (BlockPos var7 : BlockPos.iterate(
         MathHelper.floor(var4.minX),
         MathHelper.floor(var4.minY),
         MathHelper.floor(var4.minZ),
         MathHelper.floor(var4.maxX),
         MathHelper.floor(var4.maxY),
         MathHelper.floor(var4.maxZ)
      )) {
         if (!var7.equals(var3) && var7.getY() >= var1.getBlockY() && !clearOfBlocks(var7)) {
            Box var8 = mc.world.getBlockState(var7).getCollisionShape(mc.world, var7).getBoundingBox().offset(var7);
            if (var8.intersects(var4) && (var5 == null || var7.getY() < var5.getY())) {
               var5 = var7.toImmutable();
            }
         }
      }

      return var5;
   }

   private BlockPos firstBlockToward(BlockPos var1) {
      Vec3d var2 = mc.player.getEyePos();
      BlockHitResult var3 = mc.world
         .raycast(new RaycastContext(var2, Vec3d.ofCenter(var1), ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
      return var3 != null && var3.getType() == Type.BLOCK ? var3.getBlockPos() : null;
   }

   private Vec3d bestMinePoint(BlockPos var1) {
      Vec3d var2 = mc.player.getEyePos();
      Vec3d var3 = null;
      double var4 = Double.MAX_VALUE;

      for (Direction var9 : Direction.values()) {
         if (clearOfBlocks(var1.offset(var9))) {
            Vec3d var10 = this.visibleFacePoint(var1, var9);
            if (var10 != null && var2.squaredDistanceTo(var10) < var4) {
               var4 = var2.squaredDistanceTo(var10);
               var3 = var10;
            }
         }
      }

      return var3;
   }

   private static boolean isFalling(BlockPos var0) {
      return mc.world.getBlockState(var0).getBlock() instanceof FallingBlock;
   }

   private static boolean amethyst(BlockPos pos) {
      String id = Registries.BLOCK.getId(mc.world.getBlockState(pos).getBlock()).getPath();
      return id.endsWith("amethyst_bud") || id.equals("amethyst_cluster") || id.equals("budding_amethyst");
   }

   private AutoAreaDigger.Action breakCrystalHere(BlockPos crystal, int tool) {
      int[] ticks = new int[]{0, 0};
      dlog(
         "CRYSTAL "
            + crystal.toShortString()
            + " "
            + blockName(crystal)
            + " misses="
            + this.crystalMisses.getOrDefault(crystal, 0)
            + " from "
            + where()
            + " feet="
            + this.feet()
      );
      return () -> {
         if (amethyst(crystal) && ++ticks[0] <= 100 && (ticks[0] <= 50 || ticks[1] != 0)) {
            this.holdSlot(tool);
            this.aim.at(crystalCentre(crystal));
            HitResult hit = this.botHit();
            boolean onIt = hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK && blockHit.getBlockPos().equals(crystal);
            if (onIt) {
               ticks[1]++;
            }

            this.key(6, onIt);
            return false;
         } else {
            this.key(6, false);
            if (amethyst(crystal)) {
               boolean before = this.crystalTried.containsKey(crystal.toImmutable());
               this.crystalMisses.merge(crystal.toImmutable(), 1, Integer::sum);
               this.crystalTried.put(crystal.toImmutable(), System.currentTimeMillis());
               if (before && crystal.getY() >= this.floorOf(this.layer)) {
                  this.skipped.add(crystal.toImmutable());
               }

               dlog("SKIP crystal " + crystal.toShortString());
            }

            return true;
         }
      };
   }

   private static Vec3d crystalCentre(BlockPos pos) {
      VoxelShape shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
      return shape.isEmpty()
         ? Vec3d.ofCenter(pos)
         : shape.getBoundingBox().getCenter().add(pos.getX(), pos.getY(), pos.getZ());
   }

   private BlockPos amethystAhead(Direction way) {
      BlockPos feet = mc.player.getBlockPos();
      int floor = this.floorOf(this.layer);
      Direction across = way.rotateYClockwise();

      for (int ahead = 0; ahead <= 2; ahead++) {
         for (int side = -1; side <= 1; side++) {
            for (int up = -1; up <= 2; up++) {
               BlockPos spot = feet.offset(way, ahead).offset(across, side);
               BlockPos pos = new BlockPos(spot.getX(), floor + up, spot.getZ());
               if ((this.inside(pos) || up < 0)
                  && amethyst(pos)
                  && (
                     !Registries.BLOCK.getId(mc.world.getBlockState(pos).getBlock()).getPath().equals("budding_amethyst")
                        || this.bestMinePoint(pos) != null
                  )
                  && !this.skipped.contains(pos)
                  && (
                     ahead <= 1 && side == 0 && !this.crystalTried.containsKey(pos)
                        || System.currentTimeMillis() - this.crystalTried.getOrDefault(pos, 0L) > 6000L
                  )
                  && this.crystalMisses.getOrDefault(pos, 0) < 3
                  && mc.player.getEyePos().squaredDistanceTo(crystalCentre(pos)) <= 20.0) {
                  return pos;
               }
            }
         }
      }

      return null;
   }

   private boolean gravityAbove(BlockPos var1) {
      return isFalling(var1.up());
   }

   private boolean fallingInto(BlockPos var1) {
      Box var2 = new Box(
         var1.getX() - 0.2,
         var1.getY(),
         var1.getZ() - 0.2,
         var1.getX() + 1.2,
         var1.getY() + 9.0,
         var1.getZ() + 1.2
      );
      return !mc.world.getEntitiesByClass(FallingBlockEntity.class, var2, var0 -> true).isEmpty();
   }

   private void recoverFromFall(int var1) {
      BlockPos var2 = mc.player.getBlockPos();
      int var3 = var1 - var2.getY();
      if (var3 > 12) {
         this.pause(
            "Fell "
               + var3
               + " blocks below Y="
               + var1
               + " at "
               + var2.toShortString()
               + ", too far to tower back up. Move back onto Y="
               + var1
               + " and press Resume."
         );
      } else if (this.buildingBlocks() < var3) {
         this.pause(
            "Fell below Y=" + var1 + " at " + var2.toShortString() + " and need " + var3 + " building blocks to tower back up. Add some, then press Resume."
         );
      } else {
         this.chat("Fell to " + var2.toShortString() + ". Towering back up " + var3 + " block(s) to Y=" + var1 + ".");
         this.act(AutoAreaDigger.Stage.TOWERING, this.tower(var1));
      }
   }

   private AutoAreaDigger.Action tower(int var1) {
      int[] var2 = new int[]{Integer.MIN_VALUE, 0, 0, 0, 0, 0, 0};
      return () -> {
         ClientPlayerEntity var3 = mc.player;
         this.stage = AutoAreaDigger.Stage.TOWERING;
         int var4 = var3.getBlockY();
         if (var3.isOnGround() && var4 >= var1) {
            this.releaseInputs();
            this.settle = 4;
            return true;
         } else {
            if (var2[2] > 0) {
               var2[2]--;
            }

            if (var2[6] > 0) {
               var2[6]--;
            }

            this.key(0, false);
            this.key(1, false);
            this.key(2, false);
            this.key(3, false);
            if (!var3.isOnGround()) {
               this.key(4, false);
               this.aim.look(var3.getYaw(), 89.0F);
               if (var2[0] != Integer.MIN_VALUE && var2[2] == 0 && var3.getY() >= var2[0] + 1.0) {
                  BlockPos var5 = new BlockPos(var2[4], var2[0], var2[5]);
                  BlockPos var6 = var5.down();
                  if (mc.world.getBlockState(var5).isReplaceable() && this.standable(var6) && !var3.getBoundingBox().intersects(new Box(var5))) {
                     HitResult var7 = this.botHit();
                     if (var7 instanceof BlockHitResult var8
                        && var7.getType() == Type.BLOCK
                        && var8.getBlockPos().equals(var6)
                        && var8.getSide() == Direction.UP) {
                        if (mc.interactionManager.interactBlock(var3, Hand.MAIN_HAND, var8).isAccepted()) {
                           var3.swingHand(Hand.MAIN_HAND);
                        }

                        this.placed.put(var5.toImmutable(), AutoAreaDigger.Purpose.SCAFFOLD);
                        var2[2] = 8;
                     }
                  }
               }

               return false;
            } else {
               BlockPos var18 = var3.getBlockPos();
               if (var4 != var2[0]) {
                  var2[0] = var4;
                  var2[1] = 0;
                  var2[3] = 0;
                  var2[4] = var18.getX();
                  var2[5] = var18.getZ();
               }

               for (BlockPos crystal : new BlockPos[]{var18, var18.up()}) {
                  if (amethyst(crystal)) {
                     int crystalTool = this.normalPickaxe();
                     if (crystalTool >= 0) {
                        this.releaseInputs();
                        this.action = this.then(this.breakCrystalHere(crystal, crystalTool), () -> this.tower(var1));
                     }

                     return false;
                  }
               }

               if (++var2[1] <= 200 && var2[3] <= 6) {
                  BlockPos var19 = var18.up(2);
                  if (!clearOfBlocks(var19)) {
                     this.key(4, false);
                     if (unbreakable(var19)) {
                        this.pause("Bedrock above " + var18.toShortString() + " stops me from towering up.");
                        return true;
                     } else {
                        int var21 = this.toolFor(var19);
                        if (var21 >= 0) {
                           this.action = this.then(this.mine(var19, var21, null, 300), () -> this.tower(var1));
                        }

                        return false;
                     }
                  } else {
                     int var20 = this.blockSlot();
                     if (var20 < 0) {
                        this.pause("Out of building blocks while towering up at " + var18.toShortString() + ". Add some, then press Resume.");
                        return true;
                     } else {
                        this.holdSlot(var20);
                        this.aim.look(var3.getYaw(), 89.0F);
                        double var22 = var18.getX() + 0.5 - var3.getX();
                        double var10 = var18.getZ() + 0.5 - var3.getZ();
                        if (!(Math.abs(var22) > 0.22) && !(Math.abs(var10) > 0.22)) {
                           this.key(5, false);
                           boolean var23 = var3.getPitch() > 70.0F && var2[6] == 0;
                           this.key(4, var23);
                           if (var23) {
                              var2[3]++;
                              var2[6] = 10;
                           }

                           return false;
                        } else {
                           double var12 = Math.toRadians(var3.getYaw());
                           double var14 = -Math.sin(var12) * var22 + Math.cos(var12) * var10;
                           double var16 = -Math.cos(var12) * var22 - Math.sin(var12) * var10;
                           this.key(5, true);
                           this.key(0, var14 > 0.08);
                           this.key(1, var14 < -0.08);
                           this.key(3, var16 > 0.08);
                           this.key(2, var16 < -0.08);
                           this.key(4, false);
                           return false;
                        }
                     }
                  }
               } else {
                  this.pause("Couldn't tower up at " + var18.toShortString() + ": the block under my feet wouldn't place.");
                  return true;
               }
            }
         }
      };
   }

   private AutoAreaDigger.Cell pickShaft(AutoAreaDigger.Cell var1) {
      List<AutoAreaDigger.Cell> var2 = new ArrayList<>();

      for (int var6 : new int[]{0, this.lanes - 1}) {
         for (int var10 : new int[]{0, this.length - 1}) {
            AutoAreaDigger.Cell var11 = new AutoAreaDigger.Cell(var6 * 3 + 1, var10);
            if (!this.badShafts.contains(var11) && !var2.contains(var11)) {
               var2.add(var11);
            }
         }
      }

      var2.sort(Comparator.comparingInt(var1xx -> Math.abs(var1xx.a - var1.a) + Math.abs(var1xx.k - var1.k)));
      return var2.isEmpty() ? null : var2.get(0);
   }

   private void abandonShaft() {
      BlockPos var1 = mc.player.getBlockPos();
      this.badShafts.add(this.playerCell());
      this.goingDown = false;
      int var2 = this.floorOf(this.layer);
      this.chat("Can't dig down at " + var1.toShortString() + ". Going back up to try another corner.");
      if (var1.getY() < var2) {
         this.act(AutoAreaDigger.Stage.TOWERING, this.tower(var2));
      }
   }

   private void confirmFromWorld(AutoAreaDigger.BridgePlacement var1, int var2) {
      if (var1 != null && var1.state == null && var2 >= 14) {
         BlockState var3 = mc.world.getBlockState(var1.target);
         if (solidSupport(var1.target, var3)) {
            var1.state = var3;
            this.unconfirmedBridgeSupports.remove(var1.target);
         }
      }
   }

   private boolean tempFailed(AutoAreaDigger.TempPlacement var1, String var2) {
      this.unconfirmedBridgeSupports.remove(var1.target);
      this.bridgePlacement = null;
      dlog("TEMP FAILED at " + var1.target.toShortString() + " failed: " + var2);
      return true;
   }

   private interface Action {
      boolean tick();
   }

   private static final class BridgePlacement {
      private final BlockPos target;
      private BlockState state;

      private BridgePlacement(BlockPos var1) {
         this.target = var1;
      }
   }

   private record Cell(int a, int k) {
   }

   private static enum Purpose {
      MOVEMENT_SUPPORT,
      DRILL_ACTIVATION,
      SCAFFOLD;
   }

   private record Section(int lane, int layer, int k) {
   }

   public static enum Stage {
      IDLE("Idle"),
      SELECTING("Selecting"),
      VALIDATING("Checking"),
      MOVING("Moving"),
      COLLECTING("Collecting drops"),
      BRIDGING("Bridging"),
      GRAVEL("Mining gravel"),
      TEMP_MIDDLE("Placing middle block"),
      DRILLING("Drilling"),
      CLEANUP("Mining leftovers"),
      TURNING("Turning"),
      LAYER_CHANGE("Changing layer"),
      PAUSED("Paused"),
      STOPPED("Stopped"),
      COMPLETED("Completed"),
      TOTEM_DISCONNECT("Totem popped"),
      MENDING("Mending pickaxe"),
      EATING("Eating"),
      TOWERING("Towering up"),
      CRAWL_RECOVERY("Backing out to retry");

      public final String label;

      private Stage(String nullxx) {
         this.label = nullxx;
      }
   }

   private record TempPlacement(BlockPos target, BlockPos anchor, Direction face) {
   }
}
