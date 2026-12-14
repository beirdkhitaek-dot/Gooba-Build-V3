package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.avdeeeeeva.utils.render.IItemEntityState;

@Environment(EnvType.CLIENT)
@Mixin({ItemEntityRenderState.class})
public abstract class ItemEntityRenderStateMixin implements IItemEntityState {
   @Unique
   private boolean goobaa$onGround;

   @Override
   public boolean goobaa$isOnGround() {
      return this.goobaa$onGround;
   }

   @Override
   public void goobaa$setOnGround(boolean onGround) {
      this.goobaa$onGround = onGround;
   }
}
