package ru.avdeeeeeva.friend;

import net.fabricmc.loader.api.FabricLoader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;

@Environment(EnvType.CLIENT)
public class FriendManager {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("goobaa").resolve("friends.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final Set<String> friends = new HashSet<>();

   public void init() {
      this.load();
      Client.eventHandler().subscribe(this);
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.load();
   }

   public boolean add(String name) {
      boolean added = this.friends.add(name.toLowerCase());
      if (added) {
         this.save();
      }

      return added;
   }

   public boolean remove(String name) {
      boolean removed = this.friends.remove(name.toLowerCase());
      if (removed) {
         this.save();
      }

      return removed;
   }

   public boolean isFriend(String name) {
      return this.friends.contains(name.toLowerCase());
   }

   public Set<String> getFriends() {
      return Collections.unmodifiableSet(this.friends);
   }

   private void save() {
      JsonArray arr = new JsonArray();
      this.friends.forEach(arr::add);

      try {
         Files.createDirectories(FILE.getParent());

         try (Writer w = new OutputStreamWriter(new FileOutputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(arr, w);
         }
      } catch (IOException var7) {
      }
   }

   private void load() {
      if (Files.exists(FILE)) {
         try (Reader r = new InputStreamReader(new FileInputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            JsonArray arr = JsonParser.parseReader(r).getAsJsonArray();
            this.friends.clear();
            arr.forEach(el -> this.friends.add(el.getAsString().toLowerCase()));
         } catch (IOException var6) {
         }
      }
   }
}
