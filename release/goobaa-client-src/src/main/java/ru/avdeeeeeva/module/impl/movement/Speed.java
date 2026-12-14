package ru.avdeeeeeva.module.impl.movement;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import ru.avdeeeeeva.manager.event_impl.EventMoveInput;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.MotionEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.utils.other.TimerUtil;
import ru.avdeeeeeva.utils.player.ITimerSpeed;
import ru.avdeeeeeva.utils.player.MoveUtil;
import ru.avdeeeeeva.utils.player.TickManagerClient;

@ModuleInfo(
   name = "Speed",
   desc = "Increases your movement speed",
   category = Category.OTHER,
   subcategory = Subcategory.BASE
)
@Environment(EnvType.CLIENT)
public class Speed extends Module {
   public ModeSetting type = new ModeSetting(this, "Mode", "Vanilla", "Meta");
   public SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.3F, 2.0F, 0.1F).setVisible(() -> this.type.is("Vanilla"));
   private int ticks = 0;
   private int groundTicks = 0;
   public float tick = 1.0F;
   public TimerUtil timerUtil = new TimerUtil();

   @EventHandler
   public void onEvent(MotionEvent event) {
      if (mc.player != null && mc.world != null) {
         if (this.type.is("Grim Box") && !mc.player.isSubmergedInWater()) {
            double finalSpeed = 0.02F;
            if (finalSpeed <= 0.0) {
               return;
            }

            Entity nearest = null;
            double bestSq = Double.MAX_VALUE;
            double maxRangeSq = 0.1F;

            for (Entity ent : mc.world.getEntities()) {
               if (ent != mc.player) {
                  if (ent == AttackAura.target) {
                     double dx = ent.getX() - mc.player.getX();
                     double dz = ent.getZ() - mc.player.getZ();
                     double sq = dx * dx + dz * dz;
                     if (sq <= maxRangeSq && sq < bestSq) {
                        bestSq = sq;
                        nearest = ent;
                     }
                  }

                  if (nearest != null) {
                     double[] dir = this.getDirectionToPoint(mc.player.getEntityPos(), nearest.getEntityPos(), finalSpeed);
                     mc.player.addVelocity(dir[0], 0.0, dir[1]);
                  }
               }
            }
         }

         if (this.type.is("Meta")) {
            if (mc.player.hasStatusEffect(StatusEffects.SLOWNESS)) {
               return;
            }

            String offhandName = mc.player.getOffHandStack().getName().getString();
            byte[] nameBytes = offhandName.getBytes(StandardCharsets.UTF_8);
            String bytesString = Arrays.toString(nameBytes);
            boolean sharKing = bytesString.equals("[-48, -88, -48, -80, -47, -128, 32, 75, 73, 78, 71]");
            boolean sharTigr = bytesString.equals(
               "[-48, -94, -48, -72, -48, -77, -47, -128, -48, -72, -48, -67, -48, -67, -48, -80, -47, -113, 32, -48, -77, -48, -66, -48, -69, -48, -66, -48, -78, -48, -80]"
            );
            StatusEffectInstance effectInstance = mc.player.getStatusEffect(StatusEffects.SPEED);
            boolean hasSpeed = mc.player.hasStatusEffect(StatusEffects.SPEED);
            boolean onGround = mc.player.isOnGround();
            float fallDist = (float)mc.player.fallDistance;
            if (hasSpeed && effectInstance != null && effectInstance.getAmplifier() == 2 && fallDist <= 0.2F && !onGround) {
               MoveUtil.setSpeed(sharKing ? 0.72F : (sharTigr ? 0.7F : 0.58F));
            } else if (hasSpeed && effectInstance != null && effectInstance.getAmplifier() == 2 && onGround) {
               MoveUtil.setSpeed(sharKing ? 0.5 : (sharTigr ? 0.49F : 0.42F));
            } else if (hasSpeed && effectInstance != null && effectInstance.getAmplifier() == 3 && fallDist <= 0.2F && !onGround) {
               MoveUtil.setSpeed(0.7F);
            } else if (hasSpeed && effectInstance != null && effectInstance.getAmplifier() == 3 && onGround) {
               MoveUtil.setSpeed(0.49F);
            } else if (hasSpeed && effectInstance != null && effectInstance.getAmplifier() == 1 && fallDist <= 0.2F && !onGround) {
               MoveUtil.setSpeed(0.52F);
            } else if (hasSpeed && effectInstance != null && effectInstance.getAmplifier() == 1 && onGround) {
               MoveUtil.setSpeed(0.36F);
            } else if (fallDist <= 0.2F && !onGround || fallDist <= 0.2F && hasSpeed) {
               MoveUtil.setSpeed(0.36F);
            }
         }

         if (this.type.is("Vanilla") && !mc.player.isSubmergedInWater()) {
            if (mc.player.isOnGround()) {
               MoveUtil.setSpeed(0.3F);
            } else {
               MoveUtil.setSpeed(this.speed.getValue().floatValue());
            }
         }

         if (this.type.is("RW")) {
            this.handleRW();
         }
      }
   }

   @EventHandler
   public void onEvent(EventMoveInput e) {
   }

   @EventHandler
   public void onEvent(EventPacket e) {
      if (this.type.is("RW") && e.getPacket() instanceof PlayerPositionLookS2CPacket && this.ticks % 2 == 1) {
         this.ticks++;
      }
   }

   private void handleRW() {
      if (mc.getRenderTickCounter() instanceof ITimerSpeed speedTimer) {
         long elapsed = this.timerUtil.getTime();
         float currentSpeed;
         if (elapsed < 100L) {
            boolean speed = true;
            currentSpeed = 1.15F;
         } else if (elapsed < 500L) {
            currentSpeed = 1.4F;
         } else if (elapsed < 520L) {
            currentSpeed = 1.6F;
         } else if (elapsed < 540L) {
            boolean speed = false;
            currentSpeed = 0.25F;
         } else {
            this.timerUtil.reset();
            boolean speed = true;
            currentSpeed = 0.5F;
         }

         speedTimer.setSpeed(currentSpeed);
         double var10 = 0.03;
      }
   }

   private boolean canUseRW() {
      return mc.player != null
         && mc.world != null
         && mc.player.networkHandler != null
         && MoveUtil.isMoving()
         && !mc.player.hasVehicle()
         && !mc.player.getAbilities().flying;
   }

   private void resetRWState(boolean resetTimer) {
      this.ticks = 0;
      this.groundTicks = 0;
      if (resetTimer) {
         mc.player.speed = 0.0F;
      }
   }

   private double[] getDirectionToPoint(Vec3d from, Vec3d to, double spd) {
      double dx = to.x - from.x;
      double dz = to.z - from.z;
      double len = Math.sqrt(dx * dx + dz * dz);
      return len == 0.0 ? new double[]{0.0, 0.0} : new double[]{dx / len * spd, dz / len * spd};
   }

   @Override
   public void onEnable() {
      this.resetRWState(true);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      if (mc.getRenderTickCounter() instanceof ITimerSpeed speedTimer) {
         speedTimer.setSpeed(1.0F);
      }

      this.resetRWState(true);
      TickManagerClient.tick = 20.0F;
      super.onDisable();
   }
}
