package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Item;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.registry.Registries;
import net.minecraft.entity.player.ItemCooldownManager.Entry;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.render.ItemRender;

@Environment(EnvType.CLIENT)
public class Cooldowns implements IMinecraft {
   private static final String ICON_COOLDOWNS = "\uea03";
   private static final float ITEM = 16.0F;
   private final HudPanel panel = new HudPanel();
   private final Map<Identifier, HudPanel.Row> cooldowns = new LinkedHashMap<>();
   private final HudPanel.Row placeholder = new HudPanel.Row();
   private final List<HudPanel.Row> ordered = new ArrayList<>();
   private static EventDisplay context;
   private static final HudPanel.Lead LEAD = new HudPanel.Lead() {
      @Override
      public float width(HudPanel.Row row) {
         return row.payload == null ? 0.0F : 26.0F;
      }

      @Override
      public void draw(HudPanel.Row row, float x, float y, float rowHeight, float scale, float alpha) {
         if (row.payload != null && Cooldowns.context != null && !(alpha <= 0.01F)) {
            float size = 16.0F * scale;
            ItemRender.drawItemCenteredAntialiased(
               Cooldowns.context.getDrawContext(), (ItemStack)row.payload, x + size * 0.5F, y + rowHeight * 0.5F, 1.0F * scale, alpha
            );
         }
      }
   };

   public void onRender(DragSetting dragSetting, InterFace interFace, EventDisplay eventDisplay) {
      if (mc.player != null) {
         context = eventDisplay;
         boolean chat = mc.currentScreen instanceof ChatScreen;
         this.cooldowns.values().forEach(rowx -> rowx.active = false);
         ItemCooldownManager manager = mc.player.getItemCooldownManager();
         boolean any = false;

         for (Map.Entry<Identifier, Entry> entry : manager.entries.entrySet()) {
            Item item = (Item)Registries.ITEM.get(entry.getKey());
            int remaining = Math.max(0, entry.getValue().endTick - manager.tick);
            HudPanel.Row row = this.cooldowns.computeIfAbsent(entry.getKey(), key -> new HudPanel.Row());
            row.payload = item.getDefaultStack();
            row.name = displayName(item);
            row.value = time(remaining);
            row.active = remaining > 0;
            if (row.active) {
               any = true;
            }
         }

         this.placeholder.active = !any && chat;
         this.placeholder.payload = Items.ENDER_PEARL.getDefaultStack();
         this.placeholder.name = "Ender Pearl";
         this.placeholder.value = "0:30";
         this.ordered.clear();
         this.ordered.add(this.placeholder);
         List<HudPanel.Row> live = new ArrayList<>(this.cooldowns.values());
         live.sort(Comparator.comparing(rowx -> rowx.name, String.CASE_INSENSITIVE_ORDER));
         this.ordered.addAll(live);
         this.panel.render(dragSetting, interFace, "\uea03", this.ordered, LEAD);
         this.cooldowns.entrySet().removeIf(entryx -> !entryx.getValue().active && entryx.getValue().animation.get() <= 0.01F);
      }
   }

   private static String displayName(Item item) {
      String name = item.getName().getString().toLowerCase(Locale.ROOT);
      return name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
   }

   private static String time(int ticks) {
      int seconds = Math.max(0, (ticks + 19) / 20);
      return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
   }
}
