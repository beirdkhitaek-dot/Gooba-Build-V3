package ru.avdeeeeeva.utils.animation;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class Animation {
   private long start;
   private double duration;
   private double fromValue;
   private double toValue;
   private double value;
   private double prevValue;
   private Easing easing = Easings.LINEAR;
   private Runnable finishAction;
   private float stateCurrent;
   private float statePrevious;
   private float stateValue;
   private long stateLastUpdate = System.currentTimeMillis();
   private long stateLastFrame = System.nanoTime();
   private long smoothLastFrame = System.nanoTime();

   public Animation run(double valueTo, double duration) {
      return this.run(valueTo, duration, Easings.LINEAR, false);
   }

   public Animation run(double valueTo, double duration, Easing easing) {
      return this.run(valueTo, duration, easing, false);
   }

   public Animation run(double valueTo, double duration, boolean safe) {
      return this.run(valueTo, duration, Easings.LINEAR, safe);
   }

   public Animation run(double valueTo, double duration, Easing easing, boolean safe) {
      if (!this.check(safe, valueTo)) {
         this.setEasing(easing).setDuration(duration * 1000.0).setStart(System.currentTimeMillis()).setFromValue(this.getValue()).setToValue(valueTo);
      }

      return this;
   }

   public boolean update() {
      this.setPrevValue(this.getValue());
      boolean alive = this.isAlive();
      if (alive) {
         this.setValue(this.interpolate(this.getFromValue(), this.getToValue(), this.getEasing().ease(this.calculatePart())));
      } else {
         this.setStart(0L);
         this.setValue(this.getToValue());
         if (this.finishAction != null) {
            this.finishAction.run();
            this.finishAction = null;
         }
      }

      return alive;
   }

   public boolean isAlive() {
      return !this.isFinished();
   }

   public boolean isFinished() {
      return this.calculatePart() >= 1.0;
   }

   public double calculatePart() {
      return (System.currentTimeMillis() - this.getStart()) / this.getDuration();
   }

   public boolean check(boolean safe, double valueTo) {
      return safe && this.isAlive() && (valueTo == this.getFromValue() || valueTo == this.getToValue() || valueTo == this.getValue());
   }

   public double interpolate(double start, double end, double pct) {
      return start + (end - start) * pct;
   }

   public Animation setStart(long start) {
      this.start = start;
      return this;
   }

   public Animation setDuration(double duration) {
      this.duration = duration;
      return this;
   }

   public Animation setFromValue(double fromValue) {
      this.fromValue = fromValue;
      return this;
   }

   public Animation setToValue(double toValue) {
      this.toValue = toValue;
      return this;
   }

   public Animation setValue(double value) {
      this.value = value;
      return this;
   }

   public Animation setPrevValue(double prevValue) {
      this.prevValue = prevValue;
      return this;
   }

   public Animation setEasing(Easing easing) {
      this.easing = easing;
      return this;
   }

   public Animation onFinished(Runnable action) {
      this.finishAction = action;
      return this;
   }

   public float get() {
      return (float)this.getValue();
   }

   public float getPrev() {
      return (float)this.getPrevValue();
   }

   public Animation setState(float value) {
      this.stateCurrent = value;
      this.statePrevious = value;
      this.stateValue = value;
      this.stateLastUpdate = System.currentTimeMillis();
      this.stateLastFrame = System.nanoTime();
      return this;
   }

   public float smoothState(boolean forwards, float speed) {
      long now = System.nanoTime();
      float delta = Math.min(0.05F, (float)(now - this.stateLastFrame) / 1.0E9F);
      this.stateLastFrame = now;
      this.statePrevious = this.stateCurrent;
      float direction = forwards ? 1.0F : -1.0F;
      this.stateCurrent = Math.max(0.0F, Math.min(1.0F, this.stateCurrent + direction * speed * 20.0F * delta));
      this.stateValue = this.stateCurrent * this.stateCurrent * (3.0F - 2.0F * this.stateCurrent);
      return this.stateValue;
   }

   public float advance(boolean forwards, float speed, float partialTicks) {
      long now = System.currentTimeMillis();
      float delta = (float)(now - this.stateLastUpdate) / 1000.0F;
      this.stateLastUpdate = now;
      this.statePrevious = this.stateCurrent;
      float direction = forwards ? 1.0F : -1.0F;
      this.stateCurrent = Math.max(0.0F, Math.min(1.0F, this.stateCurrent + direction * speed * 20.0F * delta));
      this.stateValue = this.statePrevious + (this.stateCurrent - this.statePrevious) * partialTicks;
      return this.stateValue;
   }

   public float sample(boolean forwards, float speed, float partialTicks) {
      this.stateValue = this.statePrevious + (this.stateCurrent - this.statePrevious) * partialTicks;
      long now = System.currentTimeMillis();
      float delta = (float)(now - this.stateLastUpdate) / 1000.0F;
      this.stateLastUpdate = now;
      this.statePrevious = this.stateCurrent;
      float direction = forwards ? 1.0F : -1.0F;
      this.stateCurrent = Math.max(0.0F, Math.min(1.0F, this.stateCurrent + direction * speed * 20.0F * delta));
      return this.stateValue;
   }

   public float getState() {
      return this.stateValue;
   }

   public Animation resetSmooth(float value) {
      this.set(value);
      this.smoothLastFrame = System.nanoTime();
      return this;
   }

   public float smooth(float target, float speed) {
      long now = System.nanoTime();
      float elapsed = Math.min(0.033F, (float)(now - this.smoothLastFrame) / 1.0E9F);
      this.smoothLastFrame = now;
      float step = Math.max(0.0F, Math.min(1.0F, elapsed * 2.0F * speed));
      float eased = 1.0F - (float)Math.pow(step - 1.0F, 4.0);
      this.value = this.value + (target - this.value) * eased;
      if (Math.abs(target - this.value) < 0.01F) {
         this.value = target;
      }

      return (float)this.value;
   }

   public void set(double value) {
      this.run(value, 0.0);
      this.update();
      this.setValue(value);
   }

   public long getStart() {
      return this.start;
   }

   public double getDuration() {
      return this.duration;
   }

   public double getFromValue() {
      return this.fromValue;
   }

   public double getToValue() {
      return this.toValue;
   }

   public double getValue() {
      return this.value;
   }

   public double getPrevValue() {
      return this.prevValue;
   }

   public Easing getEasing() {
      return this.easing;
   }

   public Runnable getFinishAction() {
      return this.finishAction;
   }

   public float getStateCurrent() {
      return this.stateCurrent;
   }

   public float getStatePrevious() {
      return this.statePrevious;
   }

   public float getStateValue() {
      return this.stateValue;
   }

   public long getStateLastUpdate() {
      return this.stateLastUpdate;
   }

   public long getStateLastFrame() {
      return this.stateLastFrame;
   }

   public long getSmoothLastFrame() {
      return this.smoothLastFrame;
   }
}
