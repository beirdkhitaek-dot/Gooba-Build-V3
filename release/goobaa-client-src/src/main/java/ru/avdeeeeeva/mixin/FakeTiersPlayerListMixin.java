package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.combat.FakeTiers;
import ru.avdeeeeeva.module.impl.donut.FakeScoreboard;

@Environment(EnvType.CLIENT)
@Mixin(
   value = {PlayerListHud.class},
   priority = 999
)
public class FakeTiersPlayerListMixin {
   @Unique
   private Text goobaa$realFooter;

   @Inject(
      method = {"getPlayerName"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void fakeTiersTabName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         FakeTiers mod = Client.get().moduleManager().get(FakeTiers.class);
         if (mod != null && mod.isEnabled() && mod.tablist.getValue() && entry != null) {
            Text original = (Text)cir.getReturnValue();
            if (original != null) {
               cir.setReturnValue(mod.formatPlayerText(original, entry));
            }
         }
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("HEAD")},
      require = 0
   )
   private void fakeStatsFooterHead(DrawContext context, int scaledWindowWidth, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
      PlayerListHud self = (PlayerListHud)(Object)this;
      this.goobaa$realFooter = null;
      if (self.footer != null && Client.get() != null && Client.get().moduleManager() != null) {
         FakeScoreboard stats = Client.get().moduleManager().get(FakeScoreboard.class);
         if (stats != null && stats.isEnabled() && stats.tabMoney.getValue()) {
            this.goobaa$realFooter = self.footer;
            self.footer = stats.blackBars(self.footer);
         }
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("RETURN")},
      require = 0
   )
   private void fakeStatsFooterReturn(DrawContext context, int scaledWindowWidth, Scoreboard scoreboard, ScoreboardObjective objective, CallbackInfo ci) {
      if (this.goobaa$realFooter != null) {
         ((PlayerListHud)(Object)this).footer = this.goobaa$realFooter;
         this.goobaa$realFooter = null;
      }
   }

   @Inject(
      method = {"getPlayerName"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void fakeStatsTabMoney(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (entry != null
         && mc.player != null
         && mc.player.getUuid().equals(entry.getProfile().id())
         && Client.get() != null
         && Client.get().moduleManager() != null) {
         FakeScoreboard stats = Client.get().moduleManager().get(FakeScoreboard.class);
         if (stats != null && stats.isEnabled() && stats.tabMoney.getValue()) {
            Text original = (Text)cir.getReturnValue();
            if (original != null) {
               cir.setReturnValue(stats.tabText(original));
            }
         }
      }
   }
}
