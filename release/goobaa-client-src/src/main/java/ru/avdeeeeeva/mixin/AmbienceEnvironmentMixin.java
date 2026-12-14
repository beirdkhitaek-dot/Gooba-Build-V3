package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.WeightedAttributeList;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.module.impl.render.Ambience;

@Environment(EnvType.CLIENT)
@Mixin({WorldEnvironmentAttributeAccess.class})
public class AmbienceEnvironmentMixin {
   @Inject(
      method = {"getAttributeValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/world/attribute/WeightedAttributeList;)Ljava/lang/Object;"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private <Value> void client$skyColorAt(EnvironmentAttribute<Value> attribute, Vec3d pos, @Nullable WeightedAttributeList pool, CallbackInfoReturnable<Value> cir) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null && ambience.isEnabled() && attribute == EnvironmentAttributes.SKY_COLOR_VISUAL) {
         Integer customColor = this.client$modifiedSkyColor(ambience);
         if (customColor != null) {
            cir.setReturnValue((Value)(Object)ambience.applyNightMode(customColor));
         }
      }
   }

   @Inject(
      method = {"getAttributeValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;)Ljava/lang/Object;"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private <Value> void client$skyColor(EnvironmentAttribute<Value> attribute, CallbackInfoReturnable<Value> cir) {
      Ambience ambience = Ambience.getInstance();
      if (ambience != null && ambience.isEnabled() && attribute == EnvironmentAttributes.SKY_COLOR_VISUAL) {
         Integer customColor = this.client$modifiedSkyColor(ambience);
         if (customColor != null) {
            cir.setReturnValue((Value)(Object)ambience.applyNightMode(customColor));
         }
      }
   }

   @Unique
   private Integer client$modifiedSkyColor(Ambience ambience) {
      if (ambience.skyx.getValue()) {
         return ambience.getCustomSkyColor();
      } else {
         return ambience.useFog.getValue() ? ambience.getActiveFogColor() : null;
      }
   }
}
