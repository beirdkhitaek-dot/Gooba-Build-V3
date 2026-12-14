package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class MouseReleaseEvent extends Event {
   private final double mouseX;
   private final double mouseY;
   private final int button;
   private final Screen screen;

   public MouseReleaseEvent(double mouseX, double mouseY, int button, Screen screen) {
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.button = button;
      this.screen = screen;
   }

   public double getMouseX() {
      return this.mouseX;
   }

   public double getMouseY() {
      return this.mouseY;
   }

   public int getButton() {
      return this.button;
   }

   public Screen getScreen() {
      return this.screen;
   }
}
