package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.combat.FakeTiers;

@Environment(EnvType.CLIENT)
@Mixin(
   value = {ChatHud.class},
   priority = 999
)
public class FakeTiersChatHudMixin {
   @ModifyVariable(
      method = {"addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private Text fakeTiersChat(Text message) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         FakeTiers mod = Client.get().moduleManager().get(FakeTiers.class);
         return mod == null ? message : mod.formatChatText(message);
      } else {
         return message;
      }
   }
}
