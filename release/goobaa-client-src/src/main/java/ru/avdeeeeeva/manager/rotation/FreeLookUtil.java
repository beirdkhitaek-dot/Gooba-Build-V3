package ru.avdeeeeeva.manager.rotation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.goobaa.InputControl;
import ru.avdeeeeeva.manager.event_impl.EventLook;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRotation;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.impl.player.FreeLook;
import ru.avdeeeeeva.utils.math.ServerUtil;

@Environment(EnvType.CLIENT)
public class FreeLookUtil extends Component {
   public static boolean active;
   public static boolean forced;
   public static float freeYaw;
   public static float freePitch;
   private static float lastBaseYaw;
   private static float lastBasePitch;
   private static boolean baseValid;
   public static Runnable testFrame;

   public static void setActive(boolean value) {
      if (value || !forced) {
         active = value;
      }
   }

   public static void mouseLook(double dx, double dy) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null && client.player != null) {
         if ((Boolean)client.options.getInvertMouseX().getValue()) {
            dx = -dx;
         }

         if ((Boolean)client.options.getInvertMouseY().getValue()) {
            dy = -dy;
         }

         EventLook event = new EventLook(dx, dy);
         event.hook();
         if (!event.isCancelled() && !InputControl.cameraLocked()) {
            client.player.changeLookDirection(event.yaw, event.pitch);
         }
      }
   }

   public static float viewYaw() {
      FreeLook look = FreeLook.getInstance();
      return look != null && look.controlsCamera() && baseValid ? lastBaseYaw : mc.gameRenderer.getCamera().getYaw();
   }

   public static float baseYaw() {
      if (active) {
         return freeYaw;
      } else {
         return baseValid ? lastBaseYaw : (mc.player != null ? mc.player.getYaw() : 0.0F);
      }
   }

   public static float basePitch() {
      if (active) {
         return freePitch;
      } else {
         return baseValid ? lastBasePitch : (mc.player != null ? mc.player.getPitch() : 0.0F);
      }
   }

   @EventHandler(
      priority = -250
   )
   public void onEvent(EventLook event) {
      FreeLook look = FreeLook.getInstance();
      if (look != null && look.capturesMouse()) {
         look.addMouse(event.getYaw(), event.getPitch());
         event.cancel();
      } else if (active) {
         this.rotateTowards(event.getYaw(), event.getPitch());
         event.cancel();
      }
   }

   @EventHandler
   public void onEvent(EventRotation event) {
      if (testFrame != null) {
         testFrame.run();
      }

      if (!active) {
         freeYaw = event.getYaw();
         freePitch = event.getPitch();
      }

      lastBaseYaw = freeYaw;
      lastBasePitch = freePitch;
      baseValid = true;
      FreeLook look = FreeLook.getInstance();
      float[] view = look != null ? look.frame(lastBaseYaw, lastBasePitch) : null;
      if (view != null) {
         event.setYaw(view[0]);
         event.setPitch(view[1]);
      } else if (active) {
         event.setYaw(freeYaw);
         event.setPitch(freePitch);
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      baseValid = false;
      FreeLook look = FreeLook.getInstance();
      if (look != null) {
         look.onWorldChange();
      }
   }

   @EventHandler
   public void onEvent(EventTick event) {
      ServerUtil.tick();
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      ServerUtil.packet(e);
   }

   private void rotateTowards(double targetYaw, double targetPitch) {
      freePitch = MathHelper.clamp((float)(freePitch + targetPitch * 0.15), -90.0F, 90.0F);
      freeYaw = (float)(freeYaw + targetYaw * 0.15);
   }
}
