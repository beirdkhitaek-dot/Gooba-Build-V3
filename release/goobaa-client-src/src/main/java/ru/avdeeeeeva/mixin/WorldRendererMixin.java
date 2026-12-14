package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.util.memory.ObjectAllocator;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.gl.PostEffectProcessor.FramebufferSet;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.module.impl.render.AtmosphereFx;
import ru.avdeeeeeva.module.impl.render.NoRender;
import ru.avdeeeeeva.module.impl.render.ShaderEsp;
import ru.avdeeeeeva.module.impl.render.ShaderSky;
import ru.avdeeeeeva.module.impl.render.WorldLook;

@Environment(EnvType.CLIENT)
@Mixin({WorldRenderer.class})
public class WorldRendererMixin {
   @Shadow
   @Nullable
   private Framebuffer entityOutlineFramebuffer;
   @Shadow
   @Final
   private DefaultFramebufferSet framebufferSet;
   @Shadow
   @Final
   private WorldRenderState worldRenderState;

   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void customSkiesCaptureMatrices(
      ObjectAllocator allocator,
      RenderTickCounter tickCounter,
      boolean renderBlockOutline,
      Camera camera,
      Matrix4f positionMatrix,
      Matrix4f basicProjectionMatrix,
      Matrix4f projectionMatrix,
      GpuBufferSlice fogBuffer,
      Vector4f fogColor,
      boolean renderSky,
      CallbackInfo ci
   ) {
      ShaderSky.captureMatrices(positionMatrix, basicProjectionMatrix);
      AtmosphereFx.capture(positionMatrix, basicProjectionMatrix, camera.getCameraPos());
      WorldLook.frame(renderBlockOutline);
   }

   @Inject(
      method = {"renderLateDebug"},
      at = {@At("HEAD")}
   )
   private void goobaa$finishWorld(FrameGraphBuilder frameGraphBuilder, CameraRenderState cameraRenderState, GpuBufferSlice fogBuffer, Matrix4f matrix, CallbackInfo ci) {
      FramePass framePass = frameGraphBuilder.createPass("goobaa_world_finish");
      this.framebufferSet.mainFramebuffer = framePass.transfer(this.framebufferSet.mainFramebuffer);
      WorldRenderState state = this.worldRenderState;
      framePass.setRenderer(() -> WorldLook.finishWorld(fogBuffer, state));
   }

   @Inject(
      method = {"renderSky"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void skyShaderBackground(FrameGraphBuilder frameGraphBuilder, Camera camera, GpuBufferSlice fogBuffer, CallbackInfo ci) {
      ShaderSky shaderSky = ShaderSky.getInstance();
      if (shaderSky != null && shaderSky.shouldRender() && shaderSky.isOpaque()) {
         this.addShaderSkyPass(frameGraphBuilder, fogBuffer, shaderSky);
         ci.cancel();
      } else if ((shaderSky == null || !shaderSky.shouldRender()) && AtmosphereFx.ownSky()) {
         this.addAtmosphereSkyPass(frameGraphBuilder, false);
         ci.cancel();
      }
   }

   @Inject(
      method = {"renderSky"},
      at = {@At("TAIL")},
      require = 0
   )
   private void atmosphereSkyOverlay(FrameGraphBuilder frameGraphBuilder, Camera camera, GpuBufferSlice fogBuffer, CallbackInfo ci) {
      ShaderSky shaderSky = ShaderSky.getInstance();
      if ((shaderSky == null || !shaderSky.shouldRender()) && AtmosphereFx.skyOverlay()) {
         this.addAtmosphereSkyPass(frameGraphBuilder, true);
      }
   }

   private void addAtmosphereSkyPass(FrameGraphBuilder frameGraphBuilder, boolean overlay) {
      FramePass framePass = frameGraphBuilder.createPass("client_atmosphere_sky");
      this.framebufferSet.mainFramebuffer = framePass.transfer(this.framebufferSet.mainFramebuffer);
      framePass.setRenderer(() -> AtmosphereFx.drawSky(overlay));
   }

   @Inject(
      method = {"renderSky"},
      at = {@At("TAIL")},
      require = 0
   )
   private void skyShaderBlend(FrameGraphBuilder frameGraphBuilder, Camera camera, GpuBufferSlice fogBuffer, CallbackInfo ci) {
      ShaderSky shaderSky = ShaderSky.getInstance();
      if (shaderSky != null && shaderSky.shouldRender() && !shaderSky.isOpaque()) {
         this.addShaderSkyPass(frameGraphBuilder, fogBuffer, shaderSky);
      }
   }

   private void addShaderSkyPass(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice fogBuffer, ShaderSky shaderSky) {
      FramePass framePass = frameGraphBuilder.createPass("client_shader_sky_background");
      this.framebufferSet.mainFramebuffer = framePass.transfer(this.framebufferSet.mainFramebuffer);
      framePass.setRenderer(() -> {
         RenderSystem.setShaderFog(fogBuffer);
         shaderSky.var49();
      });
   }

   @Inject(
      method = {"renderClouds"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void skyShaderCancelClouds(FrameGraphBuilder frameGraphBuilder, CloudRenderMode mode, Vec3d cameraPos, long l, float f, int i, float g, CallbackInfo ci) {
      ShaderSky shaderSky = ShaderSky.getInstance();
      if (shaderSky != null && shaderSky.shouldRender() && shaderSky.fadeLevel() > 0.5F) {
         ci.cancel();
      } else if (AtmosphereFx.hidesClouds()) {
         ci.cancel();
      }
   }

   @WrapOperation(
      method = {"render"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gl/PostEffectProcessor;render(Lnet/minecraft/client/render/FrameGraphBuilder;IILnet/minecraft/client/gl/PostEffectProcessor$FramebufferSet;)V",
         ordinal = 0
      )}
   )
   private void preserveEntityMask(PostEffectProcessor processor, FrameGraphBuilder graph, int width, int height, FramebufferSet targets, Operation<Void> original) {
      ShaderEsp esp = ShaderEsp.getInstance();
      if (esp == null || !esp.isEnabled() || ShaderEsp.getAllTargets().isEmpty()) {
         original.call(new Object[]{processor, graph, width, height, targets});
      }
   }

   @Inject(
      method = {"drawEntityOutlinesFramebuffer"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void espCancelOutlineDraw(CallbackInfo ci) {
      ShaderEsp esp = ShaderEsp.getInstance();
      if (esp != null && esp.isEnabled() && !ShaderEsp.getAllTargets().isEmpty()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("RETURN")}
   )
   private void publishWorldRenderEvent(
      ObjectAllocator allocator,
      RenderTickCounter tickCounter,
      boolean renderBlockOutline,
      Camera camera,
      Matrix4f positionMatrix,
      Matrix4f basicProjectionMatrix,
      Matrix4f projectionMatrix,
      GpuBufferSlice fogBuffer,
      Vector4f fogColor,
      boolean renderSky,
      CallbackInfo ci
   ) {
      MatrixStack stack = new MatrixStack();
      Matrix4f basePositionMatrix = new Matrix4f(positionMatrix);
      stack.multiplyPositionMatrix(new Matrix4f(basePositionMatrix));
      new EventRender3D(stack, tickCounter.getTickProgress(true)).hook();
      ShaderEsp.getInstance().customFboReference = this.entityOutlineFramebuffer;
      if (ShaderEsp.getInstance().isEnabled()) {
         ShaderEsp.getInstance().onRender3D();
      }
   }

   @Inject(
      method = {"hasBlindnessOrDarkness"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onHasBlindnessOrDarkness(Camera camera, CallbackInfoReturnable<Boolean> cir) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.isEnabled() && camera.getFocusedEntity() instanceof LivingEntity livingEntity) {
         boolean hasBlindness = livingEntity.hasStatusEffect(StatusEffects.BLINDNESS);
         boolean hasDarkness = livingEntity.hasStatusEffect(StatusEffects.DARKNESS);
         if (noRender.ignoreZalupa.getValue() && hasBlindness && !hasDarkness) {
            cir.setReturnValue(false);
         }

         if (noRender.ignoreZalupa.getValue() && hasDarkness && !hasBlindness) {
            cir.setReturnValue(false);
         }

         if (noRender.ignoreZalupa.getValue()) {
            cir.setReturnValue(false);
         }
      }
   }
}
