package ru.avdeeeeeva.mixin.custommodels;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.avdeeeeeva.utils.render.custommodels.ICustomPlayerModelState;

@Environment(EnvType.CLIENT)
@Mixin({PlayerEntityRenderState.class})
public class PlayerEntityRenderStateCustomModelsMixin implements ICustomPlayerModelState {
   @Unique
   private boolean goobaa$hasCustomModel;
   @Unique
   private String goobaa$customModel = "";
   @Unique
   private String goobaa$emote;
   @Unique
   private float goobaa$emoteTime;
   @Unique
   private String goobaa$emoteFrom;
   @Unique
   private float goobaa$emoteFromTime;
   @Unique
   private float goobaa$emoteBlend = 1.0F;

   @Override
   public boolean goobaa$hasCustomModel() {
      return this.goobaa$hasCustomModel;
   }

   @Override
   public String goobaa$getCustomModel() {
      return this.goobaa$customModel;
   }

   @Override
   public void goobaa$setCustomModel(boolean enabled, String model) {
      this.goobaa$hasCustomModel = enabled;
      this.goobaa$customModel = model == null ? "" : model;
   }

   @Override
   public String goobaa$getEmote() {
      return this.goobaa$emote;
   }

   @Override
   public float goobaa$getEmoteTime() {
      return this.goobaa$emoteTime;
   }

   @Override
   public void goobaa$setEmote(String emote, float time) {
      this.goobaa$emote = emote;
      this.goobaa$emoteTime = time;
   }

   @Override
   public String goobaa$getEmoteFrom() {
      return this.goobaa$emoteFrom;
   }

   @Override
   public float goobaa$getEmoteFromTime() {
      return this.goobaa$emoteFromTime;
   }

   @Override
   public float goobaa$getEmoteBlend() {
      return this.goobaa$emoteBlend;
   }

   @Override
   public void goobaa$setEmoteBlend(String from, float fromTime, float blend) {
      this.goobaa$emoteFrom = from;
      this.goobaa$emoteFromTime = fromTime;
      this.goobaa$emoteBlend = blend;
   }
}
