package ru.avdeeeeeva.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({KeyBinding.class})
public interface GoobaaKeyAccessor {
   @Accessor("pressed")
   boolean goobaa$pressed();

   @Accessor("pressed")
   void goobaa$setPressed(boolean var1);
}
