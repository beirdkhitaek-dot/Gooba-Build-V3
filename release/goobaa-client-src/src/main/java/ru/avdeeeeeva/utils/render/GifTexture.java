package ru.avdeeeeeva.utils.render;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage.Format;

@Environment(EnvType.CLIENT)
public class GifTexture {
   private final List<Identifier> frameIds = new ArrayList<>();
   private final List<Integer> delays = new ArrayList<>();
   private int totalDuration = 0;
   private long startTime = -1L;
   private volatile boolean loaded = false;
   private int width = 0;
   private int height = 0;

   public GifTexture(InputStream stream) {
      this.load(stream);
   }

   private void load(InputStream stream) {
      try {
         ImageInputStream iis = ImageIO.createImageInputStream(stream);
         Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
         if (!readers.hasNext()) {
            return;
         }

         ImageReader reader = readers.next();
         reader.setInput(iis, false);
         int frameCount = reader.getNumImages(true);
         String uid = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
         IIOMetadataNode globalMeta = null;

         try {
            globalMeta = (IIOMetadataNode)reader.getStreamMetadata().getAsTree(reader.getStreamMetadata().getNativeMetadataFormatName());
         } catch (Exception var27) {
         }

         BufferedImage firstFrame = reader.read(0);
         int canvasW = firstFrame.getWidth();
         int canvasH = firstFrame.getHeight();
         if (globalMeta != null) {
            IIOMetadataNode ld = this.findNode(globalMeta, "LogicalScreenDescriptor");
            if (ld != null) {
               try {
                  canvasW = Integer.parseInt(ld.getAttribute("logicalScreenWidth"));
               } catch (Exception var26) {
               }

               try {
                  canvasH = Integer.parseInt(ld.getAttribute("logicalScreenHeight"));
               } catch (Exception var25) {
               }
            }
         }

         this.width = canvasW;
         this.height = canvasH;
         List<int[]> pixelData = new ArrayList<>();
         BufferedImage canvas = new BufferedImage(canvasW, canvasH, 2);
         BufferedImage prevCanvas = null;

         for (int i = 0; i < frameCount; i++) {
            BufferedImage rawFrame = i == 0 ? firstFrame : reader.read(i);
            IIOMetadataNode frameMeta = null;

            try {
               frameMeta = (IIOMetadataNode)reader.getImageMetadata(i).getAsTree(reader.getImageMetadata(i).getNativeMetadataFormatName());
            } catch (Exception var24) {
            }

            int fx = 0;
            int fy = 0;
            String disposal = "none";
            if (frameMeta != null) {
               IIOMetadataNode id = this.findNode(frameMeta, "ImageDescriptor");
               if (id != null) {
                  try {
                     fx = Integer.parseInt(id.getAttribute("imageLeftPosition"));
                  } catch (Exception var23) {
                  }

                  try {
                     fy = Integer.parseInt(id.getAttribute("imageTopPosition"));
                  } catch (Exception var22) {
                  }
               }

               IIOMetadataNode gce = this.findNode(frameMeta, "GraphicControlExtension");
               if (gce != null) {
                  disposal = gce.getAttribute("disposalMethod");
               }
            }

            if ("restoreToPrevious".equalsIgnoreCase(disposal)) {
               prevCanvas = this.copyImage(canvas);
            }

            Graphics2D g = canvas.createGraphics();
            g.drawImage(rawFrame, fx, fy, null);
            g.dispose();
            pixelData.add(canvas.getRGB(0, 0, canvasW, canvasH, null, 0, canvasW));
            this.delays.add(this.readDelay(reader, i));
            this.frameIds.add(Identifier.of("avdeeeeeva", "gif/" + uid + "/" + i));
            Graphics2D gc = canvas.createGraphics();
            gc.setComposite(AlphaComposite.Clear);
            if ("restoreToBackgroundColor".equalsIgnoreCase(disposal)) {
               gc.fillRect(fx, fy, rawFrame.getWidth(), rawFrame.getHeight());
            } else if ("restoreToPrevious".equalsIgnoreCase(disposal) && prevCanvas != null) {
               gc.setComposite(AlphaComposite.Src);
               gc.drawImage(prevCanvas, 0, 0, null);
            }

            gc.dispose();
         }

         reader.dispose();

         for (int d : this.delays) {
            this.totalDuration += d;
         }

         int uploadW = canvasW;
         int uploadH = canvasH;
         MinecraftClient.getInstance().execute(() -> {
            for (int i = 0; i < pixelData.size(); i++) {
               int[] px = pixelData.get(i);
               NativeImage img = new NativeImage(Format.RGBA, uploadW, uploadH, false);

               for (int y = 0; y < uploadH; y++) {
                  for (int x = 0; x < uploadW; x++) {
                     img.setColorArgb(x, y, px[y * uploadW + x]);
                  }
               }

               int idx = i;
               NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "avdeeeeeva:gif_" + uid + "_" + idx, img);
               tex.upload();
               MinecraftClient.getInstance().getTextureManager().registerTexture(this.frameIds.get(idx), tex);
            }

            this.loaded = true;
         });
      } catch (Exception var28) {
      }
   }

   private int readDelay(ImageReader reader, int index) {
      try {
         IIOMetadataNode root = (IIOMetadataNode)reader.getImageMetadata(index).getAsTree(reader.getImageMetadata(index).getNativeMetadataFormatName());
         IIOMetadataNode gce = this.findNode(root, "GraphicControlExtension");
         if (gce != null) {
            int cs = Integer.parseInt(gce.getAttribute("delayTime"));
            return Math.max(cs * 10, 20);
         }
      } catch (Exception var6) {
      }

      return 100;
   }

   private IIOMetadataNode findNode(IIOMetadataNode root, String name) {
      for (int i = 0; i < root.getLength(); i++) {
         if (root.item(i).getNodeName().equalsIgnoreCase(name)) {
            return (IIOMetadataNode)root.item(i);
         }

         if (root.item(i) instanceof IIOMetadataNode child) {
            IIOMetadataNode found = this.findNode(child, name);
            if (found != null) {
               return found;
            }
         }
      }

      return null;
   }

   private BufferedImage copyImage(BufferedImage src) {
      BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), 2);
      Graphics2D g = copy.createGraphics();
      g.drawImage(src, 0, 0, null);
      g.dispose();
      return copy;
   }

   public Identifier currentFrame() {
      if (this.loaded && !this.frameIds.isEmpty()) {
         if (this.frameIds.size() == 1) {
            return this.frameIds.get(0);
         } else {
            if (this.startTime == -1L) {
               this.startTime = System.currentTimeMillis();
            }

            long elapsed = (System.currentTimeMillis() - this.startTime) % this.totalDuration;
            int acc = 0;

            for (int i = 0; i < this.frameIds.size(); i++) {
               acc += this.delays.get(i);
               if (elapsed < acc) {
                  return this.frameIds.get(i);
               }
            }

            return this.frameIds.get(this.frameIds.size() - 1);
         }
      } else {
         return null;
      }
   }

   public void draw(DrawContext ctx, int x, int y, int w, int h) {
      this.draw(ctx, x, y, w, h, 1.0F);
   }

   public void draw(DrawContext ctx, int x, int y, int w, int h, float alpha) {
      int a = (int)(Math.min(Math.max(alpha, 0.0F), 1.0F) * 255.0F) & 0xFF;
      this.draw(ctx, x, y, w, h, a << 24 | 16777215);
   }

   public void draw(DrawContext ctx, int x, int y, int w, int h, int color) {
      Identifier frame = this.currentFrame();
      if (frame != null) {
         ctx.drawTexture(RenderPipelines.GUI_TEXTURED, frame, x, y, 0.0F, 0.0F, w, h, w, h, color);
      }
   }

   public void reset() {
      this.startTime = System.currentTimeMillis();
   }

   public boolean isLoaded() {
      return this.loaded;
   }

   public int getWidth() {
      return this.width;
   }

   public int getHeight() {
      return this.height;
   }

   public void destroy() {
      MinecraftClient mc = MinecraftClient.getInstance();
      List<Identifier> copy = new ArrayList<>(this.frameIds);
      mc.execute(() -> copy.forEach(id -> mc.getTextureManager().destroyTexture(id)));
      this.frameIds.clear();
      this.delays.clear();
      this.loaded = false;
   }
}
