package ru.avdeeeeeva.command.impl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.option.Perspective;
import org.joml.Vector2f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.command.Command;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class GpsCommand extends Command implements IMinecraft {
   private static final Identifier ARROW_TEX = Identifier.of("client", "textures/arrow.png");
   private static final float SIZE = 20.0F;
   private static final float RADIUS = 30.0F;
   private Vector2f target = null;

   public GpsCommand() {
      super("gps", ".gps <set|off> <x> <z>", "Arrow on the screen leading to the coordinates");
      Client.eventHandler().subscribe(this);
   }

   @Override
   public void execute(String[] args) {
      if (args.length == 0) {
         this.showHelp();
      } else {
         String var2 = args[0].toLowerCase();
         switch (var2) {
            case "set":
               if (args.length < 3) {
                  ChatUtils.addChatMessage("§7Usage: §f.gps set <x> <z>");
                  return;
               }

               try {
                  float x = Float.parseFloat(args[1]);
                  float z = Float.parseFloat(args[2]);
                  this.target = new Vector2f(x, z);
                  ChatUtils.addChatMessage("§aGPS §7→ §f" + (int)x + "§7, §f" + (int)z);
               } catch (NumberFormatException var7) {
                  ChatUtils.addChatMessage("§cError: incorrect coordinates");
               }
               break;
            case "off":
               this.target = null;
               ChatUtils.addChatMessage("§7GPS reset");
               break;
            default:
               this.showHelp();
         }
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      return List.of("set", "off").stream().filter(s -> s.startsWith(subPrefix.toLowerCase())).toList();
   }

   @EventHandler(
      priority = -500
   )
   public void onDisplay(EventDisplay e) {
      if (mc.player != null
         && mc.world != null
         && this.target != null
         && !mc.options.hudHidden
         && mc.options.getPerspective().equals(Perspective.FIRST_PERSON)) {
         double dx = this.target.x + 0.5 - mc.player.getX();
         double dz = this.target.y + 0.5 - mc.player.getZ();
         int dst = (int)Math.sqrt(dx * dx + dz * dz);
         float targetScale = 2.0F;
         float currentScale = mc.getWindow().getScaleFactor();
         float scaleFix = targetScale / currentScale;
         int screenWidth = (int)(mc.getWindow().getScaledWidth() / scaleFix);
         int screenHeight = (int)(mc.getWindow().getScaledHeight() / scaleFix);
         float middleW = screenWidth / 2.0F;
         float middleH = screenHeight / 2.0F - 90.0F;
         float angleToTarget = (float)(-(Math.atan2(dx, dz) * (180.0 / Math.PI)));
         float realYaw = angleToTarget - mc.gameRenderer.getCamera().getYaw();
         float rad = (float)Math.toRadians(realYaw);
         float posY = middleH - 30.0F;
         float offset = posY + 10.0F - middleH;
         float cx = middleW - offset * (float)Math.sin(rad);
         float cy = middleH + offset * (float)Math.cos(rad);
         int color = ColorUtil.fade(1);
         Client.get()
            .render2D()
            .getTexturePipeline()
            .drawGlowTexture(
               ARROW_TEX,
               cx - 10.0F,
               cy - 10.0F,
               20.0F,
               20.0F,
               0.0F,
               0.0F,
               1.0F,
               1.0F,
               new int[]{color, color, color, color},
               new float[]{0.0F, 0.0F, 0.0F, 0.0F},
               1.0F,
               realYaw
            );
         Fonts.sf_regular.drawCentered(dst + "m", cx, cy + 10.0F + 4.0F, 6.0F, ColorUtil.getColor(255, 0.85F));
      }
   }

   private void showHelp() {
      ChatUtils.addChatMessage("§7.gps §fset §7<x> <z> §8| §7.gps §foff");
   }
}
