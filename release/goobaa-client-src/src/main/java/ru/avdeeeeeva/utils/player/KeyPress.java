package ru.avdeeeeeva.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class KeyPress implements IMinecraft {
   private KeyPress() {
   }

   public static void press(KeyBinding binding) {
      if (binding != null && !binding.isUnbound()) {
         KeyBinding.onKeyPressed(InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey()));
      }
   }

   public static void hotbar(int slot) {
      if (mc.player != null && slot >= 0 && slot <= 8) {
         KeyBinding binding = mc.options.hotbarKeys[slot];
         if (binding.isUnbound()) {
            mc.player.getInventory().setSelectedSlot(slot);
         } else {
            press(binding);
         }
      }
   }
}
