package ru.avdeeeeeva.mixin;

import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.item.ItemStack;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.model.Model;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.client.render.entity.equipment.EquipmentModel.LayerType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.GlintFx;

@Mixin({EquipmentRenderer.class})
public abstract class GoobaaGearArmorMixin {
   private static final String RENDER = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V";

   @Inject(
      method = {"render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V"},
      at = {@At("HEAD")}
   )
   private <S> void goobaa$scope(
      LayerType layerType,
      RegistryKey<EquipmentAsset> assetKey,
      Model<? super S> model,
      S state,
      ItemStack stack,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      Identifier textureId,
      int outlineColor,
      int initialOrder,
      CallbackInfo ci
   ) {
      GlintFx.armorScope = GlintFx.armorWears(stack);
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V"},
      at = {@At("RETURN")}
   )
   private <S> void goobaa$scopeEnd(
      LayerType layerType,
      RegistryKey<EquipmentAsset> assetKey,
      Model<? super S> model,
      S state,
      ItemStack stack,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      Identifier textureId,
      int outlineColor,
      int initialOrder,
      CallbackInfo ci
   ) {
      GlintFx.armorScope = false;
   }

   @Redirect(
      method = {"render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/RenderLayers;armorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"
      )
   )
   private RenderLayer goobaa$layer(Identifier texture) {
      return GlintFx.armorScope ? GlintFx.armorLayer(texture) : RenderLayers.armorCutoutNoCull(texture);
   }

   @Redirect(
      method = {"render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/item/ItemStack;hasGlint()Z"
      )
   )
   private boolean goobaa$noFoil(ItemStack stack) {
      return !GlintFx.armorScope && stack.hasGlint();
   }
}
