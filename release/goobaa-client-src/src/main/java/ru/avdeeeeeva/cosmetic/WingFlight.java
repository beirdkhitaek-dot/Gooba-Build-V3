package ru.avdeeeeeva.cosmetic;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.util.Arm;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import ru.avdeeeeeva.module.impl.cosmetics.Cosmetics;
import ru.avdeeeeeva.module.impl.render.Wings;

@Environment(EnvType.CLIENT)
public final class WingFlight {
   private static final Map<Integer, WingFlight.State> STATES = new HashMap<>();

   private WingFlight() {
   }

   public static boolean hasWings(Entity entity) {
      if (entity instanceof AbstractClientPlayerEntity player) {
         if (Wings.replacesElytra(player)) {
            return true;
         } else {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (player != mc.player) {
               return false;
            } else {
               Cosmetics cosmetics = Cosmetics.get();
               if (cosmetics == null) {
                  return false;
               } else {
                  CosmeticRegistry.Entry wings = CosmeticRegistry.byName("Wings", cosmetics.setting("Wings").getValue());
                  return wings != null;
               }
            }
         }
      } else {
         return false;
      }
   }

   public static boolean flying(Entity entity) {
      return entity instanceof PlayerEntity p && p.isGliding() && hasWings(p);
   }

   public static WingFlight.State update(PlayerEntity player) {
      WingFlight.State s = STATES.computeIfAbsent(player.getId(), id -> new WingFlight.State());
      long now = System.nanoTime();
      float dt = s.last == 0L ? 0.0F : Math.min(0.1F, (float)(now - s.last) / 1.0E9F);
      s.last = now;
      if (dt <= 0.0F) {
         return s;
      } else {
         float target = flying(player) ? 1.0F : 0.0F;
         s.flight = s.flight + (target - s.flight) * (1.0F - (float)Math.exp(-dt * (target > s.flight ? 5.0F : 4.0F)));
         double dx = player.getX() - player.lastX;
         double dy = player.getY() - player.lastY;
         double dz = player.getZ() - player.lastZ;
         float speed = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         float boost = clamp((speed - 0.8F) / 0.9F);
         float pitch = player.getPitch();
         float dive = clamp((pitch - 25.0F) / 45.0F);
         float climb = clamp(-pitch / 40.0F);
         float k = 1.0F - (float)Math.exp(-dt * 3.0F);
         s.dive = s.dive + (dive - s.dive) * k;
         float amp = (0.55F + 0.45F * Math.max(boost, climb)) * (1.0F - 0.7F * s.dive);
         s.amp = s.amp + (amp - s.amp) * k;
         float freq = 1.1F + 0.8F * boost + 0.5F * climb;
         s.phase = (s.phase + freq * dt) % 1.0F;
         return s;
      }
   }

   public static WingFlight.State of(int id) {
      return STATES.get(id);
   }

   public static float stroke(float phase) {
      float p = phase - (float)Math.floor(phase);
      float down = 0.42F;
      return p < 0.42F ? (float)Math.cos(Math.PI * p / 0.42F) : (float)(-Math.cos(Math.PI * (p - 0.42F) / 0.58000004F));
   }

   public static float fold(float phase) {
      float p = phase - (float)Math.floor(phase);
      float down = 0.42F;
      return p < 0.42F ? 0.0F : (float)Math.sin(Math.PI * (p - 0.42F) / 0.58000004F);
   }

   public static void applyPose(PlayerEntityModel model, PlayerEntityRenderState state) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null && state != null && mc.world.getEntityById(state.id) instanceof PlayerEntity player) {
         WingFlight.State s = update(player);
         float f = s.flight;
         if (!(f < 0.01F)) {
            f = f * f * (3.0F - 2.0F * f);
            float beat = stroke(s.phase);
            boolean leftMain = player.getMainArm() == Arm.LEFT;
            ModelPart front = leftMain ? model.leftArm : model.rightArm;
            ModelPart side = leftMain ? model.rightArm : model.leftArm;
            float sgn = leftMain ? -1.0F : 1.0F;
            pose(front, -3.0215929F + 0.03F * beat, 0.0F, -0.06F * sgn, f);
            pose(side, 0.18F + 0.04F * beat, 0.0F, 0.14F * sgn, f);
            float kick = 0.05F * beat * s.amp;
            pose(model.rightLeg, 0.06F + kick, 0.0F, 0.02F, f);
            pose(model.leftLeg, 0.1F - kick, 0.0F, -0.02F, f);
         }
      }
   }

   private static void pose(ModelPart part, float pitch, float yaw, float roll, float f) {
      part.pitch = part.pitch + (pitch - part.pitch) * f;
      part.yaw = part.yaw + (yaw - part.yaw) * f;
      part.roll = part.roll + (roll - part.roll) * f;
   }

   private static float clamp(float x) {
      return Math.max(0.0F, Math.min(1.0F, x));
   }

   public static final class State {
      public float flight;
      public float phase;
      public float amp = 0.6F;
      public float dive;
      long last;
   }
}
