package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.item.ItemStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.HandRenderEvent;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.WaterMark;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.render.HandShader;
import ru.avdeeeeeva.module.impl.render.NoRender;
import ru.avdeeeeeva.module.impl.render.inspect.KnifeFire;
import ru.avdeeeeeva.module.impl.render.inspect.KnifeSmokeAccess;
import ru.avdeeeeeva.screen.Menu;
import ru.avdeeeeeva.utils.player.Spectator;
import ru.avdeeeeeva.utils.render.AreaView;
import ru.avdeeeeeva.utils.render.Render2D;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.customsky.SkyPreviews;

@Environment(EnvType.CLIENT)
@Mixin({GameRenderer.class})
public abstract class GameRenderMixin {
   @Shadow
   @Final
   private MinecraftClient client;
   @Shadow
   @Final
   private GuiRenderer guiRenderer;
   @Shadow
   @Final
   private FogRenderer fogRenderer;
   @Shadow
   @Final
   GuiRenderState guiState;
   @Shadow
   @Final
   private Camera camera;
   @Shadow
   @Final
   private RenderDispatcher entityRenderDispatcher;
   @Shadow
   @Final
   private BufferBuilderStorage buffers;

   @Inject(
      method = {"renderHand"},
      at = {@At("TAIL")}
   )
   private void goobaa$handShaderAfterHands(float tickProgress, boolean sleeping, Matrix4f projection, CallbackInfo ci) {
      HandShader handShader = HandShader.getInstance();
      if (handShader != null && handShader.isEnabled()) {
         this.entityRenderDispatcher.render();
         this.buffers.getEntityVertexConsumers().draw();
         KnifeFire.flushKnives();
         new HandRenderEvent(HandRenderEvent.Phase.POST, new MatrixStack(), tickProgress).hook();
         KnifeSmokeAccess.drawDeferredNow(this.buffers.getEntityVertexConsumers());
      }
   }

   @Inject(
      method = {"close"},
      at = {@At("RETURN")}
   )
   private void onClose(CallbackInfo ci) {
      if (Client.get() != null && Client.get().render2D() != null) {
         Client.get().render2D().close();
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("TAIL")}
   )
   private void afterGuiRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
      boolean inWorld = this.client.world != null && this.client.player != null;
      boolean menuOnly = !inWorld && Client.get() != null && (this.client.currentScreen instanceof Menu || Client.get().clickGuiScreen().isClosingAnimation());
      if ((inWorld || menuOnly)
         && !this.isLoadingScreen(this.client.currentScreen)
         && this.client.getOverlay() == null
         && (menuOnly || this.shouldRenderOnTop(this.client.currentScreen))) {
         this.guiState.clear();
         int mouseX = (int)this.client.mouse.getScaledX(this.client.getWindow());
         int mouseY = (int)this.client.mouse.getScaledY(this.client.getWindow());
         float tickDelta = tickCounter.getTickProgress(false);
         DrawContext context = new DrawContext(this.client, this.guiState, mouseX, mouseY);
         Menu renderedMenu = null;
         WaterMark.guiPass = true;
         SkyPreviews.renderPending();
         AreaView.renderPending();

         try {
            if (this.client.currentScreen instanceof Menu menu) {
               renderedMenu = menu;
               menu.renderOverlay(context, tickCounter);
            } else if ((this.client.currentScreen == null || !inWorld) && Client.get().clickGuiScreen().isClosingAnimation()) {
               renderedMenu = Client.get().clickGuiScreen();
               renderedMenu.renderOverlay(context, tickCounter);
            }
         } finally {
            WaterMark.guiPass = false;
         }

         if (this.client.currentScreen instanceof InventoryScreen) {
            Render2D.beginOverlay();
            InterFace.getInstance().renderRegionMap();
            Client.get().render2D().flushAll();
            Render2D.endOverlay();
         }

         this.guiRenderer.render(this.fogRenderer.getFogBuffer(FogType.NONE));
         if (renderedMenu != null) {
            renderedMenu.finishOverlay();
         }
      }
   }

   @ModifyExpressionValue(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Ljava/lang/Math;max(FF)F",
         ordinal = 0
      )}
   )
   private float onNauseaDistortion(float original) {
      Freecam freecam = Freecam.get();
      if (freecam != null && freecam.isActive()) {
         return 0.0F;
      } else {
         NoRender noRender = NoRender.getInstance();
         return noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue() ? 0.0F : original;
      }
   }

   @Inject(
      method = {"showFloatingItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onShowFloatingItem(ItemStack stack, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.isEnabled() && noRender.ignoreTotemPop.getValue()) {
         ci.cancel();
      }
   }

   @Unique
   private boolean shouldRenderOnTop(Screen screen) {
      if (screen == null) {
         return true;
      } else if (screen instanceof Menu) {
         return true;
      } else {
         return screen instanceof ChatScreen ? true : screen instanceof InventoryScreen;
      }
   }

   @Unique
   private boolean isLoadingScreen(Screen screen) {
      if (screen == null) {
         return false;
      } else {
         String className = screen.getClass().getSimpleName().toLowerCase();
         String fullName = screen.getClass().getName().toLowerCase();
         if (className.contains("loading")) {
            return true;
         } else if (className.contains("progress")) {
            return true;
         } else if (className.contains("connecting")) {
            return true;
         } else if (className.contains("downloading")) {
            return true;
         } else if (className.contains("terrain")) {
            return true;
         } else if (className.contains("generating")) {
            return true;
         } else if (className.contains("saving")) {
            return true;
         } else if (className.contains("reload")) {
            return true;
         } else if (className.contains("resource")) {
            return true;
         } else {
            return className.contains("pack") ? true : fullName.contains("mojang");
         }
      }
   }

   @Shadow
   public abstract float getFov(Camera var1, float var2, boolean var3);

   @Inject(
      method = {"renderHand"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void spectator$hideHand(CallbackInfo ci) {
      if (Spectator.isActive()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V",
         shift = Shift.AFTER
      )}
   )
   private void captureHandsForEditor(RenderTickCounter tickCounter, CallbackInfo ci) {
   }

   @Inject(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE_STRING",
         target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V",
         args = {"ldc=hand"}
      )}
   )
   public void hookWorldRender(
      RenderTickCounter tickCounter,
      CallbackInfo ci,
      @Local(ordinal = 0) Matrix4f projection,
      @Local(ordinal = 1) Matrix4f view,
      @Local(ordinal = 0) float tickDelta,
      @Local MatrixStack matrixStack
   ) {
      if (this.client.world != null && this.client.player != null) {
         MatrixStack worldSpaceStack = new MatrixStack();
         worldSpaceStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.camera.getPitch()));
         worldSpaceStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(this.camera.getYaw() + 180.0F));
         RenderUtil.Render3D.lastProjMat.set(this.client.gameRenderer.getBasicProjectionMatrix(this.getFov(this.camera, tickDelta, true)));
         RenderUtil.Render3D.lastModMat.set(RenderSystem.getModelViewMatrix());
         RenderUtil.Render3D.lastWorldSpaceMatrix.set(worldSpaceStack.peek().getPositionMatrix());
      }
   }
}
