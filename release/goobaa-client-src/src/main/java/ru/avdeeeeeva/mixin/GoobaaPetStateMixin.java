package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.avdeeeeeva.utils.render.GoobaaPetState;

@Environment(EnvType.CLIENT)
@Mixin({EntityRenderState.class})
public abstract class GoobaaPetStateMixin implements GoobaaPetState {
   @Unique
   private boolean goobaa$pet;

   @Override
   public boolean goobaa$isPet() {
      return this.goobaa$pet;
   }

   @Override
   public void goobaa$setPet(boolean pet) {
      this.goobaa$pet = pet;
   }
}
