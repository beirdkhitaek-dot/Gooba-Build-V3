package ru.avdeeeeeva.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.screen.slot.Slot;

@Environment(EnvType.CLIENT)
public interface FocusedSlotAccess {
   Slot goobaa$getFocusedSlot();
}
