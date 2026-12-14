package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.particle.ParticlesMode;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.other.PlatformUtil;

/**
 * Performance / lag-fix module. Lowers vanilla video options (never raises them),
 * switches off the client's heaviest visual modules and can adapt render distance
 * to keep the FPS near a target. Everything is restored when the module is disabled.
 */
@ModuleInfo(
   name = "Performance",
   desc = "Lag fix / FPS boost: lower video options, pause heavy visuals, dynamic render distance",
   category = Category.RENDER,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class Performance extends Module {
   public final ModeSetting preset = new ModeSetting(this, "Preset", "Balanced", "Max FPS", "Android");
   public final BooleanSetting autoOnAndroid = new BooleanSetting(this, "Auto Enable On Android", true);
   public final BooleanSetting pauseHeavyVisuals = new BooleanSetting(this, "Pause Heavy Visuals", true);
   public final BooleanSetting dynamicDistance = new BooleanSetting(this, "Dynamic Render Distance", true);
   public final SliderSetting targetFps = new SliderSetting(this, "Target FPS", 45.0F, 20.0F, 144.0F, 5.0F);
   public final SliderSetting minDistance = new SliderSetting(this, "Min Render Distance", 4.0F, 2.0F, 12.0F, 1.0F);
   public final SliderSetting fpsLimit = new SliderSetting(this, "FPS Limit (0 = keep)", 0.0F, 0.0F, 240.0F, 10.0F);
   public final BooleanSetting lowerParticles = new BooleanSetting(this, "Reduce Particles", true);
   public final BooleanSetting noClouds = new BooleanSetting(this, "Clouds Off", true);
   public final BooleanSetting noShadows = new BooleanSetting(this, "Entity Shadows Off", true);
   public final BooleanSetting noBobbing = new BooleanSetting(this, "View Bobbing Off", false);
   public final BooleanSetting fastGraphics = new BooleanSetting(this, "Fast Graphics", true);

   private boolean applied;
   private int tickCounter;
   private int dynamicView;
   private int cappedView;

   private Integer oldView;
   private Integer oldSim;
   private Double oldEntityScale;
   private ParticlesMode oldParticles;
   private CloudRenderMode oldClouds;
   private Boolean oldShadows;
   private Boolean oldBob;
   private GraphicsMode oldGraphics;
   private Integer oldMaxFps;
   private Integer oldBlend;
   private final List<Module> pausedModules = new ArrayList<>();

   private int targetView() {
      return switch (this.preset.getValue()) {
         case "Max FPS" -> 8;
         case "Android" -> 6;
         default -> 12;
      };
   }

   private int targetSim() {
      return switch (this.preset.getValue()) {
         case "Max FPS" -> 6;
         case "Android" -> 5;
         default -> 8;
      };
   }

   private double targetEntityScale() {
      return switch (this.preset.getValue()) {
         case "Max FPS", "Android" -> 0.5;
         default -> 0.75;
      };
   }

   private boolean strong() {
      return !this.preset.getValue().equals("Balanced");
   }

   private static <T> T swap(SimpleOption<T> option, T value) {
      T previous = option.getValue();
      if (!previous.equals(value)) {
         option.setValue(value);
      }

      return previous;
   }

   private static <T> void put(SimpleOption<T> option, T value) {
      if (value != null && !option.getValue().equals(value)) {
         option.setValue(value);
      }
   }

   private void apply() {
      if (mc.options == null) {
         return;
      }

      try {
         this.oldView = mc.options.getViewDistance().getValue();
         this.cappedView = Math.min(this.oldView, this.targetView());
         this.dynamicView = this.cappedView;
         swap(mc.options.getViewDistance(), this.cappedView);
      } catch (Throwable var1) {
      }

      try {
         this.oldSim = swap(mc.options.getSimulationDistance(), Math.min(mc.options.getSimulationDistance().getValue(), this.targetSim()));
      } catch (Throwable var2) {
      }

      try {
         double current = mc.options.getEntityDistanceScaling().getValue();
         this.oldEntityScale = swap(mc.options.getEntityDistanceScaling(), Math.min(current, this.targetEntityScale()));
      } catch (Throwable var3) {
      }

      try {
         if (this.lowerParticles.getValue()) {
            this.oldParticles = swap(mc.options.getParticles(), this.strong() ? ParticlesMode.MINIMAL : ParticlesMode.DECREASED);
         }
      } catch (Throwable var4) {
      }

      try {
         if (this.noClouds.getValue()) {
            this.oldClouds = swap(mc.options.getCloudRenderMode(), CloudRenderMode.OFF);
         }
      } catch (Throwable var5) {
      }

      try {
         if (this.noShadows.getValue()) {
            this.oldShadows = swap(mc.options.getEntityShadows(), false);
         }
      } catch (Throwable var6) {
      }

      try {
         if (this.noBobbing.getValue()) {
            this.oldBob = swap(mc.options.getBobView(), false);
         }
      } catch (Throwable var7) {
      }

      try {
         if (this.fastGraphics.getValue()) {
            this.oldGraphics = swap(mc.options.getPreset(), GraphicsMode.FAST);
         }
      } catch (Throwable var8) {
      }

      try {
         if (this.strong()) {
            this.oldBlend = swap(mc.options.getBiomeBlendRadius(), 0);
         }
      } catch (Throwable var9) {
      }

      try {
         int limit = (int)this.fpsLimit.getValue().floatValue();
         if (limit > 0) {
            this.oldMaxFps = swap(mc.options.getMaxFps(), Math.max(10, limit));
         }
      } catch (Throwable var10) {
      }

      if (this.pauseHeavyVisuals.getValue()) {
         this.pauseHeavy();
      }

      this.applied = true;
   }

   private void restore() {
      if (mc.options != null) {
         try {
            put(mc.options.getViewDistance(), this.oldView);
         } catch (Throwable var1) {
         }

         try {
            put(mc.options.getSimulationDistance(), this.oldSim);
         } catch (Throwable var2) {
         }

         try {
            put(mc.options.getEntityDistanceScaling(), this.oldEntityScale);
         } catch (Throwable var3) {
         }

         try {
            put(mc.options.getParticles(), this.oldParticles);
         } catch (Throwable var4) {
         }

         try {
            put(mc.options.getCloudRenderMode(), this.oldClouds);
         } catch (Throwable var5) {
         }

         try {
            put(mc.options.getEntityShadows(), this.oldShadows);
         } catch (Throwable var6) {
         }

         try {
            put(mc.options.getBobView(), this.oldBob);
         } catch (Throwable var7) {
         }

         try {
            put(mc.options.getPreset(), this.oldGraphics);
         } catch (Throwable var8) {
         }

         try {
            put(mc.options.getBiomeBlendRadius(), this.oldBlend);
         } catch (Throwable var9) {
         }

         try {
            put(mc.options.getMaxFps(), this.oldMaxFps);
         } catch (Throwable var10) {
         }
      }

      this.resumeHeavy();
      this.oldView = null;
      this.oldSim = null;
      this.oldEntityScale = null;
      this.oldParticles = null;
      this.oldClouds = null;
      this.oldShadows = null;
      this.oldBob = null;
      this.oldGraphics = null;
      this.oldBlend = null;
      this.oldMaxFps = null;
      this.applied = false;
   }

   private void pauseHeavy() {
      this.pausedModules.clear();
      if (Client.get() != null && Client.get().moduleManager() != null) {
         List<Module> heavy = new ArrayList<>();
         heavy.add(Client.get().moduleManager().get(ShaderSky.class));
         heavy.add(Client.get().moduleManager().get(ColorGrading.class));
         heavy.add(Client.get().moduleManager().get(Atmosphere.class));
         heavy.add(Client.get().moduleManager().get(Ambience.class));
         heavy.add(Client.get().moduleManager().get(FireFly.class));
         heavy.add(Client.get().moduleManager().get(Glass.class));
         heavy.add(Client.get().moduleManager().get(HandShader.class));
         heavy.add(Client.get().moduleManager().get(ShaderEsp.class));
         heavy.add(Client.get().moduleManager().get(Trails.class));
         heavy.add(Client.get().moduleManager().get(CustomGlint.class));
         heavy.add(Client.get().moduleManager().get(ChinaHat.class));
         heavy.add(Client.get().moduleManager().get(PenguinCompanion.class));
         heavy.add(Client.get().moduleManager().get(JumpCircle.class));
         heavy.add(Client.get().moduleManager().get(JumpCube.class));
         heavy.add(Client.get().moduleManager().get(KillEffect.class));
         heavy.add(Client.get().moduleManager().get(HitEffect.class));
         heavy.add(Client.get().moduleManager().get(Particles.class));

         for (Module module : heavy) {
            if (module != null && module != this && module.isEnabled()) {
               try {
                  module.setEnabled(false, false);
                  this.pausedModules.add(module);
               } catch (Throwable var5) {
               }
            }
         }
      }
   }

   private void resumeHeavy() {
      for (Module module : this.pausedModules) {
         try {
            module.setEnabled(true, false);
         } catch (Throwable var4) {
         }
      }

      this.pausedModules.clear();
   }

   @Override
   public void onEnable() {
      super.onEnable();
      if (!this.applied) {
         this.apply();
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      if (this.applied) {
         this.restore();
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (!this.applied) {
         this.apply();
         return;
      }

      if (this.dynamicDistance.getValue() && mc.options != null && ++this.tickCounter >= 40) {
         this.tickCounter = 0;
         int fps = mc.getCurrentFps();
         int target = (int)this.targetFps.getValue().floatValue();
         int floor = Math.min((int)this.minDistance.getValue().floatValue(), this.cappedView);
         int before = this.dynamicView;
         if (fps > 0 && fps < target && this.dynamicView > floor) {
            this.dynamicView--;
         } else if (fps > target * 1.6F && this.dynamicView < this.cappedView) {
            this.dynamicView++;
         }

         if (before != this.dynamicView) {
            try {
               mc.options.getViewDistance().setValue(this.dynamicView);
            } catch (Throwable var7) {
            }
         }
      }
   }

   /** Small helper so other code can tell whether the Android profile is active. */
   public boolean androidProfile() {
      return PlatformUtil.isAndroid() && this.isEnabled();
   }
}
