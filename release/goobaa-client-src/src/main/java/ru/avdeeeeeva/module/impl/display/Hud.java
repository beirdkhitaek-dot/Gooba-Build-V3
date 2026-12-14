package ru.avdeeeeeva.module.impl.display;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector2f;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.theme.ThemeColor;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;

@ModuleInfo(
   name = "HUD",
   desc = "Configures the legacy HUD elements and notifications",
   category = Category.RENDER,
   subcategory = Subcategory.INTERFACE
)
@Environment(EnvType.CLIENT)
public class Hud extends Module {
   public BooleanSetting waterMark = new BooleanSetting("Client logo", true);
   public BooleanSetting cortds = new BooleanSetting("Coordinates", true);
   public BooleanSetting bpstps = new BooleanSetting("BPS and TPS", true);
   public BooleanSetting porionList = new BooleanSetting("Active Effects", true);
   public BooleanSetting keybindslist = new BooleanSetting("Active Keybinds", true);
   public BooleanSetting arrayListHude = new BooleanSetting("Array List", false);
   public BooleanSetting armorHud = new BooleanSetting("Armor", true);
   public BooleanSetting inventoryHud = new BooleanSetting("Inventory", true);
   public MultiBooleanSetting elempt = new MultiBooleanSetting(
      this, "Elements", this.waterMark, this.keybindslist, this.porionList, this.bpstps, this.cortds, this.arrayListHude, this.armorHud, this.inventoryHud
   );
   public SliderSetting volume = new SliderSetting(this, "Notification volume", 0.5F, 0.1F, 1.0F, 0.1F);
   public ModeSetting typeNotify = new ModeSetting(this, "Notification type", "First", "Second", "Third");
   public Animation withpan = new Animation();
   public DragSetting watermark_drag = new DragSetting(this, "watermark_draggings");
   public DragSetting keybinds_drag = new DragSetting(this, "Keybinds_dragings");
   public DragSetting potions_drag = new DragSetting(this, "Potions_dragings");
   public DragSetting clickbinds_drag = new DragSetting(this, "ClickBinds_dragings", new Vector2f(8.0F, 100.0F));
   public DragSetting arraylist_drag = new DragSetting(this, "ArrayList_dragings", new Vector2f(10000.0F, 4.0F));
   public DragSetting armor_drag = new DragSetting(this, "Armor_dragings", new Vector2f(160.0F, 90.0F));
   public DragSetting inventory_drag = new DragSetting(this, "Inventory_dragings", new Vector2f(160.0F, 170.0F));
   public DragSetting cords_drag = new DragSetting(this, "Cords_dragings", new Vector2f(-999.0F, -999.0F));
   public DragSetting bps_drag = new DragSetting(this, "Bps_dragings", new Vector2f(-999.0F, -999.0F));
   public DragSetting tps_drag = new DragSetting(this, "Tps_dragings", new Vector2f(-999.0F, -999.0F));
   private float smoothMaxKeyWidth = -1.0F;
   public Animation mainAnim = new Animation();
   public Animation keybindsWidthAnim = new Animation();
   public Animation keybindsMaxKeyWidthAnim = new Animation();
   private final Map<String, Hud.EffectData> displayedEffects = new LinkedHashMap<>();
   ru.avdeeeeeva.utils.animation.satoshi.Animation animation = new EaseInOutQuad(200, 1.0);
   public MinecraftClient mc = MinecraftClient.getInstance();
   private double prevX;
   private double prevY;
   private double prevZ;
   private long prevTime;
   private float bps;

   public static boolean getShadow() {
      return false;
   }

   public static int getVisualsColor() {
      return ThemeColor.getVisualColor();
   }

   public static int getHudColor() {
      return ThemeColor.getHudColor();
   }

   public static float getAlpha() {
      return ThemeColor.getOpacity() < 0.98F ? ThemeColor.getOpacity() : 0.98F;
   }

   @Environment(EnvType.CLIENT)
   private static class EffectData {
      String name;
      String duration;
      Animation animation;
      boolean active;
      boolean negative;
      int durationTicks;
      int lvl;
      StatusEffectInstance effectInstance;

      public EffectData(String name, String duration, int lvl, boolean negative, int durationTicks, StatusEffectInstance effectInstance) {
         this.name = name;
         this.duration = duration;
         this.lvl = lvl;
         this.negative = negative;
         this.durationTicks = durationTicks;
         this.animation = new Animation();
         this.active = true;
         this.effectInstance = effectInstance;
      }
   }
}
