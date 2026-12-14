package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class EventScreenRender extends Event {
   private DrawContext drawContext;
   private HandledScreen<?> screen;
   private int mouseX;
   private int mouseY;

   public DrawContext getDrawContext() {
      return this.drawContext;
   }

   public HandledScreen<?> getScreen() {
      return this.screen;
   }

   public int getMouseX() {
      return this.mouseX;
   }

   public int getMouseY() {
      return this.mouseY;
   }

   public EventScreenRender(DrawContext drawContext, HandledScreen<?> screen, int mouseX, int mouseY) {
      this.drawContext = drawContext;
      this.screen = screen;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
   }
}
