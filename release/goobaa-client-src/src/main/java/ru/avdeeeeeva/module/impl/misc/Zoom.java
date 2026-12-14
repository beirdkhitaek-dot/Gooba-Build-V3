package ru.avdeeeeeva.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.manager.event_impl.EventLook;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Zoom",
   category = Category.OTHER,
   subcategory = Subcategory.BASE,
   desc = "Hold the key to zoom in, like a zoom mod"
)
@Environment(EnvType.CLIENT)
public class Zoom extends Module {
   private static Zoom INSTANCE;
   public final BindSetting zoomKey = new BindSetting(this, "Zoom Key", -1);
   public final SliderSetting amount = new SliderSetting(this, "Zoom", 4.0F, 1.5F, 50.0F, 0.5F);
   public final BooleanSetting smooth = new BooleanSetting(this, "Smooth", true);
   public final BooleanSetting lowerSensitivity = new BooleanSetting(this, "Lower Sensitivity", true);
   private float target = 1.0F;
   private float current = 1.0F;
   private boolean wasHeld;
   private long lastFrame;

   public Zoom() {
      INSTANCE = this;
   }

   public static Zoom get() {
      return INSTANCE;
   }

   private boolean held() {
      int key = this.zoomKey.get();
      if (key >= 0 && mc.getWindow() != null && mc.currentScreen == null) {
         long handle = mc.getWindow().getHandle();
         return key <= 7 ? GLFW.glfwGetMouseButton(handle, key) == 1 : InputUtil.isKeyPressed(mc.getWindow(), key);
      } else {
         return false;
      }
   }

   public float factor() {
      if (!this.isEnabled()) {
         this.current = 1.0F;
         return 1.0F;
      } else {
         boolean held = this.held();
         if (held && !this.wasHeld) {
            this.target = this.amount.getValue();
         }

         this.wasHeld = held;
         float goal = held ? this.target : 1.0F;
         long now = System.nanoTime();
         float dt = this.lastFrame == 0L ? 0.016F : Math.min(0.1F, (float)(now - this.lastFrame) / 1.0E9F);
         this.lastFrame = now;
         if (this.smooth.getValue()) {
            double c = Math.log(this.current);
            double g = Math.log(goal);
            c += (g - c) * (1.0 - Math.exp(-14.0 * dt));
            this.current = (float)Math.exp(c);
            if (Math.abs(this.current - goal) < 0.002F) {
               this.current = goal;
            }
         } else {
            this.current = goal;
         }

         return this.current;
      }
   }

   @EventHandler
   public void onLook(EventLook event) {
      if (this.lowerSensitivity.getValue() && this.current > 1.001F) {
         event.yaw = event.yaw / this.current;
         event.pitch = event.pitch / this.current;
      }
   }

   @Override
   protected void onDisable() {
      this.current = 1.0F;
      this.target = 1.0F;
      this.wasHeld = false;
      super.onDisable();
   }
}
