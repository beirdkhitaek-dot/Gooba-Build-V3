package ru.avdeeeeeva.utils.other;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.AudioFormat.Encoding;
import javax.sound.sampled.FloatControl.Type;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.display.ClickGui;

@Environment(EnvType.CLIENT)
public class SoundUtil {
   private static final CopyOnWriteArrayList<Clip> CLIPS_LIST = new CopyOnWriteArrayList<>();
   private static boolean forceOnce;

   public static void playSound_wav(String location, float volume) {
      playSound_wav(location, volume, 1.0F);
   }

   public static void playSound_wav(String location, float volume, float pitch) {
      playSound_wav(location, volume, pitch, false);
   }

   public static void playSound_wav(String location, float volume, float pitch, boolean exact) {
      if (isSoundsEnabled()) {
         if (exact && volume <= 0.001F) {
            return;
         }

         float audibleVolume = exact ? Math.max(0.0F, Math.min(1.6F, volume)) : normalizeVolume(volume);
         CompletableFuture.runAsync(() -> {
            try {
               cleanUpClips();
               String resourcePath = "/assets/client/sounds/" + location + ".wav";
               InputStream inputStream = SoundUtil.class.getResourceAsStream(resourcePath);
               if (inputStream == null) {
                  playOgg(location, audibleVolume, pitch);
                  return;
               }

               try (AudioInputStream stream = AudioSystem.getAudioInputStream(new BufferedInputStream(inputStream))) {
                  Clip clip = AudioSystem.getClip();
                  boolean scaled = openScaled(clip, stream, pitch, audibleVolume);
                  if (!scaled && clip.isControlSupported(Type.MASTER_GAIN)) {
                     FloatControl volumeControl = (FloatControl)clip.getControl(Type.MASTER_GAIN);
                     float dB = (float)(Math.log10(audibleVolume <= 0.0F ? 1.0E-4 : audibleVolume) * 20.0);
                     volumeControl.setValue(Math.max(volumeControl.getMinimum(), Math.min(volumeControl.getMaximum(), dB)));
                  }

                  clip.addLineListener(event -> {
                     if (event.getType() == javax.sound.sampled.LineEvent.Type.STOP) {
                        clip.close();
                        CLIPS_LIST.remove(clip);
                     }
                  });
                  CLIPS_LIST.add(clip);
                  clip.start();
               }
            } catch (Exception var12) {
            }
         });
      }
   }

   public static void playMinecraft(String location, float volume, float pitch) {
      if (isSoundsEnabled() && volume > 0.001F) {
         playOgg(location, Math.min(1.0F, volume), pitch);
      }
   }

   private static void playOgg(String location, float volume, float pitch) {
      MinecraftClient client = MinecraftClient.getInstance();
      client.execute(
         () -> client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(Identifier.of("client", location)), pitch, volume))
      );
   }

   private static float normalizeVolume(float volume) {
      float value = Math.max(0.0F, Math.min(2.0F, volume));
      return value == 0.0F ? 0.0F : Math.max(0.65F, value);
   }

   public static void playForced(String location, float volume, float pitch) {
      forceOnce = true;

      try {
         playSound_wav(location, volume, pitch, true);
      } finally {
         forceOnce = false;
      }
   }

   public static boolean isSoundsEnabled() {
      if (forceOnce) {
         return true;
      } else {
         try {
            ClickGui clickGui = Client.get().moduleManager().get(ClickGui.class);
            return clickGui != null && clickGui.sounds.getValue();
         } catch (Exception var11) {
            return false;
         }
      }
   }

   private static boolean openScaled(Clip clip, AudioInputStream stream, float pitch, float volume) throws Exception {
      AudioInputStream pcm = stream;
      AudioFormat src = stream.getFormat();
      if (src.getEncoding() != Encoding.PCM_SIGNED) {
         pcm = AudioSystem.getAudioInputStream(Encoding.PCM_SIGNED, stream);
         src = pcm.getFormat();
      }

      byte[] data = pcm.readAllBytes();
      if (pcm != stream) {
         pcm.close();
      }

      int frameSize = src.getFrameSize();
      float p = Math.max(0.5F, Math.min(2.0F, pitch));
      if (frameSize > 0 && Math.abs(p - 1.0F) >= 0.001F) {
         int inFrames = data.length / frameSize;
         int outFrames = (int)(inFrames / p);
         if (outFrames > 0) {
            byte[] out = new byte[outFrames * frameSize];

            for (int i = 0; i < outFrames; i++) {
               int srcFrame = Math.min(inFrames - 1, (int)(i * p));
               System.arraycopy(data, srcFrame * frameSize, out, i * frameSize, frameSize);
            }

            data = out;
         }
      }

      boolean scaled = src.getSampleSizeInBits() == 16;
      if (scaled && Math.abs(volume - 1.0F) > 0.001F) {
         boolean big = src.isBigEndian();

         for (int i = 0; i + 1 < data.length; i += 2) {
            int lo = data[big ? i + 1 : i] & 255;
            int hi = data[big ? i : i + 1];
            int sample = Math.round((hi << 8 | lo) * volume);
            sample = Math.max(-32768, Math.min(32767, sample));
            data[big ? i + 1 : i] = (byte)sample;
            data[big ? i : i + 1] = (byte)(sample >> 8);
         }
      }

      clip.open(src, data, 0, data.length);
      return scaled;
   }

   private static void openPitched(Clip clip, AudioInputStream stream, float pitch) throws Exception {
      float p = Math.max(0.5F, Math.min(2.0F, pitch));
      AudioInputStream pcm = stream;
      AudioFormat src = stream.getFormat();
      if (src.getEncoding() != Encoding.PCM_SIGNED) {
         pcm = AudioSystem.getAudioInputStream(Encoding.PCM_SIGNED, stream);
         src = pcm.getFormat();
      }

      byte[] data = pcm.readAllBytes();
      if (pcm != stream) {
         pcm.close();
      }

      int frameSize = src.getFrameSize();
      if (frameSize <= 0) {
         clip.open(src, data, 0, data.length);
      } else {
         int inFrames = data.length / frameSize;
         int outFrames = (int)(inFrames / p);
         if (outFrames <= 0) {
            clip.open(src, data, 0, data.length);
         } else {
            byte[] out = new byte[outFrames * frameSize];

            for (int i = 0; i < outFrames; i++) {
               int srcFrame = Math.min(inFrames - 1, (int)(i * p));
               System.arraycopy(data, srcFrame * frameSize, out, i * frameSize, frameSize);
            }

            clip.open(src, out, 0, out.length);
         }
      }
   }

   private static void cleanUpClips() {
      CLIPS_LIST.removeIf(clip -> !clip.isOpen());
   }
}
