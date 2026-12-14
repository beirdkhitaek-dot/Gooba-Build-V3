package ru.avdeeeeeva.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Box;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.combat.FakeLag;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.EspRenderUtil;

@ModuleInfo(
   name = "Player ESP",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Highlights players with filled 3D boxes and optional tracers"
)
@Environment(EnvType.CLIENT)
public class PlayerEsp extends Module {
   public final BooleanSetting esp = new BooleanSetting(this, "ESP", true);
   public final BooleanSetting tracers = new BooleanSetting(this, "Tracers", true);
   public final SliderSetting tracersAlpha = new SliderSetting(this, "Tracers Alpha", 255.0F, 0.0F, 255.0F, 1.0F);
   public final SliderSetting espAlpha = new SliderSetting(this, "ESP Alpha", 128.0F, 0.0F, 255.0F, 1.0F);
   public final ColorSetting color = new ColorSetting(this, "Color", -2141847553);
   public final ColorSetting friendColor = new ColorSetting(this, "Friend Color", ColorUtil.GREEN);

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.world != null && mc.player != null && (this.esp.getValue() || this.tracers.getValue())) {
         float tickDelta = event.getTickDelta();
         int alpha = Math.max(0, Math.min(255, Math.round(this.espAlpha.getValue())));
         int tAlpha = Math.max(0, Math.min(255, Math.round(this.tracersAlpha.getValue())));
         EspRenderUtil.begin();

         for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && !FakeLag.isRenderGhost(player) && player.isAlive() && !player.isSpectator()) {
               double x = player.lastRenderX + (player.getX() - player.lastRenderX) * tickDelta;
               double y = player.lastRenderY + (player.getY() - player.lastRenderY) * tickDelta;
               double z = player.lastRenderZ + (player.getZ() - player.lastRenderZ) * tickDelta;
               Box rawBox = player.getBoundingBox();
               double halfW = rawBox.getLengthX() / 2.0;
               double halfD = rawBox.getLengthZ() / 2.0;
               double h = rawBox.getLengthY();
               Box box = new Box(x - halfW, y, z - halfD, x + halfW, y + h, z + halfD);
               boolean friend = Client.get().friendManager().isFriend(player.getNameForScoreboard());
               int col = friend ? this.friendColor.getValue() : this.color.getValue();
               int fillCol = ColorUtil.replAlpha(col, alpha);
               if (this.esp.getValue()) {
                  EspRenderUtil.add(box, fillCol, tAlpha, this.tracers.getValue());
               } else {
                  EspRenderUtil.add(box, 0, tAlpha, true);
               }
            }
         }

         EspRenderUtil.draw(event.getMatrixStack());
      }
   }
}
