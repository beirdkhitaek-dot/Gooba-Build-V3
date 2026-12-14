package ru.avdeeeeeva.module.impl.render.inspect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
final class PackGeo {
   static final int QUAD = 23;
   final Map<String, PackGeo.Bone> bones = new HashMap<>();
   final List<PackGeo.Bone> roots = new ArrayList<>();
   final float texWidth;
   final float texHeight;
   private static final String[] FACE_UV = new String[]{"up", "down", "east", "north", "west", "south"};
   private static final String[] OLD_FACE_UV = new String[]{"down", "up", "west", "north", "east", "south"};
   static boolean testOldFaceUv;
   private static final int[][] CORNERS = new int[][]{{6, 5, 1, 2}, {3, 4, 8, 7}, {1, 5, 8, 4}, {2, 1, 4, 3}, {6, 2, 3, 7}, {5, 6, 7, 8}};
   private static final float[][] NORMALS = new float[][]{
      {0.0F, -1.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {-1.0F, 0.0F, 0.0F}, {0.0F, 0.0F, -1.0F}, {1.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 1.0F}
   };

   PackGeo.Bone bone(String name) {
      return this.bones.get(name);
   }

   PackGeo(JsonObject file) {
      JsonObject geo = file.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
      JsonObject description = geo.getAsJsonObject("description");
      this.texWidth = description.get("texture_width").getAsFloat();
      this.texHeight = description.get("texture_height").getAsFloat();
      JsonArray list = geo.getAsJsonArray("bones");
      Map<String, JsonObject> json = new HashMap<>();

      for (JsonElement e : list) {
         JsonObject b = e.getAsJsonObject();
         String name = b.get("name").getAsString();
         json.putIfAbsent(name, b);
         this.bones.putIfAbsent(name, new PackGeo.Bone(name));
      }

      for (JsonElement e : list) {
         JsonObject b = e.getAsJsonObject();
         PackGeo.Bone bone = this.bones.get(b.get("name").getAsString());
         float[] pivot = vec(b.get("pivot"), 0.0F);
         System.arraycopy(pivot, 0, bone.pivot, 0, 3);
         String parentName = b.has("parent") ? b.get("parent").getAsString() : null;
         if (parentName != null && json.containsKey(parentName)) {
            float[] pp = vec(json.get(parentName).get("pivot"), 0.0F);
            bone.x = pivot[0] - pp[0];
            bone.y = pp[1] - pivot[1];
            bone.z = pivot[2] - pp[2];
            bone.parent = this.bones.get(parentName);
            bone.parent.children.add(bone);
         } else {
            bone.x = pivot[0];
            bone.y = 24.0F - pivot[1];
            bone.z = pivot[2];
            this.roots.add(bone);
         }

         if (b.has("rotation")) {
            float[] r = vec(b.get("rotation"), 0.0F);
            bone.rx = (float)Math.toRadians(r[0]);
            bone.ry = (float)Math.toRadians(r[1]);
            bone.rz = (float)Math.toRadians(r[2]);
         }

         if (b.has("cubes")) {
            List<float[]> own = new ArrayList<>();

            for (JsonElement ce : b.getAsJsonArray("cubes")) {
               JsonObject c = ce.getAsJsonObject();
               float[] origin = vec(c.get("origin"), 0.0F);
               float[] size = vec(c.get("size"), 0.0F);
               float inflate = c.has("inflate") ? c.get("inflate").getAsFloat() : 0.0F;
               boolean mirror = c.has("mirror") && c.get("mirror").getAsBoolean();
               if (!c.has("rotation")) {
                  float x = origin[0] - pivot[0];
                  float y = pivot[1] - origin[1] - size[1];
                  float z = origin[2] - pivot[2];
                  this.cube(own, c, x, y, z, size, inflate, mirror);
               } else {
                  float[] cp = vec(c.get("pivot"), 0.0F);
                  float[] cr = vec(c.get("rotation"), 0.0F);
                  PackGeo.Bone part = new PackGeo.Bone(null);
                  part.x = cp[0] - pivot[0];
                  part.y = pivot[1] - cp[1];
                  part.z = cp[2] - pivot[2];
                  part.rx = (float)Math.toRadians(cr[0]);
                  part.ry = (float)Math.toRadians(cr[1]);
                  part.rz = (float)Math.toRadians(cr[2]);
                  part.parent = bone;
                  List<float[]> faces = new ArrayList<>();
                  this.cube(faces, c, origin[0] - cp[0], cp[1] - origin[1] - size[1], origin[2] - cp[2], size, inflate, mirror);
                  pack(part, faces);
                  bone.children.add(part);
               }
            }

            pack(bone, own);
         }
      }
   }

   private static void pack(PackGeo.Bone bone, List<float[]> faces) {
      bone.quadCount = faces.size();
      bone.quads = new float[faces.size() * 23];

      for (int i = 0; i < faces.size(); i++) {
         System.arraycopy(faces.get(i), 0, bone.quads, i * 23, 23);
      }
   }

   private void cube(List<float[]> out, JsonObject c, float x0, float y0, float z0, float[] size, float d, boolean mirror) {
      float x = x0 - d;
      float y = y0 - d;
      float z = z0 - d;
      float xe = x0 + size[0] + d;
      float ye = y0 + size[1] + d;
      float ze = z0 + size[2] + d;
      JsonElement uvElement = c.get("uv");
      boolean box = uvElement == null || uvElement.isJsonArray();
      if (box && mirror) {
         float t = xe;
         xe = x;
         x = t;
      }

      float[][] v = new float[][]{null, {x, y, z}, {xe, y, z}, {xe, ye, z}, {x, ye, z}, {x, y, ze}, {xe, y, ze}, {xe, ye, ze}, {x, ye, ze}};
      float[][] uv = new float[6][];
      if (box) {
         float[] off = uvElement == null ? new float[]{0.0F, 0.0F} : vec2(uvElement);
         int dx = (int)size[0];
         int dy = (int)size[1];
         int dz = (int)size[2];
         float u = off[0];
         float w = off[1];
         float p1 = u + dz;
         float p2 = u + dz + dx;
         float p3 = u + dz + dx + dx;
         float p4 = u + dz + dx + dz;
         float p5 = u + dz + dx + dz + dx;
         float p6 = w + dz;
         float p7 = w + dz + dy;
         uv[0] = new float[]{p1, w, p2, p6};
         uv[1] = new float[]{p2, p6, p3, w};
         uv[2] = new float[]{u, p6, p1, p7};
         uv[3] = new float[]{p1, p6, p2, p7};
         uv[4] = new float[]{p2, p6, p4, p7};
         uv[5] = new float[]{p4, p6, p5, p7};
      } else {
         JsonObject faces = uvElement.getAsJsonObject();

         for (int f = 0; f < 6; f++) {
            String side = (testOldFaceUv ? OLD_FACE_UV : FACE_UV)[f];
            if (faces.has(side) && faces.get(side).isJsonObject()) {
               JsonObject face = faces.getAsJsonObject(side);
               float[] a = face.has("uv") ? vec2(face.get("uv")) : new float[]{0.0F, 0.0F};
               float[] s = face.has("uv_size") ? vec2(face.get("uv_size")) : new float[]{0.0F, 0.0F};
               uv[f] = new float[]{a[0], a[1], a[0] + s[0], a[1] + s[1]};
            }
         }
      }

      boolean flip = box && mirror;

      for (int fx = 0; fx < 6; fx++) {
         if (uv[fx] != null) {
            float u1 = uv[fx][0] / this.texWidth;
            float v1 = uv[fx][1] / this.texHeight;
            float u2 = uv[fx][2] / this.texWidth;
            float v2 = uv[fx][3] / this.texHeight;
            float[][] corner = new float[4][];
            float[][] tex = new float[][]{{u2, v1}, {u1, v1}, {u1, v2}, {u2, v2}};

            for (int k = 0; k < 4; k++) {
               corner[k] = v[CORNERS[fx][k]];
            }

            if (flip) {
               float[] t0 = corner[0];
               corner[0] = corner[3];
               corner[3] = t0;
               float[] t1 = corner[1];
               corner[1] = corner[2];
               corner[2] = t1;
               float[] s0 = tex[0];
               tex[0] = tex[3];
               tex[3] = s0;
               float[] s1 = tex[1];
               tex[1] = tex[2];
               tex[2] = s1;
            }

            float[] q = new float[23];

            for (int k = 0; k < 4; k++) {
               q[k * 5] = corner[k][0];
               q[k * 5 + 1] = corner[k][1];
               q[k * 5 + 2] = corner[k][2];
               q[k * 5 + 3] = tex[k][0];
               q[k * 5 + 4] = tex[k][1];
            }

            q[20] = NORMALS[fx][0] * (flip ? -1 : 1);
            q[21] = NORMALS[fx][1];
            q[22] = NORMALS[fx][2];
            out.add(q);
         }
      }
   }

   static float[] vec(JsonElement e, float fallback) {
      float[] r = new float[]{fallback, fallback, fallback};
      if (e == null) {
         return r;
      } else {
         if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();

            for (int i = 0; i < 3 && i < a.size(); i++) {
               r[i] = number(a.get(i));
            }
         } else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            float v = e.getAsFloat();
            r[0] = r[1] = r[2] = v;
         }

         return r;
      }
   }

   private static float[] vec2(JsonElement e) {
      JsonArray a = e.getAsJsonArray();
      return new float[]{number(a.get(0)), number(a.get(1))};
   }

   static float number(JsonElement e) {
      return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsFloat() : 0.0F;
   }

   @Environment(EnvType.CLIENT)
   static final class Bone {
      final String name;
      PackGeo.Bone parent;
      final List<PackGeo.Bone> children = new ArrayList<>();
      float x;
      float y;
      float z;
      float rx;
      float ry;
      float rz;
      float[] quads = new float[0];
      int quadCount;
      final float[] pivot = new float[3];
      float ox;
      float oy;
      float oz;
      final Quaternionf q = new Quaternionf();
      float sx = 1.0F;
      float sy = 1.0F;
      float sz = 1.0F;
      byte[] part;

      Bone(String name) {
         this.name = name;
      }

      void reset() {
         this.ox = this.oy = this.oz = 0.0F;
         this.q.identity();
         this.sx = this.sy = this.sz = 1.0F;
      }

      void transform(MatrixStack pose) {
         pose.translate(this.ox, this.oy, this.oz);
         pose.translate(this.x / 16.0F, this.y / 16.0F, this.z / 16.0F);
         if (this.rz != 0.0F) {
            pose.multiply(new Quaternionf().rotationZ(this.rz));
         }

         if (this.ry != 0.0F) {
            pose.multiply(new Quaternionf().rotationY(this.ry));
         }

         if (this.rx != 0.0F) {
            pose.multiply(new Quaternionf().rotationX(this.rx));
         }

         pose.multiply(this.q);
         pose.scale(this.sx, this.sy, this.sz);
      }

      boolean hasCubes() {
         if (this.quadCount > 0) {
            return true;
         } else {
            for (PackGeo.Bone child : this.children) {
               if (child.hasCubes()) {
                  return true;
               }
            }

            return false;
         }
      }

      void emit(Entry entry, VertexConsumer out, int color, int overlay, int light) {
         this.emit(entry, out, color, overlay, light, -1);
      }

      void emit(Entry entry, VertexConsumer out, int color, int overlay, int light, int only) {
         Matrix4f m = entry.getPositionMatrix();
         Matrix3f n = entry.getNormalMatrix();
         Vector3f p = new Vector3f();
         Vector3f nn = new Vector3f();
         float[] d = this.quads;

         for (int i = 0; i < this.quadCount; i++) {
            if (only < 0 || (this.part == null ? 0 : this.part[i]) == only) {
               int o = i * 23;
               n.transform(d[o + 20], d[o + 21], d[o + 22], nn);

               for (int v = 0; v < 4; v++) {
                  int b = o + v * 5;
                  m.transformPosition(d[b] / 16.0F, d[b + 1] / 16.0F, d[b + 2] / 16.0F, p);
                  out.vertex(p.x, p.y, p.z, color, d[b + 3], d[b + 4], overlay, light, nn.x, nn.y, nn.z);
               }
            }
         }
      }
   }
}
