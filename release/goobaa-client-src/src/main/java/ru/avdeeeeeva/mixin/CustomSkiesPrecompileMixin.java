package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.ShaderLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.utils.render.customsky.CustomSkyRenderer;

@Environment(EnvType.CLIENT)
@Mixin({ShaderLoader.class})
public class CustomSkiesPrecompileMixin {
   @Inject(
      method = {"apply(Lnet/minecraft/client/gl/ShaderLoader$Definitions;Lnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)V"},
      at = {@At("TAIL")},
      require = 0
   )
   private void customSkiesPrecompile(CallbackInfo ci) {
      CustomSkyRenderer.precompileAll();
   }
}
