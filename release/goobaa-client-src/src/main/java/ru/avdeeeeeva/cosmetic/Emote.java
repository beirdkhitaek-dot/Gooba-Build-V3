package ru.avdeeeeeva.cosmetic;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose;
import ru.avdeeeeeva.utils.render.custommodels.ICustomPlayerModelState;

@Environment(EnvType.CLIENT)
public enum Emote {
   WAVE("Wave", 2.4F, 0.3F, (m, t) -> {
      arm(m.rightArm, -2.7F, 0.0F, 0.3F + MathHelper.sin(t * 9.0F) * 0.35F);
      m.head.roll = MathHelper.sin(t * 4.5F) * 0.08F;
   }),
   SALUTE("Salute", 2.2F, 1.0F, (m, t) -> {
      float up = ease(t, 2.2F);
      arm(m.rightArm, -2.3F * up, 0.0F, -0.65F * up);
      m.head.pitch = -0.08F * up;
   }),
   CLAP("Clap", 2.6F, 0.35F, (m, t) -> {
      float open = 0.25F + Math.abs(MathHelper.sin(t * 7.0F)) * 0.45F;
      arm(m.rightArm, -1.35F, -open, 0.0F);
      arm(m.leftArm, -1.35F, open, 0.0F);
   }),
   CHEER("Cheer", 2.6F, 0.2F, (m, t) -> {
      float bob = MathHelper.sin(t * 8.0F);
      arm(m.rightArm, -3.0F + bob * 0.12F, 0.0F, 0.32F);
      arm(m.leftArm, -3.0F - bob * 0.12F, 0.0F, -0.32F);
      m.head.pitch = -0.25F;
   }),
   BOW("Bow", 2.4F, 1.2F, (m, t) -> {
      float b = ease(t, 2.4F);
      m.body.pitch = 0.6F * b;
      m.body.originY = 3.2F * b;
      m.head.originY = 4.2F * b;
      m.head.pitch = 0.5F * b;
      m.rightArm.originY = 2.0F + 3.2F * b;
      m.leftArm.originY = 2.0F + 3.2F * b;
      arm(m.rightArm, 0.6F * b, 0.0F, 0.0F);
      arm(m.leftArm, 0.6F * b, 0.0F, 0.0F);
      m.rightLeg.originZ = 4.0F * b;
      m.leftLeg.originZ = 4.0F * b;
   }),
   SHRUG("Shrug", 1.8F, 0.9F, (m, t) -> {
      float s = ease(t, 1.8F);
      arm(m.rightArm, -0.5F * s, 0.0F, 0.9F * s);
      arm(m.leftArm, -0.5F * s, 0.0F, -0.9F * s);
      m.head.roll = 0.2F * s;
   }),
   FLEX("Flex", 2.4F, 0.6F, (m, t) -> {
      float pump = MathHelper.sin(t * 6.0F) * 0.12F;
      arm(m.rightArm, -0.35F, 0.0F, 1.55F + pump);
      arm(m.leftArm, -0.35F, 0.0F, -1.55F - pump);
      m.head.yaw = MathHelper.sin(t * 3.0F) * 0.35F;
   }),
   DANCE("Dance", 4.0F, 0.2F, (m, t) -> {
      float beat = MathHelper.sin(t * 6.0F);
      m.body.yaw = beat * 0.3F;
      m.head.yaw = beat * -0.2F;
      arm(m.rightArm, -1.6F + beat * 1.1F, 0.0F, 0.35F);
      arm(m.leftArm, -1.6F - beat * 1.1F, 0.0F, -0.35F);
      m.rightLeg.pitch = beat * 0.3F;
      m.leftLeg.pitch = -beat * 0.3F;
   }),
   ROBOT("Robot", 4.0F, 0.6F, (m, t) -> {
      float step = (float)Math.floor(t * 3.0F);
      float side = step % 2.0F == 0.0F ? 1.0F : -1.0F;
      arm(m.rightArm, side > 0.0F ? -1.57F : -0.2F, 0.0F, 0.0F);
      arm(m.leftArm, side > 0.0F ? -0.2F : -1.57F, 0.0F, 0.0F);
      m.head.yaw = side * 0.5F;
   }),
   FACEPALM("Facepalm", 2.2F, 1.0F, (m, t) -> {
      float s = ease(t, 2.2F);
      arm(m.rightArm, -2.2F * s, 0.0F, -0.5F * s);
      m.head.pitch = 0.4F * s;
   }),
   POINT("Point", 2.0F, 1.0F, (m, t) -> {
      float s = ease(t, 2.0F);
      arm(m.rightArm, -1.57F * s, 0.0F, 0.0F);
      m.head.yaw = -0.15F * s;
   }),
   MARCH("March", 3.6F, 0.25F, (m, t) -> {
      float step = MathHelper.sin(t * 6.0F);
      m.rightLeg.pitch = Math.max(0.0F, step) * -1.1F;
      m.leftLeg.pitch = Math.max(0.0F, -step) * -1.1F;
      arm(m.rightArm, -step * 0.8F, 0.0F, 0.0F);
      arm(m.leftArm, step * 0.8F, 0.0F, 0.0F);
   });

   public static final String NONE = "None";
   private final String title;
   private final float duration;
   private final float iconTime;
   private final Emote.Pose pose;

   private Emote(String title, float duration, float iconTime, Emote.Pose pose) {
      this.title = title;
      this.duration = duration;
      this.iconTime = iconTime;
      this.pose = pose;
   }

   public String title() {
      return this.title;
   }

   public float duration() {
      return this.duration;
   }

   public float iconTime() {
      return this.iconTime;
   }

   public Identifier icon() {
      return Identifier.of("client", "textures/emotes/icons/" + this.title.toLowerCase(Locale.ROOT) + ".png");
   }

   public static Emote byName(String name) {
      for (Emote emote : values()) {
         if (emote.title.equals(name)) {
            return emote;
         }
      }

      return null;
   }

   public static String[] names() {
      Emote[] emotes = values();
      String[] names = new String[emotes.length + 1];
      names[0] = "None";

      for (int i = 0; i < emotes.length; i++) {
         names[i + 1] = emotes[i].title;
      }

      return names;
   }

   public static void hideItems(PlayerEntityRenderState state) {
      state.rightHandItemState.clear();
      state.leftHandItemState.clear();
      state.rightHandItem = ItemStack.EMPTY;
      state.leftHandItem = ItemStack.EMPTY;
      state.rightArmPose = ArmPose.EMPTY;
      state.leftArmPose = ArmPose.EMPTY;
   }

   public static void applyTo(PlayerEntityModel model, PlayerEntityRenderState state) {
      ICustomPlayerModelState custom = (ICustomPlayerModelState)state;
      Emote emote = byName(custom.goobaa$getEmote());
      float blend = custom.goobaa$getEmoteBlend();
      if (blend >= 1.0F) {
         if (emote != null) {
            emote.pose.apply(model, custom.goobaa$getEmoteTime());
         }
      } else {
         ModelPart[] parts = new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
         float[] standing = read(parts);
         Emote from = byName(custom.goobaa$getEmoteFrom());
         if (from != null) {
            from.pose.apply(model, custom.goobaa$getEmoteFromTime());
         }

         float[] start = read(parts);
         write(parts, standing);
         if (emote != null) {
            emote.pose.apply(model, custom.goobaa$getEmoteTime());
         }

         float[] end = read(parts);
         float k = blend * blend * (3.0F - 2.0F * blend);

         for (int i = 0; i < end.length; i++) {
            end[i] = start[i] + (end[i] - start[i]) * k;
         }

         write(parts, end);
      }
   }

   private static float[] read(ModelPart[] parts) {
      float[] values = new float[parts.length * 6];

      for (int i = 0; i < parts.length; i++) {
         ModelPart part = parts[i];
         values[i * 6] = part.pitch;
         values[i * 6 + 1] = part.yaw;
         values[i * 6 + 2] = part.roll;
         values[i * 6 + 3] = part.originX;
         values[i * 6 + 4] = part.originY;
         values[i * 6 + 5] = part.originZ;
      }

      return values;
   }

   private static void write(ModelPart[] parts, float[] values) {
      for (int i = 0; i < parts.length; i++) {
         ModelPart part = parts[i];
         part.pitch = values[i * 6];
         part.yaw = values[i * 6 + 1];
         part.roll = values[i * 6 + 2];
         part.originX = values[i * 6 + 3];
         part.originY = values[i * 6 + 4];
         part.originZ = values[i * 6 + 5];
      }
   }

   private static void arm(ModelPart arm, float pitch, float yaw, float roll) {
      arm.pitch = pitch;
      arm.yaw = yaw;
      arm.roll = roll;
   }

   private static float ease(float t, float duration) {
      return MathHelper.clamp(Math.min(t, duration - t) / 0.35F, 0.0F, 1.0F);
   }

   @FunctionalInterface
   @Environment(EnvType.CLIENT)
   private interface Pose {
      void apply(PlayerEntityModel var1, float var2);
   }
}
