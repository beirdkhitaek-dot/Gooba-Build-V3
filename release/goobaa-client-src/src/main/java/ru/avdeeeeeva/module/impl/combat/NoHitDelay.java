package ru.avdeeeeeva.module.impl.combat;

import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import ru.avdeeeeeva.manager.event_impl.BlockBreakingEvent;
import ru.avdeeeeeva.manager.event_impl.DoAttackEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BlockListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "No Hit Delay",
   desc = "Stops swings at air and blocks so they don't reset your attack cooldown",
   category = Category.COMBAT,
   subcategory = Subcategory.SWORD_PVP
)
@Environment(EnvType.CLIENT)
public class NoHitDelay extends Module {
   public final BooleanSetting onlyItem = new BooleanSetting(this, "Only Item", true);
   public final StringSetting item = new StringSetting(this, "Item", "").setVisible(this.onlyItem::getValue);
   public final BooleanSetting air = new BooleanSetting(this, "Air", true);
   public final BooleanSetting blocks = new BooleanSetting(this, "Blocks", false);
   public final BlockListSetting whitelist = new BlockListSetting(this, "Whitelist").setVisible(this.blocks::getValue);

   private boolean matchesItem() {
      return mc.player != null && (!this.onlyItem.getValue() || CombatUtil.holdingItem(this.item.getValue()));
   }

   private boolean cancelBlockAction() {
      if (!this.blocks.getValue()) {
         return false;
      } else {
         Set<Block> allowed = this.whitelist.resolveBlocks();
         if (allowed.isEmpty()) {
            return true;
         } else {
            return mc.world != null && mc.crosshairTarget instanceof BlockHitResult hit
               ? !allowed.contains(mc.world.getBlockState(hit.getBlockPos()).getBlock())
               : true;
         }
      }
   }

   @EventHandler
   public void onAttack(DoAttackEvent event) {
      if (this.matchesItem() && mc.crosshairTarget != null) {
         switch (mc.crosshairTarget.getType()) {
            case MISS:
               if (this.air.getValue()) {
                  event.cancel();
               }
               break;
            case BLOCK:
               if (this.cancelBlockAction()) {
                  event.cancel();
               }
         }
      }
   }

   @EventHandler
   public void onBlockBreaking(BlockBreakingEvent event) {
      if (this.matchesItem() && mc.crosshairTarget != null && mc.crosshairTarget.getType() == Type.BLOCK && this.cancelBlockAction()) {
         event.cancel();
      }
   }
}
