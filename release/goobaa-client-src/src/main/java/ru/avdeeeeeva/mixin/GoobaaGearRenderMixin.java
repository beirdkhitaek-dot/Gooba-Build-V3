package ru.avdeeeeeva.mixin;

import java.util.List;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.item.ItemRenderState.Glint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.GlintFx;

@Mixin({ItemRenderer.class})
public abstract class GoobaaGearRenderMixin {
   @Inject(
      method = {"renderItem(Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;II[ILjava/util/List;Lnet/minecraft/client/render/RenderLayer;Lnet/minecraft/client/render/item/ItemRenderState$Glint;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void goobaa$emit(
      ItemDisplayContext displayContext,
      MatrixStack matrices,
      VertexConsumerProvider consumers,
      int light,
      int overlay,
      int[] tints,
      List<BakedQuad> quads,
      RenderLayer layer,
      Glint glint,
      CallbackInfo ci
   ) {
      if (GlintFx.ours(layer)) {
         GlintFx.emit(matrices, consumers, light, tints, quads, layer);
         ci.cancel();
      }
   }
}
