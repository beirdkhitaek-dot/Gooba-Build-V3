package ru.avdeeeeeva.goobaa.schematic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.block.Blocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.Registries;

public final class Schematic {
   public final String name;
   public final Path file;
   public final int sizeX;
   public final int sizeY;
   public final int sizeZ;
   public final List<Schematic.Entry> blocks;

   private Schematic(String name, Path file, int sx, int sy, int sz, List<Schematic.Entry> blocks) {
      this.name = name;
      this.file = file;
      this.sizeX = Math.max(1, sx);
      this.sizeY = Math.max(1, sy);
      this.sizeZ = Math.max(1, sz);
      this.blocks = blocks;
   }

   public static List<Path> folders() {
      Path run = MinecraftClient.getInstance().runDirectory.toPath();
      Path own = run.resolve("goobaa").resolve("schematics");

      try {
         Files.createDirectories(own);
      } catch (IOException var3) {
      }

      return List.of(own, run.resolve("schematics"));
   }

   public static List<Path> list() {
      List<Path> out = new ArrayList<>();

      for (Path dir : folders()) {
         if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.walk(dir, 2)) {
               s.filter(x$0 -> Files.isRegularFile(x$0)).filter(Schematic::isSchematic).forEach(out::add);
            } catch (IOException var8) {
            }
         }
      }

      out.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
      return out;
   }

   public static boolean isSchematic(Path p) {
      String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
      return n.endsWith(".litematic") || n.endsWith(".schem") || n.endsWith(".schematic") || n.endsWith(".nbt");
   }

   public static Schematic load(Path file) throws IOException {
      NbtCompound root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
      String fn = file.getFileName().toString();
      String name = fn.contains(".") ? fn.substring(0, fn.lastIndexOf(46)) : fn;
      String lower = fn.toLowerCase(Locale.ROOT);
      if (lower.endsWith(".litematic")) {
         return litematic(name, file, root);
      } else {
         return lower.endsWith(".nbt") ? structure(name, file, root) : sponge(name, file, root);
      }
   }

   private static RegistryEntryLookup<Block> blocksLookup() {
      return Registries.BLOCK;
   }

   private static Schematic litematic(String name, Path file, NbtCompound root) {
      NbtCompound meta = root.getCompoundOrEmpty("Metadata");
      NbtCompound enc = meta.getCompoundOrEmpty("EnclosingSize");
      int ex = enc.getInt("x", 1);
      int ey = enc.getInt("y", 1);
      int ez = enc.getInt("z", 1);
      NbtCompound regions = root.getCompoundOrEmpty("Regions");
      RegistryEntryLookup<Block> lookup = blocksLookup();
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;

      for (String key : regions.getKeys()) {
         NbtCompound r = regions.getCompoundOrEmpty(key);
         int[] b = regionBounds(r);
         minX = Math.min(minX, b[0]);
         minY = Math.min(minY, b[1]);
         minZ = Math.min(minZ, b[2]);
      }

      List<Schematic.Entry> out = new ArrayList<>();

      for (String key : regions.getKeys()) {
         NbtCompound r = regions.getCompoundOrEmpty(key);
         int[] b = regionBounds(r);
         NbtCompound size = r.getCompoundOrEmpty("Size");
         int sx = Math.abs(size.getInt("x", 0));
         int sy = Math.abs(size.getInt("y", 0));
         int sz = Math.abs(size.getInt("z", 0));
         NbtList pal = r.getListOrEmpty("BlockStatePalette");
         BlockState[] palette = new BlockState[pal.size()];

         for (int i = 0; i < pal.size(); i++) {
            palette[i] = NbtHelper.toBlockState(lookup, pal.getCompoundOrEmpty(i));
         }

         long[] data = r.getLongArray("BlockStates").orElse(new long[0]);
         int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, palette.length - 1)));
         long mask = (1L << bits) - 1L;
         long volume = (long)sx * sy * sz;

         for (long i = 0L; i < volume; i++) {
            long bit = i * bits;
            int word = (int)(bit >>> 6);
            int off = (int)(bit & 63L);
            if (word >= data.length) {
               break;
            }

            long v = data[word] >>> off;
            if (off + bits > 64 && word + 1 < data.length) {
               v |= data[word + 1] << 64 - off;
            }

            int idx = (int)(v & mask);
            if (idx < palette.length) {
               BlockState st = palette[idx];
               if (st != null && !st.isAir()) {
                  int x = (int)(i % sx);
                  int z = (int)(i / sx % sz);
                  int y = (int)(i / ((long)sx * sz));
                  out.add(new Schematic.Entry(new BlockPos(b[0] - minX + x, b[1] - minY + y, b[2] - minZ + z), st));
               }
            }
         }
      }

      return new Schematic(name, file, ex, ey, ez, out);
   }

   private static int[] regionBounds(NbtCompound r) {
      NbtCompound pos = r.getCompoundOrEmpty("Position");
      NbtCompound size = r.getCompoundOrEmpty("Size");
      int px = pos.getInt("x", 0);
      int py = pos.getInt("y", 0);
      int pz = pos.getInt("z", 0);
      int sx = size.getInt("x", 1);
      int sy = size.getInt("y", 1);
      int sz = size.getInt("z", 1);
      return new int[]{sx < 0 ? px + sx + 1 : px, sy < 0 ? py + sy + 1 : py, sz < 0 ? pz + sz + 1 : pz};
   }

   private static Schematic structure(String name, Path file, NbtCompound root) {
      NbtList size = root.getListOrEmpty("size");
      int sx = size.getInt(0, 1);
      int sy = size.getInt(1, 1);
      int sz = size.getInt(2, 1);
      RegistryEntryLookup<Block> lookup = blocksLookup();
      NbtList pal = root.getListOrEmpty("palette");
      if (pal.isEmpty()) {
         NbtList palettes = root.getListOrEmpty("palettes");
         if (!palettes.isEmpty() && palettes.get(0) instanceof NbtList first) {
            pal = first;
         }
      }

      BlockState[] palette = new BlockState[pal.size()];

      for (int i = 0; i < pal.size(); i++) {
         palette[i] = NbtHelper.toBlockState(lookup, pal.getCompoundOrEmpty(i));
      }

      List<Schematic.Entry> out = new ArrayList<>();
      NbtList blocks = root.getListOrEmpty("blocks");

      for (int i = 0; i < blocks.size(); i++) {
         NbtCompound b = blocks.getCompoundOrEmpty(i);
         NbtList p = b.getListOrEmpty("pos");
         int idx = b.getInt("state", -1);
         if (idx >= 0 && idx < palette.length && palette[idx] != null && !palette[idx].isAir()) {
            out.add(new Schematic.Entry(new BlockPos(p.getInt(0, 0), p.getInt(1, 0), p.getInt(2, 0)), palette[idx]));
         }
      }

      return new Schematic(name, file, sx, sy, sz, out);
   }

   private static Schematic sponge(String name, Path file, NbtCompound root) {
      NbtCompound s = root.contains("Schematic") ? root.getCompoundOrEmpty("Schematic") : root;
      int sx = s.getInt("Width", 1) & 65535;
      int sy = s.getInt("Height", 1) & 65535;
      int sz = s.getInt("Length", 1) & 65535;
      NbtCompound blocksTag = s.contains("Blocks") ? s.getCompoundOrEmpty("Blocks") : s;
      NbtCompound pal = blocksTag.getCompoundOrEmpty("Palette");
      byte[] data = blocksTag.getByteArray(s.contains("Blocks") ? "Data" : "BlockData").orElse(new byte[0]);
      int max = 0;

      for (String k : pal.getKeys()) {
         max = Math.max(max, pal.getInt(k, 0));
      }

      BlockState[] palette = new BlockState[max + 1];
      RegistryEntryLookup<Block> lookup = blocksLookup();

      for (String k : pal.getKeys()) {
         palette[pal.getInt(k, 0)] = parseState(lookup, k);
      }

      List<Schematic.Entry> out = new ArrayList<>();
      int i = 0;

      for (int index = 0; i < data.length; index++) {
         int value = 0;
         int shift = 0;

         int b;
         do {
            b = data[i++];
            value |= (b & 127) << shift;
            shift += 7;
         } while ((b & 128) != 0 && i < data.length);

         if (value < palette.length && palette[value] != null && !palette[value].isAir()) {
            int y = index / (sx * sz);
            int rem = index % (sx * sz);
            int z = rem / sx;
            int x = rem % sx;
            out.add(new Schematic.Entry(new BlockPos(x, y, z), palette[value]));
         }
      }

      return new Schematic(name, file, sx, sy, sz, out);
   }

   private static BlockState parseState(RegistryEntryLookup<Block> lookup, String text) {
      NbtCompound tag = new NbtCompound();
      int br = text.indexOf(91);
      tag.putString("Name", br < 0 ? text : text.substring(0, br));
      if (br >= 0 && text.endsWith("]")) {
         NbtCompound props = new NbtCompound();

         for (String kv : text.substring(br + 1, text.length() - 1).split(",")) {
            int eq = kv.indexOf(61);
            if (eq > 0) {
               props.putString(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
         }

         tag.put("Properties", props);
      }

      try {
         return NbtHelper.toBlockState(lookup, tag);
      } catch (Exception var10) {
         return Blocks.STONE.getDefaultState();
      }
   }

   public int[] rotatedSize(int turns) {
      return (turns & 1) == 0 ? new int[]{this.sizeX, this.sizeY, this.sizeZ} : new int[]{this.sizeZ, this.sizeY, this.sizeX};
   }

   public record Entry(BlockPos pos, BlockState state) {
   }
}
