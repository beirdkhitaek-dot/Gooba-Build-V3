package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket.Handler;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@ModuleInfo(
   name = "Crystal Optimizer",
   desc = "Removes attacked crystals immediately on the client",
   category = Category.COMBAT,
   subcategory = Subcategory.CRYSTAL_PVP
)
@Environment(EnvType.CLIENT)
public class OptimizedCrystals extends Module {
   @EventHandler
   public void onPacket(EventPacket event) {
      if (event.isSend() && event.getPacket() instanceof PlayerInteractEntityC2SPacket packet) {
         packet.handle(new Handler() {
            public void interact(Hand hand) {
            }

            public void interactAt(Hand hand, Vec3d position) {
            }

            public void attack() {
               if (IMinecraft.mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystalEntity crystal) {
                  crystal.remove(RemovalReason.KILLED);
                  crystal.setRemoved(RemovalReason.KILLED);
                  crystal.onRemoved();
               }
            }
         });
      }
   }
}
