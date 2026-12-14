package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import ru.avdeeeeeva.manager.events.CancellableEvent;

@Environment(EnvType.CLIENT)
public class ScreenCloseEvent extends CancellableEvent {
   private Screen screen;
   private int windowId;

   public Screen getScreen() {
      return this.screen;
   }

   public int getWindowId() {
      return this.windowId;
   }

   public ScreenCloseEvent(Screen screen, int windowId) {
      this.screen = screen;
      this.windowId = windowId;
   }
}
