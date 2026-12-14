package ru.avdeeeeeva.module.impl.donut;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.text.MutableText;
import net.minecraft.text.TextColor;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreAccess;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.number.BlankNumberFormat;
import net.minecraft.scoreboard.ScoreboardCriterion.RenderType;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.math.MoneyFmt;

@ModuleInfo(
   name = "Fake Stats",
   category = Category.DONUT,
   subcategory = Subcategory.OTHER,
   desc = "Replaces the sidebar with your own stats and current Goliath."
)
@Environment(EnvType.CLIENT)
public class FakeScoreboard extends Module {
   private static final String OBJECTIVE = "goobaa_fakesb";
   private static final String TEAM_PREFIX = "goobaa_sb_";
   private static final int GOLIATH_GRID = 9;
   private static final double GOLIATH_SIZE = 50000.0;
   private static final double GOLIATH_OFFSET = 225000.0;
   private static final int[] GOLIATHS = new int[]{
      82,
      100,
      101,
      102,
      103,
      104,
      105,
      106,
      91,
      83,
      44,
      75,
      42,
      41,
      40,
      39,
      38,
      92,
      84,
      45,
      14,
      13,
      12,
      11,
      10,
      37,
      93,
      85,
      46,
      74,
      3,
      2,
      1,
      25,
      36,
      94,
      86,
      47,
      72,
      71,
      5,
      4,
      24,
      35,
      95,
      87,
      51,
      17,
      9,
      8,
      7,
      23,
      34,
      96,
      88,
      54,
      18,
      61,
      62,
      21,
      22,
      33,
      97,
      89,
      26,
      27,
      28,
      29,
      30,
      59,
      32,
      98,
      90,
      107,
      108,
      109,
      110,
      111,
      112,
      113,
      99
   };
   public final StringSetting title = new StringSetting(this, "Title", ".gg/Goobaa");
   public final BooleanSetting tabMoney = new BooleanSetting(this, "Tab", true);
   public final BooleanSetting showMoney = new BooleanSetting(this, "Money", true);
   public final StringSetting money = new StringSetting(this, "Money Amount", "Best").setVisible(() -> this.showMoney.getValue() || this.tabMoney.getValue());
   public final BooleanSetting showShards = new BooleanSetting(this, "Shards", true);
   public final StringSetting shards = new StringSetting(this, "Shards Amount", "Client").setVisible(this.showShards::getValue);
   public final BooleanSetting showKills = new BooleanSetting(this, "Kills", true);
   public final StringSetting kills = new StringSetting(this, "Kills Amount", "67K").setVisible(this.showKills::getValue);
   public final BooleanSetting showDeaths = new BooleanSetting(this, "Deaths", true);
   public final StringSetting deaths = new StringSetting(this, "Deaths Amount", "-67").setVisible(this.showDeaths::getValue);
   public final BooleanSetting showGoliath = new BooleanSetting(this, "Goliath", true);
   private ScoreboardObjective ours;
   private ScoreboardObjective serverBoard;
   private final List<String> teams = new ArrayList<>();
   private long lastRefresh;
   private static final Pattern TAB_MONEY = Pattern.compile("\\$\\s*([0-9][0-9.,]*\\s?[KMBTQkmbtq]?)");
   private Text barsFor;
   private String barsKey;
   private Text bars;
   private Text tabFor;
   private String tabKey;
   private String tabMoneyFor;
   private Text tabResult;

   @Override
   protected void onEnable() {
      this.lastRefresh = 0L;
      this.rebuild();
   }

   @Override
   protected void onDisable() {
      this.teardown();
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         long now = System.currentTimeMillis();
         if (now - this.lastRefresh >= 1000L) {
            this.lastRefresh = now;
            this.rebuild();
         }
      } else {
         this.ours = null;
         this.serverBoard = null;
         this.teams.clear();
         this.lastRefresh = 0L;
      }
   }

   private void rebuild() {
      if (mc.world != null && mc.player != null) {
         Scoreboard board = mc.world.getScoreboard();
         ScoreboardObjective current = board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
         if (current != null && !"goobaa_fakesb".equals(current.getName())) {
            this.serverBoard = current;
         }

         this.dropTeams(board);
         ScoreboardObjective old = board.getNullableObjective("goobaa_fakesb");
         if (old != null) {
            try {
               board.removeObjective(old);
            } catch (Exception var11) {
            }
         }

         this.ours = board.addObjective(
            "goobaa_fakesb", ScoreboardCriterion.DUMMY, this.white(this.title.getValue()), RenderType.INTEGER, false, BlankNumberFormat.INSTANCE
         );
         board.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, this.ours);
         List<Text> lines = this.buildLines();

         for (int i = 0; i < lines.size(); i++) {
            String name = "goobaa_sb_" + i;
            this.teams.add(name);
            Team team = board.getTeam(name);
            if (team != null) {
               board.removeTeam(team);
            }

            team = board.addTeam(name);
            team.setPrefix(lines.get(i));
            String holder = "§" + Integer.toHexString(i);
            ScoreHolder scoreHolder = ScoreHolder.fromName(holder);
            ScoreAccess score = board.getOrCreateScore(scoreHolder, this.ours);
            score.setScore(lines.size() - i);
            score.setNumberFormat(BlankNumberFormat.INSTANCE);
            board.addScoreHolderToTeam(holder, team);
         }
      }
   }

   private List<Text> buildLines() {
      List<Text> lines = new ArrayList<>();
      if (this.showMoney.getValue()) {
         lines.add(this.colored("$ ", 65280).append(this.white(this.displayedMoney())));
      }

      if (this.showShards.getValue()) {
         lines.add(this.colored("★ ", 10814460).append(this.white(this.shards.getValue())));
      }

      if (this.showKills.getValue()) {
         lines.add(this.colored("\ud83d\udde1 ", 16711680).append(this.white(this.kills.getValue())));
      }

      if (this.showDeaths.getValue()) {
         lines.add(this.colored("☠ ", 16545539).append(this.white(this.deaths.getValue())));
      }

      if (this.showGoliath.getValue()) {
         lines.add(this.colored("⚑ ", 38655).append(this.white("Goliath : " + this.goliathLabel())));
      }

      if (lines.isEmpty()) {
         lines.add(Text.literal(" "));
      }

      return lines;
   }

   private String goliathLabel() {
      if (mc.player == null) {
         return "?";
      } else {
         int gridX = (int)Math.floor((mc.player.getX() + 225000.0) / 50000.0);
         int gridZ = (int)Math.floor((mc.player.getZ() + 225000.0) / 50000.0);
         return gridX >= 0 && gridX < 9 && gridZ >= 0 && gridZ < 9 ? String.valueOf(GOLIATHS[gridZ * 9 + gridX]) : "?";
      }
   }

   public Text tabText(Text original) {
      String money = this.money.getValue();
      if (original == this.tabFor && money.equals(this.tabMoneyFor) && this.tabResult != null) {
         return this.tabResult;
      } else {
         String key = original.getString();
         if (key.equals(this.tabKey) && money.equals(this.tabMoneyFor) && this.tabResult != null) {
            this.tabFor = original;
            return this.tabResult;
         } else {
            this.tabFor = original;
            this.tabKey = key;
            this.tabMoneyFor = money;
            this.tabResult = this.buildTabText(original);
            return this.tabResult;
         }
      }
   }

   private Text buildTabText(Text original) {
      List<String> parts = new ArrayList<>();
      List<Style> styles = new ArrayList<>();
      original.visit((style, str) -> {
         parts.add(str);
         styles.add(style);
         return Optional.empty();
      }, Style.EMPTY);
      String full = String.join("", parts);
      Matcher m = TAB_MONEY.matcher(full);
      if (!m.find()) {
         return original;
      } else {
         int start = m.start(1);
         int end = m.end(1);
         String fake = this.displayedMoney();
         MutableText out = Text.empty();
         int pos = 0;

         for (int i = 0; i < parts.size(); i++) {
            String s = parts.get(i);
            StringBuilder sb = new StringBuilder();

            for (int c = pos; c < pos + s.length(); c++) {
               if (c == start) {
                  sb.append(fake);
               }

               if (c < start || c >= end) {
                  sb.append(full.charAt(c));
               }
            }

            if (!sb.isEmpty()) {
               out.append(Text.literal(sb.toString()).setStyle(styles.get(i)));
            }

            pos += s.length();
         }

         return out;
      }
   }

   public Text blackBars(Text footer) {
      if (footer == this.barsFor && this.bars != null) {
         return this.bars;
      } else {
         String key = footer.getString();
         if (key.equals(this.barsKey) && this.bars != null) {
            this.barsFor = footer;
            return this.bars;
         } else {
            this.barsFor = footer;
            this.barsKey = key;
            this.bars = this.buildBlackBars(footer);
            return this.bars;
         }
      }
   }

   private static boolean icon(char ch) {
      return ch >= '\ue000' && ch <= '\uf8ff';
   }

   private Text buildBlackBars(Text footer) {
      List<List<String>> lineParts = new ArrayList<>();
      List<List<Style>> lineStyles = new ArrayList<>();
      lineParts.add(new ArrayList<>());
      lineStyles.add(new ArrayList<>());
      footer.visit((style, str) -> {
         String[] split = str.split("\n", -1);

         for (int ix = 0; ix < split.length; ix++) {
            if (ix > 0) {
               lineParts.add(new ArrayList<>());
               lineStyles.add(new ArrayList<>());
            }

            if (!split[ix].isEmpty()) {
               lineParts.get(lineParts.size() - 1).add(split[ix]);
               lineStyles.get(lineStyles.size() - 1).add(style);
            }
         }

         return Optional.empty();
      }, Style.EMPTY);
      MutableText out = Text.empty();
      String block = "█";
      int blockWidth = Math.max(1, mc.textRenderer.getWidth(block));

      for (int l = 0; l < lineParts.size(); l++) {
         if (l > 0) {
            out.append(Text.literal("\n"));
         }

         List<String> parts = lineParts.get(l);
         List<Style> styles = lineStyles.get(l);
         String plain = String.join("", parts);
         boolean hasIcon = false;

         for (int i = 0; i < plain.length() && !hasIcon; i++) {
            hasIcon = icon(plain.charAt(i));
         }

         if (!hasIcon && !plain.toLowerCase(Locale.ROOT).contains("discord")) {
            int width = mc.textRenderer.getWidth(plain);
            if (width > 0) {
               int count = (width + blockWidth - 1) / blockWidth;
               out.append(this.colored(block.repeat(count), 0));
            }
         } else {
            Style textStyle = null;

            for (int i = 0; i < parts.size(); i++) {
               String s = parts.get(i);
               StringBuilder icons = new StringBuilder();
               boolean words = false;

               for (int c = 0; c < s.length(); c++) {
                  if (icon(s.charAt(c))) {
                     icons.append(s.charAt(c));
                  } else if (!Character.isWhitespace(s.charAt(c))) {
                     words = true;
                  }
               }

               if (!icons.isEmpty()) {
                  out.append(Text.literal(icons.toString()).setStyle(styles.get(i)));
               }

               if (words && textStyle == null) {
                  textStyle = styles.get(i);
               }
            }

            out.append(Text.literal(" .gg/goobaa").setStyle(textStyle != null ? textStyle : Style.EMPTY.withColor(5793266)));
         }
      }

      return out;
   }

   private String displayedMoney() {
      Double base = MoneyFmt.parse(this.money.getValue());
      return base == null ? this.money.getValue() : MoneyFmt.format(Math.max(0.0, base));
   }

   private void teardown() {
      if (mc.world == null) {
         this.ours = null;
         this.teams.clear();
      } else {
         Scoreboard board = mc.world.getScoreboard();
         this.dropTeams(board);
         if (this.ours != null) {
            try {
               board.removeObjective(this.ours);
            } catch (Exception var6) {
            }

            this.ours = null;
         }

         ScoreboardObjective restore = null;
         if (this.serverBoard != null) {
            try {
               if (board.getNullableObjective(this.serverBoard.getName()) != null) {
                  restore = this.serverBoard;
               }
            } catch (Exception var5) {
            }
         }

         try {
            board.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, restore);
         } catch (Exception var4) {
         }

         this.serverBoard = null;
      }
   }

   private void dropTeams(Scoreboard board) {
      for (String name : this.teams) {
         try {
            Team team = board.getTeam(name);
            if (team != null) {
               board.removeTeam(team);
            }
         } catch (Exception var5) {
         }
      }

      this.teams.clear();
   }

   private MutableText colored(String text, int rgb) {
      return Text.literal(text).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)));
   }

   private MutableText white(String text) {
      return this.colored(text == null ? "" : text, 16777215);
   }
}
