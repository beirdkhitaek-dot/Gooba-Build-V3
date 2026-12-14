package ru.avdeeeeeva.mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ModelPart.class})
public interface GoobaaModelPartAccessor {
   @Accessor("cuboids")
   List<Cuboid> goobaa$cuboids();

   @Accessor("children")
   Map<String, ModelPart> goobaa$children();
}
