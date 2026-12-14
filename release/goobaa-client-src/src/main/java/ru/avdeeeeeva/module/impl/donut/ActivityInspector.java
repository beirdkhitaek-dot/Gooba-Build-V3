package ru.avdeeeeeva.module.impl.donut;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.LightData;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.joml.Matrix4f;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.other.ScanOrder;
import ru.avdeeeeeva.utils.render.ChunkAreaRenderer;

@ModuleInfo(
   name = "Activity Inspector",
   category = Category.DONUT,
   subcategory = Subcategory.TRACKERS,
   desc = "NOT OURS , Detects light updates below 0 , normally in addons!"
)
@Environment(EnvType.CLIENT)
public class ActivityInspector extends Module {
   private static final int OUTLINE_COLOR = 9109504;
   private static final int ALERT_MIN_Y = -64;
   private static final int BASE_CEILING_Y = 62;
   private static final int UPDATE_CUTOFF_Y = 1;
   private static final double PLANE_Y = 60.0;
   private static final Identifier REDSTONE = Identifier.ofVanilla("textures/item/redstone.png");
   private static final RenderPipeline ICON_PIPELINE = RenderPipelines.register(
      RenderPipeline.builder(new Snippet[]{RenderPipelines.POSITION_TEX_COLOR_SNIPPET})
         .withLocation(Identifier.of("client", "activity_icon"))
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withDepthWrite(false)
         .withBlend(BlendFunction.TRANSLUCENT)
         .build()
   );
   private static final RenderLayer ICON_LAYER = RenderLayer.of(
      "goobaa_activity_icon", RenderSetup.builder(ICON_PIPELINE).texture("Sampler0", REDSTONE).translucent().expectedBufferSize(4096).build()
   );
   public final SliderSetting alpha = new SliderSetting(this, "Alpha", 200.0F, 0.0F, 255.0F, 1.0F);
   public final BooleanSetting showIcon = new BooleanSetting(this, "Redstone Icon", true);
   public final BooleanSetting chatNotify = new BooleanSetting(this, "Chat Notification", true);
   public final BooleanSetting toastNotify = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   public final BooleanSetting kickOnFlag = new BooleanSetting(this, "Kick On Flag", false);
   private final ConcurrentLinkedQueue<ActivityInspector.Pending> queue = new ConcurrentLinkedQueue<>();
   private final Set<ChunkPos> flagged = new HashSet<>();
   private final ChunkAreaRenderer areaRenderer = new ChunkAreaRenderer();
   private ClientWorld world;

   @Override
   protected void onEnable() {
      this.flagged.clear();
      this.queue.clear();
      this.world = mc.world;
   }

   @Override
   protected void onDisable() {
      this.flagged.clear();
      this.queue.clear();
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!event.isSend()) {
         if (event.getPacket() instanceof ChunkDataS2CPacket chunk && chunk.getLightData() != null) {
            this.queue.offer(new ActivityInspector.Pending(chunk.getChunkX(), chunk.getChunkZ(), chunk.getLightData(), false));
         } else if (event.getPacket() instanceof LightUpdateS2CPacket light && light.getData() != null) {
            this.queue.offer(new ActivityInspector.Pending(light.getChunkX(), light.getChunkZ(), light.getData(), true));
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != this.world) {
         this.world = mc.world;
         this.flagged.clear();
         this.queue.clear();
      }

      if (mc.world != null && mc.player != null) {
         if (mc.player.getY() < 0.0) {
            this.queue.clear();
         } else {
            int bottomSection = mc.world.getBottomSectionCoord();
            int drained = 0;

            ActivityInspector.Pending p;
            while (drained++ < 4096 && (p = this.queue.poll()) != null) {
               ChunkPos cp = new ChunkPos(p.x(), p.z());
               if (!this.flagged.contains(cp) && this.suspicious(p, bottomSection)) {
                  this.flag(cp);
               }
            }

            if (mc.player.age % 40 == 0) {
               this.flagged.removeIf(cpx -> !ScanOrder.inRenderDistance(cpx));
            }
         }
      }
   }

   private boolean suspicious(ActivityInspector.Pending p, int bottomSection) {
      LightData data = p.data();
      BitSet inited = data.getInitedSky();
      List<byte[]> nibbles = data.getSkyNibbles();
      int payload = 0;

      for (int i = 0; i < inited.length(); i++) {
         if (inited.get(i)) {
            byte[] arr = payload < nibbles.size() ? nibbles.get(payload) : null;
            payload++;
            int bottomY = (bottomSection + i - 1) * 16;
            int topY = bottomY + 15;
            int kind = classify(arr);
            if (kind == 1 && topY >= -64 && topY < 62) {
               return true;
            }

            if (p.update() && kind != 0 && bottomY < 1) {
               return true;
            }
         }
      }

      if (p.update()) {
         BitSet blockInited = data.getInitedBlock();
         List<byte[]> blockNibbles = data.getBlockNibbles();
         int idx = 0;

         for (int ix = 0; ix < blockInited.length(); ix++) {
            if (blockInited.get(ix)) {
               byte[] arrx = idx < blockNibbles.size() ? blockNibbles.get(idx) : null;
               idx++;
               if ((bottomSection + ix - 1) * 16 < 1 && classify(arrx) != 0) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static int classify(byte[] nibbles) {
      if (nibbles != null && nibbles.length == 2048) {
         boolean zero = true;
         boolean max = true;

         for (byte b : nibbles) {
            if (b != 0) {
               zero = false;
            }

            if (b != -1) {
               max = false;
            }

            if (!zero && !max) {
               return 0;
            }
         }

         return zero ? 1 : 2;
      } else {
         return 0;
      }
   }

   private void flag(ChunkPos cp) {
      this.flagged.add(cp);
      String coords = cp.getCenterX() + ", " + cp.getCenterZ();
      if (this.toastNotify.getValue()) {
         NotificationManager.send("Activity found at " + coords, NotificationManager.Type.WARNING, new ItemStack(Items.REDSTONE), 5000L);
      }

      if (this.chatNotify.getValue()) {
         ChatUtils.addFoundMessage("Activity Inspector", null, coords);
      }

      if (this.sound.getValue() && mc.player != null) {
         mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0F, 0.8F);
      }

      if (this.kickOnFlag.getValue() && mc.getNetworkHandler() != null) {
         this.queue.clear();
         mc.getNetworkHandler().getConnection().disconnect(Text.literal("[Activity Inspector] Activity found at " + coords));
      }
   }

   @EventHandler
   public void onRender3D(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         Set<ChunkPos> shown = new HashSet<>();

         for (ChunkPos cp : this.flagged) {
            if (ScanOrder.inRenderDistance(cp)) {
               shown.add(cp);
            }
         }

         int a = Math.round(this.alpha.getValue());
         this.areaRenderer.begin();
         if (!shown.isEmpty()) {
            this.areaRenderer.addCells(this, shown, 60.0, ColorUtil.replAlpha(9109504, a), true);
         }

         this.areaRenderer.draw(event.getMatrixStack());
         if (this.showIcon.getValue() && !shown.isEmpty()) {
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f m = event.getMatrixStack().peek().getPositionMatrix();
            Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            VertexConsumer vc = immediate.getBuffer(ICON_LAYER);
            float pulse = 0.85F + 0.15F * (float)Math.sin(System.currentTimeMillis() / 450.0);
            int ia = Math.max(0, Math.min(255, Math.round(150.0F * pulse * Math.min(1.0F, a / 200.0F + 0.3F))));
            float half = 3.5F;

            for (ChunkPos cpx : shown) {
               float cx = (float)(cpx.getStartX() + 8 - cam.x);
               float cz = (float)(cpx.getStartZ() + 8 - cam.z);
               float y = (float)(60.06 - cam.y);
               vc.vertex(m, cx - half, y, cz - half).texture(0.0F, 0.0F).color(255, 255, 255, ia);
               vc.vertex(m, cx - half, y, cz + half).texture(0.0F, 1.0F).color(255, 255, 255, ia);
               vc.vertex(m, cx + half, y, cz + half).texture(1.0F, 1.0F).color(255, 255, 255, ia);
               vc.vertex(m, cx + half, y, cz - half).texture(1.0F, 0.0F).color(255, 255, 255, ia);
            }

            immediate.draw(ICON_LAYER);
         }
      }
   }

   private record Pending(int x, int z, LightData data, boolean update) {
   }
}
