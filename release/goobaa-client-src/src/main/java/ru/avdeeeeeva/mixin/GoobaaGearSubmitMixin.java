package ru.avdeeeeeva.mixin;

import java.util.List;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.client.render.item.ItemRenderState.Glint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.GlintFx;

@Mixin({BatchingRenderCommandQueue.class})
public abstract class GoobaaGearSubmitMixin {
   @Inject(
      method = {"submitItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$material(
      MatrixStack matrices,
      ItemDisplayContext displayContext,
      int light,
      int overlay,
      int outlineColors,
      int[] tintLayers,
      List<BakedQuad> quads,
      RenderLayer renderLayer,
      Glint glintType,
      CallbackInfo ci
   ) {
      if (GlintFx.itemScope != 0 && !GlintFx.ours(renderLayer) && glintType != Glint.SPECIAL) {
         RenderLayer layer = GlintFx.itemScope >= 2 ? GlintFx.glassLayer(quads, renderLayer, GlintFx.itemScope == 3) : GlintFx.itemLayer(quads, renderLayer);
         if (layer != renderLayer) {
            ((BatchingRenderCommandQueue)(Object)this).submitItem(matrices, displayContext, light, overlay, outlineColors, tintLayers, quads, layer, Glint.NONE);
            ci.cancel();
         }
      }
   }
}
