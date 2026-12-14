package ru.avdeeeeeva.manager.event_impl;

import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.events.Event;

@Environment(EnvType.CLIENT)
public class TextFactoryEvent extends Event {
   private String text;

   public void replaceText(String protect, String replaced) {
      if (this.text != null && !this.text.isEmpty() && protect != null && !protect.isEmpty() && this.text.toLowerCase().contains(protect.toLowerCase())) {
         this.text = this.text.replaceAll("(?ui)" + Pattern.quote(protect), replaced);
      }
   }

   public void replaceRegex(String regex, String replaced) {
      if (this.text != null && !this.text.isEmpty()) {
         this.text = this.text.replaceAll(regex, replaced);
      }
   }

   public void setText(String text) {
      this.text = text;
   }

   public String getText() {
      return this.text;
   }

   public TextFactoryEvent(String text) {
      this.text = text;
   }
}
