package ru.avdeeeeeva.utils.sound;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;

@Environment(EnvType.CLIENT)
public final class KeySoundPack {
   private static final Map<String, KeySoundPack> CACHE = new ConcurrentHashMap<>();
   private static final double TARGET_PEAK = 0.5;
   private final Map<Integer, float[]> byScancode = new HashMap<>();
   private final List<float[]> all = new ArrayList<>();
   private final Random random = new Random();
   private volatile boolean ready;

   public static KeySoundPack get(String folder) {
      KeySoundPack pack = CACHE.computeIfAbsent(folder, f -> {
         KeySoundPack p = new KeySoundPack();
         KeySoundEngine.LOADER.submit(() -> p.load(f));
         return p;
      });
      return pack.ready ? pack : null;
   }

   public float[] sample(int scancode) {
      float[] s = this.byScancode.get(scancode);
      if (s == null && !this.all.isEmpty()) {
         s = this.all.get(this.random.nextInt(this.all.size()));
      }

      return s;
   }

   private void load(String folder) {
      try {
         String base = "/assets/client/creamykeys/" + folder + "/";

         JsonObject config;
         try (InputStream in = KeySoundPack.class.getResourceAsStream(base + "config.json")) {
            if (in == null) {
               return;
            }

            config = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
         }

         JsonObject defines = config.getAsJsonObject("defines");
         String type = config.has("key_define_type") ? config.get("key_define_type").getAsString() : "single";
         Map<String, float[]> unique = new HashMap<>();
         if (type.equals("multi")) {
            for (Entry<String, JsonElement> entry : defines.entrySet()) {
               if (entry.getValue() != null && !entry.getValue().isJsonNull()) {
                  String file = entry.getValue().getAsString();
                  float[] data = unique.computeIfAbsent(file, name -> readWav(base + name));
                  if (data != null) {
                     this.byScancode.put(Integer.parseInt(entry.getKey()), data);
                  }
               }
            }
         } else {
            float[] sprite = readOgg(base + config.get("sound").getAsString());
            if (sprite == null) {
               return;
            }

            for (Entry<String, JsonElement> entryx : defines.entrySet()) {
               if (entryx.getValue().isJsonArray()) {
                  int start = entryx.getValue().getAsJsonArray().get(0).getAsInt();
                  int length = entryx.getValue().getAsJsonArray().get(1).getAsInt();
                  float[] data = unique.computeIfAbsent(start + ":" + length, key -> slice(sprite, start, length));
                  if (data != null) {
                     this.byScancode.put(Integer.parseInt(entryx.getKey()), data);
                  }
               }
            }
         }

         double peak = 0.0;

         for (float[] data : unique.values()) {
            if (data != null) {
               for (float v : data) {
                  peak = Math.max(peak, (double)Math.abs(v));
               }
            }
         }

         float gain = peak > 1.0E-4 ? (float)(0.5 / peak) : 1.0F;

         for (float[] datax : unique.values()) {
            if (datax != null) {
               for (int i = 0; i < datax.length; i++) {
                  datax[i] *= gain;
               }

               this.all.add(datax);
            }
         }

         this.ready = !this.all.isEmpty();
      } catch (Throwable var17) {
      }
   }

   private static float[] slice(float[] sprite, int startMs, int lengthMs) {
      int from = (int)(startMs * 44100L / 1000L);
      int to = Math.min(sprite.length, from + (int)(lengthMs * 44100L / 1000L));
      if (from >= to) {
         return null;
      } else {
         float[] out = new float[to - from];
         System.arraycopy(sprite, from, out, 0, out.length);
         int fade = Math.min(out.length, 220);

         for (int i = 0; i < fade; i++) {
            out[out.length - 1 - i] = out[out.length - 1 - i] * ((float)i / fade);
         }

         return out;
      }
   }

   private static float[] readWav(String path) {
      try {
         float[] var19;
         try (InputStream raw = KeySoundPack.class.getResourceAsStream(path)) {
            if (raw == null) {
               return null;
            }

            byte[] bytes = raw.readAllBytes();
            AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes));
            AudioFormat src = in.getFormat();
            AudioFormat pcm = new AudioFormat(src.getSampleRate(), 16, src.getChannels(), true, false);
            AudioInputStream conv = AudioSystem.getAudioInputStream(pcm, in);
            byte[] data = conv.readAllBytes();
            int channels = pcm.getChannels();
            int frames = data.length / (2 * channels);
            float[] mono = new float[frames];

            for (int f = 0; f < frames; f++) {
               float sum = 0.0F;

               for (int c = 0; c < channels; c++) {
                  int idx = (f * channels + c) * 2;
                  sum += (short)(data[idx] & 255 | data[idx + 1] << 8) / 32768.0F;
               }

               mono[f] = sum / channels;
            }

            var19 = resample(mono, (int)src.getSampleRate());
         }

         return var19;
      } catch (Throwable var17) {
         return null;
      }
   }

   private static float[] readOgg(String path) {
      try (InputStream raw = KeySoundPack.class.getResourceAsStream(path)) {
         if (raw == null) {
            return null;
         } else {
            byte[] bytes = raw.readAllBytes();
            ByteBuffer buffer = MemoryUtil.memAlloc(bytes.length);

            try {
               MemoryStack stack = MemoryStack.stackPush();

               Object var38x;
               label294: {
                  float[] var39;
                  try {
                     buffer.put(bytes).flip();
                     IntBuffer channelsBuf = stack.mallocInt(1);
                     IntBuffer rateBuf = stack.mallocInt(1);
                     ShortBuffer pcm = STBVorbis.stb_vorbis_decode_memory(buffer, channelsBuf, rateBuf);
                     if (pcm == null) {
                        var38x = null;
                        break label294;
                     }

                     try {
                        int channels = channelsBuf.get(0);
                        int frames = pcm.remaining() / channels;
                        float[] mono = new float[frames];

                        for (int f = 0; f < frames; f++) {
                           float sum = 0.0F;

                           for (int c = 0; c < channels; c++) {
                              sum += pcm.get(f * channels + c) / 32768.0F;
                           }

                           mono[f] = sum / channels;
                        }

                        var39 = resample(mono, rateBuf.get(0));
                     } finally {
                        LibCStdlib.free(pcm);
                     }
                  } catch (Throwable var35) {
                     if (stack != null) {
                        try {
                           stack.close();
                        } catch (Throwable var331) {
                           var35.addSuppressed(var331);
                        }
                     }

                     throw var35;
                  }

                  if (stack != null) {
                     stack.close();
                  }

                  return var39;
               }

               if (stack != null) {
                  stack.close();
               }

               return (float[])var38x;
            } finally {
               MemoryUtil.memFree(buffer);
            }
         }
      } catch (Throwable var381) {
         return null;
      }
   }

   private static float[] resample(float[] in, int rate) {
      if (rate != 44100 && rate > 0) {
         double ratio = rate / 44100.0;
         int n = (int)(in.length / ratio);
         float[] out = new float[n];

         for (int i = 0; i < n; i++) {
            double pos = i * ratio;
            int idx = (int)pos;
            double frac = pos - idx;
            float a = in[Math.min(idx, in.length - 1)];
            float b = in[Math.min(idx + 1, in.length - 1)];
            out[i] = (float)(a + (b - a) * frac);
         }

         return out;
      } else {
         return in;
      }
   }
}
