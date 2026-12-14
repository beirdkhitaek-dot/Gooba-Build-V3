package ru.avdeeeeeva.cosmetic;

import com.google.gson.JsonObject;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class CosmeticModel {
   private final String name;
   private final int id;
   private final String rawModelJson;
   private final Identifier textureId;
   private ModelPosition position = ModelPosition.BODY;
   private float scale = 1.0F;
   private float x;
   private float y;
   private float z;
   private float yaw;
   private float pitch;
   private float roll;
   private float previewScale = 1.0F;
   private float previewY;
   private JsonObject animationJson;
   private boolean legacy;

   public CosmeticModel(String name, int id, String rawModelJson, Identifier textureId) {
      this.name = name;
      this.id = id;
      this.rawModelJson = rawModelJson;
      this.textureId = textureId;
   }

   public static CosmeticModel fromJson(JsonObject json, int id, Identifier texture) {
      if (json.has("name") && json.has("model")) {
         CosmeticModel model = new CosmeticModel(json.get("name").getAsString(), id, json.getAsJsonObject("model").toString(), texture);
         if (json.has("pos")) {
            model.position = ModelPosition.getById(json.get("pos").getAsInt());
         }

         if (json.has("scale")) {
            model.scale = json.get("scale").getAsFloat();
         }

         if (json.has("x")) {
            model.x = json.get("x").getAsFloat();
         }

         if (json.has("y")) {
            model.y = json.get("y").getAsFloat();
         }

         if (json.has("z")) {
            model.z = json.get("z").getAsFloat();
         }

         if (json.has("yaw")) {
            model.yaw = json.get("yaw").getAsFloat();
         }

         if (json.has("pitch")) {
            model.pitch = json.get("pitch").getAsFloat();
         }

         if (json.has("roll")) {
            model.roll = json.get("roll").getAsFloat();
         }

         if (json.has("previewScale")) {
            model.previewScale = json.get("previewScale").getAsFloat();
         }

         if (json.has("previewY")) {
            model.previewY = json.get("previewY").getAsFloat();
         }

         if (json.has("animation") && json.get("animation").isJsonObject()) {
            model.animationJson = json.getAsJsonObject("animation");
         }

         model.legacy = !json.has("version");
         return model;
      } else {
         return null;
      }
   }

   public String getName() {
      return this.name;
   }

   public int getId() {
      return this.id;
   }

   public String getRawModelJson() {
      return this.rawModelJson;
   }

   public Identifier getTextureId() {
      return this.textureId;
   }

   public ModelPosition getPosition() {
      return this.position;
   }

   public float getScale() {
      return this.scale;
   }

   public float getX() {
      return this.x;
   }

   public float getY() {
      return this.y;
   }

   public float getZ() {
      return this.z;
   }

   public float getYaw() {
      return this.yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public float getRoll() {
      return this.roll;
   }

   public float getPreviewScale() {
      return this.previewScale;
   }

   public float getPreviewY() {
      return this.previewY;
   }

   public JsonObject getAnimationJson() {
      return this.animationJson;
   }

   public boolean isLegacy() {
      return this.legacy;
   }
}
