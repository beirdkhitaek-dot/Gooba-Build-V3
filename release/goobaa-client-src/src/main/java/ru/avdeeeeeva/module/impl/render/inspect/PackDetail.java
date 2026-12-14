package ru.avdeeeeeva.module.impl.render.inspect;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Matrix4f;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
final class PackDetail {
   private final Map<String, List<PackDetail.Part>> byBone = new HashMap<>();
   private static final Map<String, PackDetail> LOADED = new HashMap<>();

   private PackDetail() {
   }

   List<PackDetail.Part> parts(String bone) {
      return bone == null ? List.of() : this.byBone.getOrDefault(bone, List.of());
   }

   static synchronized PackDetail of(String key) {
      if (LOADED.containsKey(key)) {
         return LOADED.get(key);
      } else {
         PackDetail d = null;
         String json = "/assets/goobaa/models/knife/pack_" + key + ".json";
         if (PackDetail.class.getResource(json) != null) {
            try (InputStream in = PackDetail.class.getResourceAsStream(json)) {
               JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
               GkmModel model = GkmModel.load("pack_" + key);
               d = new PackDetail();
               int i = 0;

               for (JsonElement e : o.getAsJsonArray("parts")) {
                  JsonObject p = e.getAsJsonObject();
                  float[] m = new float[16];

                  for (int k = 0; k < 16; k++) {
                     m[k] = p.getAsJsonArray("matrix").get(k).getAsFloat();
                  }

                  d.byBone
                     .computeIfAbsent(p.get("bone").getAsString(), b -> new ArrayList<>())
                     .add(new PackDetail.Part(model.parts[i++], new Matrix4f().set(m)));
               }
            } catch (Throwable var14) {
               LoggerFactory.getLogger("Goobaa").warn("Weapon Inspect: couldn't load the detailed {} knife", key, var14);
               d = null;
            }
         }

         LOADED.put(key, d);
         return d;
      }
   }

   static boolean has(String key) {
      return PackDetail.class.getResource("/assets/goobaa/models/knife/pack_" + key + ".json") != null;
   }

   record Part(GkmModel.Part mesh, Matrix4f frame) {
   }
}
