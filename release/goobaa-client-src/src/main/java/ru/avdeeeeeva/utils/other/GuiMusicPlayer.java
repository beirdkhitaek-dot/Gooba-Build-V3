package ru.avdeeeeeva.utils.other;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.sound.SoundInstance.AttenuationType;
import net.minecraft.client.sound.SoundSystem.PlayResult;

@Environment(EnvType.CLIENT)
public final class GuiMusicPlayer {
   private static final Identifier SOUND_ID = Identifier.of("client", "gui_bg");
   private static final int FADE_TICKS = 10;
   private static GuiMusicPlayer.GuiMusicSound currentSound;

   private GuiMusicPlayer() {
   }

   public static void start(float volume) {
      if (SoundUtil.isSoundsEnabled()) {
         float target = clampVolume(volume);
         MinecraftClient client = MinecraftClient.getInstance();
         client.execute(() -> {
            if (currentSound != null && !currentSound.isDone()) {
               currentSound.setTargetVolume(target);
            } else {
               GuiMusicPlayer.GuiMusicSound sound = new GuiMusicPlayer.GuiMusicSound(target);
               currentSound = sound;
               PlayResult result = client.getSoundManager().play(sound);
               if (result == PlayResult.NOT_STARTED && currentSound == sound) {
                  currentSound = null;
               }
            }
         });
      }
   }

   public static void stop() {
      MinecraftClient client = MinecraftClient.getInstance();
      client.execute(() -> {
         GuiMusicPlayer.GuiMusicSound sound = currentSound;
         currentSound = null;
         if (sound != null) {
            sound.finish();
            client.getSoundManager().stop(sound);
         }
      });
   }

   public static void setVolume(float volume) {
      float target = clampVolume(volume);
      MinecraftClient client = MinecraftClient.getInstance();
      client.execute(() -> {
         if (currentSound != null && !currentSound.isDone()) {
            currentSound.setTargetVolume(target);
         }
      });
   }

   private static float clampVolume(float volume) {
      return Math.max(0.0F, Math.min(1.0F, volume));
   }

   @Environment(EnvType.CLIENT)
   private static final class GuiMusicSound extends MovingSoundInstance {
      private float targetVolume;
      private int fadeTick;

      private GuiMusicSound(float targetVolume) {
         super(SoundEvent.of(GuiMusicPlayer.SOUND_ID), SoundCategory.MASTER, SoundInstance.createRandom());
         this.targetVolume = targetVolume;
         this.volume = 0.001F;
         this.pitch = 1.0F;
         this.repeat = true;
         this.repeatDelay = 0;
         this.relative = true;
         this.attenuationType = AttenuationType.NONE;
      }

      private void setTargetVolume(float targetVolume) {
         this.targetVolume = targetVolume;
         if (this.fadeTick >= 10) {
            this.volume = targetVolume;
         }
      }

      private void finish() {
         this.setDone();
      }

      public void tick() {
         if (this.fadeTick < 10) {
            this.fadeTick++;
            float progress = this.fadeTick / 10.0F;
            float eased = 1.0F - (1.0F - progress) * (1.0F - progress);
            this.volume = this.targetVolume * eased;
         } else {
            this.volume = this.targetVolume;
         }
      }
   }
}
