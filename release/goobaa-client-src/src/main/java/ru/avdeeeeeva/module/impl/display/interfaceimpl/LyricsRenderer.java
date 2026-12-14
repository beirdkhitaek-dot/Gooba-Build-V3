package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import dev.redstones.mediaplayerinfo.MediaInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gui.screen.ChatScreen;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.Scissor;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class LyricsRenderer {
   private static final float WIDTH = 332.0F;
   private static final float FONT = 20.0F;
   private static final float DIM = 0.34F;
   private final MusicHudRenderer music;
   private String trackKey = "";
   private double clock;
   private double drift;
   private long lastReported = Long.MIN_VALUE;
   private double baseLo = Double.NEGATIVE_INFINITY;
   private double baseHi = Double.POSITIVE_INFINITY;
   private boolean wasPlaying;
   private long lastFrame = System.nanoTime();
   private float visible;
   private LyricsService.Result lastFound;
   private float scroll = Float.NaN;
   private float[] emphasis = new float[0];
   private List<LyricsService.Line> layoutFor;
   private float layoutWidth = -1.0F;
   private float layoutSize = -1.0F;
   private final List<LyricsRenderer.LaidLine> laid = new ArrayList<>();

   public LyricsRenderer(MusicHudRenderer music) {
      this.music = music;
   }

   private static boolean supportedSource(String owner) {
      String o = owner.toLowerCase(Locale.ROOT);
      return o.contains("spotify")
         || o.contains("soundcloud")
         || o.contains("chrome")
         || o.contains("msedge")
         || o.contains("firefox")
         || o.contains("opera")
         || o.contains("brave")
         || o.contains("vivaldi");
   }

   public void onRender(DragSetting drag, InterFace interFace, float offsetSec) {
      long now = System.nanoTime();
      float dt = MathHelper.clamp((float)(now - this.lastFrame) / 1.0E9F, 0.0F, 0.1F);
      this.lastFrame = now;
      MediaInfo info = this.music.getMediaInfo();
      boolean source = this.music.hasMedia() && supportedSource(this.music.getOwner());
      LyricsService.Result result = source ? LyricsService.get(info.getTitle(), info.getArtist(), info.getDuration()) : null;
      boolean found = result != null && result.status() == LyricsService.Status.FOUND;
      if (found) {
         this.lastFound = result;
      }

      boolean editing = mc().currentScreen instanceof ChatScreen;
      boolean show = found || editing;
      float showTarget = show ? 1.0F : 0.0F;
      this.visible = this.visible + (showTarget - this.visible) * (1.0F - (float)Math.exp(-(show ? 12.0F : 9.0F) * dt));
      if (Math.abs(showTarget - this.visible) < 0.002F) {
         this.visible = showTarget;
      }

      float scale = 0.5F * interFace.sizeHud.getValue();
      float width = 332.0F * scale;
      float pad = 12.0F * scale;
      float size = 20.0F * scale;
      float rowH = size * 1.32F;
      float height = pad * 2.0F + rowH * 4.6F;
      drag.size.set(width, height);
      drag.active = this.visible > 0.01F;
      if (this.visible <= 0.01F) {
         this.scroll = Float.NaN;
      } else {
         this.updateClock(info, dt);
         double time = this.clock + offsetSec;
         float pop = smooth(this.visible);
         float alpha = pop;
         float shrink = (1.0F - pop) * 0.08F;
         float x = drag.position.x;
         float y = drag.position.y + (1.0F - pop) * 8.0F * scale;
         WaterMark.drawPill(x + width * shrink * 0.5F, y + height * shrink * 0.5F, width * (1.0F - shrink), height * (1.0F - shrink), scale, pop);
         int accent = interFace.getClientColor(1.0F);
         Font font = Fonts.inter_semi;
         LyricsService.Result shown = found ? result : this.lastFound;
         if (found || !editing && shown != null) {
            List<LyricsService.Line> lines = shown.lines();
            float textW = width - pad * 2.0F;
            this.layout(lines, font, size, textW, rowH);
            int current = -1;
            int i = 0;

            while (i < lines.size() && lines.get(i).start() <= time) {
               current = i++;
            }

            i = Math.max(0, current);
            LyricsRenderer.LaidLine focused = this.laid.get(i);
            float target = focused.top + focused.height * 0.5F;
            if (Float.isNaN(this.scroll) || Math.abs(target - this.scroll) > rowH * 12.0F) {
               this.scroll = target;
            }

            this.scroll = this.scroll + (target - this.scroll) * (1.0F - (float)Math.exp(-16.0F * dt));
            if (this.emphasis.length != lines.size()) {
               this.emphasis = new float[lines.size()];
            }

            float focusY = y + height * 0.46F;
            float innerTop = y + pad * 0.5F;
            float innerH = height - pad;
            Scissor.enable(x, innerTop, width, innerH, 2.0F);
            if (current < 0) {
               this.drawDots(x + pad, focusY - this.scroll + focused.top - rowH * 0.95F, size, accent, pop, lines.get(0).start() - time);
            }

            for (int ix = 0; ix < lines.size(); ix++) {
               LyricsRenderer.LaidLine line = this.laid.get(ix);
               this.emphasis[ix] = this.emphasis[ix]
                  + ((ix == current ? 1.0F : 0.0F) - this.emphasis[ix]) * (1.0F - (float)Math.exp(-(ix == current ? 30.0F : 10.0F) * dt));
               float top = focusY - this.scroll + line.top;
               if (!(top > y + height) && !(top + line.height < y)) {
                  float distance = Math.abs(top + line.height * 0.5F - focusY) / (height * 0.5F);
                  float fade = MathHelper.clamp(1.0F - distance * distance * 0.9F, 0.0F, 1.0F) * alpha;
                  if (!(fade <= 0.01F)) {
                     float emph = this.emphasis[ix];
                     float dimAlpha = fade * (0.34F + 0.1F * emph);

                     for (LyricsRenderer.LaidWord word : line.words) {
                        float wx = x + pad + word.x;
                        float wy = top + word.row * rowH;
                        float p = ix < current ? 1.0F : (ix > current ? 0.0F : word.source.progress(time));
                        float lift = ix == current ? (float)Math.sin(Math.PI * MathHelper.clamp(p, 0.0F, 1.0F)) * 1.4F * scale : 0.0F;
                        font.draw(word.source.text(), wx, wy - lift, size, ColorUtil.applyOpacity(-1, dimAlpha));
                        float bright = fade * emph;
                        if (p > 0.0F && bright > 0.01F) {
                           float sweep = word.width * smooth(p);
                           Scissor.enable(wx - 1.0F, wy - lift - 2.0F * scale, sweep + 1.0F, rowH + 4.0F * scale, 2.0F);
                           font.draw(word.source.text(), wx, wy - lift, size, ColorUtil.applyOpacity(-1, bright));
                           Scissor.disable();
                           if (p < 1.0F && ix == current) {
                              float barH = Math.max(1.0F, 1.6F * scale);
                              RenderUtil.Render2D.rect(wx, wy - lift + size * 1.12F, sweep, barH, ColorUtil.multAlpha(accent, 0.85F * bright), barH * 0.5F);
                           }
                        }
                     }
                  }
               }
            }

            Scissor.disable();
         } else {
            String message = result == null
               ? "Play something on Spotify or SoundCloud"
               : (
                  result.status() == LyricsService.Status.LOADING
                     ? "Finding lyrics" + ".".repeat(1 + (int)(System.currentTimeMillis() / 350L % 3L))
                     : "No synced lyrics for this song"
               );
            Font small = Fonts.inter_medium;
            float messageSize = 16.0F * scale;
            small.draw(
               message,
               x + (width - small.getWidth(message, messageSize)) * 0.5F,
               y + (height - small.getHeight(messageSize)) * 0.5F,
               messageSize,
               ColorUtil.applyOpacity(-6643544, pop)
            );
            this.scroll = Float.NaN;
         }
      }
   }

   private void drawDots(float x, float y, float size, int accent, float alpha, double untilFirst) {
      float dot = size * 0.32F;
      float leave = (float)MathHelper.clamp(untilFirst / 0.6, 0.0, 1.0);

      for (int i = 0; i < 3; i++) {
         float pulse = 0.35F + 0.65F * (float)(Math.sin(System.nanoTime() / 1.0E9 * 4.0 - i * 0.8) * 0.5 + 0.5);
         RenderUtil.Render2D.rect(x + i * dot * 1.9F, y + (size - dot) * 0.5F, dot, dot, ColorUtil.multAlpha(accent, pulse * alpha * leave), dot * 0.5F);
      }
   }

   private void updateClock(MediaInfo info, float dt) {
      String key = info.getTitle() + "\u0000" + info.getArtist();
      if (!key.equals(this.trackKey)) {
         this.trackKey = key;
         this.scroll = Float.NaN;
      }

      this.clock = this.music.songTime();
   }

   private void layout(List<LyricsService.Line> lines, Font font, float size, float maxWidth, float rowH) {
      if (lines != this.layoutFor || size != this.layoutSize || maxWidth != this.layoutWidth) {
         this.layoutFor = lines;
         this.layoutSize = size;
         this.layoutWidth = maxWidth;
         this.laid.clear();
         float space = font.getWidth(" ", size);
         float top = 0.0F;
         float gap = rowH * 0.32F;

         for (LyricsService.Line line : lines) {
            List<LyricsRenderer.LaidWord> words = new ArrayList<>();
            float cx = 0.0F;
            int row = 0;

            for (LyricsService.Word word : line.words()) {
               float w = font.getWidth(word.text(), size);
               if (cx > 0.0F && cx + w > maxWidth) {
                  row++;
                  cx = 0.0F;
               }

               words.add(new LyricsRenderer.LaidWord(word, cx, row, w));
               cx += w + space;
            }

            float h = (row + 1) * rowH;
            this.laid.add(new LyricsRenderer.LaidLine(top, h, words));
            top += h + gap;
         }
      }
   }

   private static float smooth(float value) {
      float v = MathHelper.clamp(value, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   private static MinecraftClient mc() {
      return MinecraftClient.getInstance();
   }

   @Environment(EnvType.CLIENT)
   private record LaidLine(float top, float height, List<LyricsRenderer.LaidWord> words) {
   }

   @Environment(EnvType.CLIENT)
   private record LaidWord(LyricsService.Word source, float x, int row, float width) {
   }
}
