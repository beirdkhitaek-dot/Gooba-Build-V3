package ru.avdeeeeeva;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandles.Lookup;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import ru.avdeeeeeva.command.CommandManager;
import ru.avdeeeeeva.config.ConfigManager;
import ru.avdeeeeeva.friend.FriendManager;
import ru.avdeeeeeva.goobaa.port.GModule;
import ru.avdeeeeeva.manager.GuiManager;
import ru.avdeeeeeva.manager.events.orbit.EventBus;
import ru.avdeeeeeva.manager.rotation.ComponentManager;
import ru.avdeeeeeva.module.api.ModuleManager;
import ru.avdeeeeeva.module.impl.render.Performance;
import ru.avdeeeeeva.utils.other.PlatformUtil;
import ru.avdeeeeeva.rpc.RPC;
import ru.avdeeeeeva.screen.KnifePreviewRenderer;
import ru.avdeeeeeva.screen.Menu;
import ru.avdeeeeeva.utils.render.Render2D;
import ru.avdeeeeeva.utils.render.font.FontInitializer;

@Environment(EnvType.CLIENT)
public class Client implements ClientModInitializer {
   public static Client get;
   private static final EventBus eventHandler = EventBus.threadSafe();
   private ModuleManager moduleManager;
   private Render2D render2D;
   private Menu clickGuiScreen;
   private ComponentManager componentManager;
   private CommandManager commandManager;
   private ConfigManager configManager;
   private FriendManager friendManager;
   private final RPC rpc = new RPC();
   public static String build = "5.0";
   private GuiManager guiManager;

   public static Client get() {
      return get;
   }

   public void start() {
      eventHandler.registerLambdaFactory("", (lookupInMethod, klass) -> (Lookup)lookupInMethod.invoke(null, klass, MethodHandles.lookup()));
      FontInitializer.register();
   }

   public void onInitializeClient() {
      Runtime.getRuntime().addShutdownHook(new Thread(this::unload));
      get = this;
      this.start();
      this.configManager = new ConfigManager();
      this.configManager.setup();
      this.friendManager = new FriendManager();
      this.friendManager.init();
      this.moduleManager = new ModuleManager();
      this.moduleManager.init();
      this.componentManager = new ComponentManager();
      this.componentManager.init();
      this.commandManager = new CommandManager();
      this.commandManager.init();
      this.configManager.init();
      this.guiManager = new GuiManager();
      this.guiManager.init();
      this.render2D = new Render2D();
      this.clickGuiScreen = new Menu();
      Menu.selectedTheme = this.guiManager.getCurrentTheme();
      Menu.preSelectedTheme = this.guiManager.getCurrentTheme();
      SpecialGuiElementRegistry.register(ctx -> new KnifePreviewRenderer(ctx.vertexConsumers()));
      GModule.init();

      try {
         Performance performance = this.moduleManager.get(Performance.class);
         if (performance != null && PlatformUtil.isAndroid() && performance.autoOnAndroid.getValue() && !performance.isEnabled()) {
            performance.setEnabled(true, false);
         }
      } catch (Throwable var2) {
      }
   }

   public void unload() {
      if (this.configManager != null) {
         this.configManager.autoSave();
      }
   }

   public ModuleManager moduleManager() {
      return this.moduleManager;
   }

   public Render2D render2D() {
      return this.render2D;
   }

   public Menu clickGuiScreen() {
      return this.clickGuiScreen;
   }

   public ComponentManager componentManager() {
      return this.componentManager;
   }

   public CommandManager commandManager() {
      return this.commandManager;
   }

   public ConfigManager configManager() {
      return this.configManager;
   }

   public FriendManager friendManager() {
      return this.friendManager;
   }

   public RPC rpc() {
      return this.rpc;
   }

   public GuiManager guiManager() {
      return this.guiManager;
   }

   public static EventBus eventHandler() {
      return eventHandler;
   }
}
