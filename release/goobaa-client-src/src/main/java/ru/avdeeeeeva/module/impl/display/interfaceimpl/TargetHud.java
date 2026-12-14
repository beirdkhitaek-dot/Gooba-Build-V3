package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.hud.TargetHudModule;
import ru.avdeeeeeva.module.impl.utils.NameProtect;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Projection;
import ru.avdeeeeeva.utils.render.ItemRender;
import ru.avdeeeeeva.utils.render.Render2D;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.Scissor;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class TargetHud implements element {
   private static final float WIDTH = 100.0F;
   private static final float HEIGHT = 35.0F;
   private static final float HEAD_SIZE = 31.0F;
   private static final float HEAD_OFFSET = 2.0F;
   private static final float TEXT_GAP = 4.0F;
   private static final float RIGHT_PAD = 5.0F;
   private static final float NAME_Y = 3.0F;
   private static final float BAR_BOTTOM = 12.0F;
   private static final float BAR_HEIGHT = 9.0F;
   private static final float NAME_SIZE = 8.2F;
   private static final float HEALTH_SIZE = 6.2F;
   private static final float ITEM_SIZE = 8.0F;
   private static final float ITEM_GAP = 2.0F;
   private static final float HEALTH_ANIMATION_DURATION = 300.0F;
   private static final int TEXT_COLOR = -1052686;
   private static final int TRACK_COLOR = -13289667;
   private static final int MUTED_COLOR = -6909276;
   private static final int POP_COLOR = -41118;
   private static final float POP_MS = 550.0F;
   private static final double WORLD_SIZE_DISTANCE = 3.0;
   private static final EquipmentSlot[] CLASSIC_ITEMS = new EquipmentSlot[]{
      EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };
   private static final EquipmentSlot[] ITEM_ORDER = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
   };
   private final Animation visibility = animation(0.0F);
   private final TargetCard card = new TargetCard();
   private LivingEntity lastTarget;
   private float renderedHealth = 1.0F;
   private float healthFrom = 1.0F;
   private float healthTo = 1.0F;
   private long healthAnimationStart;
   private LivingEntity comboTarget;
   private int combo;
   private long comboAt;
   private int lastTargetHurt;
   private int lastSelfHurt;

   @Override
   public void onRender(DragSetting drag, InterFace interFace) {
   }

   public void onRender(DragSetting drag, InterFace interFace, EventDisplay eventDisplay) {
      if (mc.player != null && mc.world != null) {
         LivingEntity current = this.findTarget();
         if (current == null && interFace.alwaysShow.getValue()) {
            current = mc.player;
         }

         if (current != null) {
            if (current != this.lastTarget) {
               this.snapHealth(MathHelper.clamp(current.getHealth() / Math.max(1.0F, current.getMaxHealth()), 0.0F, 1.0F));
            }

            this.lastTarget = current;
         }

         float alpha = animateVisibility(this.visibility, current != null);
         drag.active = current != null || alpha > 0.01F;
         float scale = interFace.sizeHud.getValue();
         TargetHudModule module = Client.get().moduleManager().get(TargetHudModule.class);
         String style = module == null ? "Card" : module.style.getValue();
         if (style.equals("Card")) {
            this.card.update(this.lastTarget, alpha);
         }

         float width = this.styleWidth(style) * scale;
         float height = styleHeight(style) * scale;
         drag.size.set(width, height);
         if (!(alpha <= 0.05F) && this.lastTarget != null) {
            float x = drag.position.x;
            float y = drag.position.y;
            LivingEntity target = this.lastTarget;
            this.trackCombo(target);
            if (module != null && module.threeD.getValue() && target != mc.player) {
               String side = module.side3D.getValue();
               Vec3d beside = this.besideTarget(target, side);
               Vec3d screen = Projection.worldSpaceToScreenSpace(beside);
               if (screen.z <= 0.0 || screen.z >= 1.0) {
                  return;
               }

               double away = Math.max(0.5, beside.distanceTo(mc.gameRenderer.getCamera().getCameraPos()));
               scale = Math.min(1.6F, module.size3D.getValue() * (float)(3.0 / away));
               alpha *= MathHelper.clamp((scale - 0.3F) / 0.18F, 0.0F, 1.0F);
               if (alpha <= 0.02F) {
                  return;
               }

               width = this.styleWidth(style) * scale;
               height = styleHeight(style) * scale;
               x = (float)screen.x - (side.equals("Left") ? width : (side.equals("Middle") ? width * 0.5F : 0.0F));
               y = (float)screen.y - height * 0.5F;
            }

            float maximum = Math.max(1.0F, target.getMaxHealth());
            float health = this.animateHealth(MathHelper.clamp(Math.max(0.0F, target.getHealth()) / maximum, 0.0F, 1.0F));
            switch (style) {
               case "Card":
                  this.card.render(interFace, eventDisplay, x, y, scale, alpha);
                  break;
               case "Classic Card":
                  this.renderCard(interFace, eventDisplay, target, x, y, width, height, scale, alpha, health);
                  break;
               case "Simple":
                  this.renderClassic(interFace, eventDisplay, target, x, y, width, height, scale, alpha, health);
                  break;
               case "Minimal":
                  this.renderMinimal(interFace, target, x, y, width, height, scale, alpha, health);
                  break;
               case "Compact Pill":
                  this.renderCompact(interFace, target, x, y, width, height, scale, alpha, health);
                  break;
               case "Health Ring":
                  this.renderRing(interFace, target, x, y, width, height, scale, alpha, health);
                  break;
               default:
                  this.card.render(interFace, eventDisplay, x, y, scale, alpha);
            }
         }
      } else {
         drag.active = false;
      }
   }

   private float styleWidth(String style) {
      return switch (style) {
         case "Card" -> this.card.width();
         case "Classic Card" -> 150.0F;
         case "Simple" -> 100.0F;
         case "Minimal" -> 135.0F;
         case "Compact Pill" -> 125.0F;
         case "Health Ring" -> 130.0F;
         default -> this.card.width();
      };
   }

   private static float styleHeight(String style) {
      return switch (style) {
         case "Card" -> 46.0F;
         case "Classic Card" -> 58.0F;
         case "Simple" -> 35.0F;
         case "Minimal" -> 38.0F;
         case "Compact Pill" -> 26.0F;
         case "Health Ring" -> 40.0F;
         default -> 46.0F;
      };
   }

   private Vec3d besideTarget(LivingEntity target, String side) {
      float tick = mc.getRenderTickCounter().getTickProgress(true);
      double yaw = Math.toRadians(mc.gameRenderer.getCamera().getYaw());
      Vec3d right = new Vec3d(-Math.cos(yaw), 0.0, -Math.sin(yaw));
      Vec3d feet = target.getLerpedPos(tick);
      if (side.equals("Middle")) {
         return feet.add(0.0, target.getHeight() * 0.42, 0.0);
      } else {
         double offset = (target.getWidth() * 0.5 + 0.26) * (side.equals("Left") ? -1.0 : 1.0);
         return feet.add(0.0, target.getHeight() * 0.72, 0.0).add(right.multiply(offset));
      }
   }

   private String infoText(LivingEntity target) {
      PlayerListEntry entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(target.getUuid());
      String distance = String.format(Locale.ROOT, "%.1fM", mc.player.distanceTo(target));
      return entry == null ? distance : entry.getLatency() + "ms - " + distance;
   }

   private void drawName(LivingEntity target, float x, float y, float right, float height, float size, float alpha) {
      Scissor.enable(x, y, Math.max(0.0F, right - x), height, 2.0F);
      Fonts.inter_medium.draw(this.protectedName(target.getName().getString()), x, y, size, ColorUtil.applyOpacity(-1052686, alpha));
      Scissor.disable();
   }

   private void drawBar(InterFace interFace, float x, float y, float width, float height, float health, float alpha) {
      float radius = height * 0.5F;
      RenderUtil.Render2D.rect(x, y, width, height, ColorUtil.applyOpacity(-13289667, alpha), radius);
      if (health > 0.001F) {
         float fill = width * health;
         RenderUtil.Render2D.rect(x, y, fill, height, interFace.getClientColor(alpha), Math.min(radius, fill * 0.5F));
      }
   }

   private void renderCard(
      InterFace interFace, EventDisplay eventDisplay, LivingEntity target, float x, float y, float width, float height, float scale, float alpha, float health
   ) {
      Font font = Fonts.inter_medium;
      WaterMark.drawPill(x, y, width, height, scale * 0.5F, alpha);
      if (target instanceof AbstractClientPlayerEntity player) {
         this.drawHead(player.getSkin().body().texturePath(), x + 5.0F * scale, y + 5.0F * scale, 30.0F * scale, ColorUtil.applyOpacity(-1, alpha));
      }

      float textX = x + 41.0F * scale;
      float textRight = x + width - 6.0F * scale;
      String percent = String.format(Locale.ROOT, "%.0f%%", health * 100.0F);
      float percentSize = 7.6F * scale;
      float percentWidth = font.getWidth(percent, percentSize);
      font.draw(percent, textRight - percentWidth, y + 6.0F * scale, percentSize, interFace.getClientColor(alpha));
      this.drawName(target, textX, y + 5.0F * scale, textRight - percentWidth - 4.0F * scale, height, 8.2F * scale, alpha);
      font.draw(this.infoText(target), textX, y + 16.0F * scale, 6.2F * scale, ColorUtil.applyOpacity(-6909276, alpha));
      this.drawBar(interFace, textX, y + 27.0F * scale, Math.max(1.0F, textRight - textX), 4.0F * scale, health, alpha);
      this.drawItems(eventDisplay, target, x + 5.0F * scale, y + 40.0F * scale, scale, alpha);
      this.drawCounter(font, target, textRight, y + 46.5F * scale, scale, alpha);
   }

   private void renderClassic(
      InterFace interFace, EventDisplay eventDisplay, LivingEntity target, float x, float y, float width, float height, float scale, float alpha, float health
   ) {
      Font font = Fonts.inter_medium;
      WaterMark.drawPill(x, y, width, height, scale * 0.5F, alpha);
      this.drawClassicItems(eventDisplay, target, x, y, width, scale, alpha);
      if (target instanceof AbstractClientPlayerEntity player) {
         this.drawHead(player.getSkin().body().texturePath(), x + 2.0F * scale, y + 2.0F * scale, 31.0F * scale, ColorUtil.applyOpacity(-1, alpha));
      }

      float textX = x + 37.0F * scale;
      float textRight = x + width - 5.0F * scale;
      this.drawName(target, textX, y + 3.0F * scale, textRight, height, 8.2F * scale, alpha);
      float barY = y + height - 12.0F * scale;
      float barWidth = Math.max(1.0F, textRight - textX);
      float barHeight = 9.0F * scale;
      this.drawBar(interFace, textX, barY, barWidth, barHeight, health, alpha);
      String healthText = String.format(Locale.ROOT, "%.1f%%", health * 100.0F);
      float healthSize = 6.2F * scale;
      font.draw(
         healthText,
         textX + (barWidth - font.getWidth(healthText, healthSize)) * 0.5F,
         barY + (barHeight - font.getHeight(healthSize)) * 0.5F,
         healthSize,
         ColorUtil.applyOpacity(-1, alpha)
      );
   }

   private void drawClassicItems(EventDisplay eventDisplay, LivingEntity target, float x, float y, float width, float scale, float alpha) {
      float size = 8.0F * scale;
      float gap = 2.0F * scale;
      int count = 0;

      for (EquipmentSlot slot : CLASSIC_ITEMS) {
         if (!target.getEquippedStack(slot).isEmpty()) {
            count++;
         }
      }

      if (count != 0) {
         float itemX = x + width - 2.0F * scale - (count * size + (count - 1) * gap);
         float itemY = y - size - 2.0F * scale;

         for (EquipmentSlot slotx : CLASSIC_ITEMS) {
            ItemStack stack = target.getEquippedStack(slotx);
            if (!stack.isEmpty()) {
               ItemRender.drawItemCenteredAntialiased(eventDisplay.getDrawContext(), stack, itemX + size * 0.5F, itemY + size * 0.5F, 0.5F * scale, alpha);
               itemX += size + gap;
            }
         }
      }
   }

   private void renderMinimal(InterFace interFace, LivingEntity target, float x, float y, float width, float height, float scale, float alpha, float health) {
      Font font = Fonts.inter_medium;
      WaterMark.drawPill(x, y, width, height, scale * 0.5F, alpha);
      if (target instanceof AbstractClientPlayerEntity player) {
         this.drawHead(player.getSkin().body().texturePath(), x + 5.0F * scale, y + 5.0F * scale, 28.0F * scale, ColorUtil.applyOpacity(-1, alpha));
      }

      float textX = x + 39.0F * scale;
      float textRight = x + width - 6.0F * scale;
      String number = String.format(Locale.ROOT, "%.1f", Math.max(0.0F, target.getHealth()));
      float numberSize = 7.0F * scale;
      float numberWidth = font.getWidth(number, numberSize);
      font.draw(number, textRight - numberWidth, y + 7.0F * scale, numberSize, interFace.getClientColor(alpha));
      this.drawName(target, textX, y + 6.0F * scale, textRight - numberWidth - 4.0F * scale, height, 8.2F * scale, alpha);
      this.drawBar(interFace, textX, y + 24.0F * scale, Math.max(1.0F, textRight - textX), 4.0F * scale, health, alpha);
   }

   private void renderCompact(InterFace interFace, LivingEntity target, float x, float y, float width, float height, float scale, float alpha, float health) {
      WaterMark.drawPill(x, y, width, height, scale * 1.1F, alpha);
      float head = 20.0F * scale;
      if (target instanceof AbstractClientPlayerEntity player) {
         this.drawRoundHead(player.getSkin().body().texturePath(), x + 3.0F * scale, y + 3.0F * scale, head, ColorUtil.applyOpacity(-1, alpha));
      }

      float textX = x + 27.0F * scale;
      float textRight = x + width - 10.0F * scale;
      Font font = Fonts.inter_medium;
      String percent = String.format(Locale.ROOT, "%.0f%%", health * 100.0F);
      float percentSize = 6.2F * scale;
      float percentWidth = font.getWidth(percent, percentSize);
      font.draw(percent, textRight - percentWidth, y + 5.0F * scale, percentSize, interFace.getClientColor(alpha));
      this.drawName(target, textX, y + 4.0F * scale, textRight - percentWidth - 3.0F * scale, height, 7.0F * scale, alpha);
      this.drawBar(interFace, textX, y + 16.0F * scale, Math.max(1.0F, textRight - textX), 3.0F * scale, health, alpha);
   }

   private void renderRing(InterFace interFace, LivingEntity target, float x, float y, float width, float height, float scale, float alpha, float health) {
      WaterMark.drawPill(x, y, width, height, scale * 0.5F, alpha);
      float cx = x + 21.0F * scale;
      float cy = y + height * 0.5F;
      float radius = 15.0F * scale;
      float thick = 3.0F * scale;
      Render2D render = Client.get().render2D();
      render.flushAll();
      render.getCircleProgressPipeline().draw(cx, cy, radius, thick, 1.0F, ColorUtil.applyOpacity(-13289667, alpha));
      if (health > 0.001F) {
         render.getCircleProgressPipeline().draw(cx, cy, radius, thick, health, interFace.getClientColor(alpha));
      }

      render.getCircleProgressPipeline().flush();
      float head = 21.0F * scale;
      if (target instanceof AbstractClientPlayerEntity player) {
         this.drawRoundHead(player.getSkin().body().texturePath(), cx - head * 0.5F, cy - head * 0.5F, head, ColorUtil.applyOpacity(-1, alpha));
      }

      float textX = x + 43.0F * scale;
      this.drawName(target, textX, y + 9.0F * scale, x + width - 6.0F * scale, height, 8.2F * scale, alpha);
      Fonts.inter_medium.draw(this.infoText(target), textX, y + 21.0F * scale, 6.2F * scale, ColorUtil.applyOpacity(-6909276, alpha));
   }

   private void trackCombo(LivingEntity target) {
      if (target != this.comboTarget) {
         this.comboTarget = target;
         this.combo = 0;
      }

      if (target.hurtTime > this.lastTargetHurt) {
         this.combo++;
         this.comboAt = System.currentTimeMillis();
      }

      if (mc.player.hurtTime > this.lastSelfHurt) {
         this.combo = 0;
      }

      this.lastTargetHurt = target.hurtTime;
      this.lastSelfHurt = mc.player.hurtTime;
   }

   private void drawCounter(Font font, LivingEntity target, float right, float centerY, float scale, float alpha) {
      TargetHudModule module = Client.get().moduleManager().get(TargetHudModule.class);
      TargetHudModule.Pops pops = TargetHudModule.pops(target);
      boolean totems = module != null && module.counter.is("Totems") || (module == null || module.counter.is("Auto")) && pops != null;
      int count = pops == null ? 0 : pops.count();
      String value = totems ? (count > 0 ? "-" + count : "0") : String.valueOf(this.combo);
      String label = totems ? (count == 1 ? "Totem" : "Totems") : "Combo";
      long flashedAt = totems ? (pops == null ? 0L : pops.at()) : this.comboAt;
      float kick = flashedAt == 0L ? 0.0F : 1.0F - MathHelper.clamp((float)(System.currentTimeMillis() - flashedAt) / 550.0F, 0.0F, 1.0F);
      float eased = kick * kick * (3.0F - 2.0F * kick);
      float labelSize = 5.2F * scale;
      float labelWidth = font.getWidth(label, labelSize);
      font.draw(label, right - labelWidth, centerY - font.getHeight(labelSize) * 0.5F, labelSize, ColorUtil.applyOpacity(-6909276, alpha));
      float valueSize = 6.6F * scale * (1.0F + 0.1F * eased);
      int color = ColorUtil.interpolateColor2(-1052686, -41118, eased);
      float valueX = right - labelWidth - 2.5F * scale - font.getWidth(value, valueSize);
      font.draw(value, valueX, centerY - font.getHeight(valueSize) * 0.5F, valueSize, ColorUtil.applyOpacity(color, alpha));
   }

   private void drawItems(EventDisplay eventDisplay, LivingEntity target, float x, float y, float scale, float alpha) {
      float slotSize = 13.0F * scale;
      float gap = 1.5F * scale;
      int slotColor = ColorUtil.interpolateColor2(WaterMark.backgroundColor() | 0xFF000000, ColorUtil.client() | 0xFF000000, 0.16F);

      for (EquipmentSlot slot : ITEM_ORDER) {
         RenderUtil.Render2D.rect(x, y, slotSize, slotSize, ColorUtil.applyOpacity(slotColor, alpha), 3.5F * scale);
         ItemStack stack = target.getEquippedStack(slot);
         if (!stack.isEmpty()) {
            ItemRender.drawItemCenteredAntialiased(eventDisplay.getDrawContext(), stack, x + slotSize * 0.5F, y + slotSize * 0.5F, 0.6F * scale, alpha);
         }

         x += slotSize + gap;
      }
   }

   private void drawRoundHead(Identifier texture, float x, float y, float size, int color) {
      RenderUtil.Images.sharpTexture(texture, x, y, size, size, 0.125F, 0.125F, 0.25F, 0.25F, color, size * 0.5F);
      RenderUtil.Images.sharpTexture(texture, x, y, size, size, 0.625F, 0.125F, 0.75F, 0.25F, color, size * 0.5F);
   }

   private void drawHead(Identifier texture, float x, float y, float size, int color) {
      RenderUtil.Images.sharpTexture(texture, x, y, size, size, 0.125F, 0.125F, 0.25F, 0.25F, color, size * 0.15F);
      RenderUtil.Images.sharpTexture(texture, x, y, size, size, 0.625F, 0.125F, 0.75F, 0.25F, color, size * 0.15F);
   }

   private LivingEntity findTarget() {
      LivingEntity auraTarget = AttackAura.target;
      if (Client.get().moduleManager().get(AttackAura.class).isEnabled() && auraTarget != null && isValid(auraTarget)) {
         return auraTarget;
      } else if (mc.targetedEntity instanceof LivingEntity living && isValid(living)) {
         return living;
      } else {
         TargetHudModule module = Client.get().moduleManager().get(TargetHudModule.class);
         LivingEntity var4 = mc.player.getAttacking();
         if (module != null && module.threeD.getValue() && var4 instanceof LivingEntity && isValid(var4)) {
            return var4;
         } else {
            return mc.currentScreen instanceof ChatScreen ? mc.player : null;
         }
      }
   }

   private static boolean isValid(LivingEntity target) {
      return target.isAlive() && !target.isRemoved() && !(target instanceof PlayerEntity player && player.isSpectator());
   }

   private String protectedName(String name) {
      NameProtect protect = Client.get().moduleManager().get(NameProtect.class);
      return !protect.isEnabled() ? name : name.replace(mc.player.getName().getString(), protect.getProtectedName());
   }

   private void snapHealth(float value) {
      float clamped = MathHelper.clamp(value, 0.0F, 1.0F);
      this.renderedHealth = clamped;
      this.healthFrom = clamped;
      this.healthTo = clamped;
      this.healthAnimationStart = System.currentTimeMillis();
   }

   private float animateHealth(float target) {
      long now = System.currentTimeMillis();
      float clamped = MathHelper.clamp(target, 0.0F, 1.0F);
      if (Float.compare(clamped, this.healthTo) != 0) {
         this.renderedHealth = this.sampleHealth(now);
         this.healthFrom = this.renderedHealth;
         this.healthTo = clamped;
         this.healthAnimationStart = now;
      }

      this.renderedHealth = this.sampleHealth(now);
      return this.renderedHealth;
   }

   private float sampleHealth(long now) {
      float part = MathHelper.clamp((float)(now - this.healthAnimationStart) / 300.0F, 0.0F, 1.0F);
      float eased = part >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0 * part);
      return this.healthFrom + (this.healthTo - this.healthFrom) * eased;
   }

   private static Animation animation(float value) {
      return new Animation().setValue(value).setFromValue(value).setToValue(value).setDuration(1.0);
   }

   private static float animateVisibility(Animation animation, boolean visible) {
      float target = visible ? 1.0F : 0.0F;
      if (animation.getToValue() != target) {
         animation.run(target, 0.3F, Easings.EXPO_OUT, false);
      }

      animation.update();
      return animation.get();
   }
}
