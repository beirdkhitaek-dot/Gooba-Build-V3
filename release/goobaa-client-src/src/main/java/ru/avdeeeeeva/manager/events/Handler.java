package ru.avdeeeeeva.manager.events;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;

@Environment(EnvType.CLIENT)
public abstract class Handler {
   public Handler() {
      Client.eventHandler().subscribe(this);
   }
}
