package ru.avdeeeeeva.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.event_impl.MotionEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Air Stuck",
   category = Category.OTHER,
   subcategory = Subcategory.BASE,
   desc = "Freezes your player in mid-air"
)
@Environment(EnvType.CLIENT)
public class AirStuck extends Module {
   public static AirStuck getInstance() {
      return Instance.get(AirStuck.class);
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (!mc.player.isOnGround()) {
         mc.player.setVelocity(0.0, 0.0, 0.0);
      }
   }

   @EventHandler
   public void onMotion(MotionEvent eventMotion) {
      if (!mc.player.isOnGround()) {
         eventMotion.ground(false);
      }
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      if (!mc.player.isOnGround() && e.getPacket() instanceof PlayerMoveC2SPacket) {
         e.cancel();
      }
   }
}
