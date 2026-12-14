package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.donut.FakeRanks;
import ru.avdeeeeeva.module.impl.utils.FakePlayer;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntity.class})
public class FakeRanksNameMixin {
   @Inject(
      method = {"getName"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void goobaa$fakePlayerName(CallbackInfoReturnable<Text> cir) {
      if (FakePlayer.isFake(this)) {
         FakePlayer fake = FakePlayer.getInstance();
         if (fake != null) {
            cir.setReturnValue(Text.literal(fake.displayName()));
         }
      }
   }

   @Inject(
      method = {"getDisplayName"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void goobaa$fakeRankDisplayName(CallbackInfoReturnable<Text> cir) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (FakePlayer.isFake(this)) {
         FakePlayer fake = FakePlayer.getInstance();
         if (fake != null) {
            Text name = Text.literal(fake.displayName());
            cir.setReturnValue(fake.rank.is("None") ? name : Text.empty().append(FakeRanks.iconFor(fake.rank.getValue())).append(name));
         }
      } else if ((Object)this == mc.player && cir.getReturnValue() != null) {
         FakeRanks ranks = FakeRanks.get();
         if (ranks != null && ranks.active() && ranks.nametag.getValue()) {
            cir.setReturnValue(ranks.decorate((Text)cir.getReturnValue()));
         }
      }
   }
}
