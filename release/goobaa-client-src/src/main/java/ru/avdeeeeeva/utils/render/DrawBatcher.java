package ru.avdeeeeeva.utils.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

@Environment(EnvType.CLIENT)
public final class DrawBatcher {
   private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
   private static final Vector3f MODEL_OFFSET = new Vector3f(0.0F, 0.0F, 0.0F);
   private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
   private static final ArrayList<DrawBatcher.Batched> active = new ArrayList<>(8);
   private static boolean enabled = false;

   private DrawBatcher() {
   }

   public static boolean isEnabled() {
      return enabled;
   }

   public static void setEnabled(boolean value) {
      if (!value) {
         flushPending();
      }

      enabled = value;
   }

   public static void register(DrawBatcher.Batched owner) {
      if (!active.contains(owner)) {
         active.add(owner);
      }
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   public static void flushPending() {
      if (!active.isEmpty()) {
         DrawBatcher.Batched[] pending = active.toArray(new DrawBatcher.Batched[0]);
         active.clear();
         Arrays.sort(pending, Comparator.comparingInt(DrawBatcher.Batched::batchLayer));
         MinecraftClient client = MinecraftClient.getInstance();
         if (client != null && client.getFramebuffer() != null) {
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

            for (DrawBatcher.Batched batch : pending) {
               batch.uploadBatch(encoder);
            }

            GpuBufferSlice dynamicTransforms = writeDynamicTransforms();
            boolean var17 = false;
            boolean var18 = false /* VF: Semaphore variable */;

            try {
               var18 = true;
               var17 = true;
               RenderPass var28 = encoder.createRenderPass(
                  () -> "client:2d_batch",
                  client.getFramebuffer().getColorAttachmentView(),
                  OptionalInt.empty(),
                  client.getFramebuffer().getDepthAttachmentView(),
                  OptionalDouble.empty()
               );

               try {
                  RenderSystem.bindDefaultUniforms(var28);
                  var28.setUniform("DynamicTransforms", dynamicTransforms);

                  for (DrawBatcher.Batched batch : pending) {
                     batch.drawBatch(var28);
                  }
               } catch (Throwable var20) {
                  if (var28 != null) {
                     try {
                        var28.close();
                     } catch (Throwable var191) {
                        var20.addSuppressed(var191);
                     }
                  }

                  throw var20;
               }

               if (var28 != null) {
                  var28.close();
                  var18 = false;
               } else {
                  var18 = false;
               }
            } finally {
               if (var18) {
                  if (var17) {
                     for (DrawBatcher.Batched batch : pending) {
                        batch.discardBatch();
                     }
                  }
               }
            }

            if (var17) {
               for (DrawBatcher.Batched batch : pending) {
                  batch.discardBatch();
               }
            }

            for (DrawBatcher.Batched batch : pending) {
               batch.discardBatch();
            }
         } else {
            for (DrawBatcher.Batched batch : pending) {
               batch.discardBatch();
            }
         }
      }
   }

   public static void drawImmediate(DrawBatcher.Batched owner) {
      drawImmediate(owner, true);
   }

   public static void drawImmediate(DrawBatcher.Batched owner, boolean upload) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null && client.getFramebuffer() != null) {
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         if (upload) {
            owner.uploadBatch(encoder);
         }

         GpuBufferSlice dynamicTransforms = writeDynamicTransforms();

         try {
            RenderPass pass = encoder.createRenderPass(
               () -> "client:2d_immediate",
               client.getFramebuffer().getColorAttachmentView(),
               OptionalInt.empty(),
               client.getFramebuffer().getDepthAttachmentView(),
               OptionalDouble.empty()
            );

            try {
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("DynamicTransforms", dynamicTransforms);
               owner.drawBatch(pass);
            } catch (Throwable var13) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var12) {
                     var13.addSuppressed(var12);
                  }
               }

               throw var13;
            }

            if (pass != null) {
               pass.close();
            }
         } finally {
            owner.discardBatch();
         }
      } else {
         owner.discardBatch();
      }
   }

   private static GpuBufferSlice writeDynamicTransforms() {
      return RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
   }

   @Environment(EnvType.CLIENT)
   public interface Batched {
      default int batchLayer() {
         return 0;
      }

      void uploadBatch(CommandEncoder var1);

      void drawBatch(RenderPass var1);

      void discardBatch();
   }
}
