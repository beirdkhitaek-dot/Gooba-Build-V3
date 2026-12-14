package ru.avdeeeeeva.manager.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector2f;
import ru.avdeeeeeva.module.impl.player.FreeLook;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public class Rotation implements IMinecraft {
   public float yaw;
   public float pitch;

   public Rotation(Entity entity) {
      this.yaw = entity.getYaw();
      this.pitch = entity.getPitch();
   }

   public Rotation(float yawN, float pitchN) {
      this.yaw = yawN;
      this.pitch = pitchN;
   }

   public float getDelta(Rotation target) {
      float yawDelta = MathHelper.wrapDegrees(target.yaw - this.yaw);
      float pitchDelta = target.pitch - this.pitch;
      return (float)Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta));
   }

   public double getDeltaDouble(Rotation target) {
      double yawDelta = MathHelper.wrapDegrees(target.yaw - this.yaw);
      double pitchDelta = MathHelper.wrapDegrees(target.pitch - this.pitch);
      return Math.hypot(yawDelta, pitchDelta);
   }

   public static Vector2f camera() {
      return new Vector2f(cameraYaw(), cameraPitch());
   }

   public static float cameraYaw() {
      FreeLook look = FreeLook.getInstance();
      return look != null && look.controlsCamera()
         ? MathHelper.wrapDegrees(FreeLookUtil.baseYaw())
         : MathHelper.wrapDegrees(mc.gameRenderer.getCamera().getYaw() + (mc.options.getPerspective().isFrontView() ? 180 : 0));
   }

   public static float cameraPitch() {
      FreeLook look = FreeLook.getInstance();
      return look != null && look.controlsCamera()
         ? FreeLookUtil.basePitch()
         : (mc.options.getPerspective().isFrontView() ? -1 : 1) * mc.gameRenderer.getCamera().getPitch();
   }

   public float getYaw() {
      return this.yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public void setPitch(float pitch) {
      this.pitch = pitch;
   }
}
