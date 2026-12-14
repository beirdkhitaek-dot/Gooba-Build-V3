package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.ChatScreen;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.render.ItemRender;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.SkinCache;

@Environment(EnvType.CLIENT)
public class Notify implements element {
   private static final String ICON_NOTIFY = "\uea01";
   private static final int MAX_VISIBLE = 2;
   private final Map<NotificationManager.Entry, Notify.Card> cards = new IdentityHashMap<>();
   private final Notify.Card placeholder = new Notify.Card();
   private final Set<String> notifiedEffectExpiry = new HashSet<>();
   private final Map<String, Boolean> prevModuleStates = new HashMap<>();
   private boolean moduleStatesInitialized = false;
   private final Set<EquipmentSlot> armorNotified = new HashSet<>();
   private static EventDisplay context;
   private static final HudPanel.Lead LEAD = new HudPanel.Lead() {
      @Override
      public float width(HudPanel.Row row) {
         if (!(row.payload instanceof String) && !(row.payload instanceof Identifier)) {
            return row.payload instanceof ItemStack stack && !stack.isEmpty() ? 26.0F : 0.0F;
         } else {
            return 26.0F;
         }
      }

      @Override
      public void draw(HudPanel.Row row, float x, float y, float rowHeight, float scale, float alpha) {
         if (row.payload instanceof String headName) {
            Identifier skin = SkinCache.texture(headName);
            if (skin != null && !(alpha <= 0.01F)) {
               float size = 16.0F * scale;
               float headY = y + (rowHeight - size) * 0.5F;
               int color = ColorUtil.applyOpacity(-1, alpha);
               RenderUtil.Images.sharpTexture(skin, x, headY, size, size, 0.125F, 0.125F, 0.25F, 0.25F, color, size * 0.25F);
               RenderUtil.Images.sharpTexture(skin, x, headY, size, size, 0.625F, 0.125F, 0.75F, 0.25F, color, size * 0.25F);
            }
         } else if (row.payload instanceof Identifier icon) {
            if (!(alpha <= 0.01F)) {
               float size = 16.0F * scale;
               double t = System.currentTimeMillis() / 1000.0;
               float bob = (float)Math.abs(Math.sin(t * 9.0)) * -1.2F * scale;
               float lean = (float)Math.sin(t * 9.0) * 0.6F * scale;
               int color = ColorUtil.applyOpacity(-1, alpha);
               RenderUtil.Images.sharpTexture(icon, x + lean, y + (rowHeight - size) * 0.5F + bob, size, size, 0.0F, 0.0F, 1.0F, 1.0F, color, 0.0F);
            }
         } else if (row.payload instanceof ItemStack stack && !stack.isEmpty() && Notify.context != null && !(alpha <= 0.01F)) {
            float size = 16.0F * scale;
            ItemRender.drawItemCenteredAntialiased(Notify.context.getDrawContext(), stack, x + size * 0.5F, y + rowHeight * 0.5F, 1.0F * scale, alpha);
         }
      }
   };

   public void onTick(BooleanSetting notifModules, BooleanSetting notifArmor, BooleanSetting notifEffects) {
      if (mc.player != null && mc.world != null) {
         Collection<Module> allMods = Client.get().moduleManager().values();
         if (this.moduleStatesInitialized) {
            if (notifModules.getValue()) {
               for (Module m : allMods) {
                  if (m.getCategory() != Category.COSMETICS) {
                     boolean prev = this.prevModuleStates.getOrDefault(m.getName(), false);
                     boolean curr = m.isEnabled();
                     if (prev != curr) {
                        if (curr) {
                           NotificationManager.success(m.getBigName(), "enabled");
                        } else {
                           NotificationManager.failure(m.getBigName(), "disabled");
                        }
                     }

                     this.prevModuleStates.put(m.getName(), curr);
                  }
               }
            } else {
               for (Module mx : allMods) {
                  this.prevModuleStates.put(mx.getName(), mx.isEnabled());
               }
            }
         } else {
            for (Module mx : allMods) {
               this.prevModuleStates.put(mx.getName(), mx.isEnabled());
            }

            this.moduleStatesInitialized = true;
         }

         if (notifArmor.getValue()) {
            EquipmentSlot[] slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

            for (EquipmentSlot slot : slots) {
               ItemStack stack = mc.player.getEquippedStack(slot);
               if (!stack.isEmpty() && stack.getMaxDamage() != 0) {
                  float dur = 1.0F - (float)stack.getDamage() / stack.getMaxDamage();
                  if (dur < 0.1F && !this.armorNotified.contains(slot)) {
                     this.armorNotified.add(slot);

                     String slotName = switch (slot) {
                        case HEAD -> "Helmet";
                        case CHEST -> "Bib";
                        case LEGS -> "Leggings";
                        case FEET -> "Boots";
                        default -> slot.getName();
                     };
                     NotificationManager.post(slotName, "almost broken", "B", NotificationManager.COLOR_WARN, 5000L);
                  } else if (dur >= 0.1F) {
                     this.armorNotified.remove(slot);
                  }
               } else {
                  this.armorNotified.remove(slot);
               }
            }
         }

         if (notifEffects.getValue()) {
            for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
               String name = ((StatusEffect)effect.getEffectType().value()).getName().getString();
               int ticks = effect.getDuration();
               if (ticks > 0) {
                  if (ticks > 200) {
                     this.notifiedEffectExpiry.remove(name);
                  } else if (!this.notifiedEffectExpiry.contains(name)) {
                     this.notifiedEffectExpiry.add(name);
                     String label = effect.getAmplifier() > 0 ? name + " " + (effect.getAmplifier() + 1) : name;
                     NotificationManager.post(label, "about to end", "C", ColorUtil.replAlpha(ColorUtil.getClientColor1(0), 240), 3000L);
                  }
               }
            }
         }
      }
   }

   public void onRender(DragSetting drag, InterFace interFace, EventDisplay eventDisplay) {
      context = eventDisplay;
      List<NotificationManager.Entry> notifications = NotificationManager.entries();
      int shown = 0;

      for (int index = notifications.size() - 1; index >= 0; index--) {
         NotificationManager.Entry entry = notifications.get(index);
         if (!entry.removing && !entry.isExpired()) {
            if (++shown > 2) {
               entry.removing = true;
            }
         }
      }

      this.cards.values().forEach(cardx -> cardx.row.active = false);
      boolean any = false;

      for (NotificationManager.Entry entry : notifications) {
         if (entry.isExpired()) {
            entry.removing = true;
         }

         Notify.Card card = this.cards.computeIfAbsent(entry, key -> new Notify.Card());
         card.row.name = entry.description != null && !entry.description.isEmpty() ? entry.title + " " + entry.description : entry.title;
         card.row.payload = entry.headName != null ? entry.headName : (entry.effectTexture != null ? entry.effectTexture : entry.itemStack);
         card.row.alertColor = entry.alertColor;
         card.row.bar = true;
         card.row.barProgress = 1.0F - entry.getProgress();
         card.row.active = !entry.removing;
         if (card.row.active) {
            any = true;
         }
      }

      this.placeholder.row.active = !any && mc.currentScreen instanceof ChatScreen;
      this.placeholder.row.name = "Example Notification";
      this.placeholder.row.bar = true;
      this.placeholder.row.barProgress = preview();
      List<Notify.Card> stack = new ArrayList<>();
      stack.add(this.placeholder);

      for (int indexx = notifications.size() - 1; indexx >= 0; indexx--) {
         Notify.Card card = this.cards.get(notifications.get(indexx));
         if (card != null) {
            stack.add(card);
         }
      }

      float scale = 0.5F * interFace.sizeHud.getValue();
      float gap = 8.0F * scale;
      float x = drag.position.x;
      float y = drag.position.y;
      float widest = 0.0F;
      float total = 0.0F;
      float scaleFix = 2.0F / mc.getWindow().getScaleFactor();
      float centerX = mc.getWindow().getScaledWidth() / scaleFix * 0.5F;

      for (Notify.Card card : stack) {
         float cardX = card.panel.width() > 0.5F ? centerX - card.panel.width() * 0.5F : x;
         card.panel.renderAt(cardX, y + total, interFace, "\uea01", card.rows, LEAD);
         float visible = card.row.alpha;
         if (!(visible <= 0.01F)) {
            widest = Math.max(widest, card.panel.width());
            total += (card.panel.height() + gap) * visible;
         }
      }

      drag.active = true;
      drag.size.set(widest, Math.max(0.0F, total - gap));
      if (widest > 0.5F) {
         drag.position.x = centerX - widest * 0.5F;
      }

      this.cards.entrySet().removeIf(entry -> {
         if (!entry.getValue().row.active && !(entry.getValue().row.animation.get() > 0.01F)) {
            notifications.remove(entry.getKey());
            return true;
         } else {
            return false;
         }
      });
   }

   private static float preview() {
      long cycle = System.currentTimeMillis() % 3000L;
      return (float)cycle / 3000.0F;
   }

   @Override
   public void onRender(DragSetting drag, InterFace interFace) {
   }

   @Environment(EnvType.CLIENT)
   private static final class Card {
      private final HudPanel panel = new HudPanel();
      private final HudPanel.Row row = new HudPanel.Row();
      private final List<HudPanel.Row> rows = new ArrayList<>();

      private Card() {
         this.rows.add(this.row);
      }
   }
}
