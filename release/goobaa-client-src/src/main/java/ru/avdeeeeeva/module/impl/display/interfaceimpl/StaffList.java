package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.PlayerListEntry;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
public class StaffList implements IMinecraft {
   private static final String ICON_STAFF = "\uea0c";
   private static final float HEAD = 16.0F;
   private static final Pattern NAME = Pattern.compile("^\\w{3,16}$");
   private static final int SPECTATOR_COLOR = -55256;
   private static final int ONLINE_COLOR = -12723068;
   private static final int SPECTATOR_DOT = -24786;
   private static final Set<Integer> STAR_CHARS = Set.of(9733, 9734, 42, 10025, 10026, 10027);
   private final HudPanel panel = new HudPanel();
   private final Map<String, HudPanel.Row> staff = new LinkedHashMap<>();
   private final HudPanel.Row placeholder = new HudPanel.Row();
   private final List<HudPanel.Row> ordered = new ArrayList<>();
   private static final HudPanel.Lead LEAD = new HudPanel.Lead() {
      @Override
      public float width(HudPanel.Row row) {
         return row.payload == null ? 0.0F : 26.0F;
      }

      @Override
      public void draw(HudPanel.Row row, float x, float y, float rowHeight, float scale, float alpha) {
         if (row.payload != null && !(alpha <= 0.01F)) {
            float size = 16.0F * scale;
            float headY = y + (rowHeight - size) * 0.5F;
            int color = ColorUtil.applyOpacity(-1, alpha);
            RenderUtil.Images.sharpTexture((Identifier)row.payload, x, headY, size, size, 0.125F, 0.125F, 0.25F, 0.25F, color, size * 0.25F);
            RenderUtil.Images.sharpTexture((Identifier)row.payload, x, headY, size, size, 0.625F, 0.125F, 0.75F, 0.25F, color, size * 0.25F);
         }
      }
   };
   private long lastScan;

   public void onRender(DragSetting dragSetting, InterFace interFace) {
      if (mc.player != null && mc.player.networkHandler != null) {
         boolean chat = mc.currentScreen instanceof ChatScreen;
         long now = System.currentTimeMillis();
         if (now - this.lastScan < 250L) {
            boolean anyActive = false;

            for (HudPanel.Row row : this.staff.values()) {
               anyActive |= row.active;
            }

            this.renderRows(dragSetting, interFace, !anyActive && chat);
            return;
         }

         this.lastScan = now;
         this.staff.values().forEach(rowx -> rowx.active = false);
         boolean any = false;

         for (PlayerListEntry entry : mc.player.networkHandler.getPlayerList()) {
            if (entry.getProfile() != null) {
               String name = entry.getProfile().name();
               if (name != null && NAME.matcher(name).matches()) {
                  String display = entry.getDisplayName() == null ? name : entry.getDisplayName().getString();
                  if (entry.getScoreboardTeam() != null) {
                     display = entry.getScoreboardTeam().getPrefix().getString() + display;
                  }

                  display = display.stripLeading();
                  boolean known = name.equalsIgnoreCase("DrDonutt") || name.equalsIgnoreCase("ArchivePedro2");
                  if (startsWithStar(display) || known) {
                     HudPanel.Row row = this.staff.computeIfAbsent(name, key -> new HudPanel.Row());
                     row.active = true;
                     row.payload = head(entry);
                     String stripped = stripLeadingStars(display);
                     row.name = stripped.isEmpty() ? name : stripped;
                     row.dot = true;
                     row.eyeTarget = 0.0F;
                     row.value = "";
                     any = true;
                  }
               }
            }
         }

         this.renderRows(dragSetting, interFace, !any && chat);
      }
   }

   private void renderRows(DragSetting dragSetting, InterFace interFace, boolean showPlaceholder) {
      for (HudPanel.Row row : this.staff.values()) {
         row.eye = 0.0F;
         row.dotColor = -12723068;
      }

      this.placeholder.active = showPlaceholder;
      this.placeholder.payload = null;
      this.placeholder.name = "Example";
      this.placeholder.value = "";
      this.placeholder.dot = true;
      this.placeholder.dotColor = -12723068;
      this.ordered.clear();
      this.ordered.add(this.placeholder);
      List<HudPanel.Row> live = new ArrayList<>(this.staff.values());
      live.sort(Comparator.comparing(rowx -> rowx.name, String.CASE_INSENSITIVE_ORDER));
      this.ordered.addAll(live);
      this.panel.render(dragSetting, interFace, "\uea0c", this.ordered, LEAD);
      this.staff.entrySet().removeIf(entryx -> !entryx.getValue().active && entryx.getValue().animation.get() <= 0.01F);
   }

   public static boolean isStaff(PlayerListEntry entry) {
      if (entry != null && entry.getProfile() != null) {
         String name = entry.getProfile().name();
         if (name != null && NAME.matcher(name).matches()) {
            String display = entry.getDisplayName() == null ? name : entry.getDisplayName().getString();
            if (entry.getScoreboardTeam() != null) {
               display = entry.getScoreboardTeam().getPrefix().getString() + display;
            }

            display = display.stripLeading();
            return startsWithStar(display) || name.equalsIgnoreCase("DrDonutt") || name.equalsIgnoreCase("ArchivePedro2");
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static Identifier headOf(PlayerListEntry entry) {
      return head(entry);
   }

   private static Identifier head(PlayerListEntry entry) {
      return entry.getSkinTextures() != null && entry.getSkinTextures().body() != null ? entry.getSkinTextures().body().texturePath() : null;
   }

   private static boolean startsWithStar(String value) {
      return value != null && !value.isEmpty() ? STAR_CHARS.contains(value.codePointAt(0)) : false;
   }

   private static String stripLeadingStars(String value) {
      if (value != null && !value.isEmpty()) {
         int index = 0;

         while (index < value.length()) {
            int codePoint = value.codePointAt(index);
            if (!STAR_CHARS.contains(codePoint)) {
               break;
            }

            index += Character.charCount(codePoint);
         }

         return index == 0 ? value : value.substring(index).stripLeading();
      } else {
         return value;
      }
   }
}
