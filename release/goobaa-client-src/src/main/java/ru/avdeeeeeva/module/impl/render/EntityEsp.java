package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Vector4d;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.impl.combat.HitBoxes;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.other.Projection;
import ru.avdeeeeeva.utils.render.RenderUtil;

@ModuleInfo(
   name = "Entity ESP",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Draws 2D or 3D boxes around selected entities through walls"
)
@Environment(EnvType.CLIENT)
public class EntityEsp extends Module {
   public BooleanSetting player = new BooleanSetting(this, "Players", true);
   public BooleanSetting ignoreNaked = new BooleanSetting(this, "Ignore Unarmored Players", false).setVisible(() -> this.player.getValue());
   public BooleanSetting mobs = new BooleanSetting(this, "Mobs", true);
   public BooleanSetting items = new BooleanSetting(this, "Dropped Items", true);
   public ModeSetting box = new ModeSetting(this, "Box Style", "2D", "3D");
   private final List<Entity> entities = new ArrayList<>();
   private final BufferAllocator boxAllocator = new BufferAllocator(262144);
   private static final RenderPipeline BOX_FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("minecraft", "rendertype_lequal_depth_test"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderPipeline BOX_LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("minecraft", "rendertype_lines"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final int QUAD_BUFFER_SIZE_BYTES = 4096;
   private static final RenderLayer BOX_FILL_LAYER = RenderLayer.of(
      "goobaa_esp_box_fill", RenderSetup.builder(BOX_FILL_PIPELINE).expectedBufferSize(4096).build()
   );
   private static final RenderLayer BOX_LINE_LAYER = RenderLayer.of(
      "goobaa_esp_box_line", RenderSetup.builder(BOX_LINE_PIPELINE).expectedBufferSize(4096).build()
   );

   public static EntityEsp get() {
      return Instance.get(EntityEsp.class);
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.entities.clear();
      this.boxAllocator.clear();
   }

   @EventHandler
   public void onTick(EventTick e) {
      this.entities.clear();
      if (mc.world != null) {
         for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof PlayerEntity p) {
               if (this.player.getValue()
                  && (p.getCustomName() == null || !p.getCustomName().getString().startsWith("Ghost_"))
                  && (!this.ignoreNaked.getValue() || hasArmor(p))) {
                  this.entities.add(entity);
               }
            } else if (entity instanceof LivingEntity) {
               if (this.mobs.getValue()) {
                  this.entities.add(entity);
               }
            } else if (entity instanceof ItemEntity && this.items.getValue()) {
               this.entities.add(entity);
            }
         }
      }
   }

   @EventHandler
   public void onTick(EventRender3D e) {
      float tickDelta = e.getTickDelta();
      if (mc.world != null && mc.player != null && !this.entities.isEmpty() && this.box.is("3D")) {
         Immediate immediate = VertexConsumerProvider.immediate(this.boxAllocator);

         for (Entity entity : this.entities) {
            if ((entity != mc.player || !mc.options.getPerspective().isFirstPerson()) && Projection.isInFrontOfCamera(entity.getBoundingBox().getCenter())) {
               this.renderBox(e.getMatrixStack(), immediate, entity, tickDelta);
            }
         }

         immediate.draw();
      }
   }

   @EventHandler
   public void onTick(EventDisplay e) {
      float tickDelta = e.getPartialTicks();
      if (mc.world != null && mc.player != null && this.box.is("2D")) {
         for (Entity entity : this.entities) {
            Vector4d vec4d = Projection.getVector4D(entity, tickDelta);
            if (!Projection.cantSee(vec4d)) {
               float distance = (float)mc.gameRenderer.getCamera().getCameraPos().distanceTo(entity.getBoundingBox().getCenter());
               if (!(distance < 1.0F)) {
                  boolean isFriend = entity instanceof PlayerEntity p && Client.get().friendManager().isFriend(p.getName().getString());
                  this.drawBox(isFriend, vec4d, entity);
               }
            }
         }
      }
   }

   private void drawBox(boolean friend, Vector4d vec, Entity player) {
      int client = friend ? ColorUtil.getColor(100, 200, 100) : ColorUtil.fade(1);
      float posX = (float)vec.x;
      float posY = (float)vec.y;
      float endPosX = (float)vec.z;
      float endPosY = (float)vec.w;
      float size = (endPosX - posX) / 3.0F;
      float thickness = 1.15F;
      RenderUtil.Render2D.rect(posX, posY, size, thickness, client);
      RenderUtil.Render2D.rect(posX, posY, thickness, size, client);
      RenderUtil.Render2D.rect(posX, endPosY - size, thickness, size, client);
      RenderUtil.Render2D.rect(posX, endPosY - thickness, size, thickness, client);
      RenderUtil.Render2D.rect(endPosX - size, posY, size, thickness, client);
      RenderUtil.Render2D.rect(endPosX - thickness, posY, thickness, size, client);
      RenderUtil.Render2D.rect(endPosX - thickness, endPosY - size, thickness, size, client);
      RenderUtil.Render2D.rect(endPosX - size, endPosY - thickness, size, thickness, client);
   }

   public static boolean hasArmor(PlayerEntity p) {
      return !p.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
         || !p.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
         || !p.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
         || !p.getEquippedStack(EquipmentSlot.FEET).isEmpty();
   }

   private void renderBox(MatrixStack matrices, Immediate immediate, Entity target, float partialTicks) {
      if (target != null) {
         Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
         double x = target.lastRenderX + (target.getX() - target.lastRenderX) * partialTicks;
         double y = target.lastRenderY + (target.getY() - target.lastRenderY) * partialTicks;
         double z = target.lastRenderZ + (target.getZ() - target.lastRenderZ) * partialTicks;
         Box boundingBox = target.getBoundingBox();
         double padding = 0.0;
         if (HitBoxes.get().isEnabled() && target instanceof PlayerEntity) {
            padding = HitBoxes.get().size.getValue().floatValue();
         }

         double minX = boundingBox.minX - target.getX() + x - padding - cameraPos.x;
         double minY = boundingBox.minY - target.getY() + y - padding - cameraPos.y;
         double minZ = boundingBox.minZ - target.getZ() + z - padding - cameraPos.z;
         double maxX = boundingBox.maxX - target.getX() + x + padding - cameraPos.x;
         double maxY = boundingBox.maxY - target.getY() + y + padding - cameraPos.y;
         double maxZ = boundingBox.maxZ - target.getZ() + z + padding - cameraPos.z;
         int baseColor = target instanceof AbstractClientPlayerEntity p && Client.get().friendManager().isFriend(p.getNameForScoreboard())
            ? ColorUtil.GREEN
            : ColorUtil.getClientColor1(1);
         int[] gradientColors = new int[]{
            ColorUtil.gradient(baseColor, baseColor, 0, 7),
            ColorUtil.gradient(baseColor, baseColor, 90, 7),
            ColorUtil.gradient(baseColor, baseColor, 180, 7),
            ColorUtil.gradient(baseColor, baseColor, 270, 7)
         };
         Matrix4f matrix = matrices.peek().getPositionMatrix();
         VertexConsumer fillBuffer = immediate.getBuffer(BOX_FILL_LAYER);
         drawBoxFill(fillBuffer, matrix, minX, minY, minZ, maxX, maxY, maxZ, gradientColors, 10);
         VertexConsumer lineBuffer = immediate.getBuffer(BOX_LINE_LAYER);
         drawBoxOutline(lineBuffer, matrix, minX, minY, minZ, maxX, maxY, maxZ, gradientColors, 255, 0.12, 0.08);
      }
   }

   public static void drawBoxFill(
      VertexConsumer buffer, Matrix4f matrix, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int[] colors, int fillAlpha
   ) {
      int c0 = ColorUtil.replAlpha(colors[0], fillAlpha);
      int c1 = ColorUtil.replAlpha(colors[1], fillAlpha);
      int c2 = ColorUtil.replAlpha(colors[2], fillAlpha);
      int c3 = ColorUtil.replAlpha(colors[3], fillAlpha);
      float x0 = (float)minX;
      float x1 = (float)maxX;
      float y0 = (float)minY;
      float y1 = (float)maxY;
      float z0 = (float)minZ;
      float z1 = (float)maxZ;
      buffer.vertex(matrix, x0, y0, z0).color(c0);
      buffer.vertex(matrix, x1, y0, z0).color(c1);
      buffer.vertex(matrix, x1, y0, z1).color(c2);
      buffer.vertex(matrix, x0, y0, z1).color(c3);
      buffer.vertex(matrix, x0, y1, z0).color(c0);
      buffer.vertex(matrix, x0, y1, z1).color(c3);
      buffer.vertex(matrix, x1, y1, z1).color(c2);
      buffer.vertex(matrix, x1, y1, z0).color(c1);
      buffer.vertex(matrix, x0, y0, z1).color(c3);
      buffer.vertex(matrix, x1, y0, z1).color(c2);
      buffer.vertex(matrix, x1, y1, z1).color(c2);
      buffer.vertex(matrix, x0, y1, z1).color(c3);
      buffer.vertex(matrix, x1, y0, z0).color(c1);
      buffer.vertex(matrix, x0, y0, z0).color(c0);
      buffer.vertex(matrix, x0, y1, z0).color(c0);
      buffer.vertex(matrix, x1, y1, z0).color(c1);
      buffer.vertex(matrix, x0, y0, z0).color(c0);
      buffer.vertex(matrix, x0, y0, z1).color(c3);
      buffer.vertex(matrix, x0, y1, z1).color(c3);
      buffer.vertex(matrix, x0, y1, z0).color(c0);
      buffer.vertex(matrix, x1, y0, z1).color(c2);
      buffer.vertex(matrix, x1, y0, z0).color(c1);
      buffer.vertex(matrix, x1, y1, z0).color(c1);
      buffer.vertex(matrix, x1, y1, z1).color(c2);
   }

   public static void drawBoxOutline(
      VertexConsumer buffer,
      Matrix4f matrix,
      double minX,
      double minY,
      double minZ,
      double maxX,
      double maxY,
      double maxZ,
      int[] colors,
      int outlineAlpha,
      double dashLength,
      double gapLength
   ) {
      int[] c = new int[4];

      for (int i = 0; i < 4; i++) {
         c[i] = ColorUtil.replAlpha(colors[i], outlineAlpha);
      }

      drawDashedLineSegment(buffer, matrix, minX, minY, minZ, maxX, minY, minZ, c[0], c[1], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, maxX, minY, minZ, maxX, minY, maxZ, c[1], c[2], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, maxX, minY, maxZ, minX, minY, maxZ, c[2], c[3], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, c[3], c[0], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, minX, maxY, minZ, maxX, maxY, minZ, c[0], c[1], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, maxX, maxY, minZ, maxX, maxY, maxZ, c[1], c[2], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, maxX, maxY, maxZ, minX, maxY, maxZ, c[2], c[3], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, minX, maxY, maxZ, minX, maxY, minZ, c[3], c[0], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, c[0], c[0], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, c[1], c[1], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, c[2], c[2], dashLength, gapLength);
      drawDashedLineSegment(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, c[3], c[3], dashLength, gapLength);
   }

   public static void drawDashedLineSegment(
      VertexConsumer buffer,
      Matrix4f matrix,
      double x1,
      double y1,
      double z1,
      double x2,
      double y2,
      double z2,
      int color1,
      int color2,
      double dashLength,
      double gapLength
   ) {
      double dx = x2 - x1;
      double dy = y2 - y1;
      double dz = z2 - z1;
      double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (!(length < 0.001)) {
         double unitX = dx / length;
         double unitY = dy / length;
         double unitZ = dz / length;
         int r1 = color1 >> 16 & 0xFF;
         int g1 = color1 >> 8 & 0xFF;
         int b1 = color1 & 0xFF;
         int a1 = color1 >> 24 & 0xFF;
         int r2 = color2 >> 16 & 0xFF;
         int g2 = color2 >> 8 & 0xFF;
         int b2 = color2 & 0xFF;
         int a2 = color2 >> 24 & 0xFF;
         double segmentLength = dashLength + gapLength;

         for (double currentPos = 0.0; currentPos < length; currentPos += segmentLength) {
            double dashEnd = Math.min(currentPos + dashLength, length);
            if (dashEnd > currentPos) {
               double startX = x1 + unitX * currentPos;
               double startY = y1 + unitY * currentPos;
               double startZ = z1 + unitZ * currentPos;
               double endX = x1 + unitX * dashEnd;
               double endY = y1 + unitY * dashEnd;
               double endZ = z1 + unitZ * dashEnd;
               double t = currentPos / length;
               int r = (int)(r1 + (r2 - r1) * t);
               int g = (int)(g1 + (g2 - g1) * t);
               int b = (int)(b1 + (b2 - b1) * t);
               int a = (int)(a1 + (a2 - a1) * t);
               buffer.vertex(matrix, (float)startX, (float)startY, (float)startZ).color(r, g, b, a);
               t = dashEnd / length;
               r = (int)(r1 + (r2 - r1) * t);
               g = (int)(g1 + (g2 - g1) * t);
               b = (int)(b1 + (b2 - b1) * t);
               a = (int)(a1 + (a2 - a1) * t);
               buffer.vertex(matrix, (float)endX, (float)endY, (float)endZ).color(r, g, b, a);
            }
         }
      }
   }
}
