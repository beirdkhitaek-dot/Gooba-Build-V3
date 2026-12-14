package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Auto Jump Reset",
   desc = "Jumps the moment you take a hit to cut knockback",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class AutoJumpReset extends Module {
   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null
         && !(mc.currentScreen instanceof HandledScreen)
         && !mc.player.isBlocking()
         && !mc.player.isUsingItem()
         && !mc.player.isTouchingWater()) {
         LivingEntity attacker = mc.player.getAttacker();
         if (attacker instanceof PlayerEntity
            && attacker.isOnGround()
            && attacker.hurtTime > 0
            && attacker.hurtTime < 10
            && attacker.hurtTime == attacker.maxHurtTime - 1
            && !attacker.isOnFire()) {
            mc.player.jump();
         }
      }
   }
}
