package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ChatScreen;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.utils.math.Keyboard;

@Environment(EnvType.CLIENT)
public class KeyBinds implements element {
   private static final String ICON_HOTKEYS = "\uea06";
   private final HudPanel panel = new HudPanel();
   private final Map<Module, HudPanel.Row> rows = new IdentityHashMap<>();
   private final HudPanel.Row placeholder = new HudPanel.Row();
   private final List<HudPanel.Row> ordered = new ArrayList<>();

   @Override
   public void onRender(DragSetting dragSetting, InterFace interFace) {
      boolean chat = mc.currentScreen instanceof ChatScreen;
      boolean alwaysShow = interFace.alwaysShow.getValue();
      this.rows.values().forEach(rowx -> rowx.active = false);
      boolean anyBind = false;

      for (Module module : Client.get().moduleManager().values()) {
         if (isVisible(module, alwaysShow)) {
            HudPanel.Row row = this.rows.computeIfAbsent(module, key -> new HudPanel.Row());
            row.active = true;
            row.name = module.getBigName();
            row.value = Keyboard.displayName(module.getKey());
            anyBind = true;
         }
      }

      this.placeholder.active = !anyBind && (alwaysShow || chat);
      this.placeholder.name = "Example";
      this.placeholder.value = "NONE";
      this.ordered.clear();
      this.ordered.add(this.placeholder);
      List<HudPanel.Row> live = new ArrayList<>(this.rows.values());
      live.sort(Comparator.comparing(rowx -> rowx.name, String.CASE_INSENSITIVE_ORDER));
      this.ordered.addAll(live);
      this.panel.render(dragSetting, interFace, "\uea06", this.ordered, null);
      this.rows.entrySet().removeIf(entry -> !entry.getValue().active && entry.getValue().animation.get() <= 0.01F);
   }

   private static boolean isVisible(Module module, boolean alwaysShow) {
      return module.getKey() > 0 && !module.getName().equalsIgnoreCase("ClickGui") && (module.isEnabled() || alwaysShow);
   }
}
