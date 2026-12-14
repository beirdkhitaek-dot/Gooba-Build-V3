package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.misc.CustomFOV;

@Environment(EnvType.CLIENT)
@Mixin({InGameOverlayRenderer.class})
public class CustomFOVOverlayMixin {
   private static boolean goobaa$scaled;

   private static float goobaa$overlayScale() {
      CustomFOV custom = CustomFOV.get();
      if (custom != null && custom.isEnabled()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         float aspect = mc.getWindow() != null && mc.getWindow().getFramebufferHeight() != 0
            ? (float)mc.getWindow().getFramebufferWidth() / mc.getWindow().getFramebufferHeight()
            : 1.7777778F;
         double half = Math.toRadians(Math.min(179.0F, custom.fov.getValue()) / 2.0);
         float reach = (float)(0.5 * Math.tan(half) * Math.max(1.0F, aspect));
         return Math.max(1.0F, reach * 1.15F);
      } else {
         return 1.0F;
      }
   }

   private static void goobaa$push(MatrixStack matrices) {
      float s = goobaa$overlayScale();
      goobaa$scaled = s > 1.0F;
      if (goobaa$scaled) {
         matrices.push();
         matrices.scale(s, s, 1.0F);
      }
   }

   private static void goobaa$pop(MatrixStack matrices) {
      if (goobaa$scaled) {
         matrices.pop();
         goobaa$scaled = false;
      }
   }

   @Inject(
      method = {"renderUnderwaterOverlay"},
      at = {@At("HEAD")},
      require = 0
   )
   private static void goobaa$waterHead(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
      goobaa$push(matrices);
   }

   @Inject(
      method = {"renderUnderwaterOverlay"},
      at = {@At("RETURN")},
      require = 0
   )
   private static void goobaa$waterReturn(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
      goobaa$pop(matrices);
   }

   @Inject(
      method = {"renderInWallOverlay"},
      at = {@At("HEAD")},
      require = 0
   )
   private static void goobaa$wallHead(Sprite sprite, MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
      goobaa$push(matrices);
   }

   @Inject(
      method = {"renderInWallOverlay"},
      at = {@At("RETURN")},
      require = 0
   )
   private static void goobaa$wallReturn(Sprite sprite, MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
      goobaa$pop(matrices);
   }
}
