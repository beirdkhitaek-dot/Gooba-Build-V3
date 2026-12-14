package ru.avdeeeeeva.module.impl.render;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.gl.Framebuffer;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.combat.FakeLag;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.ShaderEspOutlinePipeline;
import ru.avdeeeeeva.utils.render.ShaderEspRenderer;

@ModuleInfo(
   name = "Shader ESP",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Highlights entities with a gradient fill, smooth glow, and outline"
)
@Environment(EnvType.CLIENT)
public class ShaderEsp extends Module {
   private static ShaderEsp instance;
   public final BooleanSetting players = new BooleanSetting(this, "Players", true);
   public final BooleanSetting mobs = new BooleanSetting(this, "Mobs", true);
   public final BooleanSetting items = new BooleanSetting(this, "Items", true);
   public final BooleanSetting crystals = new BooleanSetting(this, "Crystals", true);
   public final BooleanSetting selfAndFriends = new BooleanSetting(this, "Self and Friends", true);
   public final BooleanSetting outline = new BooleanSetting(this, "Outline", true);
   public final BooleanSetting glow = new BooleanSetting(this, "Glow", true);
   public final BooleanSetting fill = new BooleanSetting(this, "Fill", true);
   public final ModeSetting colorMode = new ModeSetting(this, "Color Mode", "Theme", "Custom");
   public final ColorSetting tintColor = new ColorSetting(this, "Color", -1).setVisible(() -> this.colorMode.is("Custom"));
   public final SliderSetting darkness = new SliderSetting(this, "Mult Dark", 0.55F, 0.15F, 1.0F, 0.05F);
   public final SliderSetting outlineWidth = new SliderSetting(this, "Outline Width", 2.0F, 1.0F, 5.0F, 0.5F);
   public final SliderSetting glowRadius = new SliderSetting(this, "Glow Radius", 6.0F, 3.0F, 10.0F, 1.0F);
   private static final Set<Entity> allTargets = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
   public Framebuffer customFboReference;

   public ShaderEsp() {
      instance = this;
      this.outlineWidth.setVisible(() -> this.outline.getValue());
      this.glowRadius.setVisible(() -> this.glow.getValue());
   }

   public static ShaderEsp getInstance() {
      return instance;
   }

   public static boolean isEspTarget(Entity entity) {
      return allTargets.contains(entity);
   }

   public static Set<Entity> getAllTargets() {
      return allTargets;
   }

   public int getColor() {
      return this.colorMode.is("Custom") ? this.tintColor.getValue() : ColorUtil.getClientColor1(1);
   }

   @Override
   protected void onEnable() {
      ShaderEspRenderer.getInstance().invalidate();
   }

   @Override
   protected void onDisable() {
      allTargets.clear();
      this.customFboReference = null;
      ShaderEspRenderer.getInstance().invalidate();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      allTargets.clear();
      if (this.isEnabled()) {
         ShaderEspRenderer.getInstance().invalidate();
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      allTargets.clear();
      if (mc.world != null && mc.player != null) {
         for (Entity entity : mc.world.getEntities()) {
            if (!FakeLag.isRenderGhost(entity) && mc.player.distanceTo(entity) <= 128.0F && this.shouldTarget(entity)) {
               allTargets.add(entity);
            }
         }
      }
   }

   public void onRender3D() {
      if (mc.world != null && mc.player != null && !allTargets.isEmpty()) {
         Framebuffer fb = mc.getFramebuffer();
         if (fb != null) {
            Framebuffer outlineFbo = this.customFboReference;
            if (outlineFbo != null && outlineFbo.getColorAttachmentView() != null) {
               ShaderEspRenderer renderer = ShaderEspRenderer.getInstance();
               this.applySettings(renderer.params);
               renderer.renderFromFbo(outlineFbo, fb.textureWidth, fb.textureHeight);
            }
         }
      }
   }

   private void applySettings(ShaderEspOutlinePipeline.Params p) {
      float nearest = Float.MAX_VALUE;
      synchronized (allTargets) {
         for (Entity entity : allTargets) {
            if (entity.isAlive() && !entity.isRemoved()) {
               nearest = Math.min(nearest, mc.player.distanceTo(entity));
            }
         }
      }

      float distanceScale = Math.min(1.0F, 10.0F / Math.max(1.0F, nearest));
      p.color = this.getColor();
      p.darkness = this.darkness.getValue();
      p.glowEnabled = this.glow.getValue();
      p.glowRadius = this.glowRadius.getValue() * distanceScale;
      p.fillEnabled = this.fill.getValue();
      p.outlineEnabled = this.outline.getValue();
      p.outlineWidth = this.outlineWidth.getValue() * distanceScale;
   }

   private boolean shouldTarget(Entity entity) {
      if (!entity.isAlive() || entity.isRemoved()) {
         return false;
      } else if (entity instanceof PlayerEntity player) {
         if (player.getCustomName() != null && player.getCustomName().getString().startsWith("Ghost_")) {
            return false;
         } else {
            return player != mc.player
               ? Client.get().friendManager().isFriend(player.getGameProfile().name()) ? this.selfAndFriends.getValue() : this.players.getValue()
               : this.selfAndFriends.getValue() && !mc.options.getPerspective().isFirstPerson();
         }
      } else if (entity instanceof EndCrystalEntity) {
         return this.crystals.getValue();
      } else {
         return entity instanceof MobEntity ? this.mobs.getValue() : entity instanceof ItemEntity && this.items.getValue();
      }
   }
}
