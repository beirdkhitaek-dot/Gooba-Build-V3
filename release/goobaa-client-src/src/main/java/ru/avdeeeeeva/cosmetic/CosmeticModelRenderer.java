package ru.avdeeeeeva.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.avdeeeeeva.cosmetic.geo.GeoBone;
import ru.avdeeeeeva.cosmetic.geo.GeoCube;
import ru.avdeeeeeva.cosmetic.geo.GeoModel;
import ru.avdeeeeeva.cosmetic.geo.GeoModelParser;
import ru.avdeeeeeva.cosmetic.geo.GeoQuad;
import ru.avdeeeeeva.cosmetic.geo.GeoVertex;

@Environment(EnvType.CLIENT)
public final class CosmeticModelRenderer {
   private static final CosmeticModelRenderer INSTANCE = new CosmeticModelRenderer();
   private static final float RAD_TO_DEG = 180.0F / (float)Math.PI;
   private final Map<Integer, GeoModel> modelCache = new ConcurrentHashMap<>();
   private final Map<Integer, CosmeticModelRenderer.AnimationData> animationCache = new ConcurrentHashMap<>();
   private final Set<Integer> noAnimation = ConcurrentHashMap.newKeySet();
   private final Map<Integer, Long> animationStart = new ConcurrentHashMap<>();
   private final Map<Integer, Map<String, float[]>> initialTransforms = new ConcurrentHashMap<>();
   private float[] fly;
   private final Map<Integer, CosmeticModelRenderer.AnimationData> flightAnimationCache = new ConcurrentHashMap<>();
   private final Set<Integer> noFlightAnimation = ConcurrentHashMap.newKeySet();
   private final Map<Integer, List<CosmeticModelRenderer.Wing>> wingCache = new ConcurrentHashMap<>();

   private CosmeticModelRenderer() {
   }

   public static CosmeticModelRenderer getInstance() {
      return INSTANCE;
   }

   public void render(CosmeticModel cosmetic, MatrixStack matrices, VertexConsumer consumer, int light, PlayerEntityModel playerModel) {
      this.render(cosmetic, matrices, consumer, light, playerModel, false, false, false);
   }

   public void render(
      CosmeticModel cosmetic, MatrixStack matrices, VertexConsumer consumer, int light, PlayerEntityModel playerModel, boolean helmet, boolean chest, boolean legs
   ) {
      this.render(cosmetic, matrices, consumer, light, playerModel, helmet, chest, legs, null);
   }

   public void render(
      CosmeticModel cosmetic,
      MatrixStack matrices,
      VertexConsumer consumer,
      int light,
      PlayerEntityModel playerModel,
      boolean helmet,
      boolean chest,
      boolean legs,
      float[] fly
   ) {
      this.fly = fly;

      try {
         this.renderInner(cosmetic, matrices, consumer, light, playerModel, helmet, chest, legs);
      } finally {
         this.fly = null;
      }
   }

   private void renderInner(
      CosmeticModel cosmetic, MatrixStack matrices, VertexConsumer consumer, int light, PlayerEntityModel playerModel, boolean helmet, boolean chest, boolean legs
   ) {
      if (cosmetic != null && cosmetic.getTextureId() != null && consumer != null) {
         GeoModel model = this.modelFor(cosmetic);
         if (model != null) {
            matrices.push();
            float offset = this.attach(cosmetic, playerModel, matrices);
            this.overArmor(cosmetic.getPosition(), matrices, helmet, chest, legs);
            if (this.fly != null && this.fly[0] > 0.001F) {
               float f = this.fly[0] * this.fly[0] * (3.0F - 2.0F * this.fly[0]);
               matrices.translate(0.0F, 0.25F * f, 0.0F);
            }

            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180.0F));
            matrices.translate(cosmetic.getX(), cosmetic.getY() + offset, cosmetic.getZ());
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(cosmetic.getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(cosmetic.getPitch()));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(cosmetic.getRoll()));
            matrices.scale(cosmetic.getScale(), cosmetic.getScale(), cosmetic.getScale());
            this.renderModel(cosmetic, model, matrices, consumer, light);
            matrices.pop();
         }
      }
   }

   public void renderModel(CosmeticModel cosmetic, GeoModel model, MatrixStack matrices, VertexConsumer consumer, int light) {
      CosmeticModelRenderer.AnimationData animation = this.animationFor(cosmetic);
      Map<String, float[]> initial = this.initialTransforms.get(cosmetic.getId());
      if (animation != null) {
         this.applyAnimation(model, animation, cosmetic.getId());
      } else if (initial != null) {
         for (GeoBone bone : model.topLevelBones) {
            this.resetBone(bone, initial);
         }
      }

      float[] fly = this.fly;
      if (fly != null && fly[0] > 0.001F) {
         float flight = fly[0] * fly[0] * (3.0F - 2.0F * fly[0]);
         this.flap(cosmetic, model, fly, flight);
      }

      for (GeoBone bone : model.topLevelBones) {
         this.renderBone(bone, matrices, consumer, light);
      }
   }

   public GeoModel modelFor(CosmeticModel cosmetic) {
      GeoModel cached = this.modelCache.get(cosmetic.getId());
      if (cached != null) {
         return cached;
      } else if (cosmetic.getRawModelJson() == null) {
         return null;
      } else {
         GeoModel model = GeoModelParser.parse(cosmetic.getRawModelJson());
         if (model == null) {
            return null;
         } else {
            this.modelCache.put(cosmetic.getId(), model);
            Map<String, float[]> transforms = new HashMap<>();

            for (GeoBone bone : model.topLevelBones) {
               this.saveTransforms(bone, transforms);
            }

            this.initialTransforms.put(cosmetic.getId(), transforms);
            return model;
         }
      }
   }

   private float attach(CosmeticModel cosmetic, PlayerEntityModel playerModel, MatrixStack matrices) {
      if (playerModel == null) {
         return 0.0F;
      } else {
         return switch (cosmetic.getPosition()) {
            case HEAD -> {
               this.attachTo(playerModel.head, matrices);
               yield cosmetic.isLegacy() ? 0.5F : 0.0F;
            }
            case ABOVE_HEAD -> 0.75F;
            case BODY -> {
               this.attachTo(playerModel.body, matrices);
               yield -0.3F;
            }
            case RIGHT_ARM -> {
               this.attachTo(playerModel.rightArm, matrices);
               yield -0.25F;
            }
            case LEFT_ARM -> {
               this.attachTo(playerModel.leftArm, matrices);
               yield -0.25F;
            }
            case RIGHT_LEG -> {
               this.attachTo(playerModel.rightLeg, matrices);
               yield -0.35F;
            }
            case LEFT_LEG -> {
               this.attachTo(playerModel.leftLeg, matrices);
               yield -0.35F;
            }
            default -> 0.0F;
         };
      }
   }

   private void overArmor(ModelPosition position, MatrixStack matrices, boolean helmet, boolean chest, boolean legs) {
      switch (position) {
         case HEAD:
            if (helmet) {
               this.growAround(matrices, 0.0F, -4.0F, 0.0F, 1.25F);
            }
            break;
         case ABOVE_HEAD:
            if (helmet) {
               matrices.translate(0.0F, -0.09375F, 0.0F);
            }
            break;
         case BODY:
            if (chest) {
               matrices.translate(0.0F, 0.0F, 0.078125F);
               this.growAround(matrices, 0.0F, 6.0F, 0.0F, 1.06F);
            }
            break;
         case RIGHT_ARM:
         case LEFT_ARM:
            if (chest) {
               this.growAround(matrices, 0.0F, 4.0F, 0.0F, 1.2750001F);
            }
            break;
         case RIGHT_LEG:
         case LEFT_LEG:
            if (legs) {
               this.growAround(matrices, 0.0F, 6.0F, 0.0F, 1.15F);
            }
      }
   }

   private void growAround(MatrixStack matrices, float cx, float cy, float cz, float scale) {
      matrices.translate(cx / 16.0F, cy / 16.0F, cz / 16.0F);
      matrices.scale(scale, scale, scale);
      matrices.translate(-cx / 16.0F, -cy / 16.0F, -cz / 16.0F);
   }

   private void attachTo(ModelPart part, MatrixStack matrices) {
      matrices.translate(part.originX * 0.0625F, part.originY * 0.0625F, part.originZ * 0.0625F);
      if (part.roll != 0.0F) {
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(part.roll * (180.0F / (float)Math.PI)));
      }

      if (part.yaw != 0.0F) {
         matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(part.yaw * (180.0F / (float)Math.PI)));
      }

      if (part.pitch != 0.0F) {
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(part.pitch * (180.0F / (float)Math.PI)));
      }
   }

   private void saveTransforms(GeoBone bone, Map<String, float[]> transforms) {
      transforms.put(
         bone.name,
         new float[]{
            bone.getRotationX(),
            bone.getRotationY(),
            bone.getRotationZ(),
            bone.getPositionX(),
            bone.getPositionY(),
            bone.getPositionZ(),
            bone.getScaleX(),
            bone.getScaleY(),
            bone.getScaleZ()
         }
      );

      for (GeoBone child : bone.childBones) {
         this.saveTransforms(child, transforms);
      }
   }

   private void renderBone(GeoBone bone, MatrixStack matrices, VertexConsumer consumer, int light) {
      if (!bone.isHidden) {
         matrices.push();
         GeckoRenderHelper.translate(bone, matrices);
         GeckoRenderHelper.moveToPivot(bone, matrices);
         GeckoRenderHelper.rotate(bone, matrices);
         GeckoRenderHelper.scale(bone, matrices);
         GeckoRenderHelper.moveBackFromPivot(bone, matrices);

         for (GeoCube cube : bone.childCubes) {
            this.renderCube(cube, matrices, consumer, light);
         }

         for (GeoBone child : bone.childBones) {
            this.renderBone(child, matrices, consumer, light);
         }

         matrices.pop();
      }
   }

   private void renderCube(GeoCube cube, MatrixStack matrices, VertexConsumer consumer, int light) {
      matrices.push();
      GeckoRenderHelper.moveToPivot(cube, matrices);
      GeckoRenderHelper.rotate(cube, matrices);
      GeckoRenderHelper.moveBackFromPivot(cube, matrices);
      Matrix4f position = matrices.peek().getPositionMatrix();
      Matrix3f normalMatrix = matrices.peek().getNormalMatrix();

      for (GeoQuad quad : cube.quads) {
         if (quad != null) {
            Vector3f normal = new Vector3f(quad.normal.getX(), quad.normal.getY(), quad.normal.getZ());
            normalMatrix.transform(normal);
            float nx = normal.x();
            float ny = normal.y();
            float nz = normal.z();
            if ((cube.size.getY() == 0.0F || cube.size.getZ() == 0.0F) && nx < 0.0F) {
               nx = -nx;
            }

            if ((cube.size.getX() == 0.0F || cube.size.getZ() == 0.0F) && ny < 0.0F) {
               ny = -ny;
            }

            if ((cube.size.getX() == 0.0F || cube.size.getY() == 0.0F) && nz < 0.0F) {
               nz = -nz;
            }

            for (GeoVertex vertex : quad.vertices) {
               consumer.vertex(position, vertex.position.getX(), vertex.position.getY(), vertex.position.getZ())
                  .color(1.0F, 1.0F, 1.0F, 1.0F)
                  .texture(vertex.textureU, vertex.textureV)
                  .overlay(OverlayTexture.DEFAULT_UV)
                  .light(light)
                  .normal(nx, ny, nz);
            }
         }
      }

      matrices.pop();
   }

   private CosmeticModelRenderer.AnimationData flightAnimationFor(CosmeticModel cosmetic) {
      int id = cosmetic.getId();
      CosmeticModelRenderer.AnimationData cached = this.flightAnimationCache.get(id);
      if (cached == null && !this.noFlightAnimation.contains(id)) {
         JsonObject json = cosmetic.getAnimationJson();
         CosmeticModelRenderer.AnimationData data = null;
         if (json != null && json.has("animations")) {
            JsonObject animations = json.getAsJsonObject("animations");

            for (Entry<String, JsonElement> entry : animations.entrySet()) {
               String name = entry.getKey().toLowerCase(Locale.ROOT);
               if (entry.getValue().isJsonObject() && name.substring(name.lastIndexOf(46) + 1).equals("elytra")) {
                  JsonObject wrap = new JsonObject();
                  JsonObject one = new JsonObject();
                  one.add(entry.getKey(), entry.getValue());
                  wrap.add("animations", one);
                  data = this.parseAnimation(wrap);
                  break;
               }
            }
         }

         if (data == null) {
            this.noFlightAnimation.add(id);
         } else {
            this.flightAnimationCache.put(id, data);
         }

         return data;
      } else {
         return cached;
      }
   }

   private void snapshot(GeoBone bone, Map<GeoBone, float[]> into) {
      into.put(
         bone,
         new float[]{
            bone.getRotationX(),
            bone.getRotationY(),
            bone.getRotationZ(),
            bone.getPositionX(),
            bone.getPositionY(),
            bone.getPositionZ(),
            bone.getScaleX(),
            bone.getScaleY(),
            bone.getScaleZ()
         }
      );

      for (GeoBone child : bone.childBones) {
         this.snapshot(child, into);
      }
   }

   private void blend(GeoBone bone, float[] from, float t) {
      bone.setRotationX(from[0] + (bone.getRotationX() - from[0]) * t);
      bone.setRotationY(from[1] + (bone.getRotationY() - from[1]) * t);
      bone.setRotationZ(from[2] + (bone.getRotationZ() - from[2]) * t);
      bone.setPositionX(from[3] + (bone.getPositionX() - from[3]) * t);
      bone.setPositionY(from[4] + (bone.getPositionY() - from[4]) * t);
      bone.setPositionZ(from[5] + (bone.getPositionZ() - from[5]) * t);
      bone.setScaleX(from[6] + (bone.getScaleX() - from[6]) * t);
      bone.setScaleY(from[7] + (bone.getScaleY() - from[7]) * t);
      bone.setScaleZ(from[8] + (bone.getScaleZ() - from[8]) * t);
   }

   private void flap(CosmeticModel cosmetic, GeoModel model, float[] fly, float flight) {
      List<CosmeticModelRenderer.Wing> wings = this.wingCache.computeIfAbsent(cosmetic.getId(), id -> findWings(model));
      if (!wings.isEmpty()) {
         float phase = fly[1];
         float amp = fly[2];
         float dive = fly[3];
         float rad = (float) (Math.PI / 180.0);

         for (CosmeticModelRenderer.Wing wing : wings) {
            float beat = WingFlight.stroke(phase);
            float shoulder = (24.0F * amp * beat - 18.0F * dive) * rad * flight;
            wing.root().setRotationY(wing.root().getRotationY() + wing.side() * shoulder);

            for (int i = 0; i < wing.chain().size(); i++) {
               GeoBone bone = wing.chain().get(i);
               int d = wing.depth().get(i);
               float lag = WingFlight.stroke(phase - 0.06F * d);
               float bend = (7.0F * amp * lag - 9.0F * WingFlight.fold(phase - 0.04F * d) * amp) * rad * flight / d;
               bone.setRotationY(bone.getRotationY() + wing.side() * bend);
            }
         }
      }
   }

   private static List<CosmeticModelRenderer.Wing> findWings(GeoModel model) {
      List<GeoBone> level = new ArrayList<>(model.topLevelBones);

      for (int depth = 0; depth < 5 && !level.isEmpty(); depth++) {
         List<CosmeticModelRenderer.Wing> found = new ArrayList<>();
         List<GeoBone> next = new ArrayList<>();
         boolean pos = false;
         boolean neg = false;

         for (GeoBone bone : level) {
            float avg = averageX(bone);
            if (Math.abs(avg) > 0.75F) {
               float side = Math.signum(avg);
               List<GeoBone> chain = new ArrayList<>();
               List<Integer> depths = new ArrayList<>();
               collect(bone, 1, chain, depths);
               found.add(new CosmeticModelRenderer.Wing(bone, side, chain, depths));
               if (side > 0.0F) {
                  pos = true;
               } else {
                  neg = true;
               }
            } else {
               next.addAll(bone.childBones);
            }
         }

         if (pos && neg) {
            return found;
         }

         level = next;
      }

      return List.of();
   }

   private static void collect(GeoBone bone, int depth, List<GeoBone> chain, List<Integer> depths) {
      for (GeoBone child : bone.childBones) {
         chain.add(child);
         depths.add(depth);
         collect(child, depth + 1, chain, depths);
      }
   }

   private static float averageX(GeoBone bone) {
      float[] sum = new float[2];
      sumX(bone, sum);
      return sum[1] == 0.0F ? 0.0F : sum[0] / sum[1];
   }

   private static void sumX(GeoBone bone, float[] sum) {
      sum[0] += bone.getPivotX();
      sum[1]++;

      for (GeoBone child : bone.childBones) {
         sumX(child, sum);
      }
   }

   private CosmeticModelRenderer.AnimationData animationFor(CosmeticModel cosmetic) {
      int id = cosmetic.getId();
      CosmeticModelRenderer.AnimationData cached = this.animationCache.get(id);
      if (cached != null) {
         return cached;
      } else if (this.noAnimation.contains(id)) {
         return null;
      } else {
         JsonObject json = cosmetic.getAnimationJson();
         CosmeticModelRenderer.AnimationData data = json == null ? null : this.parseAnimation(json);
         if (data == null) {
            this.noAnimation.add(id);
            return null;
         } else {
            this.animationCache.put(id, data);
            return data;
         }
      }
   }

   private CosmeticModelRenderer.AnimationData parseAnimation(JsonObject json) {
      if (!json.has("animations")) {
         return null;
      } else {
         JsonObject animations = json.getAsJsonObject("animations");
         JsonObject animation = pickAnimation(animations);
         if (animation == null) {
            return null;
         } else {
            CosmeticModelRenderer.AnimationData data = new CosmeticModelRenderer.AnimationData();
            data.loop = animation.has("loop") && animation.get("loop").getAsBoolean();
            data.length = animation.has("animation_length") ? animation.get("animation_length").getAsFloat() : 1.0F;
            if (animation.has("bones")) {
               for (Entry<String, JsonElement> entry : animation.getAsJsonObject("bones").entrySet()) {
                  JsonObject boneJson = entry.getValue().getAsJsonObject();
                  CosmeticModelRenderer.BoneAnimation bone = new CosmeticModelRenderer.BoneAnimation();
                  if (boneJson.has("rotation")) {
                     bone.rotation = this.parseKeyframes(boneJson.get("rotation"));
                  }

                  if (boneJson.has("position")) {
                     bone.position = this.parseKeyframes(boneJson.get("position"));
                  }

                  if (boneJson.has("scale")) {
                     bone.scale = this.parseKeyframes(boneJson.get("scale"));
                  }

                  data.bones.put(entry.getKey(), bone);
               }
            }

            return data;
         }
      }
   }

   private static JsonObject pickAnimation(JsonObject animations) {
      JsonObject fallback = null;

      for (Entry<String, JsonElement> entry : animations.entrySet()) {
         if (entry.getValue().isJsonObject()) {
            String name = entry.getKey().toLowerCase(Locale.ROOT);
            String last = name.substring(name.lastIndexOf(46) + 1);
            if (last.equals("idle") || last.equals("main")) {
               return entry.getValue().getAsJsonObject();
            }

            if (fallback == null
               && !name.contains("gui")
               && !name.contains("elytra")
               && !name.contains("sneak")
               && !name.contains("water")
               && !name.contains("swim")
               && !name.contains("moving")
               && !name.contains("walk")
               && !name.contains("run")) {
               fallback = entry.getValue().getAsJsonObject();
            }
         }
      }

      if (fallback != null) {
         return fallback;
      } else {
         for (Entry<String, JsonElement> entryx : animations.entrySet()) {
            if (entryx.getValue().isJsonObject() && !entryx.getKey().toLowerCase(Locale.ROOT).contains("gui")) {
               return entryx.getValue().getAsJsonObject();
            }
         }

         return null;
      }
   }

   private Map<Float, float[]> parseKeyframes(JsonElement element) {
      Map<Float, float[]> frames = new HashMap<>();
      if (!element.isJsonObject()) {
         return frames;
      } else {
         for (Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            try {
               float time = Float.parseFloat(entry.getKey());
               JsonElement value = entry.getValue();
               float[] vector = new float[3];
               JsonArray array = null;
               if (value.isJsonObject() && value.getAsJsonObject().has("vector")) {
                  array = value.getAsJsonObject().getAsJsonArray("vector");
               } else if (value.isJsonArray()) {
                  array = value.getAsJsonArray();
               }

               if (array != null && array.size() >= 3) {
                  vector[0] = array.get(0).getAsFloat();
                  vector[1] = array.get(1).getAsFloat();
                  vector[2] = array.get(2).getAsFloat();
               }

               frames.put(time, vector);
            } catch (Exception var9) {
            }
         }

         return frames;
      }
   }

   private void applyAnimation(GeoModel model, CosmeticModelRenderer.AnimationData data, int id) {
      Map<String, float[]> initial = this.initialTransforms.get(id);
      if (initial != null) {
         long start = this.animationStart.computeIfAbsent(id, key -> System.currentTimeMillis());
         float elapsed = (float)(System.currentTimeMillis() - start) / 1000.0F;
         float time = data.loop && data.length > 0.0F ? elapsed % data.length : Math.min(elapsed, data.length);

         for (GeoBone bone : model.topLevelBones) {
            this.resetBone(bone, initial);
         }

         for (Entry<String, CosmeticModelRenderer.BoneAnimation> entry : data.bones.entrySet()) {
            GeoBone bone = model.getBone(entry.getKey()).orElse(null);
            if (bone != null) {
               float[] base = initial.getOrDefault(entry.getKey(), new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F});
               CosmeticModelRenderer.BoneAnimation animation = entry.getValue();
               if (!animation.rotation.isEmpty()) {
                  float[] rotation = this.interpolate(animation.rotation, time);
                  bone.setRotationX(base[0] + (float)Math.toRadians(-rotation[0]));
                  bone.setRotationY(base[1] + (float)Math.toRadians(-rotation[1]));
                  bone.setRotationZ(base[2] + (float)Math.toRadians(rotation[2]));
               }

               if (!animation.position.isEmpty()) {
                  float[] position = this.interpolate(animation.position, time);
                  bone.setPositionX(base[3] + position[0]);
                  bone.setPositionY(base[4] + position[1]);
                  bone.setPositionZ(base[5] + position[2]);
               }

               if (!animation.scale.isEmpty()) {
                  float[] scale = this.interpolate(animation.scale, time);
                  bone.setScaleX(base[6] * scale[0]);
                  bone.setScaleY(base[7] * scale[1]);
                  bone.setScaleZ(base[8] * scale[2]);
               }
            }
         }
      }
   }

   private void resetBone(GeoBone bone, Map<String, float[]> initial) {
      float[] base = initial.get(bone.name);
      if (base != null) {
         bone.setRotationX(base[0]);
         bone.setRotationY(base[1]);
         bone.setRotationZ(base[2]);
         bone.setPositionX(base[3]);
         bone.setPositionY(base[4]);
         bone.setPositionZ(base[5]);
         bone.setScaleX(base[6]);
         bone.setScaleY(base[7]);
         bone.setScaleZ(base[8]);
      }

      for (GeoBone child : bone.childBones) {
         this.resetBone(child, initial);
      }
   }

   private float[] interpolate(Map<Float, float[]> frames, float time) {
      Float before = null;
      Float after = null;
      float[] beforeValue = null;
      float[] afterValue = null;

      for (Entry<Float, float[]> entry : frames.entrySet()) {
         float key = entry.getKey();
         if (key <= time && (before == null || key > before)) {
            before = key;
            beforeValue = entry.getValue();
         }

         if (key >= time && (after == null || key < after)) {
            after = key;
            afterValue = entry.getValue();
         }
      }

      if (beforeValue == null && afterValue == null) {
         return new float[]{0.0F, 0.0F, 0.0F};
      } else if (beforeValue == null) {
         return afterValue;
      } else if (afterValue != null && !before.equals(after)) {
         float t = (time - before) / (after - before);
         return new float[]{
            beforeValue[0] + t * (afterValue[0] - beforeValue[0]),
            beforeValue[1] + t * (afterValue[1] - beforeValue[1]),
            beforeValue[2] + t * (afterValue[2] - beforeValue[2])
         };
      } else {
         return beforeValue;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class AnimationData {
      private boolean loop;
      private float length;
      private final Map<String, CosmeticModelRenderer.BoneAnimation> bones = new HashMap<>();
   }

   @Environment(EnvType.CLIENT)
   private static final class BoneAnimation {
      private Map<Float, float[]> rotation = new HashMap<>();
      private Map<Float, float[]> position = new HashMap<>();
      private Map<Float, float[]> scale = new HashMap<>();
   }

   private record Wing(GeoBone root, float side, List<GeoBone> chain, List<Integer> depth) {
   }
}
