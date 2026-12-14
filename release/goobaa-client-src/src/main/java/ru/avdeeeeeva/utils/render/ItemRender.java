package ru.avdeeeeeva.utils.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.random.Random;
import net.minecraft.item.ItemDisplayContext;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public class ItemRender {
   private static final MinecraftClient mc = MinecraftClient.getInstance();
   private static final Map<String, ItemRender.CachedSprite> SPRITE_CACHE = new ConcurrentHashMap<>();
   private static final Random RANDOM = Random.create();
   private static final int FORCED_GUI_SCALE = 2;

   private static int getCurrentGuiScale() {
      int scale = (Integer)mc.options.getGuiScale().getValue();
      if (scale == 0) {
         scale = mc.getWindow().calculateScaleFactor(0, mc.forcesUnicodeFont());
      }

      return scale;
   }

   private static float getScaleCompensation() {
      return 2.0F / getCurrentGuiScale();
   }

   public static boolean isBlockItem(ItemStack stack) {
      return stack.getItem() instanceof BlockItem;
   }

   public static boolean isPotionItem(ItemStack stack) {
      return stack.getItem() == Items.POTION
         || stack.getItem() == Items.SPLASH_POTION
         || stack.getItem() == Items.LINGERING_POTION
         || stack.getItem() == Items.TIPPED_ARROW;
   }

   public static boolean hasGlint(ItemStack stack) {
      return stack.hasGlint();
   }

   public static boolean needsContextRender(ItemStack stack) {
      return isBlockItem(stack) || isPotionItem(stack) || hasGlint(stack);
   }

   public static void drawItem(ItemStack stack, float x, float y, float scale, float alpha) {
      drawItem(stack, x, y, scale, alpha, -1);
   }

   public static void drawItem(ItemStack stack, float x, float y, float scale, float alpha, int tintColor) {
      if (!stack.isEmpty() && !(alpha <= 0.01F) && !needsContextRender(stack)) {
         Sprite sprite = getSpriteForStack(stack);
         if (sprite != null) {
            int color = applyAlpha(tintColor, alpha);
            float size = 16.0F * scale;
            Render2D.drawSprite(sprite, x, y, size, size, color, true);
         }
      }
   }

   public static void drawBlockItem(DrawContext context, ItemStack stack, float x, float y, float scale, float alpha) {
      if (!stack.isEmpty() && !(alpha <= 0.01F)) {
         float compensation = getScaleCompensation();
         float finalScale = scale * compensation;
         float size = 16.0F * scale;
         float centerX = x + size / 2.0F;
         float centerY = y + size / 2.0F;
         Matrix3x2fStack matrices = context.getMatrices();
         matrices.pushMatrix();
         matrices.translate(centerX, centerY);
         matrices.scale(finalScale, finalScale);
         matrices.translate(-8.0F, -8.0F);
         context.drawItem(stack, 0, 0);
         matrices.popMatrix();
      }
   }

   public static void drawItemWithContext(DrawContext context, ItemStack stack, float x, float y, float scale, float alpha) {
      if (!stack.isEmpty() && !(alpha <= 0.01F)) {
         float compensation = getScaleCompensation();
         float finalScale = scale * compensation;
         float size = 16.0F * scale;
         float centerX = x + size / 2.0F;
         float centerY = y + size / 2.0F;
         Matrix3x2fStack matrices = context.getMatrices();
         matrices.pushMatrix();
         matrices.translate(centerX, centerY);
         matrices.scale(finalScale, finalScale);
         matrices.translate(-8.0F, -8.0F);
         context.drawItem(stack, 0, 0);
         matrices.popMatrix();
      }
   }

   public static void drawItemCentered(ItemStack stack, float centerX, float centerY, float scale, float alpha) {
      float size = 16.0F * scale;
      float x = centerX - size / 2.0F;
      float y = centerY - size / 2.0F;
      drawItem(stack, x, y, scale, alpha);
   }

   public static void drawItemCenteredWithContext(DrawContext context, ItemStack stack, float centerX, float centerY, float scale, float alpha) {
      float size = 16.0F * scale;
      float x = centerX - size / 2.0F;
      float y = centerY - size / 2.0F;
      drawItemWithContext(context, stack, x, y, scale, alpha);
   }

   public static void drawItemCenteredAntialiased(DrawContext context, ItemStack stack, float centerX, float centerY, float scale, float alpha) {
      if (!stack.isEmpty() && !(alpha <= 0.01F)) {
         float size = 16.0F * scale;
         Sprite sprite = getSpriteForStack(stack);
         if (sprite != null) {
            Render2D.drawSprite(sprite, centerX - size * 0.5F, centerY - size * 0.5F, size, size, applyAlpha(-1, alpha), true);
         } else {
            drawItemCenteredWithContext(context, stack, centerX, centerY, scale, alpha);
         }
      }
   }

   public static Sprite getSpriteForStack(ItemStack stack) {
      String cacheKey = getCacheKey(stack);
      ItemRender.CachedSprite cached = SPRITE_CACHE.get(cacheKey);
      if (cached != null) {
         return cached.sprite;
      } else {
         try {
            ItemRenderState state = new ItemRenderState();
            mc.getItemModelManager().clearAndUpdate(state, stack, ItemDisplayContext.GUI, mc.world, null, 0);
            Sprite sprite = state.getParticleSprite(RANDOM);
            if (sprite != null) {
               SPRITE_CACHE.put(cacheKey, new ItemRender.CachedSprite(sprite));
               return sprite;
            }
         } catch (Exception var5) {
         }

         return null;
      }
   }

   private static String getCacheKey(ItemStack stack) {
      return stack.getItem().toString() + "_" + stack.getComponents().hashCode();
   }

   private static int applyAlpha(int color, float alpha) {
      int a = (int)((color >> 24 & 0xFF) * alpha);
      return a << 24 | color & 16777215;
   }

   public static void clearCache() {
      SPRITE_CACHE.clear();
   }

   @Environment(EnvType.CLIENT)
   private record CachedSprite(Sprite sprite) {
   }
}
