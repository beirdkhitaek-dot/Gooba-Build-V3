package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.PlayerLikeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.combat.FakeTiers;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderer.class})
public class FakeTiersRendererMixin {
   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
      at = {@At("TAIL")},
      require = 0
   )
   private void fakeTiersPlayerNames(PlayerLikeEntity entity, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         FakeTiers mod = Client.get().moduleManager().get(FakeTiers.class);
         if (mod != null && mod.isEnabled() && mod.nametags.getValue() && entity != null) {
            String name = entity.getName().getString();
            if (state.playerName != null) {
               state.playerName = mod.formatPlayerText(state.playerName, name);
            }

            if (state.displayName != null) {
               state.displayName = mod.formatPlayerText(state.displayName, name);
            }
         }
      }
   }
}
