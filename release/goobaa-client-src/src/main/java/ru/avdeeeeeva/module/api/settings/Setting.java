package ru.avdeeeeeva.module.api.settings;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.utils.animation.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;
import ru.avdeeeeeva.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public class Setting<Value> implements ISetting, IMinecraft {
   private Runnable onAction;
   private Runnable onSetVisible;
   private Value value;
   public final String name;
   public final Value defaultValue;
   private Supplier<Boolean> visible = () -> true;
   private Module parent;
   private final Animation animation = new Animation();
   private final ru.avdeeeeeva.utils.animation.satoshi.Animation animation1 = new EaseInOutQuad(300, 1.0);

   public Setting(String name, Value value) {
      this.name = name;
      this.value = value;
      this.defaultValue = value;
   }

   public Setting(Module parent, String name, Value value) {
      this.parent = parent;
      this.name = name;
      this.value = value;
      this.defaultValue = value;
      parent.getSettings().add(this);
   }

   public Setting<?> set(Value value) {
      this.value = value;
      if (mc.world != null && mc.player != null && this.onAction != null) {
         this.onAction.run();
      }

      return this;
   }

   @Override
   public Setting<?> setVisible(Supplier<Boolean> value) {
      this.visible = value;
      if (mc.world != null && mc.player != null && this.onSetVisible != null) {
         this.onSetVisible.run();
      }

      return this;
   }

   public Setting<?> onAction(Runnable action) {
      this.onAction = action;
      return this;
   }

   public Setting<?> onSetVisible(Runnable action) {
      this.onSetVisible = action;
      return this;
   }

   public Runnable getOnAction() {
      return this.onAction;
   }

   public Runnable getOnSetVisible() {
      return this.onSetVisible;
   }

   public Value getValue() {
      return this.value;
   }

   public Supplier<Boolean> getVisible() {
      return this.visible;
   }

   public Module getParent() {
      return this.parent;
   }

   public Animation getAnimation() {
      return this.animation;
   }

   public ru.avdeeeeeva.utils.animation.satoshi.Animation getAnimation1() {
      return this.animation1;
   }

   public String getName() {
      return this.name;
   }
}
