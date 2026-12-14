package ru.avdeeeeeva.module.impl.display.hud;

import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.DoAttackEvent;
import ru.avdeeeeeva.manager.event_impl.DoItemUseEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;

@ModuleInfo(
   name = "Keystrokes",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows WASD, space and mouse buttons as you press them, with clicks per second"
)
@Environment(EnvType.CLIENT)
public class KeystrokesHud extends Module {
   public final MultiBooleanSetting keys = new MultiBooleanSetting(
      this,
      "Keys",
      new BooleanSetting("W", true),
      new BooleanSetting("A", true),
      new BooleanSetting("S", true),
      new BooleanSetting("D", true),
      new BooleanSetting("Space", true),
      new BooleanSetting("LMB", true),
      new BooleanSetting("RMB", true)
   );
   public final BooleanSetting showCps = new BooleanSetting(this, "Show CPS", true);
   private final Deque<Long> leftClicks = new ArrayDeque<>();
   private final Deque<Long> rightClicks = new ArrayDeque<>();

   @EventHandler
   public void onAttack(DoAttackEvent event) {
      this.leftClicks.addLast(System.currentTimeMillis());
   }

   @EventHandler
   public void onUse(DoItemUseEvent event) {
      this.rightClicks.addLast(System.currentTimeMillis());
   }

   public int leftCps() {
      return count(this.leftClicks);
   }

   public int rightCps() {
      return count(this.rightClicks);
   }

   private static int count(Deque<Long> clicks) {
      long cutoff = System.currentTimeMillis() - 1000L;

      while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) {
         clicks.pollFirst();
      }

      return clicks.size();
   }
}
