package ru.avdeeeeeva.utils.other;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.component.DataComponentTypes;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class UseCooldowns implements IMinecraft {
   private static final int USE_TOLERANCE = 8;
   private static final UseCooldowns INSTANCE = new UseCooldowns();
   private static final Map<UUID, Map<UseCooldowns.Item, Long>> COOLDOWNS = new HashMap<>();
   private static final Map<UUID, UseCooldowns.Use> USING = new HashMap<>();
   private static final List<BiConsumer<PlayerEntity, UseCooldowns.Item>> LISTENERS = new ArrayList<>();
   private static EventUpdate lastTick;

   private UseCooldowns() {
   }

   public static void listen(BiConsumer<PlayerEntity, UseCooldowns.Item> listener) {
      LISTENERS.add(listener);
   }

   public static void tick(EventUpdate event) {
      if (event != lastTick) {
         lastTick = event;
         if (mc.player != null && mc.world != null) {
            Set<UUID> seen = new HashSet<>();

            for (PlayerEntity player : mc.world.getPlayers()) {
               if (player != mc.player) {
                  seen.add(player.getUuid());
                  UseCooldowns.Use use = USING.computeIfAbsent(player.getUuid(), u -> new UseCooldowns.Use());
                  boolean now = player.isUsingItem();
                  if (now && !use.active) {
                     ItemStack stack = player.getActiveItem();
                     if (stack.isEmpty()) {
                        stack = player.getMainHandStack();
                     }

                     if (stack.isEmpty()) {
                        stack = player.getOffHandStack();
                     }

                     use.stack = stack.copy();
                     use.ticks = 0;
                  }

                  if (now) {
                     use.ticks++;
                  }

                  if (!now && use.active) {
                     int max = use.stack.isEmpty() ? 0 : use.stack.getMaxUseTime(player);
                     if (max > 0 && use.ticks >= max - 8) {
                        consumed(player, use.stack);
                     }

                     use.stack = ItemStack.EMPTY;
                     use.ticks = 0;
                  }

                  use.active = now;
               }
            }

            USING.keySet().retainAll(seen);
            cleanup();
         }
      }
   }

   private static void consumed(PlayerEntity player, ItemStack stack) {
      if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
         trigger(player, UseCooldowns.Item.NOTCH);
      } else if (stack.isOf(Items.GOLDEN_APPLE)) {
         trigger(player, UseCooldowns.Item.GAPPLE);
      } else if (stack.isOf(Items.CHORUS_FRUIT)) {
         trigger(player, UseCooldowns.Item.CHORUS);
      } else if (stack.isOf(Items.DRIED_KELP)) {
         trigger(player, UseCooldowns.Item.KELP);
      } else if (stack.isOf(Items.NETHERITE_SCRAP)) {
         trigger(player, UseCooldowns.Item.SCRAP);
      } else if (stack.isOf(Items.POTION)) {
         PotionContentsComponent contents = (PotionContentsComponent)stack.get(DataComponentTypes.POTION_CONTENTS);
         if (contents == null) {
            return;
         }

         for (StatusEffectInstance effect : contents.getEffects()) {
            if (effect.getEffectType().value() == StatusEffects.INSTANT_HEALTH.value()) {
               trigger(player, UseCooldowns.Item.HEAL);
            }

            if (effect.getEffectType().value() == StatusEffects.NAUSEA.value()) {
               trigger(player, UseCooldowns.Item.NAUSEA);
            }
         }
      }
   }

   public static void trigger(PlayerEntity player, UseCooldowns.Item item) {
      COOLDOWNS.computeIfAbsent(player.getUuid(), u -> new EnumMap<>(UseCooldowns.Item.class)).put(item, System.currentTimeMillis() + item.seconds * 1000L);

      for (BiConsumer<PlayerEntity, UseCooldowns.Item> listener : LISTENERS) {
         listener.accept(player, item);
      }
   }

   public static int remaining(UUID uuid, UseCooldowns.Item item) {
      if (uuid == null) {
         return 0;
      } else {
         Map<UseCooldowns.Item, Long> map = COOLDOWNS.get(uuid);
         if (map == null) {
            return 0;
         } else {
            Long end = map.get(item);
            return end == null ? 0 : (int)Math.max(0.0, Math.ceil((end - System.currentTimeMillis()) / 1000.0));
         }
      }
   }

   public static Map<UseCooldowns.Item, Long> of(UUID uuid) {
      Map<UseCooldowns.Item, Long> map = uuid == null ? null : COOLDOWNS.get(uuid);
      return map == null ? Map.of() : map;
   }

   public static int players() {
      return COOLDOWNS.size();
   }

   public static String format(int seconds) {
      return String.format("%d:%02d", seconds / 60, seconds % 60);
   }

   private static void cleanup() {
      long now = System.currentTimeMillis();
      COOLDOWNS.values().forEach(map -> map.values().removeIf(end -> end <= now));
      COOLDOWNS.entrySet().removeIf(entry -> entry.getValue().isEmpty());
   }

   public static void clear() {
      COOLDOWNS.clear();
      USING.clear();
   }

   @Environment(EnvType.CLIENT)
   public static enum Buff {
      STRENGTH("Strength", StatusEffects.STRENGTH, -43691),
      SPEED("Speed", StatusEffects.SPEED, -11141121),
      RESISTANCE("Resist", StatusEffects.RESISTANCE, -7829249),
      REGENERATION("Regena", StatusEffects.REGENERATION, -43521),
      FIRE_RESISTANCE("Fireproof", StatusEffects.FIRE_RESISTANCE, -22016),
      ABSORPTION("Absorb", StatusEffects.ABSORPTION, -171);

      public final String label;
      public final RegistryEntry<StatusEffect> effect;
      public final int color;

      private Buff(String label, RegistryEntry<StatusEffect> effect, int color) {
         this.label = label;
         this.effect = effect;
         this.color = color;
      }
   }

   @Environment(EnvType.CLIENT)
   public static enum Item {
      NOTCH("Charka", 150, Items.ENCHANTED_GOLDEN_APPLE),
      GAPPLE("Gepl", 30, Items.GOLDEN_APPLE),
      HEAL("Khilka", 20, Items.POTION),
      NAUSEA("Nausea", 60, Items.POTION),
      CHORUS("Horus", 20, Items.CHORUS_FRUIT),
      KELP("Plast", 20, Items.DRIED_KELP),
      SCRAP("Ladder", 15, Items.NETHERITE_SCRAP);

      public final String label;
      public final int seconds;
      public final net.minecraft.item.Item icon;

      private Item(String label, int seconds, net.minecraft.item.Item icon) {
         this.label = label;
         this.seconds = seconds;
         this.icon = icon;
      }
   }

   @Environment(EnvType.CLIENT)
   private static class Use {
      boolean active;
      ItemStack stack = ItemStack.EMPTY;
      int ticks;
   }
}
