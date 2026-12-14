package ru.avdeeeeeva.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.DataComponentTypes;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.WeaponSwapUtil;

@ModuleInfo(
   name = "SpearSwap",
   desc = "Swaps to a Lunge spear, jabs and returns to the previous hotbar slot",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class SpearSwap extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Mode", "Auto", "Bind");
   public final BindSetting activationKey = new BindSetting(this, "Activation Key", 82).setVisible(() -> this.mode.is("Bind"));
   public final SliderSetting switchDelay = new SliderSetting(this, "Switch Delay", 0.0F, 0.0F, 500.0F, 1.0F);
   private static SpearSwap instance;
   private int previousSlot = -1;
   private int spearSlot = -1;
   private long nextActionAt;

   public SpearSwap() {
      instance = this;
   }

   public static boolean isBusy() {
      return instance != null && instance.isEnabled() && instance.previousSlot != -1;
   }

   @EventHandler
   public void onPreTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         boolean active = mc.currentScreen == null && mc.player.isAlive() && !mc.player.isSpectator() && (this.mode.is("Auto") || this.held());
         long now = System.currentTimeMillis();
         if (this.previousSlot == -1) {
            if (active
               && now >= this.nextActionAt
               && !AutoTotem.isEquipping()
               && !MaceSwap.isBusy()
               && !ShieldBreaker.isBusy()
               && !DoubleAnchor.isBusy()
               && !mc.player.isUsingItem()
               && !mc.player.isTouchingWater()
               && !mc.player.isGliding()
               && (mc.player.isCreative() || mc.player.getHungerManager().getFoodLevel() >= 6)) {
               int slot = WeaponSwapUtil.find(stackx -> stackx.isIn(ItemTags.SPEARS), Enchantments.LUNGE);
               if (slot != -1) {
                  ItemStack stack = mc.player.getInventory().getStack(slot);
                  PiercingWeaponComponent piercing = (PiercingWeaponComponent)stack.get(DataComponentTypes.PIERCING_WEAPON);
                  if (piercing != null && !mc.player.isBelowMinimumAttackCharge(stack, 0)) {
                     this.previousSlot = mc.player.getInventory().getSelectedSlot();
                     this.spearSlot = slot;
                     WeaponSwapUtil.select(slot);
                     boolean attacked = false;

                     try {
                        mc.interactionManager.attackWithPiercingWeapon(piercing);
                        mc.player.swingHand(Hand.MAIN_HAND);
                        attacked = true;
                     } finally {
                        this.nextActionAt = now + Math.round(this.switchDelay.getValue());
                        if (!attacked || this.switchDelay.getValue() <= 0.0F) {
                           this.restore();
                        }
                     }
                  }
               }
            }
         } else if (!active || now >= this.nextActionAt || AutoTotem.isEquipping()) {
            this.restore();
         }
      } else {
         this.reset();
      }
   }

   private boolean held() {
      int key = this.activationKey.get();
      if (key < 0) {
         return false;
      } else {
         return key <= 7 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key) == 1 : InputUtil.isKeyPressed(mc.getWindow(), key);
      }
   }

   private void restore() {
      if (mc.player != null && mc.player.isAlive() && mc.player.getInventory().getSelectedSlot() == this.spearSlot) {
         WeaponSwapUtil.select(this.previousSlot);
      }

      this.previousSlot = -1;
      this.spearSlot = -1;
      this.nextActionAt = System.currentTimeMillis() + Math.round(this.switchDelay.getValue());
   }

   private void reset() {
      this.previousSlot = -1;
      this.spearSlot = -1;
      this.nextActionAt = 0L;
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.restore();
      this.reset();
   }
}
