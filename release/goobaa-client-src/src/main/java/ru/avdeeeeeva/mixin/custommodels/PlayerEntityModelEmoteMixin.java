package ru.avdeeeeeva.mixin.custommodels;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.cosmetic.Emote;
import ru.avdeeeeeva.cosmetic.WingFlight;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityModel.class})
public class PlayerEntityModelEmoteMixin {
   @Inject(
      method = {"setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V"},
      at = {@At("TAIL")}
   )
   private void goobaa$emotePose(PlayerEntityRenderState state, CallbackInfo ci) {
      Emote.applyTo((PlayerEntityModel)(Object)this, state);
      WingFlight.applyPose((PlayerEntityModel)(Object)this, state);
   }
}
