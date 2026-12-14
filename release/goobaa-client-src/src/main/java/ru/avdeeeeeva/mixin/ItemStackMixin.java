package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.combat.AutoCrystal;

@Environment(EnvType.CLIENT)
@Mixin({ItemStack.class})
public class ItemStackMixin {
   @Inject(
      method = {"getBobbingAnimationTime"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void removeCrystalBounce(CallbackInfoReturnable<Integer> cir) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         AutoCrystal autoCrystal = Client.get().moduleManager().get(AutoCrystal.class);
         if (autoCrystal != null && autoCrystal.shouldRemoveBounce()) {
            ItemStack stack = (ItemStack)(Object)this;
            if (stack.isOf(Items.END_CRYSTAL)) {
               cir.setReturnValue(0);
            }
         }
      }
   }
}
