package ru.avdeeeeeva.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.world.ClientWorld.Properties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.avdeeeeeva.module.impl.render.Ambience;

@Environment(EnvType.CLIENT)
@Mixin({Properties.class})
public abstract class AmbienceTimeMixin {
   @ModifyReturnValue(
      method = {"getTimeOfDay"},
      at = {@At("RETURN")}
   )
   private long client$timeOfDay(long original) {
      Ambience ambience = Ambience.getInstance();
      return ambience == null ? original : ambience.getTime(original);
   }
}
