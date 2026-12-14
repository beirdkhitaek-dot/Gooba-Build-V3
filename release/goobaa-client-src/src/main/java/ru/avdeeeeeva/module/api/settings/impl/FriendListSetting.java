package ru.avdeeeeeva.module.api.settings.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class FriendListSetting extends Setting<List<String>> {
   public FriendListSetting(Module parent, String name) {
      super(parent, name, new ArrayList<>());
   }

   public List<String> friends() {
      List<String> list = new ArrayList<>(Client.get().friendManager().getFriends());
      list.sort(String::compareToIgnoreCase);
      return list;
   }

   public void remove(String name) {
      Client.get().friendManager().remove(name);
   }

   public FriendListSetting setVisible(Supplier<Boolean> value) {
      return (FriendListSetting)super.setVisible(value);
   }
}
