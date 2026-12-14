package ru.avdeeeeeva.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.DiffuseLighting.Type;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.jetbrains.annotations.Nullable;
import ru.avdeeeeeva.module.impl.render.inspect.KnifeGpuAccess;
import ru.avdeeeeeva.module.impl.render.inspect.WeaponInspect;
import ru.avdeeeeeva.utils.other.Prof;

@Environment(EnvType.CLIENT)
public final class KnifePreviewRenderer extends SpecialGuiElementRenderer<KnifePreviewRenderer.State> {
   public KnifePreviewRenderer(Immediate vertexConsumers) {
      super(vertexConsumers);
   }

   public Class<KnifePreviewRenderer.State> getElementClass() {
      return KnifePreviewRenderer.State.class;
   }

   protected float getYOffset(int height, int windowScaleFactor) {
      return height * 0.5F;
   }

   protected void render(KnifePreviewRenderer.State state, MatrixStack matrices) {
      long pk = Prof.start();

      try {
         this.render0(state, matrices);
      } finally {
         Prof.end("knife3d", pk);
      }
   }

   private void render0(KnifePreviewRenderer.State state, MatrixStack matrices) {
      float size = Math.min((float)(state.x2() - state.x1()), (state.y2() - state.y1()) * 2.6F) * state.fill();
      MinecraftClient.getInstance().gameRenderer.getDiffuseLighting().setShaderLights(Type.ITEMS_FLAT);
      matrices.push();
      matrices.scale(1.0F, -1.0F, 1.0F);
      WeaponInspect.renderPreview(state.skin(), matrices, this.vertexConsumers, size, state.yaw(), state.pitch());
      matrices.pop();
      this.vertexConsumers.draw();
      KnifeGpuAccess.flush();
   }

   protected String getName() {
      return "goobaa knife preview";
   }

   public record State(int x1, int y1, int x2, int y2, @Nullable ScreenRect scissorArea, String skin, float yaw, float pitch, float fill, long look)
      implements SpecialGuiElementRenderState {
      public float scale() {
         return 1.0F;
      }

      @Nullable
      public ScreenRect bounds() {
         return SpecialGuiElementRenderState.createBounds(this.x1, this.y1, this.x2, this.y2, this.scissorArea);
      }

      public int x1() {
         return this.x1;
      }

      public int y1() {
         return this.y1;
      }

      public int x2() {
         return this.x2;
      }

      public int y2() {
         return this.y2;
      }

      @Nullable
      public ScreenRect scissorArea() {
         return this.scissorArea;
      }
   }
}
