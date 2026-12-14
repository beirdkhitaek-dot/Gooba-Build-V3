package ru.avdeeeeeva.module.impl.donut;

import net.minecraft.util.math.BlockPos;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.fluid.FluidState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos.Mutable;

public final class AreaPreview {
   public static final byte VOX_AIR = 0;
   public static final byte VOX_SOLID = 1;
   public static final byte VOX_LAVA = 2;
   public static final byte VOX_WATER = 3;
   private static final int VOX_MAX_CELLS = 150000;
   private static final int VOX_READS_PER_SCAN = 12000;
   private byte[] voxKind = new byte[0];
   private int[] voxColor = new int[0];
   private BlockState[] voxState = new BlockState[0];
   private int voxMinX;
   private int voxMinY;
   private int voxMinZ;
   private int voxGX;
   private int voxGY;
   private int voxGZ;
   private int voxStep = 1;
   private int voxCursor;
   private int voxVersion;
   private int voxSizeX;
   private int voxSizeY;
   private int voxSizeZ;
   private boolean voxChanged;
   private boolean voxFirstPass;
   private final int[] voxCorners = new int[]{-1, -1, -1, -1, -1, -1};

   public void scan(ClientWorld world, AreaDig.Area sel) {
      if (world != null) {
         if (sel == null) {
            if (this.voxGX != 0) {
               this.voxGX = 0;
               this.voxVersion++;
            }

            this.setCorners(null, null);
         } else {
            if (sel.sizeX() != this.voxSizeX
               || sel.sizeY() != this.voxSizeY
               || sel.sizeZ() != this.voxSizeZ
               || sel.minX() != this.voxMinX
               || sel.minY() != this.voxMinY
               || sel.minZ() != this.voxMinZ
               || this.voxGX == 0) {
               this.voxMinX = sel.minX();
               this.voxMinY = sel.minY();
               this.voxMinZ = sel.minZ();
               this.voxSizeX = sel.sizeX();
               this.voxSizeY = sel.sizeY();
               this.voxSizeZ = sel.sizeZ();
               long volume = (long)this.voxSizeX * this.voxSizeY * this.voxSizeZ;
               int step = 1;

               while (volume / ((long)step * step * step) > 150000L) {
                  step++;
               }

               this.voxStep = step;
               this.voxGX = (this.voxSizeX + step - 1) / step;
               this.voxGY = (this.voxSizeY + step - 1) / step;
               this.voxGZ = (this.voxSizeZ + step - 1) / step;
               this.voxKind = new byte[this.voxGX * this.voxGY * this.voxGZ];
               this.voxColor = new int[this.voxKind.length];
               this.voxState = new BlockState[this.voxKind.length];
               this.voxCursor = 0;
               this.voxFirstPass = true;
               this.voxVersion++;
            }

            int columns = this.voxGX * this.voxGZ;
            if (columns != 0) {
               int budget = Math.max(16, 12000 / Math.max(1, this.voxGY));
               Mutable p = new Mutable();

               for (int n = 0; n < Math.min(budget, columns); n++) {
                  int c = this.voxCursor;
                  this.voxCursor = (this.voxCursor + 1) % columns;
                  int gx = c % this.voxGX;
                  int gz = c / this.voxGX;
                  int x = this.voxMinX + gx * this.voxStep;
                  int z = this.voxMinZ + gz * this.voxStep;
                  boolean loaded = world.isChunkLoaded(x >> 4, z >> 4);

                  for (int gy = 0; gy < this.voxGY; gy++) {
                     int i = (gy * this.voxGZ + gz) * this.voxGX + gx;
                     byte kind = 0;
                     int color = 0;
                     BlockState st = null;
                     if (loaded) {
                        p.set(x, this.voxMinY + gy * this.voxStep, z);
                        st = world.getBlockState(p);
                        FluidState fl = st.getFluidState();
                        if (!fl.isEmpty() && st.getBlock() instanceof FluidBlock) {
                           boolean lava = fl.isIn(FluidTags.LAVA);
                           kind = (byte)(lava ? 2 : 3);
                           color = lava ? 16741400 : 3108095;
                        } else if (!st.isAir()) {
                           kind = 1;
                           color = st.getMapColor(world, p).color;
                           if (color == 0) {
                              color = 10132130;
                           }
                        }
                     }

                     if (this.voxKind[i] != kind || this.voxColor[i] != color || this.voxState[i] != st) {
                        this.voxState[i] = st;
                        this.voxKind[i] = kind;
                        this.voxColor[i] = color;
                        this.voxChanged = true;
                     }
                  }

                  boolean passDone = this.voxCursor == 0;
                  if (this.voxChanged && (passDone || this.voxFirstPass && this.voxCursor % Math.max(64, columns / 4) == 0)) {
                     this.voxChanged = false;
                     this.voxVersion++;
                  }

                  if (passDone) {
                     this.voxFirstPass = false;
                  }
               }
            }
         }
      }
   }

   public void setCorners(BlockPos first, BlockPos second) {
      this.cornerCell(first, 0);
      this.cornerCell(second, 3);
   }

   private void cornerCell(BlockPos pos, int at) {
      if (pos != null && this.voxGX != 0) {
         this.voxCorners[at] = Math.max(0, Math.min(this.voxGX - 1, (pos.getX() - this.voxMinX) / this.voxStep));
         this.voxCorners[at + 1] = Math.max(0, Math.min(this.voxGY - 1, (pos.getY() - this.voxMinY) / this.voxStep));
         this.voxCorners[at + 2] = Math.max(0, Math.min(this.voxGZ - 1, (pos.getZ() - this.voxMinZ) / this.voxStep));
      } else {
         this.voxCorners[at] = this.voxCorners[at + 1] = this.voxCorners[at + 2] = -1;
      }
   }

   public int[] cornerCells() {
      return this.voxCorners;
   }

   public int viewVersion() {
      return this.voxVersion;
   }

   public int[] viewGrid() {
      return new int[]{this.voxGX, this.voxGY, this.voxGZ};
   }

   public int viewStep() {
      return this.voxStep;
   }

   public byte viewKind(int x, int y, int z) {
      return x >= 0 && y >= 0 && z >= 0 && x < this.voxGX && y < this.voxGY && z < this.voxGZ ? this.voxKind[(y * this.voxGZ + z) * this.voxGX + x] : 0;
   }

   public BlockState viewState(int x, int y, int z) {
      return this.voxState[(y * this.voxGZ + z) * this.voxGX + x];
   }

   public int viewColor(int x, int y, int z) {
      return this.voxColor[(y * this.voxGZ + z) * this.voxGX + x];
   }
}
