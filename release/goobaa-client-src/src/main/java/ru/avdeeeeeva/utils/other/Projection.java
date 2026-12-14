package ru.avdeeeeeva.utils.other;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.joml.Vector4f;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
public final class Projection implements IMinecraft {
   private static final double NEAR_PLANE = 0.05;

   public static Vec3d worldSpaceToScreenSpace(Vec3d pos) {
      Camera camera = mc.getEntityRenderDispatcher().camera;
      if (camera == null) {
         return Vec3d.ZERO;
      } else {
         int displayHeight = mc.getWindow().getFramebufferHeight();
         int[] viewport = new int[]{0, 0, mc.getWindow().getFramebufferWidth(), displayHeight};
         Vector3f target = new Vector3f();
         double deltaX = pos.x - camera.getCameraPos().x;
         double deltaY = pos.y - camera.getCameraPos().y;
         double deltaZ = pos.z - camera.getCameraPos().z;
         Vector4f transformedCoordinates = new Vector4f((float)deltaX, (float)deltaY, (float)deltaZ, 1.0F);
         transformedCoordinates.mul(RenderUtil.Render3D.lastWorldSpaceMatrix);
         Matrix4f matrixProj = new Matrix4f(RenderUtil.Render3D.lastProjMat);
         Matrix4f matrixModel = new Matrix4f(RenderUtil.Render3D.lastModMat);
         matrixProj.mul(matrixModel).project(transformedCoordinates.x(), transformedCoordinates.y(), transformedCoordinates.z(), viewport, target);
         return new Vec3d(target.x / 2.0, (displayHeight - target.y) / 2.0, target.z);
      }
   }

   private static Matrix4d toMatrix4d(Matrix4f mat) {
      Matrix4d result = new Matrix4d();
      result.m00(mat.m00()).m01(mat.m01()).m02(mat.m02()).m03(mat.m03());
      result.m10(mat.m10()).m11(mat.m11()).m12(mat.m12()).m13(mat.m13());
      result.m20(mat.m20()).m21(mat.m21()).m22(mat.m22()).m23(mat.m23());
      result.m30(mat.m30()).m31(mat.m31()).m32(mat.m32()).m33(mat.m33());
      return result;
   }

   private static double getViewZ(Vec3d pos, Vec3d cameraPos) {
      double deltaX = pos.x - cameraPos.x;
      double deltaY = pos.y - cameraPos.y;
      double deltaZ = pos.z - cameraPos.z;
      Matrix4d worldSpace = toMatrix4d(RenderUtil.Render3D.lastWorldSpaceMatrix);
      Vector4d view = new Vector4d(deltaX, deltaY, deltaZ, 1.0);
      worldSpace.transform(view);
      return -view.z;
   }

   private static Projection.ClipResult worldSpaceToClipSpaceDouble(Vec3d pos, Vec3d cameraPos) {
      double deltaX = pos.x - cameraPos.x;
      double deltaY = pos.y - cameraPos.y;
      double deltaZ = pos.z - cameraPos.z;
      Matrix4d worldSpace = toMatrix4d(RenderUtil.Render3D.lastWorldSpaceMatrix);
      Vector4d view = new Vector4d(deltaX, deltaY, deltaZ, 1.0);
      worldSpace.transform(view);
      Matrix4d proj = toMatrix4d(RenderUtil.Render3D.lastProjMat);
      Matrix4d model = toMatrix4d(RenderUtil.Render3D.lastModMat);
      Matrix4d combined = new Matrix4d(proj).mul(model);
      double clipX = combined.m00() * view.x + combined.m10() * view.y + combined.m20() * view.z + combined.m30() * view.w;
      double clipY = combined.m01() * view.x + combined.m11() * view.y + combined.m21() * view.z + combined.m31() * view.w;
      double clipZ = combined.m02() * view.x + combined.m12() * view.y + combined.m22() * view.z + combined.m32() * view.w;
      double clipW = combined.m03() * view.x + combined.m13() * view.y + combined.m23() * view.z + combined.m33() * view.w;
      return new Projection.ClipResult(clipX, clipY, clipZ, clipW, -view.z);
   }

   private static Vec3d clipToScreenDouble(Projection.ClipResult clip, int[] viewport, int displayHeight, double scale) {
      double w = clip.w;
      if (Math.abs(w) < 1.0E-14) {
         return new Vec3d(viewport[2] / scale / 2.0, displayHeight / scale / 2.0, 0.0);
      } else {
         double invW = 1.0 / w;
         double ndcX = clip.x * invW;
         double ndcY = clip.y * invW;
         double ndcZ = clip.z * invW;
         double screenX = (ndcX * 0.5 + 0.5) * viewport[2] / scale;
         double screenY = (displayHeight - (ndcY * 0.5 + 0.5) * viewport[3]) / scale;
         double screenZ = ndcZ * 0.5 + 0.5;
         return new Vec3d(screenX, screenY, w > 0.0 ? screenZ : -1.0);
      }
   }

   public static double getDistanceToGround() {
      if (mc.player != null && mc.world != null) {
         for (double y = mc.player.getY(); y > 0.0; y -= 0.1) {
            if (!mc.world.getBlockState(mc.player.getBlockPos().down((int)(mc.player.getY() - y + 1.0))).isAir()) {
               return mc.player.getY() - y;
            }
         }

         return 256.0;
      } else {
         return 256.0;
      }
   }

   public static Vec3d interpolate(Entity entity) {
      float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
      return entity.getLerpedPos(tickDelta);
   }

   public static Vec3d interpolate(Entity entity, float tickDelta) {
      return entity.getLerpedPos(tickDelta);
   }

   public static Vector4d getVector4D(Entity ent) {
      return getVector4D(ent, mc.getRenderTickCounter().getTickProgress(true));
   }

   public static Vector4d getVector4D(Entity ent, float tickDelta) {
      if (ent == null) {
         return null;
      } else {
         Camera camera = mc.getEntityRenderDispatcher().camera;
         if (camera == null) {
            return null;
         } else {
            Vec3d cameraPos = camera.getCameraPos();
            Vec3d interp = ent.getLerpedPos(tickDelta);
            Vec3d entityPos = ent.getEntityPos();
            Box box = ent.getBoundingBox().offset(interp.subtract(entityPos));
            Vec3d boxCenter = box.getCenter();
            double centerViewZ = getViewZ(boxCenter, cameraPos);
            if (centerViewZ < -5.0) {
               return null;
            } else {
               int displayHeight = mc.getWindow().getFramebufferHeight();
               int[] viewport = new int[]{0, 0, mc.getWindow().getFramebufferWidth(), displayHeight};
               double scale = 2.0;
               double screenW = mc.getWindow().getFramebufferWidth() / 2.0;
               double screenH = mc.getWindow().getFramebufferHeight() / 2.0;
               Vec3d[] corners = new Vec3d[]{
                  new Vec3d(box.minX, box.minY, box.minZ),
                  new Vec3d(box.minX, box.minY, box.maxZ),
                  new Vec3d(box.maxX, box.minY, box.minZ),
                  new Vec3d(box.maxX, box.minY, box.maxZ),
                  new Vec3d(box.minX, box.maxY, box.minZ),
                  new Vec3d(box.minX, box.maxY, box.maxZ),
                  new Vec3d(box.maxX, box.maxY, box.minZ),
                  new Vec3d(box.maxX, box.maxY, box.maxZ)
               };
               int[][] edges = new int[][]{{0, 1}, {0, 2}, {1, 3}, {2, 3}, {4, 5}, {4, 6}, {5, 7}, {6, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
               Projection.ClipResult[] clipResults = new Projection.ClipResult[8];

               for (int i = 0; i < 8; i++) {
                  clipResults[i] = worldSpaceToClipSpaceDouble(corners[i], cameraPos);
                  if (clipResults[i] == null) {
                     return null;
                  }
               }

               double minX = Double.MAX_VALUE;
               double minY = Double.MAX_VALUE;
               double maxX = -Double.MAX_VALUE;
               double maxY = -Double.MAX_VALUE;
               int visibleCount = 0;

               for (int ix = 0; ix < 8; ix++) {
                  Projection.ClipResult clip = clipResults[ix];
                  if (clip.viewZ > 0.05) {
                     visibleCount++;
                     Vec3d screen = clipToScreenDouble(clip, viewport, displayHeight, scale);
                     double px = clampScreenX(screen.x, screenW);
                     double py = clampScreenY(screen.y, screenH);
                     minX = Math.min(minX, px);
                     minY = Math.min(minY, py);
                     maxX = Math.max(maxX, px);
                     maxY = Math.max(maxY, py);
                  }
               }

               for (int[] edge : edges) {
                  Projection.ClipResult c0 = clipResults[edge[0]];
                  Projection.ClipResult c1 = clipResults[edge[1]];
                  boolean v0 = c0.viewZ > 0.05;
                  boolean v1 = c1.viewZ > 0.05;
                  if (v0 != v1) {
                     double denom = c1.viewZ - c0.viewZ;
                     if (!(Math.abs(denom) < 1.0E-14)) {
                        double t = (0.05 - c0.viewZ) / denom;
                        t = Math.max(0.0, Math.min(1.0, t));
                        Projection.ClipResult clipped = new Projection.ClipResult(
                           c0.x + t * (c1.x - c0.x), c0.y + t * (c1.y - c0.y), c0.z + t * (c1.z - c0.z), c0.w + t * (c1.w - c0.w), 0.05
                        );
                        Vec3d screen = clipToScreenDouble(clipped, viewport, displayHeight, scale);
                        double px = clampScreenX(screen.x, screenW);
                        double py = clampScreenY(screen.y, screenH);
                        minX = Math.min(minX, px);
                        minY = Math.min(minY, py);
                        maxX = Math.max(maxX, px);
                        maxY = Math.max(maxY, py);
                     }
                  }
               }

               if (visibleCount == 0 && minX == Double.MAX_VALUE) {
                  return null;
               } else if (!(maxX <= minX) && !(maxY <= minY)) {
                  minX = Math.max(-screenW, minX);
                  minY = Math.max(-screenH, minY);
                  maxX = Math.min(screenW * 2.0, maxX);
                  maxY = Math.min(screenH * 2.0, maxY);
                  return new Vector4d(minX, minY, maxX, maxY);
               } else {
                  return null;
               }
            }
         }
      }
   }

   private static double clampScreenX(double x, double screenW) {
      return Math.max(-screenW * 2.0, Math.min(screenW * 3.0, x));
   }

   private static double clampScreenY(double y, double screenH) {
      return Math.max(-screenH * 2.0, Math.min(screenH * 3.0, y));
   }

   private static boolean isPointInFrontDouble(Vec3d point, Vec3d cameraPos, Camera camera) {
      double toPointX = point.x - cameraPos.x;
      double toPointY = point.y - cameraPos.y;
      double toPointZ = point.z - cameraPos.z;
      double yaw = camera.getYaw();
      double pitch = camera.getPitch();
      double yawRad = Math.toRadians(yaw);
      double pitchRad = Math.toRadians(pitch);
      double cosPitch = Math.cos(pitchRad);
      double lookX = -Math.sin(yawRad) * cosPitch;
      double lookY = -Math.sin(pitchRad);
      double lookZ = Math.cos(yawRad) * cosPitch;
      double dot = lookX * toPointX + lookY * toPointY + lookZ * toPointZ;
      return dot > -10.0;
   }

   public static boolean canSee(Vec3d vec3d) {
      Camera camera = mc.gameRenderer.getCamera();
      if (camera == null) {
         return false;
      } else {
         Vec2f angle = fromVec3d(vec3d.subtract(camera.getCameraPos()));
         return Math.abs(MathHelper.wrapDegrees(angle.x - camera.getYaw())) < 90.0F
               && Math.abs(MathHelper.wrapDegrees(angle.y - camera.getPitch())) < 60.0F
            || canSee(new Box(BlockPos.ofFloored(vec3d)));
      }
   }

   public static Vec2f fromVec3d(Vec3d vector) {
      return new Vec2f(
         (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vector.z, vector.x)) - 90.0),
         (float)MathHelper.wrapDegrees(Math.toDegrees(-Math.atan2(vector.y, Math.hypot(vector.x, vector.z))))
      );
   }

   public static boolean canSee(Box box) {
      if (box != null && mc.gameRenderer != null) {
         Camera camera = mc.gameRenderer.getCamera();
         if (camera != null && camera.isReady()) {
            Vec3d cameraPos = camera.getCameraPos();
            Matrix4f viewMatrix = new Matrix4f().rotation(camera.getRotation());
            Matrix4f projectionMatrix = mc.gameRenderer.getBasicProjectionMatrix(((Integer)mc.options.getFov().getValue()).floatValue());
            Frustum frustum = new Frustum(viewMatrix, projectionMatrix);
            frustum.setPosition(cameraPos.x, cameraPos.y, cameraPos.z);
            return frustum.isVisible(box);
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean cantSee(Vector4d vec) {
      if (vec == null) {
         return true;
      } else {
         double screenWidth = mc.getWindow().getFramebufferWidth() / 2.0;
         double screenHeight = mc.getWindow().getFramebufferHeight() / 2.0;
         if (Double.isNaN(vec.x) || Double.isNaN(vec.y) || Double.isNaN(vec.z) || Double.isNaN(vec.w)) {
            return true;
         } else if (!Double.isInfinite(vec.x) && !Double.isInfinite(vec.y) && !Double.isInfinite(vec.z) && !Double.isInfinite(vec.w)) {
            return !(vec.z < -screenWidth) && !(vec.x > screenWidth * 2.0) ? vec.w < -screenHeight || vec.y > screenHeight * 2.0 : true;
         } else {
            return true;
         }
      }
   }

   public static double centerX(Vector4d vec) {
      return vec.x + (vec.z - vec.x) / 2.0;
   }

   public static boolean isInFrontOfCamera(Vec3d worldPos) {
      Camera camera = mc.gameRenderer.getCamera();
      return camera != null && camera.isReady() ? isPointInFrontDouble(worldPos, camera.getCameraPos(), camera) : false;
   }

   private Projection() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   @Environment(EnvType.CLIENT)
   private record ClipResult(double x, double y, double z, double w, double viewZ) {
   }
}
