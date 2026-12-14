package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public final class PostEffectContext {
   private final MinecraftClient client = MinecraftClient.getInstance();
   private GpuTexture sceneBeforeTex;
   private GpuTexture sceneAfterTex;
   private GpuTextureView sceneBeforeView;
   private GpuTextureView sceneAfterView;
   private GpuTexture depthBeforeTex;
   private GpuTexture depthAfterTex;
   private GpuTextureView depthBeforeView;
   private GpuTextureView depthAfterView;
   private GpuTexture maskTex;
   private GpuTextureView maskView;
   private int width = 0;
   private int height = 0;
   private boolean sceneCaptured = false;
   private boolean afterCaptured = false;

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public GpuTextureView sceneBefore() {
      return this.sceneBeforeView;
   }

   public GpuTextureView sceneAfter() {
      return this.sceneAfterView;
   }

   public GpuTextureView depthBefore() {
      return this.depthBeforeView;
   }

   public GpuTextureView depthAfter() {
      return this.depthAfterView;
   }

   public GpuTexture sceneAfterTexture() {
      return this.sceneAfterTex;
   }

   public GpuTextureView mask() {
      return this.maskView;
   }

   public boolean isAfterCaptured() {
      return this.afterCaptured;
   }

   public boolean captureBefore() {
      if (this.sceneCaptured) {
         return true;
      } else {
         Framebuffer fb = this.client.getFramebuffer();
         if (fb != null && fb.getColorAttachment() != null) {
            this.var105(fb.textureWidth, fb.textureHeight);
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            enc.copyTextureToTexture(fb.getColorAttachment(), this.sceneBeforeTex, 0, 0, 0, 0, 0, this.width, this.height);
            if (fb.getDepthAttachment() != null) {
               enc.copyTextureToTexture(fb.getDepthAttachment(), this.depthBeforeTex, 0, 0, 0, 0, 0, this.width, this.height);
            }

            this.sceneCaptured = true;
            this.afterCaptured = false;
            return true;
         } else {
            return false;
         }
      }
   }

   public boolean recaptureBefore() {
      this.sceneCaptured = false;
      return this.captureBefore();
   }

   public boolean captureAfter() {
      if (!this.sceneCaptured) {
         return false;
      } else if (this.afterCaptured) {
         return true;
      } else {
         Framebuffer fb = this.client.getFramebuffer();
         if (fb != null && fb.getColorAttachment() != null) {
            this.var105(fb.textureWidth, fb.textureHeight);
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            enc.copyTextureToTexture(fb.getColorAttachment(), this.sceneAfterTex, 0, 0, 0, 0, 0, this.width, this.height);
            if (fb.getDepthAttachment() != null) {
               enc.copyTextureToTexture(fb.getDepthAttachment(), this.depthAfterTex, 0, 0, 0, 0, 0, this.width, this.height);
            }

            this.afterCaptured = true;
            return true;
         } else {
            return false;
         }
      }
   }

   public void endFrame() {
      this.sceneCaptured = false;
      this.afterCaptured = false;
   }

   public void close() {
      this.var106();
      this.width = 0;
      this.height = 0;
   }

   private void var105(int w, int h) {
      if (w != this.width || h != this.height || this.sceneBeforeTex == null) {
         this.var106();
         this.sceneBeforeTex = var107("client:post_scene_before", w, h);
         this.sceneBeforeView = RenderSystem.getDevice().createTextureView(this.sceneBeforeTex);
         this.sceneAfterTex = var107("client:post_scene_after", w, h);
         this.sceneAfterView = RenderSystem.getDevice().createTextureView(this.sceneAfterTex);
         this.depthBeforeTex = var108("client:post_depth_before", w, h);
         this.depthBeforeView = RenderSystem.getDevice().createTextureView(this.depthBeforeTex);
         this.depthAfterTex = var108("client:post_depth_after", w, h);
         this.depthAfterView = RenderSystem.getDevice().createTextureView(this.depthAfterTex);
         this.maskTex = var107("client:post_mask", w, h);
         this.maskView = RenderSystem.getDevice().createTextureView(this.maskTex);
         this.width = w;
         this.height = h;
      }
   }

   private static GpuTexture var107(String label, int w, int h) {
      return RenderSystem.getDevice().createTexture(() -> label, 13, TextureFormat.RGBA8, w, h, 1, 1);
   }

   private static GpuTexture var108(String label, int w, int h) {
      return RenderSystem.getDevice().createTexture(() -> label, 13, TextureFormat.DEPTH32, w, h, 1, 1);
   }

   private void var106() {
      this.sceneBeforeView = var110(this.sceneBeforeView);
      this.sceneBeforeTex = var109(this.sceneBeforeTex);
      this.sceneAfterView = var110(this.sceneAfterView);
      this.sceneAfterTex = var109(this.sceneAfterTex);
      this.depthBeforeView = var110(this.depthBeforeView);
      this.depthBeforeTex = var109(this.depthBeforeTex);
      this.depthAfterView = var110(this.depthAfterView);
      this.depthAfterTex = var109(this.depthAfterTex);
      this.maskView = var110(this.maskView);
      this.maskTex = var109(this.maskTex);
   }

   private static GpuTexture var109(GpuTexture t) {
      if (t != null) {
         t.close();
      }

      return null;
   }

   private static GpuTextureView var110(GpuTextureView v) {
      if (v != null) {
         v.close();
      }

      return null;
   }
}
