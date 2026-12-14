package ru.avdeeeeeva.mixin;

import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.util.HeldItemContext;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.module.impl.render.GearState;
import ru.avdeeeeeva.module.impl.render.GlintFx;

@Mixin({ItemModelManager.class})
public abstract class GoobaaGearModelMixin {
   @Inject(
      method = {"update"},
      at = {@At("RETURN")}
   )
   private void goobaa$gear(
      ItemRenderState renderState, ItemStack stack, ItemDisplayContext displayContext, World world, HeldItemContext heldItemContext, int seed, CallbackInfo ci
   ) {
      boolean glint = GlintFx.wears(stack, displayContext);
      ((GearState)renderState).goobaa$setGear(GlintFx.glassWears(stack, displayContext) ? (glint ? 3 : 2) : (glint ? 1 : 0));
   }
}
