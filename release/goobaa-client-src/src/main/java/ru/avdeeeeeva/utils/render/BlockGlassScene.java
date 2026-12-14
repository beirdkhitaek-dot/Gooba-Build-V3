package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public final class BlockGlassScene extends AbstractTexture {
   public static final Identifier ID = Identifier.of("client", "textures/misc/block_glass_scene");
   private static BlockGlassScene instance;
   private int width;
   private int height;

   private BlockGlassScene() {
   }

   public GpuSampler getSampler() {
      return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
   }

   public static void update(boolean copy) {
      MinecraftClient mc = MinecraftClient.getInstance();
      Framebuffer fb = mc.getFramebuffer();
      if (fb != null && fb.getColorAttachment() != null) {
         if (instance == null) {
            instance = new BlockGlassScene();
            mc.getTextureManager().registerTexture(ID, instance);
         }

         int w = fb.textureWidth;
         int h = fb.textureHeight;
         if (instance.glTexture == null || instance.width != w || instance.height != h) {
            if (instance.glTextureView != null) {
               instance.glTextureView.close();
            }

            if (instance.glTexture != null) {
               instance.glTexture.close();
            }

            instance.glTexture = RenderSystem.getDevice().createTexture(() -> "client:block_glass_scene", 13, TextureFormat.RGBA8, w, h, 1, 1);
            instance.glTextureView = RenderSystem.getDevice().createTextureView(instance.glTexture);
            instance.width = w;
            instance.height = h;
         }

         if (copy) {
            GpuTexture target = instance.glTexture;
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(fb.getColorAttachment(), target, 0, 0, 0, 0, 0, w, h);
         }
      }
   }
}
