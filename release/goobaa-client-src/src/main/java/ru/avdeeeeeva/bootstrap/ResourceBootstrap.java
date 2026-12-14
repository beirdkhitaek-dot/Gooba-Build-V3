package ru.avdeeeeeva.bootstrap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public final class ResourceBootstrap implements ModInitializer, ClientModInitializer {
   public void onInitialize() {
   }

   public void onInitializeClient() {
      FabricLoader.getInstance()
         .getModContainer("white")
         .ifPresent(
            mod -> ResourceManagerHelper.registerBuiltinResourcePack(
               Identifier.of("white", "clear_water"), mod, Text.literal("Goobaa Clear Water"), ResourcePackActivationType.NORMAL
            )
         );
   }
}
