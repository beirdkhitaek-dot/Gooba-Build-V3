package ru.avdeeeeeva.mixin;

import net.minecraft.client.texture.Sprite;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.model.Model;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.ArmFx;
import ru.avdeeeeeva.module.impl.render.GlassFx;
import ru.avdeeeeeva.module.impl.render.XRayFx;

@Mixin({OrderedRenderCommandQueueImpl.class, BatchingRenderCommandQueue.class})
public abstract class GoobaaGlassQueueMixin {
   @Inject(
      method = {"submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$glassModel(
      Model<?> model,
      Object state,
      MatrixStack matrices,
      RenderLayer layer,
      int light,
      int overlay,
      int color,
      Sprite sprite,
      int outlineColor,
      CrumblingOverlayCommand crumbling,
      CallbackInfo ci
   ) {
      RenderCommandQueue queue = (RenderCommandQueue)this;
      if (GlassFx.takeModel(model, state, matrices, queue) || XRayFx.takeModel(model, state, matrices, queue)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"submitModelPart(Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IILnet/minecraft/client/texture/Sprite;ZZILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$glassPart(
      ModelPart part,
      MatrixStack matrices,
      RenderLayer layer,
      int light,
      int overlay,
      Sprite sprite,
      boolean sheeted,
      boolean hasGlint,
      int color,
      CrumblingOverlayCommand crumbling,
      int outlineColor,
      CallbackInfo ci
   ) {
      RenderCommandQueue queue = (RenderCommandQueue)this;
      if (GlassFx.takePart(part, matrices, queue) || XRayFx.takePart(part, matrices, queue) || ArmFx.takePart(part, matrices, queue)) {
         ci.cancel();
      }
   }
}
