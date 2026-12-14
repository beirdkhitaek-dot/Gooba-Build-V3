package ru.avdeeeeeva.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo.TextureAssetInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.render.Cape;
import ru.avdeeeeeva.module.impl.render.SkinProtect;
import ru.avdeeeeeva.module.impl.utils.FakePlayer;

@Environment(EnvType.CLIENT)
@Mixin({AbstractClientPlayerEntity.class})
public abstract class PlayerListEntryMixin {
   @Unique
   private static final Identifier CAPE_ID = Identifier.of("client", "cape");
   @Unique
   private static final TextureAssetInfo CAPE_ASSET = new TextureAssetInfo(CAPE_ID);

   @Inject(
      method = {"getSkin"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void replaceCape(CallbackInfoReturnable<SkinTextures> cir) {
      AbstractClientPlayerEntity player = (AbstractClientPlayerEntity)(Object)this;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null) {
         FakePlayer fake = FakePlayer.fakePlayer == player ? FakePlayer.getInstance() : null;
         SkinTextures fakeSkin = fake == null ? null : fake.skinFor(player);
         if (fakeSkin != null) {
            cir.setReturnValue(fakeSkin);
            return;
         }

         SkinProtect skinProtect = Client.get().moduleManager().get(SkinProtect.class);
         SkinTextures replacement = skinProtect == null ? null : skinProtect.skinFor(player);
         if (replacement != null) {
            cir.setReturnValue(replacement);
         } else {
            boolean isLocal = player.getUuid().equals(client.player.getUuid());
            boolean isFriend = Client.get().friendManager().isFriend(player.getName().getString());
            if ((isLocal || isFriend) && Cape.shown()) {
               SkinTextures old = (SkinTextures)cir.getReturnValue();
               cir.setReturnValue(new SkinTextures(old.body(), CAPE_ASSET, CAPE_ASSET, old.model(), old.secure()));
            }
         }
      }
   }
}
