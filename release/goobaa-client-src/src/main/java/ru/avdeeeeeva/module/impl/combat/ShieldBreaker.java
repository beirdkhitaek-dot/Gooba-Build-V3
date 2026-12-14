package ru.avdeeeeeva.module.impl.combat;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.util.math.Vec3d;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "Shield Breaker",
   desc = "Swaps to an axe to disable a blocking player's shield under the crosshair",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class ShieldBreaker extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Automatic", "Manual");
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", -1, true).setVisible(() -> this.mode.is("Manual"));
   public final BooleanSetting switchBack = new BooleanSetting(this, "Switch Back", true);
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Delay", 0.0F, 0.0F, 3.0F, 1.0F).setVisible(this.switchBack::getValue);
   private int previousSlot = -1;
   private int ticks;
   private boolean restoring;

   public static boolean isBusy() {
      ShieldBreaker module = Instance.get(ShieldBreaker.class);
      return module != null && module.isEnabled() && module.restoring;
   }

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   private void reset() {
      this.previousSlot = -1;
      this.ticks = 0;
      this.restoring = false;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.interactionManager != null) {
         if (this.restoring && this.switchBack.getValue()) {
            if (this.ticks < Math.round(this.switchDelay.getValue())) {
               this.ticks++;
            } else {
               if (this.previousSlot != -1) {
                  CombatUtil.selectSlot(this.previousSlot);
               }

               this.reset();
            }
         } else if ((this.mode.is("Automatic") || CombatUtil.isPressed(this.activateKey.get()))
            && mc.targetedEntity instanceof PlayerEntity player
            && player.isBlocking()
            && !this.behindShield(player)) {
            if (this.switchBack.getValue() && this.previousSlot == -1) {
               this.previousSlot = mc.player.getInventory().getSelectedSlot();
            }

            if (CombatUtil.selectItem((Predicate<Item>)(item -> item instanceof AxeItem))) {
               mc.interactionManager.attackEntity(mc.player, player);
               mc.player.swingHand(Hand.MAIN_HAND);
               if (this.switchBack.getValue() && this.previousSlot != -1) {
                  this.restoring = true;
                  this.ticks = 0;
               }
            }
         }
      }
   }

   private boolean behindShield(PlayerEntity player) {
      Vec3d towardUs = mc.player.getEntityPos().subtract(player.getEntityPos()).normalize();
      double yaw = Math.toRadians(player.getYaw());
      double pitch = Math.toRadians(player.getPitch());
      Vec3d facing = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).normalize();
      return facing.dotProduct(towardUs) < 0.0;
   }
}
