package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.ItemRenderState.LayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin({ItemRenderState.class})
public interface CsgoKnifeItemRenderStateAccessor {
   @Accessor("layers")
   LayerRenderState[] goobaa$csgoKnifeLayers();

   @Accessor("layerCount")
   int goobaa$csgoKnifeLayerCount();
}
