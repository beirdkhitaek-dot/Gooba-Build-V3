package ru.avdeeeeeva.manager;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.event_impl.MouseReleaseEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.manager.rotation.Component;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.Potions;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;
import ru.avdeeeeeva.utils.taskript.Script;

@Environment(EnvType.CLIENT)
public class DragComponent extends Component implements IMinecraft {
   private DragSetting selected;
   private final Vector2f offset = new Vector2f();
   private final List<Module> modules = new CopyOnWriteArrayList<>();
   public static List<DragComponent.Line> lines = new CopyOnWriteArrayList<>();
   private final Script script = new Script();
   private static final float GRID = 8.0F;
   private static final float SNAP = 5.0F;
   private static final float MENU_WIDTH = 92.0F;
   private static final float MENU_PADDING = 4.0F;
   private static final float MENU_ROW = 14.0F;
   private static final float MENU_RADIUS = 5.0F;
   private static final float MENU_TEXT = 7.2F;
   private static final float BOX_SIZE = 10.0F;
   private static final float MENU_SLIDE = 6.0F;
   private static final int MENU_TEXT_COLOR = -657931;
   private static final int CHECK_COLOR = -8201066;
   private static final int CROSS_COLOR = -3663591;
   private MultiBooleanSetting menuParts;
   private boolean menuOpen;
   private float menuX;
   private float menuY;
   private final Animation menuAnimation = new Animation();
   private final IdentityHashMap<BooleanSetting, Animation> switchAnimations = new IdentityHashMap<>();
   private final List<Float> guidesV = new CopyOnWriteArrayList<>();
   private final List<Float> guidesH = new CopyOnWriteArrayList<>();
   private final Animation gridAnim = new Animation();
   private final Animation guideVAlpha = new Animation();
   private final Animation guideHAlpha = new Animation();
   private final Animation guideVPos = new Animation();
   private final Animation guideHPos = new Animation();

   public void post(Matrix3x2f matrices) {
      this.script.update();
      Window window = mc.getWindow();
      float targetScale = 2.0F;
      float currentScale = mc.getWindow().getScaleFactor();
      float scaleFix = targetScale / currentScale;
      int screenWidth = (int)(mc.getWindow().getScaledWidth() / scaleFix);
      int screenHeight = (int)(mc.getWindow().getScaledHeight() / scaleFix);
      boolean shouldRender = mc.currentScreen instanceof ChatScreen;
      if (!shouldRender) {
         this.selected = null;
      }

      this.initModules();
      this.handleAnimation();
      boolean dragging = shouldRender && this.selected != null && this.selected.active;
      this.gridAnim.update();
      this.gridAnim.run(dragging ? 1.0 : 0.0, 0.25, Easings.SINE_OUT, true);
      if (this.gridAnim.get() > 0.01F) {
         this.drawGrid(screenWidth, screenHeight, this.gridAnim.get());
      }

      this.guidesV.clear();
      this.guidesH.clear();
      boolean freeMove = InputUtil.isKeyPressed(mc.getWindow(), 342) || InputUtil.isKeyPressed(mc.getWindow(), 346);
      if (this.selected != null && this.selected.active) {
         float mouseX = (float)(mc.mouse.getX() / 2.0);
         float mouseY = (float)(mc.mouse.getY() / 2.0);
         float posX = mouseX + this.offset.x;
         float posY = mouseY + this.offset.y;
         if (!this.selected.lockX) {
            this.selected.targetPosition.x = posX;
         }

         this.selected.targetPosition.y = posY;
         lines.clear();
         if (!freeMove) {
            this.applySnapping();
         }

         this.handleDrags(screenWidth, screenHeight);
      }

      this.updateGuideAnimations();
      this.drawGuides(screenWidth, screenHeight, this.gridAnim.get());
   }

   private void updateGuideAnimations() {
      boolean hasV = !this.guidesV.isEmpty();
      boolean hasH = !this.guidesH.isEmpty();
      this.guideVAlpha.update();
      this.guideHAlpha.update();
      this.guideVPos.update();
      this.guideHPos.update();
      if (hasV) {
         float target = this.guidesV.get(0);
         if (this.guideVAlpha.get() <= 0.01F) {
            this.guideVPos.set(target);
         } else {
            this.guideVPos.run(target, 0.15, Easings.BACK_OUT, true);
         }
      }

      if (hasH) {
         float target = this.guidesH.get(0);
         if (this.guideHAlpha.get() <= 0.01F) {
            this.guideHPos.set(target);
         } else {
            this.guideHPos.run(target, 0.15, Easings.BACK_OUT, true);
         }
      }

      this.guideVAlpha.run(hasV ? 1.0 : 0.0, 0.2, Easings.SINE_OUT, true);
      this.guideHAlpha.run(hasH ? 1.0 : 0.0, 0.2, Easings.SINE_OUT, true);
   }

   private void drawGrid(int width, int height, float alpha) {
      int color = ColorUtil.getColor(255, 255, 255, (int)(16.0F * alpha));
      int colorMajor = ColorUtil.getColor(255, 255, 255, (int)(34.0F * alpha));
      int i = 0;

      for (float x = 0.0F; x <= width; i++) {
         RenderUtil.Render2D.rect(x, 0.0F, 0.5F, height, i % 5 == 0 ? colorMajor : color);
         x += 8.0F;
      }

      i = 0;

      for (float y = 0.0F; y <= height; i++) {
         RenderUtil.Render2D.rect(0.0F, y, width, 0.5F, i % 5 == 0 ? colorMajor : color);
         y += 8.0F;
      }

      int center = ColorUtil.getColor(255, 120, 170, (int)(70.0F * alpha));
      RenderUtil.Render2D.rect(width / 2.0F, 0.0F, 0.6F, height, center);
      RenderUtil.Render2D.rect(0.0F, height / 2.0F, width, 0.6F, center);
   }

   private void drawGuides(int width, int height, float alpha) {
      if (!(alpha <= 0.01F)) {
         float aV = this.guideVAlpha.get() * alpha;
         float aH = this.guideHAlpha.get() * alpha;
         if (aV > 0.01F) {
            int color = ColorUtil.getColor(255, 120, 200, (int)(200.0F * aV));
            RenderUtil.Render2D.rect(this.guideVPos.get() - 0.3F, 0.0F, 0.6F, height, color);
         }

         if (aH > 0.01F) {
            int color = ColorUtil.getColor(255, 120, 200, (int)(200.0F * aH));
            RenderUtil.Render2D.rect(0.0F, this.guideHPos.get() - 0.3F, width, 0.6F, color);
         }
      }
   }

   private void applySnapping() {
      float sx = this.selected.targetPosition.x;
      float sy = this.selected.targetPosition.y;
      float sw = this.selected.size.x;
      float sh = this.selected.size.y;
      float[] sXs = new float[]{sx, sx + sw / 2.0F, sx + sw};
      float[] sYs = new float[]{sy, sy + sh / 2.0F, sy + sh};
      Float bestX = null;
      float bestXDist = 5.0F;
      float guideX = 0.0F;
      Float bestY = null;
      float bestYDist = 5.0F;
      float guideY = 0.0F;

      for (Module module : this.modules) {
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof DragSetting o && o != this.selected && o.active) {
               float[] oXs = new float[]{o.position.x, o.position.x + o.size.x / 2.0F, o.position.x + o.size.x};
               float[] oYs = new float[]{o.position.y, o.position.y + o.size.y / 2.0F, o.position.y + o.size.y};

               for (float oe : oXs) {
                  for (float se : sXs) {
                     float d = Math.abs(se - oe);
                     if (d < bestXDist) {
                        bestXDist = d;
                        bestX = sx + (oe - se);
                        guideX = oe;
                     }
                  }
               }

               for (float oe : oYs) {
                  for (float sex : sYs) {
                     float d = Math.abs(sex - oe);
                     if (d < bestYDist) {
                        bestYDist = d;
                        bestY = sy + (oe - sex);
                        guideY = oe;
                     }
                  }
               }
            }
         }
      }

      if (!this.selected.lockX) {
         if (bestX != null) {
            this.selected.targetPosition.x = bestX;
            this.guidesV.add(guideX);
         } else {
            this.selected.targetPosition.x = Math.round(sx / 8.0F) * 8.0F;
         }
      }

      if (bestY != null) {
         this.selected.targetPosition.y = bestY;
         this.guidesH.add(guideY);
      } else {
         this.selected.targetPosition.y = Math.round(sy / 8.0F) * 8.0F;
      }
   }

   private void handleDrags(int width, int height) {
      for (Module module : this.modules) {
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof DragSetting drag && drag.active) {
               drag.position.x = (float)drag.animationX.getValue();
               drag.position.y = (float)drag.animationY.getValue();
               drag.position.x = Math.max(0.0F, Math.min(width - drag.size.x, drag.position.x));
               drag.position.y = Math.max(0.0F, Math.min(height - drag.size.y, drag.position.y));
               drag.targetPosition.x = Math.max(0.0F, Math.min(width - drag.size.x, drag.targetPosition.x));
               drag.targetPosition.y = Math.max(0.0F, Math.min(height - drag.size.y, drag.targetPosition.y));
            }
         }
      }
   }

   private void handleSnaps(MatrixStack matrices, int color) {
      for (DragComponent.Line snap : lines) {
         switch (snap.direction) {
            case VERTICAL:
               double closest = Double.MAX_VALUE;
               float y = -this.selected.size.y;

               for (; y <= 0.0F; y += this.selected.size.y / 2.0F) {
                  if ((y != -this.selected.size.y / 2.0F || snap.center) && (y != -this.selected.size.y || snap.left) && (y != 0.0F || snap.right)) {
                     double dist = Math.abs(this.selected.targetPosition.y - (snap.position + y));
                     if (dist < snap.distance && dist < closest) {
                        closest = dist;
                        this.selected.targetPosition.y = snap.position + y;
                     }
                  }
               }
               break;
            case HORIZONTAL:
               double closestX = Double.MAX_VALUE;

               for (float x = -this.selected.size.x; x <= 0.0F; x += this.selected.size.x / 2.0F) {
                  if ((x != -this.selected.size.x / 2.0F || snap.center) && (x != -this.selected.size.x || snap.left) && (x != 0.0F || snap.right)) {
                     float dist = Math.abs(this.selected.targetPosition.x - (snap.position + x));
                     if (dist < snap.distance && dist < closestX) {
                        closestX = dist;
                        this.selected.targetPosition.x = snap.position + x;
                     }
                  }
               }
         }
      }
   }

   private void handleAnimation() {
      this.modules.forEach(m -> m.getSettings().forEach(s -> {
         if (s instanceof DragSetting drag) {
            drag.animationX.update();
            drag.animationY.update();
            if (this.script.isFinished()) {
               drag.animationX.run(drag.targetPosition.x, 0.06, true);
               drag.animationY.run(drag.targetPosition.y, 0.06, true);
            }
         }
      }));
   }

   private void initModules() {
      this.modules.clear();
      Client.get()
         .moduleManager()
         .values()
         .stream()
         .filter(m -> m.isEnabled() && m.getSettings().stream().anyMatch(s -> s instanceof DragSetting))
         .forEach(this.modules::add);
   }

   @EventHandler
   public void onEvent(MousePressEvent event) {
      if (event.getScreen() instanceof ChatScreen) {
         Vector2f menuMouse = this.getMouse((float)event.getMouseX(), (float)event.getMouseY());
         if (event.getKey() == 1) {
            DragSetting hovered = this.hoveredDrag(menuMouse.x, menuMouse.y);
            MultiBooleanSetting parts = hovered == null ? null : InterFace.getInstance().partsOf(hovered);
            if (parts != null) {
               this.openMenu(parts, menuMouse.x, menuMouse.y);
            } else {
               this.closeMenu();
            }
         } else if (event.getKey() == 0) {
            if (this.menuParts != null && this.menuOpen) {
               BooleanSetting row = this.menuRowAt(menuMouse.x, menuMouse.y);
               if (row != null) {
                  row.set(!row.getValue());
                  Client.get().configManager().autoSave();
               } else if (!isHover(menuMouse.x, menuMouse.y, this.menuX, this.menuY, 92.0, this.menuHeight())) {
                  this.closeMenu();
               }
            } else if (event.getScreen() instanceof ChatScreen) {
               for (Module module : this.modules) {
                  for (Setting<?> setting : module.getSettings()) {
                     if (setting instanceof DragSetting dragSetting && dragSetting.active) {
                        Vector2f position = dragSetting.position;
                        Vector2f scale = dragSetting.size;
                        Vector2f mouse = this.getMouse((float)event.getMouseX(), (float)event.getMouseY());
                        double mouseX = mouse.x;
                        double mouseY = mouse.y;
                        if (!dragSetting.active) {
                           return;
                        }

                        if (!dragSetting.structure && isHover(mouseX, mouseY, position.x, position.y, scale.x, scale.y)) {
                           this.selected = dragSetting;
                           this.offset.set(position.x - mouseX, position.y - mouseY);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onEvent(MouseReleaseEvent event) {
      if (this.selected != null) {
         this.script.cleanup().addTickStep(0, () -> {
            this.selected.targetPosition.set(this.selected.position);
            Client.get().configManager().autoSave();
            this.selected = null;
         }, () -> this.selected != null && this.selected.animationX.isFinished() && this.selected.animationY.isFinished());
      }
   }

   private DragSetting hoveredDrag(float mouseX, float mouseY) {
      for (Module module : this.modules) {
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof DragSetting drag
               && drag.active
               && !drag.structure
               && isHover(mouseX, mouseY, drag.position.x, drag.position.y, drag.size.x, drag.size.y)) {
               return drag;
            }
         }
      }

      return null;
   }

   private void openMenu(MultiBooleanSetting parts, float mouseX, float mouseY) {
      float targetScale = 2.0F;
      float scaleFix = targetScale / mc.getWindow().getScaleFactor();
      float screenWidth = mc.getWindow().getScaledWidth() / scaleFix;
      float screenHeight = mc.getWindow().getScaledHeight() / scaleFix;
      this.menuParts = parts;
      this.menuOpen = true;
      this.menuX = Math.max(0.0F, Math.min(screenWidth - 92.0F, mouseX));
      this.menuY = Math.max(0.0F, Math.min(screenHeight - this.menuHeight(), mouseY));
   }

   private void closeMenu() {
      this.menuOpen = false;
   }

   private float menuHeight() {
      return this.menuParts == null ? 0.0F : 8.0F + this.menuParts.getValue().size() * 14.0F;
   }

   private BooleanSetting menuRowAt(float mouseX, float mouseY) {
      if (this.menuParts != null && this.menuOpen) {
         int index = 0;

         for (BooleanSetting part : this.menuParts.getValue().values()) {
            float rowY = this.menuY + 4.0F + index * 14.0F;
            if (isHover(mouseX, mouseY, this.menuX, rowY, 92.0, 14.0)) {
               return part;
            }

            index++;
         }

         return null;
      } else {
         return null;
      }
   }

   public void renderMenu() {
      if (!(mc.currentScreen instanceof ChatScreen)) {
         this.closeMenu();
      }

      if (this.menuParts != null) {
         float menuTarget = this.menuOpen ? 1.0F : 0.0F;
         if (this.menuAnimation.getToValue() != menuTarget) {
            this.menuAnimation.run(menuTarget, this.menuOpen ? 0.25 : 0.2F, Easings.EXPO_OUT, false);
         }

         this.menuAnimation.update();
         float progress = Math.max(0.0F, Math.min(1.0F, this.menuAnimation.get()));
         if (progress <= 0.01F) {
            if (!this.menuOpen) {
               this.menuParts = null;
            }
         } else {
            InterFace interFace = InterFace.getInstance();
            Font font = Potions.FONT;
            float height = this.menuHeight();
            float y = this.menuY - (1.0F - progress) * 6.0F;
            interFace.drawHudSurface(this.menuX, y, 92.0F, height, 5.0F, progress);
            int index = 0;

            for (BooleanSetting part : this.menuParts.getValue().values()) {
               float rowY = y + 4.0F + index * 14.0F;
               float textY = font.getCenteredY("Ag09:", rowY, 14.0F, 7.2F) + 0.45F;
               font.draw(part.getName(), this.menuX + 4.0F + 2.0F, textY, 7.2F, ColorUtil.applyOpacity(-657931, progress));
               float state = this.switchAnimations
                  .computeIfAbsent(part, key -> new Animation().resetSmooth(part.getValue() ? 1.0F : 0.0F))
                  .smooth(part.getValue() ? 1.0F : 0.0F, 7.0F);
               float boxX = this.menuX + 92.0F - 4.0F - 2.0F - 10.0F;
               float boxY = rowY + 2.0F;
               RenderUtil.Render2D.rect(boxX, boxY, 10.0F, 10.0F, ColorUtil.getColor(255, 255, 255, Math.round((7.0F + 8.0F * state) * progress)), 3.0F);
               String glyph = part.getValue() ? "m" : "u";
               float glyphSize = part.getValue() ? 9.5F : 6.0F;
               int glyphColor = part.getValue() ? -8201066 : -3663591;
               Fonts.icons
                  .draw(
                     glyph,
                     Fonts.icons.getGlyphCenteredX(glyph, boxX, 10.0F, glyphSize),
                     Fonts.icons.getCenteredY(glyph, boxY, 10.0F, glyphSize),
                     glyphSize,
                     ColorUtil.applyOpacity(glyphColor, progress)
                  );
               index++;
            }
         }
      }
   }

   public static boolean isHover(double mouseX, double mouseY, double x, double y, double width, double height) {
      return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
   }

   public Vector2f getMouse(double mouseX, double mouseY) {
      return new Vector2f((float)(mouseX * mc.getWindow().getScaleFactor() / 2.0), (float)(mouseY * mc.getWindow().getScaleFactor() / 2.0));
   }

   public DragSetting getSelected() {
      return this.selected;
   }

   public Vector2f getOffset() {
      return this.offset;
   }

   public List<Module> getModules() {
      return this.modules;
   }

   public Script getScript() {
      return this.script;
   }

   public MultiBooleanSetting getMenuParts() {
      return this.menuParts;
   }

   public boolean isMenuOpen() {
      return this.menuOpen;
   }

   public float getMenuX() {
      return this.menuX;
   }

   public float getMenuY() {
      return this.menuY;
   }

   public Animation getMenuAnimation() {
      return this.menuAnimation;
   }

   public IdentityHashMap<BooleanSetting, Animation> getSwitchAnimations() {
      return this.switchAnimations;
   }

   public List<Float> getGuidesV() {
      return this.guidesV;
   }

   public List<Float> getGuidesH() {
      return this.guidesH;
   }

   public Animation getGridAnim() {
      return this.gridAnim;
   }

   public Animation getGuideVAlpha() {
      return this.guideVAlpha;
   }

   public Animation getGuideHAlpha() {
      return this.guideHAlpha;
   }

   public Animation getGuideVPos() {
      return this.guideVPos;
   }

   public Animation getGuideHPos() {
      return this.guideHPos;
   }

   @Environment(EnvType.CLIENT)
   public static enum Direction {
      VERTICAL,
      HORIZONTAL;
   }

   @Environment(EnvType.CLIENT)
   public static class Line {
      public float position;
      public float distance;
      public DragComponent.Direction direction;
      public boolean center;
      public boolean right;
      public boolean left;

      public Line(float position, float distance, DragComponent.Direction direction, boolean center, boolean right, boolean left) {
         this.position = position;
         this.distance = distance;
         this.direction = direction;
         this.center = center;
         this.right = right;
         this.left = left;
      }
   }
}
