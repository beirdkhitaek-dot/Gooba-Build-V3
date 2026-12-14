package ru.avdeeeeeva.bootstrap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.api.ModInitializer;

@Environment(EnvType.CLIENT)
public final class RuntimeBootstrap implements ModInitializer, ClientModInitializer {
   public void onInitialize() {
   }

   public void onInitializeClient() {
   }
}
