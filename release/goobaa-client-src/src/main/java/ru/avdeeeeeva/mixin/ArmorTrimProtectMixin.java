package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.item.ItemStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.utils.ArmorTrimProtect;

@Environment(EnvType.CLIENT)
@Mixin({ArmorFeatureRenderer.class})
public class ArmorTrimProtectMixin {
   @Unique
   private static boolean goobaa$self;

   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V"},
      at = {@At("HEAD")}
   )
   private void goobaa$whose(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, BipedEntityRenderState state, float yaw, float pitch, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      goobaa$self = mc.player != null && state instanceof PlayerEntityRenderState player && player.id == mc.player.getId();
   }

   @ModifyVariable(
      method = {"renderArmor"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private ItemStack goobaa$noTrim(ItemStack stack) {
      return ArmorTrimProtect.wornArmor(stack, goobaa$self);
   }
}
