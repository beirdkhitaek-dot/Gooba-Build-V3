package ru.avdeeeeeva.utils.sound;

import java.io.BufferedInputStream;
import java.io.InputStream;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.FloatControl.Type;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class AlertSound {
   private static final String PATH = "/assets/client/sounds/staff_alert.wav";
   private static Clip clip;

   private AlertSound() {
   }

   public static synchronized void play(float volume) {
      if (!(volume <= 0.001F)) {
         Thread t = new Thread(() -> playNow(volume), "Goobaa-StaffAlert");
         t.setDaemon(true);
         t.start();
      }
   }

   private static synchronized void playNow(float volume) {
      try {
         if (clip == null) {
            InputStream raw = AlertSound.class.getResourceAsStream("/assets/client/sounds/staff_alert.wav");
            if (raw == null) {
               return;
            }

            AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(raw));
            Clip c = AudioSystem.getClip();
            c.open(in);
            clip = c;
         }

         clip.stop();
         clip.setFramePosition(0);
         if (clip.isControlSupported(Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl)clip.getControl(Type.MASTER_GAIN);
            float db = (float)(20.0 * Math.log10(Math.max(1.0E-4F, Math.min(1.0F, volume))));
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
         }

         clip.start();
      } catch (Throwable var4) {
      }
   }

   public static synchronized void stop() {
      if (clip != null) {
         clip.stop();
      }
   }
}
