package ru.avdeeeeeva.module.impl.donut;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.PlayerListEntry;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.math.ChatUtils;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Panic Order",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "When staff appear, auto-delivers your elytras to a player's order"
)
@Environment(EnvType.CLIENT)
public class PanicOrder extends Module {
   private static final Set<Integer> STAR_CHARS = Set.of(9733, 9734, 42, 10025, 10026, 10027);
   private static final Pattern NAME = Pattern.compile("^\\w{3,16}$");
   private static final int STEP_TIMEOUT_TICKS = 100;
   public final StringSetting target = new StringSetting(this, "Order Player", "");
   public final StringSetting item = new StringSetting(this, "Order Item", "Elytra");
   public final StringSetting extraStaff = new StringSetting(this, "Extra Staff Names", "DrDonutt, ArchivePedro2");
   public final SliderSetting delay = new SliderSetting(this, "Click Delay", 6.0F, 2.0F, 20.0F, 1.0F);
   public final SliderSetting cooldown = new SliderSetting(this, "Cooldown", 60.0F, 10.0F, 600.0F, 5.0F);
   public final BooleanSetting notify = new BooleanSetting(this, "Notify", true);
   private final Set<String> seenStaff = new HashSet<>();
   private PanicOrder.Step step = PanicOrder.Step.IDLE;
   private int stepTicks;
   private int wait;
   private long lastRun;
   private boolean initialized;

   @Override
   protected void onEnable() {
      this.seenStaff.clear();
      this.initialized = false;
      this.step = PanicOrder.Step.IDLE;
   }

   @Override
   protected void onDisable() {
      this.step = PanicOrder.Step.IDLE;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.player != null && mc.getNetworkHandler() != null) {
         if (this.step == PanicOrder.Step.IDLE) {
            String staff = this.newStaff();
            if (staff != null && System.currentTimeMillis() - this.lastRun >= (long)(this.cooldown.getValue() * 1000.0F)) {
               this.start(staff);
            }
         } else if (this.wait > 0) {
            this.wait--;
         } else if (++this.stepTicks > 100) {
            this.fail("Timed out waiting for the orders menu");
         } else {
            String title = mc.currentScreen instanceof HandledScreen<?> screen ? screen.getTitle().getString().toLowerCase(Locale.ROOT) : "";
            switch (this.step) {
               case OPEN_ORDERS:
                  if (title.startsWith("orders") && !title.contains("->")) {
                     this.next(PanicOrder.Step.CLICK_ORDER);
                  }
                  break;
               case CLICK_ORDER:
                  Slot order = this.findContainerSlot(this.orderMatcher());
                  if (order == null) {
                     this.fail("No " + this.item.getValue() + " order found");
                     return;
                  }

                  this.click(order, SlotActionType.PICKUP);
                  this.next(PanicOrder.Step.DELIVER);
                  break;
               case DELIVER:
                  if (!title.contains("deliver")) {
                     return;
                  }

                  ScreenHandler handler = mc.player.currentScreenHandler;
                  int moved = 0;

                  for (Slot slot : handler.slots) {
                     if (slot.inventory instanceof PlayerInventory && this.isDeliverItem(slot.getStack())) {
                        this.click(slot, SlotActionType.QUICK_MOVE);
                        moved++;
                     }
                  }

                  if (moved == 0) {
                     mc.player.closeHandledScreen();
                     this.fail("No " + this.item.getValue() + " in your inventory");
                     return;
                  }

                  this.next(PanicOrder.Step.ESCAPE_TO_CONFIRM);
                  break;
               case ESCAPE_TO_CONFIRM:
                  mc.player.closeHandledScreen();
                  this.next(PanicOrder.Step.CONFIRM);
                  break;
               case CONFIRM:
                  if (!title.contains("confirm")) {
                     return;
                  }

                  Slot confirm = this.findContainerSlot(
                     stack -> stack.isOf(Items.LIME_STAINED_GLASS_PANE) || stack.getName().getString().toLowerCase(Locale.ROOT).contains("confirm")
                  );
                  if (confirm == null) {
                     return;
                  }

                  this.click(confirm, SlotActionType.PICKUP);
                  this.next(PanicOrder.Step.CLOSE);
                  break;
               case CLOSE:
                  if (mc.currentScreen instanceof HandledScreen) {
                     mc.player.closeHandledScreen();
                  }

                  this.step = PanicOrder.Step.IDLE;
                  if (this.notify.getValue()) {
                     NotificationManager.send("Panic Order delivered", NotificationManager.Type.INFO, new ItemStack(Items.ELYTRA), 4000L);
                  }
            }
         }
      }
   }

   private void start(String staff) {
      String player = this.target.getValue() == null ? "" : this.target.getValue().trim();
      this.lastRun = System.currentTimeMillis();
      if (player.isEmpty()) {
         if (this.notify.getValue()) {
            NotificationManager.send("Panic Order: set an Order Player first", NotificationManager.Type.WARNING, new ItemStack(Items.ELYTRA), 4000L);
         }
      } else {
         if (this.notify.getValue()) {
            NotificationManager.send("Staff detected: " + staff, NotificationManager.Type.WARNING, new ItemStack(Items.ELYTRA), 4000L);
            ChatUtils.addChatMessage("Panic Order: staff " + staff + " detected, delivering to " + player);
         }

         if (mc.currentScreen != null) {
            mc.player.closeHandledScreen();
         }

         mc.getNetworkHandler().sendChatCommand("orders " + player);
         this.step = PanicOrder.Step.OPEN_ORDERS;
         this.stepTicks = 0;
         this.wait = 0;
      }
   }

   private void next(PanicOrder.Step step) {
      this.step = step;
      this.stepTicks = 0;
      this.wait = Math.round(this.delay.getValue());
   }

   private void fail(String reason) {
      this.step = PanicOrder.Step.IDLE;
      if (mc.currentScreen instanceof HandledScreen) {
         mc.player.closeHandledScreen();
      }

      if (this.notify.getValue()) {
         NotificationManager.send("Panic Order: " + reason, NotificationManager.Type.WARNING, new ItemStack(Items.ELYTRA), 4000L);
      }
   }

   private Predicate<ItemStack> orderMatcher() {
      return this::isDeliverItem;
   }

   private boolean isDeliverItem(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         String wanted = this.item.getValue() == null ? "elytra" : this.item.getValue().trim().toLowerCase(Locale.ROOT);
         if (wanted.isEmpty()) {
            wanted = "elytra";
         }

         return stack.getName().getString().toLowerCase(Locale.ROOT).contains(wanted)
            || stack.getItem().getName().getString().toLowerCase(Locale.ROOT).contains(wanted);
      } else {
         return false;
      }
   }

   private Slot findContainerSlot(Predicate<ItemStack> match) {
      ScreenHandler handler = mc.player.currentScreenHandler;
      if (handler == null) {
         return null;
      } else {
         for (Slot slot : handler.slots) {
            if (!(slot.inventory instanceof PlayerInventory) && match.test(slot.getStack())) {
               return slot;
            }
         }

         return null;
      }
   }

   private void click(Slot slot, SlotActionType action) {
      ScreenHandler handler = mc.player.currentScreenHandler;
      mc.interactionManager.clickSlot(handler.syncId, slot.id, 0, action, mc.player);
   }

   private String newStaff() {
      Set<String> extra = new HashSet<>();

      for (String name : this.extraStaff.getValue().split(",")) {
         if (!name.isBlank()) {
            extra.add(name.trim().toLowerCase(Locale.ROOT));
         }
      }

      Set<String> current = new HashSet<>();

      for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
         if (entry.getProfile() != null) {
            String namex = entry.getProfile().name();
            if (namex != null && NAME.matcher(namex).matches() && !namex.equalsIgnoreCase(mc.player.getName().getString())) {
               String display = entry.getDisplayName() == null ? namex : entry.getDisplayName().getString();
               if (entry.getScoreboardTeam() != null) {
                  display = entry.getScoreboardTeam().getPrefix().getString() + display;
               }

               display = display.stripLeading();
               boolean star = !display.isEmpty() && STAR_CHARS.contains(display.codePointAt(0));
               if (star || extra.contains(namex.toLowerCase(Locale.ROOT))) {
                  current.add(namex);
               }
            }
         }
      }

      String fresh = null;
      if (this.initialized) {
         for (String namex : current) {
            if (!this.seenStaff.contains(namex)) {
               fresh = namex;
               break;
            }
         }
      } else {
         if (!current.isEmpty()) {
            fresh = current.iterator().next();
         }

         this.initialized = true;
      }

      this.seenStaff.retainAll(current);
      this.seenStaff.addAll(current);
      return fresh;
   }

   private static enum Step {
      IDLE,
      OPEN_ORDERS,
      CLICK_ORDER,
      DELIVER,
      ESCAPE_TO_CONFIRM,
      CONFIRM,
      CLOSE;
   }
}
