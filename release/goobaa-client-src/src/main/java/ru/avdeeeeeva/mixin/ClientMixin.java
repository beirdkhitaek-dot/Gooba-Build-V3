package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.goobaa.input.BotInput;
import ru.avdeeeeeva.manager.event_impl.BlockBreakingEvent;
import ru.avdeeeeeva.manager.event_impl.DoAttackEvent;
import ru.avdeeeeeva.manager.event_impl.DoItemUseEvent;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.module.impl.display.ClickGui;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.utils.math.DarkUtils;
import ru.avdeeeeeva.utils.other.MouseSimulation;

@Environment(EnvType.CLIENT)
@Mixin({MinecraftClient.class})
public class ClientMixin {
   @Inject(
      method = {"tick"},
      at = {@At("HEAD")}
   )
   private void publishPreClientTick(CallbackInfo ci) {
      MinecraftClient client = (MinecraftClient)(Object)this;
      if (!client.isPaused() && client.player != null && client.world != null) {
         Client.eventHandler().post(new EventPreTick());
      }
   }

   @Inject(
      method = {"onResolutionChanged"},
      at = {@At("TAIL")}
   )
   private void applyDarkMode(CallbackInfo ci) {
      MinecraftClient client = MinecraftClient.getInstance();
      DarkUtils.enableImmersiveDarkMode(client.getWindow().getHandle());
   }

   @Inject(
      method = {"tick"},
      at = {@At("TAIL")}
   )
   private void publishClientTick(CallbackInfo ci) {
      MinecraftClient client = (MinecraftClient)(Object)this;
      if (!client.isPaused()) {
         ClientPlayerEntity player = client.player;
         ClientWorld world = client.world;
         if (player != null && world != null) {
            Client.eventHandler().post(new EventTick());
         }
      }
   }

   @Inject(
      method = {"doItemUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void consumeSimulatedUse(CallbackInfo ci) {
      if (!MouseSimulation.shouldSuppressUse() && !MouseSimulation.consume(1)) {
         DoItemUseEvent event = new DoItemUseEvent();
         event.hook();
         if (event.isCancelled()) {
            ci.cancel();
         }
      } else {
         ci.cancel();
      }
   }

   @Inject(
      method = {"doAttack"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void consumeSimulatedAttack(CallbackInfoReturnable<Boolean> cir) {
      if (MouseSimulation.consume(0)) {
         cir.setReturnValue(false);
      } else {
         DoAttackEvent event = new DoAttackEvent();
         event.hook();
         if (event.isCancelled()) {
            cir.setReturnValue(false);
         }
      }
   }

   @Inject(
      method = {"handleBlockBreaking"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void consumeSimulatedBlockAttack(boolean breaking, CallbackInfo ci) {
      if (MouseSimulation.consume(0)) {
         ci.cancel();
      } else if (breaking) {
         BlockBreakingEvent event = new BlockBreakingEvent();
         event.hook();
         if (event.isCancelled()) {
            ci.cancel();
         }
      }
   }

   @ModifyVariable(
      method = {"handleBlockBreaking"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private boolean freecamHeldMining(boolean breaking) {
      return breaking || Freecam.isHoldingMine() || BotInput.mining();
   }

   @Inject(
      method = {"getWindowTitle"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void getWindowTitle(CallbackInfoReturnable<String> cir) {
      cir.setReturnValue("Minecraft 1.21.11");
   }

   @Inject(
      method = {"setScreen"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void goobaa$guardClickGui(Screen screen, CallbackInfo ci) {
      MinecraftClient client = (MinecraftClient)(Object)this;
      if (ClickGui.shouldBlockForeignScreen(client.currentScreen, screen)) {
         ci.cancel();
      }
   }
}
