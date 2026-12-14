package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.tag.ItemTags;
import ru.avdeeeeeva.manager.event_impl.DoAttackEvent;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.player.CombatUtil;

@ModuleInfo(
   name = "MaceSwap",
   desc = "Swaps to your mace when you attack, then switches back",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class MaceSwap extends Module {
   public final BooleanSetting windBurst = new BooleanSetting(this, "Wind Burst", true);
   public final BooleanSetting breach = new BooleanSetting(this, "Breach", true);
   public final StringSetting swapFrom = new StringSetting(this, "Swap From Item", "");
   public final BooleanSetting onlySword = new BooleanSetting(this, "Only Sword", false);
   public final BooleanSetting onlyAxe = new BooleanSetting(this, "Only Axe", false);
   public final BooleanSetting switchBack = new BooleanSetting(this, "Switch Back", true);
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Delay", 0.0F, 0.0F, 20.0F, 1.0F).setVisible(this.switchBack::getValue);
   private boolean restoring;
   private int previousSlot = -1;
   private int restoreTicks;

   public static boolean isBusy() {
      MaceSwap module = Instance.get(MaceSwap.class);
      return module != null && module.isEnabled() && module.restoring;
   }

   public static Item swapFromItem() {
      MaceSwap module = Instance.get(MaceSwap.class);
      return module == null ? null : CombatUtil.parseItem(module.swapFrom.getValue());
   }

   @Override
   protected void onEnable() {
      this.reset();
   }

   private void reset() {
      this.previousSlot = -1;
      this.restoreTicks = 0;
      this.restoring = false;
   }

   @EventHandler
   public void onAttack(DoAttackEvent event) {
      if (mc.player != null) {
         ItemStack hand = mc.player.getMainHandStack();
         if (!hand.isOf(Items.MACE)) {
            Item from = CombatUtil.parseItem(this.swapFrom.getValue());
            if (from == null || hand.isOf(from)) {
               boolean sword = hand.isIn(ItemTags.SWORDS);
               boolean axe = hand.isIn(ItemTags.AXES);
               if (this.onlySword.getValue() && this.onlyAxe.getValue()) {
                  if (!sword && !axe) {
                     return;
                  }
               } else if (this.onlySword.getValue() && !sword || this.onlyAxe.getValue() && !axe) {
                  return;
               }

               if (this.previousSlot == -1) {
                  this.previousSlot = mc.player.getInventory().getSelectedSlot();
               }

               if (this.windBurst.getValue() == this.breach.getValue()) {
                  CombatUtil.selectItem(Items.MACE);
               } else if (this.windBurst.getValue()) {
                  CombatUtil.selectStack(stack -> stack.isOf(Items.MACE) && CombatUtil.hasEnchantment(stack, Enchantments.WIND_BURST));
               } else {
                  CombatUtil.selectStack(stack -> stack.isOf(Items.MACE) && CombatUtil.hasEnchantment(stack, Enchantments.BREACH));
               }

               this.restoring = true;
            }
         }
      }
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.currentScreen == null && mc.player != null && this.restoring) {
         if (this.switchBack.getValue()) {
            if (this.restoreTicks < Math.round(this.switchDelay.getValue())) {
               this.restoreTicks++;
               return;
            }

            CombatUtil.selectSlot(this.previousSlot);
         }

         this.reset();
      }
   }
}
