package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.avdeeeeeva.manager.event_impl.FogEvent;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
@Mixin({FogRenderer.class})
public class BackGroundRendererMixin {
   @Unique
   private static final ThreadLocal<FogEvent> FOG_EVENT = new ThreadLocal<>();

   @Inject(
      method = {"applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;"},
      at = {@At("HEAD")}
   )
   private void onApplyFogHead(
      Camera camera, int fogType, RenderTickCounter tickCounter, float viewDistance, ClientWorld world, CallbackInfoReturnable<Vector4f> cir
   ) {
      FogEvent event = new FogEvent();
      event.hook();
      if (event.isCancelled()) {
         FOG_EVENT.set(event);
      } else {
         FOG_EVENT.remove();
      }
   }

   @ModifyArgs(
      method = {"applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"
      )
   )
   private void modifyFogArgs(Args args) {
      FogEvent event = FOG_EVENT.get();
      if (event != null && event.isCancelled()) {
         int color = event.getColor();
         Vector4f fogColor = (Vector4f)args.get(2);
         fogColor.set(ColorUtil.redf(color), ColorUtil.greenf(color), ColorUtil.bluef(color), ColorUtil.alphaf(color));
         float start = 2.0F;
         float end = event.getDistance();
         args.set(3, start);
         args.set(4, end);
         args.set(7, end);
         args.set(8, end);
      }
   }

   @Inject(
      method = {"applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onApplyFogReturn(
      Camera camera, int fogType, RenderTickCounter tickCounter, float viewDistance, ClientWorld world, CallbackInfoReturnable<Vector4f> cir
   ) {
      FogEvent event = FOG_EVENT.get();
      if (event != null && event.isCancelled()) {
         int color = event.getColor();
         cir.setReturnValue(new Vector4f(ColorUtil.redf(color), ColorUtil.greenf(color), ColorUtil.bluef(color), ColorUtil.alphaf(color)));
      }

      FOG_EVENT.remove();
   }
}
