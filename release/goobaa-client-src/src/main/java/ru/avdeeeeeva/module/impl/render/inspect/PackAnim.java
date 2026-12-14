package ru.avdeeeeeva.module.impl.render.inspect;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class PackAnim {
   static final int POSITION = 0;
   static final int ROTATION = 1;
   static final int SCALE = 2;
   private static final String[] CHANNELS = new String[]{"position", "rotation", "scale"};
   final String name;
   final Map<String, PackAnim.Track[]> bones = new LinkedHashMap<>();
   final float length;
   final float[] soundTimes;
   final String[] sounds;

   PackAnim(String name, JsonObject json) {
      this.name = name;
      float end = 0.0F;
      if (json.has("bones") && json.get("bones").isJsonObject()) {
         for (Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
            if (bone.getValue().isJsonObject()) {
               JsonObject channels = bone.getValue().getAsJsonObject();
               PackAnim.Track[] tracks = new PackAnim.Track[3];
               boolean any = false;

               for (int type = 0; type < 3; type++) {
                  JsonElement e = channels.get(CHANNELS[type]);
                  if (e != null) {
                     PackAnim.Track track = PackAnim.Track.read(type, e);
                     if (track != null) {
                        tracks[type] = track;
                        any = true;
                        end = Math.max(end, track.times[track.times.length - 1]);
                     }
                  }
               }

               if (any) {
                  this.bones.put(bone.getKey(), tracks);
               }
            }
         }
      }

      List<Float> times = new ArrayList<>();
      List<String> names = new ArrayList<>();
      if (json.has("sound_effects") && json.get("sound_effects").isJsonObject()) {
         TreeMap<Float, String> sorted = new TreeMap<>();

         for (Entry<String, JsonElement> e : json.getAsJsonObject("sound_effects").entrySet()) {
            try {
               float t = Float.parseFloat(e.getKey());
               JsonElement v = e.getValue();
               if (v.isJsonArray() && !v.getAsJsonArray().isEmpty()) {
                  v = v.getAsJsonArray().get(0);
               }

               if (v.isJsonObject() && v.getAsJsonObject().has("effect")) {
                  sorted.put(t, v.getAsJsonObject().get("effect").getAsString());
               }
            } catch (NumberFormatException var12) {
            }
         }

         for (Entry<Float, String> e : sorted.entrySet()) {
            times.add(e.getKey());
            names.add(e.getValue());
            end = Math.max(end, e.getKey());
         }
      }

      this.soundTimes = new float[times.size()];

      for (int i = 0; i < times.size(); i++) {
         this.soundTimes[i] = times.get(i);
      }

      this.sounds = names.toArray(new String[0]);
      this.length = end;
   }

   static Map<String, PackAnim> readFile(JsonObject file) {
      Map<String, PackAnim> result = new LinkedHashMap<>();
      if (!file.has("animations")) {
         return result;
      } else {
         for (Entry<String, JsonElement> e : file.getAsJsonObject("animations").entrySet()) {
            if (e.getValue().isJsonObject()) {
               result.put(e.getKey(), new PackAnim(e.getKey(), e.getValue().getAsJsonObject()));
            }
         }

         return result;
      }
   }

   @Environment(EnvType.CLIENT)
   static final class Track {
      final int type;
      final float[] times;
      final float[][] values;
      final boolean[] catmull;

      private Track(int type, float[] times, float[][] values, boolean[] catmull) {
         this.type = type;
         this.times = times;
         this.values = values;
         this.catmull = catmull;
      }

      static PackAnim.Track read(int type, JsonElement e) {
         TreeMap<Double, float[]> keys = new TreeMap<>();
         TreeMap<Double, Boolean> modes = new TreeMap<>();
         if (e.isJsonPrimitive()) {
            if (!e.getAsJsonPrimitive().isNumber()) {
               return null;
            }

            float v = e.getAsFloat();
            keys.put(0.0, new float[]{v, v, v});
         } else if (e.isJsonArray()) {
            keys.put(0.0, PackGeo.vec(e, 0.0F));
         } else if (e.isJsonObject()) {
            for (Entry<String, JsonElement> k : e.getAsJsonObject().entrySet()) {
               double t;
               try {
                  t = Double.parseDouble(k.getKey());
               } catch (NumberFormatException var13) {
                  return null;
               }

               JsonElement v = k.getValue();
               if (v.isJsonObject()) {
                  JsonObject o = v.getAsJsonObject();
                  float[] pre = o.has("pre") && o.get("pre").isJsonArray() ? PackGeo.vec(o.get("pre"), 0.0F) : null;
                  float[] post = o.has("post") && o.get("post").isJsonArray() ? PackGeo.vec(o.get("post"), 0.0F) : null;
                  float[] value;
                  if (pre != null && post != null) {
                     value = new float[]{pre[0], pre[1], pre[2], post[0], post[1], post[2]};
                  } else if (pre != null) {
                     value = pre;
                  } else {
                     if (post == null) {
                        continue;
                     }

                     value = post;
                  }

                  keys.put(t, value);
                  modes.put(t, o.has("lerp_mode") && "catmullrom".equalsIgnoreCase(o.get("lerp_mode").getAsString()));
               } else {
                  keys.put(t, PackGeo.vec(v, 0.0F));
               }
            }
         }

         if (keys.isEmpty()) {
            return null;
         } else {
            float[] times = new float[keys.size()];
            float[][] values = new float[keys.size()][];
            boolean[] catmull = new boolean[keys.size()];
            int i = 0;

            for (Entry<Double, float[]> k : keys.entrySet()) {
               times[i] = k.getKey().floatValue();
               float[] v = (float[])k.getValue().clone();

               for (int j = 0; j < v.length; j++) {
                  if (type == 0) {
                     v[j] /= 16.0F;
                  } else if (type == 1) {
                     v[j] = (float)Math.toRadians(v[j]);
                  }
               }

               values[i] = v;
               catmull[i] = Boolean.TRUE.equals(modes.get(k.getKey()));
               i++;
            }

            return new PackAnim.Track(type, times, values, catmull);
         }
      }

      void sample(float t, float[] out) {
         int n = this.times.length;
         int from = Arrays.binarySearch(this.times, t);
         if (from < 0) {
            from = Math.max(0, -from - 2);
         }

         int to = Math.min(n - 1, from + 1);
         float alpha;
         if (t <= this.times[0]) {
            alpha = 0.0F;
         } else if (t >= this.times[n - 1]) {
            alpha = 1.0F;
         } else {
            alpha = (t - this.times[from]) / (this.times[from + 1] - this.times[from]);
         }

         if (!this.catmull[from] && !this.catmull[to]) {
            if (from == to) {
               this.value(to, alpha > 0.0F, out, 0);
            } else {
               float[] y = new float[6];
               this.value(from, true, y, 0);
               this.value(to, false, y, 3);

               for (int c = 0; c < 3; c++) {
                  out[c] = y[c] * (1.0F - alpha) + y[3 + c] * alpha;
               }
            }
         } else {
            if (n == 1) {
               this.value(0, alpha > 0.0F, out, 0);
               return;
            }

            int prev = from == 0 ? 0 : from - 1;
            int next = to == n - 1 ? n - 1 : to + 1;
            float[] y = new float[12];
            this.value(prev, true, y, 0);
            this.value(from, false, y, 3);
            this.value(to, false, y, 6);
            this.value(next, false, y, 9);

            for (int c = 0; c < 3; c++) {
               out[c] = spline(y[c], y[3 + c], y[6 + c], y[9 + c], alpha);
            }
         }
      }

      void sampleLoop(float t, float length, float[] out) {
         int n = this.times.length;
         float first = this.times[0];
         float last = this.times[n - 1];
         float gap = first + length - last;
         if (n >= 2 && !(gap <= 1.0E-4F) && (!(t >= first) || !(t <= last))) {
            float into = t < first ? t + length - last : t - last;
            float alpha = Math.max(0.0F, Math.min(1.0F, into / gap));
            float[] y = new float[6];
            this.value(n - 1, true, y, 0);
            this.value(0, false, y, 3);

            for (int c = 0; c < 3; c++) {
               out[c] = y[c] * (1.0F - alpha) + y[3 + c] * alpha;
            }
         } else {
            this.sample(t, out);
         }
      }

      private void value(int index, boolean post, float[] out, int at) {
         float[] v = this.values[index];
         int offset = post && v.length == 6 ? 3 : 0;
         out[at] = v[offset];
         out[at + 1] = v[offset + 1];
         out[at + 2] = v[offset + 2];
      }

      private static float spline(float y0, float y1, float y2, float y3, float a) {
         float v0 = (y2 - y0) * 0.5F;
         float v1 = (y3 - y1) * 0.5F;
         float t2 = a * a;
         float t3 = a * t2;
         return (2.0F * t3 - 3.0F * t2 + 1.0F) * y1 + (-2.0F * t3 + 3.0F * t2) * y2 + (t3 - 2.0F * t2 + a) * v0 + (t3 - t2) * v1;
      }
   }
}
