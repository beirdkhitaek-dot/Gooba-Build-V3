package ru.avdeeeeeva.goobaa.dig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.math.BlockPos;

public final class DigPlan {
   public final int x0;
   public final int x1;
   public final int y0;
   public final int y1;
   public final int z0;
   public final int z1;
   final boolean shard;
   final boolean alongX;
   private final List<int[]> cells = new ArrayList<>();

   DigPlan(BlockPos a, BlockPos b, boolean shard) {
      this.x0 = Math.min(a.getX(), b.getX());
      this.x1 = Math.max(a.getX(), b.getX());
      this.y0 = Math.min(a.getY(), b.getY());
      this.y1 = Math.max(a.getY(), b.getY());
      this.z0 = Math.min(a.getZ(), b.getZ());
      this.z1 = Math.max(a.getZ(), b.getZ());
      this.shard = shard;
      this.alongX = this.sizeX() >= this.sizeZ();
      if (shard) {
         this.buildStrips();
      } else {
         this.build();
      }
   }

   int sizeX() {
      return this.x1 - this.x0 + 1;
   }

   int sizeY() {
      return this.y1 - this.y0 + 1;
   }

   int sizeZ() {
      return this.z1 - this.z0 + 1;
   }

   String problem() {
      if (!this.shard || this.sizeX() >= 3 && this.sizeZ() >= 3) {
         return this.cells.isEmpty() ? "the area is empty" : null;
      } else {
         return "a shard pickaxe breaks 3 x 3, so the area has to be at least 3 wide (or set Pickaxe to Normal)";
      }
   }

   boolean contains(int x, int y, int z) {
      return x >= this.x0 && x <= this.x1 && y >= this.y0 && y <= this.y1 && z >= this.z0 && z <= this.z1;
   }

   int firstFeet() {
      return Math.max(this.y0, this.shard ? this.y1 - 2 : this.y1 - 1);
   }

   int nextFeet(int feet) {
      return feet <= this.y0 ? Integer.MIN_VALUE : Math.max(this.y0, feet - (this.shard ? 3 : 2));
   }

   List<int[]> path(boolean reversed) {
      List<int[]> out = new ArrayList<>(this.cells);
      if (reversed) {
         Collections.reverse(out);
      }

      return out;
   }

   int cellCount() {
      return this.cells.size();
   }

   private void buildStrips() {
      int a0 = this.alongX ? this.x0 : this.z0;
      int a1 = this.alongX ? this.x1 : this.z1;
      int c0 = this.alongX ? this.z0 : this.x0;
      int c1 = this.alongX ? this.z1 : this.x1;
      List<Integer> lines = new ArrayList<>();
      int r = Math.min(c0 + 1, c1);
      lines.add(r);

      while (r + 1 < c1) {
         r = Math.min(r + 3, c1 - 1);
         lines.add(r);
      }

      Set<Long> seen = new HashSet<>();
      boolean fwd = true;

      for (int line : lines) {
         for (int v = fwd ? a0 : a1; fwd ? v <= a1 : v >= a0; v += fwd ? 1 : -1) {
            for (int c : new int[]{line, line - 1, line + 1}) {
               if (c >= c0 && c <= c1) {
                  int x = this.alongX ? v : c;
                  int z = this.alongX ? c : v;
                  if (seen.add((long)x << 32 ^ z & 4294967295L)) {
                     this.cells.add(new int[]{x, z});
                  }
               }
            }
         }

         fwd = !fwd;
      }
   }

   private void build() {
      int k = 0;
      int[] last = null;

      while (true) {
         int o = this.shard ? 1 + 3 * k : k;
         int xa = this.x0 + o;
         int xb = this.x1 - o;
         int za = this.z0 + o;
         int zb = this.z1 - o;
         if (xa > xb || za > zb) {
            return;
         }

         if (last != null) {
            this.connect(last, xa, za);
         }

         if (xa == xb && za == zb) {
            this.add(xa, za);
         } else if (xa == xb) {
            for (int z = za; z <= zb; z++) {
               this.add(xa, z);
            }
         } else if (za == zb) {
            for (int x = xa; x <= xb; x++) {
               this.add(x, za);
            }
         } else {
            for (int x = xa; x <= xb; x++) {
               this.add(x, za);
            }

            for (int z = za + 1; z <= zb; z++) {
               this.add(xb, z);
            }

            for (int x = xb - 1; x >= xa; x--) {
               this.add(x, zb);
            }

            for (int z = zb - 1; z > za; z--) {
               this.add(xa, z);
            }
         }

         last = this.cells.get(this.cells.size() - 1);
         k++;
      }
   }

   private void connect(int[] from, int toX, int toZ) {
      int x = from[0];
      int z = from[1];

      while (x != toX) {
         x += Integer.signum(toX - x);
         this.add(x, z);
      }

      while (z != toZ) {
         z += Integer.signum(toZ - z);
         this.add(x, z);
      }
   }

   private void add(int x, int z) {
      if (!this.cells.isEmpty()) {
         int[] l = this.cells.get(this.cells.size() - 1);
         if (l[0] == x && l[1] == z) {
            return;
         }
      }

      this.cells.add(new int[]{x, z});
   }
}
