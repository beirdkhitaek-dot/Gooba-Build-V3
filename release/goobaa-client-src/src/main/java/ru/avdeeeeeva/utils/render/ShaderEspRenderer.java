package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public class ShaderEspRenderer {
   private ShaderEspOutlinePipeline outlinePipeline;
   public final ShaderEspOutlinePipeline.Params params = new ShaderEspOutlinePipeline.Params();
   private static ShaderEspRenderer instance;

   public ShaderEspRenderer() {
      instance = this;
   }

   public static ShaderEspRenderer getInstance() {
      if (instance == null) {
         instance = new ShaderEspRenderer();
      }

      return instance;
   }

   private void ensureInitialized() {
      if (this.outlinePipeline == null) {
         this.outlinePipeline = new ShaderEspOutlinePipeline();
      }
   }

   public void renderFromFbo(Framebuffer maskFbo, int width, int height) {
      if (maskFbo != null) {
         this.ensureInitialized();
         GpuTextureView maskView = maskFbo.getColorAttachmentView();
         if (maskView != null) {
            Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
            if (fb != null && fb.getColorAttachmentView() != null) {
               this.outlinePipeline.render(maskView, fb.getColorAttachmentView(), width, height, this.params);
            }
         }
      }
   }

   public void invalidate() {
      if (this.outlinePipeline != null) {
         this.outlinePipeline.close();
         this.outlinePipeline = null;
      }
   }

   public void close() {
      this.invalidate();
   }
}
