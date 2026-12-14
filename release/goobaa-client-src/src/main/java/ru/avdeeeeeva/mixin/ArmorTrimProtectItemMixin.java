package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.util.HeldItemContext;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.avdeeeeeva.module.impl.utils.ArmorTrimProtect;

@Environment(EnvType.CLIENT)
@Mixin({ItemModelManager.class})
public class ArmorTrimProtectItemMixin {
   @ModifyVariable(
      method = {"update"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private ItemStack goobaa$noTrim(ItemStack stack, ItemRenderState state, ItemStack original, ItemDisplayContext context, World world, HeldItemContext holder, int seed) {
      if (!ArmorTrimProtect.hasTrim(stack)) {
         return stack;
      } else {
         MinecraftClient mc = MinecraftClient.getInstance();
         boolean self = holder == null || holder.getEntity() == null || holder.getEntity() == mc.player;
         return ArmorTrimProtect.item(stack, self);
      }
   }
}
