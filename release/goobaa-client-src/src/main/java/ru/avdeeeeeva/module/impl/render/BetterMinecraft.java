package ru.avdeeeeeva.module.impl.render;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar.Color;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.render.font.Fonts;

@ModuleInfo(
   name = "Better Minecraft",
   desc = "Changes some vanilla interface behaviour",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class BetterMinecraft extends Module {
   public static BetterMinecraft INSTANCE;
   public final MultiBooleanSetting modes = new MultiBooleanSetting(
      this, "Mode", new BooleanSetting("Chat", true), new BooleanSetting("BossBar", true), new BooleanSetting("Camera", false)
   );
   public final BooleanSetting kinematicCamera = new BooleanSetting(this, "Drunk Camera", false).setVisible(() -> this.modes.getValue("Camera"));
   public final SliderSetting animSpeed = new SliderSetting(this, "Speed Animation", 250.0F, 100.0F, 600.0F, 10.0F);
   private final Map<UUID, Float> bossBarAnimations = new HashMap<>();

   public BetterMinecraft() {
      INSTANCE = this;
   }

   public static BetterMinecraft getInstance() {
      return INSTANCE;
   }

   public void renderBossBars(Map<UUID, ClientBossBar> events) {
      if (this.isEnabled() && this.modes.getValue("BossBar") && !events.isEmpty()) {
         int screenWidth = mc.getWindow().getScaledWidth();
         float currentY = 12.0F;

         for (Entry<UUID, ClientBossBar> entry : events.entrySet()) {
            ClientBossBar bossEvent = entry.getValue();
            UUID id = entry.getKey();
            float targetProgress = bossEvent.getPercent();
            float currentProgress = this.bossBarAnimations.getOrDefault(id, targetProgress);
            currentProgress += (targetProgress - currentProgress) * 0.15F;
            this.bossBarAnimations.put(id, currentProgress);
            String name = bossEvent.getName().getString();
            float fontSize = 8.0F;
            float nameW = Fonts.sf_medium.getWidth(name, fontSize);
            float barW = 180.0F;
            float barH = 4.0F;
            float islandW = Math.max(barW + 20.0F, nameW + 24.0F);
            float islandH = 24.0F;
            float islandX = (screenWidth - islandW) / 2.0F;
            Client.get()
               .render2D()
               .getBlurPipeline()
               .drawTintedBlur(islandX, currentY, islandW, islandH, 1.0F, new float[]{5.0F, 5.0F, 5.0F, 5.0F}, -2146430442, 1.0F);
            var144(islandX, currentY, islandW, islandH, 5.0F, -636283619);
            var144(islandX, currentY, islandW, islandH, 5.0F, 1076505914);
            Fonts.sf_medium.draw(name, (screenWidth - nameW) / 2.0F, currentY + 3.5F, fontSize, -1);
            float barX = (screenWidth - barW) / 2.0F;
            float barY = currentY + 14.0F;
            var144(barX, barY, barW, barH, 2.0F, 822083583);
            if (currentProgress > 0.005F) {
               float fillW = Math.max(barW * currentProgress, barH);
               int fillColor = this.var145(bossEvent.getColor());
               var144(barX, barY, fillW, barH, 2.0F, fillColor);
            }

            currentY += islandH + 6.0F;
            if (currentY >= mc.getWindow().getScaledHeight() / 3.0F) {
               break;
            }
         }

         this.bossBarAnimations.keySet().retainAll(events.keySet());
      }
   }

   private static void var144(float x, float y, float w, float h, float radius, int color) {
      Client.get().render2D().getRectPipeline().drawRect(x, y, w, h, new int[]{color, color, color, color}, new float[]{radius, radius, radius, radius});
   }

   private int var145(Color color) {
      return switch (color) {
         case PINK -> -32086;
         case BLUE -> -10177281;
         case RED -> -43691;
         case GREEN -> -10158206;
         case YELLOW -> -6556;
         case PURPLE -> -4947201;
         case WHITE -> -1644826;
         default -> throw new MatchException(null, null);
      };
   }
}
