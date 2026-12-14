package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.awt.Color;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.client.gui.screen.ChatScreen;
import org.joml.Matrix3x2fStack;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class ArmorHud implements IMinecraft {
   private static final EquipmentSlot[] SLOTS = new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
   private static final float SLOT = 20.0F;
   private static final float PANEL_H = 27.0F;
   private final Animation visibility = animation(0.0F);

   public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
      if (mc.player != null) {
         boolean equipped = false;

         for (EquipmentSlot slot : SLOTS) {
            if (!mc.player.getEquippedStack(slot).isEmpty()) {
               equipped = true;
               break;
            }
         }

         boolean visible = equipped || interFace.alwaysShow.getValue() || mc.currentScreen instanceof ChatScreen;
         this.visibility.run(visible ? 1.0 : 0.0, 0.2F, Easings.EXPO_OUT, true);
         this.visibility.update();
         float alpha = this.visibility.get();
         float s = interFace.sizeHud.getValue();
         float width = (20.0F * SLOTS.length + 4.0F) * s;
         float height = 27.0F * s;
         float x = dragSetting.position.x;
         float y = dragSetting.position.y;
         dragSetting.active = visible || alpha > 0.01F;
         dragSetting.size.set(width, height);
         if (!(alpha <= 0.01F)) {
            WaterMark.drawPill(x, y, width, height, 0.5F * s, alpha);

            for (int i = 0; i < SLOTS.length; i++) {
               ItemStack stack = mc.player.getEquippedStack(SLOTS[i]);
               if (!stack.isEmpty()) {
                  float itemX = x + (i * 20.0F + 4.0F) * s;
                  float itemY = y + 9.0F * s;
                  Matrix3x2fStack matrices = eventDisplay.getDrawContext().getMatrices();
                  matrices.pushMatrix();
                  matrices.translate(itemX, itemY);
                  matrices.scale(s, s);
                  eventDisplay.getDrawContext().drawItem(stack, 0, 0);
                  matrices.popMatrix();
                  drawDurability(stack, itemX, y, s, alpha);
               }
            }
         }
      }
   }

   private static void drawDurability(ItemStack stack, float itemX, float panelY, float s, float alpha) {
      if (stack.isDamageable() && stack.getMaxDamage() > 0) {
         float left = Math.max(0.0F, Math.min(1.0F, (float)(stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage()));
         String text = Math.round(left * 100.0F) + "%";
         float size = 5.5F * s;
         int color = Color.HSBtoRGB(left / 3.0F, 0.85F, 1.0F);
         Fonts.sf_bold.drawCentered(text, itemX + 8.0F * s, panelY + 2.5F * s, size, ColorUtil.applyOpacity(color, alpha));
      }
   }

   private static Animation animation(float value) {
      return new Animation().setValue(value).setFromValue(value).setToValue(value).setDuration(1.0);
   }
}
