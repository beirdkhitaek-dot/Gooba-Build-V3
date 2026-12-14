package ru.avdeeeeeva.module.impl.display;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.ChatScreen;
import org.joml.Vector2f;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventDisplay;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.event_impl.EventUpdate;
import ru.avdeeeeeva.manager.event_impl.MousePressEvent;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.DragSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.LyricsRenderer;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.MusicHudRenderer;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.font.Fonts;

@ModuleInfo(
   name = "MusicHUD",
   desc = "Displays the current media session and provides playback controls",
   category = Category.CLIENT,
   subcategory = Subcategory.INTERFACE
)
@Environment(EnvType.CLIENT)
public class MusicHud extends Module {
   public final BindSetting previousKey = new BindSetting(this, "Previous Key");
   public final BindSetting playPauseKey = new BindSetting(this, "Play/Pause Key");
   public final BindSetting nextKey = new BindSetting(this, "Next Key");
   public final DragSetting position = new DragSetting(this, "Music HUD", new Vector2f(10.0F, 400.0F));
   public final BooleanSetting lyrics = new BooleanSetting(this, "Lyrics", false);
   public final SliderSetting lyricsOffset = new SliderSetting(this, "Lyrics Offset", 0.0F, -3.0F, 3.0F, 0.1F).setVisible(() -> this.lyrics.getValue());
   public final BooleanSetting attachLyrics = new BooleanSetting(this, "Attach Lyrics", true).setVisible(() -> this.lyrics.getValue());
   public final DragSetting lyricsPosition = new DragSetting(this, "Lyrics HUD", new Vector2f(10.0F, 470.0F));
   private final MusicHudRenderer renderer = new MusicHudRenderer();
   private final LyricsRenderer lyricsRenderer = new LyricsRenderer(this.renderer);
   private float buttonX;
   private float buttonY;
   private float buttonSize;
   private boolean buttonVisible;
   private float buttonFade;

   @EventHandler
   public void onUpdate(EventUpdate event) {
      this.renderer.onTick();
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (mc.player != null && mc.world != null) {
         this.renderer.onRender(this.position, InterFace.getInstance());
         if (this.lyrics.getValue()) {
            boolean attached = this.attachLyrics.getValue();
            if (attached) {
               float scale = 0.5F * InterFace.getInstance().sizeHud.getValue();
               float lx = this.position.position.x;
               float ly = this.position.position.y + this.position.size.y + 6.0F * scale;
               this.lyricsPosition.position.set(lx, ly);
               this.lyricsPosition.targetPosition.set(lx, ly);
               this.lyricsPosition.animationX.set(lx);
               this.lyricsPosition.animationY.set(ly);
            }

            this.lyricsRenderer.onRender(this.lyricsPosition, InterFace.getInstance(), this.lyricsOffset.getValue());
            boolean shown = this.lyricsPosition.active;
            this.drawAttachButton(shown, attached);
            if (attached) {
               this.lyricsPosition.active = false;
            }
         } else {
            this.lyricsPosition.active = false;
         }
      }
   }

   private void drawAttachButton(boolean shown, boolean attached) {
      boolean editing = mc.currentScreen instanceof ChatScreen;
      float scale = 0.5F * InterFace.getInstance().sizeHud.getValue();
      float px = this.lyricsPosition.position.x;
      float py = this.lyricsPosition.position.y;
      float pw = this.lyricsPosition.size.x;
      float ph = this.lyricsPosition.size.y;
      float mx = (float)(mc.mouse.getX() / 2.0);
      float my = (float)(mc.mouse.getY() / 2.0);
      boolean hovered = mx >= px && mx <= px + pw && my >= py && my <= py + ph;
      boolean show = editing && shown && hovered;
      this.buttonFade = this.buttonFade + ((show ? 1.0F : 0.0F) - this.buttonFade) * 0.25F;
      this.buttonSize = 22.0F * scale;
      this.buttonX = px + pw - this.buttonSize - 7.0F * scale;
      this.buttonY = py + 7.0F * scale;
      this.buttonVisible = show;
      if (!(this.buttonFade < 0.02F)) {
         boolean overButton = mx >= this.buttonX && mx <= this.buttonX + this.buttonSize && my >= this.buttonY && my <= this.buttonY + this.buttonSize;
         int background = ColorUtil.applyOpacity(overButton ? -12961212 : -14277075, this.buttonFade * 0.9F);
         RenderUtil.Render2D.rect(this.buttonX, this.buttonY, this.buttonSize, this.buttonSize, background, 6.0F * scale);
         float icon = 13.0F * scale;
         String glyph = attached ? "\uea0b" : "\uea1a";
         int iconColor = ColorUtil.applyOpacity(overButton ? InterFace.getInstance().getClientColor(1.0F) : -3223598, this.buttonFade);
         Fonts.menu_icons.draw(glyph, this.buttonX + (this.buttonSize - icon) * 0.5F, this.buttonY + (this.buttonSize - icon) * 0.5F, icon, iconColor);
      }
   }

   @EventHandler
   public void onMousePress(MousePressEvent event) {
      if (this.buttonVisible && event.getKey() == 0 && event.getScreen() instanceof ChatScreen) {
         float factor = (float)(mc.getWindow().getScaleFactor() / 2.0);
         float mx = (float)event.getMouseX() * factor;
         float my = (float)event.getMouseY() * factor;
         if (mx >= this.buttonX && mx <= this.buttonX + this.buttonSize && my >= this.buttonY && my <= this.buttonY + this.buttonSize) {
            this.attachLyrics.set(!this.attachLyrics.getValue());
            this.lyricsPosition.targetPosition.set(this.lyricsPosition.position);
            Client.get().configManager().markDirty();
         }
      }
   }

   @EventHandler
   public void onKey(EventKey event) {
      int key = event.getKey();
      if (key > 0 && key == this.previousKey.get()) {
         this.renderer.previous();
      }

      if (key > 0 && key == this.playPauseKey.get()) {
         this.renderer.playPause();
      }

      if (key > 0 && key == this.nextKey.get()) {
         this.renderer.next();
      }
   }

   @Override
   protected void onDisable() {
      this.renderer.shutdown();
   }
}
