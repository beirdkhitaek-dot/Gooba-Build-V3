package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import ru.avdeeeeeva.manager.event_impl.RenderItemEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Hand View",
   desc = "Change how big and how slanted the items in your hands look, and where they sit",
   category = Category.RENDER,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class HandView extends Module {
   private static final float PIVOT_X = 0.56F;
   private static final float PIVOT_Y = -0.52F;
   private static final float PIVOT_Z = -0.72F;
   public final SliderSetting size = new SliderSetting(this, "Item Size", 0.7F, 0.2F, 1.5F, 0.05F);
   public final SliderSetting slant = new SliderSetting(this, "Slant", 20.0F, -90.0F, 90.0F, 1.0F);
   public final SliderSetting turn = new SliderSetting(this, "Turn", 0.0F, -90.0F, 90.0F, 1.0F);
   public final SliderSetting tilt = new SliderSetting(this, "Tilt", 0.0F, -90.0F, 90.0F, 1.0F);
   public final SliderSetting offsetX = new SliderSetting(this, "Position X", 0.0F, -1.0F, 1.0F, 0.01F);
   public final SliderSetting offsetY = new SliderSetting(this, "Position Y", 0.0F, -1.0F, 1.0F, 0.01F);
   public final SliderSetting offsetZ = new SliderSetting(this, "Position Z", 0.0F, -1.0F, 1.0F, 0.01F);
   public final BooleanSetting offHand = new BooleanSetting(this, "Off Hand Too", true);

   @EventHandler
   public void onRenderItem(RenderItemEvent event) {
      if (event.getHand() == Hand.MAIN_HAND || this.offHand.getValue()) {
         MatrixStack m = event.getMatrix();
         float side = event.isRightHand() ? 1.0F : -1.0F;
         m.translate(this.offsetX.getValue() * side, this.offsetY.getValue(), this.offsetZ.getValue());
         m.translate(0.56F * side, -0.52F, -0.72F);
         m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(this.slant.getValue() * side));
         m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(this.turn.getValue() * side));
         m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.tilt.getValue()));
         float s = this.size.getValue();
         m.scale(s, s, s);
         m.translate(-0.56F * side, 0.52F, 0.72F);
      }
   }
}
