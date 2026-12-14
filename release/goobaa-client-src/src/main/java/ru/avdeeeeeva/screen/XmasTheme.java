package ru.avdeeeeeva.screen;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.entity.player.SkinTextures;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Prof;
import ru.avdeeeeeva.utils.render.Draw;

@Environment(EnvType.CLIENT)
public final class XmasTheme {
   static final Identifier LOGO = Identifier.of("client", "textures/gui/goobaa_logo_xmas.png");
   static final int EVERGREEN = -14792146;
   static final int ACCENT = -12594580;
   static final int CRANBERRY = -2084022;
   static final int GOLD = -14006;
   private static final long SWEEP_NANOS = 1600000000L;
   private static long started;
   private static boolean on;
   private static boolean loaded;
   private static float ox;
   private static float oy;
   private static float w;
   private static float h;
   private static float u;
   private static float logoX;
   private static float logoY;
   private static final float SWEEP_START = 0.1F;
   private static final float SWEEP_SPAN = 0.72F;
   private static final float FADE = 0.16F;
   public static boolean inMenu;
   private static float hudAmt;
   private static long hudLast;
   private static int[] skinPixels;
   private static Identifier skinFor;
   private static Supplier<SkinTextures> skinSupplier;
   private static final float THROW_LOOP = 2.8F;
   private static final float[][] FLAKES = new float[70][];
   private static final float[][] BIG_FLAKES = new float[9][];
   private static final Identifier HILLS;
   private static final Identifier TREE;
   private static final Identifier SNOWMAN;
   private static final Identifier IGLOO;
   private static final Identifier CABIN;
   private static final Identifier GINGERBREAD;
   private static final Identifier CANDY_CANE;
   private static final Identifier COOKIE;
   private static final Identifier PRESENTS;
   private static final Identifier WREATH;
   private static final Identifier CANES;
   private static float joinRight;
   private static final int[] BULBS;
   private static float logoMix;
   private static long logoLast;

   private XmasTheme() {
   }

   private static void load() {
      if (!loaded) {
         InterFace hud = InterFace.getInstance();
         if (hud != null) {
            on = false;
            if (hud.christmas.getRawValue()) {
               hud.christmas.set(false);
            }

            loaded = true;
         }
      }
   }

   static void frame(float x, float y, float width, float height, float unit, float lx, float ly) {
      load();
      sync();
      ox = x;
      oy = y;
      w = width;
      h = height;
      u = unit;
      logoX = lx;
      logoY = ly;
   }

   private static float progress() {
      if (started == 0L) {
         return 1.0F;
      } else {
         float p = (float)(System.nanoTime() - started) / 1.6E9F;
         if (p >= 1.0F) {
            started = 0L;
            return 1.0F;
         } else {
            return Math.max(0.0F, p);
         }
      }
   }

   static boolean sweeping() {
      return progress() < 1.0F;
   }

   static boolean toggle() {
      return false;
   }

   static boolean on() {
      load();
      return on;
   }

   private static float sweep() {
      float p = progress();
      return ease(clamp((p - 0.1F) / 0.72F));
   }

   private static float lineX() {
      float s = on ? sweep() : 1.0F - sweep();
      return logoX + (ox + w + 14.0F * u - logoX) * s;
   }

   static float mix() {
      load();
      if (!sweeping()) {
         return on ? 1.0F : 0.0F;
      } else {
         float sum = 0.0F;

         for (int i = 0; i < 8; i++) {
            sum += at(ox + w * (i + 0.5F) / 8.0F);
         }

         return sum / 8.0F;
      }
   }

   static int edge(int normal) {
      float m = mix();
      if (m <= 0.001F) {
         return normal;
      } else {
         int target = ColorUtil.applyOpacity(palette()[2], 0.3F);
         return lerpArgb(normal, target, m);
      }
   }

   private static int lerpArgb(int a, int b, float t) {
      int r = 0;

      for (int s = 0; s < 32; s += 8) {
         int ca = a >>> s & 0xFF;
         int cb = b >>> s & 0xFF;
         r |= Math.round(ca + (cb - ca) * t) << s;
      }

      return r;
   }

   static int muted(int normal) {
      float m = mix();
      if (m <= 0.001F) {
         return normal;
      } else {
         int light = ColorUtil.interpolateColor2(palette()[2] | 0xFF000000, -1, 0.62F);
         int rgb = lerpArgb(normal | 0xFF000000, light, m);
         return rgb & 16777215 | normal & 0xFF000000;
      }
   }

   public static float menuMix() {
      return mix();
   }

   private static float easeInv(float s) {
      s = clamp(s);
      return s < 0.5F ? (float)Math.cbrt(s / 4.0F) : 1.0F - (float)Math.cbrt(2.0F * (1.0F - s)) / 2.0F;
   }

   private static float crossAt(float x) {
      float s = clamp((x - logoX) / Math.max(1.0F, ox + w + 14.0F * u - logoX));
      return 0.1F + 0.72F * easeInv(on ? s : 1.0F - s);
   }

   public static float at(float x) {
      load();
      if (!sweeping()) {
         return on ? 1.0F : 0.0F;
      } else {
         float k = clamp((progress() - crossAt(x)) / 0.16F);
         k = k * k * (3.0F - 2.0F * k);
         return on ? k : 1.0F - k;
      }
   }

   private static float[] reach(float x0, float x1, int n, float snap) {
      float[] ends = new float[n];
      float step = 2.0F * u;
      float x = x0;

      for (int k = 0; k < n; k++) {
         float need = (n - k - 0.5F) / n;

         while (x < x1 && at(x + step * 0.5F) >= need) {
            x += step;
         }

         ends[n - 1 - k] = x >= x1 - snap ? x1 : x;
      }

      Arrays.sort(ends);
      return ends;
   }

   private static int layer(int c, int n) {
      float a = Math.min(0.999F, (c >>> 24) / 255.0F);
      float b = 1.0F - (float)Math.pow(1.0F - a, 1.0F / n);
      return ColorUtil.applyOpacity(c | 0xFF000000, b);
   }

   private static void sync() {
      InterFace hud = InterFace.getInstance();
      if (loaded && hud != null) {
         if (hud.christmas.getRawValue()) {
            hud.christmas.set(false);
         }

         if (on) {
            on = false;
            started = 0L;
         }
      }
   }

   public static float hudMix() {
      load();
      sync();
      InterFace hud = InterFace.getInstance();
      float target = hud != null && hud.christmasHud.getRawValue() ? mix() : 0.0F;
      long now = System.nanoTime();
      float dt = hudLast == 0L ? 0.0F : Math.min(0.1F, (float)(now - hudLast) / 1.0E9F);
      hudLast = now;
      hudAmt = hudAmt + (target - hudAmt) * (1.0F - (float)Math.exp(-dt * 3.0F));
      if (Math.abs(target - hudAmt) < 0.002F) {
         hudAmt = target;
      }

      return hudAmt;
   }

   public static int hud(int normal) {
      try {
         if (inMenu) {
            return accent(normal);
         } else {
            float m = hudMix();
            return m <= 0.001F ? normal : ColorUtil.interpolateColor2(normal, palette()[2], m);
         }
      } catch (Throwable var2) {
         return normal;
      }
   }

   public static int hudPanel(int normal) {
      float m;
      try {
         m = hudMix();
      } catch (Throwable var4) {
         return normal;
      }

      if (m <= 0.001F) {
         return normal;
      } else {
         int a = normal >>> 24;
         int c = ColorUtil.interpolateColor2(normal | 0xFF000000, ColorUtil.interpolateColor2(washTop(), washBottom(), 0.5F), m);
         return c & 16777215 | a << 24;
      }
   }

   public static float hudLogoMix() {
      try {
         return hudMix();
      } catch (Throwable var1) {
         return 0.0F;
      }
   }

   public static void hudLogo(float x, float y, float size, float alpha) {
      if (!(alpha <= 0.003F)) {
         float s = size * 1.18F;
         Draw.antialiasedTexture(LOGO, x - s * 0.06F, y - s * 0.12F, s, s, ColorUtil.applyOpacity(-1, alpha));
      }
   }

   private static float hash(int n) {
      int h = n * -1640531535;
      h ^= h >>> 15;
      h *= -2048144789;
      h ^= h >>> 13;
      return (h & 16777215) / 1.6777216E7F;
   }

   public static void hudSnow(float x, float y, float width, float height, float scale, float alpha) {
      long ph0 = Prof.start();

      try {
         hudSnow0(x, y, width, height, scale, alpha);
      } finally {
         Prof.end("xhud", ph0);
      }
   }

   private static void hudSnow0(float x, float y, float width, float height, float scale, float alpha) {
      if (!inMenu && !(width < 6.0F) && !(height < 4.0F)) {
         float a;
         try {
            a = hudMix() * alpha;
         } catch (Throwable var10) {
            return;
         }

         if (!(a <= 0.003F)) {
            float pr = Math.min(height * 0.5F, 7.0F * Math.max(0.4F, scale));
            int top = ColorUtil.applyOpacity(washTop(), 0.6F * a);
            int bottom = ColorUtil.applyOpacity(washBottom(), 0.65F * a);
            Draw.gradientRect(x, y, width, height, new int[]{top, top, bottom, bottom}, pr, pr, pr, pr);
            snowCap(x, y, width, Math.max(0.4F, scale), a);
         }
      }
   }

   static void snowCap(float x, float y, float width, float k, float a) {
      if (!(a <= 0.003F) && !(width < 6.0F)) {
         float x0 = x + 4.0F * k;
         float x1 = x + width - 4.0F * k;
         List<float[]> mounds = new ArrayList<>();
         int i = 0;

         for (float px = x0; px < x1; i++) {
            float rad = (1.8F + 1.6F * hash(i * 2)) * k;
            float room = Math.min(1.0F, (x1 - px) / Math.max(0.01F, rad));
            float rr = rad * (0.4F + 0.6F * room);
            mounds.add(new float[]{px, y - rr * 0.15F, rr});
            px += rad * (1.3F + 0.6F * hash(i * 2 + 1));
         }

         for (int pass = 0; pass < 2; pass++) {
            int col = pass == 0 ? -5652775 : -788483;
            float dy = pass == 0 ? 0.8F * k : 0.0F;
            float ca = pass == 0 ? 0.6F * a : a;
            Draw.rect(x + 3.0F * k, y - 1.0F * k + dy, width - 6.0F * k, 2.2F * k, ColorUtil.applyOpacity(col, ca), 1.1F * k);

            for (float[] m : mounds) {
               Draw.rect(m[0] - m[2], m[1] - m[2] + dy, m[2] * 2.0F, m[2] * 2.0F, ColorUtil.applyOpacity(col, ca), m[2]);
            }
         }
      }
   }

   static void knobHat(float kx, float ky, float knob, float on, float alpha) {
      float shown = on * on * (3.0F - 2.0F * on);
      float a = at(kx) * alpha * shown;
      if (!(a <= 0.003F)) {
         float lean = 1.0F - 2.0F * on;
         int cap = -2608577;
         int fold = -5234129;
         float cx = kx + knob * 0.5F;
         float top = ky - knob * 0.28F;
         float hw = knob * 0.95F;
         float hh = knob * 0.55F;
         Draw.rect(cx - hw * 0.45F, top, hw * 0.9F, hh * 0.85F, ColorUtil.applyOpacity(cap, a), hw * 0.42F);
         Draw.rect(cx - hw * 0.45F, top + hh * 0.35F, hw * 0.9F, hh * 0.4F, ColorUtil.applyOpacity(fold, 0.6F * a), 0.0F);
         float tx = cx - lean * hw * 0.62F;
         float ty = top + hh * 0.2F;
         Draw.rect(Math.min(cx, tx) - hw * 0.05F, top + hh * 0.05F, Math.abs(cx - tx) + hw * 0.1F, hh * 0.42F, ColorUtil.applyOpacity(cap, a), hh * 0.21F);
         Draw.rect(cx - hw * 0.55F, top + hh * 0.62F, hw * 1.1F, hh * 0.36F, ColorUtil.applyOpacity(-592134, a), hh * 0.18F);
         float pr = hh * 0.22F;
         Draw.rect(tx - pr, ty - pr, pr * 2.0F, pr * 2.0F, ColorUtil.applyOpacity(-1, a), pr);
      }
   }

   private static int[] skin() {
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (skinSupplier == null) {
            skinSupplier = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
         }

         Identifier id = skinSupplier.get().body().texturePath();
         if (id.equals(skinFor) && skinPixels != null) {
            return skinPixels;
         } else {
            NativeImage img = null;
            boolean own = false;
            if (mc.getTextureManager().getTexture(id) instanceof NativeImageBackedTexture backed) {
               img = backed.getImage();
            }

            if (img == null) {
               Optional<Resource> res = mc.getResourceManager().getResource(id);
               if (res.isPresent()) {
                  try (InputStream in = res.get().getInputStream()) {
                     img = NativeImage.read(in);
                     own = true;
                  }
               }
            }

            if (img != null && img.getWidth() >= 64) {
               int[] px = new int[4096];

               for (int y = 0; y < Math.min(64, img.getHeight()); y++) {
                  for (int x = 0; x < 64; x++) {
                     px[y * 64 + x] = img.getColorArgb(x, y);
                  }
               }

               if (own) {
                  img.close();
               }

               skinPixels = px;
               skinFor = id;
               return px;
            } else {
               return null;
            }
         }
      } catch (Throwable var10) {
         return null;
      }
   }

   private static void part(
      int[] skin, int su, int sv, int sw0, int sh0, float pivotX, float pivotY, float ox0, float oy0, float angle, float px, float a, float shade
   ) {
      float c = (float)Math.cos(angle);
      float s = (float)Math.sin(angle);

      for (int y = 0; y < sh0; y++) {
         for (int x = 0; x < sw0; x++) {
            int argb = skin[(sv + y) * 64 + su + x];
            if (argb >>> 24 >= 40) {
               float lx = ox0 + x + 0.5F;
               float ly = oy0 + y + 0.5F;
               float rx = lx * c - ly * s;
               float ry = lx * s + ly * c;
               int col = shade < 1.0F ? ColorUtil.interpolateColor2(argb | 0xFF000000, -16777216, 1.0F - shade) : argb | 0xFF000000;
               Draw.rect(pivotX + rx * px - px * 0.56F, pivotY + ry * px - px * 0.56F, px * 1.12F, px * 1.12F, ColorUtil.applyOpacity(col, a));
            }
         }
      }
   }

   private static void snowballFight(float sw, float sh, float m) {
      if (!(ox < sh * 0.2F)) {
         int[] skin = skin();
         if (skin != null) {
            float px = sh / 540.0F * 2.3F;
            float base = Math.min(sh - 12.0F * px / 2.3F, oy + h);
            float cx = ox * 0.28F;
            float snowX = ox * 0.74F;
            float t = time() % 2.8F;
            float arm;
            if (t < 0.7F) {
               arm = -2.4F * ease(t / 0.7F);
            } else if (t < 0.95F) {
               arm = -2.4F + 4.0F * ease((t - 0.7F) / 0.25F);
            } else if (t < 1.6F) {
               arm = 1.6F - 1.6F * ease((t - 0.95F) / 0.65F);
            } else {
               arm = 0.0F;
            }

            float lean = t < 0.7F ? -0.08F * ease(t / 0.7F) : (t < 1.2F ? -0.08F + 0.2F * ease((t - 0.7F) / 0.3F) - 0.12F * clamp((t - 1.0F) / 0.2F) : 0.0F);
            float bob = (float)Math.sin(time() * 2.2F) * 0.3F * px;
            Draw.rect(cx - 7.0F * px, base - 1.2F * px, 14.0F * px, 2.4F * px, ColorUtil.applyOpacity(-16116696, 0.35F * m), 1.2F * px);
            float hit = t > 1.35F && t < 2.0F ? (float)(Math.sin((t - 1.35F) * 30.0F) * Math.exp(-(t - 1.35F) * 6.0F)) : 0.0F;
            float smH = 34.0F * px;
            stand(SNOWMAN, 420.0F, 620.0F, snowX + hit * 2.5F * px, base, smH, m, -1);
            float hipY = base - 12.0F * px + bob;
            float sl = (float)Math.sin(lean);
            float cl = (float)Math.cos(lean);
            part(skin, 0, 20, 4, 12, cx - 0.6F * px, hipY, -2.0F, 0.0F, 0.0F, px, m, 0.72F);
            part(skin, 0, 20, 4, 12, cx + 0.6F * px, hipY, -2.0F, 0.0F, 0.0F, px, m, 1.0F);
            float shX = cx + sl * 10.0F * px;
            float shY = hipY - cl * 10.0F * px;
            part(skin, 40, 20, 4, 12, shX - 0.8F * px, shY, -2.0F, -2.0F, lean * 0.6F, px, m, 0.7F);
            part(skin, 16, 20, 4, 12, cx, hipY, -2.0F, -12.0F, lean, px, m, 1.0F);
            float nX = cx + sl * 12.0F * px;
            float nY = hipY - cl * 12.0F * px;
            part(skin, 0, 8, 8, 8, nX, nY, -4.0F, -8.0F, lean, px, m, 1.0F);
            part(skin, 32, 8, 8, 8, nX, nY, -4.0F, -8.0F, lean, px, m, 1.0F);
            float hx = nX + sl * 8.0F * px;
            float hy = nY - cl * 8.0F * px;
            Draw.rect(hx - 4.6F * px, hy - 1.2F * px, 9.2F * px, 2.4F * px, ColorUtil.applyOpacity(-592134, m), 1.2F * px);
            Draw.rect(hx - 3.8F * px, hy - 4.6F * px, 7.6F * px, 3.6F * px, ColorUtil.applyOpacity(-2608577, m), 1.8F * px);
            Draw.rect(hx - 6.0F * px, hy - 5.6F * px, 5.0F * px, 2.6F * px, ColorUtil.applyOpacity(-3921864, m), 1.3F * px);
            Draw.rect(hx - 8.2F * px, hy - 5.8F * px, 2.8F * px, 2.8F * px, ColorUtil.applyOpacity(-1, m), 1.4F * px);
            part(skin, 40, 20, 4, 12, shX + 0.6F * px, shY, -2.0F, -2.0F, -arm + lean, px, m, 1.0F);
            float handA = -arm + lean;
            float handX = shX + 0.6F * px - (float)Math.sin(handA) * 10.0F * px;
            float handY = shY + (float)Math.cos(handA) * 10.0F * px;
            float br = 1.8F * px;
            int ballCol = ColorUtil.applyOpacity(-591105, m);
            if (t < 0.88F || t > 2.3F) {
               Draw.rect(handX - br, handY - br, br * 2.0F, br * 2.0F, ballCol, br);
            } else if (t < 1.35F) {
               float q = (t - 0.88F) / 0.47F;
               float tx = snowX - 2.0F * px;
               float ty = base - smH * 0.82F;
               float bx = handX + (tx - handX) * q;
               float by = handY + (ty - handY) * q - (float)Math.sin(Math.PI * q) * 18.0F * px;
               Draw.rect(bx - br, by - br, br * 2.0F, br * 2.0F, ballCol, br);
               Draw.rect(bx - br * 0.5F, by - br * 0.6F, br * 0.6F, br * 0.6F, ColorUtil.applyOpacity(-1, m), br * 0.3F);
            } else if (t < 1.85F) {
               float q = (t - 1.35F) / 0.5F;
               float hx2 = snowX - 2.0F * px;
               float hy2 = base - smH * 0.82F;

               for (int i = 0; i < 9; i++) {
                  double ang = -Math.PI * (0.15 + 0.7 * i / 8.0) + Math.PI;
                  float d = q * (6.0F + i % 3 * 2.5F) * px;
                  float fx = hx2 + (float)Math.cos(ang) * d;
                  float fy = hy2 + (float)Math.sin(ang) * d * 0.8F + q * q * 6.0F * px;
                  float fs = (1.4F - 0.8F * q) * px;
                  Draw.rect(fx - fs, fy - fs, fs * 2.0F, fs * 2.0F, ColorUtil.applyOpacity(-1, m * (1.0F - q)), fs);
               }
            }
         }
      }
   }

   static void candyBar(float x, float y, float bw, float bh, int alpha255) {
      float a = mix() * alpha255 / 255.0F;
      if (!(a <= 0.003F)) {
         Draw.rect(x, y, bw, bh, ColorUtil.applyOpacity(-592134, a), bw * 0.5F);
         float stripe = bw * 1.6F;

         for (float sy = y + bw * 0.4F; sy < y + bh - bw * 0.6F; sy += stripe * 2.0F) {
            Draw.rect(x, sy, bw, Math.min(stripe, y + bh - bw * 0.5F - sy), ColorUtil.applyOpacity(-2086852, a), bw * 0.3F);
         }
      }
   }

   static int accent(int normal) {
      float m = mix();
      return m <= 0.001F ? normal : ColorUtil.interpolateColor2(normal, palette()[2], m);
   }

   private static float time() {
      return (float)(System.nanoTime() % 3600000000000L) / 1.0E9F;
   }

   static void background(float sw, float sh, float alpha) {
      float m = mix() * alpha;
      if (!(m <= 0.003F)) {
         Draw.blur(0.0F, 0.0F, sw, sh, 0.5F * m, 0.0F, 0);
         Draw.gradientRect(
            0.0F,
            0.0F,
            sw,
            sh,
            new int[]{
               ColorUtil.applyOpacity(-16116696, 0.5F * m),
               ColorUtil.applyOpacity(-16116696, 0.5F * m),
               ColorUtil.applyOpacity(-16378868, 0.55F * m),
               ColorUtil.applyOpacity(-16378868, 0.55F * m)
            },
            0.0F,
            0.0F,
            0.0F,
            0.0F
         );
         float t = time();
         float unit = Math.max(0.5F, sh / 540.0F);

         for (float[] f : BIG_FLAKES) {
            float y = ((t * f[1] + f[3]) % 1.15F - 0.07F) * sh;
            float x = f[0] * sw + (float)Math.sin(t * f[4] + f[3] * 20.0F) * 14.0F * unit;
            snowflake(x, y, f[2] * unit, t * 0.3F + f[3] * 6.0F, 0.32F * m);
         }

         for (float[] f : FLAKES) {
            float y = ((t * f[1] + f[3]) % 1.08F - 0.04F) * sh;
            float x = f[0] * sw + (float)Math.sin(t * f[4] + f[3] * 20.0F) * 9.0F * unit;
            float s = f[2] * 1.6F * unit;
            float a = (0.45F + 0.45F * (f[2] - 0.7F) / 1.8F) * m;
            Draw.rect(x - s * 0.5F, y - s * 0.5F, s, s, ColorUtil.applyOpacity(-722689, a), s * 0.5F);
         }
      }
   }

   private static Identifier sprite(String name) {
      return Identifier.of("client", "textures/gui/xmas/" + name + ".png");
   }

   private static void stand(Identifier id, float pw, float ph, float cx, float base, float ht, float m, int tint) {
      float wd = ht * pw / ph;
      Draw.antialiasedTexture(id, cx - wd * 0.5F, base - ht, wd, ht, ColorUtil.applyOpacity(tint, m));
   }

   private static void scene(float sw, float sh, float m) {
      float hillH = sh * 0.34F;
      int far = -4601888;
      int mid = -2037514;
      int near = -1;
      stand(CABIN, 560.0F, 460.0F, sw * 0.12F, sh * 0.79F, sh * 0.12F, m * 0.9F, far);
      stand(CABIN, 560.0F, 460.0F, sw * 0.22F, sh * 0.78F, sh * 0.09F, m * 0.85F, far);
      stand(CABIN, 560.0F, 460.0F, sw * 0.8F, sh * 0.78F, sh * 0.1F, m * 0.88F, far);
      stand(IGLOO, 520.0F, 340.0F, sw * 0.9F, sh * 0.8F, sh * 0.075F, m * 0.85F, far);
      Draw.antialiasedTexture(HILLS, 0.0F, sh - hillH, sw, hillH, ColorUtil.applyOpacity(-1, m));
      stand(IGLOO, 520.0F, 340.0F, sw * 0.67F, sh * 0.93F, sh * 0.13F, m, mid);
      stand(CABIN, 560.0F, 460.0F, sw * 0.32F, sh * 0.92F, sh * 0.16F, m, mid);
      stand(CANDY_CANE, 200.0F, 520.0F, sw * 0.255F, sh * 1.01F, sh * 0.2F, m, near);
      stand(CANDY_CANE, 200.0F, 520.0F, sw * 0.95F, sh * 1.01F, sh * 0.24F, m, near);
      stand(TREE, 512.0F, 720.0F, sw * 0.84F, sh * 1.0F, sh * 0.46F, m, near);
      stand(SNOWMAN, 420.0F, 620.0F, sw * 0.08F, sh * 1.0F, sh * 0.33F, m, near);
      stand(GINGERBREAD, 300.0F, 380.0F, sw * 0.175F, sh * 1.0F, sh * 0.16F, m, near);
   }

   private static void snowflake(float cx, float cy, float r, float turn, float a) {
      int c = ColorUtil.applyOpacity(-1379073, a);
      float d = Math.max(0.8F, r * 0.16F);

      for (int arm = 0; arm < 6; arm++) {
         double ang = turn + arm * Math.PI / 3.0;
         float ax = (float)Math.cos(ang);
         float ay = (float)Math.sin(ang);

         for (int k = 1; k <= 3; k++) {
            float s = r * k / 3.0F;
            Draw.rect(cx + ax * s - d * 0.5F, cy + ay * s - d * 0.5F, d, d, c, d * 0.5F);
         }

         for (int side = -1; side <= 1; side += 2) {
            double b = ang + side * 0.7;

            for (int k = 1; k <= 1; k++) {
               float bx = cx + ax * r * 0.55F + (float)Math.cos(b) * r * 0.16F * k;
               float by = cy + ay * r * 0.55F + (float)Math.sin(b) * r * 0.16F * k;
               Draw.rect(bx - d * 0.45F, by - d * 0.45F, d * 0.9F, d * 0.9F, c, d * 0.45F);
            }
         }
      }

      Draw.rect(cx - d, cy - d, d * 2.0F, d * 2.0F, c, d);
   }

   private static int[] palette() {
      InterFace hud = InterFace.getInstance();
      String style = hud == null ? "Gingerbread" : hud.christmasStyle.getValue();

      return switch (style) {
         case "Evergreen" -> new int[]{-14721481, -15912416, -12594580, -15121109, -13311078, -13912375};
         case "Candy Cane" -> new int[]{-6675917, -11400168, -33393, -10611166, -25424, -6934};
         case "Frost" -> new int[]{-13935478, -15784126, -7350017, -14730147, -8396545, -4740865};
         default -> new int[]{-7711183, -11916779, -1005227, -11390950, -19605, -8016};
      };
   }

   public static int themeAccent(int normal) {
      float m = mix();
      return m <= 0.001F ? normal : ColorUtil.interpolateColor2(normal, palette()[2], m);
   }

   private static int washTop() {
      return palette()[0];
   }

   private static int washBottom() {
      return palette()[1];
   }

   static int control(int normal) {
      float m = mix();
      return m <= 0.001F ? normal : ColorUtil.interpolateColor2(normal, rail(), m);
   }

   static int track(int normal) {
      float m = mix();
      return m <= 0.001F ? normal : ColorUtil.interpolateColor2(normal, ColorUtil.interpolateColor2(washTop(), -16777216, 0.3F), m);
   }

   static int rail() {
      return palette()[3];
   }

   private static int[] washColours(float a) {
      int top = washTop();
      int bottom = washBottom();
      int tl = ColorUtil.interpolateColor2(top, -1, 0.06F);
      int br = ColorUtil.interpolateColor2(bottom, -16777216, 0.12F);
      int tr = ColorUtil.interpolateColor2(top, bottom, 0.35F);
      int bl = ColorUtil.interpolateColor2(top, bottom, 0.65F);
      return new int[]{
         ColorUtil.applyOpacity(tl, 0.52F * a),
         ColorUtil.applyOpacity(tr, 0.52F * a),
         ColorUtil.applyOpacity(br, 0.58F * a),
         ColorUtil.applyOpacity(bl, 0.56F * a)
      };
   }

   static void wash(float alpha) {
      load();
      float r = 12.0F * u;
      if (!sweeping()) {
         if (on) {
            Draw.gradientRect(ox, oy, w, h, washColours(alpha), r, r, r, r);
            cookie(ox, oy, w, h, r, 0.4F * alpha);
            washLight(alpha);
         }
      } else {
         float x1 = ox + w;
         int n = 24;
         float[] ends = reach(ox, x1, n, r);
         int[] c = washColours(alpha);

         for (int k = 0; k < n; k++) {
            float end = ends[k];
            if (!(end <= ox + 0.5F)) {
               float fr = (end - ox) / w;
               boolean all = end >= x1;
               int tr = ColorUtil.interpolateColor2(c[0], c[1], fr);
               int br = ColorUtil.interpolateColor2(c[3], c[2], fr);
               Draw.gradientRect(
                  ox, oy, end - ox, h, new int[]{layer(c[0], n), layer(tr, n), layer(br, n), layer(c[3], n)}, r, all ? r : 0.0F, all ? r : 0.0F, r
               );
            }
         }

         int cn = 8;
         float[] cends = reach(ox, x1, cn, r);
         int ce = layer(ColorUtil.applyOpacity(-1, 0.4F * alpha), cn);

         for (int kx = 0; kx < cn; kx++) {
            if (cends[kx] > ox + 0.5F) {
               cookie(ox, oy, cends[kx] - ox, h, r, (ce >>> 24) / 255.0F);
            }
         }

         float light = mix();
         if (light > 0.003F) {
            washLight(alpha * light);
         }
      }
   }

   private static void washLight(float alpha) {
      float r = 12.0F * u;
      float hw = w * 0.5F;
      float hh = 90.0F * u;
      int glowC = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(palette()[2], -1, 0.4F), 0.1F * alpha);
      int clr = glowC & 16777215;
      Draw.gradientRect(ox + w * 0.5F - hw, oy, hw, hh, new int[]{clr, glowC, clr, clr}, r, 0.0F, 0.0F, 0.0F);
      Draw.gradientRect(ox + w * 0.5F, oy, hw, hh, new int[]{glowC, clr, clr, clr}, 0.0F, r, 0.0F, 0.0F);
      float sx0 = ox + w * 0.3F;
      float sw2 = w * 0.25F;
      int sheen = ColorUtil.applyOpacity(-1, 0.035F * alpha);
      Draw.gradientRect(sx0, oy, sw2, h, new int[]{sheen & 16777215, sheen, sheen & 16777215, sheen & 16777215}, 0.0F, 0.0F, 0.0F, 0.0F);
      float lh = 46.0F * u;
      int warm = ColorUtil.applyOpacity(-15254, 0.16F * alpha);
      Draw.gradientRect(ox, oy, w, lh, new int[]{warm, warm, warm & 16777215, warm & 16777215}, r, r, 0.0F, 0.0F);
      float vs = 26.0F * u;
      int dark = ColorUtil.applyOpacity(-15464446, 0.32F * alpha);
      int clear = 1312770;
      Draw.gradientRect(ox, oy + h - vs, w, vs, new int[]{clear, clear, dark, dark}, 0.0F, 0.0F, r, r);
      Draw.gradientRect(ox, oy, vs, h, new int[]{dark, clear, clear, dark}, r, 0.0F, 0.0F, r);
      Draw.gradientRect(ox + w - vs, oy, vs, h, new int[]{clear, dark, dark, clear}, 0.0F, r, r, 0.0F);
      aurora(alpha);
      float gw = w * 0.35F;
      float gh = h * 0.45F;
      int glow = ColorUtil.applyOpacity(-2084022, 0.24F * alpha);
      int none = 14693194;
      Draw.gradientRect(ox, oy + h - gh, gw, gh, new int[]{none, none, none, glow}, 0.0F, 0.0F, 0.0F, r);
      Draw.gradientRect(ox + w - gw, oy + h - gh, gw, gh, new int[]{none, none, glow, none}, 0.0F, 0.0F, r, 0.0F);
   }

   static void card(float x, float y, float cw, float ch, float radius, float alpha) {
      long pc = Prof.start();

      try {
         card0(x, y, cw, ch, radius, alpha);
      } finally {
         Prof.end("xcard", pc);
      }
   }

   private static void card0(float x, float y, float cw, float ch, float radius, float alpha) {
      if (sweeping() && at(x) > 0.003F && at(x + cw) < 0.999F) {
         cardLayers(x, y, cw, ch, radius, alpha);
      } else {
         float a = at(x + cw * 0.5F) * alpha;
         if (!(a <= 0.003F)) {
            float k0 = (y - oy) / Math.max(1.0F, h);
            float k1 = (y + ch - oy) / Math.max(1.0F, h);
            int top = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(washTop(), washBottom(), k0), -1, 0.07F), 0.72F * a);
            int bottom = ColorUtil.applyOpacity(
               ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(washTop(), washBottom(), k1), -16777216, 0.1F), 0.75F * a
            );
            Draw.gradientRect(x, y, cw, ch, new int[]{top, top, bottom, bottom}, radius, radius, radius, radius);
            cookie(x, y, cw, ch, radius, 0.34F * a);
            float sh = 5.0F * u;
            Draw.gradientRect(
               x + radius,
               y,
               cw - radius * 2.0F,
               1.0F * u,
               new int[]{16777215, ColorUtil.applyOpacity(-1, 0.12F * a), ColorUtil.applyOpacity(-1, 0.12F * a), 16777215},
               0.0F,
               0.0F,
               0.0F,
               0.0F
            );
            if (ch > 120.0F * u) {
               frostSmall(x, y, 1.0F, a);
               frostSmall(x + cw, y, -1.0F, a);
            }

            Draw.rect(x, y, cw, ch, ColorUtil.applyOpacity(-1, 0.04F * a), radius);
         }
      }
   }

   private static void cardLayers(float x, float y, float cw, float ch, float radius, float alpha) {
      float k0 = (y - oy) / Math.max(1.0F, h);
      float k1 = (y + ch - oy) / Math.max(1.0F, h);
      int top = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(washTop(), washBottom(), k0), -1, 0.07F), 0.72F * alpha);
      int bottom = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(washTop(), washBottom(), k1), -16777216, 0.1F), 0.75F * alpha);
      int n = 16;
      float[] ends = reach(x, x + cw, n, radius);
      int lt = layer(top, n);
      int lb = layer(bottom, n);
      int lw = layer(ColorUtil.applyOpacity(-1, 0.04F * alpha), n);

      for (int k = 0; k < n; k++) {
         float e = ends[k];
         if (!(e <= x + 0.5F)) {
            float rr = e >= x + cw ? radius : 0.0F;
            Draw.gradientRect(x, y, e - x, ch, new int[]{lt, lt, lb, lb}, radius, rr, rr, radius);
            Draw.rect(x, y, e - x, ch, lw, radius, rr, rr, radius);
         }
      }

      int cn = 6;
      float[] cends = reach(x, x + cw, cn, radius);
      float ce = (layer(ColorUtil.applyOpacity(-1, 0.34F * alpha), cn) >>> 24) / 255.0F;

      for (int kx = 0; kx < cn; kx++) {
         if (cends[kx] > x + 0.5F) {
            cookie(x, y, cends[kx] - x, ch, radius, ce);
         }
      }

      float a = at(x + cw * 0.5F) * alpha;
      if (!(a <= 0.003F)) {
         float sh = 5.0F * u;
         Draw.gradientRect(
            x + radius,
            y,
            cw - radius * 2.0F,
            1.0F * u,
            new int[]{16777215, ColorUtil.applyOpacity(-1, 0.12F * a), ColorUtil.applyOpacity(-1, 0.12F * a), 16777215},
            0.0F,
            0.0F,
            0.0F,
            0.0F
         );
         if (ch > 120.0F * u) {
            frostSmall(x, y, 1.0F, a);
            frostSmall(x + cw, y, -1.0F, a);
         }
      }
   }

   private static void aurora(float alpha) {
      float t = time();
      float bh = h * 0.42F;
      float r = 12.0F * u;
      float shift = 0.5F + 0.5F * (float)Math.sin(t * 0.35F);
      int a1 = ColorUtil.applyOpacity(palette()[4], 0.13F * alpha);
      int a2 = ColorUtil.applyOpacity(palette()[5], 0.11F * alpha);
      int left = ColorUtil.interpolateColor2(a1, a2, shift);
      int right = ColorUtil.interpolateColor2(a2, a1, shift);
      Draw.gradientRect(ox, oy, w, bh, new int[]{left, right, right & 16777215, left & 16777215}, r, r, 0.0F, 0.0F);
   }

   private static void border(float alpha, float t) {
      float a = alpha * mix();
      if (!(a <= 0.003F)) {
         if (gingerbread()) {
            icing(sweeping() ? alpha : a, t);
         } else {
            int c = borderColour(t);
            Draw.outline(ox, oy, w, h, 1.1F * u, ColorUtil.applyOpacity(c, 0.55F * a), 12.0F * u);
         }
      }
   }

   static void cookie(float x, float y, float bw, float bh, float radius, float a) {
      if (!(a <= 0.003F) && gingerbread() && !(mix() <= 0.001F)) {
         float[] uv = cookieUv(x, y, bw, bh);
         float u0 = uv[0];
         float v0 = uv[1];
         float u1 = uv[2];
         float v1 = uv[3];
         Draw.flush();
         Draw.texture(COOKIE, x, y, bw, bh, u0, v0, u1, v1, ColorUtil.applyOpacity(-1, a), 1.0F, radius);
      }
   }

   static void barCookie(float x, float y, float bw, float bh, float radius, float a) {
      long pc = Prof.start();

      try {
         barCookie0(x, y, bw, bh, radius, a);
      } finally {
         Prof.end("xbar", pc);
      }
   }

   private static void barCookie0(float x, float y, float bw, float bh, float radius, float a) {
      if (!(bw * bh < 2600.0F * u * u) && !(a <= 0.003F) && gingerbread() && !(mix() <= 0.001F)) {
         float[] uv = cookieUv(x, y, bw, bh);
         Draw.flush();
         Draw.texture(COOKIE, x, y, bw, bh, uv[0], uv[1], uv[2], uv[3], ColorUtil.applyOpacity(-7709636, 0.35F * a * mix()), 1.0F, radius);
      }
   }

   private static float[] cookieUv(float x, float y, float bw, float bh) {
      float ww = Math.max(1.0F, w);
      float wh = Math.max(1.0F, h);
      float du = Math.min(1.0F, bw / ww);
      float dv = Math.min(1.0F, bh / wh);
      float u0 = (x - ox) / ww;
      float v0 = (y - oy) / wh;
      if (u0 < 0.0F || u0 + du > 1.0F) {
         u0 = Math.max(0.0F, Math.min(1.0F - du, u0 - (float)Math.floor(u0)));
      }

      if (v0 < 0.0F || v0 + dv > 1.0F) {
         v0 = Math.max(0.0F, Math.min(1.0F - dv, v0 - (float)Math.floor(v0)));
      }

      return new float[]{u0, v0, u0 + du, v0 + dv};
   }

   private static boolean gingerbread() {
      InterFace hud = InterFace.getInstance();
      return hud == null || "Gingerbread".equals(hud.christmasStyle.getValue());
   }

   private static void icing(float a, float t) {
      float in = 4.0F * u;
      float r = 12.0F * u;
      float amp = 1.3F * u;
      float dot = 1.25F * u;
      float gap = 1.9F * u;
      float left = ox + in;
      float right = ox + w - in;
      float top = oy + in;
      float bottom = oy + h - in;
      int ice = ColorUtil.applyOpacity(-264724, 0.95F * a);
      int iceShade = ColorUtil.applyOpacity(-7706032, 0.5F * a);
      List<float[]> path = new ArrayList<>();

      for (float x = left + r; x <= right - r; x += gap) {
         path.add(new float[]{x, bottom, 0.0F, -1.0F});
      }

      for (float y = top + r; y <= bottom - r; y += gap) {
         path.add(new float[]{right, y, -1.0F, 0.0F});
      }

      for (float y = top + r; y <= bottom - r; y += gap) {
         path.add(new float[]{left, y, 1.0F, 0.0F});
      }

      for (int c = 0; c < 2; c++) {
         float cx = c == 0 ? left + r : right - r;

         for (float q = 0.0F; q <= 1.0F; q += gap / (r * 1.6F)) {
            double ang = (Math.PI / 2) + (c == 0 ? (Math.PI / 2) * q : (-Math.PI / 2) * q);
            path.add(new float[]{cx + (float)Math.cos(ang) * r, bottom - r + (float)Math.sin(ang) * r, 0.0F, 0.0F});
         }
      }

      int i = 0;

      for (float[] p : path) {
         float wave = (float)Math.sin(i * 1.3F) * amp;
         float px = p[0] + p[2] * wave;
         float py = p[1] + p[3] * wave;
         float ia = at(px);
         if (ia > 0.003F) {
            Draw.rect(px - dot + 0.4F * u, py - dot + 0.6F * u, dot * 2.0F, dot * 2.0F, ColorUtil.applyOpacity(iceShade, ia), dot);
            Draw.rect(px - dot, py - dot, dot * 2.0F, dot * 2.0F, ColorUtil.applyOpacity(ice, ia), dot);
         }

         i++;
      }

      int[] drops = new int[]{-2084022, -12601247, -14006};
      int n = 0;

      for (int k = 0; k < path.size(); k += 23) {
         float[] p = path.get(k);
         float gr = 2.3F * u;
         int c = drops[n++ % drops.length];
         float da = a * at(p[0]);
         if (!(da <= 0.003F)) {
            Draw.rect(p[0] - gr, p[1] - gr + 0.8F * u, gr * 2.0F, gr * 2.0F, ColorUtil.applyOpacity(-12968434, 0.4F * da), gr);
            Draw.rect(p[0] - gr, p[1] - gr, gr * 2.0F, gr * 2.0F, ColorUtil.applyOpacity(c, da), gr);
            Draw.rect(p[0] - gr * 0.55F, p[1] - gr * 0.6F, gr * 0.6F, gr * 0.45F, ColorUtil.applyOpacity(-1, 0.6F * da), gr * 0.22F);
         }
      }
   }

   private static int borderColour(float t) {
      int acc = palette()[2];
      return pick(new int[]{acc, -14006, -2084022, acc}, t * 0.08F);
   }

   private static int pick(int[] cols, float p) {
      p -= (float)Math.floor(p);
      float f = p * (cols.length - 1);
      int i = Math.min(cols.length - 2, (int)f);
      return ColorUtil.interpolateColor2(cols[i], cols[i + 1], f - i);
   }

   private static void wreath(float alpha, float t) {
      float cx = ox + w * 0.52F;
      float a = at(cx) * alpha;
      if (!(a <= 0.003F)) {
         float sz = 30.0F * u;
         float sway = (float)Math.sin(t * 1.1F) * 1.2F * u;
         Draw.rect(cx - 0.6F * u, oy + 2.0F * u, 1.2F * u, 9.0F * u, ColorUtil.applyOpacity(-3657665, a));
         Draw.antialiasedTexture(WREATH, cx - sz * 0.5F + sway, oy + 8.0F * u, sz, sz * 330.0F / 300.0F, ColorUtil.applyOpacity(-1, a));
      }
   }

   private static void props(float alpha) {
      float pa = at(ox) * alpha;
      if (pa > 0.003F) {
         float pw = 70.0F * u;
         float ph = pw * 360.0F / 420.0F;
         Draw.antialiasedTexture(PRESENTS, ox - pw * 0.42F, oy + h - ph * 0.82F, pw, ph, ColorUtil.applyOpacity(-1, pa));
      }

      float ca = at(ox + w) * alpha;
      if (ca > 0.003F) {
         float ch = 66.0F * u;
         Draw.antialiasedTexture(CANES, ox + w - ch * 0.45F, oy + h - ch * 0.82F, ch, ch, ColorUtil.applyOpacity(-1, ca));
      }
   }

   private static void baubles(float alpha, float t) {
      float[][] b = new float[][]{{w * 0.47F, 12.0F * u, 4.6F * u, 0.0F}, {w * 0.52F, 19.0F * u, 3.8F * u, 1.0F}, {w * 0.57F, 10.0F * u, 3.4F * u, 2.0F}};
      int[] cols = new int[]{-2084022, -14006, -10504961};

      for (int i = 0; i < b.length; i++) {
         float hx = ox + b[i][0];
         float a = at(hx) * alpha;
         if (!(a <= 0.003F)) {
            float len = b[i][1];
            float rad = b[i][2];
            float sway = (float)Math.sin(t * 1.3F + b[i][3] * 2.0F) * 0.12F;
            float bx = hx + (float)Math.sin(sway) * len;
            float by = oy + 4.0F * u + (float)Math.cos(sway) * len;

            for (int k = 0; k < 8; k++) {
               float q = k / 8.0F;
               Draw.rect(
                  hx + (bx - hx) * q - 0.35F * u,
                  oy + 4.0F * u + (by - oy - 4.0F * u) * q,
                  0.7F * u,
                  len / 8.0F + 0.5F * u,
                  ColorUtil.applyOpacity(-3624326, 0.7F * a)
               );
            }

            int c = cols[i % cols.length];
            Draw.glow(bx - rad, by, rad * 2.0F, rad * 2.0F, ColorUtil.applyOpacity(c, 0.35F * a), rad, 6.0F * u, 1.0F);
            Draw.rect(bx - 1.3F * u, by - 1.0F * u, 2.6F * u, 2.0F * u, ColorUtil.applyOpacity(-14006, a), 0.5F * u);
            Draw.rect(bx - rad, by, rad * 2.0F, rad * 2.0F, ColorUtil.applyOpacity(c, a), rad);
            Draw.rect(
               bx - rad, by + rad * 0.85F, rad * 2.0F, rad * 0.3F, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(c, -1, 0.5F), 0.55F * a), rad * 0.15F
            );
            Draw.rect(bx - rad * 0.55F, by + rad * 0.35F, rad * 0.5F, rad * 0.5F, ColorUtil.applyOpacity(-1, 0.7F * a), rad * 0.25F);
         }
      }
   }

   static void panelDecor(float px, float py, float pw, float ph, float alpha) {
      float a = alpha * mix();
      if (!(a <= 0.003F)) {
         float sx = ox;
         float sy = oy;
         float sw = w;
         float sh = h;
         ox = px;
         oy = py;
         w = pw;
         h = ph;

         try {
            float t = time();
            if (gingerbread()) {
               icing(a, t);
            } else {
               Draw.outline(ox, oy, w, h, 1.1F * u, ColorUtil.applyOpacity(borderColour(t), 0.55F * a), 12.0F * u);
            }

            if (!(Math.abs(py - sy) < 8.0F * u) || !(px - (sx + sw) < 40.0F * u) || !(px > sx + sw - 4.0F * u)) {
               snowShapes(1.0F * u, 0.0F, ColorUtil.interpolateColor2(borderColour(t), -16777216, 0.15F), 0.75F * a);
               snowShapes(0.0F, 1.4F * u, -5653288, a);
               snowShapes(0.0F, 0.0F, -722690, a);

               for (float x = ox + 4.0F * u; x <= ox + w - 4.0F * u; x += 4.4F * u) {
                  float r = drift(x) * 0.55F;
                  Draw.rect(x - r, oy - drift(x) * 1.2F, r * 2.0F, r * 0.6F, ColorUtil.applyOpacity(-1, 0.55F * a), r * 0.3F);
               }

               return;
            }

            joinRight = px + pw;
         } finally {
            ox = sx;
            oy = sy;
            w = sw;
            h = sh;
         }
      }
   }

   private static void sparkles(float alpha, float t) {
      for (int i = 0; i < 14; i++) {
         float q = i * 0.618034F % 1.0F;
         float x = ox + 10.0F * u + (w - 20.0F * u) * q;
         float a = at(x) * alpha * Math.max(0.0F, (float)Math.sin(t * 1.7F + i * 2.3F));
         if (!(a <= 0.02F)) {
            float y = oy - drift(x) * 1.1F;
            float s = 2.6F * u * a;
            int c = ColorUtil.applyOpacity(-1, a);
            Draw.rect(x - s, y - 0.25F * u, s * 2.0F, 0.5F * u, c);
            Draw.rect(x - 0.25F * u, y - s, 0.5F * u, s * 2.0F, c);
            Draw.glow(x - 0.5F * u, y - 0.5F * u, u, u, ColorUtil.applyOpacity(-2232577, 0.6F * a), 0.5F * u, 3.0F * u, 1.0F);
         }
      }
   }

   private static void bottomFrost(float alpha) {
      float a = alpha * mix();
      if (!(a <= 0.003F)) {
         float fh = 18.0F * u;
         float r = 12.0F * u;
         int pale = ColorUtil.applyOpacity(-1641729, 0.1F * a);
         Draw.gradientRect(ox, oy + h - fh, w, fh, new int[]{pale & 16777215, pale & 16777215, pale, pale}, 0.0F, 0.0F, r, r);

         for (int i = 0; i < 9; i++) {
            float x = ox + w * (0.08F + 0.105F * i);
            snowflake(x, oy + h - (4.0F + i % 3 * 3.0F) * u, (1.8F + i % 2) * u, i * 0.5F, 0.3F * a * at(x));
         }
      }
   }

   static void botDecorations(float alpha) {
      load();
      if (!(alpha <= 0.003F) && (!(mix() <= 0.001F) || sweeping())) {
         float t = time();
         border(alpha, t);
         snowLedge(alpha);
         props(alpha);
      }
   }

   static void decorations(float alpha) {
      load();
      if (!(mix() <= 0.001F) || sweeping()) {
         float t = time();
         frost(ox, oy + 6.0F * u, 1.0F, 1.0F, alpha);
         frost(ox + w, oy + 6.0F * u, -1.0F, 1.0F, alpha);
         frost(ox, oy + h, 1.0F, -1.0F, alpha);
         frost(ox + w, oy + h, -1.0F, -1.0F, alpha);
         wreath(alpha, t);
         windowSnow(alpha, t);
         lights(alpha, t);
         border(alpha, t);
         snowLedge(alpha);
         sparkles(alpha, t);
         bottomFrost(alpha);
         holly(ox + w - 78.0F * u, oy - 4.0F * u, alpha);
         props(alpha);
      }
   }

   private static void windowSnow(float alpha, float t) {
      for (int i = 0; i < 34; i++) {
         float[] f = FLAKES[i];
         float x = ox + f[0] * w + (float)Math.sin(t * f[4] + f[3] * 20.0F) * 6.0F * u;
         float y = oy + (t * f[1] * 0.7F + f[3]) % 1.0F * h;
         float a = at(x) * alpha * 0.32F;
         if (!(a <= 0.003F)) {
            float s = (0.9F + f[2] * 0.5F) * u;
            Draw.rect(x - s * 0.5F, y - s * 0.5F, s, s, ColorUtil.applyOpacity(-1, a), s * 0.5F);
         }
      }
   }

   private static float drift(float x) {
      float k = (x - ox) / u;
      float edge = Math.min(x - ox, ox + w - x) / u;
      float corner = Math.max(0.0F, 1.0F - edge / 70.0F);
      return (
            5.2F
               + 1.8F * (float)Math.sin(k * 0.045F)
               + 1.1F * (float)Math.sin(k * 0.11F + 1.3F)
               + 0.6F * (float)Math.sin(k * 0.23F + 2.1F)
               + 6.0F * corner * corner
         )
         * u;
   }

   private static void snowShapes(float grow, float dy, int col, float a) {
      float x0 = ox - 1.0F * u;
      float x1 = ox + w + 1.0F * u;
      float step = 3.6F * u;

      for (float x = x0; x <= x1; x += step) {
         float gr = at(x);
         if (!(gr <= 0.003F)) {
            float pile = 0.3F + 0.7F * gr * gr * (3.0F - 2.0F * gr);
            float r = (drift(x) + grow) * pile;
            Draw.rect(x - r, oy - drift(x) * 0.35F * pile - r + dy, r * 2.0F, r * 2.0F, ColorUtil.applyOpacity(col, a * Math.min(1.0F, gr * 2.5F)), r);
         }
      }

      float bandTop = oy - 2.0F * u - grow + dy;
      float bandH = 5.6F * u + grow * 2.0F;
      float va0 = sweeping() ? 0.0F : a;
      if (!sweeping()) {
         Draw.rect(x0 - grow, bandTop, x1 - x0 + grow * 2.0F, bandH, ColorUtil.applyOpacity(col, va0), bandH * 0.5F);
      } else {
         for (float xx = x0; xx < x1; xx += step) {
            float gr = at(xx);
            if (gr > 0.003F) {
               float bh2 = bandH * (0.3F + 0.7F * gr);
               Draw.rect(xx, bandTop + (bandH - bh2) * 0.5F, step + 0.2F * u, bh2, ColorUtil.applyOpacity(col, a * Math.min(1.0F, gr * 2.5F)));
            }
         }
      }

      float[] drips = new float[]{0.17F, 0.31F, 0.55F, 0.69F, 0.86F};

      for (int i = 0; i < drips.length; i++) {
         float dx = ox + w * drips[i];
         float va = at(dx) * a;
         if (!(va <= 0.003F)) {
            float dw = 3.8F * u + grow * 2.0F;
            float dh = (6.5F + 2.0F * (i % 2)) * u + grow;
            Draw.rect(dx - dw * 0.5F, oy + dy, dw, dh, ColorUtil.applyOpacity(col, va), dw * 0.5F);
         }
      }
   }

   private static void snowShapesAt(float cx, float a) {
      float r = 7.0F * u;
      Draw.rect(cx - r * 1.4F, oy - r * 1.1F + 1.2F * u, r * 2.8F, r * 1.6F, ColorUtil.applyOpacity(-5653288, a), r * 0.8F);
      Draw.rect(cx - r * 1.4F, oy - r * 1.1F, r * 2.8F, r * 1.6F, ColorUtil.applyOpacity(-722690, a), r * 0.8F);
   }

   private static void snowLedge(float alpha) {
      float a = sweeping() ? alpha : alpha * mix();
      if (!(a <= 0.003F)) {
         int snow = -722690;
         float realW = w;
         if (joinRight > ox + w) {
            w = joinRight - ox;
         }

         joinRight = 0.0F;

         try {
            snowShapes(1.0F * u, 0.0F, ColorUtil.interpolateColor2(borderColour(time()), -16777216, 0.15F), 0.75F * a);
            snowShapes(0.0F, 1.4F * u, -5653288, a);
            snowShapes(0.0F, 0.0F, snow, a);

            for (float x = ox + 4.0F * u; x <= ox + w - 4.0F * u; x += 4.4F * u) {
               float va = at(Math.min(x, ox + realW)) * a;
               if (!(va <= 0.003F)) {
                  float r = drift(x) * 0.55F;
                  Draw.rect(x - r, oy - drift(x) * 1.2F, r * 2.0F, r * 0.6F, ColorUtil.applyOpacity(-1, 0.55F * va), r * 0.3F);
               }
            }
         } finally {
            w = realW;
         }

         float var121 = 2.2F * u;

         for (float var13 = ox + 4.0F * u; var13 <= ox + w - 4.0F * u; var13 += var121 * 2.0F) {
            float va = at(var13) * a;
            if (!(va <= 0.003F)) {
               float r = drift(var13) * 0.55F;
               Draw.rect(var13 - r, oy - drift(var13) * 1.2F, r * 2.0F, r * 0.6F, ColorUtil.applyOpacity(-1, 0.55F * va), r * 0.3F);
            }
         }

         float ka = at(ox + w) * a;
         if (ka > 0.003F) {
            float kh = 46.0F * u;
            Draw.antialiasedTexture(CANES, ox + w - 30.0F * u - kh * 0.45F, oy - kh * 0.8F, kh, kh, ColorUtil.applyOpacity(-1, ka));
            snowShapesAt(ox + w - 30.0F * u, a);
         }

         float bx = ox + w - 62.0F * u;
         float br = 4.6F * u;
         float by = oy - 9.0F * u;
         float ba = at(bx) * a;
         if (ba > 0.003F) {
            Draw.glow(bx - br, by - br, br * 2.0F, br * 2.0F, ColorUtil.applyOpacity(-2084022, 0.3F * ba), br, 4.0F * u, 1.0F);
            Draw.rect(bx - 1.3F * u, by - br - 1.3F * u, 2.6F * u, 1.8F * u, ColorUtil.applyOpacity(-14006, ba), 0.5F * u);
            Draw.rect(bx - br, by - br, br * 2.0F, br * 2.0F, ColorUtil.applyOpacity(-2742210, ba), br);
            Draw.rect(bx - br, by + br * 0.1F, br * 2.0F, br * 0.9F, ColorUtil.applyOpacity(-6417368, 0.5F * ba), br * 0.45F);
            Draw.rect(bx - br * 0.55F, by - br * 0.6F, br * 0.55F, br * 0.45F, ColorUtil.applyOpacity(-1, 0.75F * ba), br * 0.22F);
            Draw.rect(bx - br * 1.4F, by + br * 0.5F, br * 2.8F, br, ColorUtil.applyOpacity(snow, ba), br * 0.5F);
         }
      }
   }

   private static void lights(float alpha, float t) {
      float x0 = ox + 16.0F * u;
      float x1 = ox + w - 16.0F * u;
      float span = 58.0F * u;
      int swags = Math.max(2, Math.round((x1 - x0) / span));
      float seg = (x1 - x0) / swags;
      float top = oy + 3.5F * u;
      float sag = 6.0F * u;
      int wire = -14931426;

      for (int p = 0; p < swags; p++) {
         for (int k = 0; k < 16; k++) {
            float a0 = k / 16.0F;
            float a1 = (k + 1) / 16.0F;
            float wx = x0 + seg * (p + a0);
            float wx1 = x0 + seg * (p + a1);
            float wy = top + (float)Math.sin(Math.PI * a0) * sag;
            float wy1 = top + (float)Math.sin(Math.PI * a1) * sag;
            float va = at(wx) * alpha;
            if (va > 0.003F) {
               Draw.rect(wx, Math.min(wy, wy1), wx1 - wx + 0.4F * u, Math.abs(wy1 - wy) + 0.9F * u, ColorUtil.applyOpacity(wire, 0.95F * va), 0.4F * u);
            }
         }
      }

      int n = 0;

      for (int p = 0; p < swags; p++) {
         for (float a : new float[]{0.22F, 0.5F, 0.78F}) {
            float bx = x0 + seg * (p + a);
            float by = top + (float)Math.sin(Math.PI * a) * sag;
            float va = at(bx) * alpha;
            int c = BULBS[n % BULBS.length];
            float chase = 0.5F + 0.5F * (float)Math.sin(t * 2.6F - n * 0.55F);
            float lit = 0.62F + 0.38F * chase * (0.85F + 0.15F * (float)Math.sin(t * 7.0F + n * 2.1F));
            n++;
            if (!(va <= 0.003F)) {
               float bw = 4.2F * u;
               float bh = 6.0F * u;
               float cy = by + 2.0F * u;
               Draw.glow(bx - bw * 0.5F, cy, bw, bh, ColorUtil.applyOpacity(c, 0.6F * va * lit), bw * 0.5F, 11.0F * u, 1.0F);
               Draw.rect(bx - 1.5F * u, by + 0.2F * u, 3.0F * u, 2.4F * u, ColorUtil.applyOpacity(-12694976, va), 0.6F * u);
               Draw.rect(bx - bw * 0.5F, cy, bw, bh, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(c, -16777216, 0.35F * (1.0F - lit)), va), bw * 0.5F);
               Draw.rect(
                  bx - bw * 0.25F,
                  cy + bh * 0.3F,
                  bw * 0.5F,
                  bh * 0.5F,
                  ColorUtil.applyOpacity(ColorUtil.interpolateColor2(c, -1, 0.55F), va * lit),
                  bw * 0.25F
               );
               Draw.rect(bx - bw * 0.3F, cy + bh * 0.18F, 0.9F * u, 1.6F * u, ColorUtil.applyOpacity(-1, 0.75F * va), 0.45F * u);
            }
         }
      }
   }

   private static void holly(float hx, float hy, float alpha) {
      float ha = at(hx) * alpha;
      if (!(ha <= 0.003F)) {
         Draw.rect(hx - 10.0F * u, hy - 2.5F * u, 12.0F * u, 5.5F * u, ColorUtil.applyOpacity(-13657524, ha), 2.75F * u);
         Draw.rect(hx + 1.0F * u, hy - 6.0F * u, 5.5F * u, 12.0F * u, ColorUtil.applyOpacity(-12537764, ha), 2.75F * u);
         Draw.rect(hx - 9.0F * u, hy - 0.5F * u, 10.0F * u, 0.8F * u, ColorUtil.applyOpacity(-14849229, ha), 0.4F * u);
         Draw.rect(hx - 2.6F * u, hy + 1.0F * u, 5.0F * u, 5.0F * u, ColorUtil.applyOpacity(-1559734, ha), 2.5F * u);
         Draw.rect(hx + 1.8F * u, hy + 2.8F * u, 5.0F * u, 5.0F * u, ColorUtil.applyOpacity(-1559734, ha), 2.5F * u);
         Draw.rect(hx - 0.2F * u, hy + 5.6F * u, 4.4F * u, 4.4F * u, ColorUtil.applyOpacity(-3923400, ha), 2.2F * u);
         Draw.rect(hx - 1.6F * u, hy + 1.8F * u, 1.5F * u, 1.5F * u, ColorUtil.applyOpacity(-1, 0.6F * ha), 0.75F * u);
      }
   }

   private static void candyCane(float x, float y, float alpha) {
      float a = at(x) * alpha;
      if (!(a <= 0.003F)) {
         float th = 2.6F * u;
         float len = 14.0F * u;

         for (int k = 0; k < 7; k++) {
            float sy = y + k * len / 7.0F;
            Draw.rect(x - th * 0.5F, sy, th, len / 7.0F + 0.2F * u, ColorUtil.applyOpacity(k % 2 == 0 ? -657931 : -2086852, a), k == 6 ? th * 0.5F : 0.0F);
         }

         for (int k = 0; k <= 8; k++) {
            double ang = Math.PI + Math.PI * k / 8.0;
            float r = 3.2F * u;
            float hx = x + r + (float)Math.cos(ang) * r;
            float hy = y + (float)Math.sin(ang) * r;
            Draw.rect(hx - th * 0.5F, hy - th * 0.5F, th, th, ColorUtil.applyOpacity(k / 2 % 2 == 0 ? -657931 : -2086852, a), th * 0.5F);
         }
      }
   }

   private static void frostSmall(float cx, float cy, float dx, float a) {
      float s = 30.0F * u;
      float r = 12.0F * u;
      int strong = ColorUtil.applyOpacity(-1510145, 0.24F * a);
      int none = 15267071;
      float x = dx > 0.0F ? cx : cx - s;
      Draw.gradientRect(
         x, cy, s, s, new int[]{dx > 0.0F ? strong : none, dx > 0.0F ? none : strong, none, none}, dx > 0.0F ? r : 0.0F, dx > 0.0F ? 0.0F : r, 0.0F, 0.0F
      );

      for (int i = 0; i < 4; i++) {
         float px = cx + dx * (3.0F + i * 4.5F) * u;
         float py = cy + (2.0F + i % 2 * 2.5F) * u;
         float sz = (0.9F + i % 3 * 0.4F) * u;
         Draw.rect(px - sz * 0.5F, py - sz * 0.5F, sz, sz, ColorUtil.applyOpacity(-1, 0.55F * a), sz * 0.5F);
      }

      snowflake(cx + dx * 9.0F * u, cy + 9.0F * u, 3.2F * u, 0.0F, 0.35F * a);
   }

   private static void frost(float cx, float cy, float dx, float dy, float alpha) {
      float a = at(cx) * alpha;
      if (!(a <= 0.003F)) {
         float s = 62.0F * u;
         float x = dx > 0.0F ? cx : cx - s;
         float y = dy > 0.0F ? cy : cy - s;
         int strong = ColorUtil.applyOpacity(-1510145, 0.38F * a);
         int none = 15267071;
         int tl = dx > 0.0F && dy > 0.0F ? strong : none;
         int tr = dx < 0.0F && dy > 0.0F ? strong : none;
         int br = dx < 0.0F && dy < 0.0F ? strong : none;
         int bl = dx > 0.0F && dy < 0.0F ? strong : none;
         float r = 12.0F * u;
         Draw.gradientRect(x, y, s, s, new int[]{tl, tr, br, bl}, tl != none ? r : 0.0F, tr != none ? r : 0.0F, br != none ? r : 0.0F, bl != none ? r : 0.0F);
         int ice = -853761;
         float[][] spikes = new float[][]{{0.12F, 30.0F}, {0.42F, 38.0F}, {0.78F, 26.0F}, {1.15F, 34.0F}, {1.45F, 22.0F}};

         for (float[] sp : spikes) {
            double ang = sp[0];
            float ux = (float)Math.cos(ang) * dx;
            float uy = (float)Math.sin(ang) * dy;
            float len = sp[1] * u;

            for (int k = 0; k < 9; k++) {
               float q = k / 8.0F;
               float d = 1.0F * u * (1.0F - 0.55F * q);
               float px = cx + ux * len * q + dx * 2.0F * u;
               float py = cy + uy * len * q + dy * 2.0F * u;
               Draw.rect(px - d, py - d, d * 2.0F, d * 2.0F, ColorUtil.applyOpacity(ice, 0.9F * a * (1.0F - 0.7F * q)), d);
               if (k == 3 || k == 6) {
                  for (int sgn = -1; sgn <= 1; sgn += 2) {
                     float tx = px + -uy * sgn * dx * dy * 4.0F * u * (1.0F - q);
                     float ty = py + ux * sgn * dx * dy * 4.0F * u * (1.0F - q);
                     Draw.rect(tx - d * 0.7F, ty - d * 0.7F, d * 1.4F, d * 1.4F, ColorUtil.applyOpacity(ice, 0.75F * a * (1.0F - 0.7F * q)), d * 0.7F);
                     Draw.rect(
                        (px + tx) * 0.5F - d * 0.7F,
                        (py + ty) * 0.5F - d * 0.7F,
                        d * 1.4F,
                        d * 1.4F,
                        ColorUtil.applyOpacity(ice, 0.8F * a * (1.0F - 0.7F * q)),
                        d * 0.7F
                     );
                  }
               }
            }
         }

         snowflake(cx + dx * 12.0F * u, cy + dy * 12.0F * u, 5.0F * u, 0.3F, 0.85F * a);
         snowflake(cx + dx * 28.0F * u, cy + dy * 8.0F * u, 3.0F * u, 1.1F, 0.7F * a);
      }
   }

   static void logo(Identifier normal, float size, int normalColour, float alpha) {
      long now = System.nanoTime();
      float dt = logoLast == 0L ? 0.0F : Math.min(0.1F, (float)(now - logoLast) / 1.0E9F);
      logoLast = now;
      float target = at(logoX) > 0.5F ? 1.0F : 0.0F;
      if (logoMix < 0.0F) {
         logoMix = target;
      }

      logoMix = logoMix + (target - logoMix) * (1.0F - (float)Math.exp(-dt * 5.0F));
      float x = logoMix * logoMix * (3.0F - 2.0F * logoMix);
      float t = time();
      float bx0 = logoX - size * 0.5F;
      float by0 = logoY - size * 0.5F;
      if (x < 0.999F) {
         Draw.antialiasedTexture(normal, bx0, by0, size, size, ColorUtil.applyOpacity(normalColour, 1.0F - x));
      }

      if (x > 0.001F) {
         float k = 0.8603352F;
         float s = size * k;
         float lx = bx0 + size * (55.0F - 53.0F * k) / 256.0F;
         float ly = by0 + size * (226.0F - 209.0F * k) / 256.0F;
         Draw.antialiasedTexture(LOGO, lx + 1.6F * u, ly + 2.2F * u, s, s, ColorUtil.applyOpacity(-16777216, 0.32F * x * alpha));
         Draw.antialiasedTexture(LOGO, lx + 0.8F * u, ly + 1.2F * u, s, s, ColorUtil.applyOpacity(-16777216, 0.28F * x * alpha));
         Draw.antialiasedTexture(LOGO, lx, ly, s, s, ColorUtil.applyOpacity(-1, x * alpha));
      }
   }

   static void logoAt(Identifier normal, float bx0, float by0, float size, int normalColour, float alpha) {
      float x = at(bx0 + size * 0.5F);
      x = x * x * (3.0F - 2.0F * x);
      if (x < 0.999F) {
         Draw.antialiasedTexture(normal, bx0, by0, size, size, ColorUtil.applyOpacity(normalColour, 1.0F - x));
      }

      if (x > 0.001F) {
         float k = 0.8603352F;
         float s = size * k;
         float lx = bx0 + size * (55.0F - 53.0F * k) / 256.0F;
         float ly = by0 + size * (226.0F - 209.0F * k) / 256.0F;
         float sh = size / 42.0F;
         Draw.antialiasedTexture(LOGO, lx + 1.6F * sh, ly + 2.2F * sh, s, s, ColorUtil.applyOpacity(-16777216, 0.32F * x * alpha));
         Draw.antialiasedTexture(LOGO, lx + 0.8F * sh, ly + 1.2F * sh, s, s, ColorUtil.applyOpacity(-16777216, 0.28F * x * alpha));
         Draw.antialiasedTexture(LOGO, lx, ly, s, s, ColorUtil.applyOpacity(-1, x * alpha));
      }
   }

   static void menuSnow(float x, float y, float width, float alpha) {
      snowCap(x, y, width, u * 1.15F, alpha * at(x + width * 0.5F));
   }

   static void line(float alpha) {
      if (sweeping()) {
         float p = progress();
         float grow = on ? ease(clamp(p / 0.12F)) : 1.0F - ease(clamp((p - 0.88F) / 0.12F));
         float fade = ease(clamp(p / 0.1F)) * (1.0F - ease(clamp((p - 0.74F) / 0.14F)));
         float a = alpha * fade * Math.min(1.0F, grow * 1.5F);
         if (!(a <= 0.003F)) {
            float x = lineX();
            float top = logoY + (oy - logoY) * grow;
            float bottom = logoY + (oy + h - logoY) * grow;
            float t = (float)(System.nanoTime() % 3600000000000L) / 1.0E9F;
            float step = 2.0F * u;
            int warm = -7258;

            for (float y = top; y < bottom; y += step) {
               float k = (y - oy) / u;
               float sx = x + ((float)Math.sin(k * 0.06F + t * 3.0F) * 1.8F + (float)Math.sin(k * 0.022F - t * 2.0F) * 1.2F) * u;
               float ends = Math.min(1.0F, Math.min(y - top, bottom - y) / (24.0F * u));
               float la = a * (0.35F + 0.65F * ends);
               Draw.rect(sx - 5.0F * u, y, 10.0F * u, step + 0.4F * u, ColorUtil.applyOpacity(-14006, 0.07F * la));
               Draw.rect(sx - 2.2F * u, y, 4.4F * u, step + 0.4F * u, ColorUtil.applyOpacity(-14006, 0.2F * la));
               Draw.rect(sx - 0.6F * u, y, 1.2F * u, step + 0.4F * u, ColorUtil.applyOpacity(warm, 0.95F * la));
            }
         }
      }
   }

   private static float clamp(float x) {
      return Math.max(0.0F, Math.min(1.0F, x));
   }

   private static float ease(float x) {
      return x < 0.5F ? 4.0F * x * x * x : 1.0F - (float)Math.pow(-2.0F * x + 2.0F, 3.0) / 2.0F;
   }

   private static float smoothstep(float a, float b, float x) {
      float k = clamp((x - a) / (b - a));
      return k * k * (3.0F - 2.0F * k);
   }

   static {
      Random r = new Random(1225L);

      for (int i = 0; i < FLAKES.length; i++) {
         FLAKES[i] = new float[]{
            r.nextFloat(), 0.035F + 0.06F * r.nextFloat(), 0.7F + 1.8F * r.nextFloat() * r.nextFloat(), r.nextFloat(), 0.4F + r.nextFloat()
         };
      }

      for (int i = 0; i < BIG_FLAKES.length; i++) {
         BIG_FLAKES[i] = new float[]{r.nextFloat(), 0.018F + 0.02F * r.nextFloat(), 5.0F + 5.0F * r.nextFloat(), r.nextFloat(), 0.2F + 0.3F * r.nextFloat()};
      }

      HILLS = sprite("hills");
      TREE = sprite("tree");
      SNOWMAN = sprite("snowman");
      IGLOO = sprite("igloo");
      CABIN = sprite("cabin");
      GINGERBREAD = sprite("gingerbread");
      CANDY_CANE = sprite("candycane");
      COOKIE = sprite("gingerbread_surface");
      PRESENTS = sprite("presents");
      WREATH = sprite("wreath");
      CANES = sprite("canes_tilted");
      BULBS = new int[]{-46502, -11804550, -13486, -10504961};
      logoMix = -1.0F;
   }
}
