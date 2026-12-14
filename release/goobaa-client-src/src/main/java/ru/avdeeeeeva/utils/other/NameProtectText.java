package ru.avdeeeeeva.utils.other;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.text.MutableText;
import net.minecraft.text.StringVisitable;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.module.impl.utils.NameProtect;

@Environment(EnvType.CLIENT)
public final class NameProtectText {
   private static volatile NameProtectText.Index cache = NameProtectText.Index.EMPTY;
   private static long cacheTime;
   private static final Map<String, String> RESULTS = new HashMap<>();

   private NameProtectText() {
   }

   private static char fold(char c) {
      return Character.toLowerCase(Character.toUpperCase(c));
   }

   private static NameProtectText.Index index() {
      Client client = Client.get();
      if (client != null && client.moduleManager() != null) {
         NameProtect protect = client.moduleManager().get(NameProtect.class);
         if (protect != null && protect.isEnabled()) {
            long now = System.currentTimeMillis();
            if (now - cacheTime > 500L) {
               cacheTime = now;
               cache = new NameProtectText.Index(protect.replacements());
               RESULTS.clear();
            }

            return cache;
         } else {
            return NameProtectText.Index.EMPTY;
         }
      } else {
         return NameProtectText.Index.EMPTY;
      }
   }

   public static boolean active() {
      return !index().pairs.isEmpty();
   }

   private static String[] matchAt(String s, int i, NameProtectText.Index index) {
      List<String[]> bucket = index.byFirst.get(fold(s.charAt(i)));
      if (bucket == null) {
         return null;
      } else {
         for (String[] pair : bucket) {
            String name = pair[0];
            if (s.regionMatches(true, i, name, 0, name.length())) {
               return pair;
            }
         }

         return null;
      }
   }

   private static boolean containsAny(String s, NameProtectText.Index index) {
      for (int i = 0; i < s.length(); i++) {
         if (matchAt(s, i, index) != null) {
            return true;
         }
      }

      return false;
   }

   public static String protect(String text) {
      if (text != null && !text.isEmpty()) {
         NameProtectText.Index index = index();
         if (index.pairs.isEmpty()) {
            return text;
         } else if (!RenderSystem.isOnRenderThread()) {
            return protectUncached(text, index);
         } else {
            String done = RESULTS.get(text);
            if (done == null) {
               done = protectUncached(text, index);
               if (RESULTS.size() > 4096) {
                  RESULTS.clear();
               }

               RESULTS.put(text, done);
            }

            return done;
         }
      } else {
         return text;
      }
   }

   private static String protectUncached(String text, NameProtectText.Index index) {
      if (!containsAny(text, index)) {
         return text;
      } else {
         StringBuilder out = new StringBuilder(text.length());
         int i = 0;

         while (i < text.length()) {
            String[] pair = matchAt(text, i, index);
            if (pair != null) {
               out.append(pair[1]);
               i += pair[0].length();
            } else {
               out.append(text.charAt(i++));
            }
         }

         return out.toString();
      }
   }

   public static boolean needsProtect(StringVisitable visitable) {
      if (visitable == null) {
         return false;
      } else {
         NameProtectText.Index index = index();
         return index.pairs.isEmpty() ? false : containsAny(visitable.getString(), index);
      }
   }

   public static StringVisitable protect(StringVisitable visitable) {
      if (visitable == null) {
         return null;
      } else {
         NameProtectText.Index index = index();
         if (index.pairs.isEmpty()) {
            return visitable;
         } else {
            String s = visitable.getString();
            if (!containsAny(s, index)) {
               return visitable;
            } else {
               List<Style> styles = new ArrayList<>(s.length());
               visitable.visit((stylex, part) -> {
                  for (int k = 0; k < part.length(); k++) {
                     styles.add(stylex);
                  }

                  return Optional.empty();
               }, Style.EMPTY);
               if (styles.size() != s.length()) {
                  return visitable;
               } else {
                  MutableText out = Text.empty();
                  StringBuilder chunk = new StringBuilder();
                  Style chunkStyle = null;
                  int i = 0;

                  while (i < s.length()) {
                     String[] pair = matchAt(s, i, index);
                     Style style = styles.get(i);
                     String piece;
                     if (pair != null) {
                        piece = pair[1];
                        i += pair[0].length();
                     } else {
                        piece = String.valueOf(s.charAt(i++));
                     }

                     if (chunkStyle != null && !chunkStyle.equals(style)) {
                        out.append(Text.literal(chunk.toString()).setStyle(chunkStyle));
                        chunk.setLength(0);
                     }

                     chunkStyle = style;
                     chunk.append(piece);
                  }

                  if (chunkStyle != null && chunk.length() > 0) {
                     out.append(Text.literal(chunk.toString()).setStyle(chunkStyle));
                  }

                  return out;
               }
            }
         }
      }
   }

   private static final class Index {
      static final NameProtectText.Index EMPTY = new NameProtectText.Index(List.of());
      final List<String[]> pairs;
      final Map<Character, List<String[]>> byFirst = new HashMap<>();

      Index(List<String[]> pairs) {
         this.pairs = pairs;

         for (String[] pair : pairs) {
            if (pair[0] != null && !pair[0].isEmpty()) {
               this.byFirst.computeIfAbsent(NameProtectText.fold(pair[0].charAt(0)), k -> new ArrayList<>()).add(pair);
            }
         }
      }
   }
}
