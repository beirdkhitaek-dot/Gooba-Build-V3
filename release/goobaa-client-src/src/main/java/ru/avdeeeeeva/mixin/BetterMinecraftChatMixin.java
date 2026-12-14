package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.MutableText;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.client.gui.hud.ChatHudLine.Visible;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.BetterMinecraft;

@Environment(EnvType.CLIENT)
@Mixin({ChatHud.class})
public abstract class BetterMinecraftChatMixin {
   @Shadow
   @Final
   private List<ChatHudLine> messages;
   @Unique
   private static final Map<String, Integer> client$countMap = new ConcurrentHashMap<>();
   @Unique
   private static final Map<Visible, Long> client$lineTimestamps = new WeakHashMap<>();
   @Unique
   private static final Pattern client$stackPattern = Pattern.compile("^(.*?)(?:\\s*§7\\(x\\d+\\))+$", 32);
   @Unique
   private boolean client$isModifying = false;

   @Shadow
   protected abstract void refresh();

   @Shadow
   public abstract void addMessage(Text var1, MessageSignatureData var2, MessageIndicator var3);

   @Inject(
      method = {"addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void client$onAddMessage(Text contents, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
      if (!this.client$isModifying) {
         BetterMinecraft mod = BetterMinecraft.getInstance();
         if (mod != null && mod.isEnabled() && mod.modes.getValue("Chat") && contents != null) {
            String rawText = client$stripStack(contents.getString());
            if (!rawText.isBlank()) {
               Integer currentCount = client$countMap.get(rawText);
               if (currentCount != null) {
                  int newCount = currentCount + 1;
                  client$countMap.put(rawText, newCount);
                  if (this.messages != null) {
                     this.messages
                        .removeIf(msg -> msg != null && msg.content() != null ? client$stripStack(msg.content().getString()).equals(rawText) : false);
                  }

                  this.refresh();
                  this.client$isModifying = true;
                  MutableText stacked = contents.copy().append(Text.literal(" §7(x" + newCount + ")"));
                  this.addMessage(stacked, signature, indicator);
                  this.client$isModifying = false;
                  ci.cancel();
               } else {
                  client$countMap.put(rawText, 1);
               }
            }
         }
      }
   }

   @WrapOperation(
      method = {"forEachVisibleLine"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/hud/ChatHud$LineConsumer;accept(Lnet/minecraft/client/gui/hud/ChatHudLine$Visible;IF)V"
      )},
      require = 0
   )
   private void client$wrapLineConsumerAccept(@Coerce Object consumer, Visible line, int lineIndex, float alpha, Operation<Void> original) {
      BetterMinecraft mod = BetterMinecraft.getInstance();
      if (mod != null && mod.isEnabled() && mod.modes.getValue("Chat")) {
         long now = System.currentTimeMillis();
         long spawnTime = client$lineTimestamps.computeIfAbsent(line, k -> now);
         float duration = Math.max(10.0F, mod.animSpeed.getValue());
         float progress = Math.min(1.0F, (float)(now - spawnTime) / duration);
         float ease = 1.0F - (float)Math.pow(1.0F - progress, 3.0);
         original.call(new Object[]{consumer, line, lineIndex, alpha * ease});
      } else {
         original.call(new Object[]{consumer, line, lineIndex, alpha});
      }
   }

   @Inject(
      method = {"clear"},
      at = {@At("HEAD")},
      require = 0
   )
   private void client$onClearMessages(boolean history, CallbackInfo ci) {
      client$countMap.clear();
      client$lineTimestamps.clear();
   }

   @Unique
   private static String client$stripStack(String s) {
      if (s == null) {
         return "";
      } else {
         Matcher m = client$stackPattern.matcher(s.trim());
         return m.matches() ? m.group(1).trim() : s.trim();
      }
   }
}
