package ru.avdeeeeeva.module.impl.donut;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.network.packet.s2c.play.OverlayMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Silent Home Setter",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Hides the home-set message from chat and above the hotbar when you /sethome"
)
@Environment(EnvType.CLIENT)
public class SilentHomeSetter extends Module {
   public final BooleanSetting hideChat = new BooleanSetting(this, "Hide Chat", true);
   public final BooleanSetting hideActionBar = new BooleanSetting(this, "Hide Above Hotbar", true);
   public final BooleanSetting hideTitles = new BooleanSetting(this, "Hide Titles", true);
   public final BooleanSetting delhome = new BooleanSetting(this, "Also /delhome", true);
   public final BooleanSetting onlyHomeMessages = new BooleanSetting(this, "Only Home Messages", true);
   public final SliderSetting window = new SliderSetting(this, "Hide Window", 4.0F, 1.0F, 10.0F, 0.5F);
   private long hideUntil;

   @Override
   protected void onDisable() {
      this.hideUntil = 0L;
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (event.isSend()) {
         String command = null;
         if (event.getPacket() instanceof CommandExecutionC2SPacket p) {
            command = p.command();
         } else if (event.getPacket() instanceof ChatCommandSignedC2SPacket p) {
            command = p.command();
         }

         if (command != null && this.isHomeCommand(command)) {
            this.hideUntil = System.currentTimeMillis() + (long)(this.window.getValue() * 1000.0F);
         }
      } else if (System.currentTimeMillis() <= this.hideUntil) {
         Text text = null;
         boolean allowed = false;
         if (event.getPacket() instanceof GameMessageS2CPacket p) {
            text = p.content();
            allowed = p.overlay() ? this.hideActionBar.getValue() : this.hideChat.getValue();
         } else if (event.getPacket() instanceof OverlayMessageS2CPacket p) {
            text = p.text();
            allowed = this.hideActionBar.getValue();
         } else if (event.getPacket() instanceof TitleS2CPacket p) {
            text = p.text();
            allowed = this.hideTitles.getValue();
         } else if (event.getPacket() instanceof SubtitleS2CPacket p) {
            text = p.text();
            allowed = this.hideTitles.getValue();
         }

         if (text != null && allowed && (!this.onlyHomeMessages.getValue() || mentionsHome(text))) {
            event.cancel();
         }
      }
   }

   private boolean isHomeCommand(String command) {
      String first = command.trim().toLowerCase(Locale.ROOT);
      int space = first.indexOf(32);
      if (space >= 0) {
         first = first.substring(0, space);
      }

      if (first.contains(":")) {
         first = first.substring(first.indexOf(58) + 1);
      }

      return first.equals("sethome") || first.equals("createhome") || this.delhome.getValue() && (first.equals("delhome") || first.equals("deletehome"));
   }

   private static boolean mentionsHome(Text text) {
      String plain = text.getString().toLowerCase(Locale.ROOT);
      return plain.contains("home");
   }
}
