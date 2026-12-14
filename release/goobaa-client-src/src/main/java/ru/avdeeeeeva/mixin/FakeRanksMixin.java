package ru.avdeeeeeva.mixin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.donut.FakeRanks;

@Environment(EnvType.CLIENT)
@Mixin(
   value = {PlayerListHud.class},
   priority = 1001
)
public class FakeRanksMixin {
   @Inject(
      method = {"getPlayerName"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void goobaa$fakeRankName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
      FakeRanks ranks = FakeRanks.get();
      if (ranks != null && ranks.active() && ranks.tab.getValue() && ranks.isSelf(entry) && cir.getReturnValue() != null) {
         cir.setReturnValue(ranks.decorate((Text)cir.getReturnValue()));
      }
   }

   @Inject(
      method = {"collectPlayerEntries"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void goobaa$fakeRankOrder(CallbackInfoReturnable<List<PlayerListEntry>> cir) {
      FakeRanks ranks = FakeRanks.get();
      if (ranks != null && ranks.active() && ranks.tab.getValue() && cir.getReturnValue() != null) {
         List<PlayerListEntry> entries = new ArrayList<>((Collection<? extends PlayerListEntry>)cir.getReturnValue());
         ranks.reorder(entries);
         cir.setReturnValue(entries);
      }
   }
}
