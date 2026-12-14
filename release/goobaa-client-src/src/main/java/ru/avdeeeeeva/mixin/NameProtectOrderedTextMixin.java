package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Language;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.utils.other.NameProtectText;

@Environment(EnvType.CLIENT)
@Mixin({MutableText.class})
public class NameProtectOrderedTextMixin {
   @Inject(
      method = {"asOrderedText"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void nameProtectUncached(CallbackInfoReturnable<OrderedText> cir) {
      if (NameProtectText.needsProtect((MutableText)(Object)this)) {
         cir.setReturnValue(Language.getInstance().reorder((MutableText)(Object)this));
      }
   }
}
