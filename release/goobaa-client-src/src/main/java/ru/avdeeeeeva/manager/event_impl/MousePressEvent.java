package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class MousePressEvent extends Event {
   private final int button;
   private final int action;
   private final int modifiers;
   private final Screen screen;
   private double mouseX;
   private double mouseY;

   public MousePressEvent(int button, int action, int modifiers, Screen screen, double mouseX, double mouseY) {
      this.button = button;
      this.action = action;
      this.modifiers = modifiers;
      this.screen = screen;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
   }

   public int getKey() {
      return this.button;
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

   public int getAction() {
      return this.action;
   }

   public int getModifiers() {
      return this.modifiers;
   }

   public Screen getScreen() {
      return this.screen;
   }
}
