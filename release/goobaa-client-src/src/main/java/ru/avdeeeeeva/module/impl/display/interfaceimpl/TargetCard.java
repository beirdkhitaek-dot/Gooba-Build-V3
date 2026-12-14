package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.utils.NameProtect;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ItemRender;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class TargetCard implements IMinecraft {
   static final float HEIGHT = 46.0F;
   private static final float MIN_WIDTH = 142.0F;
   private static final float MAX_WIDTH = 200.0F;
   private static final float PAD = 7.0F;
   private static final float HEAD = 32.0F;
   private static final float TEXT_X = 47.0F;
   private static final float NAME_SIZE = 8.4F;
   private static final float HEALTH_SIZE = 7.6F;
   private static final float UNIT_SIZE = 5.6F;
   private static final float INFO_SIZE = 5.8F;
   private static final float ITEM = 9.0F;
   private static final float ITEM_GAP = 2.0F;
   private static final float BAR_HEIGHT = 4.0F;
   private static final long SWITCH_MS = 300L;
   private static final long TRAIL_HOLD_MS = 380L;
   private static final int TEXT = -986894;
   private static final int MUTED = -6645850;
   private static final int HURT = -42401;
   private static final EquipmentSlot[] ITEMS = new EquipmentSlot[]{
      EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND
   };
   private static final Identifier ZOMBIE = Identifier.ofVanilla("textures/entity/zombie/zombie.png");
   private static final Identifier HUSK = Identifier.ofVanilla("textures/entity/zombie/husk.png");
   private static final Identifier DROWNED = Identifier.ofVanilla("textures/entity/zombie/drowned.png");
   private static final Identifier SKELETON = Identifier.ofVanilla("textures/entity/skeleton/skeleton.png");
   private static final Identifier STRAY = Identifier.ofVanilla("textures/entity/skeleton/stray.png");
   private static final Identifier WITHER_SKELETON = Identifier.ofVanilla("textures/entity/skeleton/wither_skeleton.png");
   private static final Identifier BOGGED = Identifier.ofVanilla("textures/entity/skeleton/bogged.png");
   private final Animation widthAnim = new Animation().resetSmooth(142.0F);
   private float width = 142.0F;
   private LivingEntity shown;
   private LivingEntity incoming;
   private long switchAt;
   private boolean switching;
   private float health = 1.0F;
   private float trail = 1.0F;
   private float lastActual = 1.0F;
   private long trailHoldUntil;
   private long lastFrame;

   float width() {
      return this.width;
   }

   void update(LivingEntity target, float alpha) {
      long now = System.currentTimeMillis();
      float dt = this.lastFrame == 0L ? 0.0F : MathHelper.clamp((float)(now - this.lastFrame) / 1000.0F, 0.0F, 0.1F);
      this.lastFrame = now;
      if (target != null) {
         if (this.shown == null || alpha <= 0.05F) {
            this.shown = target;
            this.switching = false;
            this.snap(target);
         } else if (target != this.shown && !this.switching) {
            this.switching = true;
            this.switchAt = now;
            this.incoming = target;
         } else if (this.switching && target != this.incoming) {
            this.incoming = target;
         }

         if (this.switching) {
            float progress = (float)(now - this.switchAt) / 300.0F;
            if (progress >= 0.5F && this.shown != this.incoming) {
               this.shown = this.incoming;
               this.lastActual = fraction(this.shown);
               this.trail = 0.0F;
            }

            if (progress >= 1.0F) {
               this.switching = false;
            }
         }

         float actual = fraction(this.shown);
         if (actual < this.lastActual - 1.0E-4F) {
            this.trail = Math.max(this.trail, this.health);
            this.trailHoldUntil = now + 380L;
         }

         this.lastActual = actual;
         this.health = this.health + (actual - this.health) * (1.0F - (float)Math.exp(-dt * 14.0F));
         if (Math.abs(actual - this.health) < 5.0E-4F) {
            this.health = actual;
         }

         if (this.trail <= this.health) {
            this.trail = this.health;
         } else if (now >= this.trailHoldUntil) {
            this.trail = this.trail + (this.health - this.trail) * (1.0F - (float)Math.exp(-dt * 6.5F));
         }

         Font name = Fonts.interSemibold;
         float wanted = 47.0F + name.getWidth(this.name(), 8.4F) + 10.0F + this.healthWidth() + 7.0F + 1.0F;
         this.width = this.widthAnim.smooth(MathHelper.clamp(wanted, 142.0F, 200.0F), 6.0F);
      }
   }

   private void snap(LivingEntity target) {
      float value = fraction(target);
      this.health = value;
      this.trail = value;
      this.lastActual = value;
      this.trailHoldUntil = 0L;
   }

   void render(InterFace interFace, EventDisplay event, float x, float y, float scale, float alpha) {
      LivingEntity target = this.shown;
      if (target != null) {
         float grow = 0.94F + 0.06F * alpha;
         float s = scale * grow;
         float fullWidth = this.width * scale;
         float fullHeight = 46.0F * scale;
         float w = this.width * s;
         float h = 46.0F * s;
         x += (fullWidth - w) * 0.5F;
         y += (fullHeight - h) * 0.5F + (1.0F - alpha) * 3.0F * scale;
         int accent = interFace.getClientColor(1.0F) | 0xFF000000;
         WaterMark.drawPill(x, y, w, h, s * 0.75F, alpha);
         float content = alpha;
         float slide = 0.0F;
         if (this.switching) {
            float progress = MathHelper.clamp((float)(System.currentTimeMillis() - this.switchAt) / 300.0F, 0.0F, 1.0F);
            if (progress < 0.5F) {
               float out = smoothstep(progress / 0.5F);
               content = alpha * (1.0F - out);
               slide = -4.0F * out;
            } else {
               float in = smoothstep((progress - 0.5F) / 0.5F);
               content = alpha * in;
               slide = 4.0F * (1.0F - in);
            }
         }

         float hurt = MathHelper.clamp(target.hurtTime / 10.0F, 0.0F, 1.0F);
         this.drawFace(event, target, x + 7.0F * s, y + 7.0F * s, 32.0F * s, s, content, hurt);
         float textX = x + (47.0F + slide) * s;
         float right = x + w - 8.0F * s;
         Font nameFont = Fonts.interSemibold;
         Font font = Fonts.inter_medium;
         float rowY = y + 7.5F * s;
         float healthRight = right + slide * s;
         String unit = "hp";
         float unitWidth = font.getWidth(unit, 5.6F * s);
         String value = this.healthText();
         float valueWidth = nameFont.getWidth(value, 7.6F * s);
         int valueColor = ColorUtil.interpolateColor2(-986894, -42401, hurt);
         font.draw(unit, healthRight - unitWidth, rowY + 2.2F * s, 5.6F * s, ColorUtil.applyOpacity(-6645850, content));
         nameFont.draw(value, healthRight - unitWidth - 1.5F * s - valueWidth, rowY + 0.6F * s, 7.6F * s, ColorUtil.applyOpacity(valueColor, content));
         float nameRoom = healthRight - unitWidth - valueWidth - 8.0F * s - textX;
         nameFont.drawFadingText(this.name(), textX, rowY, Math.max(4.0F, nameRoom), ColorUtil.applyOpacity(-986894, content), 8.4F * s);
         float midY = y + 19.5F * s;
         String distance = String.format(Locale.ROOT, "%.1fm", mc.player.distanceTo(target));
         float distanceWidth = font.getWidth(distance, 5.8F * s);
         float infoY = midY + (9.0F * s - font.getHeight(5.8F * s)) * 0.5F;
         font.draw(distance, healthRight - distanceWidth, infoY, 5.8F * s, ColorUtil.applyOpacity(-6645850, content));
         float infoLeft = healthRight - distanceWidth;
         PlayerListEntry entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(target.getUuid());
         if (entry != null) {
            String ping = entry.getLatency() + "ms";
            float pingWidth = font.getWidth(ping, 5.8F * s);
            infoLeft -= pingWidth + 5.0F * s;
            font.draw(ping, infoLeft, infoY, 5.8F * s, ColorUtil.applyOpacity(-6645850, content * 0.8F));
         }

         float itemX = textX;

         for (EquipmentSlot slot : ITEMS) {
            ItemStack stack = target.getEquippedStack(slot);
            if (!stack.isEmpty()) {
               if (itemX + 9.0F * s > infoLeft - 4.0F * s) {
                  break;
               }

               ItemRender.drawItemCenteredAntialiased(event.getDrawContext(), stack, itemX + 9.0F * s * 0.5F, midY + 9.0F * s * 0.5F, 0.5625F * s, content);
               itemX += 11.0F * s;
            }
         }

         float barX = x + 47.0F * s;
         float barWidth = right - barX;
         float barHeight = 4.0F * s;
         float barY = y + 39.0F * s - barHeight;
         float radius = barHeight * 0.5F;
         RenderUtil.Render2D.rect(barX, barY, barWidth, barHeight, ColorUtil.applyOpacity(385875967, alpha), radius);
         float fill = barWidth * MathHelper.clamp(this.health, 0.0F, 1.0F);
         float trailWidth = barWidth * MathHelper.clamp(this.trail, 0.0F, 1.0F);
         if (trailWidth > fill + 0.3F) {
            int trailColor = ColorUtil.interpolateColor2(accent, -1, 0.65F);
            RenderUtil.Render2D.rect(barX, barY, trailWidth, barHeight, ColorUtil.applyOpacity(trailColor, alpha * 0.8F), Math.min(radius, trailWidth * 0.5F));
         }

         if (fill > 0.3F) {
            int start = ColorUtil.multDark(accent, 0.72F);
            float fillRadius = Math.min(radius, fill * 0.5F);
            RenderUtil.Render2D.glow(barX, barY, fill, barHeight, ColorUtil.applyOpacity(accent, alpha * 0.28F), fillRadius, 5.0F * s, 1.0F);
            RenderUtil.Render2D.gradientRect(
               barX,
               barY,
               fill,
               barHeight,
               new int[]{
                  ColorUtil.applyOpacity(start, alpha),
                  ColorUtil.applyOpacity(accent, alpha),
                  ColorUtil.applyOpacity(accent, alpha),
                  ColorUtil.applyOpacity(start, alpha)
               },
               fillRadius
            );
         }
      }
   }

   private void drawFace(EventDisplay event, LivingEntity target, float x, float y, float size, float s, float alpha, float hurt) {
      float kick = 1.0F - 0.06F * hurt;
      float inner = size * kick;
      float fx = x + (size - inner) * 0.5F;
      float fy = y + (size - inner) * 0.5F;
      float radius = 6.0F * s;
      int white = ColorUtil.applyOpacity(-1, alpha);
      boolean drawn = true;
      if (target instanceof AbstractClientPlayerEntity player) {
         Identifier skin = player.getSkin().body().texturePath();
         RenderUtil.Images.sharpTexture(skin, fx, fy, inner, inner, 0.125F, 0.125F, 0.25F, 0.25F, white, radius);
         RenderUtil.Images.sharpTexture(skin, fx, fy, inner, inner, 0.625F, 0.125F, 0.75F, 0.25F, white, radius);
      } else {
         Identifier wide = humanoid(target.getType());
         Identifier narrow = skeleton(target.getType());
         if (wide != null) {
            RenderUtil.Images.sharpTexture(wide, fx, fy, inner, inner, 0.125F, 0.125F, 0.25F, 0.25F, white, radius);
            RenderUtil.Images.sharpTexture(wide, fx, fy, inner, inner, 0.625F, 0.125F, 0.75F, 0.25F, white, radius);
         } else if (narrow != null) {
            RenderUtil.Images.sharpTexture(narrow, fx, fy, inner, inner, 0.125F, 0.25F, 0.25F, 0.5F, white, radius);
         } else {
            drawn = false;
            RenderUtil.Render2D.rect(fx, fy, inner, inner, ColorUtil.applyOpacity(352321535, alpha), radius);
            SpawnEggItem egg = SpawnEggItem.forEntity(target.getType());
            if (egg != null) {
               ItemRender.drawItemCenteredAntialiased(
                  event.getDrawContext(), new ItemStack(egg), fx + inner * 0.5F, fy + inner * 0.5F, inner * 0.62F / 16.0F, alpha
               );
            } else {
               String letter = this.name().isEmpty() ? "?" : this.name().substring(0, 1).toUpperCase(Locale.ROOT);
               float letterSize = inner * 0.5F;
               Font font = Fonts.interSemibold;
               font.draw(
                  letter,
                  fx + (inner - font.getWidth(letter, letterSize)) * 0.5F,
                  fy + (inner - font.getHeight(letterSize)) * 0.5F,
                  letterSize,
                  ColorUtil.applyOpacity(-6645850, alpha)
               );
            }
         }
      }

      if (drawn && hurt > 0.01F) {
         RenderUtil.Render2D.rect(fx, fy, inner, inner, ColorUtil.applyOpacity(-42401, alpha * 0.42F * hurt), radius);
      }
   }

   private static Identifier humanoid(EntityType<?> type) {
      if (type == EntityType.ZOMBIE) {
         return ZOMBIE;
      } else if (type == EntityType.HUSK) {
         return HUSK;
      } else {
         return type == EntityType.DROWNED ? DROWNED : null;
      }
   }

   private static Identifier skeleton(EntityType<?> type) {
      if (type == EntityType.SKELETON) {
         return SKELETON;
      } else if (type == EntityType.STRAY) {
         return STRAY;
      } else if (type == EntityType.WITHER_SKELETON) {
         return WITHER_SKELETON;
      } else {
         return type == EntityType.BOGGED ? BOGGED : null;
      }
   }

   private String healthText() {
      float value = this.health * maxHealth(this.shown);
      float rounded = Math.round(value);
      return Math.abs(value - rounded) < 0.05F ? String.valueOf((int)rounded) : String.format(Locale.ROOT, "%.1f", value);
   }

   private float healthWidth() {
      return Fonts.interSemibold.getWidth(this.healthText(), 7.6F) + 1.5F + Fonts.inter_medium.getWidth("hp", 5.6F);
   }

   private String name() {
      if (this.shown == null) {
         return "";
      } else {
         String name = this.shown.getName().getString();
         NameProtect protect = Client.get().moduleManager().get(NameProtect.class);
         return protect != null && protect.isEnabled() ? name.replace(mc.player.getName().getString(), protect.getProtectedName()) : name;
      }
   }

   private static float maxHealth(LivingEntity target) {
      return target == null ? 20.0F : Math.max(1.0F, target.getMaxHealth());
   }

   private static float fraction(LivingEntity target) {
      return target == null ? 0.0F : MathHelper.clamp(Math.max(0.0F, target.getHealth()) / maxHealth(target), 0.0F, 1.0F);
   }

   private static float smoothstep(float value) {
      float clamped = MathHelper.clamp(value, 0.0F, 1.0F);
      return clamped * clamped * (3.0F - 2.0F * clamped);
   }
}
