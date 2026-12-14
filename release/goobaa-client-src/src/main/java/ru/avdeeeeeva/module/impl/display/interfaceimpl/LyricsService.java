package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.Character.UnicodeScript;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class LyricsService {
   private static final Pattern TIME_TAG = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)]");
   private static final Pattern NOISE = Pattern.compile(
      "(?i)\\s*[(\\[][^)\\]]*(official|video|audio|lyric|visuali[sz]er|remaster|explicit|clean|hq|hd|4k|free download|prod\\.?|music video|m/?v|live|version|edit|extended|out now|premiere)[^)\\]]*[)\\]]"
   );
   private static final Pattern FEAT = Pattern.compile("(?i)\\s*[(\\[]?\\s*(feat\\.?|ft\\.?|featuring)\\s+[^)\\]]*[)\\]]?");
   private static final Pattern DASH_SUFFIX = Pattern.compile("(?i)\\s+-\\s+(.*remaster.*|.*version.*|.*edit.*|live.*|mono|stereo)$");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6L)).followRedirects(Redirect.NORMAL).build();
   private static final Map<String, LyricsService.Result> CACHE = new ConcurrentHashMap<>();
   private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "goobaa-lyrics");
      thread.setDaemon(true);
      return thread;
   });
   private static final Pattern YRC_LINE = Pattern.compile("^\\[(\\d+),(\\d+)](.*)$");
   private static final Pattern YRC_WORD = Pattern.compile("\\((\\d+),(\\d+),\\d+\\)(.*?)(?=\\(\\d+,\\d+,\\d+\\)|$)");

   private LyricsService() {
   }

   public static LyricsService.Result get(String title, String artist, long durationSec) {
      String key = (title + "\u0000" + artist).toLowerCase(Locale.ROOT);
      LyricsService.Result cached = CACHE.get(key);
      if (cached != null) {
         return cached;
      } else {
         CACHE.put(key, LyricsService.Result.LOADING);
         EXECUTOR.submit(() -> {
            LyricsService.Result result;
            try {
               result = find(title, artist, durationSec);
            } catch (Throwable var7) {
               result = null;
            }

            CACHE.put(key, result == null ? LyricsService.Result.NONE : result);
         });
         return LyricsService.Result.LOADING;
      }
   }

   private static LyricsService.Result find(String title, String artist, long duration) throws Exception {
      String cleanTitle = cleanTitle(title);
      String cleanArtist = cleanArtist(artist);
      List<String[]> attempts = new ArrayList<>();
      String fullArtist = artist == null ? "" : artist.trim();
      if (!fullArtist.isEmpty() && !fullArtist.equals(cleanArtist)) {
         attempts.add(new String[]{cleanTitle, fullArtist});
      }

      attempts.add(new String[]{cleanTitle, cleanArtist});
      int dash = cleanTitle.indexOf(" - ");
      if (dash > 0) {
         attempts.add(new String[]{cleanTitle.substring(dash + 3).trim(), cleanArtist(cleanTitle.substring(0, dash))});
         attempts.add(new String[]{cleanTitle.substring(0, dash).trim(), cleanArtist(cleanTitle.substring(dash + 3))});
      }

      for (String[] attempt : attempts) {
         if (!attempt[0].isEmpty()) {
            try {
               LyricsService.Result words = netEase(attempt[0], attempt[1], duration);
               if (words != null) {
                  return words;
               }
            } catch (Exception var12) {
            }
         }
      }

      for (String[] attemptx : attempts) {
         if (!attemptx[0].isEmpty()) {
            LyricsService.Result exact = parse(
               fetchObject(
                  "https://lrclib.net/api/get?track_name="
                     + enc(attemptx[0])
                     + "&artist_name="
                     + enc(attemptx[1])
                     + (duration > 0L ? "&duration=" + duration : "")
               )
            );
            if (exact != null) {
               return exact;
            }
         }
      }

      for (String[] attemptxx : attempts) {
         if (!attemptxx[0].isEmpty()) {
            LyricsService.Result found = best(
               fetchArray("https://lrclib.net/api/search?track_name=" + enc(attemptxx[0]) + "&artist_name=" + enc(attemptxx[1])), duration
            );
            if (found != null) {
               return found;
            }
         }
      }

      return best(fetchArray("https://lrclib.net/api/search?q=" + enc((cleanTitle + " " + cleanArtist).trim())), duration);
   }

   private static LyricsService.Result netEase(String title, String artist, long duration) throws Exception {
      JsonObject search = fetchObject("https://music.163.com/api/search/get?type=1&limit=10&s=" + enc((title + " " + artist).trim()));
      if (search != null && search.has("result") && search.get("result").isJsonObject()) {
         JsonObject result = search.getAsJsonObject("result");
         if (result.has("songs") && result.get("songs").isJsonArray()) {
            String wantTitle = norm(title);
            String wantArtist = norm(artist);

            for (JsonElement element : result.getAsJsonArray("songs")) {
               if (element.isJsonObject()) {
                  JsonObject song = element.getAsJsonObject();
                  String name = norm(song.has("name") ? song.get("name").getAsString() : "");
                  if (!name.isEmpty() && (name.equals(wantTitle) || norm(cleanTitle(song.get("name").getAsString())).equals(wantTitle))) {
                     boolean artistOk = wantArtist.isEmpty();
                     if (song.has("artists") && song.get("artists").isJsonArray()) {
                        for (JsonElement a : song.getAsJsonArray("artists")) {
                           String an = a.isJsonObject() && a.getAsJsonObject().has("name") ? norm(a.getAsJsonObject().get("name").getAsString()) : "";
                           if (!an.isEmpty() && !wantArtist.isEmpty() && (an.contains(wantArtist) || wantArtist.contains(an))) {
                              artistOk = true;
                           }
                        }
                     }

                     if (artistOk) {
                        long ms = song.has("duration") ? song.get("duration").getAsLong() : 0L;
                        if (duration <= 0L || ms <= 0L || !(Math.abs(ms / 1000.0 - duration) > 3.0)) {
                           JsonObject lyric = fetchObject("https://music.163.com/api/song/lyric?lv=1&yv=1&tv=-1&id=" + song.get("id").getAsLong());
                           if (lyric != null && lyric.has("yrc") && lyric.get("yrc").isJsonObject() && lyric.getAsJsonObject("yrc").has("lyric")) {
                              List<LyricsService.Line> lines = parseYrc(lyric.getAsJsonObject("yrc").get("lyric").getAsString());
                              return lines.size() >= 3 ? new LyricsService.Result(LyricsService.Status.FOUND, lines) : null;
                           } else {
                              return null;
                           }
                        }
                     }
                  }
               }
            }

            return null;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   static List<LyricsService.Line> parseYrc(String yrc) {
      List<LyricsService.Line> lines = new ArrayList<>();

      for (String raw : yrc.split("\\r?\\n")) {
         Matcher line = YRC_LINE.matcher(raw.trim());
         if (line.matches()) {
            double lineStart = Long.parseLong(line.group(1)) / 1000.0;
            double lineEnd = lineStart + Long.parseLong(line.group(2)) / 1000.0;
            List<LyricsService.Word> words = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            Matcher word = YRC_WORD.matcher(line.group(3));

            while (word.find()) {
               String w = word.group(3);
               double start = Long.parseLong(word.group(1)) / 1000.0;
               double end = start + Long.parseLong(word.group(2)) / 1000.0;
               text.append(w);

               for (String piece : w.trim().split("\\s+")) {
                  if (!piece.isEmpty()) {
                     words.add(new LyricsService.Word(piece, start, Math.max(end, start + 0.01)));
                  }
               }
            }

            String full = text.toString().trim();
            if (!words.isEmpty() && !full.chars().noneMatch(Character::isLetterOrDigit) && !isCredit(full)) {
               lines.add(new LyricsService.Line(full, lineStart, Math.max(lineEnd, words.get(words.size() - 1).end()), words));
            }
         }
      }

      lines.sort((a, b) -> Double.compare(a.start(), b.start()));
      return lines;
   }

   private static boolean isCredit(String text) {
      int colon = Math.max(text.indexOf(" : "), text.indexOf(65306));
      if (colon >= 0 && colon <= 24) {
         String head = text.substring(0, colon);
         return head.codePoints().anyMatch(c -> UnicodeScript.of(c) == UnicodeScript.HAN)
            || head.toLowerCase(Locale.ROOT).matches(".*(produc|writ|compos|lyric|arrang|mix|master|engineer|vocal|record).*");
      } else {
         return false;
      }
   }

   private static String norm(String value) {
      return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
   }

   private static LyricsService.Result best(JsonArray results, long duration) {
      if (results == null) {
         return null;
      } else {
         JsonObject pick = null;
         double pickDiff = Double.MAX_VALUE;

         for (JsonElement element : results) {
            if (element.isJsonObject()) {
               JsonObject object = element.getAsJsonObject();
               if (object.has("syncedLyrics") && !object.get("syncedLyrics").isJsonNull()) {
                  double length = object.has("duration") && !object.get("duration").isJsonNull() ? object.get("duration").getAsDouble() : 0.0;
                  double diff = duration > 0L && length > 0.0 ? Math.abs(length - duration) : 0.0;
                  if ((duration <= 0L || !(length > 0.0) || !(diff > 8.0)) && diff < pickDiff) {
                     pickDiff = diff;
                     pick = object;
                  }
               }
            }
         }

         return parse(pick);
      }
   }

   private static LyricsService.Result parse(JsonObject object) {
      if (object != null && object.has("syncedLyrics") && !object.get("syncedLyrics").isJsonNull()) {
         List<LyricsService.Line> lines = parseLrc(object.get("syncedLyrics").getAsString());
         return lines.isEmpty() ? null : new LyricsService.Result(LyricsService.Status.FOUND, lines);
      } else {
         return null;
      }
   }

   static List<LyricsService.Line> parseLrc(String lrc) {
      List<double[]> times = new ArrayList<>();
      List<String> texts = new ArrayList<>();

      for (String raw : lrc.split("\\r?\\n")) {
         Matcher matcher = TIME_TAG.matcher(raw);
         int end = 0;

         List<Double> stamps;
         for (stamps = new ArrayList<>(); matcher.find() && matcher.start() == end; end = matcher.end()) {
            stamps.add(Integer.parseInt(matcher.group(1)) * 60.0 + Double.parseDouble(matcher.group(2).replace(':', '.')));
         }

         if (!stamps.isEmpty()) {
            String text = raw.substring(end).trim();
            if (text.chars().noneMatch(Character::isLetterOrDigit)) {
               text = "";
            }

            for (double stamp : stamps) {
               times.add(new double[]{stamp, texts.size()});
               texts.add(text);
            }
         }
      }

      times.sort((a, b) -> Double.compare(a[0], b[0]));
      List<LyricsService.Line> lines = new ArrayList<>();

      for (int i = 0; i < times.size(); i++) {
         String text = texts.get((int)times.get(i)[1]);
         if (!text.isEmpty()) {
            double start = times.get(i)[0];
            double next = i + 1 < times.size() ? times.get(i + 1)[0] : start + 6.0;
            lines.add(timeWords(text, start, next));
         }
      }

      return lines;
   }

   private static LyricsService.Line timeWords(String text, double start, double next) {
      String[] parts = text.trim().split("\\s+");
      double[] natural = new double[parts.length];
      double total = 0.0;

      for (int i = 0; i < parts.length; i++) {
         int letters = 0;

         for (char c : parts[i].toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
               letters++;
            }
         }

         natural[i] = 0.16 + 0.06 * Math.max(1, letters);
         total += natural[i];
      }

      double room = Math.max(0.2, next - start - 0.05);
      double span = Math.min(room, total * 2.4);
      double factor = span / total;
      List<LyricsService.Word> words = new ArrayList<>();
      double t = start;

      for (int i = 0; i < parts.length; i++) {
         double length = natural[i] * factor;
         words.add(new LyricsService.Word(parts[i], t, t + length));
         t += length;
      }

      return new LyricsService.Line(text, start, t, words);
   }

   private static String cleanTitle(String title) {
      String s = title == null ? "" : title;
      s = NOISE.matcher(s).replaceAll("");
      s = FEAT.matcher(s).replaceAll("");
      s = DASH_SUFFIX.matcher(s).replaceAll("");
      return s.replace('"', ' ').replaceAll("\\s+", " ").trim();
   }

   private static String cleanArtist(String artist) {
      String s = artist == null ? "" : artist;
      s = s.replaceAll("(?i)\\s*-\\s*topic$", "").replaceAll("(?i)vevo$", "");
      s = s.split("(?i),|&| x | feat\\.? | ft\\.? | featuring |;|/")[0];
      return s.trim();
   }

   private static String enc(String value) {
      return URLEncoder.encode(value, StandardCharsets.UTF_8);
   }

   private static JsonElement fetch(String url) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .timeout(Duration.ofSeconds(8L))
         .header("User-Agent", url.contains("163.com") ? "Mozilla/5.0" : "Goobaa Client 1.0 (Minecraft mod lyrics HUD)")
         .header("Referer", url.contains("163.com") ? "https://music.163.com" : "https://lrclib.net")
         .GET()
         .build();
      HttpResponse<String> response = HTTP.send(request, BodyHandlers.ofString(StandardCharsets.UTF_8));
      return response.statusCode() != 200 ? null : JsonParser.parseString(response.body());
   }

   private static JsonObject fetchObject(String url) throws Exception {
      JsonElement element = fetch(url);
      return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
   }

   private static JsonArray fetchArray(String url) throws Exception {
      JsonElement element = fetch(url);
      return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
   }

   @Environment(EnvType.CLIENT)
   public record Line(String text, double start, double end, List<LyricsService.Word> words) {
   }

   @Environment(EnvType.CLIENT)
   public record Result(LyricsService.Status status, List<LyricsService.Line> lines) {
      static final LyricsService.Result LOADING = new LyricsService.Result(LyricsService.Status.LOADING, List.of());
      static final LyricsService.Result NONE = new LyricsService.Result(LyricsService.Status.NONE, List.of());
   }

   @Environment(EnvType.CLIENT)
   public static enum Status {
      LOADING,
      FOUND,
      NONE;
   }

   @Environment(EnvType.CLIENT)
   public record Word(String text, double start, double end) {
      public float progress(double time) {
         if (time <= this.start) {
            return 0.0F;
         } else {
            return time >= this.end ? 1.0F : (float)((time - this.start) / (this.end - this.start));
         }
      }
   }
}
