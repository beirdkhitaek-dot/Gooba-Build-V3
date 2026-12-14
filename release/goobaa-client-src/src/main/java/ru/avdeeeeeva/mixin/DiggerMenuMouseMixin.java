package ru.avdeeeeeva.mixin;

import net.minecraft.client.util.Window;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.screen.Menu;

@Mixin(
   value = {Mouse.class},
   priority = 1500
)
public abstract class DiggerMenuMouseMixin {
   @Inject(
      method = {"onMouseButton"},
      at = {@At("HEAD")},
      cancellable = true,
      order = 100
   )
   private void goobaa$diggerButton(long window, MouseInput input, int action, CallbackInfo ci) {
      MinecraftClient client = MinecraftClient.getInstance();
      Window gameWindow = client.getWindow();
      if (window == gameWindow.getHandle()
         && action == 1
         && input.button() == 0
         && client.currentScreen instanceof Menu menu
         && client.getOverlay() == null
         && menu.clickDiggerButton(client.mouse.getScaledX(gameWindow), client.mouse.getScaledY(gameWindow))) {
         ci.cancel();
      }
   }
}
