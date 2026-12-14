package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.misc.NoInvLeak;

@Environment(EnvType.CLIENT)
@Mixin({DrawContext.class})
public class NoInvLeakMixin {
   private static boolean isActive() {
      NoInvLeak mod = NoInvLeak.get();
      return mod != null && mod.isEnabled();
   }

   private static ItemStack totem() {
      return new ItemStack(Items.TOTEM_OF_UNDYING);
   }

   @ModifyVariable(
      method = {"drawItem(Lnet/minecraft/item/ItemStack;II)V"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private ItemStack noInvLeak_2arg(ItemStack stack) {
      return isActive() && stack != null && !stack.isEmpty() ? totem() : stack;
   }

   @ModifyVariable(
      method = {"drawItem(Lnet/minecraft/item/ItemStack;III)V"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private ItemStack noInvLeak_3arg(ItemStack stack) {
      return isActive() && stack != null && !stack.isEmpty() ? totem() : stack;
   }

   @ModifyVariable(
      method = {"drawItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;III)V"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0,
      require = 0
   )
   private ItemStack noInvLeak_entity3(ItemStack stack) {
      return isActive() && stack != null && !stack.isEmpty() ? totem() : stack;
   }

   @Inject(
      method = {"drawStackOverlay(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;II)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void noInvLeak_cancelOverlay(TextRenderer tr, ItemStack stack, int x, int y, CallbackInfo ci) {
      if (isActive() && stack != null && !stack.isEmpty()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"drawStackOverlay(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void noInvLeak_cancelOverlayStr(TextRenderer tr, ItemStack stack, int x, int y, String label, CallbackInfo ci) {
      if (isActive() && stack != null && !stack.isEmpty()) {
         ci.cancel();
      }
   }
}
