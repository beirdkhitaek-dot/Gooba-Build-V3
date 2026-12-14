package ru.avdeeeeeva.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.utils.aura.UAttack;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Sprint",
   desc = "Automatically sprints while you move",
   category = Category.OTHER,
   subcategory = Subcategory.BASE
)
@Environment(EnvType.CLIENT)
public class Sprint extends Module {
   public int tick;

   public static Sprint get() {
      return Instance.get(Sprint.class);
   }

   @EventHandler
   public void onEvent(WorldLoadEvent e) {
      this.tick += 4;
   }

   @EventHandler
   public void onEvent(EventUpdate eventUpdate) {
      if (mc.player != null && mc.world != null) {
         if (!mc.player.isAlive()) {
            this.tick += 2;
         }

         if (this.tick != 0) {
            mc.player.setSprinting(false);
            mc.options.sprintKey.setPressed(false);
            this.tick--;
         } else if (UAttack.resetSprintTick(AttackAura.target, AttackAura.get().getRanges())
            && AttackAura.get().isEnabled()
            && AttackAura.get().typeSprint.is("Silent")) {
            mc.options.sprintKey.setPressed(false);
         } else if (UAttack.resetSprintTick(AttackAura.target, AttackAura.get().getRanges())
            && AttackAura.get().isEnabled()
            && AttackAura.get().typeSprint.is("Packet")) {
            mc.player.setSprinting(false);
            mc.options.sprintKey.setPressed(false);
         } else {
            boolean horizontal = mc.player.horizontalCollision && !mc.player.collidedSoftly;
            boolean sneaking = mc.player.isSneaking() && !mc.player.isSwimming();
            if (!horizontal && mc.player.forwardSpeed > 0.0F) {
               boolean var5 = true;
            } else {
               boolean var4 = false;
            }

            if (!sneaking) {
               mc.options.sprintKey.setPressed(true);
            }
         }
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      if (mc.player != null) {
         mc.player.setSprinting(false);
      }
   }
}
