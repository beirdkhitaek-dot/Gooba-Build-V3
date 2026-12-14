package ru.avdeeeeeva.manager.event_impl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class EventDisplay extends Event {
   private DrawContext drawContext;
   private float partialTicks;

   public DrawContext getDrawContext() {
      return this.drawContext;
   }

   public float getPartialTicks() {
      return this.partialTicks;
   }

   public EventDisplay(DrawContext drawContext, float partialTicks) {
      this.drawContext = drawContext;
      this.partialTicks = partialTicks;
   }
}
