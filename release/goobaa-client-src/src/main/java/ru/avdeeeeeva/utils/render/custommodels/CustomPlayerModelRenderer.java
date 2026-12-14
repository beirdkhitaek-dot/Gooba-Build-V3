package ru.avdeeeeeva.utils.render.custommodels;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import org.joml.Vector3f;
import ru.avdeeeeeva.cosmetic.GoobaaPet;

@Environment(EnvType.CLIENT)
public final class CustomPlayerModelRenderer {
   private static final Map<String, Supplier<CustomPlayerModelRenderer.CustomModel>> MODEL_FACTORIES = new HashMap<>();
   private static final Map<String, CustomPlayerModelRenderer.CustomModel> MODEL_CACHE = new HashMap<>();
   private static final Map<String, float[]> BOUNDS = new HashMap<>();

   public static boolean render(
      String modelName, PlayerEntityModel vanillaModel, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int color, int outlineColor
   ) {
      CustomPlayerModelRenderer.CustomModel customModel = getModel(modelName, state.id);
      if (customModel == null) {
         return false;
      } else {
         customModel.copyAngles(vanillaModel, state);
         matrices.push();
         customModel.transform(matrices, state);
         String pet = GoobaaPet.petForPreview(modelName);
         Identifier texture = pet != null ? GoobaaPet.texture(pet) : customModel.texture;
         RenderLayer layer = RenderLayers.entityTranslucent(texture);
         queue.submitModelPart(customModel.root, matrices, layer, light, overlay, (Sprite)null, false, false, color, (CrumblingOverlayCommand)null, outlineColor);
         matrices.pop();
         return true;
      }
   }

   public static float[] bounds(String modelName) {
      return BOUNDS.computeIfAbsent(
         modelName,
         name -> {
            CustomPlayerModelRenderer.CustomModel model = getModel(name, Integer.MIN_VALUE);
            if (model == null) {
               return null;
            } else {
               MatrixStack matrices = new MatrixStack();
               model.transform(matrices, new PlayerEntityRenderState());
               float[] range = new float[]{Float.MAX_VALUE, -Float.MAX_VALUE};
               model.root
                  .forEachCuboid(
                     matrices,
                     (entry, path, index, cuboid) -> {
                        for (int corner = 0; corner < 8; corner++) {
                           Vector3f point = new Vector3f(
                              ((corner & 1) == 0 ? cuboid.minX : cuboid.maxX) / 16.0F,
                              ((corner & 2) == 0 ? cuboid.minY : cuboid.maxY) / 16.0F,
                              ((corner & 4) == 0 ? cuboid.minZ : cuboid.maxZ) / 16.0F
                           );
                           entry.getPositionMatrix().transformPosition(point);
                           range[0] = Math.min(range[0], point.y);
                           range[1] = Math.max(range[1], point.y);
                        }
                     }
                  );
               return new float[]{1.501F - range[1], 1.501F - range[0]};
            }
         }
      );
   }

   private static CustomPlayerModelRenderer.CustomModel getModel(String modelName, int entityId) {
      Supplier<CustomPlayerModelRenderer.CustomModel> factory = MODEL_FACTORIES.get(modelName);
      if (factory == null) {
         return null;
      } else {
         if (MODEL_CACHE.size() > 128) {
            MODEL_CACHE.clear();
         }

         return MODEL_CACHE.computeIfAbsent(modelName + "#" + entityId, ignored -> factory.get());
      }
   }

   private static CustomPlayerModelRenderer.CustomModel createRabbit() {
      ModelPart root = createRoot(
         64,
         64,
         data -> {
            ModelPartData rabbit = data.addChild("rabbit", box(28, 45, -5.0F, -13.0F, -5.0F, 10.0F, 11.0F, 8.0F), ModelTransform.origin(0.0F, 24.0F, 0.0F));
            rabbit.addChild("right_leg", box(0, 32, -2.0F, 0.0F, -2.0F, 4.0F, 2.0F, 4.0F), ModelTransform.origin(-3.0F, -2.0F, -1.0F));
            rabbit.addChild("left_leg", box(0, 32, -2.0F, 0.0F, -2.0F, 4.0F, 2.0F, 4.0F), ModelTransform.origin(3.0F, -2.0F, -1.0F));
            rabbit.addChild(
               "left_arm", box(24, 16, 0.0F, 0.0F, -2.0F, 2.0F, 8.0F, 4.0F), ModelTransform.of(5.0F, -13.0F, -1.0F, 0.0F, 0.0F, -0.0873F)
            );
            rabbit.addChild(
               "right_arm", box(24, 16, -2.0F, 0.0F, -2.0F, 2.0F, 8.0F, 4.0F), ModelTransform.of(-5.0F, -13.0F, -1.0F, 0.0F, 0.0F, 0.0873F)
            );
            ModelPartData head = rabbit.addChild(
               "head",
               ModelPartBuilder.create()
                  .uv(0, 0)
                  .cuboid(-3.0F, 0.0F, -4.0F, 6.0F, 1.0F, 6.0F)
                  .uv(0, 45)
                  .cuboid(-4.0F, -11.0F, -4.0F, 8.0F, 11.0F, 8.0F)
                  .uv(56, 0)
                  .cuboid(-5.0F, -9.0F, -5.0F, 2.0F, 3.0F, 2.0F)
                  .uv(56, 0)
                  .cuboid(3.0F, -9.0F, -5.0F, 2.0F, 3.0F, 2.0F)
                  .uv(46, 0)
                  .cuboid(1.0F, -20.0F, 0.0F, 3.0F, 9.0F, 1.0F)
                  .uv(46, 0)
                  .cuboid(-4.0F, -20.0F, 0.0F, 3.0F, 9.0F, 1.0F),
               ModelTransform.origin(0.0F, -14.0F, -1.0F)
            );
            head.addChild("nose", box(0, 7, -1.5F, -4.0F, -5.5F, 3.0F, 2.0F, 1.0F), ModelTransform.NONE);
         }
      );
      return new CustomPlayerModelRenderer.CustomModel(
         "Crazy Rabbit",
         Identifier.of("client", "textures/models/rabbit.png"),
         root,
         root.getChild("rabbit"),
         root.getChild("rabbit").getChild("head"),
         root.getChild("rabbit"),
         root.getChild("rabbit").getChild("left_arm"),
         root.getChild("rabbit").getChild("right_arm"),
         root.getChild("rabbit").getChild("left_leg"),
         root.getChild("rabbit").getChild("right_leg")
      ) {
         @Override
         void transform(MatrixStack matrices, PlayerEntityRenderState state) {
            matrices.scale(1.25F, 1.25F, 1.25F);
            matrices.translate(0.0F, -0.3F, 0.0F);
         }

         @Override
         void copyAngles(PlayerEntityModel vanilla, PlayerEntityRenderState state) {
            this.copyHeadAngles(vanilla);
            this.clearAngles(this.body);
            this.copyLimbAngles(vanilla);
            this.leftArm.roll -= 0.0873F;
            this.rightArm.roll += 0.0873F;
         }
      };
   }

   private static CustomPlayerModelRenderer.CustomModel createFreddy() {
      ModelPart root = createRoot(
         100,
         80,
         data -> {
            ModelPartData bodyx = data.addChild("body", box(0, 0, -1.0F, -14.0F, -1.0F, 2.0F, 24.0F, 2.0F), ModelTransform.origin(0.0F, -9.0F, 0.0F));
            bodyx.addChild("torso", box(8, 0, -6.0F, -9.0F, -4.0F, 12.0F, 18.0F, 8.0F), ModelTransform.rotation((float) (Math.PI / 180.0), 0.0F, 0.0F));
            bodyx.addChild("crotch", box(56, 0, -5.5F, 0.0F, -3.5F, 11.0F, 3.0F, 7.0F), ModelTransform.origin(0.0F, 9.5F, 0.0F));
            ModelPartData head = bodyx.addChild("head", box(39, 22, -5.5F, -8.0F, -4.5F, 11.0F, 8.0F, 9.0F), ModelTransform.origin(0.0F, -13.0F, -0.5F));
            head.addChild("jaw", box(49, 65, -5.0F, 0.0F, -4.5F, 10.0F, 3.0F, 9.0F), ModelTransform.of(0.0F, 0.5F, 0.0F, 0.08726646F, 0.0F, 0.0F));
            head.addChild("nose", box(17, 67, -4.0F, -2.0F, -3.0F, 8.0F, 4.0F, 3.0F), ModelTransform.origin(0.0F, -2.0F, -4.5F));
            ModelPartData rightEar = head.addChild(
               "right_ear",
               box(8, 0, -1.0F, -3.0F, -0.5F, 2.0F, 3.0F, 1.0F),
               ModelTransform.of(-4.5F, -5.5F, 0.0F, 0.05235988F, 0.0F, (float) (-Math.PI / 3))
            );
            rightEar.addChild("right_ear_pad", box(85, 0, -2.0F, -5.0F, -1.0F, 4.0F, 4.0F, 2.0F), ModelTransform.origin(0.0F, -1.0F, 0.0F));
            ModelPartData leftEar = head.addChild(
               "left_ear",
               box(40, 0, -1.0F, -3.0F, -0.5F, 2.0F, 3.0F, 1.0F),
               ModelTransform.of(4.5F, -5.5F, 0.0F, 0.05235988F, 0.0F, (float) (Math.PI / 3))
            );
            leftEar.addChild("left_ear_pad", box(40, 39, -2.0F, -5.0F, -1.0F, 4.0F, 4.0F, 2.0F), ModelTransform.origin(0.0F, -1.0F, 0.0F));
            ModelPartData hat = head.addChild(
               "hat", box(70, 24, -3.0F, -0.5F, -3.0F, 6.0F, 1.0F, 6.0F), ModelTransform.of(0.0F, -8.4F, 0.0F, (float) (-Math.PI / 180.0), 0.0F, 0.0F)
            );
            hat.addChild("hat_top", box(78, 61, -2.0F, -4.0F, -2.0F, 4.0F, 4.0F, 4.0F), ModelTransform.origin(0.0F, 0.1F, 0.0F));
            ModelPartData rightArm = bodyx.addChild(
               "right_arm", box(48, 0, -1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), ModelTransform.of(-6.5F, -8.0F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 12))
            );
            rightArm.addChild("right_arm_pad", box(70, 10, -2.5F, 0.0F, -2.5F, 5.0F, 9.0F, 5.0F), ModelTransform.origin(0.0F, 0.5F, 0.0F));
            ModelPartData rightForearm = rightArm.addChild(
               "right_forearm",
               box(90, 20, -1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F),
               ModelTransform.of(0.0F, 9.6F, 0.0F, (float) (-Math.PI / 18), 0.0F, 0.0F)
            );
            rightForearm.addChild(
               "right_hand", box(20, 26, -2.0F, 0.0F, -2.5F, 4.0F, 4.0F, 5.0F), ModelTransform.of(0.0F, 8.0F, 0.0F, 0.0F, 0.0F, -0.05235988F)
            );
            ModelPartData leftArm = bodyx.addChild(
               "left_arm", box(62, 10, -1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), ModelTransform.of(6.5F, -8.0F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 12))
            );
            leftArm.addChild("left_arm_pad", box(38, 54, -2.5F, 0.0F, -2.5F, 5.0F, 9.0F, 5.0F), ModelTransform.origin(0.0F, 0.5F, 0.0F));
            ModelPartData leftForearm = leftArm.addChild(
               "left_forearm",
               box(90, 48, -1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F),
               ModelTransform.of(0.0F, 9.6F, 0.0F, (float) (-Math.PI / 18), 0.0F, 0.0F)
            );
            leftForearm.addChild(
               "left_hand", box(58, 56, -1.0F, 0.0F, -2.5F, 4.0F, 4.0F, 5.0F), ModelTransform.of(0.0F, 8.0F, 0.0F, 0.0F, 0.0F, 0.05235988F)
            );
            ModelPartData rightLeg = bodyx.addChild(
               "right_leg", box(90, 8, -1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), ModelTransform.origin(-3.3F, 12.5F, 0.0F)
            );
            rightLeg.addChild("right_leg_pad", box(73, 33, -3.0F, 0.0F, -3.0F, 6.0F, 9.0F, 6.0F), ModelTransform.origin(0.0F, 0.5F, 0.0F));
            ModelPartData rightLowerLeg = rightLeg.addChild(
               "right_lower_leg", box(20, 35, -1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F), ModelTransform.of(0.0F, 9.6F, 0.0F, 0.034906585F, 0.0F, 0.0F)
            );
            rightLowerLeg.addChild("right_lower_leg_pad", box(0, 39, -2.5F, 0.0F, -3.0F, 5.0F, 7.0F, 6.0F), ModelTransform.origin(0.0F, 0.5F, 0.0F));
            rightLowerLeg.addChild(
               "right_foot", box(22, 39, -2.5F, 0.0F, -6.0F, 5.0F, 3.0F, 8.0F), ModelTransform.of(0.0F, 8.0F, 0.0F, -0.034906585F, 0.0F, 0.0F)
            );
            ModelPartData leftLeg = bodyx.addChild("left_leg", box(54, 10, -1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), ModelTransform.origin(3.3F, 12.5F, 0.0F));
            leftLeg.addChild("left_leg_pad", box(48, 39, -3.0F, 0.0F, -3.0F, 6.0F, 9.0F, 6.0F), ModelTransform.origin(0.0F, 0.5F, 0.0F));
            ModelPartData leftLowerLeg = leftLeg.addChild(
               "left_lower_leg", box(72, 48, -1.0F, 0.0F, -1.0F, 2.0F, 8.0F, 2.0F), ModelTransform.of(0.0F, 9.6F, 0.0F, 0.034906585F, 0.0F, 0.0F)
            );
            leftLowerLeg.addChild("left_lower_leg_pad", box(16, 50, -2.5F, 0.0F, -3.0F, 5.0F, 7.0F, 6.0F), ModelTransform.origin(0.0F, 0.5F, 0.0F));
            leftLowerLeg.addChild(
               "left_foot", box(72, 50, -2.5F, 0.0F, -6.0F, 5.0F, 3.0F, 8.0F), ModelTransform.of(0.0F, 8.0F, 0.0F, -0.034906585F, 0.0F, 0.0F)
            );
         }
      );
      ModelPart body = root.getChild("body");
      return new CustomPlayerModelRenderer.CustomModel(
         "Freddy Bear",
         Identifier.of("client", "textures/models/freddy.png"),
         root,
         body,
         body.getChild("head"),
         body,
         body.getChild("left_arm"),
         body.getChild("right_arm"),
         body.getChild("left_leg"),
         body.getChild("right_leg")
      ) {
         @Override
         void transform(MatrixStack matrices, PlayerEntityRenderState state) {
            matrices.scale(0.75F, 0.65F, 0.75F);
            matrices.translate(0.0F, 0.85F, 0.0F);
         }

         @Override
         void copyAngles(PlayerEntityModel vanilla, PlayerEntityRenderState state) {
            this.copyHeadAngles(vanilla);
            this.clearAngles(this.body);
            this.copyLimbAngles(vanilla);
         }
      };
   }

   private static CustomPlayerModelRenderer.CustomModel createTung() {
      ModelPart root = createRoot(
         64,
         64,
         data -> {
            ModelPartData tungx = data.addChild("tung", ModelPartBuilder.create(), ModelTransform.origin(0.0F, 24.0F, 0.0F));
            ModelPartData chestx = tungx.addChild("chest", ModelPartBuilder.create(), ModelTransform.origin(0.0F, -11.0F, 1.0F));
            chestx.addChild("body", box(0, 18, -3.0F, -5.5F, -2.5F, 6.0F, 11.0F, 5.0F, 0.3F), ModelTransform.origin(0.0F, -5.5F, 0.0F));
            ModelPartData head = chestx.addChild(
               "head",
               ModelPartBuilder.create()
                  .uv(0, 0)
                  .cuboid(-3.5F, -11.17242F, -2.89262F, 7.0F, 12.0F, 6.0F, new Dilation(0.15F))
                  .uv(35, 4)
                  .cuboid(-3.45F, -7.67242F, -2.99262F, 2.0F, 2.0F, 0.9F, new Dilation(0.5F))
                  .uv(35, 4)
                  .mirrored()
                  .cuboid(1.45F, -7.67242F, -2.99262F, 2.0F, 2.0F, 0.9F, new Dilation(0.5F))
                  .mirrored(false)
                  .uv(36, 29)
                  .cuboid(-4.1F, -8.42242F, -3.69262F, 3.25F, 0.5F, 2.25F)
                  .uv(36, 29)
                  .cuboid(0.85F, -8.42242F, -3.69262F, 3.25F, 0.5F, 2.25F),
               ModelTransform.origin(0.0F, -12.12758F, -0.10738F)
            );
            head.addChild(
               "nose",
               box(30, 24, -1.0F, -2.5F, -1.0F, 1.5F, 5.0F, 2.0F, 0.15F),
               ModelTransform.of(0.25F, -5.67242F, -2.64262F, (float) (Math.PI / 9), 0.0F, 0.0F)
            );
            head.addChild("brow_left", box(30, 31, -1.5F, -0.5F, -1.0F, 3.0F, 1.0F, 2.0F), ModelTransform.origin(-2.25F, -9.27242F, -2.64262F));
            head.addChild("brow_right", box(30, 31, -1.5F, -0.5F, -1.0F, 3.0F, 1.0F, 2.0F), ModelTransform.origin(2.25F, -9.27242F, -2.64262F));
            head.addChild("eye_left", box(6, 34, -0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, 0.4F), ModelTransform.origin(-2.35F, -5.97242F, -2.69262F));
            head.addChild("eye_right", box(6, 34, -0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, 0.4F), ModelTransform.origin(2.35F, -5.97242F, -2.69262F));
            ModelPartData leftArm = chestx.addChild(
               "left_arm", box(26, 0, 0.25F, 5.15F, -1.0F, 2.0F, 5.0F, 2.0F, 0.1F), ModelTransform.origin(3.75F, -10.35F, 0.0F)
            );
            leftArm.addChild(
               "left_arm_top",
               box(22, 24, -1.0F, -3.0F, -1.0F, 2.0F, 6.0F, 2.0F),
               ModelTransform.of(0.75F, 2.35F, 0.0F, 0.0F, 0.0F, (float) (Math.PI / 18))
            );
            ModelPartData rightArm = chestx.addChild(
               "right_arm", box(26, 0, -2.25F, 5.15F, -1.0F, 2.0F, 5.0F, 2.0F, 0.1F), ModelTransform.origin(-3.75F, -10.35F, 0.0F)
            );
            rightArm.addChild(
               "right_arm_top",
               box(22, 24, -1.0F, -3.0F, -1.0F, 2.0F, 6.0F, 2.0F),
               ModelTransform.of(-0.75F, 2.35F, 0.0F, 0.0F, 0.0F, (float) (-Math.PI / 18))
            );
            rightArm.addChild(
               "bat",
               box(34, 6, 0.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F),
               ModelTransform.of(-1.25F, 9.1F, 0.1F, (float) (-Math.PI / 2), 1.134464F, (float) (-Math.PI / 2))
            );
            ModelPartData leftLeg = tungx.addChild(
               "left_leg",
               ModelPartBuilder.create()
                  .uv(26, 7)
                  .cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F, new Dilation(0.15F))
                  .uv(22, 32)
                  .cuboid(-1.0F, 3.0F, -1.0F, 2.0F, 2.0F, 2.0F, new Dilation(0.3F))
                  .uv(26, 0)
                  .cuboid(-1.0F, 4.0F, -1.0F, 2.0F, 5.0F, 2.0F)
                  .uv(22, 18)
                  .cuboid(-1.5F, 9.0F, -3.0F, 3.0F, 2.0F, 4.0F),
               ModelTransform.origin(2.0F, -11.0F, 1.0F)
            );
            ModelPartData rightLeg = tungx.addChild(
               "right_leg",
               ModelPartBuilder.create()
                  .uv(26, 7)
                  .cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F, new Dilation(0.15F))
                  .uv(22, 32)
                  .cuboid(-1.0F, 3.0F, -1.0F, 2.0F, 2.0F, 2.0F, new Dilation(0.3F))
                  .uv(26, 0)
                  .cuboid(-1.0F, 4.0F, -1.0F, 2.0F, 5.0F, 2.0F)
                  .uv(22, 18)
                  .cuboid(-1.5F, 9.0F, -3.0F, 3.0F, 2.0F, 4.0F),
               ModelTransform.origin(-2.0F, -11.0F, 1.0F)
            );
         }
      );
      ModelPart tung = root.getChild("tung");
      ModelPart chest = tung.getChild("chest");
      return new CustomPlayerModelRenderer.CustomModel(
         "Tung Tung Sahur",
         Identifier.of("client", "textures/models/tung.png"),
         root,
         tung,
         chest.getChild("head"),
         chest,
         chest.getChild("left_arm"),
         chest.getChild("right_arm"),
         tung.getChild("left_leg"),
         tung.getChild("right_leg")
      );
   }

   private static CustomPlayerModelRenderer.CustomModel createDemon(String name, String texturePath, int textureWidth, int textureHeight) {
      ModelPart root = createRoot(
         textureWidth,
         textureHeight,
         data -> {
            ModelPartData body = data.addChild("body", box(0, 16, -4.5F, 0.0F, -2.5F, 9.0F, 13.0F, 5.0F), ModelTransform.origin(0.0F, 0.0F, 0.0F));
            ModelPartData head = data.addChild("head", box(0, 0, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 0.25F), ModelTransform.origin(0.0F, 0.0F, 0.0F));
            head.addChild(
               "left_horn", box(32, 8, 0.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, 0.1F), ModelTransform.of(3.0F, -7.0F, 0.0F, -0.35F, -0.35F, 0.65F)
            );
            head.addChild(
               "right_horn", box(32, 8, -6.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, 0.1F), ModelTransform.of(-3.0F, -7.0F, 0.0F, -0.35F, 0.35F, -0.65F)
            );
            data.addChild("left_arm", box(24, 16, -1.0F, -2.0F, -2.0F, 4.0F, 14.0F, 4.0F), ModelTransform.origin(5.0F, 2.0F, 0.0F));
            data.addChild("right_arm", box(24, 16, -3.0F, -2.0F, -2.0F, 4.0F, 14.0F, 4.0F), ModelTransform.origin(-5.0F, 2.0F, 0.0F));
            data.addChild("left_leg", box(48, 22, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), ModelTransform.origin(2.0F, 12.0F, 0.0F));
            data.addChild("right_leg", box(48, 22, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), ModelTransform.origin(-2.0F, 12.0F, 0.0F));
            body.addChild("left_wing", box(40, 12, -1.0F, 0.0F, 0.0F, 12.0F, 13.0F, 0.0F), ModelTransform.of(4.0F, 1.0F, 3.0F, 0.1F, -0.8F, 0.2F));
            body.addChild("right_wing", box(40, 12, -11.0F, 0.0F, 0.0F, 12.0F, 13.0F, 0.0F), ModelTransform.of(-4.0F, 1.0F, 3.0F, 0.1F, 0.8F, -0.2F));
         }
      );
      return new CustomPlayerModelRenderer.CustomModel(
         name,
         Identifier.of("client", texturePath),
         root,
         root,
         root.getChild("head"),
         root.getChild("body"),
         root.getChild("left_arm"),
         root.getChild("right_arm"),
         root.getChild("left_leg"),
         root.getChild("right_leg")
      );
   }

   private static CustomPlayerModelRenderer.CustomModel createNetanyahu() {
      ModelPart root = createRoot(
         128,
         128,
         data -> {
            ModelPartData head = data.addChild("head", box(0, 0, -4.0F, -9.0F, -4.0F, 8.0F, 9.0F, 8.0F), ModelTransform.origin(0.0F, -3.0F, 0.0F));
            head.addChild("hair_top", box(32, 0, -4.0F, -9.7F, -4.0F, 8.0F, 1.0F, 8.0F, 0.35F), ModelTransform.NONE);
            head.addChild("hair_quiff", box(64, 0, -3.5F, -10.5F, -4.4F, 7.0F, 2.0F, 3.0F, 0.1F), ModelTransform.rotation(-0.12F, 0.0F, 0.0F));
            head.addChild("hair_back", box(84, 0, -4.0F, -9.0F, 3.2F, 8.0F, 5.0F, 1.0F, 0.3F), ModelTransform.NONE);
            head.addChild("temple_right", box(102, 0, -4.6F, -8.5F, -2.5F, 1.0F, 4.0F, 4.0F, 0.1F), ModelTransform.NONE);
            head.addChild("temple_left", box(102, 0, 3.6F, -8.5F, -2.5F, 1.0F, 4.0F, 4.0F, 0.1F), ModelTransform.NONE);
            head.addChild("brow_right", box(112, 0, -3.4F, -6.5F, -4.7F, 3.0F, 1.0F, 1.0F), ModelTransform.rotation(0.0F, 0.0F, 0.09F));
            head.addChild("brow_left", box(112, 0, 0.4F, -6.5F, -4.7F, 3.0F, 1.0F, 1.0F), ModelTransform.rotation(0.0F, 0.0F, -0.09F));
            head.addChild("nose", box(112, 2, -1.0F, -5.2F, -5.4F, 2.0F, 3.0F, 2.0F), ModelTransform.NONE);
            head.addChild("ear_right", box(120, 0, -5.0F, -6.0F, -1.0F, 1.0F, 3.0F, 2.0F), ModelTransform.NONE);
            head.addChild("ear_left", box(120, 0, 4.0F, -6.0F, -1.0F, 1.0F, 3.0F, 2.0F), ModelTransform.NONE);
            head.addChild("jowl_right", box(120, 5, -4.4F, -3.0F, -4.2F, 1.0F, 2.0F, 3.0F), ModelTransform.NONE);
            head.addChild("jowl_left", box(120, 5, 3.4F, -3.0F, -4.2F, 1.0F, 2.0F, 3.0F), ModelTransform.NONE);
            head.addChild("chin", box(102, 8, -2.0F, -1.0F, -4.6F, 4.0F, 1.0F, 1.0F), ModelTransform.NONE);
            ModelPartData body = data.addChild("body", box(0, 17, -4.5F, 0.0F, -2.5F, 9.0F, 13.0F, 5.0F), ModelTransform.origin(0.0F, -3.0F, 0.0F));
            body.addChild("pad_right", box(28, 17, -5.2F, -0.6F, -2.5F, 2.0F, 2.0F, 5.0F), ModelTransform.NONE);
            body.addChild("pad_left", box(28, 17, 3.2F, -0.6F, -2.5F, 2.0F, 2.0F, 5.0F), ModelTransform.NONE);
            body.addChild("shirt", box(48, 17, -1.5F, 0.0F, -3.0F, 3.0F, 4.0F, 1.0F), ModelTransform.NONE);
            body.addChild("lapel_right", box(42, 17, -3.3F, 0.3F, -3.1F, 2.0F, 6.0F, 1.0F), ModelTransform.rotation(0.0F, 0.0F, 0.18F));
            body.addChild("lapel_left", box(42, 17, 1.3F, 0.3F, -3.1F, 2.0F, 6.0F, 1.0F), ModelTransform.rotation(0.0F, 0.0F, -0.18F));
            body.addChild("tie_knot", box(56, 17, -1.0F, 0.6F, -3.3F, 2.0F, 2.0F, 1.0F), ModelTransform.NONE);
            body.addChild("tie", box(56, 20, -1.0F, 2.4F, -3.2F, 2.0F, 7.0F, 1.0F), ModelTransform.NONE);
            body.addChild("tie_tip", box(62, 17, -0.5F, 9.3F, -3.2F, 1.0F, 1.0F, 1.0F), ModelTransform.NONE);
            body.addChild("tie_clip", box(62, 19, -1.5F, 5.0F, -3.45F, 3.0F, 1.0F, 1.0F, -0.2F), ModelTransform.NONE);
            body.addChild("pocket_square", box(70, 17, 1.8F, 3.0F, -3.1F, 2.0F, 1.0F, 1.0F), ModelTransform.NONE);
            body.addChild("lapel_pin", box(70, 19, -3.0F, 1.6F, -3.6F, 1.0F, 1.0F, 1.0F, -0.15F), ModelTransform.NONE);
            body.addChild("button_top", box(74, 19, -0.5F, 10.0F, -3.0F, 1.0F, 1.0F, 1.0F, -0.2F), ModelTransform.NONE);
            body.addChild("button_low", box(74, 19, -0.5F, 11.6F, -3.0F, 1.0F, 1.0F, 1.0F, -0.2F), ModelTransform.NONE);
            body.addChild("hem", box(76, 17, -4.5F, 11.0F, -2.5F, 9.0F, 2.0F, 5.0F, 0.4F), ModelTransform.NONE);
            ModelPartData rightArm = data.addChild(
               "right_arm", box(0, 36, -2.0F, -1.0F, -2.0F, 4.0F, 13.0F, 4.0F), ModelTransform.origin(-6.5F, -1.5F, 0.0F)
            );
            rightArm.addChild("cuff", box(16, 36, -2.0F, 10.0F, -2.0F, 4.0F, 1.0F, 4.0F, 0.2F), ModelTransform.NONE);
            rightArm.addChild("hand", box(32, 36, -1.5F, 11.5F, -1.5F, 3.0F, 3.0F, 3.0F), ModelTransform.NONE);
            ModelPartData leftArm = data.addChild("left_arm", box(0, 36, -2.0F, -1.0F, -2.0F, 4.0F, 13.0F, 4.0F), ModelTransform.origin(6.5F, -1.5F, 0.0F));
            leftArm.addChild("cuff", box(16, 36, -2.0F, 10.0F, -2.0F, 4.0F, 1.0F, 4.0F, 0.2F), ModelTransform.NONE);
            leftArm.addChild("watch", box(44, 36, -2.0F, 9.0F, -2.0F, 4.0F, 1.0F, 4.0F, 0.3F), ModelTransform.NONE);
            leftArm.addChild("hand", box(32, 36, -1.5F, 11.5F, -1.5F, 3.0F, 3.0F, 3.0F), ModelTransform.NONE);

            for (String side : new String[]{"right_leg", "left_leg"}) {
               ModelPartData leg = data.addChild(
                  side, box(0, 54, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), ModelTransform.origin(side.startsWith("right") ? -2.2F : 2.2F, 10.0F, 0.0F)
               );
               leg.addChild("shoe", box(16, 54, -2.0F, 12.0F, -3.5F, 4.0F, 2.0F, 6.0F, 0.1F), ModelTransform.NONE);
               leg.addChild("heel", box(36, 54, -2.0F, 13.0F, 1.6F, 4.0F, 1.0F, 2.0F), ModelTransform.NONE);
               leg.addChild("toe_cap", box(36, 57, -2.0F, 12.4F, -3.9F, 4.0F, 1.0F, 2.0F, -0.05F), ModelTransform.NONE);
            }
         }
      );
      return new CustomPlayerModelRenderer.CustomModel(
         "Benjamin Netanyahu",
         Identifier.of("client", "textures/models/netanyahu.png"),
         root,
         root,
         root.getChild("head"),
         root.getChild("body"),
         root.getChild("left_arm"),
         root.getChild("right_arm"),
         root.getChild("left_leg"),
         root.getChild("right_leg")
      );
   }

   private static CustomPlayerModelRenderer.CustomModel createSkinPet(String previewName) {
      ModelPart root = GoobaaPet.createModel();
      return new CustomPlayerModelRenderer.CustomModel(
         previewName,
         Identifier.of("minecraft", "textures/entity/player/wide/steve.png"),
         root,
         root,
         root.getChild("head"),
         root.getChild("body"),
         root.getChild("left_arm"),
         root.getChild("right_arm"),
         root.getChild("left_leg"),
         root.getChild("right_leg")
      ) {
         @Override
         void transform(MatrixStack matrices, PlayerEntityRenderState state) {
            matrices.translate(0.0F, 0.66F, 0.0F);
         }

         @Override
         void copyAngles(PlayerEntityModel vanilla, PlayerEntityRenderState state) {
            super.copyAngles(vanilla, state);
            GoobaaPet.chibi(this.head, this.body, this.rightArm, this.leftArm, this.rightLeg, this.leftLeg);
         }
      };
   }

   private static ModelPart createRoot(int textureWidth, int textureHeight, Consumer<ModelPartData> builder) {
      ModelData data = new ModelData();
      builder.accept(data.getRoot());
      return TexturedModelData.of(data, textureWidth, textureHeight).createModel();
   }

   private static ModelPartBuilder box(int u, int v, float x, float y, float z, float width, float height, float depth) {
      return ModelPartBuilder.create().uv(u, v).cuboid(x, y, z, width, height, depth);
   }

   private static ModelPartBuilder box(int u, int v, float x, float y, float z, float width, float height, float depth, float dilation) {
      return ModelPartBuilder.create().uv(u, v).cuboid(x, y, z, width, height, depth, new Dilation(dilation));
   }

   private CustomPlayerModelRenderer() {
   }

   static {
      MODEL_FACTORIES.put("Crazy Rabbit", CustomPlayerModelRenderer::createRabbit);
      MODEL_FACTORIES.put("Freddy Bear", CustomPlayerModelRenderer::createFreddy);
      MODEL_FACTORIES.put("Tung Tung Sahur", CustomPlayerModelRenderer::createTung);

      for (String pet : GoobaaPet.SKIN_OWNERS.keySet()) {
         String previewName = GoobaaPet.previewModel(pet);
         MODEL_FACTORIES.put(previewName, () -> createSkinPet(previewName));
      }

      MODEL_FACTORIES.put("Benjamin Netanyahu", CustomPlayerModelRenderer::createNetanyahu);
   }

   @Environment(EnvType.CLIENT)
   private static class CustomModel {
      protected final String name;
      protected final Identifier texture;
      protected final ModelPart root;
      protected final ModelPart bodyRoot;
      protected final ModelPart head;
      protected final ModelPart body;
      protected final ModelPart leftArm;
      protected final ModelPart rightArm;
      protected final ModelPart leftLeg;
      protected final ModelPart rightLeg;

      protected CustomModel(
         String name,
         Identifier texture,
         ModelPart root,
         ModelPart bodyRoot,
         ModelPart head,
         ModelPart body,
         ModelPart leftArm,
         ModelPart rightArm,
         ModelPart leftLeg,
         ModelPart rightLeg
      ) {
         this.name = name;
         this.texture = texture;
         this.root = root;
         this.bodyRoot = bodyRoot;
         this.head = head;
         this.body = body;
         this.leftArm = leftArm;
         this.rightArm = rightArm;
         this.leftLeg = leftLeg;
         this.rightLeg = rightLeg;
      }

      void transform(MatrixStack matrices, PlayerEntityRenderState state) {
      }

      void copyAngles(PlayerEntityModel vanilla, PlayerEntityRenderState state) {
         this.copyHeadAngles(vanilla);
         this.copyBodyAngles(vanilla);
         this.copyLimbAngles(vanilla);
      }

      protected void copyHeadAngles(PlayerEntityModel vanilla) {
         this.head.pitch = vanilla.head.pitch;
         this.head.yaw = vanilla.head.yaw;
         this.head.roll = vanilla.head.roll;
      }

      protected void copyBodyAngles(PlayerEntityModel vanilla) {
         this.body.pitch = vanilla.body.pitch;
         this.body.yaw = vanilla.body.yaw;
         this.body.roll = vanilla.body.roll;
      }

      protected void copyLimbAngles(PlayerEntityModel vanilla) {
         this.leftArm.pitch = vanilla.leftArm.pitch;
         this.leftArm.yaw = vanilla.leftArm.yaw;
         this.leftArm.roll = vanilla.leftArm.roll;
         this.rightArm.pitch = vanilla.rightArm.pitch;
         this.rightArm.yaw = vanilla.rightArm.yaw;
         this.rightArm.roll = vanilla.rightArm.roll;
         this.leftLeg.pitch = vanilla.leftLeg.pitch;
         this.leftLeg.yaw = vanilla.leftLeg.yaw;
         this.leftLeg.roll = vanilla.leftLeg.roll;
         this.rightLeg.pitch = vanilla.rightLeg.pitch;
         this.rightLeg.yaw = vanilla.rightLeg.yaw;
         this.rightLeg.roll = vanilla.rightLeg.roll;
      }

      protected void clearAngles(ModelPart part) {
         part.pitch = 0.0F;
         part.yaw = 0.0F;
         part.roll = 0.0F;
      }
   }
}
