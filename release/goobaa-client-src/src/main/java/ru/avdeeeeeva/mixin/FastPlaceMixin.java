package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.misc.FastPlace;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public class FastPlaceMixin {
   @ModifyConstant(
      method = {"doItemUse"},
      constant = {@Constant(
         intValue = 4
      )}
   )
   private int modifyPlaceCooldown(int original) {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         FastPlace fp = Client.get().moduleManager().get(FastPlace.class);
         MinecraftClient client = (MinecraftClient)(Object)this;
         if (fp != null && fp.isEnabled() && client.player != null) {
            int main = fp.getItemUseCooldown(client.player.getMainHandStack());
            if (main < original) {
               return main;
            } else {
               int off = fp.getItemUseCooldown(client.player.getOffHandStack());
               return off < original ? off : original;
            }
         } else {
            return original;
         }
      } else {
         return original;
      }
   }
}
