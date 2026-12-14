package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.manager.event_impl.HandAnimationEvent;
import ru.avdeeeeeva.manager.event_impl.HandRenderEvent;
import ru.avdeeeeeva.manager.event_impl.RenderItemEvent;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.render.HandShader;
import ru.avdeeeeeva.module.impl.render.NoRender;
import ru.avdeeeeeva.module.impl.render.SwingAnimation;

@Environment(EnvType.CLIENT)
@Mixin({HeldItemRenderer.class})
public abstract class HeldItemRendererMixin {
   @WrapWithCondition(
      method = {"renderMapInOneHand"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V",
         ordinal = 1
      )}
   )
   private boolean cancelMapRotationX(MatrixStack matrices, Quaternionfc quaternion) {
      return false;
   }

   @WrapWithCondition(
      method = {"renderMapInOneHand"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V",
         ordinal = 2
      )}
   )
   private boolean cancelMapRotationY(MatrixStack matrices, Quaternionfc quaternion) {
      return false;
   }

   @WrapOperation(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V",
         ordinal = 0
      )},
      slice = {@Slice(
         from = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;getHandRenderType(Lnet/minecraft/client/network/ClientPlayerEntity;)Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;"
         ),
         to = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;renderMainHand:Z"
         )
      )}
   )
   private void replacePitchRotation(MatrixStack matrices, Quaternionfc quaternion, Operation<Void> original, @Local(ordinal = 3) float h) {
      if (!NoRender.getInstance().removeCamreZalupa.getValue() && !goobaa$freecamActive()) {
         float cameraPitch = MinecraftClient.getInstance().gameRenderer.getCamera().getPitch();
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.wrapDegrees(cameraPitch - h) * 0.1F));
      }
   }

   @WrapOperation(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V",
         ordinal = 1
      )},
      slice = {@Slice(
         from = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;getHandRenderType(Lnet/minecraft/client/network/ClientPlayerEntity;)Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;"
         ),
         to = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer$HandRenderType;renderMainHand:Z"
         )
      )}
   )
   private void replaceYawRotation(MatrixStack matrices, Quaternionfc quaternion, Operation<Void> original, @Local(ordinal = 4) float i) {
      if (!NoRender.getInstance().removeCamreZalupa.getValue() && !goobaa$freecamActive()) {
         float cameraYaw = MinecraftClient.getInstance().gameRenderer.getCamera().getYaw();
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.wrapDegrees(cameraYaw - i) * 0.1F));
      }
   }

   private static boolean goobaa$freecamActive() {
      Freecam freecam = Freecam.get();
      return freecam != null && freecam.isActive();
   }

   @Inject(
      method = {"renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"},
      at = {@At("HEAD")}
   )
   private void onRenderItemPre(float tickProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, CallbackInfo ci) {
      HandShader handShader = HandShader.getInstance();
      if (handShader != null && handShader.isEnabled()) {
         new HandRenderEvent(HandRenderEvent.Phase.PRE, matrices, tickProgress).hook();
      }
   }

   @Inject(
      method = {"renderFirstPersonItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/util/math/MatrixStack;push()V",
         shift = Shift.AFTER,
         ordinal = 0
      )}
   )
   private void onRenderFirstPersonItem(
      AbstractClientPlayerEntity player,
      float tickProgress,
      float pitch,
      Hand hand,
      float swingProgress,
      ItemStack item,
      float equipProgress,
      MatrixStack matrices,
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      int light,
      CallbackInfo ci
   ) {
      Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
      RenderItemEvent event = new RenderItemEvent(matrices, hand, arm);
      event.hook();
   }

   @WrapWithCondition(
      method = {"renderFirstPersonItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;applyEquipOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V",
         ordinal = 4
      )}
   )
   private boolean cancelEquipOffsetForCustomAnim(HeldItemRenderer instance, MatrixStack matrices, Arm arm, float equipProgress) {
      SwingAnimation hands = SwingAnimation.get();
      return hands != null && hands.isEnabled() && hands.auraCheck() ? hands.swingMode.is("Disabled") : true;
   }

   @WrapOperation(
      method = {"renderFirstPersonItem"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V"
      )}
   )
   private void handAnimationHook(
      HeldItemRenderer instance,
      float swingProgress,
      MatrixStack matrices,
      int armX,
      Arm arm,
      Operation<Void> original,
      @Local(ordinal = 0,argsOnly = true) AbstractClientPlayerEntity player,
      @Local(ordinal = 0,argsOnly = true) Hand hand,
      @Local(ordinal = 3,argsOnly = true) float equipProgress,
      @Local(ordinal = 0,argsOnly = true) ItemStack item
   ) {
      if (item.getItem() instanceof CrossbowItem) {
         original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
      } else {
         HandAnimationEvent event = new HandAnimationEvent(matrices, hand, swingProgress, equipProgress, arm);
         event.hook();
         if (!event.isCancelled()) {
            original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
         }
      }
   }
}
