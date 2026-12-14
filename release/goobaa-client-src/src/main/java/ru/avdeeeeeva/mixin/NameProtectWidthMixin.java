package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextHandler;
import net.minecraft.text.StringVisitable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.avdeeeeeva.utils.other.NameProtectText;

@Environment(EnvType.CLIENT)
@Mixin({TextHandler.class})
public class NameProtectWidthMixin {
   @ModifyVariable(
      method = {"getWidth(Lnet/minecraft/text/StringVisitable;)F"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private StringVisitable nameProtectWidth(StringVisitable text) {
      return NameProtectText.protect(text);
   }
}
