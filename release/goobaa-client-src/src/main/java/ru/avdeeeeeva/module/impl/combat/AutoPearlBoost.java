package ru.avdeeeeeva.module.impl.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.option.KeyBinding;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventPreTick;
import ru.avdeeeeeva.manager.event_impl.WorldLoadEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.player.CombatUtil;
import ru.avdeeeeeva.utils.player.HumanRotation;
import ru.avdeeeeeva.utils.player.KeyPress;

@ModuleInfo(
   name = "Auto Pearl Boost",
   desc = "Looks up, throws a pearl then a wind charge, and opens your elytra after",
   category = Category.COMBAT,
   subcategory = Subcategory.MACE_PVP
)
@Environment(EnvType.CLIENT)
public class AutoPearlBoost extends Module {
   public final BindSetting activateKey = new BindSetting(this, "Activate Key", -1, true);
   public final SliderSetting lookPitch = new SliderSetting(this, "Look Pitch", -90.0F, -90.0F, -45.0F, 1.0F);
   public final SliderSetting turnSpeed = new SliderSetting(this, "Look Speed", 12.0F, 1.0F, 20.0F, 0.5F);
   public final SliderSetting windDelay = new SliderSetting(this, "Throw Gap", 1.0F, 1.0F, 10.0F, 1.0F);
   public final SliderSetting swapDelay = new SliderSetting(this, "Swap Delay", 1.0F, 0.0F, 4.0F, 1.0F);
   public final BooleanSetting wearElytra = new BooleanSetting(this, "Wear Elytra", true);
   public final SliderSetting glideTimeout = new SliderSetting(this, "Glide Timeout", 5.0F, 1.0F, 15.0F, 0.5F).setVisible(this.wearElytra::getValue);
   public final SliderSetting endSlot = new SliderSetting(this, "End Slot", 0.0F, 0.0F, 9.0F, 1.0F);
   private final HumanRotation rotation = new HumanRotation();
   private final Deque<AutoPearlBoost.Press> presses = new ArrayDeque<>();
   private AutoPearlBoost.Phase phase = AutoPearlBoost.Phase.IDLE;
   private int ticks;
   private int pressCooldown;
   private int settle;
   private int startSlot = -1;
   private boolean keyWasDown;
   private boolean holdingJump;
   private int jumpReleasedFor;

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent event) {
      this.reset();
   }

   private void reset() {
      this.releaseJump();
      this.rotation.stop();
      this.presses.clear();
      this.phase = AutoPearlBoost.Phase.IDLE;
      this.ticks = 0;
      this.pressCooldown = 0;
      this.settle = 0;
      this.startSlot = -1;
   }

   private void finish() {
      int chosen = Math.round(this.endSlot.getValue());
      int slot = chosen >= 1 ? chosen - 1 : this.startSlot;
      this.reset();
      if (slot != -1 && mc.player != null && mc.player.getInventory().getSelectedSlot() != slot) {
         KeyPress.hotbar(slot);
      }
   }

   private void go(AutoPearlBoost.Phase next) {
      this.phase = next;
      this.ticks = 0;
   }

   @EventHandler
   public void onTick(EventPreTick event) {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         boolean keyDown = mc.currentScreen == null && CombatUtil.isPressed(this.activateKey.get());
         boolean pressed = keyDown && !this.keyWasDown;
         this.keyWasDown = keyDown;
         if (this.phase == AutoPearlBoost.Phase.IDLE) {
            if (pressed) {
               this.start();
            }
         } else if (!pressed && mc.player.isAlive() && mc.currentScreen == null) {
            this.ticks++;
            if (this.holdingJump) {
               this.releaseJump();
            } else {
               this.jumpReleasedFor++;
            }

            this.playPresses();
            switch (this.phase) {
               case LOOK:
                  this.look();
                  break;
               case THROW:
                  this.throwItems();
                  break;
               case GLIDE:
                  this.glide();
            }
         } else {
            this.finish();
         }
      }
   }

   private void start() {
      if (hotbar(stack -> stack.isOf(Items.ENDER_PEARL)) != -1 && hotbar(stack -> stack.isOf(Items.WIND_CHARGE)) != -1) {
         this.startSlot = mc.player.getInventory().getSelectedSlot();
         this.jumpReleasedFor = 10;
         this.rotation.target(mc.player.getYaw(), this.lookPitch.getValue(), this.turnSpeed.getValue().floatValue());
         this.go(AutoPearlBoost.Phase.LOOK);
      }
   }

   private void look() {
      this.rotation.target(mc.player.getYaw(), this.lookPitch.getValue(), this.turnSpeed.getValue().floatValue());
      if (this.rotation.error() < 18.0 || this.ticks > 10) {
         int pearl = hotbar(stack -> stack.isOf(Items.ENDER_PEARL));
         int wind = hotbar(stack -> stack.isOf(Items.WIND_CHARGE));
         if (pearl == -1 || wind == -1) {
            this.finish();
            return;
         }

         this.presses.clear();
         this.presses.add(new AutoPearlBoost.Press(null, pearl, 0));
         this.presses.add(new AutoPearlBoost.Press(mc.options.useKey, -1, Math.round(this.windDelay.getValue())));
         this.presses.add(new AutoPearlBoost.Press(null, wind, 0));
         this.presses.add(new AutoPearlBoost.Press(mc.options.useKey, -1, 0));
         this.go(AutoPearlBoost.Phase.THROW);
      }
   }

   private void throwItems() {
      this.rotation.target(mc.player.getYaw(), this.lookPitch.getValue(), this.turnSpeed.getValue().floatValue());
      if (!this.busy()) {
         this.rotation.stop();
         if (!this.wearElytra.getValue()) {
            this.finish();
         } else {
            this.go(AutoPearlBoost.Phase.GLIDE);
         }
      }
   }

   private void glide() {
      if (!this.busy()) {
         if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            if (hotbar(stack -> stack.isOf(Items.ELYTRA)) == -1) {
               this.finish();
            } else {
               this.queueUse(stack -> stack.isOf(Items.ELYTRA));
            }
         } else if (mc.player.isGliding()) {
            this.finish();
         } else {
            if (!mc.player.isOnGround() && mc.player.getVelocity().y < 0.3 && this.jumpReleasedFor >= 2) {
               this.pressJump();
            }

            if (this.ticks > Math.round(this.glideTimeout.getValue() * 20.0F)) {
               this.finish();
            }
         }
      }
   }

   private boolean busy() {
      return !this.presses.isEmpty() || this.settle > 0;
   }

   private void queueUse(Predicate<ItemStack> item) {
      int slot = hotbar(item);
      if (slot != -1) {
         if (mc.player.getInventory().getSelectedSlot() != slot) {
            this.presses.add(new AutoPearlBoost.Press(null, slot, Math.round(this.swapDelay.getValue())));
         }

         this.presses.add(new AutoPearlBoost.Press(mc.options.useKey, -1, 0));
      }
   }

   private void playPresses() {
      if (this.presses.isEmpty() && this.settle > 0) {
         this.settle--;
      }

      AutoPearlBoost.Press press;
      if (this.pressCooldown > 0) {
         this.pressCooldown--;
      } else {
         while ((press = this.presses.poll()) != null) {
            this.settle = 2;
            if (press.key() == null) {
               KeyPress.hotbar(press.slot());
            } else {
               KeyPress.press(press.key());
            }

            if (press.after() > 0) {
               this.pressCooldown = press.after() - 1;
               return;
            }
         }
      }
   }

   private void pressJump() {
      mc.options.jumpKey.setPressed(true);
      this.holdingJump = true;
      this.jumpReleasedFor = 0;
   }

   private void releaseJump() {
      if (this.holdingJump) {
         this.holdingJump = false;
         KeyBinding.updatePressedStates();
      }
   }

   private static int hotbar(Predicate<ItemStack> filter) {
      for (int slot = 0; slot < 9; slot++) {
         if (filter.test(mc.player.getInventory().getStack(slot))) {
            return slot;
         }
      }

      return -1;
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (this.phase != AutoPearlBoost.Phase.IDLE) {
         this.rotation.update();
      }
   }

   private static enum Phase {
      IDLE,
      LOOK,
      THROW,
      GLIDE;
   }

   private record Press(KeyBinding key, int slot, int after) {
   }
}
