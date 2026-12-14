package ru.avdeeeeeva.module.impl.misc;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.network.packet.c2s.play.SlotChangedStateC2SPacket;
import net.minecraft.screen.CrafterScreenHandler;
import net.minecraft.client.gui.screen.ingame.CrafterScreen;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SlotGridSetting;

@ModuleInfo(
   name = "Crafter Disabler",
   desc = "Disables the crafter slots you picked as soon as you open a crafter",
   category = Category.DONUT,
   subcategory = Subcategory.TOOLS
)
@Environment(EnvType.CLIENT)
public class CrafterDisabler extends Module {
   public final BooleanSetting showSlots = new BooleanSetting(this, "Show Slot Panel", true);
   public final SlotGridSetting slots = new SlotGridSetting(this, "Disabled Slots").setVisible(this.showSlots::getValue);
   private int handlerId = -1;
   private final int[] sentAgo = new int[9];

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.player != null && mc.getNetworkHandler() != null && mc.currentScreen instanceof CrafterScreen screen) {
         CrafterScreenHandler handler = (CrafterScreenHandler)screen.getScreenHandler();
         if (handler.syncId != this.handlerId) {
            this.handlerId = handler.syncId;
            Arrays.fill(this.sentAgo, Integer.MAX_VALUE);
         }

         if (!mc.player.isSpectator() && handler.getCursorStack().isEmpty()) {
            boolean changed = false;

            for (int i = 0; i < 9; i++) {
               if (this.sentAgo[i] != Integer.MAX_VALUE) {
                  this.sentAgo[i]++;
               }

               if (this.slots.get(i) && !handler.isSlotDisabled(i) && !handler.getSlot(i).hasStack() && this.sentAgo[i] >= 10) {
                  handler.setSlotEnabled(i, false);
                  mc.getNetworkHandler().sendPacket(new SlotChangedStateC2SPacket(i, handler.syncId, false));
                  this.sentAgo[i] = 0;
                  changed = true;
               }
            }

            if (changed) {
               mc.player.playSound((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 0.4F, 0.75F);
            }
         }
      } else {
         this.handlerId = -1;
      }
   }

   @Override
   protected void onDisable() {
      this.handlerId = -1;
   }
}
