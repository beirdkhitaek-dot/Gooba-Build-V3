package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.module.impl.display.ClickGui;
import ru.avdeeeeeva.screen.Menu;

@Environment(EnvType.CLIENT)
@Mixin(
   value = {Keyboard.class},
   priority = 100
)
public class KeyboardMixin {
   @Shadow
   @Final
   private MinecraftClient client;

   @Inject(
      method = {"onKey"},
      at = {@At("HEAD")},
      require = 0
   )
   private void onKey(long window, int action, KeyInput input, CallbackInfo ci) {
      if (window == this.client.getWindow().getHandle()) {
         Screen screen = this.client.currentScreen;
         int key = input.key();
         if (key != -1 && key != 0 && (key < 0 || key > 7) && action == 1) {
            if (screen == null) {
               try {
                  new EventKey(key).hook();
               } catch (Throwable var9) {
               }
            } else if (!(screen instanceof Menu) && !(screen instanceof ChatScreen) && !(screen instanceof HandledScreen) && ClickGui.isGuiKey(key)) {
               ClickGui.openGui();
            }
         }
      }
   }
}
