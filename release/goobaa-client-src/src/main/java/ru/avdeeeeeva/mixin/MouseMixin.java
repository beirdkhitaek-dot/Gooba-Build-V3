package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.event_impl.MouseReleaseEvent;
import ru.avdeeeeeva.manager.event_impl.MouseScrollEvent;
import ru.avdeeeeeva.manager.rotation.FreeLookUtil;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.player.FreeLook;
import ru.avdeeeeeva.module.impl.render.CreamyKeys;
import ru.avdeeeeeva.screen.editor.OverlayEditor;
import ru.avdeeeeeva.screen.editor.OverlayEditors;

@Environment(EnvType.CLIENT)
@Mixin({Mouse.class})
public class MouseMixin {
   @Shadow
   @Final
   private MinecraftClient client;

   @Inject(
      method = {"onMouseButton"},
      at = {@At("HEAD")}
   )
   private void onMouseButton(long window, MouseInput input, int action, CallbackInfo ci) {
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null && (action == 1 || action == 0)) {
         editor.rawMouseButton(
            this.editorMouseX(this.client.mouse.getX()),
            this.editorMouseY(this.client.mouse.getY()),
            input.button(),
            action == 1
         );
      }

      if (action == 1 && this.client.currentScreen == null || action == 1 && this.client.currentScreen instanceof ChatScreen) {
         EventKey event = new EventKey(input.getKeycode());
         event.hook();
      }

      if (action == 1 && this.client.currentScreen == null || action == 1 && this.client.currentScreen instanceof ChatScreen) {
         double mouseX = this.client.mouse.getX();
         double mouseY = this.client.mouse.getY();
         double d0 = mouseX * this.client.getWindow().getScaledWidth() / this.client.getWindow().getWidth();
         double d1 = mouseY * this.client.getWindow().getScaledHeight() / this.client.getWindow().getHeight();
         Screen screen = this.client.currentScreen;
         MousePressEvent event = new MousePressEvent(input.button(), action, input.modifiers(), screen, d0, d1);
         event.hook();
      }

      if (action == 0) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.currentScreen != null) {
            double x = mc.mouse.getX() * mc.getWindow().getScaledWidth() / mc.getWindow().getWidth();
            double y = mc.mouse.getY() * mc.getWindow().getScaledHeight() / mc.getWindow().getHeight();
            new MouseReleaseEvent(x, y, input.button(), mc.currentScreen).hook();
         }
      }
   }

   @Inject(
      method = {"onMouseScroll"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onMouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
      CreamyKeys keys = CreamyKeys.get();
      if (keys != null) {
         keys.onScroll();
      }

      if (this.client.currentScreen == null && vertical != 0.0 && Client.get() != null && Client.get().moduleManager() != null) {
         Freecam freecam = Client.get().moduleManager().get(Freecam.class);
         if (freecam != null && freecam.isActive()) {
            freecam.adjustSpeedFromScroll(vertical);
            ci.cancel();
            return;
         }

         FreeLook freeLook = FreeLook.getInstance();
         if (freeLook != null && freeLook.wantsScroll()) {
            freeLook.onScroll(vertical);
            ci.cancel();
            return;
         }
      }

      if (this.client.currentScreen == null && vertical != 0.0) {
         MouseScrollEvent event = new MouseScrollEvent(horizontal, vertical);
         event.hook();
         if (event.isCancelled()) {
            ci.cancel();
         }
      }
   }

   @Inject(
      method = {"onCursorPos"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onFreecamCursorPos(long window, double x, double y, CallbackInfo ci) {
      if (window == this.client.getWindow().getHandle()) {
         Freecam freecam = Freecam.get();
         if (freecam != null && freecam.isActive()) {
            if (this.client.currentScreen == null && this.client.mouse.isCursorLocked() && this.client.isWindowFocused()) {
               freecam.handleMousePosition(x, y);
               ci.cancel();
            } else {
               freecam.resetMouseTracking();
            }
         }
      }
   }

   @Inject(
      method = {"onCursorPos"},
      at = {@At("TAIL")}
   )
   private void onEditorCursorPos(long window, double x, double y, CallbackInfo ci) {
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null) {
         editor.rawMouseMoved(this.editorMouseX(x), this.editorMouseY(y));
      }
   }

   @Unique
   private float editorMouseX(double rawX) {
      float scaleFix = 2.0F / this.client.getWindow().getScaleFactor();
      return (float)(Mouse.scaleX(this.client.getWindow(), rawX) / scaleFix);
   }

   @Unique
   private float editorMouseY(double rawY) {
      float scaleFix = 2.0F / this.client.getWindow().getScaleFactor();
      return (float)(Mouse.scaleY(this.client.getWindow(), rawY) / scaleFix);
   }

   @Inject(
      method = {"updateMouse"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"
      )},
      locals = LocalCapture.CAPTURE_FAILHARD,
      cancellable = true
   )
   private void onLook(double timeDelta, CallbackInfo ci, double i, double j) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null && client.player != null) {
         FreeLookUtil.mouseLook(i, j);
         ci.cancel();
      }
   }
}
