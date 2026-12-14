package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.PlayerListEntry;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.DragComponent;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.hud.HudElements;
import ru.avdeeeeeva.module.impl.display.hud.WatermarkHud;
import ru.avdeeeeeva.screen.XmasTheme;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ServerUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class WaterMark implements element {
   private static final String ICON_LOGO = "\ue000";
   private static final String ICON_PLAYER = "\uea0a";
   private static final String ICON_FPS = "\uea05";
   private static final String ICON_PING = "\uea09";
   private static final String ICON_BPS = "\uea02";
   private static final String ICON_TPS = "\uea0f";
   private static final String ICON_TIME = "\uea0e";
   private static final String ICON_COORDINATES = "\uea04";
   private static final String LOGO_TEXT = "Goobaa";
   private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
   static final float PILL_HEIGHT = 37.0F;
   static final float PILL_RADIUS = 12.0F;
   private static final float PILL_SHADOW = 10.0F;
   static final float ICON_SIZE = 16.0F;
   static final float ROW_PAD = 10.0F;
   static final float ROW_GAP = 4.0F;
   static final float TEXT_SIZE = 14.0F;
   static final float STACK_GAP = 8.0F;
   static final float SMOOTH_SPEED = 5.5F;
   private static final float JOIN_DISTANCE = 7.0F;
   private static final int BACKGROUND = -16119286;
   private static final int SHADOW = 637534208;
   static final int VALUE_COLOR = -169088011;
   static final int LABEL_COLOR = -1191182337;
   public static final String[] KEYS = new String[]{"logo", "player", "fps", "ping", "bps", "tps", "time", "coords"};
   private static final String[] LABELS = new String[]{"Logo", "Username", "FPS", "Ping", "BPS", "TPS", "Time", "Coordinates"};
   private final Map<String, Animation> widths = new HashMap<>();
   private final Map<String, WaterMark.Part> parts = new LinkedHashMap<>();
   private final Map<String, String> joins = new LinkedHashMap<>();
   private String joinsRaw;
   private WaterMark.Part held;
   private float heldX;
   private float heldY;
   private boolean heldMoved;
   public static boolean guiPass;
   private static double gradientAngle;
   private static long gradientLastNanos;

   public WaterMark() {
      for (int index = 0; index < KEYS.length; index++) {
         this.parts.put(KEYS[index], new WaterMark.Part(KEYS[index], LABELS[index]));
      }
   }

   @Override
   public void onRender(DragSetting dragSetting, InterFace interFace) {
      this.render(interFace);
   }

   public void render(InterFace interFace) {
      WatermarkHud module = HudElements.get(WatermarkHud.class);
      if (mc.player != null && module != null) {
         boolean on = module.isEnabled();
         boolean split = module.split.getValue();
         float scale = 0.5F * interFace.sizeHud.getValue();
         float height = 37.0F * scale;
         float gap = 8.0F * scale;
         int accent = interFace.getClientColor(1.0F);
         this.readJoins(module);

         for (WaterMark.Part part : this.parts.values()) {
            part.drag = part.key.equals("coords") ? interFace.coordinatesDrag : interFace.watermarkPart(part.key);
            part.enabled = on && module.parts.getValue(part.label);
            this.updateContent(part);
            float natural = this.smooth("part_" + part.key, part.naturalWidth()) * scale;
            part.visibility = part.visAnim.smooth(part.enabled ? 1.0F : 0.0F, 6.0F);
            part.width = natural * ease(part.visibility);
            part.left = null;
            part.right = null;
         }

         DragSetting anchor = interFace.waterMark;
         float cursor = anchor.position.x;
         float rowRight = cursor;
         WaterMark.Part previous = null;

         for (WaterMark.Part part : this.parts.values()) {
            if (part.key.equals("coords")) {
               part.mergedX = interFace.coordinatesDrag.position.x;
               part.mergedY = interFace.coordinatesDrag.position.y;
            } else {
               part.mergedX = cursor;
               part.mergedY = anchor.position.y;
               cursor += part.width;
               if (part.width > 0.01F) {
                  rowRight = cursor;
               }

               if (part.key.equals("logo")) {
                  cursor += gap * ease(part.visibility);
               } else if (!split) {
                  if (previous != null) {
                     part.left = previous;
                     previous.right = part;
                  }

                  previous = part;
               }
            }
         }

         anchor.active = on && !split;
         anchor.size.set(Math.max(0.0F, rowRight - anchor.position.x), height);
         if (split && !unplaced(anchor)) {
            this.placeSplit(gap);
         }

         DragSetting selected = selectedDrag();
         if (split) {
            this.trackHeld(module, selected);
            this.linkJoins();
            this.normalizeJoins(selected);
         }

         for (WaterMark.Part partx : this.parts.values()) {
            boolean own = split || partx.key.equals("coords");
            partx.drag.active = partx.enabled && own && !unplaced(partx.drag);
            partx.drag.size.set(Math.max(partx.width, 1.0F), height);
            partx.targetX = own ? partx.drag.position.x : partx.mergedX;
            partx.targetY = own ? partx.drag.position.y : partx.mergedY;
            partx.joinL = partx.joinLAnim.smooth(shownNeighbour(partx, true) != null ? 1.0F : 0.0F, 7.0F);
            partx.joinR = partx.joinRAnim.smooth(shownNeighbour(partx, false) != null ? 1.0F : 0.0F, 7.0F);
            partx.done = false;
         }

         for (int pass = 0; pass < this.parts.size(); pass++) {
            for (WaterMark.Part partx : this.parts.values()) {
               if (!partx.done && (partx.left == null || partx.left.done)) {
                  if (!unplaced(partx.drag) || !split && !partx.key.equals("coords")) {
                     partx.hidden = false;
                     if (!partx.started || selected == partx.drag) {
                        partx.started = true;
                        partx.xAnim.resetSmooth(partx.targetX);
                        partx.yAnim.resetSmooth(partx.targetY);
                     }

                     partx.renderX = partx.xAnim.smooth(partx.targetX, 7.0F);
                     partx.renderY = partx.yAnim.smooth(partx.targetY, 7.0F);
                     if (partx.left != null && !partx.left.hidden) {
                        float lockX = partx.left.renderX + partx.left.width;
                        float lockY = partx.left.renderY;
                        if (Math.abs(partx.renderX - lockX) < 1.25F && Math.abs(partx.renderY - lockY) < 1.25F) {
                           partx.renderX = lockX;
                           partx.renderY = lockY;
                           partx.xAnim.resetSmooth(lockX);
                           partx.yAnim.resetSmooth(lockY);
                        }
                     }

                     partx.done = true;
                  } else {
                     partx.done = true;
                     partx.hidden = true;
                  }
               }
            }
         }

         this.draw(scale, height, accent);
      }
   }

   private static WaterMark.Part shownNeighbour(WaterMark.Part part, boolean left) {
      WaterMark.Part walk = left ? part.left : part.right;
      int steps = 0;

      while (walk != null && !walk.enabled && steps++ < KEYS.length) {
         walk = left ? walk.left : walk.right;
      }

      return walk != null && walk.enabled ? walk : null;
   }

   private void placeSplit(float gap) {
      int index = 0;

      for (WaterMark.Part part : this.parts.values()) {
         if (!part.key.equals("coords")) {
            if (unplaced(part.drag)) {
               put(part.drag, part.mergedX + (part.key.equals("logo") ? 0.0F : index * gap), part.mergedY);
            }

            if (!part.key.equals("logo")) {
               index++;
            }
         }
      }
   }

   private void trackHeld(WatermarkHud module, DragSetting selected) {
      WaterMark.Part now = null;

      for (WaterMark.Part part : this.parts.values()) {
         if (part.drag == selected) {
            now = part;
         }
      }

      if (now != this.held) {
         if (this.held != null && this.heldMoved) {
            this.join(this.held);
            this.writeJoins(module);
         }

         this.held = now;
         this.heldMoved = false;
         if (now != null) {
            this.heldX = now.drag.position.x;
            this.heldY = now.drag.position.y;
         }
      }

      if (this.held != null
         && !this.heldMoved
         && (Math.abs(this.held.drag.position.x - this.heldX) > 2.0F || Math.abs(this.held.drag.position.y - this.heldY) > 2.0F)) {
         this.heldMoved = true;
         this.detach(this.held.key);
         this.writeJoins(module);
      }
   }

   private void detach(String key) {
      String leftKey = null;

      for (Map.Entry<String, String> entry : this.joins.entrySet()) {
         if (entry.getValue().equals(key)) {
            leftKey = entry.getKey();
         }
      }

      String rightKey = this.joins.remove(key);
      if (leftKey != null) {
         this.joins.remove(leftKey);
         if (rightKey != null) {
            this.joins.put(leftKey, rightKey);
         }
      }
   }

   private void join(WaterMark.Part dropped) {
      float height = dropped.drag.size.y;
      float dx = dropped.drag.position.x;
      float dy = dropped.drag.position.y;
      WaterMark.Part bestLeft = null;
      float bestLeftDistance = 7.0F;
      WaterMark.Part bestRight = null;
      float bestRightDistance = 7.0F;

      for (WaterMark.Part other : this.parts.values()) {
         if (other != dropped && other.enabled && !unplaced(other.drag) && !(Math.abs(other.drag.position.y - dy) > height * 0.6F)) {
            float leftDistance = Math.abs(dx - (other.drag.position.x + other.width));
            if (leftDistance <= bestLeftDistance) {
               bestLeftDistance = leftDistance;
               bestLeft = other;
            }

            float rightDistance = Math.abs(dx + dropped.width - other.drag.position.x);
            if (rightDistance <= bestRightDistance && !this.joins.containsValue(other.key)) {
               bestRightDistance = rightDistance;
               bestRight = other;
            }
         }
      }

      if (bestLeft != null) {
         String after = this.joins.put(bestLeft.key, dropped.key);
         if (after != null && !after.equals(dropped.key)) {
            this.joins.put(dropped.key, after);
            return;
         }
      }

      if (bestRight != null && bestRight != bestLeft && !this.joins.containsKey(dropped.key)) {
         if (bestLeft == null) {
            put(dropped.drag, bestRight.drag.position.x - dropped.width, bestRight.drag.position.y);
         }

         this.joins.put(dropped.key, bestRight.key);
      }
   }

   private void linkJoins() {
      for (Map.Entry<String, String> entry : this.joins.entrySet()) {
         WaterMark.Part left = this.parts.get(entry.getKey());
         WaterMark.Part right = this.parts.get(entry.getValue());
         if (left != null && right != null && left != right && left.right == null && right.left == null && !unplaced(left.drag)) {
            left.right = right;
            right.left = left;
         }
      }

      for (WaterMark.Part part : this.parts.values()) {
         WaterMark.Part walk = part.left;

         for (int steps = 0; walk != null && steps++ < this.parts.size(); walk = walk.left) {
            if (walk == part) {
               part.left.right = null;
               part.left = null;
               break;
            }
         }
      }
   }

   private void normalizeJoins(DragSetting selected) {
      for (WaterMark.Part part : this.parts.values()) {
         if (part.left == null) {
            WaterMark.Part walk = part;
            int steps = 0;

            while (walk.right != null && steps++ < this.parts.size()) {
               WaterMark.Part next = walk.right;
               if (next.drag != selected) {
                  put(next.drag, walk.drag.position.x + walk.width, walk.drag.position.y);
               }

               walk = next;
            }
         }
      }
   }

   private void readJoins(WatermarkHud module) {
      String raw = module.joins.getValue();
      if (raw == null) {
         raw = "";
      }

      if (!raw.equals(this.joinsRaw)) {
         this.joinsRaw = raw;
         this.joins.clear();

         for (String pair : raw.split(";")) {
            String[] keys = pair.split(">");
            if (keys.length == 2 && this.parts.containsKey(keys[0]) && this.parts.containsKey(keys[1]) && !keys[0].equals(keys[1])) {
               this.joins.put(keys[0], keys[1]);
            }
         }
      }
   }

   private void writeJoins(WatermarkHud module) {
      StringBuilder raw = new StringBuilder();

      for (Map.Entry<String, String> entry : this.joins.entrySet()) {
         if (raw.length() > 0) {
            raw.append(';');
         }

         raw.append(entry.getKey()).append('>').append(entry.getValue());
      }

      this.joinsRaw = raw.toString();
      module.joins.set(this.joinsRaw);
      Client.get().configManager().autoSave();
   }

   private void draw(float scale, float height, int accent) {
      List<WaterMark.Part> visible = new ArrayList<>();

      for (WaterMark.Part part : this.parts.values()) {
         if (!part.hidden && part.width > 0.05F && part.visibility > 0.01F) {
            visible.add(part);
         }
      }

      visible.sort((a, b) -> Float.compare(a.renderX, b.renderX));
      float radius = Math.min(12.0F * scale, height * 0.5F);
      List<WaterMark.Part> run = new ArrayList<>();

      for (int index = 0; index <= visible.size(); index++) {
         WaterMark.Part partx = index < visible.size() ? visible.get(index) : null;
         if (!run.isEmpty()) {
            WaterMark.Part last = run.get(run.size() - 1);
            boolean touching = partx != null && Math.abs(partx.renderY - last.renderY) < 0.75F && Math.abs(partx.renderX - (last.renderX + last.width)) < 0.75F;
            if (touching) {
               run.add(partx);
               continue;
            }

            this.drawRun(run, scale, height, radius, accent);
            run.clear();
         }

         if (partx != null) {
            run.add(partx);
         }
      }
   }

   private void drawRun(List<WaterMark.Part> run, float scale, float height, float radius, int accent) {
      WaterMark.Part first = run.get(0);
      WaterMark.Part last = run.get(run.size() - 1);
      float x = first.renderX;
      float y = first.renderY;
      float width = last.renderX + last.width - x;
      float alpha = 0.0F;

      for (WaterMark.Part part : run) {
         alpha = Math.max(alpha, part.visibility);
      }

      float leftRadius = radius * (1.0F - first.joinL);
      float rightRadius = radius * (1.0F - last.joinR);
      drawPill(x, y, width, height, scale, alpha, leftRadius, rightRadius, rightRadius, leftRadius);

      for (int index = 1; index < run.size(); index++) {
         WaterMark.Part part = run.get(index);
         float seam = Math.min(part.joinL, Math.min(part.visibility, run.get(index - 1).visibility));
         if (seam > 0.01F) {
            float lineHeight = height * 0.4F;
            RenderUtil.Render2D.rect(part.renderX - 0.25F, y + (height - lineHeight) * 0.5F, 0.5F, lineHeight, ColorUtil.applyOpacity(486539263, seam), 0.25F);
         }
      }

      for (WaterMark.Part part : run) {
         float content = part.visibility * part.visibility;
         if (content > 0.01F) {
            this.drawContent(part, part.renderX, y, height, scale, accent, content);
         }
      }
   }

   private void drawContent(WaterMark.Part part, float x, float y, float height, float scale, int accent, float alpha) {
      int value = ColorUtil.applyOpacity(-169088011, alpha);
      int label = ColorUtil.applyOpacity(-1191182337, alpha);
      int icon = ColorUtil.applyOpacity(accent, alpha);
      String var11 = part.key;
      switch (var11) {
         case "logo":
            float glyphSize = 26.0F * scale;
            float slot = x + 9.0F * scale;
            float xm = XmasTheme.hudLogoMix();
            if (xm < 0.999F) {
               Fonts.gooba_logo.draw("\ue000", slot, y + (height - glyphSize) * 0.5F, glyphSize, ColorUtil.applyOpacity(icon, 1.0F - xm));
            }

            if (xm > 0.001F) {
               XmasTheme.hudLogo(slot, y + (height - glyphSize) * 0.5F, glyphSize, alpha * xm);
            }

            drawText("Goobaa", slot + 30.0F * scale, y, height, scale, value);
            break;
         case "coords":
            float inner = x + 10.0F * scale;
            drawIconAt("\uea04", inner, y, height, scale, icon);
            inner += 20.0F * scale;
            List<WaterMark.Entry> coords = coordinateParts();

            for (int index = 0; index < coords.size(); index++) {
               WaterMark.Entry entry = coords.get(index);
               float offset = index > 0 ? 4.0F * scale : 0.0F;
               drawText(entry.suffix, inner + offset, y, height, scale, label);
               drawText(entry.value, inner + offset + Fonts.inter_medium.getWidth(entry.suffix, 14.0F) * scale, y, height, scale, value);
               inner += this.smooth("coord_" + entry.key, entry.textWidth() + (index > 0 ? 4.0F : 0.0F)) * scale;
            }
            break;
         default:
            float cursor = x + 10.0F * scale;
            drawIconAt(part.icon, cursor, y, height, scale, icon);
            cursor += 20.0F * scale;
            drawText(part.value, cursor, y, height, scale, value);
            if (part.suffix != null) {
               drawText(part.suffix, cursor + Fonts.inter_medium.getWidth(part.value, 14.0F) * scale, y, height, scale, label);
            }
      }
   }

   private void updateContent(WaterMark.Part part) {
      String var2 = part.key;
      switch (var2) {
         case "player":
            part.set("\uea0a", mc.getSession().getUsername(), null);
            break;
         case "fps":
            part.set("\uea05", String.valueOf(mc.getCurrentFps()), "FPS");
            break;
         case "ping":
            part.set("\uea09", String.valueOf(ping()), "ms");
            break;
         case "bps":
            part.set("\uea02", String.format(Locale.ROOT, "%.1f", bps()), "b/s");
            break;
         case "tps":
            part.set("\uea0f", String.format(Locale.ROOT, "%.1f", ServerUtil.TPS), "tps");
            break;
         case "time":
            part.set("\uea0e", LocalTime.now().format(TIME_FORMAT), null);
      }
   }

   private static DragSetting selectedDrag() {
      try {
         DragComponent drags = Client.get().componentManager().get(DragComponent.class);
         return drags == null ? null : drags.getSelected();
      } catch (RuntimeException var1) {
         return null;
      }
   }

   private static float ease(float value) {
      float clamped = Math.max(0.0F, Math.min(1.0F, value));
      return clamped * clamped * (3.0F - 2.0F * clamped);
   }

   private static boolean unplaced(DragSetting setting) {
      return setting == null || setting.position.x < 0.0F || setting.position.y < 0.0F;
   }

   private static void put(DragSetting drag, float x, float y) {
      if (Math.abs(drag.position.x - x) > 0.001F || Math.abs(drag.position.y - y) > 0.001F) {
         drag.position.set(x, y);
         drag.targetPosition.set(x, y);
         drag.animationX.set(x);
         drag.animationY.set(y);
      }
   }

   private float smooth(String key, float target) {
      return this.widths.computeIfAbsent(key, name -> new Animation().resetSmooth(target)).smooth(target, 5.5F);
   }

   static void drawPill(float x, float y, float width, float height, float scale) {
      drawPill(x, y, width, height, scale, 1.0F);
   }

   public static void shadow(float x, float y, float width, float height, float scale, float alpha, float tl, float tr, float br, float bl) {
      if (!(alpha <= 0.01F)) {
         float xm;
         try {
            xm = guiPass ? XmasTheme.menuMix() : XmasTheme.hudMix();
         } catch (Throwable var15) {
            xm = 0.0F;
         }

         InterFace hud = InterFace.getInstance();
         float k = hud != null ? hud.shadow.getValue() / 100.0F : 0.25F;
         float usual = 0.14901961F;
         float a = (usual + (0.24F * k - usual) * xm) * alpha;
         if (!(a <= 0.002F)) {
            RenderUtil.Render2D.glow(x, y, width, height, ColorUtil.applyOpacity(-16777216, a), tl, tr, br, bl, 10.0F * scale, 1.0F, 1.0F);
         }
      }
   }

   public static int gradientAt(float u, float v, float alpha) {
      InterFace hud = InterFace.getInstance();
      if (hud != null && hud.gradient.getValue()) {
         float strength = hud.gradientStrength.getValue() / 100.0F;
         if (strength <= 0.0F) {
            return 0;
         } else {
            int second = hud.gradientColor.getValue();
            double angle = gradientPhase(hud.gradientSpeed.getValue());
            double dx = u * 2.0 - 1.0;
            double dy = v * 2.0 - 1.0;
            float weight = (float)Math.max(0.0, Math.min(1.0, 0.5 + 0.5 * (dx * Math.cos(angle) + dy * Math.sin(angle)) / Math.sqrt(2.0)));
            return ColorUtil.replAlpha(second, ColorUtil.alpha(second) / 255.0F * strength * alpha * weight);
         }
      } else {
         return 0;
      }
   }

   public static int backgroundColor() {
      return background();
   }

   private static int background() {
      InterFace hud = InterFace.getInstance();
      return hud != null ? hud.backgroundColor.getValue() : -16119286;
   }

   public static void drawPill(float x, float y, float width, float height, float scale, float alpha) {
      float radius = Math.min(12.0F * scale, height * 0.5F);
      drawPill(x, y, width, height, scale, alpha, radius, radius, radius, radius);
   }

   public static void drawPill(
      float x, float y, float width, float height, float scale, float alpha, float topLeft, float topRight, float bottomRight, float bottomLeft
   ) {
      if (!(width <= 0.0F) && !(height <= 0.0F) && !(alpha <= 0.01F)) {
         int background = background();
         shadow(x, y, width, height, scale, alpha, topLeft, topRight, bottomRight, bottomLeft);
         if (InterFace.isBlurEnabled()) {
            RenderUtil.Blur.blur(x, y, width, height, alpha, topLeft, topRight, bottomRight, bottomLeft, background);
         } else {
            RenderUtil.Render2D.rect(x, y, width, height, ColorUtil.applyOpacity(background, alpha), topLeft, topRight, bottomRight, bottomLeft);
         }

         drawGradient(x, y, width, height, topLeft, topRight, bottomRight, bottomLeft, alpha);
         XmasTheme.hudSnow(x, y, width, height, scale, alpha);
      }
   }

   public static void drawPillTinted(float x, float y, float width, float height, float scale, float alpha, int tint, float radius, boolean glow) {
      if (!(width <= 0.0F) && !(height <= 0.0F) && !(alpha <= 0.01F)) {
         if (glow) {
            shadow(x, y, width, height, scale, alpha, radius, radius, radius, radius);
         }

         if (InterFace.isBlurEnabled()) {
            RenderUtil.Blur.blur(x, y, width, height, alpha, radius, radius, radius, radius, tint);
         } else {
            RenderUtil.Render2D.rect(x, y, width, height, ColorUtil.applyOpacity(tint, alpha), radius, radius, radius, radius);
         }

         drawGradient(x, y, width, height, radius, radius, radius, radius, alpha);
      }
   }

   private static double gradientPhase(float speed) {
      long now = System.nanoTime();
      if (gradientLastNanos != 0L && now != gradientLastNanos) {
         double dt = Math.min(0.25, (now - gradientLastNanos) / 1.0E9);
         gradientAngle = (gradientAngle + dt * speed * Math.PI * 2.0 / 8.0) % (Math.PI * 2);
      }

      gradientLastNanos = now;
      return gradientAngle;
   }

   private static void drawGradient(
      float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, float alpha
   ) {
      InterFace hud = InterFace.getInstance();
      if (hud != null && hud.gradient.getValue()) {
         float strength = hud.gradientStrength.getValue() / 100.0F;
         if (!(strength <= 0.0F)) {
            int second = hud.gradientColor.getValue();
            float max = ColorUtil.alpha(second) / 255.0F * strength * alpha;
            double angle = gradientPhase(hud.gradientSpeed.getValue());
            double[] cornerAngles = new double[]{Math.PI * 5.0 / 4.0, Math.PI * 7.0 / 4.0, Math.PI / 4, Math.PI * 3.0 / 4.0};
            int[] colors = new int[4];

            for (int i = 0; i < 4; i++) {
               float weight = (float)(0.5 + 0.5 * Math.cos(angle - cornerAngles[i]));
               colors[i] = ColorUtil.replAlpha(second, max * weight);
            }

            RenderUtil.Render2D.gradientRect(x, y, width, height, colors, topLeft, topRight, bottomRight, bottomLeft);
         }
      }
   }

   static void drawIconAt(String glyph, float x, float y, float height, float scale, int color) {
      float size = 16.0F * scale;
      Fonts.hud_icons.draw(glyph, x, y + (height - size) * 0.5F, size, color);
   }

   static void drawText(String text, float x, float y, float height, float scale, int color) {
      Font font = Fonts.inter_medium;
      float size = 14.0F * scale;
      font.draw(text, x, y + (height - font.getHeight(size)) * 0.5F, size, color);
   }

   private static List<WaterMark.Entry> coordinateParts() {
      List<WaterMark.Entry> parts = new ArrayList<>();
      if (mc.player == null) {
         return parts;
      } else {
         parts.add(new WaterMark.Entry("x", null, String.valueOf((int)Math.floor(mc.player.getX())), "x"));
         parts.add(new WaterMark.Entry("y", null, String.valueOf((int)Math.floor(mc.player.getY())), "y"));
         parts.add(new WaterMark.Entry("z", null, String.valueOf((int)Math.floor(mc.player.getZ())), "z"));
         return parts;
      }
   }

   private static int ping() {
      if (mc.player != null && mc.getNetworkHandler() != null) {
         PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
         return entry == null ? 0 : entry.getLatency();
      } else {
         return 0;
      }
   }

   private static double bps() {
      if (mc.player == null) {
         return 0.0;
      } else {
         double deltaX = mc.player.getX() - mc.player.lastRenderX;
         double deltaZ = mc.player.getZ() - mc.player.lastRenderZ;
         return Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) * 20.0;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Entry {
      private final String key;
      private final String icon;
      private final String value;
      private final String suffix;

      private Entry(String key, String icon, String value, String suffix) {
         this.key = key;
         this.icon = icon;
         this.value = value;
         this.suffix = suffix;
      }

      private float textWidth() {
         float width = Fonts.inter_medium.getWidth(this.value, 14.0F);
         if (this.suffix != null) {
            width += Fonts.inter_medium.getWidth(this.suffix, 14.0F);
         }

         return width;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Part {
      final String key;
      final String label;
      String icon;
      String value = "";
      String suffix;
      DragSetting drag;
      boolean enabled;
      boolean started;
      boolean hidden;
      boolean done;
      float visibility;
      float width;
      float mergedX;
      float mergedY;
      float targetX;
      float targetY;
      float renderX;
      float renderY;
      float joinL;
      float joinR;
      WaterMark.Part left;
      WaterMark.Part right;
      final Animation visAnim = new Animation().resetSmooth(0.0F);
      final Animation xAnim = new Animation().resetSmooth(0.0F);
      final Animation yAnim = new Animation().resetSmooth(0.0F);
      final Animation joinLAnim = new Animation().resetSmooth(0.0F);
      final Animation joinRAnim = new Animation().resetSmooth(0.0F);

      Part(String key, String label) {
         this.key = key;
         this.label = label;
      }

      void set(String icon, String value, String suffix) {
         this.icon = icon;
         this.value = value == null ? "" : value;
         this.suffix = suffix;
      }

      float naturalWidth() {
         Font font = Fonts.inter_medium;
         String var2 = this.key;

         return switch (var2) {
            case "logo" -> 52.0F + font.getWidth("Goobaa", 14.0F);
            case "coords" -> {
               float width = 40.0F;
               List<WaterMark.Entry> coords = WaterMark.coordinateParts();

               for (int index = 0; index < coords.size(); index++) {
                  width += coords.get(index).textWidth() + (index > 0 ? 4.0F : 0.0F);
               }

               yield width;
            }
            default -> 40.0F + font.getWidth(this.value, 14.0F) + (this.suffix == null ? 0.0F : font.getWidth(this.suffix, 14.0F));
         };
      }
   }
}
