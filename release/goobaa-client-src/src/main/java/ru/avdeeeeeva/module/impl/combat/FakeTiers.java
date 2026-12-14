package ru.avdeeeeeva.module.impl.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Formatting;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.text.MutableText;
import net.minecraft.text.TextColor;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;

@ModuleInfo(
   name = "Fake Tiers",
   category = Category.COMBAT,
   subcategory = Subcategory.OTHER,
   desc = "Shows fake PvP tiers for you or other players client-side."
)
@Environment(EnvType.CLIENT)
public class FakeTiers extends Module {
   public final ModeSetting applyTo = new ModeSetting(this, "Apply To", "You", "Others", "All");
   public final ModeSetting tier = new ModeSetting(this, "Tier", "HT1", "LT1", "HT2", "LT2", "HT3", "LT3", "HT4", "LT4", "HT5", "LT5", "Custom");
   public final StringSetting customTier = new StringSetting(this, "Custom Tier", "HT1");
   public final ModeSetting icon = new ModeSetting(
      this,
      "Icon",
      "None",
      "Vanilla",
      "Sword",
      "Axe",
      "Pot",
      "Mace",
      "UHC",
      "SMP",
      "Nethop",
      "Bed",
      "Bow",
      "Creeper",
      "Debuff",
      "Dia Crystal",
      "Dia SMP",
      "Elytra",
      "Manhunt",
      "Minecart",
      "OG Vanilla",
      "Speed",
      "Trident",
      "MCTiers",
      "Subtiers"
   );
   public final BooleanSetting tablist = new BooleanSetting(this, "Tablist", true);
   public final BooleanSetting nametags = new BooleanSetting(this, "Nametags", true);
   public final BooleanSetting chat = new BooleanSetting(this, "Chat", true);
   public final ColorSetting colorHT1 = new ColorSetting(this, "HT1 Color", -1525190);
   public final ColorSetting colorLT1 = new ColorSetting(this, "LT1 Color", -2772139);
   public final ColorSetting colorHT2 = new ColorSetting(this, "HT2 Color", -3877913);
   public final ColorSetting colorLT2 = new ColorSetting(this, "LT2 Color", -6248526);
   public final ColorSetting colorHT3 = new ColorSetting(this, "HT3 Color", -483494);
   public final ColorSetting colorLT3 = new ColorSetting(this, "LT3 Color", -3769534);
   public final ColorSetting colorHT4 = new ColorSetting(this, "HT4 Color", -8293222);
   public final ColorSetting colorLT4 = new ColorSetting(this, "LT4 Color", -10134663);
   public final ColorSetting colorHT5 = new ColorSetting(this, "HT5 Color", -7372120);
   public final ColorSetting colorLT5 = new ColorSetting(this, "LT5 Color", -10134663);
   public final ColorSetting colorCustom = new ColorSetting(this, "Custom Color", -22016);

   public String getTierString() {
      if (!"Custom".equalsIgnoreCase(this.tier.getValue())) {
         return this.tier.getValue();
      } else {
         String c = this.customTier.getValue();
         return c != null && !c.isEmpty() ? c : "HT1";
      }
   }

   public String getIconString() {
      String var1 = this.icon.getValue();

      return switch (var1) {
         case "Vanilla" -> "\ue708";
         case "Sword" -> "\ue706";
         case "Axe" -> "\ue701";
         case "Pot" -> "\ue704";
         case "Mace" -> "\ue702";
         case "UHC" -> "\ue707";
         case "SMP" -> "\ue705";
         case "Nethop" -> "\ue703";
         case "Bed" -> "\ue801";
         case "Bow" -> "\ue802";
         case "Creeper" -> "\ue803";
         case "Debuff" -> "\ue804";
         case "Dia Crystal" -> "\ue805";
         case "Dia SMP" -> "\ue806";
         case "Elytra" -> "\ue807";
         case "Manhunt" -> "\ue808";
         case "Minecart" -> "\ue809";
         case "OG Vanilla" -> "\ue810";
         case "Speed" -> "\ue811";
         case "Trident" -> "\ue812";
         case "MCTiers" -> "\ue901";
         case "Subtiers" -> "\ue902";
         default -> "";
      };
   }

   public int getTierColorRgb(String tierStr) {
      if (tierStr == null) {
         return 16777215;
      } else {
         String var2 = tierStr.toUpperCase().trim();

         return switch (var2) {
            case "HT1" -> this.colorHT1.getValue() & 16777215;
            case "LT1" -> this.colorLT1.getValue() & 16777215;
            case "HT2" -> this.colorHT2.getValue() & 16777215;
            case "LT2" -> this.colorLT2.getValue() & 16777215;
            case "HT3" -> this.colorHT3.getValue() & 16777215;
            case "LT3" -> this.colorLT3.getValue() & 16777215;
            case "HT4" -> this.colorHT4.getValue() & 16777215;
            case "LT4" -> this.colorLT4.getValue() & 16777215;
            case "HT5" -> this.colorHT5.getValue() & 16777215;
            case "LT5" -> this.colorLT5.getValue() & 16777215;
            default -> this.colorCustom.getValue() & 16777215;
         };
      }
   }

   public Text getTierComponent() {
      String t = this.getTierString();
      int color = this.getTierColorRgb(t);
      MutableText tierText = Text.literal(t).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(color)));
      String iconChar = this.getIconString();
      if (!iconChar.isEmpty()) {
         MutableText iconText = Text.literal(iconChar + " ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(16777215)));
         return Text.empty().append(iconText).append(tierText);
      } else {
         return tierText;
      }
   }

   public boolean shouldApply(PlayerListEntry entry) {
      if (this.isEnabled() && entry != null) {
         String mode = this.applyTo.getValue();
         if ("All".equalsIgnoreCase(mode)) {
            return true;
         } else if (mc.player == null) {
            return false;
         } else {
            boolean isSelf = false;
            if (entry.getProfile() != null) {
               if (entry.getProfile().id() != null) {
                  isSelf = mc.player.getUuid().equals(entry.getProfile().id());
               }

               if (!isSelf && entry.getProfile().name() != null) {
                  isSelf = entry.getProfile().name().equalsIgnoreCase(mc.player.getName().getString());
               }
            }

            if ("You".equalsIgnoreCase(mode)) {
               return isSelf;
            } else {
               return "Others".equalsIgnoreCase(mode) ? !isSelf : true;
            }
         }
      } else {
         return false;
      }
   }

   public boolean shouldApply(String playerName) {
      if (this.isEnabled() && playerName != null && !playerName.isEmpty()) {
         String mode = this.applyTo.getValue();
         if ("All".equalsIgnoreCase(mode)) {
            return true;
         } else if (mc.player == null) {
            return false;
         } else {
            boolean isSelf = playerName.equalsIgnoreCase(mc.player.getName().getString());
            if ("You".equalsIgnoreCase(mode)) {
               return isSelf;
            } else {
               return "Others".equalsIgnoreCase(mode) ? !isSelf : true;
            }
         }
      } else {
         return false;
      }
   }

   public Text formatPlayerText(Text original, PlayerListEntry entry) {
      if (original != null && this.shouldApply(entry)) {
         MutableText prefix = Text.empty()
            .append(this.getTierComponent())
            .append(Text.literal(" | ").setStyle(Style.EMPTY.withColor(Formatting.GRAY)));
         return Text.empty().append(prefix).append(original);
      } else {
         return original;
      }
   }

   public Text formatPlayerText(Text original, String playerName) {
      if (original != null && this.shouldApply(playerName)) {
         MutableText prefix = Text.empty()
            .append(this.getTierComponent())
            .append(Text.literal(" | ").setStyle(Style.EMPTY.withColor(Formatting.GRAY)));
         return Text.empty().append(prefix).append(original);
      } else {
         return original;
      }
   }

   public String formatNameString(String playerName) {
      if (!this.shouldApply(playerName)) {
         return playerName;
      } else {
         String iconChar = this.getIconString();
         String t = this.getTierString();
         String tag = iconChar.isEmpty() ? t : iconChar + " " + t;
         return tag + " | " + playerName;
      }
   }

   public Text formatChatText(Text original) {
      if (original != null && this.isEnabled() && this.chat.getValue()) {
         List<String> names = this.getTargetNames();
         if (names.isEmpty()) {
            return original;
         } else {
            List<FakeTiers.StyledCp> source = new ArrayList<>();
            original.visit((style, string) -> {
               string.codePoints().forEach(cp -> source.add(new FakeTiers.StyledCp(cp, style)));
               return Optional.empty();
            }, Style.EMPTY);
            String iconChar = this.getIconString();
            String t = this.getTierString();
            int tierColor = this.getTierColorRgb(t);
            Style iconStyle = Style.EMPTY.withColor(TextColor.fromRgb(16777215));
            Style tierStyle = Style.EMPTY.withColor(TextColor.fromRgb(tierColor));
            Style sepStyle = Style.EMPTY.withColor(Formatting.GRAY);
            List<FakeTiers.StyledCp> tag = new ArrayList<>();
            if (!iconChar.isEmpty()) {
               iconChar.codePoints().forEach(cp -> tag.add(new FakeTiers.StyledCp(cp, iconStyle)));
               tag.add(new FakeTiers.StyledCp(32, iconStyle));
            }

            t.codePoints().forEach(cp -> tag.add(new FakeTiers.StyledCp(cp, tierStyle)));
            " | ".codePoints().forEach(cp -> tag.add(new FakeTiers.StyledCp(cp, sepStyle)));
            List<int[]> targets = names.stream()
               .filter(n -> n != null && !n.isEmpty())
               .map(n -> n.codePoints().toArray())
               .sorted(Comparator.<int[]>comparingInt(a -> a.length).reversed())
               .toList();
            List<FakeTiers.StyledCp> result = new ArrayList<>(source.size() + 10);
            boolean changed = false;
            int i = 0;

            while (i < source.size()) {
               int[] matched = null;

               for (int[] tgt : targets) {
                  if (cpMatches(source, i, tgt)) {
                     matched = tgt;
                     break;
                  }
               }

               if (matched != null) {
                  boolean already = i >= 3 && source.get(i - 1).cp == 32 && source.get(i - 2).cp == 124 && source.get(i - 3).cp == 32;
                  if (!already) {
                     result.addAll(tag);
                  }

                  for (int j = 0; j < matched.length; j++) {
                     result.add(source.get(i + j));
                  }

                  i += matched.length;
                  changed = true;
               } else {
                  result.add(source.get(i++));
               }
            }

            if (!changed) {
               return original;
            } else {
               MutableText out = Text.empty().setStyle(original.getStyle());
               int ix = 0;

               while (ix < result.size()) {
                  Style s = result.get(ix).style;
                  StringBuilder sb = new StringBuilder();

                  do {
                     sb.appendCodePoint(result.get(ix).cp);
                     ix++;
                  } while (ix < result.size() && s.equals(result.get(ix).style));

                  out.append(Text.literal(sb.toString()).setStyle(s));
               }

               return out;
            }
         }
      } else {
         return original;
      }
   }

   private List<String> getTargetNames() {
      String self = mc.player != null ? mc.player.getName().getString() : "";
      String mode = this.applyTo.getValue();
      if ("You".equalsIgnoreCase(mode)) {
         return self.isEmpty() ? List.of() : List.of(self);
      } else {
         Set<String> names = new LinkedHashSet<>();
         if ("All".equalsIgnoreCase(mode) && !self.isEmpty()) {
            names.add(self);
         }

         ClientPlayNetworkHandler handler = mc.getNetworkHandler();
         if (handler != null) {
            for (PlayerListEntry e : handler.getPlayerList()) {
               if (e != null && e.getProfile() != null && e.getProfile().name() != null) {
                  String n = e.getProfile().name();
                  boolean isSelf = !self.isEmpty() && n.equalsIgnoreCase(self);
                  if ("All".equalsIgnoreCase(mode) || !isSelf && "Others".equalsIgnoreCase(mode)) {
                     names.add(n);
                  }
               }
            }
         }

         return names.stream().filter(nx -> !nx.isEmpty()).sorted(Comparator.comparingInt(String::length).reversed()).toList();
      }
   }

   private static boolean cpMatches(List<FakeTiers.StyledCp> src, int off, int[] tgt) {
      if (tgt.length != 0 && off + tgt.length <= src.size()) {
         for (int i = 0; i < tgt.length; i++) {
            if (Character.toLowerCase(src.get(off + i).cp) != Character.toLowerCase(tgt[i])) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   @Environment(EnvType.CLIENT)
   private record StyledCp(int cp, Style style) {
   }
}
