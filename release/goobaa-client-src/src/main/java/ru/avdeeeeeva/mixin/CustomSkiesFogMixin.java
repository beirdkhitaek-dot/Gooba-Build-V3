package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.avdeeeeeva.module.impl.render.WorldLook;

@Environment(EnvType.CLIENT)
@Mixin({FogRenderer.class})
public class CustomSkiesFogMixin {
   @ModifyVariable(
      method = {"applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private Vector4f customSkiesFogColor(Vector4f original) {
      return WorldLook.fogColor(original);
   }
}
