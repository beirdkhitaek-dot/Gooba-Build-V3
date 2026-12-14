package ru.avdeeeeeva.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.goobaa.port.GModule;
import ru.avdeeeeeva.module.impl.donut.AutoAreaDigger;
import ru.avdeeeeeva.module.impl.donut.TunnelBaseFinder;
import ru.avdeeeeeva.module.impl.render.AtmosphereFx;
import ru.avdeeeeeva.module.impl.render.inspect.KnifeFire;

@Mixin({GameRenderer.class})
public class GoobaaFrameMixin {
   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void goobaa$frame(CallbackInfo ci) {
      if (MinecraftClient.getInstance().player != null) {
         GModule.frame();
      }

      TunnelBaseFinder.frame();
      AutoAreaDigger.frame();
   }

   @Inject(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderFog(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"
      )}
   )
   private void goobaa$afterHands(CallbackInfo ci) {
      KnifeFire.flushKnives();
      AtmosphereFx.finish();
   }
}
