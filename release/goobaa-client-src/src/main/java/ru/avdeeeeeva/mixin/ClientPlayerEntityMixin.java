package ru.avdeeeeeva.mixin;

import com.mojang.authlib.GameProfile;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.avdeeeeeva.manager.event_impl.ActionEvent;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.event_impl.MotionEvent;
import ru.avdeeeeeva.manager.event_impl.MoveEvent;
import ru.avdeeeeeva.manager.event_impl.UsingItemEvent;
import ru.avdeeeeeva.module.impl.combat.AutoInvTotem;
import ru.avdeeeeeva.module.impl.combat.AutoTotem;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@Mixin({ClientPlayerEntity.class})
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayerEntity {
   @Shadow
   public float renderPitch;
   @Shadow
   public float renderYaw;
   @Shadow
   public float lastRenderPitch;
   @Shadow
   public float lastRenderYaw;

   @Inject(
      method = {"tick"},
      at = {@At("HEAD")}
   )
   private void onTickHead(CallbackInfo ci) {
      new EventUpdate().hook();
   }

   @Inject(
      method = {"tick"},
      at = {@At("TAIL")}
   )
   private void onTickTail(CallbackInfo ci) {
      if (IMinecraft.mc.player == (Object)this) {
         AutoTotem autoTotem = AutoTotem.getInstance();
         if (autoTotem != null) {
            autoTotem.afterMovementSent();
         }
      }
   }

   @Inject(
      method = {"tickMovementInput"},
      at = {@At("HEAD")}
   )
   private void prepareTotemMovement(CallbackInfo ci) {
      if (IMinecraft.mc.player == (Object)this) {
         AutoTotem autoTotem = AutoTotem.getInstance();
         if (autoTotem != null) {
            autoTotem.prepareMovement();
         }

         AutoInvTotem invTotem = AutoInvTotem.getInstance();
         if (invTotem != null) {
            invTotem.prepareMovement();
         }
      }
   }

   @Shadow
   public abstract boolean isUsingItem();

   public ClientPlayerEntityMixin(ClientWorld world, GameProfile profile) {
      super(world, profile);
   }

   @Redirect(
      method = {"applyMovementSpeedFactors"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/math/Vec2f;multiply(F)Lnet/minecraft/util/math/Vec2f;",
         ordinal = 1
      )
   )
   private Vec2f cancelItemSlowdown(Vec2f vec2f, float multiplier) {
      UsingItemEvent event = new UsingItemEvent((byte)1);
      event.hook();
      return event.isCancelled() && this.isUsingItem() && !this.hasVehicle() ? vec2f.multiply(1.0F) : vec2f.multiply(multiplier);
   }

   @ModifyVariable(
      method = {"sendSprintingPacket"},
      at = @At(
         value = "STORE",
         ordinal = 0
      ),
      ordinal = 0
   )
   private boolean modifySprintingFlag(boolean flag) {
      ActionEvent actionEvent = new ActionEvent(flag);
      actionEvent.hook();
      return actionEvent.isSprintState();
   }

   @Inject(
      method = {"tickMovementInput"},
      at = {@At("TAIL")}
   )
   private void fixCameraRenderAngles(CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && mc.player == (Object)this) {
         Camera camera = mc.gameRenderer.getCamera();
         this.renderPitch = this.lastRenderPitch + (camera.getPitch() - this.lastRenderPitch) * 0.5F;
         this.renderYaw = this.lastRenderYaw + MathHelper.wrapDegrees(camera.getYaw() - this.lastRenderYaw) * 0.5F;
      }
   }

   @Inject(
      method = {"sendMovementPackets"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void preMotion(CallbackInfo ci) {
      MotionEvent event = new MotionEvent(
         this.getX(), this.getY(), this.getZ(), this.getYaw(1.0F), this.getPitch(1.0F), this.isOnGround()
      );
      event.hook();
      if (event.isCancelled()) {
         ci.cancel();
      }
   }

   @Shadow
   protected abstract void autoJump(float var1, float var2);

   @Inject(
      method = {"move"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"
      )},
      cancellable = true
   )
   public void onMoveHook(MovementType movementType, Vec3d movement, CallbackInfo ci) {
      MoveEvent event = new MoveEvent(movement);
      event.hook();
      double d = this.getX();
      double e = this.getZ();
      super.move(movementType, event.getMovement());
      this.autoJump((float)(this.getX() - d), (float)(this.getZ() - e));
      ci.cancel();
   }
}
