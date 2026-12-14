package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import ru.avdeeeeeva.manager.event_impl.BlockUpdateEvent;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BlockListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;
import ru.avdeeeeeva.utils.other.ScanOrder;

@ModuleInfo(
   name = "Block Notifier",
   category = Category.RENDER,
   subcategory = Subcategory.WORLD,
   desc = "Sends a sound and notification when selected blocks are found"
)
@Environment(EnvType.CLIENT)
public class BlockNotifier extends Module {
   private static final int CHUNKS_PER_TICK = 6;
   public final BlockListSetting blocks = new BlockListSetting(this, "Block List");
   public final BooleanSetting toast = new BooleanSetting(this, "HUD Notification", true);
   public final BooleanSetting chat = new BooleanSetting(this, "Chat Notification", true);
   public final BooleanSetting sound = new BooleanSetting(this, "Sound", true);
   public final SliderSetting soundPitch = new SliderSetting(this, "Pitch", 1.2F, 0.5F, 2.0F, 0.1F).setVisible(() -> this.sound.getValue());
   private final Set<ChunkPos> scanned = ConcurrentHashMap.newKeySet();
   private final Set<BlockPos> notified = ConcurrentHashMap.newKeySet();
   private Set<Block> targets = Set.of();
   private int targetsHash;
   private int idsHash = Integer.MIN_VALUE;
   private Set<Block> resolved = Set.of();
   private int pruneTicks;
   private long lastSound;

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.reset();
   }

   private void reset() {
      this.scanned.clear();
      this.notified.clear();
   }

   @EventHandler
   public void onBlockUpdate(BlockUpdateEvent event) {
      BlockState state = event.getState();
      if (state != null && this.targets.contains(state.getBlock())) {
         BlockPos pos = event.getPos().toImmutable();
         if (this.notified.add(pos)) {
            Map<Block, List<BlockPos>> found = new LinkedHashMap<>();
            found.computeIfAbsent(state.getBlock(), b -> new ArrayList<>()).add(pos);
            this.announce(found);
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         int ids = this.blocks.getIds().hashCode() * 31 + this.blocks.getIds().size();
         if (ids != this.idsHash) {
            this.idsHash = ids;
            this.resolved = Set.copyOf(this.blocks.resolveBlocks());
         }

         Set<Block> resolved = this.resolved;
         if (resolved.hashCode() != this.targetsHash) {
            this.targets = resolved;
            this.targetsHash = resolved.hashCode();
            this.scanned.clear();
         }

         if (!this.targets.isEmpty()) {
            int radius = Math.max(2, mc.options.getClampedViewDistance());
            if (++this.pruneTicks >= 40) {
               this.pruneTicks = 0;
               ChunkPos c = mc.player.getChunkPos();
               int limit = radius + 3;
               this.scanned.removeIf(cpx -> Math.max(Math.abs(cpx.x - c.x), Math.abs(cpx.z - c.z)) > limit);
               this.notified
                  .removeIf(p -> Math.max(Math.abs((p.getX() >> 4) - c.x), Math.abs((p.getZ() >> 4) - c.z)) > limit);
            }

            int done = 0;

            for (ChunkPos cp : ScanOrder.around(radius)) {
               if (done >= 6) {
                  break;
               }

               if (!this.scanned.contains(cp) && mc.world.isChunkLoaded(cp.x, cp.z)) {
                  WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z, false);
                  if (chunk != null) {
                     this.scanned.add(cp);
                     done++;
                     Map<Block, List<BlockPos>> found = this.scan(chunk);
                     if (!found.isEmpty()) {
                        this.announce(found);
                     }
                  }
               }
            }
         }
      }
   }

   private Map<Block, List<BlockPos>> scan(WorldChunk chunk) {
      Map<Block, List<BlockPos>> found = new LinkedHashMap<>();
      ChunkSection[] sections = chunk.getSectionArray();
      int startX = chunk.getPos().getStartX();
      int startZ = chunk.getPos().getStartZ();
      Set<Block> current = this.targets;

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         if (section != null && !section.isEmpty() && section.hasAny(s -> current.contains(s.getBlock()))) {
            int startY = chunk.getBottomY() + (i << 4);

            for (int y = 0; y < 16; y++) {
               for (int x = 0; x < 16; x++) {
                  for (int z = 0; z < 16; z++) {
                     BlockState state = section.getBlockState(x, y, z);
                     if (!state.isAir() && current.contains(state.getBlock())) {
                        BlockPos pos = new BlockPos(startX + x, startY + y, startZ + z);
                        if (this.notified.add(pos)) {
                           found.computeIfAbsent(state.getBlock(), b -> new ArrayList<>()).add(pos);
                        }
                     }
                  }
               }
            }
         }
      }

      return found;
   }

   private void announce(Map<Block, List<BlockPos>> found) {
      for (Entry<Block, List<BlockPos>> entry : found.entrySet()) {
         Block block = entry.getKey();
         List<BlockPos> positions = entry.getValue();
         BlockPos first = positions.get(0);
         String name = block.getName().getString().replace(" Wall ", " ");
         String coords = first.getX() + ", " + first.getY() + ", " + first.getZ();
         String more = positions.size() > 1 ? " (+" + (positions.size() - 1) + " more)" : "";
         if (this.toast.getValue()) {
            ItemStack icon = new ItemStack(block.asItem());
            NotificationManager.send(name + " found at " + coords + more, NotificationManager.Type.INFO, icon, 5000L);
         }

         if (this.chat.getValue()) {
            ChatUtils.addFoundMessage("Block Notifier", name + more, coords);
         }
      }

      long now = System.currentTimeMillis();
      if (this.sound.getValue() && mc.player != null && now - this.lastSound > 150L) {
         this.lastSound = now;
         mc.player.playSound((SoundEvent)SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0F, this.soundPitch.getValue());
      }
   }
}
