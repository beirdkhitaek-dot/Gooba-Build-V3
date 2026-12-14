package ru.avdeeeeeva.module.impl.donut;

import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.goobaa.InputControl;
import ru.avdeeeeeva.goobaa.dig.DigEngine;
import ru.avdeeeeeva.goobaa.dig.DigPlan;
import ru.avdeeeeeva.goobaa.port.GModule;
import ru.avdeeeeeva.goobaa.schematic.Schematic;
import ru.avdeeeeeva.manager.event_impl.EventLook;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.AreaPanelSetting;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.ClientLayers;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Area Dig",
   category = Category.DONUT,
   subcategory = Subcategory.TOOLS,
   desc = "Turn on Freecam, left and right click two corners, and it digs all of it out (or round you, or a schematic)"
)
@Environment(EnvType.CLIENT)
public class AreaDig extends Module {
   public final ModeSetting selectWith = new ModeSetting(this, "Select with", "Corners", "Around me", "Schematic");
   public final BindSetting selectKey = new BindSetting(this, "Select key", 71);
   public final BindSetting activationKey = new BindSetting(this, "Start / pause key", 72);
   public final SliderSetting aroundWidth = new SliderSetting(this, "Width", 9.0F, 3.0F, 64.0F, 1.0F).setVisible(() -> this.selectWith.is("Around me"));
   public final SliderSetting aroundDepth = new SliderSetting(this, "Depth", 4.0F, 1.0F, 64.0F, 1.0F).setVisible(() -> this.selectWith.is("Around me"));
   public final BooleanSetting resetPoints = new BooleanSetting(this, "Reset Points", false).onAction(this::resetFromSetting);
   public final StringSetting corner1Text = new StringSetting(this, "Corner 1", "not set");
   public final StringSetting corner2Text = new StringSetting(this, "Corner 2", "not set");
   public final BooleanSetting showPanel = new BooleanSetting(this, "Show Area Panel", true);
   public final AreaPanelSetting panel = new AreaPanelSetting(this, "Area Panel").setVisible(this.showPanel::getValue);
   public final BooleanSetting drillMode = new BooleanSetting(this, "Drill mode", true);
   public final SliderSetting drillSlot = new SliderSetting(this, "Drill slot", 0.0F, 0.0F, 9.0F, 1.0F);
   public final BooleanSetting useSponges = new BooleanSetting(this, "Use sponges", true);
   public final SliderSetting humanize = new SliderSetting(this, "Humanize", 70.0F, 0.0F, 100.0F, 5.0F);
   public final BooleanSetting showArea = new BooleanSetting(this, "Show area", true);
   private static AreaDig instance;
   private final AreaPreview preview = new AreaPreview();
   private static final boolean DEBUG_CLICKS = Boolean.getBoolean("goobaa.dig.debug");
   private boolean selecting;
   private boolean wasChoosing;
   private boolean freecamOurs;
   private final long[] cornerFlash = new long[2];
   private long hintAt;
   private List<Path> schematics = List.of();
   private int schematicIndex;
   private Schematic schematic;
   private int schematicTurns;
   private BlockPos schematicAnchor;
   private final boolean[] arrowDown = new boolean[2];
   private final DigEngine engine = new DigEngine(new DigEngine.Config() {
      @Override
      public boolean useSponges() {
         return AreaDig.this.useSponges.getValue();
      }

      @Override
      public double humanize() {
         return AreaDig.this.humanize.getValue().floatValue();
      }
   });
   private final boolean[] keyDown = new boolean[2];
   private long lastFrameNanos;
   private long digStartedAt;

   public AreaDig() {
      instance = this;
   }

   private static String describe(BlockPos p) {
      return p == null ? "not set" : p.getX() + ", " + p.getY() + ", " + p.getZ();
   }

   private static BlockPos parse(String text) {
      String[] parts = text == null ? new String[0] : text.split(",");
      if (parts.length != 3) {
         return null;
      } else {
         try {
            return new BlockPos(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim()));
         } catch (NumberFormatException var3) {
            return null;
         }
      }
   }

   public BlockPos corner(int corner) {
      return parse((corner == 1 ? this.corner1Text : this.corner2Text).getValue());
   }

   public AreaDig.Area area() {
      BlockPos a = this.corner(1);
      BlockPos b = this.corner(2);
      return a != null && b != null
         ? new AreaDig.Area(
            Math.min(a.getX(), b.getX()),
            Math.min(a.getY(), b.getY()),
            Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()),
            Math.max(a.getY(), b.getY()),
            Math.max(a.getZ(), b.getZ())
         )
         : null;
   }

   private boolean choosing() {
      if (!this.isEnabled() || this.engine.running()) {
         return false;
      } else if (this.selecting) {
         return true;
      } else {
         Freecam fc = Freecam.get();
         return fc != null && fc.isActive();
      }
   }

   public static boolean onSelectClick(boolean attack) {
      AreaDig dig = instance;
      if (DEBUG_CLICKS) {
         System.out.println("[Area Dig] click " + (attack ? "left" : "right") + " choosing=" + (dig != null && dig.choosing()));
      }

      if (dig != null && mc.player != null && mc.currentScreen == null && dig.choosing()) {
         BlockHitResult hit = dig.lookedAt();
         if (dig.selectWith.is("Schematic")) {
            if (attack) {
               dig.placeSchematic(hit);
            } else {
               dig.rotateSchematic();
            }

            return true;
         } else {
            if (hit != null) {
               if (!dig.selectWith.is("Corners")) {
                  dig.selectWith.set("Corners");
               }

               dig.setCorner(attack ? 1 : 2, hit.getBlockPos().toImmutable());
            }

            return true;
         }
      } else {
         return false;
      }
   }

   private void setCorner(int which, BlockPos pos) {
      (which == 1 ? this.corner1Text : this.corner2Text).set(describe(pos));
      this.cornerFlash[which - 1] = System.currentTimeMillis();
      AreaDig.Area area = this.area();
      if (area != null) {
         NotificationManager.send(
            "Corner "
               + which
               + " set. Area "
               + area.sizeX()
               + " x "
               + area.sizeY()
               + " x "
               + area.sizeZ()
               + " ("
               + (long)area.sizeX() * area.sizeY() * area.sizeZ()
               + " blocks) - "
               + keyName(this.activationKey)
               + " to dig",
            NotificationManager.Type.INFO
         );
      } else {
         NotificationManager.send("Corner " + which + " set: " + describe(pos), NotificationManager.Type.INFO);
      }
   }

   public static boolean blocksBreaking() {
      AreaDig dig = instance;
      return dig != null && dig.isEnabled() && mc.currentScreen == null ? dig.choosing() : false;
   }

   private BlockHitResult lookedAt() {
      if (mc.world != null && mc.player != null) {
         Camera cam = mc.gameRenderer.getCamera();
         Vec3d from = cam.getCameraPos();
         float yaw = cam.getYaw();
         float pitch = cam.getPitch();
         Vec3d dir = Vec3d.fromPolar(pitch, yaw);
         BlockHitResult hit = mc.world
            .raycast(new RaycastContext(from, from.add(dir.multiply(160.0)), ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
         return hit != null && hit.getType() == HitResult.Type.BLOCK ? hit : null;
      } else {
         return null;
      }
   }

   private void startSelecting() {
      if (this.engine.running()) {
         NotificationManager.send("Area Dig: stop the dig first (" + keyName(this.activationKey) + ")", NotificationManager.Type.INFO);
      } else {
         this.selecting = true;
         Freecam fc = Freecam.get();
         if (fc != null && !fc.isEnabled()) {
            fc.setEnabled(true, false);
            this.freecamOurs = true;
         }

         if (this.selectWith.is("Schematic")) {
            this.loadSchematics();
         }

         this.hintAt = 0L;
      }
   }

   private void stopSelecting() {
      this.selecting = false;
      Freecam fc = Freecam.get();
      if (fc != null && this.freecamOurs && fc.isEnabled()) {
         fc.setEnabled(false, false);
      }

      this.freecamOurs = false;
   }

   private void showHint() {
      if (this.choosing() && mc.player != null && System.currentTimeMillis() - this.hintAt >= 1500L) {
         this.hintAt = System.currentTimeMillis();
         String msg;
         if (this.selectWith.is("Schematic")) {
            msg = this.schematics.isEmpty()
               ? "§cNo schematics: put .litematic / .schem / .nbt files in .minecraft/goobaa/schematics"
               : "§b"
                  + this.schematicName()
                  + " §7("
                  + (this.schematicIndex + 1)
                  + "/"
                  + this.schematics.size()
                  + ")  §fLeft click§7 place  §fRight click§7 turn  §f← →§7 other file  §f"
                  + keyName(this.activationKey)
                  + "§7 dig";
         } else {
            msg = "§fLeft click§7 corner 1   §fRight click§7 corner 2   §f" + keyName(this.activationKey) + "§7 dig";
         }

         mc.player.sendMessage(Text.literal(msg), true);
      }
   }

   private static String keyName(BindSetting k) {
      int code = k.getValue();
      if (code < 0) {
         return "(no key)";
      } else {
         try {
            return Type.KEYSYM.createFromCode(code).getLocalizedText().getString().toUpperCase();
         } catch (Exception var3) {
            return "key " + code;
         }
      }
   }

   public static Schematic placedSchematic() {
      return instance == null ? null : instance.schematic;
   }

   public static BlockPos placedAnchor() {
      return instance == null ? null : instance.schematicAnchor;
   }

   public static int placedTurns() {
      return instance == null ? 0 : instance.schematicTurns;
   }

   private void loadSchematics() {
      this.schematics = Schematic.list();
      if (this.schematicIndex >= this.schematics.size()) {
         this.schematicIndex = 0;
      }

      this.loadCurrentSchematic();
   }

   private void loadCurrentSchematic() {
      this.schematic = null;
      if (!this.schematics.isEmpty()) {
         try {
            this.schematic = Schematic.load(this.schematics.get(this.schematicIndex));
         } catch (Exception var2) {
            GModule.LOGGER.warn("[Area Dig] could not read {}", this.schematics.get(this.schematicIndex), var2);
            NotificationManager.send(
               "Could not read " + this.schematics.get(this.schematicIndex).getFileName() + ": " + var2.getMessage(), NotificationManager.Type.INFO
            );
         }

         this.schematicAnchor = null;
         this.hintAt = 0L;
      }
   }

   private String schematicName() {
      return this.schematic == null ? "?" : this.schematic.name;
   }

   private AreaDig.Area schematicBox(BlockPos at) {
      if (this.schematic != null && at != null) {
         int[] sz = this.schematic.rotatedSize(this.schematicTurns);
         return new AreaDig.Area(
            at.getX(),
            at.getY(),
            at.getZ(),
            at.getX() + sz[0] - 1,
            at.getY() + sz[1] - 1,
            at.getZ() + sz[2] - 1
         );
      } else {
         return null;
      }
   }

   private BlockPos schematicHover() {
      BlockHitResult hit = this.lookedAt();
      return hit == null ? null : hit.getBlockPos().toImmutable();
   }

   private void placeSchematic(BlockHitResult hit) {
      if (this.schematic != null && hit != null) {
         this.schematicAnchor = hit.getBlockPos().toImmutable();
         AreaDig.Area box = this.schematicBox(this.schematicAnchor);
         this.corner1Text.set(describe(new BlockPos(box.minX(), box.minY(), box.minZ())));
         this.corner2Text.set(describe(new BlockPos(box.maxX(), box.maxY(), box.maxZ())));
         this.cornerFlash[0] = this.cornerFlash[1] = System.currentTimeMillis();
         NotificationManager.send(
            this.schematic.name
               + " placed ("
               + box.sizeX()
               + " x "
               + box.sizeY()
               + " x "
               + box.sizeZ()
               + ") - "
               + keyName(this.activationKey)
               + " to dig it out",
            NotificationManager.Type.INFO
         );
      }
   }

   private void rotateSchematic() {
      this.schematicTurns = this.schematicTurns + 1 & 3;
      if (this.schematicAnchor != null) {
         AreaDig.Area box = this.schematicBox(this.schematicAnchor);
         this.corner1Text.set(describe(new BlockPos(box.minX(), box.minY(), box.minZ())));
         this.corner2Text.set(describe(new BlockPos(box.maxX(), box.maxY(), box.maxZ())));
      }
   }

   private void schematicArrows() {
      boolean left = InputUtil.isKeyPressed(mc.getWindow(), 263);
      boolean right = InputUtil.isKeyPressed(mc.getWindow(), 262);
      if (!this.schematics.isEmpty()) {
         if (left && !this.arrowDown[0]) {
            this.schematicIndex = (this.schematicIndex + this.schematics.size() - 1) % this.schematics.size();
            this.loadCurrentSchematic();
         }

         if (right && !this.arrowDown[1]) {
            this.schematicIndex = (this.schematicIndex + 1) % this.schematics.size();
            this.loadCurrentSchematic();
         }
      }

      this.arrowDown[0] = left;
      this.arrowDown[1] = right;
   }

   public boolean digging() {
      return this.engine.running();
   }

   public void testSetup(BlockPos a, BlockPos b, boolean drill) {
      this.selectWith.set("Corners");
      this.corner1Text.set(describe(a));
      this.corner2Text.set(describe(b));
      this.drillMode.set(drill);
      this.drillSlot.set(0.0F);
      this.humanize.set(70.0F);
   }

   public void testAround(int w, int d, boolean drill) {
      this.selectWith.set("Around me");
      this.aroundWidth.set((float)w);
      this.aroundDepth.set((float)d);
      this.drillMode.set(drill);
      this.drillSlot.set(0.0F);
      this.humanize.set(70.0F);
   }

   public boolean testSchematic(String file, BlockPos anchor, int turns, boolean drill) {
      this.selectWith.set("Schematic");
      this.loadSchematics();
      boolean found = false;

      for (int i = 0; i < this.schematics.size(); i++) {
         if (this.schematics.get(i).getFileName().toString().startsWith(file)) {
            this.schematicIndex = i;
            this.loadCurrentSchematic();
            found = this.schematic != null;
            break;
         }
      }

      if (!found) {
         return false;
      } else {
         this.schematicTurns = turns & 3;
         this.placeSchematic(new BlockHitResult(Vec3d.ofCenter(anchor), Direction.UP, anchor, false));
         this.drillMode.set(drill);
         this.drillSlot.set(0.0F);
         this.humanize.set(70.0F);
         return true;
      }
   }

   public void testStart() {
      this.startOrPause();
   }

   public boolean testRunning() {
      return this.engine.running();
   }

   public String testState() {
      return this.engine.phase();
   }

   public int testKept() {
      return this.engine.keptCount();
   }

   public void testSelecting(boolean on) {
      if (on) {
         this.startSelecting();
      } else {
         this.stopSelecting();
      }
   }

   public BlockPos[] testBox() {
      DigPlan p = this.engine.plan();
      return p == null ? null : new BlockPos[]{new BlockPos(p.x0, p.y0, p.z0), new BlockPos(p.x1, p.y1, p.z1)};
   }

   private boolean down(BindSetting k) {
      int code = k.getValue();
      if (code >= 0 && mc.getWindow() != null) {
         return code <= 7 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), code) == 1 : InputUtil.isKeyPressed(mc.getWindow(), code);
      } else {
         return false;
      }
   }

   @EventHandler
   public void onPreTick(EventPreTick event) {
      if (mc.player != null && mc.world != null) {
         boolean sel = this.down(this.selectKey);
         boolean start = this.down(this.activationKey);
         boolean selPress = sel && !this.keyDown[0];
         boolean startPress = start && !this.keyDown[1];
         this.keyDown[0] = sel;
         this.keyDown[1] = start;
         if (!this.selectWith.is("Corners") && !this.selectWith.is("Around me") && !this.selectWith.is("Schematic")) {
            this.selectWith.set("Corners");
         }

         boolean choosing = this.choosing();
         if (choosing && !this.wasChoosing) {
            if (this.selectWith.is("Schematic")) {
               this.loadSchematics();
            }

            this.hintAt = 0L;
         }

         this.wasChoosing = choosing;
         if (mc.currentScreen == null) {
            if (selPress && !this.selectWith.is("Around me")) {
               if (this.selecting) {
                  this.stopSelecting();
               } else {
                  this.startSelecting();
               }
            }

            if (startPress) {
               this.startOrPause();
            }

            if (choosing && this.selectWith.is("Schematic")) {
               this.schematicArrows();
            }

            this.showHint();
         }

         this.engine.tick();
      }
   }

   private void startOrPause() {
      if (this.engine.running()) {
         this.engine.setPaused(!this.engine.isPaused());
         NotificationManager.send(this.engine.isPaused() ? "Area Dig paused" : "Area Dig going on", NotificationManager.Type.INFO);
      } else {
         BlockPos a;
         BlockPos b;
         if (this.selectWith.is("Around me")) {
            BlockPos feet = mc.player.getBlockPos();
            int w = Math.round(this.aroundWidth.getValue());
            int h = w / 2;
            int top = feet.getY() + (this.drillMode.getValue() ? 2 : 1);
            a = new BlockPos(feet.getX() - h, top, feet.getZ() - h);
            b = new BlockPos(feet.getX() + w - h - 1, feet.getY() - Math.round(this.aroundDepth.getValue()), feet.getZ() + w - h - 1);
            this.corner1Text.set(describe(a));
            this.corner2Text.set(describe(b));
         } else {
            a = this.corner(1);
            b = this.corner(2);
            if (a == null || b == null) {
               NotificationManager.send("Area Dig: pick two corners first (turn on Freecam, left and right click)", NotificationManager.Type.INFO);
               return;
            }
         }

         if (this.selecting) {
            this.stopSelecting();
         }

         Freecam fc = Freecam.get();
         if (fc != null && fc.isEnabled()) {
            fc.setEnabled(false, false);
         }

         int slot = this.drillSlot();
         if (this.drillMode.getValue() && slot >= 1 && slot <= 9) {
            mc.player.getInventory().setSelectedSlot(slot - 1);
         }

         if (this.engine.start(a, b, this.drillMode.getValue())) {
            this.digStartedAt = System.currentTimeMillis();
         }
      }
   }

   @EventHandler
   public void onLook(EventLook event) {
      if (this.engine.running() && !this.engine.isPaused() && InputControl.cameraLocked()) {
         event.cancel();
      }
   }

   @Override
   protected void onDisable() {
      this.engine.stop();
      if (this.selecting) {
         this.stopSelecting();
      }
   }

   private void resetFromSetting() {
      if (this.resetPoints.getValue()) {
         this.resetPoints.set(false);
         this.clearCorners();
      }
   }

   public void clearCorners() {
      this.corner1Text.set("not set");
      this.corner2Text.set("not set");
      NotificationManager.send("Area Dig: points reset - turn on Freecam and click two new corners", NotificationManager.Type.INFO);
   }

   @Override
   protected void onEnable() {
      if (this.area() == null) {
         NotificationManager.send(
            this.selectWith.is("Around me")
               ? "Area Dig: " + keyName(this.activationKey) + " digs round you"
               : "Area Dig: turn on Freecam, left click corner 1, right click corner 2, " + keyName(this.activationKey) + " to dig",
            NotificationManager.Type.INFO
         );
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.player != null) {
         this.scanMap();
      }
   }

   private void scanMap() {
      this.preview.scan(mc.world, this.area());
   }

   public static AreaDig get() {
      return instance;
   }

   public AreaPreview preview() {
      return this.preview;
   }

   public int[] areaSize() {
      AreaDig.Area a = this.area();
      return a == null ? null : new int[]{a.sizeX(), a.sizeY(), a.sizeZ()};
   }

   public String cornerText(int corner) {
      return describe(this.corner(corner));
   }

   public boolean drillMode() {
      return this.drillMode.getValue();
   }

   public void setDrillMode(boolean on) {
      if (this.drillMode.getValue() != on) {
         this.drillMode.set(on);
      }
   }

   public int drillSlot() {
      return Math.round(this.drillSlot.getValue());
   }

   public void setDrillSlot(int slot) {
      this.drillSlot.set((float)Math.max(0, Math.min(9, slot)));
   }

   public ItemStack hotbarStack(int slot) {
      return mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getStack(slot);
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      long now = System.nanoTime();
      float dt = this.lastFrameNanos == 0L ? 0.016F : Math.min(0.1F, (float)(now - this.lastFrameNanos) / 1.0E9F);
      this.lastFrameNanos = now;
      this.engine.frame(dt);
      if (mc.player != null && this.showArea.getValue()) {
         Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
         Matrix4f mat = event.getMatrixStack().peek().getPositionMatrix();
         Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
         long ms = System.currentTimeMillis();
         float pulse = 0.5F + 0.5F * MathHelper.sin((float)(ms % 1800L) / 1800.0F * (float) (Math.PI * 2));
         int rgb = ColorUtil.getClientColor1(0) & 16777215;
         float r = (rgb >> 16 & 0xFF) / 255.0F;
         float g = (rgb >> 8 & 0xFF) / 255.0F;
         float b = (rgb & 0xFF) / 255.0F;
         AreaDig.Area sel = this.area();
         boolean choosing = this.choosing();
         BlockHitResult hover = choosing ? this.lookedAt() : null;
         if (choosing && this.selectWith.is("Schematic") && this.schematic != null) {
            BlockPos at = this.schematicAnchor != null ? this.schematicAnchor : (hover == null ? null : hover.getBlockPos());
            AreaDig.Area ghost = this.schematicBox(at);
            if (ghost != null) {
               boolean placed = this.schematicAnchor != null;
               drawBox(immediate, mat, cam, ghost, placed ? r : 0.55F, placed ? g : 0.8F, placed ? b : 1.0F, 0.05F + 0.07F * pulse, 0.75F + 0.35F * pulse);
               this.drawScan(immediate, mat, cam, ghost, ms, 0.55F, 0.8F, 1.0F);
            }

            if (sel != null && this.schematicAnchor == null) {
               sel = null;
            }
         }

         if (choosing && !this.selectWith.is("Schematic") && hover != null) {
            BlockPos hp = hover.getBlockPos();
            drawBox(
               immediate,
               mat,
               cam,
               new AreaDig.Area(hp.getX(), hp.getY(), hp.getZ(), hp.getX(), hp.getY(), hp.getZ()),
               1.0F,
               1.0F,
               1.0F,
               0.1F + 0.1F * pulse,
               0.9F
            );
            BlockPos c1 = this.corner(1) != null ? this.corner(1) : this.corner(2);
            BlockPos c2 = this.corner(1) != null ? this.corner(2) : null;
            if (c1 != null && c2 == null) {
               AreaDig.Area live = new AreaDig.Area(
                  Math.min(c1.getX(), hp.getX()),
                  Math.min(c1.getY(), hp.getY()),
                  Math.min(c1.getZ(), hp.getZ()),
                  Math.max(c1.getX(), hp.getX()),
                  Math.max(c1.getY(), hp.getY()),
                  Math.max(c1.getZ(), hp.getZ())
               );
               drawBox(immediate, mat, cam, live, r, g, b, 0.04F + 0.05F * pulse, 0.6F + 0.3F * pulse);
            }
         }

         if (sel == null) {
            BlockPos one = this.corner(1) != null ? this.corner(1) : this.corner(2);
            if (one != null && !this.selectWith.is("Schematic") && !this.selectWith.is("Around me")) {
               drawBox(
                  immediate,
                  mat,
                  cam,
                  new AreaDig.Area(one.getX(), one.getY(), one.getZ(), one.getX(), one.getY(), one.getZ()),
                  r,
                  g,
                  b,
                  0.12F + 0.1F * pulse,
                  1.0F + 0.4F * pulse
               );
            }
         } else {
            boolean finished = this.engine.finishedAt > 0L && ms - this.engine.finishedAt < 2500L && !this.engine.running();
            if (finished) {
               float k = 1.0F - (float)(ms - this.engine.finishedAt) / 2500.0F;
               float var27 = 0.35F;
               float var29 = 1.0F;
               float var30 = 0.5F;
               drawBox(immediate, mat, cam, sel, var27, var29, var30, 0.18F * k, 1.4F * k + 0.2F);
            } else {
               float fillA = this.engine.running() ? 0.035F + 0.03F * pulse : 0.05F + 0.08F * pulse;
               drawBox(immediate, mat, cam, sel, r, g, b, fillA, 0.75F + 0.4F * pulse);
               this.drawScan(immediate, mat, cam, sel, ms, r, g, b);
               this.drawCorners(immediate, mat, cam, sel, ms, pulse, r, g, b);
            }
         }
      }
   }

   static void drawOutline(Immediate immediate, Matrix4f mat, Vec3d cam, AreaDig.Area sel, float r, float g, float b) {
      double e = 0.003;
      float x0 = (float)(sel.minX() - e - cam.x);
      float y0 = (float)(sel.minY() - e - cam.y);
      float z0 = (float)(sel.minZ() - e - cam.z);
      float x1 = (float)(sel.maxX() + 1 + e - cam.x);
      float y1 = (float)(sel.maxY() + 1 + e - cam.y);
      float z1 = (float)(sel.maxZ() + 1 + e - cam.z);
      VertexConsumer line = immediate.getBuffer(ClientLayers.GLOW);
      float pixel = EspRenderUtil.pixelSize();
      float[][] c = new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
      int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

      for (int[] edge : edges) {
         glowLine(
            line,
            mat,
            new Vec3d(c[edge[0]][0], c[edge[0]][1], c[edge[0]][2]),
            new Vec3d(c[edge[1]][0], c[edge[1]][1], c[edge[1]][2]),
            1.2F * pixel,
            r,
            g,
            b,
            1.0F
         );
      }

      immediate.draw(ClientLayers.GLOW);
   }

   static void drawBox(Immediate immediate, Matrix4f mat, Vec3d cam, AreaDig.Area sel, float r, float g, float b, float fillA, float strength) {
      double e = 0.003;
      float x0 = (float)(sel.minX() - e - cam.x);
      float y0 = (float)(sel.minY() - e - cam.y);
      float z0 = (float)(sel.minZ() - e - cam.z);
      float x1 = (float)(sel.maxX() + 1 + e - cam.x);
      float y1 = (float)(sel.maxY() + 1 + e - cam.y);
      float z1 = (float)(sel.maxZ() + 1 + e - cam.z);
      VertexConsumer fill = immediate.getBuffer(ClientLayers.FILL);
      face(fill, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, fillA);
      face(fill, mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, fillA);
      face(fill, mat, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, fillA);
      face(fill, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, fillA);
      face(fill, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, fillA);
      face(fill, mat, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, fillA);
      immediate.draw(ClientLayers.FILL);
      VertexConsumer glow = immediate.getBuffer(ClientLayers.GLOW);
      float pixel = EspRenderUtil.pixelSize();
      float[][] c = new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
      int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
      float[][] shells = new float[][]{{7.0F, 0.08F}, {3.2F, 0.22F}, {1.2F, 0.9F}};

      for (int[] edge : edges) {
         Vec3d a = new Vec3d(c[edge[0]][0], c[edge[0]][1], c[edge[0]][2]);
         Vec3d bb = new Vec3d(c[edge[1]][0], c[edge[1]][1], c[edge[1]][2]);

         for (float[] shell : shells) {
            boolean core = shell == shells[2];
            glowLine(
               glow,
               mat,
               a,
               bb,
               shell[0] * pixel * (core ? 1.0F : strength),
               core ? Math.min(1.0F, r * 0.6F + 0.4F) : r,
               core ? Math.min(1.0F, g * 0.6F + 0.4F) : g,
               core ? Math.min(1.0F, b * 0.6F + 0.4F) : b,
               Math.min(1.0F, shell[1] * strength)
            );
         }
      }

      immediate.draw(ClientLayers.GLOW);
   }

   private void drawScan(Immediate immediate, Matrix4f mat, Vec3d cam, AreaDig.Area sel, long ms, float r, float g, float b) {
      float t = (float)(ms % 3000L) / 3000.0F;
      float k = t < 0.5F ? t * 2.0F : 2.0F - t * 2.0F;
      k = k * k * (3.0F - 2.0F * k);
      double y = sel.maxY() + 1 - (sel.maxY() + 1 - sel.minY()) * k;
      float x0 = (float)(sel.minX() - cam.x);
      float x1 = (float)(sel.maxX() + 1 - cam.x);
      float z0 = (float)(sel.minZ() - cam.z);
      float z1 = (float)(sel.maxZ() + 1 - cam.z);
      float yy = (float)(y - cam.y);
      VertexConsumer fill = immediate.getBuffer(ClientLayers.FILL);
      face(fill, mat, x0, yy, z0, x1, yy, z0, x1, yy, z1, x0, yy, z1, r, g, b, 0.07F);
      immediate.draw(ClientLayers.FILL);
      VertexConsumer glow = immediate.getBuffer(ClientLayers.GLOW);
      float pixel = EspRenderUtil.pixelSize();
      Vec3d[] ring = new Vec3d[]{new Vec3d(x0, yy, z0), new Vec3d(x1, yy, z0), new Vec3d(x1, yy, z1), new Vec3d(x0, yy, z1)};

      for (int i = 0; i < 4; i++) {
         glowLine(glow, mat, ring[i], ring[(i + 1) % 4], 5.0F * pixel, r, g, b, 0.12F);
         glowLine(glow, mat, ring[i], ring[(i + 1) % 4], 1.4F * pixel, Math.min(1.0F, r + 0.3F), Math.min(1.0F, g + 0.3F), Math.min(1.0F, b + 0.3F), 0.85F);
      }

      immediate.draw(ClientLayers.GLOW);
   }

   private void drawCorners(Immediate immediate, Matrix4f mat, Vec3d cam, AreaDig.Area sel, long ms, float pulse, float r, float g, float b) {
      BlockPos c1 = this.corner(1);
      BlockPos c2 = this.corner(2);
      int[][] pts = new int[][]{
         {sel.minX(), sel.minY(), sel.minZ()},
         {sel.maxX() + 1, sel.minY(), sel.minZ()},
         {sel.minX(), sel.minY(), sel.maxZ() + 1},
         {sel.maxX() + 1, sel.minY(), sel.maxZ() + 1},
         {sel.minX(), sel.maxY() + 1, sel.minZ()},
         {sel.maxX() + 1, sel.maxY() + 1, sel.minZ()},
         {sel.minX(), sel.maxY() + 1, sel.maxZ() + 1},
         {sel.maxX() + 1, sel.maxY() + 1, sel.maxZ() + 1}
      };
      float flash = 0.0F;

      for (long f : this.cornerFlash) {
         if (f > 0L && ms - f < 900L) {
            flash = Math.max(flash, 1.0F - (float)(ms - f) / 900.0F);
         }
      }

      float s = 0.12F + 0.06F * pulse + 0.25F * flash;
      VertexConsumer fill = immediate.getBuffer(ClientLayers.FILL);

      for (int[] p : pts) {
         float x = (float)(p[0] - cam.x);
         float y = (float)(p[1] - cam.y);
         float z = (float)(p[2] - cam.z);
         float a = 0.55F + 0.35F * flash;
         face(fill, mat, x - s, y - s, z - s, x + s, y - s, z - s, x + s, y - s, z + s, x - s, y - s, z + s, r, g, b, a);
         face(fill, mat, x - s, y + s, z - s, x - s, y + s, z + s, x + s, y + s, z + s, x + s, y + s, z - s, r, g, b, a);
         face(fill, mat, x - s, y - s, z - s, x - s, y + s, z - s, x + s, y + s, z - s, x + s, y - s, z - s, r, g, b, a);
         face(fill, mat, x - s, y - s, z + s, x + s, y - s, z + s, x + s, y + s, z + s, x - s, y + s, z + s, r, g, b, a);
         face(fill, mat, x - s, y - s, z - s, x - s, y - s, z + s, x - s, y + s, z + s, x - s, y + s, z - s, r, g, b, a);
         face(fill, mat, x + s, y - s, z - s, x + s, y + s, z - s, x + s, y + s, z + s, x + s, y - s, z + s, r, g, b, a);
      }

      immediate.draw(ClientLayers.FILL);
   }

   private static void face(
      VertexConsumer vc,
      Matrix4f m,
      float ax,
      float ay,
      float az,
      float bx,
      float by,
      float bz,
      float cx,
      float cy,
      float cz,
      float dx,
      float dy,
      float dz,
      float r,
      float g,
      float b,
      float a
   ) {
      vc.vertex(m, ax, ay, az).color(r, g, b, a);
      vc.vertex(m, bx, by, bz).color(r, g, b, a);
      vc.vertex(m, cx, cy, cz).color(r, g, b, a);
      vc.vertex(m, dx, dy, dz).color(r, g, b, a);
   }

   private static void glowLine(VertexConsumer vc, Matrix4f m, Vec3d a, Vec3d b, float widthPerDist, float r, float g, float bl, float alpha) {
      Vec3d dir = b.subtract(a);
      Vec3d sa = side(dir, a).multiply(widthPerDist * Math.max(a.length(), 0.3));
      Vec3d sb = side(dir, b).multiply(widthPerDist * Math.max(b.length(), 0.3));
      vc.vertex(m, (float)(a.x + sa.x), (float)(a.y + sa.y), (float)(a.z + sa.z))
         .color(r, g, bl, alpha);
      vc.vertex(m, (float)(b.x + sb.x), (float)(b.y + sb.y), (float)(b.z + sb.z))
         .color(r, g, bl, alpha);
      vc.vertex(m, (float)(b.x - sb.x), (float)(b.y - sb.y), (float)(b.z - sb.z))
         .color(r, g, bl, alpha);
      vc.vertex(m, (float)(a.x - sa.x), (float)(a.y - sa.y), (float)(a.z - sa.z))
         .color(r, g, bl, alpha);
   }

   private static Vec3d side(Vec3d dir, Vec3d at) {
      Vec3d s = dir.crossProduct(at);
      double len = s.length();
      return len < 1.0E-9 ? new Vec3d(0.0, 1.0, 0.0) : s.multiply(1.0 / len);
   }

   public record Area(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
      public int sizeX() {
         return this.maxX - this.minX + 1;
      }

      public int sizeY() {
         return this.maxY - this.minY + 1;
      }

      public int sizeZ() {
         return this.maxZ - this.minZ + 1;
      }
   }
}
