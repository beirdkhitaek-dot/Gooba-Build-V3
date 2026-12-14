package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.api.settings.impl.RegionKeysSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.hud.HudElements;
import ru.avdeeeeeva.module.impl.display.hud.RegionMapElement;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class RegionMapHud implements element {
   private static final int GRID = 9;
   private static final Identifier PLAYER_ARROW = Identifier.of("client", "textures/arrow.png");
   private float displayedYaw;
   private long lastArrowFrame;
   private PlayerEntity trackedPlayer;
   private static final double REGION_SIZE = 50000.0;
   private static final double MAP_OFFSET = 225000.0;
   private static final int[][] REGIONS = new int[][]{
      {82, 5},
      {100, 3},
      {101, 3},
      {102, 3},
      {103, 2},
      {104, 2},
      {105, 2},
      {106, 2},
      {91, 2},
      {83, 5},
      {44, 3},
      {75, 3},
      {42, 3},
      {41, 2},
      {40, 2},
      {39, 2},
      {38, 2},
      {92, 2},
      {84, 5},
      {45, 3},
      {14, 3},
      {13, 3},
      {12, 2},
      {11, 2},
      {10, 2},
      {37, 2},
      {93, 2},
      {85, 5},
      {46, 5},
      {74, 5},
      {3, 3},
      {2, 2},
      {1, 2},
      {25, 2},
      {36, 2},
      {94, 2},
      {86, 4},
      {47, 4},
      {72, 4},
      {71, 4},
      {5, 2},
      {4, 2},
      {24, 2},
      {35, 2},
      {95, 2},
      {87, 4},
      {51, 1},
      {17, 1},
      {9, 0},
      {8, 0},
      {7, 0},
      {23, 0},
      {34, 0},
      {96, 2},
      {88, 4},
      {54, 1},
      {18, 1},
      {61, 0},
      {62, 0},
      {21, 0},
      {22, 0},
      {33, 0},
      {97, 0},
      {89, 0},
      {26, 1},
      {27, 0},
      {28, 0},
      {29, 0},
      {30, 0},
      {59, 0},
      {32, 0},
      {98, 0},
      {90, 0},
      {107, 1},
      {108, 1},
      {109, 1},
      {110, 1},
      {111, 1},
      {112, 1},
      {113, 1},
      {99, 0}
   };
   private static final String[] CONTINENTS = new String[]{"EU Central", "EU West", "NA East", "NA West", "Asia", "Oceania"};
   private static final int[][] CONTINENT_COLORS = new int[][]{{159, 206, 99}, {0, 166, 99}, {79, 173, 234}, {47, 110, 186}, {245, 194, 66}, {252, 136, 3}};
   private static final String[] ADVANCED_NAMES = new String[]{"Glitched (no RTP spots)", "Good for media / baltop", "Good for media / other bases"};
   private static final int[][] ADVANCED_COLORS = new int[][]{{190, 60, 220}, {70, 130, 220}, {170, 170, 170}};
   private static final int[] GLITCHED = new int[]{89, 90, 97};
   private static final int[] MEDIA_BALTOP = new int[]{4, 5, 8, 30};
   private static final int[] MEDIA_OTHER = new int[]{2, 7, 28, 29, 32, 34, 59, 86, 88, 98, 99, 109, 112, 113};
   private static final String[] LABELS = new String[REGIONS.length];
   private final float[] labelWidths = new float[REGIONS.length];
   private float labelWidthSize = -1.0F;
   private int footerX = Integer.MIN_VALUE;
   private int footerZ = Integer.MIN_VALUE;
   private String footerPosition;
   private String footerRegion;

   @Override
   public void onRender(DragSetting dragSetting, InterFace interFace) {
      float scale = interFace.sizeHud.getValue();
      float cell = rm().cellSize.getValue() * scale;
      float pad = 4.0F * scale;
      float mapSize = cell * 9.0F;
      boolean coordinates = rm().display.getValue("Coordinates");
      boolean labels = rm().display.getValue("Region Labels");
      boolean grid = rm().display.getValue("Grid");
      boolean indicator = rm().display.getValue("Player Indicator");
      boolean advanced = rm().advancedMap.getValue();
      int legendRows = labels ? (advanced ? rm().keys.keys().size() : CONTINENTS.length) : 0;
      float infoHeight = coordinates ? 18.0F * scale : 0.0F;
      float legendHeight = legendRows * 10.0F * scale;
      float footerGap = !coordinates && !labels ? 0.0F : 4.0F * scale;
      float width = Math.max(mapSize + pad * 2.0F, 122.0F * scale);
      float height = pad * 2.0F + mapSize + footerGap + infoHeight + legendHeight;
      float x = dragSetting.position.x;
      float y = dragSetting.position.y;
      float mapX = x + (width - mapSize) * 0.5F;
      float mapY = y + pad;
      float opacity = MathHelper.clamp(rm().opacity.getValue(), 0.1F, 1.0F);
      dragSetting.active = true;
      WaterMark.drawPill(x, y, width, height, 0.5F * scale);
      this.renderCells(mapX, mapY, cell, opacity, advanced, grid, rm().labelSize.getValue(), scale);
      if (indicator) {
         this.renderPlayer(mapX, mapY, cell, interFace);
      }

      float footerY = mapY + mapSize + footerGap;
      if (coordinates) {
         int bx = (int)mc.player.getX();
         int bz = (int)mc.player.getZ();
         if (bx != this.footerX || bz != this.footerZ || this.footerPosition == null) {
            this.footerX = bx;
            this.footerZ = bz;
            int region = this.currentRegion();
            this.footerPosition = "Position: X: " + bx + ", Z: " + bz;
            this.footerRegion = region == -1 ? "Current Region: Outside map" : "Current Region: " + region + " (" + this.continentName() + ")";
         }

         String position = this.footerPosition;
         String current = this.footerRegion;
         Fonts.sf_regular.draw(position, x + pad, footerY, 6.5F * scale, ColorUtil.getColor(245, 245, 248, 230));
         Fonts.sf_regular.draw(current, x + pad, footerY + 8.0F * scale, 6.5F * scale, ColorUtil.getColor(205, 202, 211, 220));
         footerY += infoHeight;
      }

      if (labels) {
         this.renderLegend(x + pad, footerY, scale, advanced);
      }

      dragSetting.size.set(width, height);
   }

   private void renderCells(float x, float y, float cell, float opacity, boolean advanced, boolean grid, float labelScale, float scale) {
      Font font = Fonts.sf_medium;
      float fontSize = Math.max(4.5F * scale, 6.25F * scale * labelScale);

      for (int row = 0; row < 9; row++) {
         for (int col = 0; col < 9; col++) {
            int index = row * 9 + col;
            int id = REGIONS[index][0];
            float inset = grid ? 0.65F * scale : 0.25F * scale;
            float cx = x + col * cell + inset;
            float cy = y + row * cell + inset;
            float size = cell - inset * 2.0F;
            int color;
            if (advanced) {
               RegionKeysSetting.Key key = rm().keys.keyFor(id);
               color = key == null
                  ? ColorUtil.getColor(255, 255, 255, Math.round(14.0F * opacity))
                  : ColorUtil.replAlpha(key.color, Math.round(225.0F * opacity));
            } else {
               int[] rgb = CONTINENT_COLORS[REGIONS[index][1]];
               color = ColorUtil.getColor(rgb[0], rgb[1], rgb[2], Math.round(225.0F * opacity));
            }

            RenderUtil.Render2D.rect(cx, cy, size, size, color, Math.min(2.5F * scale, size * 0.18F));
            String text = LABELS[index];
            float tx = x + col * cell + (cell - this.labelWidth(index, font, fontSize)) * 0.5F;
            float ty = y + row * cell + (cell - font.getHeight(fontSize)) * 0.5F - 0.35F * scale;
            font.draw(text, tx, ty, fontSize, ColorUtil.getColor(255, 255, 255, 238));
         }
      }
   }

   private float labelWidth(int index, Font font, float fontSize) {
      if (fontSize != this.labelWidthSize) {
         this.labelWidthSize = fontSize;

         for (int i = 0; i < LABELS.length; i++) {
            this.labelWidths[i] = font.getWidth(LABELS[i], fontSize);
         }
      }

      return this.labelWidths[index];
   }

   private void renderPlayer(float mapX, float mapY, float cell, InterFace interFace) {
      float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
      Vec3d position = mc.player.getLerpedPos(tickDelta);
      double mapPositionX = (position.x + 225000.0) / 50000.0;
      double mapPositionZ = (position.z + 225000.0) / 50000.0;
      if (!(mapPositionX < 0.0) && !(mapPositionX >= 9.0) && !(mapPositionZ < 0.0) && !(mapPositionZ >= 9.0)) {
         long now = System.nanoTime();
         float yaw = mc.player.getYaw();
         if (this.trackedPlayer == mc.player && this.lastArrowFrame != 0L && now - this.lastArrowFrame <= 500000000L) {
            float delta = Math.min(0.05F, (float)(now - this.lastArrowFrame) / 1.0E9F);
            this.displayedYaw = this.displayedYaw + MathHelper.wrapDegrees(yaw - this.displayedYaw) * (1.0F - (float)Math.exp(-20.0F * delta));
         } else {
            this.displayedYaw = yaw;
            this.trackedPlayer = mc.player;
         }

         this.lastArrowFrame = now;
         float size = rm().playerSize.getValue() * interFace.sizeHud.getValue();
         float centerX = mapX + (float)mapPositionX * cell;
         float centerY = mapY + (float)mapPositionZ * cell;
         Client.get().render2D().flushAll();
         Client.get()
            .render2D()
            .getTexturePipeline()
            .drawTexture(
               PLAYER_ARROW,
               centerX - size * 0.5F,
               centerY - size * 0.5F,
               size,
               size,
               0.0F,
               0.0F,
               1.0F,
               1.0F,
               new int[]{-1, -1, -1, -1},
               new float[]{0.0F, 0.0F, 0.0F, 0.0F},
               1.0F,
               this.displayedYaw + 180.0F
            );
         Client.get().render2D().flushAll();
      } else {
         this.lastArrowFrame = 0L;
      }
   }

   public static int regionId(int index) {
      return REGIONS[index][0];
   }

   private void renderLegend(float x, float y, float scale, boolean advanced) {
      if (advanced) {
         List<RegionKeysSetting.Key> keys = rm().keys.keys();

         for (int i = 0; i < keys.size(); i++) {
            RegionKeysSetting.Key key = keys.get(i);
            float rowY = y + i * 10.0F * scale;
            RenderUtil.Render2D.rect(x, rowY + 1.0F * scale, 7.0F * scale, 7.0F * scale, ColorUtil.replAlpha(key.color, 230), 2.0F * scale);
            Fonts.sf_regular
               .draw(key.name.isEmpty() ? "Unnamed" : key.name, x + 10.0F * scale, rowY + 1.15F * scale, 6.25F * scale, ColorUtil.getColor(235, 232, 240, 225));
         }
      } else {
         String[] names = CONTINENTS;
         int[][] colors = CONTINENT_COLORS;

         for (int i = 0; i < names.length; i++) {
            float rowY = y + i * 10.0F * scale;
            RenderUtil.Render2D.rect(
               x, rowY + 1.0F * scale, 7.0F * scale, 7.0F * scale, ColorUtil.getColor(colors[i][0], colors[i][1], colors[i][2], 230), 2.0F * scale
            );
            Fonts.sf_regular.draw(names[i], x + 10.0F * scale, rowY + 1.15F * scale, 6.25F * scale, ColorUtil.getColor(235, 232, 240, 225));
         }
      }
   }

   private int currentRegion() {
      int x = this.gridCoordinate(mc.player.getX());
      int z = this.gridCoordinate(mc.player.getZ());
      return x >= 0 && x < 9 && z >= 0 && z < 9 ? REGIONS[z * 9 + x][0] : -1;
   }

   private String continentName() {
      int x = this.gridCoordinate(mc.player.getX());
      int z = this.gridCoordinate(mc.player.getZ());
      return x >= 0 && x < 9 && z >= 0 && z < 9 ? CONTINENTS[REGIONS[z * 9 + x][1]] : "Unknown";
   }

   private int gridCoordinate(double value) {
      return (int)Math.floor((value + 225000.0) / 50000.0);
   }

   private double positiveModulo(double value, double divisor) {
      return value - Math.floor(value / divisor) * divisor;
   }

   private int[] advancedColor(int id) {
      if (this.contains(GLITCHED, id)) {
         return ADVANCED_COLORS[0];
      } else if (this.contains(MEDIA_BALTOP, id)) {
         return ADVANCED_COLORS[1];
      } else {
         return this.contains(MEDIA_OTHER, id) ? ADVANCED_COLORS[2] : null;
      }
   }

   private boolean contains(int[] values, int target) {
      for (int value : values) {
         if (value == target) {
            return true;
         }
      }

      return false;
   }

   private static RegionMapElement rm() {
      return HudElements.get(RegionMapElement.class);
   }

   static {
      for (int i = 0; i < REGIONS.length; i++) {
         LABELS[i] = String.valueOf(REGIONS[i][0]);
      }
   }
}
