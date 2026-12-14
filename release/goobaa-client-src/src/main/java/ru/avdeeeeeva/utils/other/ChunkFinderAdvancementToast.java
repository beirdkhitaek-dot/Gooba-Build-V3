package ru.avdeeeeeva.utils.other;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.client.toast.Toast.Visibility;

@Environment(EnvType.CLIENT)
public class ChunkFinderAdvancementToast implements Toast {
   private static final Identifier ADVANCEMENT_TOAST = Identifier.of("minecraft", "toast/advancement");
   private final String titleStr;
   private final String descStr;
   private final ItemStack itemStack;
   private Visibility visibility = Visibility.SHOW;
   private static final int TITLE_COLOR = -5157633;
   private static final int DESC_COLOR = -6564;

   public ChunkFinderAdvancementToast(String title, String description, ItemStack itemStack) {
      this.titleStr = title;
      this.descStr = description;
      this.itemStack = itemStack;
   }

   public void draw(DrawContext context, TextRenderer textRenderer, long startTime) {
      context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, ADVANCEMENT_TOAST, 0, 0, 160, 32);
      if (this.itemStack != null && !this.itemStack.isEmpty()) {
         context.drawItem(this.itemStack, 8, 8);
      }

      context.drawText(textRenderer, this.titleStr, 34, 7, -5157633, false);
      context.drawText(textRenderer, this.descStr, 34, 18, -6564, false);
   }

   public void update(ToastManager manager, long time) {
      if (time >= 5000L) {
         this.visibility = Visibility.HIDE;
      }
   }

   public Visibility getVisibility() {
      return this.visibility;
   }
}
