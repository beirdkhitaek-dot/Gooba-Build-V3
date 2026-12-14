package ru.avdeeeeeva.module.impl.donut;

import java.util.List;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Identifier;
import net.minecraft.text.MutableText;
import net.minecraft.text.TextColor;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.StyleSpriteSource.Font;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Fake Ranks",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "Shows a fake Media / Staff / Developer rank on your name and in tab"
)
@Environment(EnvType.CLIENT)
public class FakeRanks extends Module {
   private static final StyleSpriteSource RANK_FONT = new Font(Identifier.of("client", "ranks"));
   private static final int STAFF_COLOR = 63878;
   private static final int DEV_COLOR = 10683385;
   private static final int MEDIA_COLOR = 16515236;
   public final ModeSetting rank = new ModeSetting(this, "Rank", "Staff", "Developer", "Media");
   public final BooleanSetting tab = new BooleanSetting(this, "Tab", true);
   public final BooleanSetting nametag = new BooleanSetting(this, "Name Tag", true);

   public static FakeRanks get() {
      return Instance.get(FakeRanks.class);
   }

   public boolean active() {
      return this.isEnabled() && mc.player != null;
   }

   public boolean isSelf(PlayerListEntry entry) {
      return entry != null && mc.player != null && entry.getProfile() != null && entry.getProfile().id().equals(mc.player.getUuid());
   }

   public MutableText icon() {
      return iconFor(this.rank.getValue());
   }

   public static MutableText iconFor(String rank) {
      return switch (rank) {
         case "Developer" -> Text.literal("★").setStyle(styled(10683385));
         case "Media" -> Text.literal("\ud83d\udcf9").setStyle(styled(16515236));
         default -> Text.literal("★").setStyle(styled(63878));
      };
   }

   private static Style styled(int rgb) {
      int shadow = 0xFF000000 | rgb >> 2 & 4144959;
      return Style.EMPTY.withColor(rgb).withShadowColor(shadow);
   }

   public Text decorate(Text name) {
      return name == null ? null : Text.empty().append(this.icon()).append(name);
   }

   public void reorder(List<PlayerListEntry> entries) {
      PlayerListEntry self = null;

      for (PlayerListEntry entry : entries) {
         if (this.isSelf(entry)) {
            self = entry;
            break;
         }
      }

      if (self != null) {
         entries.remove(self);
         int index = 0;
         String mode = this.rank.getValue();
         if (!mode.equals("Developer")) {
            int firstStaff = -1;
            int lastStarred = -1;

            for (int i = 0; i < entries.size(); i++) {
               FakeRanks.StarKind kind = starKind(entries.get(i));
               if (kind != FakeRanks.StarKind.NONE) {
                  lastStarred = i;
                  if (kind == FakeRanks.StarKind.STAFF && firstStaff < 0) {
                     firstStaff = i;
                  }
               }
            }

            if (mode.equals("Staff")) {
               index = firstStaff >= 0 ? firstStaff : lastStarred + 1;
            } else {
               index = lastStarred + 1;
            }
         }

         entries.add(Math.max(0, Math.min(index, entries.size())), self);
      }
   }

   private static FakeRanks.StarKind starKind(PlayerListEntry entry) {
      MutableText full = Text.empty();
      Team team = entry.getScoreboardTeam();
      if (team != null) {
         full.append(team.getPrefix());
      }

      full.append((Text)(entry.getDisplayName() != null ? entry.getDisplayName() : Text.literal(entry.getProfile().name())));
      FakeRanks.StarKind[] result = new FakeRanks.StarKind[]{FakeRanks.StarKind.NONE};
      full.visit((style, text) -> {
         String trimmed = text.stripLeading();
         if (trimmed.isEmpty()) {
            return Optional.empty();
         } else {
            int cp = trimmed.codePointAt(0);
            if (cp == 9733 || cp == 9734 || cp == 10026 || cp == 10027 || cp == 10025) {
               TextColor color = style.getColor();
               int rgb = color == null ? 16777215 : color.getRgb();
               int r = rgb >> 16 & 0xFF;
               int g = rgb >> 8 & 0xFF;
               int b = rgb & 0xFF;
               result[0] = r > g && b > g ? FakeRanks.StarKind.DEVELOPER : FakeRanks.StarKind.STAFF;
            }

            return Optional.of(Boolean.TRUE);
         }
      }, Style.EMPTY);
      return result[0];
   }

   private static enum StarKind {
      NONE,
      STAFF,
      DEVELOPER;
   }
}
