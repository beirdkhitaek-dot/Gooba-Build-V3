package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.cosmetic.GoobaaPet;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.render.ChinaHat;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@Environment(EnvType.CLIENT)
public class ChinaHatFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   private static final float PI2 = (float) (Math.PI * 2);
   private static final int CIRCLE_SEGMENTS = 128;
   private static final int OUTLINE_SEGMENTS = 64;
   public static final RenderPipeline CHINA_HAT_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation("pipeline/china_hat")
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(true)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLE_FAN)
         .build()
   );
   public static final RenderLayer CHINA_HAT = RenderLayer.of(
      "china_hat", RenderSetup.builder(CHINA_HAT_PIPELINE).translucent().expectedBufferSize(8192).build()
   );
   public static final RenderPipeline CHINA_HAT_OUTLINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation("pipeline/china_hat_outline")
         .withVertexShader("core/position_color")
         .withFragmentShader("core/position_color")
         .withBlend(BlendFunction.TRANSLUCENT)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(true)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINE_STRIP)
         .build()
   );
   public static final RenderLayer CHINA_HAT_OUTLINE = RenderLayer.of(
      "china_hat_outline", RenderSetup.builder(CHINA_HAT_OUTLINE_PIPELINE).translucent().expectedBufferSize(4096).build()
   );

   public ChinaHatFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   public void render(MatrixStack matrixStack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      if (!GoobaaPet.isPreviewState(state)) {
         MinecraftClient mc = MinecraftClient.getInstance();
         ChinaHat chinaHat = ChinaHat.getInstance();
         if (chinaHat != null && chinaHat.isEnabled() && state.id == -2) {
            this.renderPreview(matrixStack, queue, state, chinaHat);
         } else if (chinaHat != null && chinaHat.isEnabled() && mc.player != null) {
            boolean local = this.isLocalPlayer(state, mc);
            boolean friend = this.isFriendPlayer(state);
            if (local || friend) {
               Freecam freecam = Freecam.get();
               boolean freecamActive = freecam != null && freecam.isActive();
               if ((!local || !mc.options.getPerspective().isFirstPerson() || freecamActive)
                  && (!local || !freecamActive || freecam.showPlayerModel.getValue())) {
                  matrixStack.push();
                  ((PlayerEntityModel)this.getContextModel()).head.applyTransform(matrixStack);
                  matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
                  matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
                  matrixStack.translate(0.0F, 0.5F, 0.0F);
                  if (state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty()) {
                     matrixStack.translate(0.0F, 0.09375F, 0.0F);
                     matrixStack.scale(1.15F, 1.0F, 1.15F);
                  }

                  Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
                  this.renderFlatHat(matrixStack, immediate, chinaHat);
                  this.renderOutline(matrixStack, immediate, chinaHat);
                  immediate.draw();
                  matrixStack.pop();
               }
            }
         }
      }
   }

   private void renderPreview(MatrixStack matrixStack, OrderedRenderCommandQueue queue, PlayerEntityRenderState state, ChinaHat chinaHat) {
      matrixStack.push();
      matrixStack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
      matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
      matrixStack.translate(0.0F, 0.5F, 0.0F);
      if (state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty()) {
         matrixStack.translate(0.0F, 0.09375F, 0.0F);
         matrixStack.scale(1.15F, 1.0F, 1.15F);
      }

      queue.submitCustom(matrixStack, CHINA_HAT, (entry, consumer) -> this.flatHat(entry.getPositionMatrix(), consumer, chinaHat));
      queue.submitCustom(matrixStack, CHINA_HAT_OUTLINE, (entry, consumer) -> this.outline(entry.getPositionMatrix(), consumer, chinaHat));
      matrixStack.pop();
   }

   private boolean isFriendPlayer(PlayerEntityRenderState state) {
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world == null) {
            return false;
         }

         if (mc.world.getEntityById(state.id) instanceof PlayerEntity p) {
            return Client.get().friendManager().isFriend(p.getName().getString());
         }
      } catch (Exception var5) {
      }

      return false;
   }

   private boolean isLocalPlayer(PlayerEntityRenderState state, MinecraftClient mc) {
      try {
         if (state.id == mc.player.getId()) {
            return true;
         }
      } catch (Exception var5) {
      }

      try {
         if (state.playerName != null && mc.player.getName() != null) {
            return state.playerName.getString().equals(mc.player.getName().getString());
         }
      } catch (Exception var4) {
      }

      return false;
   }

   private void renderFlatHat(MatrixStack stack, VertexConsumerProvider provider, ChinaHat chinaHat) {
      this.flatHat(stack.peek().getPositionMatrix(), provider.getBuffer(CHINA_HAT), chinaHat);
   }

   private void flatHat(Matrix4f matrix, VertexConsumer consumer, ChinaHat chinaHat) {
      float width = 0.55F;
      float coneHeight = 0.31F;
      int alpha = 200;
      float animSpeed = 5.0F;
      int centerColor = this.getGradientColor(0, 128, chinaHat, animSpeed);
      centerColor = ColorUtil.replAlpha(centerColor, alpha);
      consumer.vertex(matrix, 0.0F, coneHeight, 0.0F).color(centerColor);

      for (int i = 0; i <= 128; i++) {
         int color = this.getGradientColor(i, 128, chinaHat, animSpeed);
         color = ColorUtil.replAlpha(color, alpha);
         float angle = i * (float) (Math.PI * 2) / 128.0F;
         float x = -MathHelper.sin(angle) * width;
         float z = MathHelper.cos(angle) * width;
         consumer.vertex(matrix, x, 0.0F, z).color(color);
      }

      for (int i = 128; i >= 0; i--) {
         int color = this.getGradientColor(i, 128, chinaHat, animSpeed);
         color = ColorUtil.replAlpha(color, alpha);
         float angle = i * (float) (Math.PI * 2) / 128.0F;
         float x = -MathHelper.sin(angle) * width;
         float z = MathHelper.cos(angle) * width;
         consumer.vertex(matrix, x, 0.0F, z).color(color);
      }

      consumer.vertex(matrix, 0.0F, coneHeight, 0.0F).color(centerColor);
   }

   private void renderOutline(MatrixStack stack, VertexConsumerProvider provider, ChinaHat chinaHat) {
      this.outline(stack.peek().getPositionMatrix(), provider.getBuffer(CHINA_HAT_OUTLINE), chinaHat);
   }

   private void outline(Matrix4f matrix, VertexConsumer consumer, ChinaHat chinaHat) {
      float width = 0.55F;
      float animSpeed = 5.0F;
      int outlineAlpha = 255;

      for (int i = 0; i <= 64; i++) {
         int color = this.getGradientColor(i * 2, 128, chinaHat, animSpeed);
         color = ColorUtil.replAlpha(color, outlineAlpha);
         float angle = i * (float) (Math.PI * 2) / 64.0F;
         float x = -MathHelper.sin(angle) * width;
         float z = MathHelper.cos(angle) * width;
         consumer.vertex(matrix, x, 0.0F, z).color(color);
      }
   }

   private int getGradientColor(int index, int size, ChinaHat chinaHat, float animSpeed) {
      long time = System.currentTimeMillis();
      float timeOffset = (float)time / (1000.0F / animSpeed) % size;
      return ColorUtil.fade((int)(index * (360.0F / size) + timeOffset * (360.0F / size)));
   }
}
