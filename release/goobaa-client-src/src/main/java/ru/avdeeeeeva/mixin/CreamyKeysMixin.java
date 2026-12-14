package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.CreamyKeys;

@Environment(EnvType.CLIENT)
@Mixin({Keyboard.class})
public class CreamyKeysMixin {
   @Inject(
      method = {"onKey"},
      at = {@At("HEAD")},
      require = 0
   )
   private void goobaa$keySound(long window, int action, KeyInput input, CallbackInfo ci) {
      CreamyKeys keys = CreamyKeys.get();
      if (keys != null) {
         keys.onKey(input.key(), input.scancode(), action);
      }
   }
}
