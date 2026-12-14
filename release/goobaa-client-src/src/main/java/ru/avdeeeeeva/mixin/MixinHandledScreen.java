package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.donut.AutoSell;
import ru.avdeeeeeva.utils.player.FocusedSlotAccess;

@Environment(EnvType.CLIENT)
@Mixin({HandledScreen.class})
public abstract class MixinHandledScreen<T extends ScreenHandler> extends Screen implements FocusedSlotAccess {
   @Shadow
   @Final
   protected T handler;
   @Shadow
   @Nullable
   protected Slot focusedSlot;
   private long time = 0L;

   @Shadow
   protected abstract void onMouseClick(Slot var1, int var2, int var3, SlotActionType var4);

   protected MixinHandledScreen(Text title) {
      super(title);
   }

   @Override
   public Slot goobaa$getFocusedSlot() {
      return this.focusedSlot;
   }

   @Inject(
      method = {"keyPressed"},
      at = {@At("HEAD")},
      require = 0
   )
   private void goobaa$autoSellEscape(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
      if (this.client != null
         && this.client.player != null
         && input.key() == 256
         && Client.get() != null
         && Client.get().moduleManager() != null) {
         AutoSell autoSell = Client.get().moduleManager().get(AutoSell.class);
         if (autoSell != null && autoSell.isEnabled()) {
            autoSell.setEnabled(false);
         }
      }
   }
}
