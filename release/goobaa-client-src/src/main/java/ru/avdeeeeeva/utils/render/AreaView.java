package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.module.impl.donut.AreaPreview;

@Environment(EnvType.CLIENT)
public final class AreaView {
   private static final Logger LOG = LoggerFactory.getLogger("Area View");
   public static final int SIZE = 512;
   private static final int BACKGROUND = -15724523;
   private static final int STRIDE = 16;
   private static final int MAX_FACES = 400000;
   private static final int EDGE_VERTS = 1332;
   private static final RenderPipeline SOLID = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("client", "pipeline/area_view_solid"))
      .withVertexShader(Identifier.of("client", "core/area_view"))
      .withFragmentShader(Identifier.of("client", "core/area_view"))
      .withUniform("AreaData", UniformType.UNIFORM_BUFFER)
      .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(true)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .build();
   private static final RenderPipeline XRAY = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("client", "pipeline/area_view_xray"))
      .withVertexShader(Identifier.of("client", "core/area_view"))
      .withFragmentShader(Identifier.of("client", "core/area_view"))
      .withUniform("AreaData", UniformType.UNIFORM_BUFFER)
      .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.TRIANGLES)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .build();
   private static final RenderPipeline TEXTURED = texturedPipeline("menu_blocks", false);
   private static final RenderPipeline TEXTURED_XRAY = texturedPipeline("menu_fluids", true);
   private static boolean textured = true;
   private static AreaView.Picture picture;
   private static GpuTexture depth;
   private static GpuTextureView depthView;
   private static GpuBuffer uniforms;
   private static GpuBuffer solidBuf;
   private static GpuBuffer xrayBuf;
   private static GpuBuffer edgeBuf;
   private static int solidVerts;
   private static int xrayVerts;
   private static final ByteBuffer UNIFORM_DATA = BufferUtils.createByteBuffer(64);
   private static final ByteBuffer EDGE_DATA = BufferUtils.createByteBuffer(21312);
   private static ByteBuffer scratch;
   private static AreaPreview requestedPreview;
   private static AreaPreview builtPreview;
   private static int builtVersion = Integer.MIN_VALUE;
   private static long builtAt;
   private static int gx;
   private static int gy;
   private static int gz;
   private static long lastRequest;
   private static long lastFrame;
   private static boolean warned;
   private static float yaw = (float)Math.toRadians(35.0);
   private static float pitch = (float)Math.toRadians(28.0);
   private static float zoom = 1.0F;
   private static float zoomTarget = 1.0F;
   private static long lastTouched;
   private static final int[][] DIRS = new int[][]{{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
   private static final float[] SHADE = new float[]{1.0F, 0.52F, 0.82F, 0.74F, 0.68F, 0.88F};
   private static final float[] MC_SHADE = new float[]{1.0F, 0.5F, 0.6F, 0.6F, 0.8F, 0.8F};
   private static final int[][] FACES = new int[][]{
      {0, 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1},
      {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1},
      {1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1},
      {0, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1},
      {0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1},
      {0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1, 0}
   };

   private static RenderPipeline texturedPipeline(String name, boolean through) {
      return RenderPipeline.builder(new Snippet[0])
         .withLocation(Identifier.of("client", "pipeline/" + name))
         .withVertexShader(Identifier.of("client", "core/area_view_textured"))
         .withFragmentShader(Identifier.of("client", "core/area_view_textured"))
         .withUniform("AreaData", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.TRIANGLES)
         .withDepthTestFunction(through ? DepthTestFunction.NO_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(!through)
         .withBlend(BlendFunction.TRANSLUCENT)
         .withCull(false)
         .build();
   }

   private static int blockStride() {
      return textured ? 24 : 16;
   }

   private AreaView() {
   }

   public static Identifier picture(AreaPreview preview) {
      try {
         if (picture == null) {
            picture = new AreaView.Picture();
            MinecraftClient.getInstance().getTextureManager().registerTexture(picture.id, picture);
         }
      } catch (Throwable var2) {
         warn("couldn't create the picture texture", var2);
         return null;
      }

      requestedPreview = preview;
      lastRequest = System.currentTimeMillis();
      return picture.id;
   }

   public static void drag(float dx, float dy) {
      yaw += dx * 0.011F;
      pitch = Math.max((float)Math.toRadians(-80.0), Math.min((float)Math.toRadians(85.0), pitch + dy * 0.009F));
      lastTouched = System.currentTimeMillis();
   }

   public static void zoom(double amount) {
      zoomTarget = Math.max(0.35F, Math.min(2.5F, zoomTarget * (float)Math.pow(0.88, amount)));
      lastTouched = System.currentTimeMillis();
   }

   public static void renderPending() {
      long now = System.currentTimeMillis();
      float dt = lastFrame == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastFrame) / 1000.0F);
      lastFrame = now;
      if (picture != null && now - lastRequest <= 250L) {
         if (now - lastTouched > 2500L) {
            yaw += dt * 0.12F;
         }

         zoom = zoom + (zoomTarget - zoom) * Math.min(1.0F, dt * 12.0F);
         if (Math.abs(zoomTarget - zoom) < 5.0E-4F) {
            zoom = zoomTarget;
         }

         AreaPreview dig = requestedPreview;

         try {
            GpuDevice device = RenderSystem.getDevice();
            CommandEncoder encoder = device.createCommandEncoder();
            if (depth == null) {
               depth = device.createTexture(() -> "client:area_view_depth", 9, TextureFormat.DEPTH32, 512, 512, 1, 1);
               depthView = device.createTextureView(depth);
            }

            encoder.clearColorAndDepthTextures(picture.getGlTexture(), -15724523, depth, 1.0);
            if (dig == null) {
               return;
            }

            if (textured) {
               MenuBlockTextures.ready();
            }

            int version = dig.viewVersion();
            if (dig != builtPreview || version != builtVersion && now - builtAt > 1000L) {
               rebuild(device, dig);
               builtPreview = dig;
               builtVersion = version;
               builtAt = now;
            }

            if (gx == 0) {
               return;
            }

            writeEdges(encoder);
            float radius = 0.5F * (float)Math.sqrt((double)gx * gx + (double)gy * gy + (double)gz * gz);
            float fov = (float)Math.toRadians(34.0);
            float dist = radius / (float)Math.sin(fov * 0.5F) * zoom;
            Matrix4f viewProj = new Matrix4f()
               .setPerspective(fov, 1.0F, Math.max(0.05F, dist - radius * 1.5F), dist + radius * 2.0F)
               .translate(0.0F, 0.0F, -dist)
               .rotateX(pitch)
               .rotateY(yaw);
            if (uniforms == null) {
               uniforms = device.createBuffer(() -> "Area View uniforms", 136, 64L);
            }

            UNIFORM_DATA.clear();
            viewProj.get(0, UNIFORM_DATA);
            UNIFORM_DATA.position(0).limit(64);
            encoder.writeToBuffer(uniforms.slice(), UNIFORM_DATA);
            RenderPass pass = encoder.createRenderPass(() -> "Area View", picture.getGlTextureView(), OptionalInt.empty(), depthView, OptionalDouble.empty());

            try {
               if (solidBuf != null && solidVerts > 0) {
                  pass.setPipeline(textured ? TEXTURED : SOLID);
                  if (textured) {
                     pass.bindTexture("Sampler0", MenuBlockTextures.textureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                  }

                  pass.setUniform("AreaData", uniforms);
                  pass.setVertexBuffer(0, solidBuf);
                  pass.draw(0, solidVerts);
               }

               pass.setPipeline(textured ? TEXTURED_XRAY : XRAY);
               if (textured) {
                  pass.bindTexture("Sampler0", MenuBlockTextures.textureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               }

               pass.setUniform("AreaData", uniforms);
               if (xrayBuf != null && xrayVerts > 0) {
                  pass.setVertexBuffer(0, xrayBuf);
                  pass.draw(0, xrayVerts);
               }

               pass.setPipeline(XRAY);
               pass.setUniform("AreaData", uniforms);
               pass.setVertexBuffer(0, edgeBuf);
               pass.draw(0, 1332);
            } catch (Throwable var15) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var14) {
                     var15.addSuppressed(var14);
                  }
               }

               throw var15;
            }

            if (pass != null) {
               pass.close();
            }
         } catch (Throwable var161) {
            if (textured) {
               textured = false;
               builtVersion = Integer.MIN_VALUE;
               warn("textures unavailable; restoring colour preview", var161);
            } else {
               warn("couldn't draw the area", var161);
            }
         }
      }
   }

   private static void rebuild(GpuDevice device, AreaPreview dig) {
      int[] g = dig.viewGrid();
      gx = g[0];
      gy = g[1];
      gz = g[2];
      solidVerts = 0;
      xrayVerts = 0;
      if (gx != 0) {
         float ox = -gx * 0.5F;
         float oy = -gy * 0.5F;
         float oz = -gz * 0.5F;
         ByteBuffer solid = buffer(0);
         int faces = 0;

         record Liquid(float x, float y, float z, int d, int rgb, byte kind, MenuBlockTextures.Tex tex) {
         }

         ArrayList<Liquid> liquids = new ArrayList<>();

         label141:
         for (int y = 0; y < gy; y++) {
            for (int z = 0; z < gz; z++) {
               for (int x = 0; x < gx; x++) {
                  byte k = dig.viewKind(x, y, z);
                  if (k != 0) {
                     int rgb = dig.viewColor(x, y, z);
                     boolean liquid = k != 1;
                     float grain = liquid ? 1.0F : 0.9F + 0.1F * hash(x, y, z);

                     for (int d = 0; d < 6; d++) {
                        byte n = dig.viewKind(x + DIRS[d][0], y + DIRS[d][1], z + DIRS[d][2]);
                        if (n != k && n != 1) {
                           if (faces >= 400000) {
                              break label141;
                           }

                           float s;
                           if (textured) {
                              s = k == 2 ? 1.0F : MC_SHADE[d];
                           } else {
                              s = liquid ? (k == 2 ? 0.85F + 0.15F * SHADE[d] : SHADE[d]) : SHADE[d] * grain;
                           }

                           int alpha = k == 3 ? 200 : 255;
                           solid = buffer(solid, solid.position() + 12 * blockStride());
                           MenuBlockTextures.Tex tex = textured ? MenuBlockTextures.face(dig.viewState(x, y, z), d) : null;
                           blockFace(solid, ox + x, oy + y, oz + z, d, shade(textured ? tex.tint() : rgb, s), alpha, tex);
                           solidVerts += 6;
                           if (textured && tex.overlay() != null) {
                              blockFace(solid, ox + x, oy + y, oz + z, d, shade(tex.overlay().tint(), s), alpha, tex.overlay());
                              solidVerts += 6;
                           }

                           faces++;
                           if (liquid) {
                              liquids.add(new Liquid(ox + x, oy + y, oz + z, d, textured ? tex.tint() : rgb, k, tex));
                           }
                        }
                     }
                  }
               }
            }
         }

         ByteBuffer xray = BufferUtils.createByteBuffer(Math.max(1, liquids.size()) * 6 * blockStride());

         for (Liquid l : liquids) {
            blockFace(xray, l.x(), l.y(), l.z(), l.d(), shade(l.rgb(), SHADE[l.d()]), l.kind() == 2 ? 70 : 55, l.tex());
         }

         xrayVerts = liquids.size() * 6;
         if (solidBuf != null) {
            solidBuf.close();
         }

         if (xrayBuf != null) {
            xrayBuf.close();
         }

         solidBuf = null;
         xrayBuf = null;
         if (solidVerts > 0) {
            solid.flip();
            solidBuf = device.createBuffer(() -> "Area View blocks", 32, solid);
         }

         if (xrayVerts > 0) {
            xray.flip();
            xrayBuf = device.createBuffer(() -> "Area View liquids", 32, xray);
         }

         if (edgeBuf == null) {
            edgeBuf = device.createBuffer(() -> "Area View outline", 40, 21312L);
         }
      }
   }

   private static void writeEdges(CommandEncoder encoder) {
      int purple = 11154431;
      float hx = gx * 0.5F;
      float hy = gy * 0.5F;
      float hz = gz * 0.5F;
      float longest = Math.max(gx, Math.max(gy, gz));
      float t = Math.max(0.008F, longest * 0.0012F);
      EDGE_DATA.clear();
      box(EDGE_DATA, -hx, -hy, -hz, hx, hy, hz, purple, 12);

      for (int i = 0; i < 4; i++) {
         float sx = (i & 1) == 0 ? -hx : hx;
         float sz = (i & 2) == 0 ? -hz : hz;
         box(EDGE_DATA, sx - t, -hy - t, sz - t, sx + t, hy + t, sz + t, purple, 210);
         float sy = (i & 1) == 0 ? -hy : hy;
         box(EDGE_DATA, -hx - t, sy - t, sz - t, hx + t, sy + t, sz + t, purple, 210);
         float ex = (i & 2) == 0 ? -hx : hx;
         box(EDGE_DATA, ex - t, sy - t, -hz - t, ex + t, sy + t, hz + t, purple, 210);
      }

      float tx = Math.min(gx * 0.16F, longest * 0.07F);
      float ty = Math.min(gy * 0.16F, longest * 0.07F);
      float tz = Math.min(gz * 0.16F, longest * 0.07F);
      float w = t * 1.8F;

      for (int i = 0; i < 8; i++) {
         float x = (i & 1) == 0 ? -hx : hx;
         float y = (i & 2) == 0 ? -hy : hy;
         float z = (i & 4) == 0 ? -hz : hz;
         float ex = x + ((i & 1) == 0 ? tx : -tx);
         float ey = y + ((i & 2) == 0 ? ty : -ty);
         float ez = z + ((i & 4) == 0 ? tz : -tz);
         box(EDGE_DATA, Math.min(x, ex) - w, y - w, z - w, Math.max(x, ex) + w, y + w, z + w, purple, 255);
         box(EDGE_DATA, x - w, Math.min(y, ey) - w, z - w, x + w, Math.max(y, ey) + w, z + w, purple, 255);
         box(EDGE_DATA, x - w, y - w, Math.min(z, ez) - w, x + w, y + w, Math.max(z, ez) + w, purple, 255);
      }

      EDGE_DATA.flip();
      encoder.writeToBuffer(edgeBuf.slice(), EDGE_DATA);
   }

   private static void box(ByteBuffer b, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int alpha) {
      for (int d = 0; d < 6; d++) {
         int[] f = FACES[d];
         int c = shade(rgb, 0.85F + 0.15F * SHADE[d]);
         int[] order = new int[]{0, 1, 2, 0, 2, 3};

         for (int v : order) {
            b.putFloat(f[v * 3] == 0 ? x0 : x1).putFloat(f[v * 3 + 1] == 0 ? y0 : y1).putFloat(f[v * 3 + 2] == 0 ? z0 : z1);
            put(b, c, alpha);
         }
      }
   }

   private static void blockFace(ByteBuffer b, float x, float y, float z, int d, int rgb, int alpha, MenuBlockTextures.Tex texture) {
      if (!textured) {
         face(b, x, y, z, d, rgb, alpha);
      } else {
         int[] f = FACES[d];
         float[] uv = texture.uv();

         for (int v : new int[]{0, 1, 2, 0, 2, 3}) {
            int fx = f[v * 3];
            int fy = f[v * 3 + 1];
            int fz = f[v * 3 + 2];

            float u = switch (d) {
               case 2 -> 1 - fz;
               case 3 -> fz;
               default -> fx;
               case 5 -> 1 - fx;
            };

            float w = switch (d) {
               case 0 -> fz;
               case 1 -> 1 - fz;
               default -> 1 - fy;
            };
            b.putFloat(x + fx).putFloat(y + fy).putFloat(z + fz);
            b.putFloat(uv[0] + (uv[2] - uv[0]) * u).putFloat(uv[1] + (uv[3] - uv[1]) * w);
            put(b, rgb, alpha);
         }
      }
   }

   private static void face(ByteBuffer b, float x, float y, float z, int d, int rgb, int alpha) {
      int[] f = FACES[d];
      int[] order = new int[]{0, 1, 2, 0, 2, 3};

      for (int v : order) {
         b.putFloat(x + f[v * 3]).putFloat(y + f[v * 3 + 1]).putFloat(z + f[v * 3 + 2]);
         put(b, rgb, alpha);
      }
   }

   private static void put(ByteBuffer b, int rgb, int alpha) {
      b.put((byte)(rgb >> 16 & 0xFF)).put((byte)(rgb >> 8 & 0xFF)).put((byte)(rgb & 0xFF)).put((byte)alpha);
   }

   private static int shade(int rgb, float s) {
      int r = Math.min(255, (int)((rgb >> 16 & 0xFF) * s));
      int g = Math.min(255, (int)((rgb >> 8 & 0xFF) * s));
      int bl = Math.min(255, (int)((rgb & 0xFF) * s));
      return r << 16 | g << 8 | bl;
   }

   private static float hash(int x, int y, int z) {
      int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
      h ^= h >>> 13;
      h *= 1540483477;
      h ^= h >>> 15;
      return (h & 65535) / 65535.0F;
   }

   private static ByteBuffer buffer(int bytes) {
      if (scratch == null) {
         scratch = MemoryUtil.memAlloc(Math.max(bytes, 1048576));
      }

      scratch.clear();
      return scratch;
   }

   private static ByteBuffer buffer(ByteBuffer b, int needed) {
      if (needed <= b.capacity()) {
         return b;
      } else {
         int pos = b.position();
         scratch = MemoryUtil.memRealloc(b, Math.max(needed, b.capacity() * 2));
         scratch.position(pos);
         scratch.limit(scratch.capacity());
         return scratch;
      }
   }

   private static void warn(String what, Throwable e) {
      if (!warned) {
         warned = true;
         LOG.warn("Area View: {}", what, e);
      }
   }

   private static final class Picture extends AbstractTexture {
      final Identifier id = Identifier.of("client", "textures/misc/area_view");

      Picture() {
         this.glTexture = RenderSystem.getDevice().createTexture(() -> "client:area_view", 13, TextureFormat.RGBA8, 512, 512, 1, 1);
         this.glTextureView = RenderSystem.getDevice().createTextureView(this.glTexture);
      }

      public GpuSampler getSampler() {
         return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }
}
