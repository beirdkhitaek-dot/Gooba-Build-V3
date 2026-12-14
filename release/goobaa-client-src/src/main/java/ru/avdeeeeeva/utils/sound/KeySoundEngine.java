package ru.avdeeeeeva.utils.sound;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class KeySoundEngine {
   public static final int RATE = 44100;
   private static final int VARIANTS = 5;
   private static final int CHUNK = 256;
   private static KeySoundEngine instance;
   private final Map<KeySoundEngine.Style, Map<KeySoundEngine.Sound, float[][]>> bank = new EnumMap<>(KeySoundEngine.Style.class);
   private final ConcurrentLinkedQueue<KeySoundEngine.Voice> incoming = new ConcurrentLinkedQueue<>();
   private final Random random = new Random();
   private volatile boolean running;
   private volatile boolean muted;
   private final Set<KeySoundEngine.Style> building = EnumSet.noneOf(KeySoundEngine.Style.class);
   public static final ExecutorService LOADER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Goobaa-CreamyKeys-Loader");
      t.setDaemon(true);
      t.setPriority(1);
      return t;
   });
   private Thread thread;

   public static synchronized KeySoundEngine get() {
      if (instance == null) {
         instance = new KeySoundEngine();
      }

      return instance;
   }

   public synchronized void start() {
      this.muted = false;
      if (!this.running) {
         this.running = true;
         this.thread = new Thread(this::mixLoop, "Goobaa-CreamyKeys");
         this.thread.setDaemon(true);
         this.thread.setPriority(9);
         this.thread.start();
      }
   }

   public synchronized void stop() {
      this.muted = true;
      this.incoming.clear();
   }

   public void prewarm(KeySoundEngine.Style style) {
      synchronized (this.bank) {
         if (this.bank.containsKey(style) || !this.building.add(style)) {
            return;
         }
      }

      LOADER.submit(() -> {
         Map<KeySoundEngine.Sound, float[][]> built = synthStyle(style);
         synchronized (this.bank) {
            this.bank.put(style, built);
            this.building.remove(style);
         }
      });
   }

   public void play(KeySoundEngine.Style style, KeySoundEngine.Sound sound, float volume) {
      if (this.running && !this.muted && !(volume <= 0.001F)) {
         Map<KeySoundEngine.Sound, float[][]> styleBank;
         synchronized (this.bank) {
            styleBank = this.bank.get(style);
         }

         if (styleBank == null) {
            this.prewarm(style);
         } else {
            float[][] variants = styleBank.get(sound);
            float[] data = variants[this.random.nextInt(variants.length)];
            double pitch = 1.0 + (this.random.nextDouble() - 0.5) * 0.08;
            this.incoming.add(new KeySoundEngine.Voice(data, volume, pitch));
         }
      }
   }

   public void playData(float[] data, float volume) {
      if (this.running && !this.muted && data != null && !(volume <= 0.001F)) {
         double pitch = 1.0 + (this.random.nextDouble() - 0.5) * 0.04;
         this.incoming.add(new KeySoundEngine.Voice(data, volume, pitch));
      }
   }

   private void mixLoop() {
      SourceDataLine line = null;

      try {
         AudioFormat format = new AudioFormat(44100.0F, 16, 1, true, false);
         line = AudioSystem.getSourceDataLine(format);
         line.open(format, 3072);
         line.start();
         List<KeySoundEngine.Voice> voices = new ArrayList<>();
         float[] mix = new float[256];
         byte[] out = new byte[512];

         while (this.running) {
            KeySoundEngine.Voice v;
            while ((v = this.incoming.poll()) != null) {
               if (voices.size() < 48) {
                  voices.add(v);
               }
            }

            if (this.muted) {
               voices.clear();
            }

            Arrays.fill(mix, 0.0F);

            for (int i = voices.size() - 1; i >= 0; i--) {
               KeySoundEngine.Voice voice = voices.get(i);

               for (int s = 0; s < 256; s++) {
                  int idx = (int)voice.pos;
                  if (idx + 1 >= voice.data.length) {
                     voices.remove(i);
                     break;
                  }

                  double frac = voice.pos - idx;
                  mix[s] += (float)((voice.data[idx] * (1.0 - frac) + voice.data[idx + 1] * frac) * voice.gain);
                  voice.pos = voice.pos + voice.step;
               }
            }

            for (int s = 0; s < 256; s++) {
               float x = mix[s];
               x = (float)Math.tanh(x * 1.1);
               int sample = (int)(x * 32000.0F);
               out[s * 2] = (byte)(sample & 0xFF);
               out[s * 2 + 1] = (byte)(sample >> 8 & 0xFF);
            }

            line.write(out, 0, out.length);
         }
      } catch (Throwable var21) {
         this.running = false;
      } finally {
         if (line != null) {
            try {
               line.drain();
               line.close();
            } catch (Throwable var20) {
            }
         }
      }
   }

   private static Map<KeySoundEngine.Sound, float[][]> synthStyle(KeySoundEngine.Style style) {
      Map<KeySoundEngine.Sound, float[][]> map = new EnumMap<>(KeySoundEngine.Sound.class);
      Random random = new Random(style.ordinal() * 7919L + 17L);

      for (KeySoundEngine.Sound sound : KeySoundEngine.Sound.values()) {
         float[][] variants = new float[5][];

         for (int i = 0; i < 5; i++) {
            variants[i] = synth(style, sound, random);
         }

         map.put(sound, variants);
      }

      return map;
   }

   private static float[] synth(KeySoundEngine.Style style, KeySoundEngine.Sound sound, Random r) {
      double jitter = 1.0 + (r.nextDouble() - 0.5) * 0.1;
      switch (sound) {
         case MOUSE_DOWN:
            return mouse(style, r, 1.0, jitter);
         case MOUSE_UP:
            return mouse(style, r, 0.55, jitter * 1.12);
         case MOUSE_SIDE_DOWN:
            return sideButton(r, true, jitter);
         case MOUSE_SIDE_UP:
            return sideButton(r, false, jitter * 1.1);
         case SCROLL:
            return resonate(r, new double[][]{{2900.0, 6.0, 1.0, 0.0022}, {1300.0, 3.0, 0.35, 0.003}}, jitter, 10000.0, 0.015, 0.28);
         default:
            double size = switch (sound) {
               case KEY_UP -> 0.6;
               case SPACE -> 1.45;
               case ENTER -> 1.25;
               case BACKSPACE -> 1.12;
               default -> 1.0;
            };
            double gain = sound == KeySoundEngine.Sound.KEY_UP ? 0.45 : 1.0;
            double pitch = jitter * (sound == KeySoundEngine.Sound.KEY_UP ? 1.25 : 1.0) / Math.sqrt(size);
            if (style == KeySoundEngine.Style.BUBBLE) {
               return pop(r, 520.0 * pitch, 0.06 * size, gain);
            } else {
               boolean up = sound == KeySoundEngine.Sound.KEY_UP;
               double[][] modes;
               double exciterCut;
               double length;
               switch (style) {
                  case THOCKY:
                     modes = new double[][]{{230.0, 2.2, 1.0, 0.03}, {520.0, 3.0, 0.75, 0.022}, {1150.0, 3.5, 0.35, 0.014}, {2600.0, 2.5, 0.1, 0.008}};
                     exciterCut = 1800.0;
                     length = 0.09;
                     break;
                  case CLICKY:
                     modes = new double[][]{{850.0, 3.0, 0.55, 0.016}, {2100.0, 4.0, 0.6, 0.012}, {3900.0, 5.0, 0.55, 0.009}, {6200.0, 4.0, 0.25, 0.005}};
                     exciterCut = 9000.0;
                     length = 0.07;
                     break;
                  case LINEAR:
                     modes = new double[][]{{620.0, 2.8, 0.7, 0.018}, {1500.0, 3.5, 0.65, 0.014}, {3100.0, 4.0, 0.35, 0.009}, {5200.0, 3.0, 0.12, 0.005}};
                     exciterCut = 6500.0;
                     length = 0.07;
                     break;
                  case TYPEWRITER:
                     modes = new double[][]{{780.0, 6.0, 0.6, 0.035}, {1650.0, 14.0, 0.45, 0.06}, {2950.0, 12.0, 0.35, 0.045}, {4400.0, 8.0, 0.2, 0.02}};
                     exciterCut = 8000.0;
                     length = 0.14;
                     break;
                  default:
                     modes = new double[][]{{380.0, 2.6, 0.9, 0.024}, {900.0, 3.2, 0.7, 0.017}, {1900.0, 3.5, 0.3, 0.01}, {3600.0, 2.5, 0.08, 0.005}};
                     exciterCut = 3200.0;
                     length = 0.075;
               }
               double loud = switch (style) {
                  case CREAMY -> 1.5;
                  case THOCKY -> 1.85;
                  case CLICKY -> 0.66;
                  case LINEAR -> 1.2;
                  case TYPEWRITER -> 1.3;
                  default -> 1.0;
               };
               double modePitch = pitch * (up ? 1.18 : 1.0);
               gain *= loud;
               float[] out = resonate(r, modes, modePitch, exciterCut * (up ? 1.2 : 1.0), length * size, gain * (up ? 0.55 : 1.0));
               if (style == KeySoundEngine.Style.CLICKY && !up) {
                  addInto(out, clickSnap(r, 4500.0 * jitter, 0.75 * gain), 0);
               }

               if (sound == KeySoundEngine.Sound.SPACE) {
                  addInto(out, resonate(r, modes, modePitch * 0.75, exciterCut, length * 1.2, 0.45 * gain), 264);
                  addInto(out, clickSnap(r, 2400.0 * jitter, 0.12 * gain), 485);
               }

               if (style == KeySoundEngine.Style.TYPEWRITER && sound == KeySoundEngine.Sound.ENTER) {
                  addInto(out, bell(2093.0, 0.6, 0.35), 882);
               }

               return out;
            }
      }
   }

   private static float[] resonate(Random r, double[][] modes, double pitch, double exciterCut, double length, double gain) {
      int n = (int)(length * 44100.0);
      double[] exc = new double[n];
      double lp = 0.0;
      double a = Math.min(1.0, (Math.PI * 2) * exciterCut / 44100.0);
      int rebound = (int)((0.0012 + r.nextDouble() * 8.0E-4) * 44100.0);

      for (int i = 0; i < n; i++) {
         double t = i / 44100.0;
         double noise = r.nextDouble() * 2.0 - 1.0;
         lp += a * (noise - lp);
         double burst = lp * Math.exp(-t / 0.0015);
         if (i >= rebound) {
            burst += lp * 0.35 * Math.exp(-(i - rebound) / 44100.0 / 0.001);
         }

         exc[i] = burst + (i == 0 ? 1.0 : 0.0);
      }

      float[] out = new float[n];

      for (double[] mode : modes) {
         double f = Math.min(19845.0, mode[0] * pitch * (1.0 + (r.nextDouble() - 0.5) * 0.04));
         double q = mode[1];
         double modeGain = mode[2];
         double decay = mode[3];
         double w = (Math.PI * 2) * f / 44100.0;
         double alpha = Math.sin(w) / (2.0 * q);
         double b0 = alpha;
         double b2 = -alpha;
         double a0 = 1.0 + alpha;
         double a1 = -2.0 * Math.cos(w);
         double a2 = 1.0 - alpha;
         double x1 = 0.0;
         double x2 = 0.0;
         double y1 = 0.0;
         double y2 = 0.0;

         for (int i = 0; i < n; i++) {
            double x = exc[i];
            double y = (b0 * x + b2 * x2 - a1 * y1 - a2 * y2) / a0;
            x2 = x1;
            x1 = x;
            y2 = y1;
            y1 = y;
            double t = i / 44100.0;
            out[i] += (float)(y * modeGain * Math.exp(-t / decay));
         }
      }

      double prev = 0.0;

      for (int i = 0; i < n; i++) {
         double t = i / 44100.0;
         double hp = exc[i] - prev;
         prev = exc[i];
         out[i] = (float)((out[i] * 2.4 + hp * 0.18 * Math.exp(-t / 8.0E-4)) * gain);
      }

      return out;
   }

   private static float[] clickSnap(Random r, double hz, double gain) {
      double[][] modes = new double[][]{{hz, 6.0, 1.0, 0.0025}, {hz * 1.6, 5.0, 0.5, 0.0018}};
      return resonate(r, modes, 1.0, 12000.0, 0.012, gain);
   }

   private static float[] key(Random r, double bodyHz, double bodyDecay, double noiseAmt, double noiseCut, double click, double length, double gain) {
      int n = (int)(length * 44100.0);
      float[] out = new float[n];
      double lp = 0.0;
      double alpha = Math.min(1.0, (Math.PI * 2) * noiseCut / 44100.0);
      double phase = r.nextDouble();

      for (int i = 0; i < n; i++) {
         double t = i / 44100.0;
         double noise = r.nextDouble() * 2.0 - 1.0;
         lp += alpha * (noise - lp);
         double impact = lp * Math.exp(-t / 0.006) * noiseAmt;
         double hiss = (noise - lp) * Math.exp(-t / 0.0015) * click * 0.6;
         double sweep = bodyHz * (1.0 + 0.25 * Math.exp(-t / 0.004));
         phase += sweep / 44100.0;
         double body = Math.sin((Math.PI * 2) * phase) * Math.exp(-t / bodyDecay) * 0.9;
         double second = Math.sin((Math.PI * 2) * phase * 2.37) * Math.exp(-t / (bodyDecay * 0.4)) * 0.25;
         double attack = Math.min(1.0, t / 6.0E-4);
         out[i] = (float)((impact * 2.2 + hiss + body + second) * attack * gain * 0.55);
      }

      return out;
   }

   private static float[] mouse(KeySoundEngine.Style style, Random r, double gain, double jitter) {
      switch (style) {
         case CREAMY:
         case THOCKY: {
            double bright = 0.55;
            break;
         }
         case CLICKY:
         case TYPEWRITER: {
            double bright = 1.0;
            break;
         }
         case LINEAR:
         default:
            double up = 0.75;
      }

      boolean up = gain < 0.9;
      double pitch = jitter * (up ? 1.12 : 1.0);
      float[] out = new float[1323];
      double[][] snap = new double[][]{{7000.0, 11.0, 1.0, 7.0E-4}, {10500.0, 9.0, 0.35, 5.0E-4}};
      addInto(out, resonate(r, snap, pitch, 18000.0, 0.008, (up ? 0.65 : 0.8) * gain), 0);
      double[][] tap = new double[][]{{2000.0, 4.0, 1.0, 0.002}};
      addInto(out, resonate(r, tap, pitch, 9000.0, 0.01, (up ? 0.18 : 0.3) * gain), 13);
      return out;
   }

   private static float[] sideButton(Random r, boolean down, double jitter) {
      float[] out = new float[1323];
      double[][] snap = new double[][]{{8200.0, 11.0, 1.0, 5.0E-4}, {11500.0, 9.0, 0.3, 4.0E-4}};
      addInto(out, resonate(r, snap, jitter, 18000.0, 0.007, down ? 0.55 : 0.42), 0);
      double[][] tap = new double[][]{{2600.0, 4.5, 1.0, 0.0018}, {1500.0, 3.0, 0.45, 0.0025}};
      addInto(out, resonate(r, tap, jitter, 9000.0, 0.012, down ? 0.32 : 0.18), 13);
      return out;
   }

   private static float[] tick(Random r, double hz, double decay, double gain) {
      int n = (int)(Math.max(0.02, decay * 8.0) * 44100.0);
      float[] out = new float[n];
      double prev = 0.0;

      for (int i = 0; i < n; i++) {
         double t = i / 44100.0;
         double noise = r.nextDouble() * 2.0 - 1.0;
         double hp = noise - prev;
         prev = noise;
         double env = Math.exp(-t / decay);
         out[i] = (float)((hp * 0.5 + Math.sin((Math.PI * 2) * hz * t) * 0.6) * env * gain * 0.6);
      }

      return out;
   }

   private static float[] bell(double hz, double decay, double gain) {
      int n = (int)(Math.min(1.2, decay * 6.0) * 44100.0);
      float[] out = new float[n];

      for (int i = 0; i < n; i++) {
         double t = i / 44100.0;
         double env = Math.exp(-t / decay);
         double v = Math.sin((Math.PI * 2) * hz * t) + 0.5 * Math.sin((Math.PI * 2) * hz * 2.76 * t) * Math.exp(-t / (decay * 0.5));
         out[i] = (float)(v * env * gain * 0.5);
      }

      return out;
   }

   private static float[] pop(Random r, double hz, double length, double gain) {
      int n = (int)(length * 44100.0);
      float[] out = new float[n];
      double phase = 0.0;

      for (int i = 0; i < n; i++) {
         double t = i / 44100.0;
         double f = hz * (1.0 + 1.2 * Math.exp(-t / 0.008));
         phase += f / 44100.0;
         double env = Math.min(1.0, t / 0.001) * Math.exp(-t / (length * 0.3));
         out[i] = (float)((Math.sin((Math.PI * 2) * phase) + (r.nextDouble() - 0.5) * 0.15 * Math.exp(-t / 0.002)) * env * gain * 0.6);
      }

      return out;
   }

   private static void addInto(float[] target, float[] src, int offset) {
      for (int i = 0; i < src.length && i + offset < target.length; i++) {
         target[i + offset] = target[i + offset] + src[i];
      }
   }

   public static enum Sound {
      KEY,
      KEY_UP,
      SPACE,
      ENTER,
      BACKSPACE,
      MOUSE_DOWN,
      MOUSE_UP,
      MOUSE_SIDE_DOWN,
      MOUSE_SIDE_UP,
      SCROLL;
   }

   public static enum Style {
      CREAMY("Creamy"),
      THOCKY("Thocky"),
      CLICKY("Clicky"),
      LINEAR("Linear"),
      TYPEWRITER("Typewriter"),
      BUBBLE("Bubble");

      public final String label;

      private Style(String label) {
         this.label = label;
      }

      public static KeySoundEngine.Style of(String label) {
         for (KeySoundEngine.Style style : values()) {
            if (style.label.equals(label)) {
               return style;
            }
         }

         return CREAMY;
      }
   }

   private static final class Voice {
      final float[] data;
      final float gain;
      final double step;
      double pos;

      Voice(float[] data, float gain, double step) {
         this.data = data;
         this.gain = gain;
         this.step = step;
      }
   }
}
