package ru.avdeeeeeva.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.gui.screen.Screen;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.cosmetic.Emote;
import ru.avdeeeeeva.module.impl.cosmetics.Emotes;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.WaterMark;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.GuiSounds;
import ru.avdeeeeeva.utils.render.CircleProgressPipeline;
import ru.avdeeeeeva.utils.render.Draw;
import ru.avdeeeeeva.utils.render.Render2D;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class EmoteWheel extends Screen {
   private static final Identifier LINES = Identifier.of("client", "textures/emotes/wheel_lines.png");
   private static final Identifier BAND_MASK = Identifier.of("client", "textures/emotes/wheel_band.png");
   private static final Identifier[] WEDGES = new Identifier[8];
   private static final String ICON_LOGO = "\ue000";
   private static final long OPEN_MS = 220L;
   private static final long CLOSE_MS = 150L;
   private static final float INNER = 0.55F;
   private static final float BAND = 0.775F;
   private static final float LINE_SPAN = 32.0F;
   private final Emotes emotes;
   private final long openedAt = System.currentTimeMillis();
   private final float[] slotGlow = new float[8];
   private long closingAt;
   private long lastFrame = System.nanoTime();
   private int hovered = -1;
   private float lineAngle;
   private float lineShow;
   private boolean linePlaced;
   private String nameShown;
   private String namePrevious;
   private long nameChangedAt;
   private float nameFade;
   private float namePillW;

   public EmoteWheel(Emotes emotes) {
      super(Text.literal("Emotes"));
      this.emotes = emotes;
      GuiSounds.expand(true);
   }

   public boolean shouldPause() {
      return false;
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
   }

   private float shown() {
      long now = System.currentTimeMillis();
      if (this.closingAt != 0L) {
         float out = MathHelper.clamp((float)(now - this.closingAt) / 150.0F, 0.0F, 1.0F);
         return 1.0F - out * out;
      } else {
         float in = MathHelper.clamp((float)(now - this.openedAt) / 220.0F, 0.0F, 1.0F);
         float left = 1.0F - in;
         return 1.0F - left * left * left;
      }
   }

   private float pop(float shown) {
      if (this.closingAt != 0L) {
         return 0.88F + 0.12F * shown;
      } else {
         float t = shown - 1.0F;
         return 0.82F + 0.18F * (1.0F + 2.7F * t * t * t + 1.7F * t * t);
      }
   }

   private float scaleFix() {
      return 2.0F / MinecraftClient.getInstance().getWindow().getScaleFactor();
   }

   private float radius() {
      float s = this.scaleFix();
      return Math.min(this.height / s * 0.24F, 190.0F);
   }

   public void drawOverlay() {
      long now = System.nanoTime();
      float delta = Math.min(0.05F, (float)(now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      float s = this.scaleFix();
      float cx = this.width / s * 0.5F;
      float cy = this.height / s * 0.5F;
      float shown = this.shown();
      float radius = this.radius() * this.pop(shown);
      int accent = ColorUtil.replAlpha(ColorUtil.client(), 255);
      int panel = ColorUtil.replAlpha(WaterMark.backgroundColor(), 255);
      float side = radius * 2.0F;
      float band = radius * 0.45F;
      float edge = Math.max(1.5F, radius * 0.008F);
      Render2D render = Client.get().render2D();
      render.flushAll();
      CircleProgressPipeline ring = render.getCircleProgressPipeline();
      ring.draw(cx, cy + radius * 0.025F, radius * 0.775F, band + radius * 0.035F, 1.0F, ColorUtil.applyOpacity(-16777216, 0.25F * shown));
      ring.draw(cx, cy, radius * 0.775F, band, 1.0F, ColorUtil.applyOpacity(panel, 0.93F * shown));
      ring.draw(cx, cy, radius, edge, 1.0F, ColorUtil.applyOpacity(accent, 0.32F * shown));
      ring.draw(cx, cy, radius * 0.55F, edge, 1.0F, ColorUtil.applyOpacity(accent, 0.32F * shown));
      ring.flush();
      int[] gradient = new int[]{
         WaterMark.gradientAt(0.0F, 0.0F, shown),
         WaterMark.gradientAt(1.0F, 0.0F, shown),
         WaterMark.gradientAt(1.0F, 1.0F, shown),
         WaterMark.gradientAt(0.0F, 1.0F, shown)
      };
      if ((gradient[0] | gradient[1] | gradient[2] | gradient[3]) != 0) {
         render.getTexturePipeline().drawTexture(BAND_MASK, cx - radius, cy - radius, side, side, 0.0F, 0.0F, 1.0F, 1.0F, gradient, new float[4], 1.0F);
      }

      Draw.antialiasedTexture(LINES, cx - radius, cy - radius, side, side, ColorUtil.applyOpacity(-1, 0.1F * shown));
      render.flushAll();
      this.lineShow = this.lineShow + ((this.hovered >= 0 ? 1.0F : 0.0F) - this.lineShow) * Math.min(1.0F, delta * 12.0F);
      if (this.hovered >= 0) {
         float want = this.hovered * 45.0F;
         if (!this.linePlaced) {
            this.lineAngle = want;
            this.linePlaced = true;
         }

         this.lineAngle = this.lineAngle + MathHelper.wrapDegrees(want - this.lineAngle) * Math.min(1.0F, delta * 16.0F);
      }

      if (this.lineShow > 0.01F) {
         float lineRadius = radius * 0.58500004F;
         float thick = radius * 0.013F;
         float drop = radius * 0.01F;
         float show = this.lineShow * shown;

         for (int pass = 0; pass < 7; pass++) {
            this.drawLine(cx + drop, cy + drop, lineRadius, thick * (1.2F + pass * 0.55F), -16777216, 0.022F * show, 0.0F);
         }

         this.drawLine(cx, cy, lineRadius, thick, accent, show, radius);
      }

      for (int slot = 0; slot < 8; slot++) {
         float target = slot == this.hovered ? 1.0F : 0.0F;
         this.slotGlow[slot] = this.slotGlow[slot] + (target - this.slotGlow[slot]) * Math.min(1.0F, delta * 14.0F);
         if (this.slotGlow[slot] > 0.01F) {
            Draw.antialiasedTexture(
               WEDGES[slot], cx - radius, cy - radius, radius * 2.0F, radius * 2.0F, ColorUtil.applyOpacity(accent, 0.3F * this.slotGlow[slot] * shown)
            );
         }
      }

      long opened = System.currentTimeMillis() - this.openedAt;

      for (int slotx = 0; slotx < 8; slotx++) {
         Emote pose = Emote.byName(this.emotes.slots[slotx].getValue());
         if (pose != null) {
            float grow = this.closingAt != 0L ? shown : MathHelper.clamp((float)(opened - slotx * 22L) / 160.0F, 0.0F, 1.0F);
            if (!(grow <= 0.02F)) {
               float glow = this.slotGlow[slotx];
               float box = radius * (0.34F + 0.05F * glow) * (0.7F + 0.3F * grow);
               double angle = Math.toRadians(slotx * 45.0);
               float sx = cx + (float)Math.sin(angle) * radius * 0.775F;
               float sy = cy - (float)Math.cos(angle) * radius * 0.775F;
               int tint = ColorUtil.interpolateColor2(-3881778, themed(accent, 0.5F + (sx - cx) / side, 0.5F + (sy - cy) / side), glow);
               Draw.antialiasedTexture(pose.icon(), sx - box * 0.5F, sy - box * 0.5F, box, box, ColorUtil.applyOpacity(tint, grow * shown));
            }
         }
      }

      float logo = radius * 0.72F;
      float logoW = Fonts.gooba_logo.getWidth("\ue000", logo);
      float logoX = cx - logoW * 0.5F;
      float logoY = cy - logo * 0.5F;
      float drop = radius * 0.02F;
      float blur = radius * 0.012F;

      for (int spread = 1; spread <= 3; spread++) {
         for (int i = 0; i < 10; i++) {
            double angle = (Math.PI * 2) * (i + spread * 0.33) / 10.0;
            Fonts.gooba_logo
               .draw(
                  "\ue000",
                  logoX + drop + (float)Math.cos(angle) * blur * spread,
                  logoY + drop + (float)Math.sin(angle) * blur * spread,
                  logo,
                  ColorUtil.applyOpacity(-16777216, 0.028F * shown)
               );
         }
      }

      Fonts.gooba_logo.draw("\ue000", logoX, logoY, logo, ColorUtil.applyOpacity(themed(accent, 0.5F, 0.5F), shown));
      Emote emote = this.hovered >= 0 ? Emote.byName(this.emotes.slots[this.hovered].getValue()) : null;
      this.drawName(emote == null ? null : emote.title(), cx, cy + radius + 10.0F, delta, shown, render);
   }

   private void drawName(String want, float cx, float y, float delta, float shown, Render2D render) {
      long now = System.currentTimeMillis();
      if (want != null && !want.equals(this.nameShown)) {
         this.namePrevious = this.nameShown;
         this.nameShown = want;
         this.nameChangedAt = now;
      }

      this.nameFade = this.nameFade + ((want != null ? 1.0F : 0.0F) - this.nameFade) * Math.min(1.0F, delta * 12.0F);
      if (this.nameShown != null && !(this.nameFade < 0.01F)) {
         float size = 12.0F;
         float width = Fonts.inter_medium.getWidth(this.nameShown, size);
         float wantW = width + 20.0F;
         this.namePillW = this.namePillW <= 0.0F ? wantW : this.namePillW + (wantW - this.namePillW) * Math.min(1.0F, delta * 14.0F);
         float pillH = size + 11.0F;
         float alpha = this.nameFade * shown;
         WaterMark.drawPill(cx - this.namePillW * 0.5F, y, this.namePillW, pillH, 0.5F, alpha);
         render.flushAll();
         float textY = y + (pillH - Fonts.inter_medium.getHeight(size)) * 0.5F;
         float t = MathHelper.clamp((float)(now - this.nameChangedAt) / 170.0F, 0.0F, 1.0F);
         float k = t * t * (3.0F - 2.0F * t);
         if (k < 1.0F && this.namePrevious != null) {
            float oldW = Fonts.inter_medium.getWidth(this.namePrevious, size);
            Fonts.inter_medium.draw(this.namePrevious, cx - oldW * 0.5F, textY - 4.0F * k, size, ColorUtil.applyOpacity(-1, alpha * (1.0F - k)));
         }

         Fonts.inter_medium.draw(this.nameShown, cx - width * 0.5F, textY + 4.0F * (1.0F - k), size, ColorUtil.applyOpacity(-1, alpha * k));
      } else {
         this.namePillW = 0.0F;
      }
   }

   private static int themed(int accent, float u, float v) {
      int gradient = WaterMark.gradientAt(u, v, 1.0F);
      return gradient == 0 ? accent : ColorUtil.interpolateColor2(accent, gradient | 0xFF000000, ColorUtil.alpha(gradient) / 255.0F);
   }

   private void drawLine(float cx, float cy, float radius, float thick, int color, float alpha, float wheel) {
      float span = 32.0F * (0.6F + 0.4F * this.lineShow);
      int dots = Math.max(12, (int)(radius * Math.toRadians(span) / Math.max(0.6F, thick * 0.5F)));

      for (int i = 0; i <= dots; i++) {
         double angle = Math.toRadians(this.lineAngle - span * 0.5F + span * i / dots);
         float x = cx + (float)Math.sin(angle) * radius;
         float y = cy - (float)Math.cos(angle) * radius;
         int dot = wheel > 0.0F ? themed(color, 0.5F + (x - cx) / (wheel * 2.0F), 0.5F + (y - cy) / (wheel * 2.0F)) : color;
         Draw.rect(x - thick, y - thick, thick * 2.0F, thick * 2.0F, ColorUtil.applyOpacity(dot, alpha), thick);
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      if (this.closingAt != 0L && System.currentTimeMillis() - this.closingAt >= 150L) {
         super.close();
      } else {
         float s = this.scaleFix();
         int cx = this.width / 2;
         int cy = this.height / 2;
         float shown = this.shown();
         float radius = this.radius() * s * this.pop(shown);
         if (this.closingAt == 0L) {
            float dx = mouseX - cx;
            float dy = mouseY - cy;
            int before = this.hovered;
            this.hovered = -1;
            if (Math.sqrt(dx * dx + dy * dy) > radius * 0.55F * 0.6F) {
               this.hovered = Math.floorMod(Math.round((float)Math.toDegrees(Math.atan2(dx, -dy)) / 45.0F), 8);
            }

            if (this.hovered >= 0 && this.hovered != before) {
               GuiSounds.sliderTick(this.hovered / 7.0F);
            }
         }
      }
   }

   private void confirm() {
      if (this.closingAt == 0L) {
         int slot = this.hovered;
         this.close();
         if (slot >= 0) {
            this.emotes.play(this.emotes.slots[slot].getValue());
         }
      }
   }

   public void close() {
      if (this.closingAt == 0L) {
         this.closingAt = System.currentTimeMillis();
         GuiSounds.expand(false);
      }
   }

   public boolean keyReleased(KeyInput input) {
      if (input.getKeycode() == this.emotes.wheelKey.get()) {
         this.confirm();
         return true;
      } else {
         return super.keyReleased(input);
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0) {
         this.confirm();
         return true;
      } else {
         return super.mouseClicked(click, doubled);
      }
   }

   public boolean mouseReleased(Click click) {
      if (click.button() == this.emotes.wheelKey.get()) {
         this.confirm();
         return true;
      } else {
         return super.mouseReleased(click);
      }
   }

   static {
      for (int i = 0; i < WEDGES.length; i++) {
         WEDGES[i] = Identifier.of("client", "textures/emotes/wheel_wedge_" + i + ".png");
      }
   }
}
