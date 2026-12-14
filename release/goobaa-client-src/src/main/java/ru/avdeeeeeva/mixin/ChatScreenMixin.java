package ru.avdeeeeeva.mixin;

import java.util.Collections;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.command.impl.CfgCommand;

@Environment(EnvType.CLIENT)
@Mixin({ChatScreen.class})
public class ChatScreenMixin {
   @Shadow
   protected TextFieldWidget chatField;
   @Unique
   private List<String> goobaa$suggestions = Collections.emptyList();
   @Unique
   private int goobaa$selected = 0;
   @Unique
   private int goobaa$boxX;
   @Unique
   private int goobaa$boxY;
   @Unique
   private int goobaa$boxW;
   @Unique
   private int goobaa$boxCount;
   @Unique
   private static final int GOOBAA_LINE_H = 12;

   @Inject(
      method = {"sendMessage"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void interceptMessage(String message, boolean addToHistory, CallbackInfo ci) {
      if (!message.isEmpty()) {
         char prefix = Client.get().commandManager().getPrefix();
         if (message.charAt(0) == prefix) {
            ci.cancel();
            Client.get().commandManager().handleMessage(message);
         }
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("TAIL")}
   )
   private void goobaa$renderSuggestions(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      this.goobaa$boxCount = 0;
      String text = this.chatField.getText();
      char prefix = Client.get().commandManager().getPrefix();
      if (!text.isEmpty() && text.charAt(0) == prefix) {
         this.goobaa$suggestions = Client.get().commandManager().getSuggestions(text);
         if (!this.goobaa$suggestions.isEmpty()) {
            if (this.goobaa$selected >= this.goobaa$suggestions.size()) {
               this.goobaa$selected = 0;
            }

            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            int count = Math.min(this.goobaa$suggestions.size(), 10);
            int width = 0;

            for (int i = 0; i < count; i++) {
               width = Math.max(width, tr.getWidth(this.goobaa$suggestions.get(i)));
            }

            width += 6;
            int boxH = count * 12;
            int x = this.chatField.getX() - 2;
            int y = this.chatField.getY() - boxH - 1;
            this.goobaa$boxX = x;
            this.goobaa$boxY = y;
            this.goobaa$boxW = width;
            this.goobaa$boxCount = count;
            context.fill(x, y, x + width, y + boxH, -436207616);
            context.fill(x, y, x + width, y + 1, 1090519039);

            for (int i = 0; i < count; i++) {
               int ly = y + i * 12;
               boolean sel = i == this.goobaa$selected;
               if (sel) {
                  context.fill(x, ly, x + width, ly + 12, 1442840575);
               }

               context.drawText(tr, this.goobaa$suggestions.get(i), x + 3, ly + 2, sel ? -171 : -4473925, false);
            }
         }
      } else {
         this.goobaa$suggestions = Collections.emptyList();
      }
   }

   @Inject(
      method = {"keyPressed"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$keyPressed(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
      if (CfgCommand.isListening() && input.getKeycode() == 86 && (input.modifiers() & 2) != 0) {
         CfgCommand.consumeClipboard();
         cir.setReturnValue(true);
      } else if (!this.goobaa$suggestions.isEmpty()) {
         int n = this.goobaa$suggestions.size();
         switch (input.getKeycode()) {
            case 258:
               this.goobaa$apply(this.goobaa$suggestions.get(Math.min(this.goobaa$selected, n - 1)));
               cir.setReturnValue(true);
               break;
            case 264:
               this.goobaa$selected = (this.goobaa$selected + 1) % n;
               cir.setReturnValue(true);
               break;
            case 265:
               this.goobaa$selected = (this.goobaa$selected - 1 + n) % n;
               cir.setReturnValue(true);
         }
      }
   }

   @Inject(
      method = {"mouseClicked"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void goobaa$mouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
      int button = click.button();
      double mouseX = click.x();
      double mouseY = click.y();
      if (!this.goobaa$suggestions.isEmpty()
         && this.goobaa$boxCount != 0
         && button == 0
         && mouseX >= this.goobaa$boxX
         && mouseX <= this.goobaa$boxX + this.goobaa$boxW
         && mouseY >= this.goobaa$boxY
         && mouseY <= this.goobaa$boxY + this.goobaa$boxCount * 12) {
         int idx = (int)((mouseY - this.goobaa$boxY) / 12.0);
         if (idx >= 0 && idx < this.goobaa$boxCount && idx < this.goobaa$suggestions.size()) {
            this.goobaa$apply(this.goobaa$suggestions.get(idx));
            cir.setReturnValue(true);
         }
      }
   }

   @Unique
   private void goobaa$apply(String suggestion) {
      this.chatField.setText(suggestion);
      this.chatField.setCursorToEnd(false);
      this.goobaa$selected = 0;
   }
}
