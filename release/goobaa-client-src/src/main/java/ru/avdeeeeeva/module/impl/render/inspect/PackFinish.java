package ru.avdeeeeeva.module.impl.render.inspect;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.theme.ThemeColor;

@Environment(EnvType.CLIENT)
final class PackFinish {
   private static final int BLADE = 65507;
   private static final int BLADE_CLASSIC = 16772446;
   private static final Map<String, byte[]> PART_MASKS = new HashMap<>();
   private static final Map<String, List<float[]>> GRIP_RECTS = new HashMap<>();
   private static final Map<String, PackFinish.Source> SOURCES = new HashMap<>();
   private static final Map<String, PackFinish.Slot> SLOTS = new HashMap<>();
   private static final Set<String> MISSING = new HashSet<>();
   private static final Map<String, Boolean> MAPLESS = new HashMap<>();
   private static final String BLADE_ONLY = "_bladeonly";
   private static final String GRIP_ONLY = "_griponly";
   private static final int SCALE = 4;

   static synchronized void partMask(String key, byte[] mask, List<float[]> gripRects) {
      if (mask != null) {
         PART_MASKS.put(key, mask);
      }

      if (gripRects != null) {
         GRIP_RECTS.put(key, new ArrayList<>(gripRects));
      }
   }

   private PackFinish() {
   }

   static synchronized boolean mapless(String dir, String name) {
      return MAPLESS.computeIfAbsent(dir + "/" + name, k -> PackFinish.class.getResource("/assets/goobaa/textures/" + k + "_id.png") == null);
   }

   static Identifier part(String dir, String name, boolean blade, int look, int seed, int grip) {
      return part(dir, name, blade, look, seed, grip, 0);
   }

   static Identifier part(String dir, String name, boolean blade, int look, int seed, int grip, int outline) {
      return blade ? texture(dir, name + "_bladeonly", look, seed, outline) : texture(dir, name + "_griponly", -1, seed, grip);
   }

   private static boolean outlinePixel(PackFinish.Source src, int i, int grip) {
      return grip != 0 && src.grip == null && src.blade[i] && luminance(src.argb[i]) < 0.28F;
   }

   static synchronized Identifier texture(String dir, String name, int look, int seed, int grip) {
      String key = dir + "/" + name;
      boolean finish = look >= 32;
      if ((finish || grip != 0) && !MISSING.contains(key)) {
         int lookUsed = finish ? look : -1;
         PackFinish.Slot slot = SLOTS.computeIfAbsent(key, k -> new PackFinish.Slot());
         int inlayColour = grip != 0 && PackKnife.themedGrip(name) ? ThemeColor.getHudColor() | 0xFF000000 : 0;
         long wanted = (long)Objects.hash(lookUsed, grip, inlayColour, CsgoKnifeMesh.customColour) << 32 | seed & 4294967295L;
         if (slot.ready != null) {
            PackFinish.Source src = SOURCES.get(key);
            if (slot.texture == null) {
               slot.texture = new NativeImageBackedTexture(() -> "goobaa_" + dir + "_finish_" + name, new NativeImage(src.width * 4, src.height * 4, false));
               slot.id = Identifier.of("goobaa", "textures/" + dir + "/finish_" + name);
               MinecraftClient.getInstance().getTextureManager().registerTexture(slot.id, slot.texture);
            }

            NativeImage image = slot.texture.getImage();
            if (image != null) {
               int[] px = slot.ready;
               int ow = src.width * 4;
               int oh = src.height * 4;

               for (int y = 0; y < oh; y++) {
                  for (int x = 0; x < ow; x++) {
                     image.setColorArgb(x, y, px[y * ow + x]);
                  }
               }

               slot.texture.upload();
               slot.shown = slot.readyKey;
            }

            slot.ready = null;
         }

         if (wanted != slot.shown && wanted != slot.requested && !slot.busy) {
            slot.requested = wanted;
            slot.busy = true;
            int[] jobColour = CsgoKnifeMesh.colourNow();
            CompletableFuture.runAsync(
               () -> {
                  CsgoKnifeMesh.JOB_COLOUR.set(jobColour);

                  try {
                     PackFinish.Source srcx = source(key);
                     if (srcx == null) {
                        synchronized (PackFinish.class) {
                           if (slot.requested == wanted) {
                              slot.requested = Long.MIN_VALUE;
                           }
                        }
                     } else {
                        List<float[]> rects;
                        synchronized (PackFinish.class) {
                           rects = srcx.grip != null ? GRIP_RECTS.get(key) : null;
                        }

                        int[] px;
                        try {
                           px = upscale(
                              srcx, paint(srcx, lookUsed, seed, grip), lookUsed, seed, grip, key.startsWith("df/silencefd") && key.endsWith("_griponly")
                           );
                           if (rects != null && inlayColour != 0) {
                              inlay(srcx, px, rects, inlayColour);
                           }
                        } catch (RuntimeException var39) {
                           LoggerFactory.getLogger("Goobaa").warn("Weapon Inspect: couldn't paint the {} finish", key, var39);
                           synchronized (PackFinish.class) {
                              MISSING.add(key);
                              return;
                           }
                        }

                        synchronized (PackFinish.class) {
                           slot.ready = px;
                           slot.readyKey = wanted;
                        }
                     }
                  } finally {
                     CsgoKnifeMesh.JOB_COLOUR.remove();
                     synchronized (PackFinish.class) {
                        slot.busy = false;
                        if (slot.requested == wanted) {
                           slot.requested = Long.MIN_VALUE;
                        }
                     }
                  }
               }
            );
         }

         return slot.shown != Long.MIN_VALUE ? slot.id : null;
      } else {
         return null;
      }
   }

   private static PackFinish.Source source(String key) {
      synchronized (PackFinish.class) {
         PackFinish.Source s = SOURCES.get(key);
         if (s != null) {
            return s;
         }
      }

      int only = key.endsWith("_bladeonly") ? 1 : (key.endsWith("_griponly") ? 2 : 0);
      if (only != 0) {
         String file = key.substring(0, key.length() - (only == 1 ? "_bladeonly" : "_griponly").length());

         try {
            PackFinish.Source var72;
            try (InputStream tex = PackFinish.class.getResourceAsStream("/assets/goobaa/textures/" + file + ".png")) {
               if (tex == null) {
                  synchronized (PackFinish.class) {
                     MISSING.add(key);
                  }

                  return null;
               }

               NativeImage t = NativeImage.read(tex);

               try {
                  int w = t.getWidth();
                  int h = t.getHeight();
                  int[] argb = new int[w * h];
                  boolean[] blade = new boolean[w * h];

                  for (int y = 0; y < h; y++) {
                     for (int x = 0; x < w; x++) {
                        argb[y * w + x] = t.getColorArgb(x, y);
                        blade[y * w + x] = only == 1;
                     }
                  }

                  PackFinish.Source s = new PackFinish.Source(w, h, argb, blade, null, 0.5F);
                  synchronized (PackFinish.class) {
                     SOURCES.put(key, s);
                  }

                  var72 = s;
               } catch (Throwable var37) {
                  if (t != null) {
                     try {
                        t.close();
                     } catch (Throwable var30) {
                        var37.addSuppressed(var30);
                     }
                  }

                  throw var37;
               }

               if (t != null) {
                  t.close();
               }
            }

            return var72;
         } catch (Exception var39) {
            synchronized (PackFinish.class) {
               MISSING.add(key);
               return null;
            }
         }
      } else {
         try {
            Object var60;
            try (
               InputStream tex = PackFinish.class.getResourceAsStream("/assets/goobaa/textures/" + key + ".png");
               InputStream ids = PackFinish.class.getResourceAsStream("/assets/goobaa/textures/" + key + "_id.png");
            ) {
               byte[] parts;
               synchronized (PackFinish.class) {
                  parts = PART_MASKS.get(key);
               }

               if (tex != null && (ids != null || parts != null)) {
                  if (ids == null) {
                     NativeImage t = NativeImage.read(tex);

                     PackFinish.Source var77;
                     try {
                        int w = t.getWidth();
                        int h = t.getHeight();
                        int[] argb = new int[w * h];
                        boolean[] blade = new boolean[w * h];
                        boolean[] grip = new boolean[w * h];

                        for (int y = 0; y < h; y++) {
                           for (int x = 0; x < w; x++) {
                              argb[y * w + x] = t.getColorArgb(x, y);
                              byte p = parts[y * 256 / h * 256 + x * 256 / w];
                              blade[y * w + x] = p == 1;
                              grip[y * w + x] = p == 2;
                           }
                        }

                        PackFinish.Source s = new PackFinish.Source(w, h, argb, blade, grip, 0.5F);
                        synchronized (PackFinish.class) {
                           SOURCES.put(key, s);
                        }

                        var77 = s;
                     } catch (Throwable var40) {
                        if (t != null) {
                           try {
                              t.close();
                           } catch (Throwable var27) {
                              var40.addSuppressed(var27);
                           }
                        }

                        throw var40;
                     }

                     if (t != null) {
                        t.close();
                     }

                     return var77;
                  }

                  NativeImage t = NativeImage.read(tex);

                  PackFinish.Source var80;
                  try {
                     NativeImage m = NativeImage.read(ids);

                     try {
                        int w = t.getWidth();
                        int h = t.getHeight();
                        int bladeColour = key.equals("cs2/css") ? 16772446 : '￣';
                        int[] argb = new int[w * h];
                        boolean[] blade = new boolean[w * h];
                        double light = 0.0;
                        int count = 0;

                        for (int y = 0; y < h; y++) {
                           for (int x = 0; x < w; x++) {
                              int c = t.getColorArgb(x, y);
                              argb[y * w + x] = c;
                              int id = m.getColorArgb(x * m.getWidth() / w, y * m.getHeight() / h);
                              if (id >>> 24 > 128 && close(id & 16777215, bladeColour)) {
                                 blade[y * w + x] = true;
                                 light += luminance(c);
                                 count++;
                              }
                           }
                        }

                        PackFinish.Source s = new PackFinish.Source(w, h, argb, blade, null, count == 0 ? 0.5F : (float)(light / count));
                        synchronized (PackFinish.class) {
                           SOURCES.put(key, s);
                        }

                        var80 = s;
                     } catch (Throwable var411) {
                        if (m != null) {
                           try {
                              m.close();
                           } catch (Throwable var26) {
                              var411.addSuppressed(var26);
                           }
                        }

                        throw var411;
                     }

                     if (m != null) {
                        m.close();
                     }
                  } catch (Throwable var42) {
                     if (t != null) {
                        try {
                           t.close();
                        } catch (Throwable var251) {
                           var42.addSuppressed(var251);
                        }
                     }

                     throw var42;
                  }

                  if (t != null) {
                     t.close();
                  }

                  return var80;
               }

               if (tex == null) {
                  synchronized (PackFinish.class) {
                     MISSING.add(key);
                  }
               }

               var60 = null;
            }

            return (PackFinish.Source)var60;
         } catch (Exception var45) {
            synchronized (PackFinish.class) {
               MISSING.add(key);
               return null;
            }
         }
      }
   }

   private static int[] paint(PackFinish.Source src, int look, int seed, int grip) {
      int[] out = (int[])src.argb.clone();

      for (int y = 0; y < src.height; y++) {
         float v = (y + 0.5F) / src.height;

         for (int x = 0; x < src.width; x++) {
            int i = y * src.width + x;
            int alpha = src.argb[i] & 0xFF000000;
            if (alpha != 0) {
               if (outlinePixel(src, i, grip)) {
                  float shade = 0.7F + 0.9F * luminance(src.argb[i]);
                  int r = Math.min(255, Math.round((grip >> 16 & 0xFF) * shade));
                  int g = Math.min(255, Math.round((grip >> 8 & 0xFF) * shade));
                  int b = Math.min(255, Math.round((grip & 0xFF) * shade));
                  out[i] = alpha | r << 16 | g << 8 | b;
               } else if (src.blade[i]) {
                  if (look >= 32) {
                     float u = (x + 0.5F) / src.width;
                     out[i] = alpha | CsgoKnifeMesh.pattern(look, seed, u, u * 22.0F, (v - 0.5F) * 22.0F) & 16777215;
                  }
               } else if (grip != 0 && (src.grip == null || src.grip[i])) {
                  float knurl = (x + y) % 3 != 0 && (x - y + 3000) % 3 != 0 ? 1.03F : 0.93F;
                  float shade = (0.55F + 0.9F * luminance(src.argb[i])) * knurl;
                  int r = Math.min(255, Math.round((grip >> 16 & 0xFF) * shade));
                  int g = Math.min(255, Math.round((grip >> 8 & 0xFF) * shade));
                  int b = Math.min(255, Math.round((grip & 0xFF) * shade));
                  out[i] = alpha | r << 16 | g << 8 | b;
               }
            }
         }
      }

      return out;
   }

   private static int[] upscale(PackFinish.Source src, int[] px, int look, int seed, int grip, boolean tacGrip) {
      int ow = src.width * 4;
      int oh = src.height * 4;
      int[] out = new int[ow * oh];

      for (int y = 0; y < oh; y++) {
         float v = (y + 0.5F) / oh;

         for (int x = 0; x < ow; x++) {
            int i = y / 4 * src.width + x / 4;
            int c = px[i];
            if (look >= 32 && src.blade[i] && c >>> 24 != 0 && !outlinePixel(src, i, grip)) {
               float u = (x + 0.5F) / ow;
               c = c & 0xFF000000 | CsgoKnifeMesh.pattern(look, seed, u, u * 22.0F, (v - 0.5F) * 22.0F) & 16777215;
            }

            if (tacGrip && c >>> 24 != 0) {
               c = tacGrip(c, x, y);
            }

            out[y * ow + x] = c;
         }
      }

      return out;
   }

   private static int tacGrip(int c, int x, int y) {
      int a = c & 0xFF000000;
      float r = (c >> 16 & 0xFF) / 255.0F;
      float g = (c >> 8 & 0xFF) / 255.0F;
      float b = (c & 0xFF) / 255.0F;
      r = Math.max(r, 0.08F);
      g = Math.max(g, 0.085F);
      b = Math.max(b, 0.09F);
      float k = 1.0F;
      int gy = Math.floorMod(y, 10);
      if (gy == 0) {
         k *= 0.78F;
      } else if (gy == 1) {
         k *= 1.1F;
      }

      int cr = Math.min(255, Math.round(r * k * 255.0F));
      int cg = Math.min(255, Math.round(g * k * 255.0F));
      int cb = Math.min(255, Math.round(b * k * 255.0F));
      return a | cr << 16 | cg << 8 | cb;
   }

   private static void inlay(PackFinish.Source src, int[] px, List<float[]> rects, int colour) {
      int w = src.width * 4;
      int h = src.height * 4;

      for (float[] r : rects) {
         int x0 = Math.round(r[0] * w);
         int y0 = Math.round(r[1] * h);
         int x1 = Math.round(r[2] * w);
         int y1 = Math.round(r[3] * h);
         int fw = x1 - x0;
         int fh = y1 - y0;
         if (fw >= 3 || fh >= 3) {
            boolean alongX = fw >= fh;
            int len = alongX ? fw : fh;
            int across = alongX ? fh : fw;
            if (across >= 2 && len >= 4) {
               float mid = (across - 1) * 0.5F;
               float half = Math.max(0.5F, across * 0.16F);
               int trim = Math.max(1, Math.round(len * 0.1F));

               for (int a = trim; a < len - trim; a++) {
                  for (int b = 0; b < across; b++) {
                     int x = x0 + (alongX ? a : b);
                     int y = y0 + (alongX ? b : a);
                     if (x >= 0 && y >= 0 && x < w && y < h) {
                        int i = y * w + x;
                        int si = y / 4 * src.width + x / 4;
                        if (px[i] >>> 24 != 0 && src.grip != null && src.grip[si]) {
                           float d = Math.abs(b - mid);
                           if (d <= half) {
                              float shade = 0.8F + 0.4F * luminance(src.argb[si]);
                              int cr = Math.min(255, Math.round((colour >> 16 & 0xFF) * shade));
                              int cg = Math.min(255, Math.round((colour >> 8 & 0xFF) * shade));
                              int cb = Math.min(255, Math.round((colour & 0xFF) * shade));
                              px[i] = px[i] & 0xFF000000 | cr << 16 | cg << 8 | cb;
                           } else if (d <= half + 1.0F) {
                              int c = px[i];
                              px[i] = c & 0xFF000000 | (c >> 16 & 0xFF) * 6 / 10 << 16 | (c >> 8 & 0xFF) * 6 / 10 << 8 | (c & 0xFF) * 6 / 10;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static float luminance(int argb) {
      return (0.2126F * (argb >> 16 & 0xFF) + 0.7152F * (argb >> 8 & 0xFF) + 0.0722F * (argb & 0xFF)) / 255.0F;
   }

   private static boolean close(int a, int b) {
      return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) < 24 && Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) < 24 && Math.abs((a & 0xFF) - (b & 0xFF)) < 24;
   }

   private static final class Slot {
      NativeImageBackedTexture texture;
      Identifier id;
      long shown = Long.MIN_VALUE;
      long requested = Long.MIN_VALUE;
      int[] ready;
      long readyKey;
      volatile boolean busy;
   }

   private record Source(int width, int height, int[] argb, boolean[] blade, boolean[] grip, float meanLight) {
   }
}
