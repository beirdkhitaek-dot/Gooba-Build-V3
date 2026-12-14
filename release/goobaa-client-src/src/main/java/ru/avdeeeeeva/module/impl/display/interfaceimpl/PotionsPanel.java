package ru.avdeeeeeva.module.impl.display.interfaceimpl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.util.Identifier;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.Registries;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
final class PotionsPanel {
   static final float ICON = 13.0F;
   private static final float DROP = 1.5F;

   private PotionsPanel() {
   }

   static float width(HudPanel.Row row) {
      return row.payload == null ? 0.0F : 23.0F;
   }

   static void draw(HudPanel.Row row, float x, float y, float rowHeight, float scale, float alpha) {
      if (row.payload != null && !(alpha <= 0.01F)) {
         Identifier texture = texture((RegistryEntry<StatusEffect>)row.payload);
         if (texture != null) {
            float size = 13.0F * scale;
            RenderUtil.Images.texture(texture, x, y + (rowHeight - size) * 0.5F + 1.5F * scale, size, size, 0.0F, ColorUtil.applyOpacity(-1, alpha));
         }
      }
   }

   static Identifier texture(RegistryEntry<StatusEffect> effect) {
      if (effect == null) {
         return null;
      } else {
         Identifier id = Registries.STATUS_EFFECT.getId((StatusEffect)effect.value());
         return id == null ? null : Identifier.of(id.getNamespace(), "textures/mob_effect/" + id.getPath() + ".png");
      }
   }
}
