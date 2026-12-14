package ru.avdeeeeeva.mixin.custommodels;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.cosmetic.Emote;
import ru.avdeeeeeva.module.impl.cosmetics.Emotes;
import ru.avdeeeeeva.module.impl.render.CustomModels;
import ru.avdeeeeeva.utils.render.custommodels.ICustomPlayerModelState;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderer.class})
public class PlayerEntityRendererCustomModelsMixin<AvatarlikeEntity extends PlayerLikeEntity & ClientPlayerLikeEntity> {
   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void goobaa$updateCustomModelState(AvatarlikeEntity player, PlayerEntityRenderState state, float tickProgress, CallbackInfo ci) {
      CustomModels customModels = Client.get().moduleManager().get(CustomModels.class);
      boolean enabled = customModels != null && customModels.shouldApplyTo(player);
      ((ICustomPlayerModelState)state).goobaa$setCustomModel(enabled, enabled ? customModels.getModelName() : "");
      Emotes emotes = Emotes.getInstance();
      if (emotes != null && player == MinecraftClient.getInstance().player) {
         emotes.applyTo((ICustomPlayerModelState)state);
         if (emotes.activeName() != null) {
            Emote.hideItems(state);
         }
      }
   }
}
