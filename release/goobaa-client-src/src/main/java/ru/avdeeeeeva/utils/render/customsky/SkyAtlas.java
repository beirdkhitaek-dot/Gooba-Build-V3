package ru.avdeeeeeva.utils.render.customsky;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public final class SkyAtlas {
   public static final int WIDTH = 256;
   public static final int HEIGHT = 128;
   private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F]{32})\"");
   private static final Pattern VALUE = Pattern.compile("\"value\"\\s*:\\s*\"([A-Za-z0-9+/=]+)\"");
   private static final Pattern SKIN_URL = Pattern.compile("\"SKIN\"\\s*:\\s*\\{\\s*\"url\"\\s*:\\s*\"(https?://[^\"]+)\"");
   private static final Pattern SLIM = Pattern.compile("\"model\"\\s*:\\s*\"slim\"");
   public static final int NOISE_SIZE = 256;

   private SkyAtlas() {
   }

   public static SkyAtlas.Skin fetchSkin(String name) {
      try {
         HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).followRedirects(Redirect.NORMAL).build();
         String profile = get(http, "https://api.mojang.com/users/profiles/minecraft/" + name);
         Matcher id = ID.matcher(profile);
         if (!id.find()) {
            return null;
         } else {
            String session = get(http, "https://sessionserver.mojang.com/session/minecraft/profile/" + id.group(1));
            Matcher value = VALUE.matcher(session);
            if (!value.find()) {
               return null;
            } else {
               String textures = new String(Base64.getDecoder().decode(value.group(1)), StandardCharsets.UTF_8);
               Matcher url = SKIN_URL.matcher(textures);
               if (!url.find()) {
                  return null;
               } else {
                  HttpResponse<byte[]> png = http.send(
                     HttpRequest.newBuilder(URI.create(url.group(1).replace("http://", "https://"))).timeout(Duration.ofSeconds(10L)).build(),
                     BodyHandlers.ofByteArray()
                  );
                  if (png.statusCode() != 200) {
                     return null;
                  } else {
                     BufferedImage img = ImageIO.read(new ByteArrayInputStream(png.body()));
                     return img == null || img.getWidth() != 64 || img.getHeight() != 64 && img.getHeight() != 32
                        ? null
                        : new SkyAtlas.Skin(img, SLIM.matcher(textures).find());
                  }
               }
            }
         }
      } catch (Exception var10) {
         return null;
      }
   }

   private static String get(HttpClient http, String url) throws Exception {
      HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10L)).build(), BodyHandlers.ofString());
      if (res.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + res.statusCode() + " for " + url);
      } else {
         return res.body();
      }
   }

   public static int[] noise() {
      int n = 256;
      int[] r = new int[n * n];
      Random rng = new Random(24301L);

      for (int i = 0; i < r.length; i++) {
         r[i] = rng.nextInt(256);
      }

      int[] px = new int[n * n];

      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            int g = r[(y - 17 & n - 1) * n + (x - 37 & n - 1)];
            px[y * n + x] = 0xFF000000 | r[y * n + x] << 16 | g << 8;
         }
      }

      return px;
   }

   public static int[] build(BufferedImage skin, String rocketText, String nametag) {
      int[] px = new int[32768];
      int[] s = skin != null ? normalize(skin) : fallbackSkin();

      for (int y = 0; y < 64; y++) {
         System.arraycopy(s, y * 64, px, y * 256, 64);
      }

      drawText(px, 64, rocketText, 236, 26);
      drawText(px, 96, nametag, 150, 24);
      return px;
   }

   private static int[] normalize(BufferedImage img) {
      int[] s = new int[4096];

      for (int y = 0; y < img.getHeight(); y++) {
         for (int x = 0; x < 64; x++) {
            s[y * 64 + x] = img.getRGB(x, y);
         }
      }

      if (img.getHeight() == 32) {
         copy(s, 40, 16, 32, 48, 16, 16);
         copy(s, 0, 16, 16, 48, 16, 16);
      }

      return s;
   }

   private static void copy(int[] s, int sx, int sy, int dx, int dy, int w, int h) {
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            s[(dy + y) * 64 + dx + x] = s[(sy + y) * 64 + sx + x];
         }
      }
   }

   private static int[] fallbackSkin() {
      int[] s = new int[4096];
      int skinTone = -2052987;
      int hair = -12901356;
      int shirt = -8699964;
      int shirtDark = -10868074;
      int pants = -14012565;
      int shoes = -14935004;
      fill(s, 0, 0, 32, 16, skinTone);
      fill(s, 8, 0, 8, 8, hair);
      fill(s, 0, 8, 32, 2, hair);
      fill(s, 9, 12, 2, 1, -1);
      fill(s, 13, 12, 2, 1, -1);
      fill(s, 10, 12, 1, 1, -11915360);
      fill(s, 13, 12, 1, 1, -11915360);
      fill(s, 11, 14, 2, 1, -7712704);
      fill(s, 16, 16, 24, 16, shirt);
      fill(s, 20, 20, 8, 1, shirtDark);
      fill(s, 40, 16, 16, 16, shirt);
      fill(s, 40, 28, 16, 4, skinTone);
      fill(s, 32, 48, 16, 16, shirt);
      fill(s, 32, 60, 16, 4, skinTone);
      fill(s, 0, 16, 16, 16, pants);
      fill(s, 0, 29, 16, 3, shoes);
      fill(s, 16, 48, 16, 16, pants);
      fill(s, 16, 61, 16, 3, shoes);
      return s;
   }

   private static void fill(int[] s, int x0, int y0, int w, int h, int argb) {
      for (int y = y0; y < y0 + h; y++) {
         for (int x = x0; x < x0 + w; x++) {
            s[y * 64 + x] = argb;
         }
      }
   }

   private static void drawText(int[] px, int rowY, String text, int maxWidth, int maxSize) {
      try {
         drawTextAwt(px, rowY, text, maxWidth, maxSize);
      } catch (Throwable var6) {
      }
   }

   private static void drawTextAwt(int[] px, int rowY, String text, int maxWidth, int maxSize) {
      if (text != null && !text.isBlank()) {
         BufferedImage img = new BufferedImage(256, 32, 2);
         Graphics2D g = img.createGraphics();
         g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
         int size = maxSize;

         Font font;
         FontMetrics fm;
         do {
            font = new Font("SansSerif", 1, size);
            fm = g.getFontMetrics(font);
         } while (fm.stringWidth(text) > maxWidth && --size > 8);

         g.setFont(font);
         g.setColor(Color.WHITE);
         int x = (256 - fm.stringWidth(text)) / 2;
         int y = (32 - fm.getHeight()) / 2 + fm.getAscent();
         g.drawString(text, x, y);
         g.dispose();

         for (int y2 = 0; y2 < 32; y2++) {
            for (int x2 = 0; x2 < 256; x2++) {
               int a = img.getRGB(x2, y2) >>> 24;
               px[(rowY + y2) * 256 + x2] = a << 24 | 16777215;
            }
         }
      }
   }

   public record Skin(BufferedImage image, boolean slim) {
   }
}
