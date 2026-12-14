package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.util.math.RotationAxis;
import ru.avdeeeeeva.manager.event_impl.HandAnimationEvent;
import ru.avdeeeeeva.manager.event_impl.SwingDurationEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Swing Animation",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN,
   desc = "Customizes first-person hand swing animations"
)
@Environment(EnvType.CLIENT)
public class SwingAnimation extends Module {
   public ModeSetting swingMode = new ModeSetting(this, "Animation mode", "First", "Second", "Third", "Fourth", "Fifth", "Sixth");
   public ModeSetting typeSwing = new ModeSetting(this, "Type", "First", "Second").setVisible(() -> this.swingMode.is("Third"));
   public SliderSetting swingPowessss = new SliderSetting(this, "Angle", 90.0F, -180.0F, 180.0F, 1.0F).setVisible(() -> this.swingMode.is("Third"));
   public ModeSetting easeSwin = new ModeSetting(this, "Interpolation mode", "First", "Second", "Third");
   public BooleanSetting auraOnly = new BooleanSetting(this, "Only with aura", false);
   public SliderSetting animSpeed = new SliderSetting(this, "Animation speed", 1.0F, 0.1F, 4.0F, 0.1F);
   public SliderSetting animSize = new SliderSetting(this, "Animation Strength", 6.0F, 0.1F, 10.0F, 0.1F);

   public static SwingAnimation get() {
      return Instance.get(SwingAnimation.class);
   }

   public static void interactItem(Hand hand) {
      mc.player.swingHand(hand);
      sendSequencedPacket(id -> new PlayerInteractItemC2SPacket(hand, id, mc.player.getYaw(), mc.player.getPitch()));
   }

   public static void sendSequencedPacket(SequencedPacketCreator packetCreator) {
      mc.interactionManager.sendSequencedPacket(mc.world, packetCreator);
   }

   @EventHandler
   public void onSwingDuration(SwingDurationEvent e) {
      if (this.auraCheck()) {
         Item mainItem = mc.player.getStackInHand(Hand.MAIN_HAND).getItem();
         Item offItem = mc.player.getStackInHand(Hand.OFF_HAND).getItem();
         if (mainItem != Items.AIR || offItem != Items.AIR) {
            float speed = this.animSpeed.getValue();
            e.setAnimation(speed);
            e.cancel();
         }
      }
   }

   @EventHandler
   public void onEvent(HandAnimationEvent event) {
      if (this.isEnabled() && this.auraCheck()) {
         boolean rightHand = event.getArm() == Arm.RIGHT;
         ModeSetting mode = this.swingMode;
         ItemStack stack = mc.player.getStackInHand(event.getHand());
         MatrixStack matrices = event.getMatrices();
         float swingProgress = event.getSwingProgress();
         int i = rightHand ? 1 : -1;
         float t;
         if (this.easeSwin.is("First")) {
            t = (float)Easings.SINE_OUT.ease(swingProgress);
         } else if (this.easeSwin.is("Third")) {
            t = swingProgress;
         } else {
            t = (float)Easings.BACK_OUT.ease(swingProgress);
         }

         float sin1 = MathHelper.sin(t * t * (float) Math.PI);
         float sin2 = MathHelper.sin(MathHelper.sqrt(t) * (float) Math.PI);
         float sinSmooth = sin1 * sin2;
         if (this.easeSwin.is("Third")) {
            sinSmooth = (float)Math.sin(swingProgress * (Math.PI / 2) * 2.0);
         }

         float size = this.animSize.getValue();
         Arm arm = event.getArm();
         String var15 = mode.getValue();
         switch (var15) {
            case "First":
               matrices.translate(i * 0.56F, -0.52F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSmooth * -180.0F * size / 10.0F));
               matrices.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees(sinSmooth * (rightHand ? -60.0F * size / 10.0F : 60.0F * size / 10.0F)));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sinSmooth * (rightHand ? -60.0F * size / 10.0F : 60.0F * size / 10.0F)));
               break;
            case "Second":
               matrices.translate(i * 0.56F, -0.42F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sinSmooth * -(24.0F * size)));
               matrices.translate(0.0, -0.1, 0.0);
               break;
            case "Third":
               matrices.translate(i * 0.7F, -0.35F, -0.9);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 60));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -60));
               matrices.multiply(
                  RotationAxis.POSITIVE_X
                     .rotationDegrees(-this.swingPowessss.getValue() - (this.typeSwing.is("First") ? size * 24.0F * sinSmooth : -(size * 24.0F) * sinSmooth))
               );
               break;
            case "Fourth":
               matrices.translate(i * (0.2F - 0.1 * sinSmooth * (0.25F * size)), 0.0, -0.2F - 0.2 * sinSmooth * (0.25F * size));
               this.applyEquipOffset(matrices, arm, 0.0F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(50.0F - 4.0F * sinSmooth * (0.35F * size)));
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (-60.0F + 0.6F * size * sinSmooth)));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * (110.0F + 40.0F * sinSmooth * (0.2F * size))));
               break;
            case "Fifth":
               matrices.translate(i * 0.56F, -0.42F, -0.72F);
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(0.0F + t * 360.0F));
               matrices.translate(0.0, -0.1, 0.0);
               break;
            case "Sixth":
               matrices.translate(i * 0.7F, -0.35F, -0.9);
               matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 65));
               matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * -10));
               matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F - size * 24.0F * sinSmooth));
         }

         event.cancel();
      }
   }

   public boolean auraCheck() {
      if (!this.auraOnly.getValue()) {
         return true;
      } else {
         AttackAura hitAura = AttackAura.get();
         return hitAura != null && hitAura.isEnabled() && AttackAura.target != null;
      }
   }

   public void onEatAnimsHands(MatrixStack matrices, float tickDelta, Arm arm, ItemStack stack, PlayerEntity player) {
      float f = player.getItemUseTimeLeft() - tickDelta + 1.0F;
      float g = f / stack.getMaxUseTime(player);
      if (g < 0.8F) {
         float h = MathHelper.abs(MathHelper.cos(f / 5.0F * (float) Math.PI) * 0.015F);
         matrices.translate(0.0F, h, 0.0F);
      }

      float h = 1.0F - (float)Math.pow(g, 27.0);
      int i = arm == Arm.RIGHT ? 1 : -1;
      matrices.translate(h * 0.6F * i, h * -0.5F, h * 0.0F);
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * h * 90.0F));
      matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(h * 10.0F));
      matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * h * 30.0F));
   }

   private void applyEquipOffset(MatrixStack matrices, Arm arm, float equipProgress) {
      int i = arm == Arm.RIGHT ? 1 : -1;
      matrices.translate(i * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
   }
}
