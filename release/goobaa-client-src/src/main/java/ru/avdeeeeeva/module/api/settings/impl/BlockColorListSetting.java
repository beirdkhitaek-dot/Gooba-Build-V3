package ru.avdeeeeeva.module.api.settings.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.settings.Setting;

@Environment(EnvType.CLIENT)
public class BlockColorListSetting extends Setting<List<BlockColorListSetting.Entry>> {
   private final Set<String> selectableBlockIds;

   public BlockColorListSetting(Module parent, String name) {
      this(parent, name, List.of());
   }

   public BlockColorListSetting(Module parent, String name, Collection<BlockColorListSetting.Entry> defaultValues) {
      this(parent, name, defaultValues, List.of());
   }

   public BlockColorListSetting(Module parent, String name, Collection<BlockColorListSetting.Entry> defaultValues, Collection<String> selectableBlockIds) {
      super(parent, name, new ArrayList<>());
      Set<String> ids = new HashSet<>();
      if (selectableBlockIds != null) {
         for (String id : selectableBlockIds) {
            if (id != null && !id.isBlank()) {
               ids.add(id.toLowerCase());
            }
         }
      }

      this.selectableBlockIds = Collections.unmodifiableSet(ids);
      this.setEntries(defaultValues);
   }

   public Set<String> getSelectableBlockIds() {
      return this.selectableBlockIds;
   }

   public List<BlockColorListSetting.Entry> getEntries() {
      return Collections.unmodifiableList(this.getValue());
   }

   public void setEntries(Collection<BlockColorListSetting.Entry> entries) {
      this.getValue().clear();
      if (entries != null) {
         for (BlockColorListSetting.Entry entry : entries) {
            if (entry != null && entry.blockId() != null && !entry.blockId().trim().isEmpty()) {
               this.getValue().add(entry);
            }
         }
      }
   }

   public void addEntry(String blockId, int color) {
      if (blockId != null) {
         String trimmed = blockId.trim();
         if (!trimmed.isEmpty()) {
            this.getValue().add(new BlockColorListSetting.Entry(trimmed, color));
         }
      }
   }

   public void addEmptyEntry() {
      this.getValue().add(new BlockColorListSetting.Entry("minecraft:stone", -1));
   }

   public void setEntry(int index, String blockId, int color) {
      if (index >= 0 && index < this.getValue().size()) {
         String trimmed = blockId == null ? "" : blockId.trim();
         if (!trimmed.isEmpty()) {
            this.getValue().set(index, new BlockColorListSetting.Entry(trimmed, color));
         }
      }
   }

   public void setEntryBlockId(int index, String blockId) {
      if (index >= 0 && index < this.getValue().size()) {
         String trimmed = blockId == null ? "" : blockId.trim();
         if (!trimmed.isEmpty()) {
            BlockColorListSetting.Entry old = this.getValue().get(index);
            this.getValue().set(index, old.withBlockId(trimmed));
         }
      }
   }

   public void setEntryColor(int index, int color) {
      if (index >= 0 && index < this.getValue().size()) {
         BlockColorListSetting.Entry old = this.getValue().get(index);
         this.getValue().set(index, old.withColor(color));
      }
   }

   public void removeEntry(int index) {
      if (index >= 0 && index < this.getValue().size()) {
         this.getValue().remove(index);
      }
   }

   public boolean contains(String blockId) {
      if (blockId == null) {
         return false;
      } else {
         for (BlockColorListSetting.Entry e : this.getValue()) {
            if (blockId.equalsIgnoreCase(e.blockId())) {
               return true;
            }
         }

         return false;
      }
   }

   public Integer getColor(String blockId) {
      if (blockId == null) {
         return null;
      } else {
         for (BlockColorListSetting.Entry e : this.getValue()) {
            if (blockId.equalsIgnoreCase(e.blockId())) {
               return e.color();
            }
         }

         return null;
      }
   }

   public void removeEntry(String blockId) {
      if (blockId != null) {
         if (blockId.equalsIgnoreCase("minecraft:shulker_box")) {
            this.getValue().removeIf(e -> blockId.equalsIgnoreCase(e.blockId()));
         } else if (blockId.startsWith("minecraft:") && blockId.contains("shulker_box") && !blockId.equals("minecraft:shulker_box")) {
            this.removeEntry("minecraft:shulker_box");
         } else {
            this.getValue().removeIf(e -> blockId.equalsIgnoreCase(e.blockId()));
         }
      }
   }

   public void setEntryColor(String blockId, int color) {
      if (blockId != null) {
         if (blockId.equalsIgnoreCase("minecraft:shulker_box")) {
            for (int i = 0; i < this.getValue().size(); i++) {
               if (blockId.equalsIgnoreCase(this.getValue().get(i).blockId())) {
                  this.getValue().set(i, this.getValue().get(i).withColor(color));
                  return;
               }
            }
         } else if (blockId.startsWith("minecraft:") && blockId.contains("shulker_box") && !blockId.equals("minecraft:shulker_box")) {
            this.setEntryColor("minecraft:shulker_box", color);
         } else {
            for (int ix = 0; ix < this.getValue().size(); ix++) {
               if (blockId.equalsIgnoreCase(this.getValue().get(ix).blockId())) {
                  this.getValue().set(ix, this.getValue().get(ix).withColor(color));
                  return;
               }
            }

            this.addEntry(blockId, color);
         }
      }
   }

   public boolean toggleEntry(String blockId, int defaultColor) {
      if (blockId == null) {
         return false;
      } else if (blockId.equalsIgnoreCase("minecraft:shulker_box")) {
         int shulkerColor = -5635926;
         boolean adding = !this.contains(blockId);
         if (adding) {
            this.addEntry("minecraft:shulker_box", shulkerColor);
         } else {
            this.removeEntry("minecraft:shulker_box");
         }

         return adding;
      } else if (blockId.startsWith("minecraft:") && blockId.contains("shulker_box") && !blockId.equals("minecraft:shulker_box")) {
         return this.toggleEntry("minecraft:shulker_box", defaultColor);
      } else {
         for (int i = 0; i < this.getValue().size(); i++) {
            if (blockId.equalsIgnoreCase(this.getValue().get(i).blockId())) {
               this.getValue().remove(i);
               return false;
            }
         }

         this.addEntry(blockId, defaultColor);
         return true;
      }
   }

   public int getEffectiveCount() {
      return this.getValue().size();
   }

   public BlockColorListSetting setVisible(Supplier<Boolean> value) {
      return (BlockColorListSetting)super.setVisible(value);
   }

   @Environment(EnvType.CLIENT)
   public record Entry(String blockId, int color) {
      public Block getBlock() {
         try {
            Identifier id = Identifier.tryParse(this.blockId);
            if (id == null) {
               return null;
            } else {
               return !Registries.BLOCK.containsId(id) ? null : (Block)Registries.BLOCK.get(id);
            }
         } catch (Exception var21) {
            return null;
         }
      }

      public String getBlockName() {
         Block b = this.getBlock();
         if (b == null) {
            return this.blockId;
         } else {
            try {
               return b.getName().getString();
            } catch (Exception var3) {
               return this.blockId;
            }
         }
      }

      public BlockColorListSetting.Entry withBlockId(String blockId) {
         return new BlockColorListSetting.Entry(blockId, this.color);
      }

      public BlockColorListSetting.Entry withColor(int color) {
         return new BlockColorListSetting.Entry(this.blockId, color);
      }
   }
}
