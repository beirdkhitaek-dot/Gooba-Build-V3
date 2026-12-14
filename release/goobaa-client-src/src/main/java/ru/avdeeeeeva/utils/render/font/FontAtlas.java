package ru.avdeeeeeva.utils.render.font;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public class FontAtlas {
   private static final Logger LOGGER = LoggerFactory.getLogger("client/Font");
   private final Identifier jsonId;
   private final Identifier textureId;
   private final Map<Integer, Glyph> glyphs;
   private float atlasWidth = 512.0F;
   private float atlasHeight = 512.0F;
   private float fontSize = 32.0F;
   private float lineHeight = 40.0F;
   private float baselineHeight = 0.95F;
   private float distanceRange = 4.0F;
   private boolean yOriginBottom = false;
   private final AtomicBoolean loaded = new AtomicBoolean(false);
   final Map<String, Float> widthCache = new LinkedHashMap<String, Float>(512, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Float> eldest) {
         return this.size() > 2048;
      }
   };

   public FontAtlas(Identifier jsonId, Identifier textureId) {
      this.jsonId = jsonId;
      this.textureId = textureId;
      this.glyphs = new HashMap<>();
   }

   public void forceLoad() {
      if (!this.loaded.get()) {
         synchronized (this) {
            if (!this.loaded.get()) {
               this.doLoad();
            }
         }
      }
   }

   public void ensureLoaded() {
      if (!this.loaded.get()) {
         synchronized (this) {
            if (!this.loaded.get()) {
               this.doLoad();
            }
         }
      }
   }

   private void doLoad() {
      try {
         Optional<Resource> resourceOpt = MinecraftClient.getInstance().getResourceManager().getResource(this.jsonId);
         if (resourceOpt.isEmpty()) {
            LOGGER.warn("Font JSON not found: {}", this.jsonId);
            this.loaded.set(true);
            return;
         }

         try (
            InputStream is = resourceOpt.get().getInputStream();
            InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
         ) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            this.parseJson(root);
            this.loaded.set(true);
         }
      } catch (Exception var101) {
         LOGGER.error("Failed to load font: {}", this.jsonId, var101);
         this.loaded.set(true);
      }
   }

   private void parseJson(JsonObject root) {
      float emSize = 1.0F;
      if (root.has("atlas")) {
         JsonObject atlas = root.getAsJsonObject("atlas");
         this.atlasWidth = this.getFloat(atlas, "width", 512.0F);
         this.atlasHeight = this.getFloat(atlas, "height", 512.0F);
         this.fontSize = this.getFloat(atlas, "size", 32.0F);
         this.distanceRange = this.getFloat(atlas, "distanceRange", 4.0F);
         if (atlas.has("yOrigin")) {
            String origin = atlas.get("yOrigin").getAsString();
            this.yOriginBottom = origin.equalsIgnoreCase("bottom");
         }
      }

      if (root.has("metrics")) {
         JsonObject metrics = root.getAsJsonObject("metrics");
         emSize = this.getFloat(metrics, "emSize", 1.0F);
         float normalizedLineHeight = this.getFloat(metrics, "lineHeight", 1.2F);
         this.lineHeight = normalizedLineHeight * this.fontSize;
         float descender = this.getFloat(metrics, "descender", 0.0F);
         this.baselineHeight = normalizedLineHeight + descender;
      }

      if (root.has("glyphs")) {
         for (JsonElement elem : root.getAsJsonArray("glyphs")) {
            JsonObject g = elem.getAsJsonObject();
            this.parseMsdfGlyph(g, emSize);
         }
      }
   }

   private void parseMsdfGlyph(JsonObject g, float emSize) {
      int unicode = -1;
      if (g.has("unicode")) {
         unicode = g.get("unicode").getAsInt();
      } else if (g.has("char")) {
         String charStr = g.get("char").getAsString();
         if (!charStr.isEmpty()) {
            unicode = charStr.codePointAt(0);
         }
      } else if (g.has("id")) {
         unicode = g.get("id").getAsInt();
      }

      if (unicode >= 0) {
         float advance = this.getFloat(g, "advance", 0.0F) * this.fontSize;
         if (advance == 0.0F) {
            advance = this.getFloat(g, "xadvance", 0.0F);
         }

         float x = 0.0F;
         float y = 0.0F;
         float w = 0.0F;
         float h = 0.0F;
         float xOffset = 0.0F;
         float yOffset = 0.0F;
         if (g.has("atlasBounds")) {
            JsonObject bounds = g.getAsJsonObject("atlasBounds");
            float left = this.getFloat(bounds, "left", 0.0F);
            float bottom = this.getFloat(bounds, "bottom", 0.0F);
            float right = this.getFloat(bounds, "right", 0.0F);
            float top = this.getFloat(bounds, "top", 0.0F);
            x = left;
            w = right - left;
            h = top - bottom;
            if (this.yOriginBottom) {
               y = this.atlasHeight - top;
            } else {
               y = bottom;
            }
         } else if (g.has("x") && g.has("y") && g.has("width") && g.has("height")) {
            x = this.getFloat(g, "x", 0.0F);
            y = this.getFloat(g, "y", 0.0F);
            w = this.getFloat(g, "width", 0.0F);
            h = this.getFloat(g, "height", 0.0F);
         }

         if (g.has("planeBounds")) {
            JsonObject plane = g.getAsJsonObject("planeBounds");
            float pLeft = this.getFloat(plane, "left", 0.0F);
            float pBottom = this.getFloat(plane, "bottom", 0.0F);
            float pRight = this.getFloat(plane, "right", 0.0F);
            float pTop = this.getFloat(plane, "top", 0.0F);
            xOffset = pLeft * this.fontSize;
            yOffset = (this.baselineHeight - pTop) * this.fontSize;
         } else if (g.has("xoffset") && g.has("yoffset")) {
            xOffset = this.getFloat(g, "xoffset", 0.0F);
            yOffset = this.getFloat(g, "yoffset", 0.0F);
         }

         this.glyphs.put(unicode, new Glyph(unicode, x, y, w, h, xOffset, yOffset, advance, this.atlasWidth, this.atlasHeight));
      }
   }

   private float getFloat(JsonObject obj, String key, float def) {
      return obj.has(key) ? obj.get(key).getAsFloat() : def;
   }

   public Glyph getGlyph(int codePoint) {
      return this.glyphs.get(codePoint);
   }

   public boolean hasGlyph(int codePoint) {
      return this.glyphs.containsKey(codePoint);
   }

   public Identifier getTextureId() {
      return this.textureId;
   }

   public float getFontSize() {
      return this.fontSize;
   }

   public float getLineHeight() {
      return this.lineHeight;
   }

   public float getAtlasWidth() {
      return this.atlasWidth;
   }

   public float getAtlasHeight() {
      return this.atlasHeight;
   }

   public float getDistanceRange() {
      return this.distanceRange;
   }

   public boolean isLoaded() {
      return this.loaded.get();
   }

   public int getGlyphCount() {
      return this.glyphs.size();
   }
}
