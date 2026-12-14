package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import dev.redstones.mediaplayerinfo.IMediaSession;
import dev.redstones.mediaplayerinfo.MediaInfo;
import dev.redstones.mediaplayerinfo.MediaPlayerInfo;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gui.screen.ChatScreen;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easing;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.MediaTextureUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.Scissor;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.Fonts;
import ru.avdeeeeeva.utils.taskript.StopWatch;

@Environment(EnvType.CLIENT)
public class MusicHudRenderer implements element {
   private static final MediaInfo EMPTY = new MediaInfo("Track title", "Artist", new byte[0], 43L, 150L, false);
   private static final Easing BAKEK = value -> cubicBezier(value, 0.45, 1.45, 0.49, 1.15);
   private static final int BAR_COUNT = 31;
   private static final float DISC_SIZE = 100.0F;
   private static final float DISC_GAP = 8.0F;
   private static final float PANEL_WIDTH = 224.0F;
   private static final float PANEL_PADDING = 12.0F;
   private static final float INFO_HEIGHT = 52.0F;
   private static final float PANEL_GAP = 4.0F;
   private static final float ROW_HEIGHT = 36.0F;
   private static final float PROGRESS_GAP = 6.0F;
   private static final float PROGRESS_HEIGHT = 6.0F;
   private static final float TITLE_SIZE = 19.0F;
   private static final float ARTIST_SIZE = 15.0F;
   private static final float HUB_RING_SCALE = 0.26F;
   private static final float HUB_HOLE_SCALE = 0.1F;
   private static final int TITLE_COLOR = -1;
   private static final int ARTIST_COLOR = -6643544;
   private static final int TIME_COLOR = -1512723;
   private static final int DISC_BODY = -435483376;
   private static final int HUB_RING_COLOR = -489233166;
   private static final int HUB_HOLE_COLOR = -15591908;
   private static final int PROGRESS_TRACK = 1509949439;
   private ExecutorService executorService;
   private final StopWatch lastMedia = new StopWatch();
   private final float[] barTargets = new float[31];
   private final float[] barCurrent = new float[31];
   private final float[] barPhase = new float[31];
   private final float[] barSpeed = new float[31];
   private final MusicHudRenderer.AnimatedText positionAnimation = new MusicHudRenderer.AnimatedText();
   private final MusicHudRenderer.AnimatedText remainingAnimation = new MusicHudRenderer.AnimatedText();
   private final Animation visibilityAnimation = animation(0.0F);
   private volatile MediaInfo mediaInfo = EMPTY;
   private volatile IMediaSession session;
   private volatile String sessionOwner;
   private volatile long positionChangedNanos = System.nanoTime();
   private static final long SESSION_RESCAN_NANOS = 3000000000L;
   private static final long SESSION_MIN_GAP_NANOS = 2000000000L;
   private volatile long lastSessionScan;
   private final AtomicBoolean polling = new AtomicBoolean();
   private volatile String artworkSongKey = "";
   private volatile long lastArtworkTry;
   private long lastFrameNanos = System.nanoTime();
   private long lastBarUpdateNanos = System.nanoTime();
   private float playbackTransition;
   private float progressAnimation;
   private float waitingTime;
   private volatile Boolean pendingPlay;
   private volatile long pendingPlayAt;
   private String clockKey = "";
   private double clock;
   private long clockFrame = System.nanoTime();
   private long clockReported = Long.MIN_VALUE;
   private double baseLo = Double.NEGATIVE_INFINITY;
   private double baseHi = Double.POSITIVE_INFINITY;
   private boolean clockPlaying;
   private ExecutorService controlService;

   public MusicHudRenderer() {
      int middle = 15;

      for (int offset = 0; offset <= middle; offset++) {
         float phase = (float)(Math.random() * Math.PI * 2.0);
         float speed = 2.2F + (float)Math.random() * 2.6F;
         int left = middle - offset;
         int right = middle + offset;
         this.barPhase[left] = phase;
         this.barSpeed[left] = speed;
         this.barPhase[right] = phase;
         this.barSpeed[right] = speed;
      }
   }

   private synchronized ExecutorService executor() {
      if (this.executorService == null || this.executorService.isShutdown()) {
         this.executorService = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "goobaa-media-hud");
            thread.setDaemon(true);
            return thread;
         });
      }

      return this.executorService;
   }

   public void onTick() {
      if (mc.player != null && mc.world != null && this.polling.compareAndSet(false, true)) {
         this.executor().submit(() -> {
            try {
               long now = System.nanoTime();
               IMediaSession current = this.session;
               if (current == null || now - this.lastSessionScan > 3000000000L) {
                  if (now - this.lastSessionScan < 2000000000L) {
                     return;
                  }

                  this.lastSessionScan = now;
                  current = pickSession(fetchSessions());
               }

               if (current == null) {
                  this.session = null;
                  this.sessionOwner = null;
               } else {
                  MediaInfo info = safeMedia(current);
                  if (info != null && (!info.getTitle().isEmpty() || !info.getArtist().isEmpty())) {
                     this.session = current;
                     this.sessionOwner = safeOwner(current);
                     if (this.mediaInfo.getPosition() != info.getPosition() || !this.mediaInfo.getTitle().equals(info.getTitle())) {
                        this.positionChangedNanos = System.nanoTime();
                     }

                     String songKey = info.getTitle() + "|" + info.getArtist();
                     boolean newSong = !songKey.equals(this.artworkSongKey);
                     this.mediaInfo = info;
                     this.lastMedia.reset();
                     if (newSong || !MediaTextureUtil.hasArtwork()) {
                        long nowArt = System.nanoTime();
                        if (newSong || nowArt - this.lastArtworkTry > 2000000000L) {
                           this.lastArtworkTry = nowArt;
                           this.artworkSongKey = songKey;
                           MediaTextureUtil.updateArtwork(info.getArtworkPng());
                        }
                     }
                  } else {
                     this.session = null;
                     this.sessionOwner = null;
                  }
               }
            } catch (Throwable var12) {
               return;
            } finally {
               this.polling.set(false);
            }
         });
      }
   }

   private static List<IMediaSession> fetchSessions() {
      if (ru.avdeeeeeva.utils.other.PlatformUtil.isAndroid()) {
         return List.of();
      }

      try {
         List<IMediaSession> sessions = MediaPlayerInfo.Instance.getMediaSessions();
         return sessions == null ? List.of() : sessions;
      } catch (Throwable var11) {
         return List.of();
      }
   }

   private static MediaInfo safeMedia(IMediaSession session) {
      try {
         return session.getMedia();
      } catch (Throwable var2) {
         return null;
      }
   }

   private static String safeOwner(IMediaSession session) {
      try {
         String owner = session.getOwner();
         return owner == null ? "" : owner;
      } catch (Throwable var21) {
         return "";
      }
   }

   private static int sessionScore(IMediaSession session) {
      MediaInfo info = safeMedia(session);
      if (info == null) {
         return -1;
      } else {
         int score = 0;
         if (info.getPlaying()) {
            score += 4;
         }

         String owner = safeOwner(session).toLowerCase(Locale.ROOT);
         if (owner.contains("spotify")) {
            score += 2;
         }

         if (!info.getTitle().isEmpty() || !info.getArtist().isEmpty()) {
            score++;
         }

         return score;
      }
   }

   private static IMediaSession pickSession(List<IMediaSession> sessions) {
      IMediaSession best = null;
      int bestScore = -1;

      for (IMediaSession candidate : sessions) {
         if (candidate != null) {
            int score = sessionScore(candidate);
            if (score > bestScore) {
               bestScore = score;
               best = candidate;
            }
         }
      }

      return best;
   }

   @Override
   public void onRender(DragSetting dragSetting, InterFace interFace) {
      boolean visible = interFace.alwaysShow.getValue() || !this.lastMedia.finished(2000.0) || mc.currentScreen instanceof ChatScreen;
      float globalAlpha = animateVisibility(this.visibilityAnimation, visible ? 1.0F : 0.0F);
      float scale = 0.5F * interFace.sizeHud.getValue();
      float disc = 100.0F * scale;
      float panelW = 224.0F * scale;
      float infoH = 52.0F * scale;
      float rowH = 36.0F * scale;
      float panelsH = infoH + 4.0F * scale + rowH;
      float contentH = Math.max(disc, panelsH);
      float width = 332.0F * scale;
      float height = contentH + 12.0F * scale;
      dragSetting.active = visible || globalAlpha > 0.01F;
      dragSetting.size.set(width, height);
      if (!(globalAlpha <= 0.01F)) {
         float x = dragSetting.position.x;
         float y = dragSetting.position.y;
         float panelX = x + 108.0F * scale;
         float infoY = y + (contentH - panelsH) * 0.5F;
         float rowY = infoY + infoH + 4.0F * scale;
         float discY = y + (contentH - disc) * 0.5F;
         MediaInfo info = this.mediaInfo;
         int duration = Math.max(1, (int)info.getDuration());
         int position = MathHelper.clamp((int)this.songTime(), 0, duration);
         String positionText = formatDuration(position);
         String durationText = formatDuration(duration);
         this.positionAnimation.update(positionText);
         this.remainingAnimation.update(durationText);
         long nowNanos = System.nanoTime();
         float deltaSeconds = MathHelper.clamp((float)(nowNanos - this.lastFrameNanos) / 1.0E9F, 0.0F, 0.1F);
         this.lastFrameNanos = nowNanos;
         boolean playing = this.isPlaying();
         this.updateBars(deltaSeconds, playing);
         this.updatePlaybackTransition(deltaSeconds, playing);
         this.updateProgress(deltaSeconds, (float)position / duration);
         int accent = interFace.getClientColor(1.0F);
         WaterMark.drawPill(panelX, infoY, panelW, infoH, scale, globalAlpha);
         WaterMark.drawPill(panelX, rowY, panelW, rowH, scale, globalAlpha);
         RenderUtil.Render2D.rect(x, discY, disc, disc, ColorUtil.applyOpacity(-435483376, globalAlpha), disc * 0.5F);
         if (MediaTextureUtil.hasArtwork()) {
            RenderUtil.Images.texture(MediaTextureUtil.ARTWORK_ID, x, discY, disc, disc, 1.0F, disc * 0.5F, ColorUtil.getColor(255, globalAlpha));
         }

         float ring = disc * 0.26F;
         float hole = disc * 0.1F;
         RenderUtil.Render2D.rect(
            x + (disc - ring) * 0.5F, discY + (disc - ring) * 0.5F, ring, ring, ColorUtil.applyOpacity(-489233166, globalAlpha), ring * 0.5F
         );
         RenderUtil.Render2D.rect(
            x + (disc - hole) * 0.5F, discY + (disc - hole) * 0.5F, hole, hole, ColorUtil.applyOpacity(-15591908, globalAlpha), hole * 0.5F
         );
         float padding = 12.0F * scale;
         float textX = panelX + padding;
         float textW = panelW - padding * 2.0F;
         float titleSize = 19.0F * scale;
         float artistSize = 15.0F * scale;
         Scissor.enable(textX, infoY, textW, infoH, 2.0F);
         this.drawScrollingText(
            Fonts.inter_semi,
            info.getTitle(),
            textX,
            infoY + 18.0F * scale - Fonts.inter_semi.getHeight(titleSize) * 0.5F,
            textW,
            titleSize,
            ColorUtil.applyOpacity(-1, globalAlpha)
         );
         this.drawScrollingText(
            Fonts.inter_medium,
            info.getArtist(),
            textX,
            infoY + 38.0F * scale - Fonts.inter_medium.getHeight(artistSize) * 0.5F,
            textW,
            artistSize,
            ColorUtil.applyOpacity(-6643544, globalAlpha)
         );
         Scissor.disable();
         Font font = Fonts.inter_medium;
         float timeSize = 19.0F * scale;
         float positionWidth = font.getWidth(positionText, timeSize);
         float durationWidth = font.getWidth(durationText, timeSize);
         float rowCenterY = rowY + rowH * 0.5F;
         float timeY = rowCenterY - font.getHeight(timeSize) * 0.5F;
         font.draw(positionText, textX, timeY, timeSize, ColorUtil.applyOpacity(-1512723, globalAlpha));
         font.draw(durationText, textX + textW - durationWidth, timeY, timeSize, ColorUtil.applyOpacity(-1512723, globalAlpha));
         float waveX = textX + positionWidth + 8.0F * scale;
         float waveWidth = textW - positionWidth - durationWidth - 16.0F * scale;
         if (waveWidth > 0.0F) {
            float maxBarHeight = 18.0F * scale;
            float barGap = 2.4F * scale;
            float barWidth = 2.6F * scale;
            int visibleBars = Math.max(1, (int)((waveWidth + barGap) / (barWidth + barGap)));
            if (visibleBars % 2 == 0) {
               visibleBars--;
            }

            float totalBars = visibleBars * barWidth + (visibleBars - 1) * barGap;
            float barsStartX = waveX + (waveWidth - totalBars) * 0.5F;
            float centerX = waveX + waveWidth * 0.5F;
            int middleBar = visibleBars / 2;
            float transition = smooth(this.playbackTransition);
            float waveReveal = smooth((this.playbackTransition - 0.25F) / 0.75F);
            Scissor.enable(waveX, rowCenterY - maxBarHeight * 0.5F - 2.0F * scale, waveWidth, maxBarHeight + 4.0F * scale, 2.0F);

            for (int i = 0; i < visibleBars && transition > 0.0F; i++) {
               float progress = visibleBars == 1 ? 0.0F : (float)i / (visibleBars - 1);
               int sourceIndex = MathHelper.clamp(Math.round(progress * 30.0F), 0, 30);
               float targetHeight = Math.max(barWidth, this.barCurrent[sourceIndex] * maxBarHeight);
               float distance = middleBar == 0 ? 0.0F : (float)Math.abs(i - middleBar) / middleBar;
               float localReveal = smooth(waveReveal * 1.35F - distance * 0.35F);
               if (!(localReveal <= 0.001F)) {
                  float baseX = barsStartX + i * (barWidth + barGap);
                  float barX = MathHelper.lerp(localReveal, centerX - barWidth * 0.5F, baseX);
                  float barHeight = MathHelper.lerp(localReveal, barWidth, targetHeight);
                  RenderUtil.Render2D.rect(
                     barX, rowCenterY - barHeight * 0.5F, barWidth, barHeight, ColorUtil.multAlpha(accent, 0.85F * globalAlpha * localReveal), barWidth * 0.5F
                  );
               }
            }

            Scissor.disable();
         }

         float progressY = y + contentH + 6.0F * scale;
         float progressH = 6.0F * scale;
         float filled = width * MathHelper.clamp(this.progressAnimation, 0.0F, 1.0F);
         RenderUtil.Render2D.rect(x, progressY, width, progressH, ColorUtil.applyOpacity(1509949439, globalAlpha), progressH * 0.5F);
         if (filled > 0.5F) {
            RenderUtil.Render2D.rect(x, progressY, filled, progressH, ColorUtil.applyOpacity(accent, globalAlpha), progressH * 0.5F);
         }
      }
   }

   private void updateBars(float deltaSeconds, boolean playing) {
      long now = System.nanoTime();
      if ((now - this.lastBarUpdateNanos) / 1000000L >= 90L) {
         this.lastBarUpdateNanos = now;
         int middle = 15;

         for (int offset = 0; offset <= middle; offset++) {
            float falloff = 1.0F - (float)offset / (middle + 1) * 0.55F;
            float base = 0.15F + (float)Math.random() * 0.85F;
            float target = MathHelper.clamp(base * falloff, 0.04F, 1.0F);
            this.barTargets[middle - offset] = target;
            this.barTargets[middle + offset] = target;
         }
      }

      for (int i = 0; i < 31; i++) {
         this.barPhase[i] = this.barPhase[i] + this.barSpeed[i] * deltaSeconds;
         float wobble = playing ? (float)Math.sin(this.barPhase[i]) * 0.05F : -this.barTargets[i];
         float target = MathHelper.clamp(this.barTargets[i] + wobble, 0.03F, 1.0F);
         this.barCurrent[i] = this.barCurrent[i] + (target - this.barCurrent[i]) * MathHelper.clamp(deltaSeconds * 10.0F, 0.0F, 1.0F);
      }
   }

   private void updateProgress(float deltaSeconds, float target) {
      float clamped = MathHelper.clamp(target, 0.0F, 1.0F);
      if (Math.abs(clamped - this.progressAnimation) > 0.25F) {
         this.progressAnimation = clamped;
      } else {
         this.progressAnimation = this.progressAnimation + (clamped - this.progressAnimation) * (1.0F - (float)Math.exp(-9.0F * deltaSeconds));
      }
   }

   private void updatePlaybackTransition(float deltaSeconds, boolean playing) {
      float target = playing ? 1.0F : 0.0F;
      float interpolation = 1.0F - (float)Math.exp(-7.5F * deltaSeconds);
      this.playbackTransition = this.playbackTransition + (target - this.playbackTransition) * interpolation;
      if (Math.abs(target - this.playbackTransition) < 0.001F) {
         this.playbackTransition = target;
      }

      this.waitingTime += deltaSeconds;
   }

   private void drawWaiting(Font font, float centerX, float y, float collapse, float alpha, float fontSize, float scale, int clientColor) {
      String waiting = "waiting";
      String fullText = waiting + "...";
      float fullWidth = font.getWidth(fullText, fontSize);
      float scaleX = Math.max(0.02F, 1.0F - collapse);
      float clipWidth = Math.max(scale, fullWidth * scaleX);
      Scissor.enable(centerX - clipWidth / 2.0F, y - 2.0F * scale, clipWidth, fontSize + 4.0F * scale);
      float startX = centerX - fullWidth / 2.0F;
      font.draw(waiting, startX, y, fontSize, ColorUtil.multAlpha(clientColor, alpha));

      for (int dot = 0; dot < 3; dot++) {
         float pulse = 0.3F + 0.7F * ((float)Math.sin(this.waitingTime * 4.2F - dot * 0.85F) * 0.5F + 0.5F);
         font.draw(".", startX + font.getWidth(waiting + ".".repeat(dot), fontSize), y, fontSize, ColorUtil.multAlpha(clientColor, alpha * pulse));
      }

      Scissor.disable();
   }

   private void drawScrollingText(Font font, String text, float x, float y, float width, float size, int color) {
      String value = text == null ? "" : text;
      String separation = "  |  ";
      float textWidth = font.getWidth(value + separation, size);
      if (textWidth - width < 10.0F) {
         font.draw(value, x, y, size, color);
      } else {
         int speed = Math.max(1, (int)(textWidth * 75.0F));
         float offset = (float)MathHelper.clamp(System.currentTimeMillis() % speed * Math.PI / speed, 0.0, 1.0) * textWidth;
         font.draw(value + separation + value, x - offset, y, size, color);
      }
   }

   public MediaInfo getMediaInfo() {
      return this.mediaInfo;
   }

   public String getOwner() {
      String owner = this.sessionOwner;
      return this.session != null && owner != null ? owner : "";
   }

   public long positionChangedNanos() {
      return this.positionChangedNanos;
   }

   public boolean isPlaying() {
      if (this.session == null) {
         return false;
      } else {
         if (this.pendingPlay != null && System.nanoTime() - this.pendingPlayAt < 3000000000L) {
            if (this.mediaInfo.getPlaying() != this.pendingPlay) {
               return this.pendingPlay;
            }

            this.pendingPlay = null;
         }

         return this.mediaInfo.getPlaying();
      }
   }

   public synchronized double songTime() {
      long nowNanos = System.nanoTime();
      double dt = Math.min(0.25, Math.max(0.0, (nowNanos - this.clockFrame) / 1.0E9));
      this.clockFrame = nowNanos;
      MediaInfo info = this.mediaInfo;
      String key = info.getTitle() + "|" + info.getArtist();
      long reported = info.getPosition();
      boolean playing = this.isPlaying();
      if (!key.equals(this.clockKey)) {
         this.clockKey = key;
         this.clock = reported;
         this.clockReported = reported;
         this.baseLo = Double.NEGATIVE_INFINITY;
         this.baseHi = Double.POSITIVE_INFINITY;
         this.clockPlaying = playing;
         return this.clock;
      } else {
         if (playing != this.clockPlaying) {
            this.clockPlaying = playing;
            this.baseLo = Double.NEGATIVE_INFINITY;
            this.baseHi = Double.POSITIVE_INFINITY;
            this.clockReported = reported;
         }

         if (playing) {
            this.clock += dt;
         }

         if (reported != this.clockReported) {
            this.clockReported = reported;
            if (playing) {
               double seen = this.positionChangedNanos / 1.0E9 - 0.025;
               double lo = Math.max(this.baseLo, reported - seen);
               double hi = Math.min(this.baseHi, reported + 1.0 - seen);
               if (lo > hi + 0.3) {
                  lo = reported - seen;
                  hi = reported + 1.0 - seen;
               } else if (lo > hi) {
                  lo = hi = (lo + hi) * 0.5;
               }

               this.baseLo = lo;
               this.baseHi = hi;
            } else if (Math.abs(reported + 0.5 - this.clock) > 1.5) {
               this.clock = reported;
            }
         }

         if (playing && this.baseHi - this.baseLo <= 1.0) {
            double diff = nowNanos / 1.0E9 + (this.baseLo + this.baseHi) * 0.5 - this.clock;
            if (Math.abs(diff) > 1.5) {
               this.clock += diff;
            } else {
               this.clock = this.clock + diff * Math.min(1.0, dt * 4.0);
            }
         }

         return Math.max(0.0, this.clock);
      }
   }

   public boolean hasMedia() {
      return this.session != null && !this.lastMedia.finished(2000.0);
   }

   public void shutdown() {
      if (this.executorService != null) {
         this.executorService.shutdownNow();
      }

      if (this.controlService != null) {
         this.controlService.shutdownNow();
      }

      this.session = null;
      this.sessionOwner = null;
      this.mediaInfo = EMPTY;
      this.polling.set(false);
      MediaTextureUtil.reset();
   }

   public void previous() {
      this.control(IMediaSession::previous);
   }

   public void playPause() {
      if (this.session != null) {
         boolean play = !this.isPlaying();
         this.pendingPlay = play;
         this.pendingPlayAt = System.nanoTime();
         this.control(play ? IMediaSession::play : IMediaSession::pause);
      }
   }

   public void next() {
      this.control(IMediaSession::next);
   }

   private ExecutorService controlExecutor() {
      if (this.controlService == null || this.controlService.isShutdown()) {
         this.controlService = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "goobaa-media-control");
            thread.setDaemon(true);
            return thread;
         });
      }

      return this.controlService;
   }

   private void control(Consumer<IMediaSession> action) {
      IMediaSession current = this.session;
      if (current != null) {
         String owner = this.sessionOwner;
         String title = this.mediaInfo.getTitle();
         this.controlExecutor().submit(() -> {
            try {
               action.accept(current);
            } catch (Throwable var11) {
               try {
                  IMediaSession fresh = null;

                  for (IMediaSession candidate : fetchSessions()) {
                     if (candidate != null && (owner == null || owner.isEmpty() || owner.equals(safeOwner(candidate)))) {
                        MediaInfo info = safeMedia(candidate);
                        if (fresh == null || info != null && info.getTitle().equals(title)) {
                           fresh = candidate;
                        }
                     }
                  }

                  if (fresh != null) {
                     this.session = fresh;
                     action.accept(fresh);
                  }
               } catch (Throwable var10) {
               }
            }
         });
      }
   }

   private static float smooth(float value) {
      float clamped = MathHelper.clamp(value, 0.0F, 1.0F);
      return clamped * clamped * (3.0F - 2.0F * clamped);
   }

   private static String formatDuration(int seconds) {
      return seconds / 60 + ":" + String.format("%02d", seconds % 60);
   }

   private static Animation animation(float value) {
      return new Animation().setValue(value).setPrevValue(value).setFromValue(value).setToValue(value).setDuration(1.0);
   }

   private static float animateVisibility(Animation animation, float target) {
      animation.run(target, 0.2F, Easings.QUAD_OUT, true);
      animation.update();
      return animation.get();
   }

   private static double cubicBezier(double progress, double x1, double y1, double x2, double y2) {
      if (progress <= 0.0) {
         return 0.0;
      } else if (progress >= 1.0) {
         return 1.0;
      } else {
         double value = progress;

         for (int i = 0; i < 8; i++) {
            double inverse = 1.0 - value;
            double x = 3.0 * inverse * inverse * value * x1 + 3.0 * inverse * value * value * x2 + value * value * value;
            double derivative = 3.0 * (inverse * (1.0 - 3.0 * value) * x1 + (2.0 * value - 3.0 * value * value) * x2) + 3.0 * value * value;
            if (Math.abs(x - progress) < 1.0E-5 || Math.abs(derivative) < 1.0E-6) {
               break;
            }

            value = Math.max(0.0, Math.min(1.0, value - (x - progress) / derivative));
         }

         double inverse = 1.0 - value;
         return 3.0 * inverse * inverse * value * y1 + 3.0 * inverse * value * value * y2 + value * value * value;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class AnimatedText {
      private static final float TRAVEL = 4.0F;
      private static final float BLUR_OFFSET = 0.45F;
      private final Animation animation = MusicHudRenderer.animation(1.0F);
      private String previous = "";
      private String current = "";

      private void update(String value) {
         String pending = value == null ? "" : value;
         if (this.current.isEmpty()) {
            this.previous = pending;
            this.current = pending;
            this.animation.set(1.0);
         } else if (!this.animation.isAlive() && !pending.equals(this.current)) {
            this.previous = this.current;
            this.current = pending;
            this.animation.set(0.0);
            this.animation.run(1.0, 0.24F, MusicHudRenderer.BAKEK, false);
         }

         this.animation.update();
      }

      private float getWidth(Font font, float size) {
         return Math.max(font.getWidth(this.previous, size), font.getWidth(this.current, size));
      }

      private void draw(Font font, float anchorX, float y, boolean rightAligned, float size, int color, float alpha, float scale) {
         float previousX = rightAligned ? anchorX - font.getWidth(this.previous, size) : anchorX;
         float currentX = rightAligned ? anchorX - font.getWidth(this.current, size) : anchorX;
         float value = this.animation.get();
         if (!this.previous.equals(this.current) && this.animation.isAlive()) {
            float incomingAlpha = MathHelper.clamp(value, 0.0F, 1.0F) * alpha;
            float outgoingAlpha = MathHelper.clamp(1.0F - value, 0.0F, 1.0F) * alpha;
            int fixedPrefix = this.fixedPrefixLength();
            int shift = this.previous.length() - this.current.length();
            boolean[] previousDrawn = new boolean[this.previous.length()];

            for (int currentIndex = 0; currentIndex < this.current.length(); currentIndex++) {
               int previousIndex = currentIndex < fixedPrefix ? currentIndex : currentIndex + shift;
               boolean hasPrevious = previousIndex >= fixedPrefix && previousIndex < this.previous.length();
               char currentCharacter = this.current.charAt(currentIndex);
               char previousCharacter = hasPrevious ? this.previous.charAt(previousIndex) : 0;
               float characterX = currentX + font.getWidth(this.current.substring(0, currentIndex), size);
               if (hasPrevious) {
                  previousDrawn[previousIndex] = true;
               }

               if (hasPrevious && previousCharacter == currentCharacter) {
                  this.drawCharacter(font, currentCharacter, characterX, y, size, color, alpha);
               } else {
                  if (Character.isDigit(currentCharacter)) {
                     this.drawCharacter(font, currentCharacter, characterX, y + 4.0F * scale * (1.0F - value), size, color, incomingAlpha);
                  } else {
                     this.drawCharacter(font, currentCharacter, characterX, y, size, color, alpha);
                  }

                  if (hasPrevious && Character.isDigit(previousCharacter)) {
                     float outgoingX = previousX + font.getWidth(this.previous.substring(0, previousIndex), size);
                     this.drawOutgoing(font, previousCharacter, outgoingX, y - 4.0F * scale * value, size, color, outgoingAlpha, scale);
                  }
               }
            }

            for (int previousIndexx = 0; previousIndexx < this.previous.length(); previousIndexx++) {
               if (!previousDrawn[previousIndexx]) {
                  char previousCharacterx = this.previous.charAt(previousIndexx);
                  if (Character.isDigit(previousCharacterx)) {
                     float characterXx = previousX + font.getWidth(this.previous.substring(0, previousIndexx), size);
                     this.drawOutgoing(font, previousCharacterx, characterXx, y - 4.0F * scale * value, size, color, outgoingAlpha, scale);
                  }
               }
            }
         } else {
            font.draw(this.current, currentX, y, size, ColorUtil.multAlpha(color, alpha));
         }
      }

      private int fixedPrefixLength() {
         int length = Math.min(this.previous.length(), this.current.length());
         int prefix = 0;

         while (prefix < length && this.previous.charAt(prefix) == this.current.charAt(prefix) && !Character.isDigit(this.current.charAt(prefix))) {
            prefix++;
         }

         return prefix;
      }

      private void drawOutgoing(Font font, char character, float x, float y, float size, int color, float alpha, float scale) {
         this.drawCharacter(font, character, x, y - 0.45F * scale, size, color, alpha * 0.18F);
         this.drawCharacter(font, character, x, y, size, color, alpha * 0.64F);
         this.drawCharacter(font, character, x, y + 0.45F * scale, size, color, alpha * 0.18F);
      }

      private void drawCharacter(Font font, char character, float x, float y, float size, int color, float alpha) {
         if (!(alpha <= 0.0F)) {
            font.draw(String.valueOf(character), x, y, size, ColorUtil.multAlpha(color, MathHelper.clamp(alpha, 0.0F, 1.0F)));
         }
      }
   }
}
