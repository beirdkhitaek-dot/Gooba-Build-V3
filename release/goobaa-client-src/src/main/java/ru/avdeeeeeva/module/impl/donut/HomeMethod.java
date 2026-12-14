package ru.avdeeeeeva.module.impl.donut;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;

@ModuleInfo(
   name = "Home Method",
   category = Category.DONUT,
   subcategory = Subcategory.BASE,
   desc = "At Y -5 runs /delhome 1, /sethome 1, /rtp, /home 1 (0.75s apart), then waits 30 seconds and for you to leave and return"
)
@Environment(EnvType.CLIENT)
public class HomeMethod extends Module {
   private static final double COMMAND_DELAY = 0.75;
   private final HomeMethod.HomeSequence sequence = new HomeMethod.HomeSequence();

   @Override
   protected void onDisable() {
      this.sequence.cancel(System.nanoTime());
      super.onDisable();
   }

   @EventHandler
   public void onTick(EventTick event) {
      this.step();
   }

   @EventHandler
   public void onFrame(EventDisplay event) {
      this.step();
   }

   private void step() {
      if (mc.getNetworkHandler() == null) {
         this.sequence.cancel(System.nanoTime());
      } else if (mc.player != null) {
         long delayNanos = 750000000L;
         HomeMethod.HomeSequence.Action action = this.sequence.tick(mc.player.getBlockY(), delayNanos, System.nanoTime());
         if (action == HomeMethod.HomeSequence.Action.FLY_UP) {
            AutoRelogMethod.flyUp();
         } else if (action.command() != null) {
            mc.getNetworkHandler().sendChatCommand(action.command());
         }
      }
   }

   @Environment(EnvType.CLIENT)
   static final class HomeSequence {
      static final int TARGET_Y = -5;
      static final long COOLDOWN_NANOS = 30000000000L;
      private static final HomeMethod.HomeSequence.Action[] COMMANDS = new HomeMethod.HomeSequence.Action[]{
         HomeMethod.HomeSequence.Action.DELHOME,
         HomeMethod.HomeSequence.Action.SETHOME,
         HomeMethod.HomeSequence.Action.RTP,
         HomeMethod.HomeSequence.Action.HOME
      };
      private int nextCommand;
      private long nextAtNanos;
      private boolean running;
      private boolean needsLeave;
      private boolean hasCooldown;
      private long cooldownStarted;

      HomeMethod.HomeSequence.Action tick(int blockY, long delayNanos, long nowNanos) {
         if (!this.running) {
            if (blockY != -5) {
               this.needsLeave = false;
               return HomeMethod.HomeSequence.Action.NONE;
            }

            if (this.needsLeave || this.hasCooldown && nowNanos - this.cooldownStarted < 30000000000L) {
               return HomeMethod.HomeSequence.Action.NONE;
            }

            this.running = true;
            this.nextCommand = 0;
            this.nextAtNanos = nowNanos;
         }

         if (nowNanos < this.nextAtNanos) {
            return HomeMethod.HomeSequence.Action.NONE;
         } else if (this.nextCommand == COMMANDS.length) {
            this.finish(nowNanos);
            return HomeMethod.HomeSequence.Action.FLY_UP;
         } else {
            this.nextAtNanos = nowNanos + Math.max(1L, delayNanos);
            return COMMANDS[this.nextCommand++];
         }
      }

      void cancel(long nowNanos) {
         if (this.running) {
            this.finish(nowNanos);
         }
      }

      private void finish(long nowNanos) {
         this.running = false;
         this.nextCommand = 0;
         this.nextAtNanos = 0L;
         this.needsLeave = true;
         this.hasCooldown = true;
         this.cooldownStarted = nowNanos;
      }

      static enum Action {
         NONE(null),
         DELHOME("delhome 1"),
         SETHOME("sethome 1"),
         RTP("rtp"),
         HOME("home 1"),
         FLY_UP(null);

         private final String command;

         private Action(String command) {
            this.command = command;
         }

         String command() {
            return this.command;
         }
      }
   }
}
