package ru.avdeeeeeva.module.impl.display.hud;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Target HUD",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE,
   desc = "Shows the player you're fighting with their name, health and items",
   autoEnabled = true
)
@Environment(EnvType.CLIENT)
public class TargetHudModule extends Module {
   public final ModeSetting style = new ModeSetting(this, "Style", "Card", "Classic Card", "Simple", "Minimal", "Compact Pill", "Health Ring");
   public final BooleanSetting threeD = new BooleanSetting(this, "3D", false);
   public final ModeSetting side3D = new ModeSetting(this, "3D Side", "Right", "Left", "Middle").setVisible(() -> this.threeD.getValue());
   public final SliderSetting size3D = new SliderSetting(this, "3D Size", 1.0F, 0.5F, 2.0F, 0.05F).setVisible(() -> this.threeD.getValue());
   public final ModeSetting counter = new ModeSetting(this, "Counter", "Auto", "Totems", "Combos")
      .setVisible(() -> this.style.getValue().equals("Classic Card"));
   private static final byte TOTEM_POP = 35;
   private static final byte DEATH = 3;
   private static final Map<Integer, TargetHudModule.Pops> POPS = new ConcurrentHashMap<>();

   public static TargetHudModule.Pops pops(Entity entity) {
      return POPS.get(entity.getId());
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend()
         && mc.world != null
         && event.getPacket() instanceof EntityStatusS2CPacket packet
         && (packet.getStatus() == 35 || packet.getStatus() == 3)) {
         Entity entity = packet.getEntity(mc.world);
         if (entity == null) {
            return;
         }

         if (packet.getStatus() == 3) {
            POPS.remove(entity.getId());
         } else {
            POPS.merge(
               entity.getId(),
               new TargetHudModule.Pops(1, System.currentTimeMillis()),
               (old, next) -> new TargetHudModule.Pops(old.count() + 1, next.at())
            );
         }
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      POPS.clear();
   }

   public record Pops(int count, long at) {
   }
}
