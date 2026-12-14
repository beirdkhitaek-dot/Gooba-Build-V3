package ru.avdeeeeeva.module.impl.display;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import org.joml.Vector2f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.display.hud.ArmorHudModule;
import ru.avdeeeeeva.module.impl.display.hud.ArrayListElement;
import ru.avdeeeeeva.module.impl.display.hud.CooldownsHud;
import ru.avdeeeeeva.module.impl.display.hud.HudElements;
import ru.avdeeeeeva.module.impl.display.hud.KeybindsHud;
import ru.avdeeeeeva.module.impl.display.hud.KeystrokesHud;
import ru.avdeeeeeva.module.impl.display.hud.NotificationsHud;
import ru.avdeeeeeva.module.impl.display.hud.PotionsHud;
import ru.avdeeeeeva.module.impl.display.hud.RegionMapElement;
import ru.avdeeeeeva.module.impl.display.hud.StaffListHud;
import ru.avdeeeeeva.module.impl.display.hud.TargetHudModule;
import ru.avdeeeeeva.module.impl.display.hud.WatermarkHud;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.ArmorHud;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.ArrayListHud;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.Cooldowns;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.KeyBinds;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.Keystrokes;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.Notify;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.Potions;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.RegionMapHud;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.StaffList;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.TargetHud;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.WaterMark;
import ru.avdeeeeeva.screen.XmasTheme;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.render.RenderUtil;

@ModuleInfo(
   name = "General HUD",
   desc = "Configures the general HUD, draggable HUD elements, colors, scale, opacity, and notifications",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class InterFace extends Module {
   public SliderSetting sizeHud = new SliderSetting(this, "HUD Size", 1.0F, 0.5F, 1.5F, 0.05F);
   public SliderSetting blur = new SliderSetting(this, "Blur", 6.0F, 0.0F, 20.0F, 0.5F);
   public BooleanSetting alwaysShow = new BooleanSetting(this, "Always Show", false);
   private static final int BACKGROUND_COLOR = ColorUtil.getColor(22, 22, 22, 229);
   private static final int MODULE_CARDS_COLOR = ColorUtil.getColor(55, 30, 68, 105);
   public ColorSetting clientColor = new ColorSetting(this, "Client Color", ColorUtil.getColor(190, 100, 225));
   public ColorSetting backgroundColor = new ColorSetting(this, "Background Color", -16119286);
   public SliderSetting shadow = new SliderSetting(this, "Christmas Shadow", 0.0F, 0.0F, 100.0F, 1.0F).setVisible(() -> false);
   public BooleanSetting christmas = new BooleanSetting(this, "Christmas Theme", false).setVisible(() -> false);
   public ModeSetting christmasStyle = new ModeSetting(this, "Christmas Style", "Gingerbread", "Evergreen", "Candy Cane", "Frost").setVisible(() -> false);
   public BooleanSetting christmasHud = new BooleanSetting(this, "Christmas HUD", true).setVisible(() -> false);
   public ModeSetting textColor = new ModeSetting(this, "Text Color", "White", "Dark");
   public BooleanSetting gradient = new BooleanSetting(this, "Gradient", false);
   public ColorSetting gradientColor = new ColorSetting(this, "Gradient Color", ColorUtil.getColor(60, 120, 255, 230))
      .setVisible(() -> this.gradient.getValue());
   public SliderSetting gradientStrength = new SliderSetting(this, "Gradient Strength", 50.0F, 0.0F, 100.0F, 1.0F).setVisible(() -> this.gradient.getValue());
   public SliderSetting gradientSpeed = new SliderSetting(this, "Gradient Speed", 1.0F, 0.0F, 5.0F, 0.1F).setVisible(() -> this.gradient.getValue());
   public BooleanSetting themeCards = new BooleanSetting(this, "Theme Card Color", false);
   public BooleanSetting customCards = new BooleanSetting(this, "Custom Card Color", false).setVisible(() -> !this.themeCards.getValue());
   public ColorSetting cardColor = new ColorSetting(this, "Card Color", -433182144)
      .setVisible(() -> !this.themeCards.getValue() && this.customCards.getValue());
   public DragSetting waterMark = new DragSetting(this, "Watermark", new Vector2f(-1.0F, -1.0F));
   public DragSetting coordinatesDrag = new DragSetting(this, "Coordinates", new Vector2f(-1.0F, -1.0F));
   public DragSetting watermarkLogo = new DragSetting(this, "Watermark Logo", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting watermarkPlayer = new DragSetting(this, "Watermark Username", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting watermarkFps = new DragSetting(this, "Watermark FPS", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting watermarkPing = new DragSetting(this, "Watermark Ping", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting watermarkBps = new DragSetting(this, "Watermark BPS", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting watermarkTps = new DragSetting(this, "Watermark TPS", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting watermarkTime = new DragSetting(this, "Watermark Time", new Vector2f(-1.0F, -1.0F), false);
   public DragSetting keyBind = new DragSetting(this, "Keybinds", new Vector2f(-1.0F, -1.0F));
   public DragSetting potion = new DragSetting(this, "Potions", new Vector2f(-1.0F, -1.0F));
   public DragSetting staffList = new DragSetting(this, "Staff List", new Vector2f(-1.0F, -1.0F));
   public DragSetting cooldowns = new DragSetting(this, "Cooldowns", new Vector2f(-1.0F, -1.0F));
   public DragSetting arrayList = new DragSetting(this, "Array List", new Vector2f(-1.0F, -1.0F));
   public DragSetting notifications = new DragSetting(this, "Notifications", new Vector2f(-1.0F, -1.0F));
   public DragSetting regionMap = new DragSetting(this, "RegionMap", new Vector2f(-1.0F, -1.0F));
   public DragSetting targetHudDrag = new DragSetting(this, "Target HUD", new Vector2f(-1.0F, -1.0F));
   public DragSetting armorHudDrag = new DragSetting(this, "Armor HUD", new Vector2f(-1.0F, -1.0F));
   public DragSetting keystrokesDrag = new DragSetting(this, "Keystrokes", new Vector2f(-1.0F, -1.0F));
   private final Keystrokes keystrokes = new Keystrokes();
   private final WaterMark waterMarkElemnt = new WaterMark();
   private final KeyBinds keyBinds = new KeyBinds();
   private final Potions potions = new Potions();
   private final StaffList staffListHud = new StaffList();
   private final Cooldowns cooldownsHud = new Cooldowns();
   private final ArrayListHud arrayListHud = new ArrayListHud();
   private final Notify notifyHud = new Notify();
   private final RegionMapHud regionMapHud = new RegionMapHud();
   private final TargetHud targetHud = new TargetHud();
   private final ArmorHud armorHud = new ArmorHud();

   public static float getBlurRadius() {
      InterFace instance = getInstance();
      return instance == null ? 0.0F : instance.blur.getValue();
   }

   public static boolean isBlurEnabled() {
      return getBlurRadius() > 0.0F;
   }

   public static InterFace getInstance() {
      return Instance.get(InterFace.class);
   }

   public InterFace() {
      this.notifications.lockX = true;
   }

   public DragSetting watermarkPart(String key) {
      return switch (key) {
         case "logo" -> this.watermarkLogo;
         case "player" -> this.watermarkPlayer;
         case "fps" -> this.watermarkFps;
         case "ping" -> this.watermarkPing;
         case "bps" -> this.watermarkBps;
         case "tps" -> this.watermarkTps;
         case "time" -> this.watermarkTime;
         default -> this.coordinatesDrag;
      };
   }

   public MultiBooleanSetting partsOf(DragSetting drag) {
      WatermarkHud watermark = HudElements.get(WatermarkHud.class);
      if (watermark != null && drag != null) {
         if (drag != this.waterMark && drag != this.coordinatesDrag) {
            for (String key : WaterMark.KEYS) {
               if (this.watermarkPart(key) == drag) {
                  return watermark.parts;
               }
            }

            return null;
         } else {
            return watermark.parts;
         }
      } else {
         return null;
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.player != null && mc.world != null && this.isEnabled() && HudElements.on(NotificationsHud.class)) {
         NotificationsHud notify = HudElements.get(NotificationsHud.class);
         this.notifyHud.onTick(notify.modules, notify.armor, notify.effects);
      }
   }

   @EventHandler
   public void onDisplayEvent(EventDisplay eventDisplay) {
      if (mc.player != null && mc.world != null && this.isEnabled()) {
         if (HudElements.on(PotionsHud.class)) {
            this.potions.onRender(this.potion, this, eventDisplay);
         }

         if (HudElements.on(StaffListHud.class)) {
            this.staffListHud.onRender(this.staffList, this);
         }

         if (HudElements.on(CooldownsHud.class)) {
            this.cooldownsHud.onRender(this.cooldowns, this, eventDisplay);
         }

         if (HudElements.on(KeybindsHud.class)) {
            this.keyBinds.onRender(this.keyBind, this);
         }

         if (HudElements.on(KeystrokesHud.class) && !unplaced(this.keystrokesDrag)) {
            this.keystrokes.onRender(this.keystrokesDrag, this);
         }

         this.waterMarkElemnt.render(this);
         if (HudElements.on(ArrayListElement.class)) {
            this.arrayListHud.onRender(this.arrayList, this);
         }

         if (HudElements.on(NotificationsHud.class)) {
            this.notifyHud.onRender(this.notifications, this, eventDisplay);
         }

         if (!(mc.currentScreen instanceof InventoryScreen)) {
            this.renderRegionMap();
         }

         if (HudElements.on(TargetHudModule.class)) {
            this.targetHud.onRender(this.targetHudDrag, this, eventDisplay);
         }

         if (HudElements.on(ArmorHudModule.class)) {
            this.armorHud.onRender(this.armorHudDrag, this, eventDisplay);
         }

         this.initializeDefaultPositions();
      }
   }

   private void initializeDefaultPositions() {
      float scaleFix = 2.0F / mc.getWindow().getScaleFactor();
      float screenWidth = mc.getWindow().getScaledWidth() / scaleFix;
      float screenHeight = mc.getWindow().getScaledHeight() / scaleFix;
      float margin = 0.0F;
      if (HudElements.on(WatermarkHud.class) && unplaced(this.waterMark)) {
         place(this.waterMark, margin, margin);
      }

      if (watermarkCoordinates() && unplaced(this.coordinatesDrag)) {
         float wx = unplaced(this.waterMark) ? margin : this.waterMark.position.x;
         float wy = unplaced(this.waterMark) ? margin : this.waterMark.position.y;
         float scale = 0.5F * this.sizeHud.getValue();
         place(this.coordinatesDrag, wx, wy + 37.0F * scale + 8.0F * scale);
      }

      if (HudElements.on(KeybindsHud.class) && unplaced(this.keyBind)) {
         place(this.keyBind, 20.0F, 40.0F);
      }

      if (HudElements.on(KeystrokesHud.class) && unplaced(this.keystrokesDrag)) {
         place(this.keystrokesDrag, 20.0F, 230.0F);
      }

      if (HudElements.on(CooldownsHud.class) && unplaced(this.cooldowns)) {
         place(this.cooldowns, 20.0F, 170.0F);
      }

      if (HudElements.on(StaffListHud.class) && unplaced(this.staffList)) {
         place(this.staffList, 20.0F, 105.0F);
      }

      if (HudElements.on(PotionsHud.class) && unplaced(this.potion)) {
         place(this.potion, 2.0F, screenHeight - this.potion.size.y - 2.0F);
      }

      if (HudElements.on(ArrayListElement.class) && unplaced(this.arrayList)) {
         place(this.arrayList, screenWidth - this.arrayList.size.x, 0.0F);
      }

      if (HudElements.on(TargetHudModule.class) && unplaced(this.targetHudDrag)) {
         place(this.targetHudDrag, 100.0F, 130.0F);
      }

      if (HudElements.on(ArmorHudModule.class) && unplaced(this.armorHudDrag)) {
         float armorX = Math.min(screenWidth - this.armorHudDrag.size.x - margin, screenWidth * 0.5F + 124.0F);
         place(this.armorHudDrag, armorX, screenHeight - this.armorHudDrag.size.y - 2.0F);
      }

      if (HudElements.on(NotificationsHud.class) && unplaced(this.notifications)) {
         place(this.notifications, (screenWidth - this.notifications.size.x) * 0.5F, 2.0F);
      }

      if (HudElements.on(RegionMapElement.class) && unplaced(this.regionMap)) {
         place(this.regionMap, 10.0F, 90.0F);
      }
   }

   private static boolean watermarkCoordinates() {
      WatermarkHud watermark = HudElements.get(WatermarkHud.class);
      return watermark != null && watermark.isEnabled() && watermark.parts.getValue("Coordinates");
   }

   private static boolean unplaced(DragSetting setting) {
      return setting.position.x < 0.0F || setting.position.y < 0.0F;
   }

   private static void place(DragSetting setting, float x, float y) {
      float placedX = Math.max(0.0F, x);
      float placedY = Math.max(0.0F, y);
      setting.position.set(placedX, placedY);
      setting.targetPosition.set(placedX, placedY);
      setting.animationX.set(placedX);
      setting.animationY.set(placedY);
   }

   public void renderRegionMap() {
      if (mc.player != null && mc.world != null && this.isEnabled() && HudElements.on(RegionMapElement.class)) {
         this.regionMapHud.onRender(this.regionMap, this);
      }
   }

   public int getBackgroundColor(float animationAlpha) {
      float alpha = Math.max(0.0F, Math.min(1.0F, this.getHudOpacity() * animationAlpha));
      return ColorUtil.replAlpha(this.backgroundColor.getValue(), alpha);
   }

   public float getHudOpacity() {
      return ColorUtil.alpha(this.backgroundColor.getValue()) / 255.0F;
   }

   public int getClientColor(float animationAlpha) {
      return ColorUtil.applyOpacity(XmasTheme.hud(this.clientColor.getValue() | 0xFF000000), Math.max(0.0F, Math.min(1.0F, animationAlpha)));
   }

   public int getHeaderColor(float animationAlpha) {
      return ColorUtil.multDark(this.getClientColor(animationAlpha), 0.16F);
   }

   public int getBodyColor(float animationAlpha) {
      return ColorUtil.multDark(this.getClientColor(animationAlpha), 0.2F);
   }

   public int getModuleCardsColor(float animationAlpha) {
      return ColorUtil.applyOpacity(MODULE_CARDS_COLOR, Math.max(0.0F, Math.min(1.0F, animationAlpha)));
   }

   public int getSurfaceColor() {
      int background = this.backgroundColor.getValue();
      int accent = this.clientColor.getValue();
      int tint = ColorUtil.interpolateColor2(background, accent, (accent >>> 24) / 255.0F * 0.25F);
      return background & 0xFF000000 | tint & 16777215;
   }

   public void drawHudSurface(float x, float y, float width, float height, float radius, float animationAlpha) {
      this.drawHudSurface(x, y, width, height, radius, animationAlpha, this.getSurfaceColor());
   }

   public void drawHudSurface(float x, float y, float width, float height, float radius, float animationAlpha, int tint) {
      this.drawHudSurface(x, y, width, height, radius, radius, radius, radius, animationAlpha, tint);
   }

   public void drawHudSurface(
      float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, float animationAlpha, int tint
   ) {
      if (!(width <= 0.0F) && !(height <= 0.0F) && !(animationAlpha <= 0.0F) && tint >>> 24 != 0) {
         float alpha = Math.max(0.0F, Math.min(1.0F, animationAlpha));
         Client.get()
            .render2D()
            .getBlurPipeline()
            .drawTintedBlur(x, y, width, height, alpha, new float[]{topLeft, topRight, bottomRight, bottomLeft}, tint, 0.8F);
      }
   }

   public void drawHudBackground(float x, float y, float width, float height, float radius, float animationAlpha) {
      this.drawHudBackground(x, y, width, height, radius, radius, radius, radius, animationAlpha, true);
   }

   public void drawHudBackground(float x, float y, float width, float height, float radius, float animationAlpha, boolean sweep) {
      this.drawHudBackground(x, y, width, height, radius, radius, radius, radius, animationAlpha, sweep);
   }

   public void drawHudBackground(
      float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, float animationAlpha
   ) {
      this.drawHudBackground(x, y, width, height, topLeft, topRight, bottomRight, bottomLeft, animationAlpha, true);
   }

   public void drawHudBackground(
      float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, float animationAlpha, boolean sweep
   ) {
      if (!(width <= 0.0F) && !(height <= 0.0F) && !(animationAlpha <= 0.0F)) {
         float alpha = Math.max(0.0F, Math.min(1.0F, animationAlpha));
         RenderUtil.Blur.blur(x, y, width, height, alpha, topLeft, topRight, bottomRight, bottomLeft, this.getBackgroundColor(1.0F), -1.0F);
      }
   }

   public void drawHudRect(float x, float y, float width, float height, float radius, int color) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         RenderUtil.Render2D.rect(x, y, width + 0.5F, height + 0.25F, color, radius);
      }
   }

   public void drawHudGradient(float x, float y, float width, float height, float radius, int... colors) {
      if (!(width <= 0.0F) && !(height <= 0.0F)) {
         RenderUtil.Render2D.gradientRect(x, y, width + 0.5F, height + 0.25F, colors, radius);
      }
   }
}
