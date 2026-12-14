package ru.avdeeeeeva.module.impl.display;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Player Indicator",
   category = Category.RENDER,
   subcategory = Subcategory.INTERFACE,
   desc = "Displays directional arrows pointing toward other players"
)
@Environment(EnvType.CLIENT)
public class Arrows extends Module {
   private static final Identifier ARROW_TEXTURE = Identifier.of("client", "textures/arrow.png");
   private static final int FRIEND_COLOR = ColorUtil.getColor(85, 255, 85, 255);
   private static final float INVENTORY_W = 176.0F;
   private static final float INVENTORY_H = 166.0F;
   private static final float CONTAINER_H = 222.0F;
   private static final float SCREEN_MARGIN = 10.0F;
   public final SliderSetting sizeSetting = new SliderSetting(this, "Size", 30.0F, 12.0F, 80.0F, 1.0F);
   public final SliderSetting crosshairRadiusSetting = new SliderSetting(this, "Crosshair Radius", 50.0F, 20.0F, 80.0F, 1.0F);
   public final BooleanSetting ignoreUnarmoredPlayersSetting = new BooleanSetting(this, "Ignore Unarmored Players", false);
   private float inventoryAnimation;
   private float containerHeight = 166.0F;
   private long lastFrame;

   private static boolean isArmored(AbstractClientPlayerEntity player) {
      return !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
         || !player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
         || !player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
         || !player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
   }

   @EventHandler(
      priority = -500
   )
   public void onDisplay(EventDisplay event) {
      if (mc.player != null && mc.world != null) {
         this.updateInventoryAnimation();
         if (!mc.options.hudHidden && mc.options.getPerspective().equals(Perspective.FIRST_PERSON)) {
            List<AbstractClientPlayerEntity> players = mc.world
               .getPlayers()
               .stream()
               .filter(p -> p != mc.player)
               .filter(p -> !this.ignoreUnarmoredPlayersSetting.getValue() || isArmored(p))
               .map(p -> (AbstractClientPlayerEntity)p)
               .toList();
            if (!players.isEmpty()) {
               float centerX = mc.getWindow().getFramebufferWidth() / 4.0F;
               float centerY = mc.getWindow().getFramebufferHeight() / 4.0F;
               float partialTicks = mc.getRenderTickCounter().getTickProgress(false);
               float size = this.sizeSetting.getValue() / 4.0F;
               float baseRadius = this.crosshairRadiusSetting.getValue() - this.sizeSetting.getValue() / 8.0F;
               float anim = this.inventoryAnimation;
               float ease = anim * anim * (3.0F - 2.0F * anim);
               float invRx = 98.0F + size / 2.0F;
               float invRy = this.containerHeight / 2.0F + 10.0F + size / 2.0F;
               float radiusX = MathHelper.lerp(ease, baseRadius, Math.max(baseRadius, invRx));
               float radiusY = MathHelper.lerp(ease, baseRadius, Math.max(baseRadius, invRy));
               float pitch = Math.abs(MathHelper.clamp(mc.gameRenderer.getCamera().getPitch(), -90.0F, 90.0F));
               float tilt = MathHelper.lerp(ease, MathHelper.lerp(pitch / 90.0F, 0.45F, 1.0F), 1.0F);

               for (AbstractClientPlayerEntity player : players) {
                  int color = Client.get().friendManager().isFriend(player.getName().getString()) ? FRIEND_COLOR : ColorUtil.getClientColor1(0);
                  float angle = bearingTo(player, partialTicks) - mc.gameRenderer.getCamera().getYaw();
                  float rad = (float)Math.toRadians(angle);
                  float sin = (float)Math.sin(rad);
                  float cos = (float)Math.cos(rad);
                  float x = centerX + radiusX * sin;
                  float y = centerY - radiusY * cos * tilt;
                  float rotation = (float)Math.toDegrees(Math.atan2(sin, cos * tilt));
                  float width = size * (float)Math.sqrt(cos * cos + tilt * tilt * sin * sin);
                  float height = size * (float)Math.sqrt(sin * sin + tilt * tilt * cos * cos);
                  Client.get()
                     .render2D()
                     .getTexturePipeline()
                     .drawGlowTexture(
                        ARROW_TEXTURE,
                        x - width / 2.0F,
                        y - height / 2.0F,
                        width,
                        height,
                        0.0F,
                        0.0F,
                        1.0F,
                        1.0F,
                        new int[]{color, color, color, color},
                        new float[]{0.0F, 0.0F, 0.0F, 0.0F},
                        1.0F,
                        rotation
                     );
               }
            }
         }
      }
   }

   private void updateInventoryAnimation() {
      long now = System.nanoTime();
      float dt = this.lastFrame == 0L ? 0.0F : Math.min((float)(now - this.lastFrame) / 1.0E9F, 0.1F);
      this.lastFrame = now;
      boolean open = mc.currentScreen instanceof HandledScreen;
      if (open) {
         this.containerHeight = mc.currentScreen instanceof InventoryScreen ? 166.0F : 222.0F;
      }

      float target = open ? 1.0F : 0.0F;
      this.inventoryAnimation = this.inventoryAnimation + (target - this.inventoryAnimation) * Math.min(1.0F, dt * 9.0F);
   }

   private static float bearingTo(Entity entity, float partialTicks) {
      double dx = MathHelper.lerp(partialTicks, entity.lastRenderX, entity.getX())
         - MathHelper.lerp(partialTicks, mc.player.lastRenderX, mc.player.getX());
      double dz = MathHelper.lerp(partialTicks, entity.lastRenderZ, entity.getZ())
         - MathHelper.lerp(partialTicks, mc.player.lastRenderZ, mc.player.getZ());
      return (float)(-(Math.atan2(dx, dz) * (180.0 / Math.PI)));
   }
}
