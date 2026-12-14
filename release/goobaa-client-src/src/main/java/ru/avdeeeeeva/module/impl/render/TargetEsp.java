package ru.avdeeeeeva.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.Util;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.avdeeeeeva.manager.event_impl.AttackEvent;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.MathUtil;

@ModuleInfo(
   name = "TargetESP",
   desc = "Displays an animated visual effect around the current combat target",
   category = Category.VISUALS,
   subcategory = Subcategory.INTERFACE
)
@Environment(EnvType.CLIENT)
public class TargetEsp extends Module {
   public ModeSetting targetMode = new ModeSetting(this, "Target Mode", "Raycast", "Attack");
   public SliderSetting timeout = new SliderSetting(this, "Timeout", 3.0F, 0.1F, 10.0F, 0.1F).setVisible(() -> this.targetMode.is("Attack"));
   public ModeSetting type = new ModeSetting(this, "Mode", "Ghosts", "Image", "Ring", "Donut", "Cubes");
   public ModeSetting typeGhost = new ModeSetting(this, "Ghost type", "1", "2", "3", "4").setVisible(() -> this.type.is("Ghosts"));
   public ModeSetting typeImages = new ModeSetting(this, "Image Type", "1").setVisible(() -> this.type.is("Image"));
   public SliderSetting speed = new SliderSetting(this, "Ghost speed", 900.0F, 400.0F, 1500.0F, 50.0F).setVisible(() -> this.type.is("Ghosts"));
   public SliderSetting sizeGlow = new SliderSetting(this, "Glow Strength", 0.35F, 0.1F, 0.75F, 0.05F).setVisible(() -> this.type.is("Ghosts"));
   public SliderSetting sizeGlowOFF = new SliderSetting(this, "Glow size", 0.7F, 0.1F, 2.0F, 0.05F).setVisible(() -> this.type.is("Ghosts"));
   public SliderSetting speed_2 = new SliderSetting(this, "Image Speed", 1000.0F, 500.0F, 3000.0F, 100.0F).setVisible(() -> this.type.is("Image"));
   public SliderSetting size_2 = new SliderSetting(this, "Image Size", 1.0F, 0.25F, 3.0F, 0.05F).setVisible(() -> this.type.is("Image"));
   public SliderSetting ringSpeed = new SliderSetting(this, "Ring speed", 1800.0F, 600.0F, 4000.0F, 100.0F).setVisible(() -> this.type.is("Ring"));
   public SliderSetting bublikSpeed = new SliderSetting(this, "Donut Speed", 1400.0F, 600.0F, 4000.0F, 100.0F).setVisible(() -> this.type.is("Donut"));
   public SliderSetting bublikSize = new SliderSetting(this, "Donut Size", 1.0F, 0.5F, 2.5F, 0.05F).setVisible(() -> this.type.is("Donut"));
   private final BufferAllocator boxAllocator = new BufferAllocator(262144);
   public Entity target = null;
   private Entity attackedTarget;
   private long attackExpiresAt;
   public Animation alpha = new Animation();
   public Animation alpha_2 = new Animation();
   private float animationNurik = 0.0F;
   private long currentTimeSpirits = 0L;
   private static final RenderPipeline RING_FILL_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "ring_esp_fill"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderPipeline RING_LINE_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "ring_esp_line"))
         .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.LIGHTNING)
         .build()
   );
   private static final RenderLayer RING_FILL_LAYER = RenderLayer.of(
      "ring_esp_fill", RenderSetup.builder(RING_FILL_PIPELINE).expectedBufferSize(65536).build()
   );
   private static final RenderLayer RING_LINE_LAYER = RenderLayer.of(
      "ring_esp_line", RenderSetup.builder(RING_LINE_PIPELINE).expectedBufferSize(16384).build()
   );
   public static final RenderPipeline ROMB_ESP_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation("pipeline/wtex")
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
         .withSampler("Sampler0")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .build()
   );
   public static final Function<Identifier, RenderLayer> ROMB_ESP = Util.memoize(texture -> {
      RenderSetup setup = RenderSetup.builder(ROMB_ESP_PIPELINE).texture("Sampler0", texture).translucent().expectedBufferSize(1536).build();
      return RenderLayer.of("wtex", setup);
   });

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      this.boxAllocator.clear();
      this.target = null;
      this.attackedTarget = null;
      this.attackExpiresAt = 0L;
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (this.targetMode.is("Attack") && this.supportedTarget(event.getTarget())) {
         this.attackedTarget = event.getTarget();
         this.attackExpiresAt = System.currentTimeMillis() + Math.round(this.timeout.getValue() * 1000.0F);
      }
   }

   @EventHandler
   public void onRender(EventRender3D e) {
      this.alpha.update();
      if (mc.world != null && mc.player != null) {
         Entity currentTarget = this.resolveTarget();
         if (currentTarget != null) {
            this.target = currentTarget;
         }

         this.alpha.run(currentTarget != null ? 1.0 : 0.0, 0.15F, Easings.SINE_OUT);
         float alphaPC = this.alpha.get();
         if (currentTarget == null && alphaPC <= 0.001F) {
            this.target = null;
         }

         Immediate immediate = VertexConsumerProvider.immediate(this.boxAllocator);
         if (alphaPC > 0.001F && this.target != null && this.type.is("Ghosts") && this.typeGhost.is("2")) {
            long currentTime = System.currentTimeMillis();
            if (this.currentTimeSpirits == 0L) {
               this.currentTimeSpirits = currentTime;
            }

            long timeDiff = currentTime - this.currentTimeSpirits;
            if (timeDiff > 0L) {
               this.animationNurik = this.animationNurik + (float)(5L * timeDiff) / (float)this.speed.getValue().longValue();
            }

            this.currentTimeSpirits = currentTime;
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            double x = lerpedPos.x - cameraPos.x;
            double y = lerpedPos.y - cameraPos.y;
            double z = lerpedPos.z - cameraPos.z;
            alphaPC = (float)this.alpha.getValue();
            this.alpha_2.update();
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            this.alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            float atts = this.alpha_2.get();
            int fadeColor = ColorUtil.fade(1);
            int redColor = ColorUtil.getColor(200, 70, 70, (int)(255.0F * alphaPC));
            int baseColor = ColorUtil.overCol(ColorUtil.multAlpha(fadeColor, alphaPC), redColor, atts);
            int n2 = 3;
            int n3 = 12;
            int n4 = 3 * n2;
            matrices.push();
            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < n4; i += n2) {
               for (int j = 0; j < n3; j++) {
                  float f2 = this.animationNurik + j * 0.1F;
                  float f3 = 0.6F;
                  float f4 = 0.4F;
                  int n5 = (int)Math.pow(i, 2.0);
                  matrices.push();
                  double particleX = x + f3 * Math.sin(f2 + n5);
                  double particleY = y + f4 + 0.3F * Math.sin(this.animationNurik + j * 0.2F) + 0.2F * i;
                  double particleZ = z + f3 * Math.cos(f2 - n5);
                  matrices.translate(particleX, particleY, particleZ);
                  float scale = (0.006F + j / 2000.0F) * alphaPC;
                  matrices.scale(scale, scale, scale);
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
                  Matrix4f matrix = matrices.peek().getPositionMatrix();
                  VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));
                  int n7 = -20;
                  int n8 = 35;
                  consumer.vertex(matrix, n7, n7 + n8, 0.0F)
                     .color(baseColor)
                     .texture(0.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7 + n8, 0.0F)
                     .color(baseColor)
                     .texture(1.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7, 0.0F)
                     .color(baseColor)
                     .texture(1.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7, n7, 0.0F)
                     .color(baseColor)
                     .texture(0.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  n7 = (int)(-20.0F - 20.0F * this.sizeGlowOFF.getValue());
                  n8 = (int)(35.0F + 40.0F * this.sizeGlowOFF.getValue());
                  consumer.vertex(matrix, n7, n7 + n8, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(0.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7 + n8, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(1.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(1.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7, n7, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(0.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  matrices.pop();
               }
            }

            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Ghosts") && this.typeGhost.is("4")) {
            long currentTimex = System.currentTimeMillis();
            if (this.currentTimeSpirits == 0L) {
               this.currentTimeSpirits = currentTimex;
            }

            long timeDiff = currentTimex - this.currentTimeSpirits;
            if (timeDiff > 0L) {
               this.animationNurik = this.animationNurik + (float)(5L * timeDiff) / (float)this.speed.getValue().longValue();
            }

            this.currentTimeSpirits = currentTimex;
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            double x = lerpedPos.x - cameraPos.x;
            double y = lerpedPos.y - cameraPos.y;
            double z = lerpedPos.z - cameraPos.z;
            alphaPC = (float)this.alpha.getValue();
            this.alpha_2.update();
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            this.alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            float atts = this.alpha_2.get();
            int fadeColor = ColorUtil.fade(1);
            int redColor = ColorUtil.getColor(200, 70, 70, (int)(255.0F * alphaPC));
            int baseColor = ColorUtil.overCol(ColorUtil.multAlpha(fadeColor, alphaPC), redColor, atts);
            int n2 = 3;
            int n3 = 24;
            int n4 = 3 * n2;
            matrices.push();
            Camera camera = mc.gameRenderer.getCamera();

            for (int i = 0; i < n4; i += n2) {
               for (int j = 0; j < n3; j++) {
                  float f2 = this.animationNurik + j * 0.05F;
                  float f3 = this.target.getWidth();
                  float f4 = 0.45F;
                  int n5 = (int)Math.pow(i, 2.0);
                  matrices.push();
                  double particleX = x + f3 * Math.sin(f2 + n5);
                  double particleY = y + f4 + 0.1F * Math.sin(this.animationNurik + j * 0.1F) + 0.2F * i;
                  double particleZ = z + f3 * Math.cos(f2 - n5);
                  matrices.translate(particleX, particleY, particleZ);
                  float scale = (0.009F + j / 2000.0F) * alphaPC;
                  matrices.scale(scale, scale, scale);
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw()));
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
                  Matrix4f matrix = matrices.peek().getPositionMatrix();
                  VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));
                  int n7 = -12;
                  int n8 = 16;
                  consumer.vertex(matrix, n7, n7 + n8, 0.0F)
                     .color(baseColor)
                     .texture(0.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7 + n8, 0.0F)
                     .color(baseColor)
                     .texture(1.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7, 0.0F)
                     .color(baseColor)
                     .texture(1.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7, n7, 0.0F)
                     .color(baseColor)
                     .texture(0.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  n7 = (int)(-12.0F - 20.0F * this.sizeGlowOFF.getValue());
                  n8 = (int)(16.0F + 40.0F * this.sizeGlowOFF.getValue());
                  consumer.vertex(matrix, n7, n7 + n8, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(0.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7 + n8, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(1.0F, 1.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7 + n8, n7, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(1.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  consumer.vertex(matrix, n7, n7, 0.0F)
                     .color(ColorUtil.replAlpha(baseColor, alphaPC * this.sizeGlow.getValue()))
                     .texture(0.0F, 0.0F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(15728880)
                     .normal(0.0F, 0.0F, 1.0F);
                  matrices.pop();
               }
            }

            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Ghosts") && this.typeGhost.is("1")) {
            long speed_f = this.speed.getValue().longValue();
            long currentTimexx = System.currentTimeMillis();
            if (this.currentTimeSpirits == 0L) {
               this.currentTimeSpirits = currentTimexx;
            }

            long timeDiff = currentTimexx - this.currentTimeSpirits;
            if (timeDiff > 0L) {
               this.animationNurik += (float)(5L * timeDiff) / (float)speed_f;
            }

            this.currentTimeSpirits = currentTimexx;
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(0), alphaPC), redColor, hurtPC);
            int color2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(90), alphaPC), redColor, hurtPC);
            int color3 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(180), alphaPC), redColor, hurtPC);
            int color4 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(360), alphaPC), redColor, hurtPC);
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            long time = System.currentTimeMillis();
            double speed = (double)time / speed_f;
            float radius = this.target.getWidth() + 0.25F - 0.25F * alphaPC;
            int ghostCount = 3;
            int cound = 10;

            for (int i = 0; i < ghostCount; i++) {
               for (int s = 0; s < cound; s++) {
                  matrices.push();
                  float f2 = this.animationNurik + s * 0.1F;
                  double angle = speed + i * ((Math.PI * 2) / ghostCount);
                  double offX = Math.cos(angle + f2) * radius;
                  double offZ = Math.sin(angle + f2) * radius;
                  double offY = Math.sin(speed + i) * 0.6 + 0.15 * Math.sin(speed + s * 0.11F);
                  matrices.translate(
                     lerpedPos.x - cameraPos.x + offX,
                     lerpedPos.y - cameraPos.y + this.target.getHeight() / 2.0F + offY,
                     lerpedPos.z - cameraPos.z + offZ
                  );
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
                  float scale = (0.12F + s / 40.0F) * 1.25F * alphaPC;
                  matrices.scale(scale, scale, scale);
                  Matrix4f matrix = matrices.peek().getPositionMatrix();
                  VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));
                  drawGradientQuad(consumer, matrix, color, color2, color3, color4, (int)(255.0F * alphaPC));
                  scale = (0.12F + s / 40.0F) * (100.0F * this.sizeGlowOFF.getValue()) / 10.0F * alphaPC;
                  matrices.scale(scale, scale, scale);
                  VertexConsumer consumer2 = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png")));
                  drawGradientQuad(consumer2, matrix, color, color2, color3, color4, (int)(255.0F * this.sizeGlow.getValue() * 1.0F * alphaPC));
                  matrices.pop();
               }
            }
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Ghosts") && this.typeGhost.is("3")) {
            long speed_fx = this.speed.getValue().longValue();
            long currentTimexxx = System.currentTimeMillis();
            if (this.currentTimeSpirits == 0L) {
               this.currentTimeSpirits = currentTimexxx;
            }

            long timeDiff = currentTimexxx - this.currentTimeSpirits;
            if (timeDiff > 0L) {
               this.animationNurik += (float)(5L * timeDiff) / (float)speed_fx;
            }

            this.currentTimeSpirits = currentTimexxx;
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(0), alphaPC), redColor, hurtPC);
            int color2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(90), alphaPC), redColor, hurtPC);
            int color3 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(180), alphaPC), redColor, hurtPC);
            int color4 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(360), alphaPC), redColor, hurtPC);
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            long time = System.currentTimeMillis();
            double speed = (double)time / speed_fx;
            float radius = this.target.getWidth() + 0.25F - 0.25F * alphaPC;
            int ghostCount = 3;
            int cound = 9;

            for (int i = 0; i < ghostCount; i++) {
               for (int s = 0; s < cound; s++) {
                  matrices.push();
                  float f2 = this.animationNurik + s * 0.1F;
                  double angle = speed + i * ((Math.PI * 2) / ghostCount);
                  double offX = Math.cos(angle + f2) * radius;
                  double offZ = Math.sin(angle + f2) * radius;
                  double offY = Math.sin(speed) * 0.7 + 0.2 * Math.sin(speed + s * 0.11F);
                  matrices.translate(
                     lerpedPos.x - cameraPos.x + offX,
                     lerpedPos.y - cameraPos.y + this.target.getHeight() / 2.0F + offY,
                     lerpedPos.z - cameraPos.z + offZ
                  );
                  matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                  matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
                  float scale = (0.12F + s / 50.0F) * 1.5F;
                  matrices.scale(scale, scale, scale);
                  Matrix4f matrix = matrices.peek().getPositionMatrix();
                  VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png")));
                  drawGradientQuad(consumer, matrix, color, color2, color3, color4, (int)(255.0F * alphaPC));
                  scale = (0.12F + s / 50.0F) * (100.0F * this.sizeGlowOFF.getValue()) / 10.0F;
                  matrices.scale(scale, scale, scale);
                  VertexConsumer consumer2 = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_2.png")));
                  drawGradientQuad(consumer2, matrix, color, color2, color3, color4, (int)(255.0F * this.sizeGlow.getValue() * 1.0F * alphaPC));
                  matrices.pop();
               }
            }
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Image")) {
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            this.alpha_2.update();
            this.alpha_2.run(hurtPC, 0.15F, Easings.SINE_OUT);
            int redColor = ColorUtil.getColor(185, 80, 80, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(0), alphaPC), redColor, this.alpha_2.get());
            int color2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(90), alphaPC), redColor, this.alpha_2.get());
            int color3 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(180), alphaPC), redColor, this.alpha_2.get());
            int color4 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(360), alphaPC), redColor, this.alpha_2.get());
            MatrixStack matrices = e.getMatrixStack();
            VertexConsumer consumer = immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/marker.png")));
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            double x = lerpedPos.x;
            double y = lerpedPos.y;
            double z = lerpedPos.z;
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            matrices.push();
            matrices.translate(x - cameraPos.x, y - cameraPos.y + this.target.getHeight() / 1.75F, z - cameraPos.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
            long currentTimeMillis = System.currentTimeMillis();
            float rotate = (float)MathUtil.clamps(0.0, 720.0, (Math.sin(currentTimeMillis / this.speed_2.getValue().doubleValue()) + 1.0) / 2.0 * 360.0 * 2.0);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotate));
            float size = this.size_2.getValue() - this.size_2.getValue() * 0.4F * this.alpha_2.get() + 0.8F - 0.8F * alphaPC;
            matrices.scale(size, size, 1.0F);
            Matrix4f bloomMatrix = matrices.peek().getPositionMatrix();
            drawGradientQuad(consumer, bloomMatrix, color, color2, color3, color4, (int)(255.0F * alphaPC));
            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Donut")) {
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 20));
            this.alpha_2.update();
            this.alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(0), alphaPC), redColor, this.alpha_2.get());
            int color2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(90), alphaPC), redColor, this.alpha_2.get());
            int color3 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(180), alphaPC), redColor, this.alpha_2.get());
            int color4 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(360), alphaPC), redColor, this.alpha_2.get());
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            double duration = this.bublikSpeed.getValue().doubleValue();
            double elapsed = System.currentTimeMillis() % duration;
            boolean down = elapsed > duration / 2.0;
            double raw = elapsed / (duration / 2.0);
            raw = down ? raw - 1.0 : 1.0 - raw;
            double progress = raw < 0.5 ? 2.0 * raw * raw : 1.0 - Math.pow(-2.0 * raw + 2.0, 2.0) / 2.0;
            float height = this.target.getHeight();
            float yBase = 0.12F + (float)progress * Math.max(0.2F, height - 0.24F);
            float direction = down ? -1.0F : 1.0F;
            double spin = System.currentTimeMillis() / (this.bublikSpeed.getValue().doubleValue() * 0.55);
            float radius = this.target.getWidth() - 0.15F;
            int count = (int)(80.0F * alphaPC);

            for (int layer = 2; layer >= 0; layer--) {
               float layerAlpha = alphaPC * (1.0F - layer * 0.28F);
               float yLayer = yBase + direction * layer * 0.075F;
               float radiusLayer = radius + layer * 0.025F;

               for (int i = 0; i < count; i++) {
                  float pc = (float)i / count;
                  double angle = pc * (float) (Math.PI * 2) + spin + layer * 0.18;
                  double x = Math.cos(angle) * radiusLayer;
                  double z = Math.sin(angle) * radiusLayer;
                  float size = (0.2F + layer * 0.018F) * this.bublikSize.getValue();
                  int localAlpha = (int)((layer == 0 ? 255 : 105) * layerAlpha);
                  if (layer == 0) {
                     matrices.push();
                     matrices.translate(
                        lerpedPos.x - cameraPos.x + x,
                        lerpedPos.y - cameraPos.y + yLayer,
                        lerpedPos.z - cameraPos.z + z
                     );
                     matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
                     matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
                     matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float)Math.toDegrees(-angle) + (float)(spin * 80.0)));
                     matrices.scale(size * 1.25F, size * 1.25F, size);
                     drawGradientQuad(
                        immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_3.png"))),
                        matrices.peek().getPositionMatrix(),
                        color,
                        color2,
                        color3,
                        color4,
                        localAlpha
                     );
                     matrices.pop();
                  }
               }
            }
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Ring")) {
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 10));
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            double duration = this.ringSpeed.getValue().doubleValue();
            double elapsed = System.currentTimeMillis() % duration;
            boolean side = elapsed > duration / 2.0;
            double raw = elapsed / (duration / 2.0);
            raw = side ? raw - 1.0 : 1.0 - raw;
            double progress = raw < 0.5 ? 2.0 * raw * raw : 1.0 - Math.pow(-2.0 * raw + 2.0, 2.0) / 2.0;
            float height2 = this.target.getHeight();
            double eased = height2 / 1.7 * (progress > 0.5 ? 1.0 - progress : progress) * (side ? -1 : 1) / 0.7;
            MatrixStack matrices = e.getMatrixStack();
            Vec3d lerpedPos = this.target.getLerpedPos(e.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            matrices.push();
            matrices.translate(
               lerpedPos.x - cameraPos.x, lerpedPos.y - cameraPos.y, lerpedPos.z - cameraPos.z
            );
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            float radius = this.target.getWidth() - 0.1F + 0.35F - 0.35F * alphaPC;
            float yBase = (float)(height2 * progress);
            float yTop = (float)(height2 * progress + eased);
            VertexConsumer fillBuf = immediate.getBuffer(RING_FILL_LAYER);

            for (int seg = 0; seg < 360; seg++) {
               float a0 = (float)Math.toRadians(seg);
               float a1 = (float)Math.toRadians(seg + 1);
               int c0 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(seg), alphaPC), redColor, hurtPC);
               int c1 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(seg), alphaPC), redColor, hurtPC);
               float x0 = (float)(Math.cos(a0) * radius);
               float z0 = (float)(Math.sin(a0) * radius);
               float x1 = (float)(Math.cos(a1) * radius);
               float z1 = (float)(Math.sin(a1) * radius);
               fillBuf.vertex(matrix, x0, yBase, z0).color(ColorUtil.replAlpha(c0, (int)(120.0F * alphaPC)));
               fillBuf.vertex(matrix, x1, yBase, z1).color(ColorUtil.replAlpha(c1, (int)(120.0F * alphaPC)));
               fillBuf.vertex(matrix, x1, yTop, z1).color(ColorUtil.replAlpha(c1, 0));
               fillBuf.vertex(matrix, x0, yTop, z0).color(ColorUtil.replAlpha(c0, 0));
            }

            VertexConsumer lineBuf = immediate.getBuffer(RING_LINE_LAYER);

            for (int seg = 0; seg < 360; seg++) {
               float a0 = (float)Math.toRadians(seg);
               float a1 = (float)Math.toRadians(seg + 1);
               int c = ColorUtil.multAlpha(ColorUtil.overCol(ColorUtil.multBright(ColorUtil.fade(1), 0.7F), redColor, hurtPC), alphaPC);
               lineBuf.vertex(matrix, (float)(Math.cos(a0) * radius), yBase, (float)(Math.sin(a0) * radius))
                  .color(ColorUtil.replAlpha(c, (int)(150.0F * alphaPC)));
               lineBuf.vertex(matrix, (float)(Math.cos(a1) * radius), yBase, (float)(Math.sin(a1) * radius))
                  .color(ColorUtil.replAlpha(c, (int)(150.0F * alphaPC)));
            }

            matrices.pop();
         }

         if (alphaPC > 0.001F && this.target != null && this.type.is("Cubes")) {
            int hurtTicks = this.hurtTime(this.target);
            float hurtPC = (float)Math.sin(hurtTicks * (Math.PI / 10));
            this.alpha_2.update();
            this.alpha_2.run(hurtPC, 0.1F, Easings.SINE_OUT);
            int redColor = ColorUtil.getColor(255, 100, 100, (int)(255.0F * alphaPC));
            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.fade(1), alphaPC), redColor, this.alpha_2.get());
            MatrixStack matrices = e.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d targetPos = this.target.getLerpedPos(e.getTickDelta());
            float time = (float)Math.cos(System.currentTimeMillis() / 2000.0) * 360.0F + this.alpha_2.get() * 20.0F;
            int cound = 12;
            float width = this.target.getWidth() * 1.5F;
            float sizeFI = (1.0F - 0.3F * this.alpha_2.get()) * alphaPC;
            Camera camera = mc.gameRenderer.getCamera();

            for (int ix = 0; ix < 360; ix += cound) {
               float val = 0.70000005F;
               float sin = (float)(Math.sin((float)Math.toRadians(ix + time)) * width * val);
               float cos = (float)(Math.cos((float)Math.toRadians(ix + time)) * width * val);
               double x = targetPos.x + sin;
               double z = targetPos.z + cos;
               double y = targetPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(ix));
               matrices.push();
               matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
               matrices.multiply(camera.getRotation());
               float gs = 0.6F * sizeFI;
               matrices.scale(gs, gs, gs);
               drawGradientQuad(
                  immediate.getBuffer(ROMB_ESP.apply(Identifier.of("client", "textures/visuals/particles_1.png"))),
                  matrices.peek().getPositionMatrix(),
                  ColorUtil.multAlpha(color, 0.3F),
                  ColorUtil.multAlpha(color, 0.3F),
                  ColorUtil.multAlpha(color, 0.3F),
                  ColorUtil.multAlpha(color, 0.3F),
                  (int)(alphaPC * 0.35F * 255.0F)
               );
               matrices.pop();
            }

            for (int ix = 0; ix < 360; ix += cound) {
               float val = 0.70000005F;
               float sin = (float)(Math.sin((float)Math.toRadians(ix + time)) * width * val);
               float cos = (float)(Math.cos((float)Math.toRadians(ix + time)) * width * val);
               double x = targetPos.x + sin;
               double z = targetPos.z + cos;
               double y = targetPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(ix));
               Vec3d cubePos = new Vec3d(x, y, z);
               Vector3f directionToTarget = new Vector3f(
                     (float)(targetPos.x - cubePos.x),
                     (float)(targetPos.y - cubePos.y),
                     (float)(targetPos.z - cubePos.z)
                  )
                  .normalize();
               matrices.push();
               matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
               matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), directionToTarget));
               Matrix4f matrix = matrices.peek().getPositionMatrix();
               float size = 0.06F * sizeFI;
               drawCubeFillTESP(immediate.getBuffer(RING_FILL_LAYER), matrix, size, ColorUtil.replAlpha(color, (int)(alphaPC * 0.2F * 255.0F)));
               matrices.pop();
            }

            for (int ix = 0; ix < 360; ix += cound) {
               float val = 0.70000005F;
               float sin = (float)(Math.sin((float)Math.toRadians(ix + time)) * width * val);
               float cos = (float)(Math.cos((float)Math.toRadians(ix + time)) * width * val);
               double x = targetPos.x + sin;
               double z = targetPos.z + cos;
               double y = targetPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(ix));
               Vec3d cubePos = new Vec3d(x, y, z);
               Vector3f directionToTarget = new Vector3f(
                     (float)(targetPos.x - cubePos.x),
                     (float)(targetPos.y - cubePos.y),
                     (float)(targetPos.z - cubePos.z)
                  )
                  .normalize();
               matrices.push();
               matrices.translate(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
               matrices.multiply(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), directionToTarget));
               Matrix4f matrix = matrices.peek().getPositionMatrix();
               float size = 0.06F * sizeFI;
               drawCubeOutlineTESP(immediate.getBuffer(RING_LINE_LAYER), matrix, size, ColorUtil.replAlpha(color, (int)(alphaPC * 255.0F)));
               matrices.pop();
            }
         }

         immediate.draw();
      }
   }

   private Entity resolveTarget() {
      if (!this.targetMode.is("Raycast")) {
         if (this.supportedTarget(this.attackedTarget) && System.currentTimeMillis() < this.attackExpiresAt) {
            return this.attackedTarget;
         } else {
            this.attackedTarget = null;
            this.attackExpiresAt = 0L;
            return null;
         }
      } else {
         this.attackedTarget = null;
         this.attackExpiresAt = 0L;
         return mc.crosshairTarget instanceof EntityHitResult hit && this.validRaycastTarget(hit.getEntity()) ? hit.getEntity() : null;
      }
   }

   private boolean supportedTarget(Entity entity) {
      return entity != null && entity != mc.player && (entity instanceof LivingEntity || entity instanceof EndCrystalEntity);
   }

   private boolean validRaycastTarget(Entity entity) {
      return this.supportedTarget(entity) && !entity.isRemoved() && entity.isAlive();
   }

   private int hurtTime(Entity entity) {
      return entity instanceof LivingEntity living ? living.hurtTime : 0;
   }

   @Override
   protected void onDisable() {
      this.target = null;
      this.attackedTarget = null;
      this.attackExpiresAt = 0L;
      super.onDisable();
   }

   private static void drawGradientQuad(VertexConsumer buffer, Matrix4f matrix, int color, int alpha) {
      int r = color >> 16 & 0xFF;
      int g = color >> 8 & 0xFF;
      int b = color & 0xFF;
   }

   private static void drawGradientQuad(VertexConsumer buffer, Matrix4f matrix, int color, int color2, int color3, int color4, int alpha) {
      buffer.vertex(matrix, -0.5F, -0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color, alpha))
         .texture(0.0F, 1.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
      buffer.vertex(matrix, 0.5F, -0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color2, alpha))
         .texture(1.0F, 1.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
      buffer.vertex(matrix, 0.5F, 0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color3, alpha))
         .texture(1.0F, 0.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
      buffer.vertex(matrix, -0.5F, 0.5F, 0.0F)
         .color(ColorUtil.replAlpha(color4, alpha))
         .texture(0.0F, 0.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(15728880)
         .normal(0.0F, 0.0F, 1.0F);
   }

   private static void drawCubeFillTESP(VertexConsumer buf, Matrix4f m, float s, int color) {
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
   }

   private static void drawCubeOutlineTESP(VertexConsumer buf, Matrix4f m, float s, int color) {
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, -s, -s, -s).color(color);
      buf.vertex(m, -s, s, -s).color(color);
      buf.vertex(m, s, -s, -s).color(color);
      buf.vertex(m, s, s, -s).color(color);
      buf.vertex(m, s, -s, s).color(color);
      buf.vertex(m, s, s, s).color(color);
      buf.vertex(m, -s, -s, s).color(color);
      buf.vertex(m, -s, s, s).color(color);
   }
}
