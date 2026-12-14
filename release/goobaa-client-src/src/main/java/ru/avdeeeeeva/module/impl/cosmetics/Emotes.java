package ru.avdeeeeeva.module.impl.cosmetics;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.MathHelper;
import ru.avdeeeeeva.cosmetic.Emote;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.screen.EmoteWheel;
import ru.avdeeeeeva.utils.render.custommodels.ICustomPlayerModelState;

@ModuleInfo(
   name = "Emotes",
   category = Category.COSMETICS,
   subcategory = Subcategory.BASE,
   desc = "An emote wheel with 8 slots",
   autoEnabled = true,
   allowDisable = false,
   hidden = true
)
@Environment(EnvType.CLIENT)
public class Emotes extends Module {
   public static final int SLOTS = 8;
   private static final long PRESS_DEBOUNCE_MS = 250L;
   private static final long CANCEL_GRACE_MS = 300L;
   private static final long BLEND_MS = 260L;
   private static Emotes instance;
   public final BindSetting wheelKey = new BindSetting(this, "Wheel Key", -1);
   public final ModeSetting[] slots = new ModeSetting[8];
   public final BindSetting[] slotKeys = new BindSetting[8];
   private Emote active;
   private long startedAt;
   private long lastPress;
   private Emote blendFrom;
   private float blendFromTime;
   private long blendStart;

   public Emotes() {
      instance = this;
      Emote[] emotes = Emote.values();

      for (int i = 0; i < 8; i++) {
         this.slots[i] = new ModeSetting(this, "Slot " + (i + 1), Emote.names());
         this.slots[i].set(emotes[i].title());
         this.slotKeys[i] = new BindSetting(this, "Slot " + (i + 1) + " Key", -1);
      }
   }

   public static Emotes getInstance() {
      return instance;
   }

   public String activeName() {
      return this.active == null ? null : this.active.title();
   }

   public float activeTime() {
      return (float)(System.currentTimeMillis() - this.startedAt) / 1000.0F;
   }

   public void play(String name) {
      Emote emote = Emote.byName(name);
      if (emote != null && mc.player != null) {
         this.blendFrom = this.active;
         this.blendFromTime = this.active == null ? 0.0F : this.activeTime();
         this.blendStart = System.currentTimeMillis();
         this.active = emote;
         this.startedAt = this.blendStart;
      }
   }

   public void stop() {
      if (this.active != null) {
         this.blendFrom = this.active;
         this.blendFromTime = this.activeTime();
         this.blendStart = System.currentTimeMillis();
         this.active = null;
      }
   }

   public void applyTo(ICustomPlayerModelState state) {
      float blend = MathHelper.clamp((float)(System.currentTimeMillis() - this.blendStart) / 260.0F, 0.0F, 1.0F);
      state.goobaa$setEmote(this.activeName(), this.active == null ? 0.0F : this.activeTime());
      state.goobaa$setEmoteBlend(this.blendFrom == null ? null : this.blendFrom.title(), this.blendFromTime, blend);
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (mc.currentScreen instanceof EmoteWheel wheel) {
         wheel.drawOverlay();
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      if (mc.currentScreen == null) {
         this.pressed(event.getKey(), false);
      }
   }

   @EventHandler
   public void onMousePress(MousePressEvent event) {
      if (event.getScreen() == null && event.getAction() == 1) {
         this.pressed(event.getButton(), true);
      }
   }

   private void pressed(int key, boolean mouse) {
      if (mc.player != null && key >= 0 && mouse == key <= 7) {
         long now = System.currentTimeMillis();
         if (now - this.lastPress >= 250L) {
            if (key == this.wheelKey.get()) {
               this.lastPress = now;
               mc.setScreen(new EmoteWheel(this));
            } else {
               for (int i = 0; i < 8; i++) {
                  if (key == this.slotKeys[i].get()) {
                     this.lastPress = now;
                     this.play(this.slots[i].getValue());
                     return;
                  }
               }
            }
         }
      }
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (this.active != null) {
         if (mc.player != null && !(this.activeTime() >= this.active.duration())) {
            boolean moving = mc.options.forwardKey.isPressed()
               || mc.options.backKey.isPressed()
               || mc.options.leftKey.isPressed()
               || mc.options.rightKey.isPressed()
               || mc.options.jumpKey.isPressed();
            if (moving && System.currentTimeMillis() - this.startedAt > 300L) {
               this.stop();
            }
         } else {
            this.stop();
         }
      }
   }
}
