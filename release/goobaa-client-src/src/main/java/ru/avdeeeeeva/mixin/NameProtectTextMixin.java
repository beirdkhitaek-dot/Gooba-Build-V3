package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.text.StringVisitable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.avdeeeeeva.utils.other.NameProtectText;

@Environment(EnvType.CLIENT)
@Mixin({TranslationStorage.class})
public class NameProtectTextMixin {
   @ModifyVariable(
      method = {"reorder"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private StringVisitable nameProtectReorder(StringVisitable text) {
      return NameProtectText.protect(text);
   }
}
