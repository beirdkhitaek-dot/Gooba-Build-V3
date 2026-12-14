package ru.avdeeeeeva.module.impl.combat;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.KeyPress;

@ModuleInfo(
   name = "Auto Clicker",
   desc = "Clicks for you at the set CPS while you hold left or right click",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class AutoClicker extends Module {
   public final SliderSetting cps = new SliderSetting(this, "CPS", 12.0F, 1.0F, 150.0F, 1.0F);
   public final ModeSetting button = new ModeSetting(this, "Button", "Left", "Right", "Both");
   public final BooleanSetting breakBlocks = new BooleanSetting(this, "Break Blocks", true);
   public final BooleanSetting unlimited = new BooleanSetting(this, "Unlimited", false);
   private final long[] nextClick = new long[2];
   private final int[] lastTick = new int[]{-1, -1};

   @Override
   protected void onEnable() {
      this.nextClick[0] = 0L;
      this.nextClick[1] = 0L;
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      boolean ready = mc.player != null && mc.currentScreen == null;
      boolean both = this.button.is("Both");
      this.clickFor(0, ready && (both || this.button.is("Left")));
      this.clickFor(1, ready && (both || this.button.is("Right")));
   }

   private void clickFor(int mouse, boolean allowed) {
      if (allowed && CombatUtil.mouseDown(mouse)) {
         long now = System.nanoTime();
         if (this.nextClick[mouse] == 0L) {
            this.nextClick[mouse] = now + this.interval();
         } else {
            int tick = mc.player.age;
            boolean unlimited = this.unlimited.getValue();
            if (now >= this.nextClick[mouse]
               && (unlimited || this.lastTick[mouse] != tick)
               && (mouse != 0 || !this.breakBlocks.getValue() || !(mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK))) {
               int clicks = 0;

               do {
                  KeyPress.press(mouse == 0 ? mc.options.attackKey : mc.options.useKey);
                  this.nextClick[mouse] = this.nextClick[mouse] + this.interval();
                  clicks++;
               } while (unlimited && now >= this.nextClick[mouse] && clicks < 10);

               this.lastTick[mouse] = tick;
               if (now >= this.nextClick[mouse]) {
                  this.nextClick[mouse] = now + this.interval();
               }
            }
         }
      } else {
         this.nextClick[mouse] = 0L;
      }
   }

   private long interval() {
      double base = 1.0E9 / Math.max(1.0F, this.cps.getValue());
      return (long)(base * (0.9 + ThreadLocalRandom.current().nextDouble() * 0.2));
   }
}
