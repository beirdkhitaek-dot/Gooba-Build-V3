package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.PixelCanvasSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.screen.EmoteWheel;
import ru.avdeeeeeva.theme.ThemeColor;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.render.RenderUtil;

@ModuleInfo(
   name = "Crosshair",
   desc = "Replaces the default crosshair with an animated circle, or one you draw yourself",
   category = Category.VISUALS,
   subcategory = Subcategory.INTERFACE
)
@Environment(EnvType.CLIENT)
public class CrossHair extends Module {
   public static final int GRID = 15;
   public final ModeSetting style = new ModeSetting(this, "Style", "Main", "Custom");
   public final BooleanSetting showDesign = new BooleanSetting(this, "Show Design Panel", true).setVisible(() -> this.style.is("Custom"));
   public final SliderSetting pixelSize = new SliderSetting(this, "Pixel Size", 1.0F, 0.5F, 3.0F, 0.25F).setVisible(() -> this.style.is("Custom"));
   public final PixelCanvasSetting design = new PixelCanvasSetting(this, "Design", 15, defaultCells())
      .setVisible(() -> this.style.is("Custom") && this.showDesign.getValue());
   private final Animation animation = new Animation();

   public CrossHair() {
      this.design.previewPixel = this.pixelSize::getValue;
   }

   public static CrossHair getInstance() {
      return Instance.get(CrossHair.class);
   }

   @EventHandler
   public void onRender(EventDisplay eventDisplay) {
      if (!(mc.currentScreen instanceof EmoteWheel)) {
         float scaleFix = 2.0F / mc.getWindow().getScaleFactor();
         float x = (int)(mc.getWindow().getScaledWidth() / scaleFix) / 2.0F;
         float y = (int)(mc.getWindow().getScaledHeight() / scaleFix) / 2.0F;
         if (!this.style.is("Custom")) {
            this.animation.update();
            this.animation.run(1.0F - mc.player.getAttackCooldownProgress(0.0F), 0.01F);
            RenderUtil.Render2D.roundedCircleProgress(
               eventDisplay.getDrawContext(), x, y, 4.0F, 1.0F, this.animation.get(), ThemeColor.getHudColor(), ColorUtil.getColor(0), ColorUtil.getColor(0)
            );
         } else {
            int[] cells = this.design.cells();
            float p = this.pixelSize.getValue();

            for (int j = 0; j < 15; j++) {
               for (int i = 0; i < 15; i++) {
                  int c = cells[j * 15 + i];
                  if (c >>> 24 != 0) {
                     RenderUtil.Render2D.rect(x + (i - 7) * p - p / 2.0F, y + (j - 7) * p - p / 2.0F, p, p, c);
                  }
               }
            }
         }
      }
   }

   public static int[] defaultCells() {
      int[] c = new int[225];
      int m = 7;
      int white = -1;

      for (int d = 2; d <= 5; d++) {
         c[m * 15 + m + d] = white;
         c[m * 15 + m - d] = white;
         c[(m + d) * 15 + m] = white;
         c[(m - d) * 15 + m] = white;
      }

      c[m * 15 + m] = white;
      return c;
   }
}
