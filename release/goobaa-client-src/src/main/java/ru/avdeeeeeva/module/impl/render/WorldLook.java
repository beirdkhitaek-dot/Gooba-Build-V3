package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class WorldLook {
   private static final Vector4f FOG = new Vector4f(0.75F, 0.85F, 1.0F, 1.0F);
   private static boolean blockOutline;

   private WorldLook() {
   }

   public static WorldLook.Sky sky() {
      if (customSky() > 0.0F) {
         return WorldLook.Sky.CUSTOM;
      } else if (AtmosphereFx.ownSky()) {
         return WorldLook.Sky.ATMOSPHERE;
      } else {
         Ambience a = Ambience.get();
         return a != null && a.isEnabled() && (a.skyx.getValue() || a.useFog.getValue()) ? WorldLook.Sky.AMBIENCE : WorldLook.Sky.VANILLA;
      }
   }

   static float customSky() {
      ShaderSky s = ShaderSky.getInstance();
      return s != null && s.shouldRender() ? Math.max(0.001F, s.fadeLevel()) : 0.0F;
   }

   public static float ambienceFog() {
      Ambience a = Ambience.get();
      if (a != null && a.isEnabled() && a.useFog.getValue()) {
         float custom = customSky();
         if (custom <= 0.0F && AtmosphereFx.ownSky()) {
            return 0.0F;
         } else if (custom >= 0.999F) {
            return 0.0F;
         } else {
            float k = Math.max(0.0F, Math.min(1.0F, custom));
            return 1.0F - k * k * (3.0F - 2.0F * k);
         }
      } else {
         return 0.0F;
      }
   }

   public static Vector4f fogColor(Vector4f original) {
      Vector4f c = ShaderSky.customFogColor(original);
      if (c == null) {
         c = AtmosphereFx.fogColor(original);
      }

      if (c == null) {
         c = original;
      }

      FOG.set(c);
      return c;
   }

   public static int fogRgb() {
      int r = Math.round(Math.max(0.0F, Math.min(1.0F, FOG.x)) * 255.0F);
      int g = Math.round(Math.max(0.0F, Math.min(1.0F, FOG.y)) * 255.0F);
      int b = Math.round(Math.max(0.0F, Math.min(1.0F, FOG.z)) * 255.0F);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   public static void frame(boolean renderBlockOutline) {
      blockOutline = renderBlockOutline;
   }

   public static void finishWorld(GpuBufferSlice fog, WorldRenderState state) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.world != null) {
         RenderSystem.setShaderFog(fog);
         JumpCircle.worldPass(AtmosphereFx.cameraPos());
         RainFx.wetGround();
         AtmosphereFx.apply();
         Ambience a = Ambience.get();
         if (a != null && a.isEnabled()) {
            a.renderVolumetricFog();
            a.renderBlurFog();
         }

         RenderSystem.setShaderFog(fog);
         GlassFx.flush();
         XRayFx.flush();
         BlockOutlines outlines = BlockOutlines.get();
         if (blockOutline && outlines != null && outlines.isEnabled() && state != null) {
            Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            BlockOutlineFx.render(immediate, new MatrixStack(), state, outlines);
            immediate.draw();
         }

         RenderSystem.setShaderFog(fog);
      }
   }

   public static enum Sky {
      CUSTOM,
      ATMOSPHERE,
      AMBIENCE,
      VANILLA;
   }
}
