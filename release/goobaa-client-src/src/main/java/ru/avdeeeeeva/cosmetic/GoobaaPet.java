package ru.avdeeeeeva.cosmetic;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import ru.avdeeeeeva.utils.render.SkinCache;
import ru.avdeeeeeva.utils.render.custommodels.ICustomPlayerModelState;

@Environment(EnvType.CLIENT)
public final class GoobaaPet {
   public static final String NAME = "Goobaa";
   public static final String SWEDO_NAME = "Swedo Pookie";
   public static final Map<String, String> SKIN_OWNERS = new LinkedHashMap<>();
   private static ModelPart root;
   public static final String PREVIEW_MODEL = "Goobaa Pet";
   public static final float HEAD_SCALE = 1.45F;
   public static final float BODY_WIDTH = 0.8F;
   public static final float SQUASH = 0.55F;

   private GoobaaPet() {
   }

   public static boolean isSkinPet(String name) {
      return name != null && SKIN_OWNERS.containsKey(name);
   }

   public static Identifier texture(String name) {
      return SkinCache.texture(SKIN_OWNERS.getOrDefault(name, SKIN_OWNERS.get("Goobaa")));
   }

   public static String previewModel(String name) {
      return "Goobaa".equals(name) ? "Goobaa Pet" : name + " Pet";
   }

   public static String petForPreview(String previewModel) {
      if (previewModel == null) {
         return null;
      } else {
         for (String name : SKIN_OWNERS.keySet()) {
            if (previewModel(name).equals(previewModel)) {
               return name;
            }
         }

         return null;
      }
   }

   public static void chibi(ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg) {
      head.xScale = head.yScale = head.zScale = 1.45F;
      body.xScale = body.zScale = 0.8F;
      body.yScale = 0.55F;

      for (ModelPart limb : new ModelPart[]{rightArm, leftArm, rightLeg, leftLeg}) {
         limb.xScale = limb.zScale = 0.8F;
         limb.yScale = 0.55F;
      }

      rightArm.originX = -4.4F;
      leftArm.originX = 4.4F;
      rightArm.originY = leftArm.originY = 1.1F;
      rightLeg.originX = -1.52F;
      leftLeg.originX = 1.52F;
      rightLeg.originY = leftLeg.originY = 6.6000004F;
   }

   public static boolean isPreviewState(Object state) {
      return state instanceof ICustomPlayerModelState custom && custom.goobaa$hasCustomModel() && petForPreview(custom.goobaa$getCustomModel()) != null;
   }

   public static ModelPart createModel() {
      ModelData data = new ModelData();
      ModelPartData r = data.getRoot();
      r.addChild(
         "head",
         ModelPartBuilder.create()
            .uv(0, 0)
            .cuboid(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F)
            .uv(32, 0)
            .cuboid(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new Dilation(0.5F)),
         ModelTransform.NONE
      );
      r.addChild(
         "body",
         ModelPartBuilder.create()
            .uv(16, 16)
            .cuboid(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F)
            .uv(16, 32)
            .cuboid(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new Dilation(0.25F)),
         ModelTransform.NONE
      );
      r.addChild(
         "right_arm",
         ModelPartBuilder.create()
            .uv(40, 16)
            .cuboid(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F)
            .uv(40, 32)
            .cuboid(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.25F)),
         ModelTransform.origin(-5.0F, 2.0F, 0.0F)
      );
      r.addChild(
         "left_arm",
         ModelPartBuilder.create()
            .uv(32, 48)
            .cuboid(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F)
            .uv(48, 48)
            .cuboid(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.25F)),
         ModelTransform.origin(5.0F, 2.0F, 0.0F)
      );
      r.addChild(
         "right_leg",
         ModelPartBuilder.create()
            .uv(0, 16)
            .cuboid(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F)
            .uv(0, 32)
            .cuboid(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.25F)),
         ModelTransform.origin(-1.9F, 12.0F, 0.0F)
      );
      r.addChild(
         "left_leg",
         ModelPartBuilder.create()
            .uv(16, 48)
            .cuboid(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F)
            .uv(0, 48)
            .cuboid(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new Dilation(0.25F)),
         ModelTransform.origin(1.9F, 12.0F, 0.0F)
      );
      return TexturedModelData.of(data, 64, 64).createModel();
   }

   private static ModelPart model() {
      if (root == null) {
         root = createModel();
      }

      return root;
   }

   public static void render(String petName, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
      ModelPart model = model();
      ModelPart head = model.getChild("head");
      ModelPart body = model.getChild("body");
      ModelPart rightArm = model.getChild("right_arm");
      ModelPart leftArm = model.getChild("left_arm");
      ModelPart rightLeg = model.getChild("right_leg");
      ModelPart leftLeg = model.getChild("left_leg");
      float time = state.age;
      float walk = Math.min(1.0F, state.limbSwingAmplitude);
      float swing = state.limbSwingAnimationProgress;
      chibi(head, body, rightArm, leftArm, rightLeg, leftLeg);
      head.yaw = state.relativeHeadYaw * (float) (Math.PI / 180.0) * 0.7F;
      head.pitch = state.pitch * (float) (Math.PI / 180.0) * 0.6F;
      head.roll = MathHelper.sin(time * 0.08F) * 0.08F;
      float idle = MathHelper.sin(time * 0.12F) * 0.12F;
      float step = MathHelper.cos(swing * 0.6662F) * 1.1F * walk;
      rightArm.pitch = step + idle;
      leftArm.pitch = -step - idle;
      rightArm.roll = 0.12F + MathHelper.sin(time * 0.1F) * 0.05F;
      leftArm.roll = -0.12F - MathHelper.sin(time * 0.1F) * 0.05F;
      rightLeg.pitch = -step;
      leftLeg.pitch = step;
      matrices.push();
      float bob = MathHelper.sin(time * 0.1F) * 0.06F;
      matrices.translate(-0.95F, -0.4F + bob, 0.1F);
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.sin(time * 0.05F) * 6.0F));
      matrices.scale(0.5F, 0.5F, 0.5F);
      RenderLayer layer = RenderLayers.entityTranslucent(texture(petName));
      queue.submitModelPart(model, matrices, layer, light, OverlayTexture.DEFAULT_UV, (Sprite)null, false, false, -1, (CrumblingOverlayCommand)null, 0);
      matrices.pop();
   }

   static {
      SKIN_OWNERS.put("Goobaa", "GoofyGoobaa");
      SKIN_OWNERS.put("Swedo Pookie", "SwedoYT");
   }
}
