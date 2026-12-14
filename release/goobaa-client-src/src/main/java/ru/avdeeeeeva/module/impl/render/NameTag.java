package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.TextColor;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.TextFactoryEvent;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.combat.FakeLag;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.WaterMark;
import ru.avdeeeeeva.module.impl.utils.NameProtect;
import ru.avdeeeeeva.screen.XmasTheme;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.other.Projection;
import ru.avdeeeeeva.utils.render.Draw;
import ru.avdeeeeeva.utils.render.ItemRender;
import ru.avdeeeeeva.utils.render.font.Fonts;

@ModuleInfo(
   name = "Name Tags",
   category = Category.RENDER,
   subcategory = Subcategory.INTERFACE,
   desc = "Displays fixed-size entity names, health, armor, and held items"
)
@Environment(EnvType.CLIENT)
public class NameTag extends Module {
   private static final EquipmentSlot[] EQUIPMENT_ORDER = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND, EquipmentSlot.MAINHAND
   };
   public final BooleanSetting player = new BooleanSetting(this, "Players", true);
   public final BooleanSetting ignoreNaked = new BooleanSetting(this, "Ignore Unarmored Players", false).setVisible(this.player::getValue);
   public final BooleanSetting handItems = new BooleanSetting(this, "Held Items", true);
   public final BooleanSetting mobs = new BooleanSetting(this, "Mobs", true);
   public final BooleanSetting items = new BooleanSetting(this, "Dropped Items", true);
   public final BooleanSetting spawner = new BooleanSetting(this, "Spawner", false);
   public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.5F, 1.5F, 0.05F);
   public final ColorSetting background = new ColorSetting(this, "Background", ColorUtil.getColor(0, 0, 0, 190));
   public final BooleanSetting useTheme = new BooleanSetting(this, "Use Theme", true);
   public final SliderSetting blurStrength;
   public final SliderSetting armorSize;
   public final SliderSetting mainHandSize;
   public final SliderSetting offHandSize;
   private final List<NameTag.SpawnerTag> spawnerTags;
   private int spawnerScanTicks;

   public NameTag() {
      this.background.setVisible(() -> !this.useTheme.getValue());
      this.blurStrength = new SliderSetting(this, "Blur Strength", 0.5F, 0.0F, 1.0F, 0.05F);
      this.armorSize = new SliderSetting(this, "Armor Size", 1.0F, 0.5F, 2.0F, 0.05F);
      this.mainHandSize = new SliderSetting(this, "Main Hand Size", 1.0F, 0.5F, 2.0F, 0.05F).setVisible(this.handItems::getValue);
      this.offHandSize = new SliderSetting(this, "Off Hand Size", 1.0F, 0.5F, 2.0F, 0.05F).setVisible(this.handItems::getValue);
      this.spawnerTags = new ArrayList<>();
   }

   public static NameTag get() {
      return Instance.get(NameTag.class);
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.spawnerTags.clear();
      this.spawnerScanTicks = 0;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null) {
         if (this.spawner.getValue()) {
            if (++this.spawnerScanTicks >= 10) {
               this.spawnerScanTicks = 0;
               this.scanSpawners();
            }
         } else {
            this.spawnerTags.clear();
            this.spawnerScanTicks = 0;
         }
      }
   }

   @EventHandler(
      priority = 500
   )
   public void onDisplay(EventDisplay event) {
      if (mc.world != null && mc.player != null && mc.gameRenderer != null) {
         Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
         double maxDistanceSquared = 36864.0;
         List<Entity> renderEntities = new ArrayList<>();

         for (Entity entity : mc.world.getEntities()) {
            if (this.shouldRender(entity, maxDistanceSquared)) {
               renderEntities.add(entity);
            }
         }

         renderEntities.sort(Comparator.<Entity>comparingDouble(entityx -> cameraPos.squaredDistanceTo(entityx.getBoundingBox().getCenter())).reversed());

         for (Entity entityx : renderEntities) {
            Vec3d position = entityx.getLerpedPos(event.getPartialTicks()).add(0.0, entityx.getHeight() + 0.25, 0.0);
            Vec3d projection = Projection.worldSpaceToScreenSpace(position);
            if (!(projection.z <= 0.0) && !(projection.z >= 1.0)) {
               NameTag.TagData data = this.createTagData(entityx, (float)projection.x, (float)projection.y);
               if (data != null) {
                  this.renderTag(event.getDrawContext(), data);
                  Client.get().render2D().flushAll();
               }
            }
         }

         if (this.spawner.getValue()) {
            for (NameTag.SpawnerTag tag : new ArrayList<>(this.spawnerTags)) {
               this.renderSpawnerTag(tag);
               Client.get().render2D().flushAll();
            }
         }
      }
   }

   private boolean shouldRender(Entity entity, double maxDistanceSquared) {
      if (FakeLag.isRenderGhost(entity)
         || entity.isRemoved()
         || !entity.isAlive()
         || entity.isSpectator()
         || mc.player.squaredDistanceTo(entity) > maxDistanceSquared) {
         return false;
      } else if (entity == mc.player && mc.options.getPerspective().isFirstPerson()) {
         return false;
      } else if (entity instanceof PlayerEntity target) {
         return this.player.getValue()
            && (target.getCustomName() == null || !target.getCustomName().getString().startsWith("Ghost_"))
            && (!this.ignoreNaked.getValue() || hasArmor(target));
      } else {
         return entity instanceof LivingEntity ? this.mobs.getValue() : entity instanceof ItemEntity && this.items.getValue();
      }
   }

   private NameTag.TagData createTagData(Entity entity, float centerX, float anchorY) {
      String name = this.displayName(entity);
      TextFactoryEvent nameEvent = new TextFactoryEvent(name);
      nameEvent.hook();
      name = nameEvent.getText();
      if (name != null && !name.isBlank()) {
         float scale = this.size.getValue();
         float fontSize = 8.2F * scale;
         float horizontalPadding = 4.0F * scale;
         float verticalPadding = 2.0F * scale;
         float height = Fonts.interSemibold.getHeight(fontSize) + verticalPadding * 2.0F;
         String text = this.formattedText(entity, name);
         float width = Fonts.interSemibold.getWidth(text, fontSize) + horizontalPadding * 2.0F;
         float x = centerX - width * 0.5F;
         float y = anchorY - height;
         List<NameTag.EquipmentItem> equipment = this.equipment(entity);
         float itemSize = 8.0F * scale;
         float itemGap = 2.0F * scale;
         return new NameTag.TagData(text, equipment, centerX, x, y, width, height, fontSize, verticalPadding, itemSize, itemGap);
      } else {
         return null;
      }
   }

   private String formattedText(Entity entity, String name) {
      if (entity instanceof ItemEntity item) {
         ItemStack stack = item.getStack();
         String color = itemColor(stack);
         String count = stack.getCount() > 1 ? " §7x" + stack.getCount() : "";
         return color + stack.getName().getString() + count;
      } else {
         StringBuilder text = new StringBuilder();
         if (entity instanceof PlayerEntity target) {
            String prefix = this.playerPrefix(target);
            if (!prefix.isEmpty()) {
               text.append(prefix).append(' ');
            }
         }

         text.append("§f").append(name);
         if (entity instanceof LivingEntity living) {
            text.append(" §7[§#FF6E6E").append(String.format(Locale.ROOT, "%.1f", this.getHealth(living))).append("§7]");
         }

         return text.toString();
      }
   }

   private String playerPrefix(PlayerEntity target) {
      Text display = null;
      if (mc.getNetworkHandler() != null) {
         PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(target.getUuid());
         if (entry != null) {
            display = entry.getDisplayName();
         }
      }

      if (display == null) {
         display = target.getDisplayName();
      }

      if (display == null) {
         return "";
      } else {
         List<String[]> segments = new ArrayList<>();
         StringBuilder plain = new StringBuilder();
         display.visit((style, partx) -> {
            segments.add(new String[]{colorCode(style), partx});
            plain.append(partx);
            return Optional.empty();
         }, Style.EMPTY);
         int index = plain.indexOf(target.getName().getString());
         if (index <= 0) {
            return "";
         } else {
            StringBuilder prefix = new StringBuilder();
            int remaining = index;

            for (String[] segment : segments) {
               if (remaining <= 0) {
                  break;
               }

               String part = segment[1];
               int take = Math.min(remaining, part.length());
               if (take > 0) {
                  prefix.append(segment[0]).append(part, 0, take);
               }

               remaining -= take;
            }

            return prefix.toString().strip();
         }
      }
   }

   private static String colorCode(Style style) {
      TextColor color = style.getColor();
      return color == null ? "§f" : "§#" + String.format(Locale.ROOT, "%06X", color.getRgb() & 16777215);
   }

   private static String itemColor(ItemStack stack) {
      TextColor color = stack.getName().getStyle().getColor();
      return color != null
         ? "§#" + String.format(Locale.ROOT, "%06X", color.getRgb() & 16777215)
         : "§" + stack.getRarity().getFormatting().getCode();
   }

   private void drawBackground(float x, float y, float width, float height) {
      boolean theme = this.useTheme.getValue();
      int color = theme ? XmasTheme.hudPanel(WaterMark.backgroundColor()) : this.background.getValue();
      float alpha = (color >>> 24) / 255.0F;
      if (!(alpha <= 0.001F)) {
         float r = Math.min(height * 0.5F, height * 0.32F);
         Client.get()
            .render2D()
            .getBlurPipeline()
            .drawTintedBlur(x, y, width, height, alpha, new float[]{r, r, r, r}, color | 0xFF000000, 1.0F - this.blurStrength.getValue());
         if (theme) {
            int[] gradient = new int[]{
               WaterMark.gradientAt(0.0F, 0.0F, 1.0F),
               WaterMark.gradientAt(1.0F, 0.0F, 1.0F),
               WaterMark.gradientAt(1.0F, 1.0F, 1.0F),
               WaterMark.gradientAt(0.0F, 1.0F, 1.0F)
            };
            if ((gradient[0] | gradient[1] | gradient[2] | gradient[3]) != 0) {
               Draw.gradientRect(x, y, width, height, gradient, r);
            }
         }

         XmasTheme.hudSnow(x, y, width, height, Math.max(0.4F, height / 22.0F), 1.0F);
      }
   }

   private void renderTag(DrawContext context, NameTag.TagData data) {
      if (!data.equipment().isEmpty()) {
         float equipmentWidth = -data.itemGap();
         float largestSize = 0.0F;

         for (NameTag.EquipmentItem item : data.equipment()) {
            float itemSize = this.itemSize(data.itemSize(), item.slot());
            equipmentWidth += itemSize + data.itemGap();
            largestSize = Math.max(largestSize, itemSize);
         }

         float itemX = data.centerX() - equipmentWidth * 0.5F;
         float itemY = data.y() - largestSize * 0.5F - 2.0F * this.size.getValue();

         for (NameTag.EquipmentItem item : data.equipment()) {
            float itemSize = this.itemSize(data.itemSize(), item.slot());
            ItemRender.drawItemCenteredAntialiased(context, item.stack(), itemX + itemSize * 0.5F, itemY, itemSize / 16.0F, 1.0F);
            itemX += itemSize + data.itemGap();
         }
      }

      this.drawBackground(data.x(), data.y(), data.width(), data.height());
      float textWidth = Fonts.interSemibold.getWidth(data.text(), data.fontSize());
      float textX = data.centerX() - textWidth * 0.5F;
      float textY = data.y() + data.verticalPadding();
      Fonts.interSemibold.draw(data.text(), textX, textY, data.fontSize(), ColorUtil.getColor(255));
   }

   private List<NameTag.EquipmentItem> equipment(Entity entity) {
      if (!(entity instanceof LivingEntity living)) {
         return List.of();
      } else {
         ArrayList stacks = new ArrayList();

         for (EquipmentSlot slot : EQUIPMENT_ORDER) {
            if (this.handItems.getValue() || slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND) {
               ItemStack stack = living.getEquippedStack(slot);
               if (!stack.isEmpty()) {
                  stacks.add(new NameTag.EquipmentItem(stack, slot));
               }
            }
         }

         return stacks;
      }
   }

   private float itemSize(float baseSize, EquipmentSlot slot) {
      if (slot == EquipmentSlot.MAINHAND) {
         return baseSize * this.mainHandSize.getValue();
      } else {
         return slot == EquipmentSlot.OFFHAND ? baseSize * this.offHandSize.getValue() : baseSize * this.armorSize.getValue();
      }
   }

   private String displayName(Entity entity) {
      if (!(entity instanceof PlayerEntity target)) {
         return entity instanceof ItemEntity item ? item.getStack().getName().getString() : entity.getType().getName().getString();
      } else {
         String name = target.getName().getString();
         NameProtect protect = Client.get().moduleManager().get(NameProtect.class);
         if (protect != null && protect.isEnabled()) {
            boolean friend = Client.get().friendManager().isFriend(name);
            return protect.friends.getValue() && friend ? "Friend" : name.replace(mc.player.getName().getString(), protect.getProtectedName());
         } else {
            return name;
         }
      }
   }

   private float getHealth(LivingEntity entity) {
      float health = entity.getHealth() + entity.getAbsorptionAmount();
      if (entity instanceof PlayerEntity target && mc.world != null) {
         ScoreboardObjective objective = mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
         if (objective != null) {
            MutableText score = ReadableScoreboardScore.getFormattedScore(
               mc.world.getScoreboard().getScore(target, objective), objective.getNumberFormatOr(StyledNumberFormat.EMPTY)
            );

            try {
               health = Float.parseFloat(ColorUtil.removeFormatting(score.getString()));
            } catch (NumberFormatException var7) {
            }
         }
      }

      return health;
   }

   private void scanSpawners() {
      if (mc.world != null && mc.player != null) {
         List<NameTag.SpawnerTag> found = new ArrayList<>();
         Set<BlockPos> seen = new HashSet<>();
         ChunkPos center = mc.player.getChunkPos();
         int radius = Math.min(mc.options.getClampedViewDistance(), 8);

         for (int chunkX = center.x - radius; chunkX <= center.x + radius; chunkX++) {
            for (int chunkZ = center.z - radius; chunkZ <= center.z + radius; chunkZ++) {
               if (mc.world.isChunkLoaded(chunkX, chunkZ)) {
                  WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(chunkX, chunkZ, false);
                  if (chunk != null) {
                     for (BlockEntity blockEntity : new ArrayList<BlockEntity>(chunk.getBlockEntities().values())) {
                        if (blockEntity instanceof MobSpawnerBlockEntity spawnerEntity) {
                           BlockPos pos = blockEntity.getPos().toImmutable();
                           if (seen.add(pos)) {
                              found.add(new NameTag.SpawnerTag(pos, this.spawnerName(spawnerEntity, pos)));
                           }
                        }
                     }
                  }
               }
            }
         }

         SpawnerNotifier notifier = Client.get().moduleManager().get(SpawnerNotifier.class);
         if (notifier != null && notifier.isEnabled()) {
            for (Entry<BlockPos, String> entry : notifier.getDetectedSpawners().entrySet()) {
               BlockPos pos = entry.getKey();
               if (seen.add(pos)
                  && mc.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
                  && mc.world.getBlockState(pos).isOf(Blocks.SPAWNER)) {
                  String type = entry.getValue();
                  found.add(new NameTag.SpawnerTag(pos, "Unknown".equals(type) ? "Spawner" : type + " Spawner"));
               }
            }
         }

         this.spawnerTags.clear();
         this.spawnerTags.addAll(found);
      }
   }

   private String spawnerName(MobSpawnerBlockEntity spawnerEntity, BlockPos pos) {
      try {
         Entity entity = spawnerEntity.getLogic().getRenderedEntity(mc.world, pos);
         if (entity != null) {
            return entity.getType().getName().getString() + " Spawner";
         }
      } catch (Throwable var4) {
      }

      return "Spawner";
   }

   private void renderSpawnerTag(NameTag.SpawnerTag tag) {
      Vec3d screen = Projection.worldSpaceToScreenSpace(tag.pos().toCenterPos().add(0.0, 0.75, 0.0));
      if (!(screen.z <= 0.0) && !(screen.z >= 1.0)) {
         float scale = this.size.getValue();
         float fontSize = 7.0F * scale;
         float height = 15.0F * scale;
         float padding = 5.0F * scale;
         float width = Fonts.interSemibold.getWidth(tag.name(), fontSize) + padding * 2.0F;
         float x = (float)screen.x - width * 0.5F;
         float y = (float)screen.y - height;
         this.drawBackground(x, y, width, height);
         Fonts.interSemibold
            .draw(tag.name(), x + padding, Fonts.interSemibold.getCenteredY(tag.name(), y, height, fontSize), fontSize, ColorUtil.getColor(255));
      }
   }

   public static boolean hasArmor(PlayerEntity player) {
      for (EquipmentSlot slot : EQUIPMENT_ORDER) {
         if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND && !player.getEquippedStack(slot).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   @Environment(EnvType.CLIENT)
   private record EquipmentItem(ItemStack stack, EquipmentSlot slot) {
   }

   @Environment(EnvType.CLIENT)
   private record SpawnerTag(BlockPos pos, String name) {
   }

   @Environment(EnvType.CLIENT)
   private record TagData(
      String text,
      List<NameTag.EquipmentItem> equipment,
      float centerX,
      float x,
      float y,
      float width,
      float height,
      float fontSize,
      float verticalPadding,
      float itemSize,
      float itemGap
   ) {
   }
}
