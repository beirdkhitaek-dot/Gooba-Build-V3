package ru.avdeeeeeva.module.impl.combat;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.PropertyMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.math.Box;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket.Mode;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "FakeLag",
   desc = "Buffers outgoing packets and releases them at a fixed interval",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class FakeLag extends Module {
   private static FakeLag instance;
   private final SliderSetting delay = new SliderSetting(this, "Delay", 1000.0F, 50.0F, 5000.0F, 50.0F);
   private final ModeSetting rendering = new ModeSetting(this, "Rendering", "Model", "Box");
   private final List<Packet<?>> packets = new CopyOnWriteArrayList<>();
   private long flushAt;
   private Box box;
   private OtherClientPlayerEntity model;
   private boolean flushing;

   public FakeLag() {
      instance = this;
   }

   public static boolean isRenderGhost(Entity entity) {
      return instance != null && instance.model == entity;
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!this.flushing) {
         Packet<?> packet = event.getPacket();
         if (packet instanceof PlayerRespawnS2CPacket || packet instanceof GameJoinS2CPacket) {
            this.packets.clear();
            this.flushAt = 0L;
            this.box = null;
            this.removeModel();
         } else if (event.isSend()
            && !(packet instanceof ClientStatusC2SPacket status && status.getMode() == Mode.PERFORM_RESPAWN)
            && mc.player != null
            && mc.world != null
            && mc.getNetworkHandler() != null) {
            this.packets.add(packet);
            event.cancel();
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.world != null && mc.getNetworkHandler() != null) {
         if (mc.options.getPerspective().isFirstPerson()) {
            this.removeModel();
         }

         if (this.flushAt == 0L) {
            this.scheduleFlush();
         }

         if (System.currentTimeMillis() >= this.flushAt) {
            this.flush();
            this.scheduleFlush();
         }
      } else {
         this.packets.clear();
         this.removeModel();
         this.flushAt = 0L;
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null && this.box != null) {
         if (mc.options.getPerspective().isFirstPerson()) {
            this.removeModel();
         } else if (this.rendering.is("Model")) {
            this.ensureModel();
         } else {
            this.removeModel();
            int color = ColorUtil.replAlpha(InterFace.getInstance().getClientColor(1.0F), 72);
            EspRenderUtil.begin();
            EspRenderUtil.add(this.box, color, false);
            EspRenderUtil.draw(event.getMatrixStack());
         }
      }
   }

   private void scheduleFlush() {
      this.flushAt = System.currentTimeMillis() + Math.max(50L, (long)Math.round(this.delay.getValue()));
   }

   private void flush() {
      if (mc.getNetworkHandler() == null) {
         this.packets.clear();
      } else {
         this.flushing = true;

         try {
            for (Packet<?> packet : this.packets) {
               mc.getNetworkHandler().sendPacket(packet);
            }
         } finally {
            this.packets.clear();
            this.flushing = false;
         }

         this.capturePosition();
      }
   }

   private void capturePosition() {
      if (mc.player != null && mc.world != null) {
         this.box = mc.player.getBoundingBox();
         if (this.rendering.is("Model")) {
            this.updateModel();
         }
      }
   }

   private void ensureModel() {
      if (this.model == null || this.model.isRemoved()) {
         this.createModel();
      }
   }

   private void createModel() {
      if (mc.player != null && mc.world != null && this.box != null && !mc.options.getPerspective().isFirstPerson()) {
         this.removeModel();
         GameProfile source = mc.player.getGameProfile();
         GameProfile profile = new GameProfile(UUID.randomUUID(), source.name(), new PropertyMap(source.properties()));
         this.model = new OtherClientPlayerEntity(mc.world, profile) {
            public boolean canHit() {
               return false;
            }

            public boolean isPushable() {
               return false;
            }

            public boolean collidesWith(Entity other) {
               return false;
            }

            public boolean isCollidable(Entity entity) {
               return false;
            }

            public void pushAwayFrom(Entity entity) {
            }
         };
         this.model.setNoGravity(true);
         this.updateModel();
         mc.world.addEntity(this.model);
      }
   }

   private void updateModel() {
      if (this.model != null && mc.player != null) {
         double x = (this.box.minX + this.box.maxX) * 0.5;
         double z = (this.box.minZ + this.box.maxZ) * 0.5;
         this.model.refreshPositionAndAngles(x, this.box.minY, z, mc.player.getYaw(), mc.player.getPitch());
         this.model.setHeadYaw(mc.player.getHeadYaw());
         this.model.setBodyYaw(mc.player.getBodyYaw());
         this.model.setMainArm(mc.player.getMainArm());
         this.model.setSneaking(mc.player.isSneaking());
         this.model.setStackInHand(Hand.MAIN_HAND, mc.player.getMainHandStack().copy());
         this.model.setStackInHand(Hand.OFF_HAND, mc.player.getOffHandStack().copy());
         this.model.equipStack(EquipmentSlot.HEAD, mc.player.getEquippedStack(EquipmentSlot.HEAD).copy());
         this.model.equipStack(EquipmentSlot.CHEST, mc.player.getEquippedStack(EquipmentSlot.CHEST).copy());
         this.model.equipStack(EquipmentSlot.LEGS, mc.player.getEquippedStack(EquipmentSlot.LEGS).copy());
         this.model.equipStack(EquipmentSlot.FEET, mc.player.getEquippedStack(EquipmentSlot.FEET).copy());
      }
   }

   private void removeModel() {
      if (this.model != null) {
         this.model.discard();
      }

      this.model = null;
   }

   @Override
   protected void onEnable() {
      this.packets.clear();
      this.box = mc.player == null ? null : mc.player.getBoundingBox();
      this.flushAt = 0L;
      this.flushing = false;
      this.scheduleFlush();
      if (this.rendering.is("Model")) {
         this.createModel();
      }

      super.onEnable();
   }

   @Override
   protected void onDisable() {
      this.flush();
      this.flushAt = 0L;
      this.box = null;
      this.removeModel();
      super.onDisable();
   }
}
