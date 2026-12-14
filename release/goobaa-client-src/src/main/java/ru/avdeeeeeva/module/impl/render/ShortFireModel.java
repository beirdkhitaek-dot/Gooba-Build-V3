package ru.avdeeeeeva.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.client.render.model.BakedQuad;
import org.joml.Vector3f;
import org.joml.Vector3fc;

@Environment(EnvType.CLIENT)
public final class ShortFireModel implements BlockStateModel {
   private final BlockStateModel base;
   private final float scale;
   private final boolean flamesOnly;

   public ShortFireModel(BlockStateModel base, float scale, boolean flamesOnly) {
      this.base = base;
      this.scale = scale;
      this.flamesOnly = flamesOnly;
   }

   public void addParts(Random random, List<BlockModelPart> parts) {
      List<BlockModelPart> own = new ArrayList<>();
      this.base.addParts(random, own);

      for (BlockModelPart p : own) {
         parts.add(new ShortFireModel.Part(p));
      }
   }

   public Sprite particleSprite() {
      return this.base.particleSprite();
   }

   private List<BakedQuad> shrink(List<BakedQuad> quads) {
      List<BakedQuad> out = new ArrayList<>(quads.size());

      for (BakedQuad q : quads) {
         boolean flame = !this.flamesOnly || q.sprite().getContents().getId().getPath().endsWith("campfire_fire");
         if (!flame) {
            out.add(q);
         } else if (!(this.scale <= 0.0F)) {
            out.add(
               new BakedQuad(
                  this.squash(q.position0()),
                  this.squash(q.position1()),
                  this.squash(q.position2()),
                  this.squash(q.position3()),
                  q.packedUV0(),
                  q.packedUV1(),
                  q.packedUV2(),
                  q.packedUV3(),
                  q.tintIndex(),
                  q.face(),
                  q.sprite(),
                  q.shade(),
                  q.lightEmission()
               )
            );
         }
      }

      return out;
   }

   private Vector3fc squash(Vector3fc p) {
      return new Vector3f(p.x(), p.y() * this.scale, p.z());
   }

   private final class Part implements BlockModelPart {
      private final BlockModelPart part;
      private final Map<Direction, List<BakedQuad>> cache = new ConcurrentHashMap<>();
      private List<BakedQuad> unculled;

      Part(BlockModelPart part) {
         this.part = part;
      }

      public List<BakedQuad> getQuads(Direction side) {
         if (side == null) {
            if (this.unculled == null) {
               this.unculled = ShortFireModel.this.shrink(this.part.getQuads(null));
            }

            return this.unculled;
         } else {
            return this.cache.computeIfAbsent(side, d -> ShortFireModel.this.shrink(this.part.getQuads(d)));
         }
      }

      public boolean useAmbientOcclusion() {
         return this.part.useAmbientOcclusion();
      }

      public Sprite particleSprite() {
         return this.part.particleSprite();
      }
   }
}
