package ru.avdeeeeeva.mixin;

import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({DrawContext.class})
public interface DrawContextStateAccessor {
   @Accessor("state")
   GuiRenderState goobaa$state();
}
