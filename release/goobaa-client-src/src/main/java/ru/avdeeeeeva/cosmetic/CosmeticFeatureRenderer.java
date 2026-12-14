package ru.avdeeeeeva.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.cosmetics.Cosmetics;
import ru.avdeeeeeva.module.impl.render.Wings;
import ru.avdeeeeeva.utils.other.Instance;

@Environment(EnvType.CLIENT)
public class CosmeticFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   public static final int MENU_PLAYER_ID = -2;

   public CosmeticFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
      MinecraftClient client = MinecraftClient.getInstance();
      AbstractClientPlayerEntity player = client.player;
      if (queue != null
         && state != null
         && !GoobaaPet.isPreviewState(state)
         && Client.get() != null
         && Client.get().moduleManager() != null
         && !state.spectator
         && (state.id == -2 || player != null && state.id == player.getId())) {
         if (state.id == -2) {
            Wings wings = Instance.get(Wings.class);
            if (wings != null && wings.showsInPreview()) {
               wings.renderPreview(matrices, queue);
            }
         }

         Cosmetics cosmetics = Cosmetics.get();
         if (cosmetics != null) {
            String skinPet = cosmetics.skinPet();
            if (skinPet != null) {
               GoobaaPet.render(skinPet, state, matrices, queue, light);
            }

            boolean helmet = state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty();
            boolean chest = state.equippedChestStack != null && !state.equippedChestStack.isEmpty();
            boolean legs = state.equippedLegsStack != null && !state.equippedLegsStack.isEmpty() || state.equippedFeetStack != null && !state.equippedFeetStack.isEmpty();
            float[] fly = null;
            if (player != null && state.id == player.getId()) {
               WingFlight.State s = WingFlight.update(player);
               if (s.flight > 0.001F) {
                  fly = new float[]{s.flight, s.phase, s.amp, s.dive};
               }
            }

            for (CosmeticRegistry.Entry entry : cosmetics.selected()) {
               CosmeticModel model = entry.model();
               if (model != null && model.getTextureId() != null) {
                  RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTextureId());
                  PlayerEntityModel playerModel = (PlayerEntityModel)this.getContextModel();
                  float[] wingFly = "Wings".equals(entry.type()) ? fly : null;
                  queue.submitCustom(matrices, layer, (matrixEntry, consumer) -> {
                     MatrixStack local = new MatrixStack();
                     local.multiplyPositionMatrix(matrixEntry.getPositionMatrix());
                     CosmeticModelRenderer.getInstance().render(model, local, consumer, light, playerModel, helmet, chest, legs, wingFly);
                  });
               }
            }
         }
      }
   }
}
