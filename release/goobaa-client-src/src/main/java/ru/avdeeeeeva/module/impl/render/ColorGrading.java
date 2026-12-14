package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.render.ColorGradePipeline;

@ModuleInfo(
   name = "Color Grading",
   desc = "Adds color, saturation, contrast and a vignette to the world",
   category = Category.VISUALS,
   subcategory = Subcategory.WORLD
)
@Environment(EnvType.CLIENT)
public class ColorGrading extends Module {
   public final SliderSetting saturation = new SliderSetting(this, "Saturation", 0.0F, -100.0F, 100.0F, 1.0F);
   public final SliderSetting vibrance = new SliderSetting(this, "Vibrance", 0.0F, -100.0F, 100.0F, 1.0F);
   public final SliderSetting contrast = new SliderSetting(this, "Contrast", 0.0F, -100.0F, 100.0F, 1.0F);
   public final SliderSetting brightness = new SliderSetting(this, "Brightness", 0.0F, -100.0F, 100.0F, 1.0F);
   public final SliderSetting warmth = new SliderSetting(this, "Warmth", 0.0F, -100.0F, 100.0F, 1.0F);
   public final SliderSetting vignette = new SliderSetting(this, "Vignette", 0.0F, 0.0F, 100.0F, 1.0F);
   private final ColorGradePipeline pipeline = new ColorGradePipeline();

   @EventHandler(
      priority = 1000
   )
   public void onRender(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         float sat = this.saturation.getValue() / 100.0F;
         float vib = this.vibrance.getValue() / 100.0F;
         float con = this.contrast.getValue() / 100.0F;
         float bri = this.brightness.getValue() / 100.0F;
         float warm = this.warmth.getValue() / 100.0F;
         float vig = this.vignette.getValue() / 100.0F;
         if (sat != 0.0F || vib != 0.0F || con != 0.0F || bri != 0.0F || warm != 0.0F || vig != 0.0F) {
            Framebuffer fb = mc.getFramebuffer();
            if (fb != null) {
               GpuTextureView color = fb.getColorAttachmentView();
               if (color != null) {
                  this.pipeline.render(color, fb.textureWidth, fb.textureHeight, sat, vib, con, bri, warm, vig);
               }
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      this.pipeline.close();
      super.onDisable();
   }
}
