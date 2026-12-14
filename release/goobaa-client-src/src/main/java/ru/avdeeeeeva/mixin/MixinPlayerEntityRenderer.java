package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.cosmetic.CosmeticFeatureRenderer;
import ru.avdeeeeeva.cosmetic.GoobaaPet;
import ru.avdeeeeeva.module.impl.render.CustomModels;
import ru.avdeeeeeva.module.impl.render.NameTag;
import ru.avdeeeeeva.utils.render.ChinaHatFeatureRenderer;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderer.class})
public class MixinPlayerEntityRenderer {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void onInit(Context ctx, boolean slim, CallbackInfo ci) {
      PlayerEntityRenderer renderer = (PlayerEntityRenderer)(Object)this;
      renderer.addFeature(new ChinaHatFeatureRenderer(renderer));
      renderer.addFeature(new CosmeticFeatureRenderer(renderer));
   }

   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void onUpdateRenderState(PlayerLikeEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
      if (GoobaaPet.petForPreview(CustomModels.previewModel) != null) {
         state.rightHandItemState.clear();
         state.leftHandItemState.clear();
         state.rightHandItem = ItemStack.EMPTY;
         state.leftHandItem = ItemStack.EMPTY;
         state.equippedHeadStack = ItemStack.EMPTY;
         state.equippedChestStack = ItemStack.EMPTY;
         state.equippedLegsStack = ItemStack.EMPTY;
         state.equippedFeetStack = ItemStack.EMPTY;
         state.headItemRenderState.clear();
         state.capeVisible = false;
         state.playerName = null;
         state.displayName = null;
      } else {
         NameTag esp = NameTag.get();
         if (esp != null
            && esp.isEnabled()
            && esp.player.getValue()
            && (!(esp.ignoreNaked.getValue() && player instanceof PlayerEntity p) || NameTag.hasArmor(p))) {
            state.playerName = null;
            state.displayName = null;
         }
      }
   }
}
