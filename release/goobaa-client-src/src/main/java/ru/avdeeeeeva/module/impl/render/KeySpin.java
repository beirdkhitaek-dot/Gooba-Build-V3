package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Key Spin",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN,
   desc = "Press the bind to spin the item in your main hand"
)
@Environment(EnvType.CLIENT)
public class KeySpin extends Module {
   public final ModeSetting style = new ModeSetting(this, "Style", "Spin", "Flip", "Twirl", "Inspect");
   public final SliderSetting duration = new SliderSetting(this, "Duration", 0.9F, 0.3F, 2.5F, 0.05F);
   public final SliderSetting spins = new SliderSetting(this, "Spins", 1.0F, 1.0F, 4.0F, 1.0F);
   private static long spinStart = -1L;

   public static KeySpin get() {
      return Instance.get(KeySpin.class);
   }

   @Override
   protected void onEnable() {
      spinStart = System.currentTimeMillis();
      mc.execute(() -> this.setEnabled(false));
   }

   private float progress() {
      if (spinStart < 0L) {
         return -1.0F;
      } else {
         float p = (float)(System.currentTimeMillis() - spinStart) / (this.duration.getValue() * 1000.0F);
         if (p >= 1.0F) {
            spinStart = -1L;
            return -1.0F;
         } else {
            return p;
         }
      }
   }

   public boolean apply(MatrixStack matrices) {
      float p = this.progress();
      if (p < 0.0F) {
         return false;
      } else {
         float e = p < 0.5F ? 4.0F * p * p * p : 1.0F - (float)Math.pow(-2.0F * p + 2.0F, 3.0) / 2.0F;
         float angle = e * 360.0F * Math.round(this.spins.getValue());
         float arc = MathHelper.sin(p * (float) Math.PI);
         String var6 = this.style.getValue();
         switch (var6) {
            case "Flip":
               matrices.translate(0.0F, 0.12F * arc, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-angle));
               break;
            case "Twirl":
               matrices.translate(0.0F, 0.06F * arc, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
               break;
            case "Inspect":
               matrices.translate(-0.08F * arc, 0.14F * arc, 0.06F * arc);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30.0F * arc));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(15.0F * arc));
               break;
            default:
               matrices.translate(0.0F, 0.1F * arc, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle));
         }

         return true;
      }
   }
}
