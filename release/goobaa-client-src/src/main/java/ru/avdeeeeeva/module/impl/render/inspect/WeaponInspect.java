package ru.avdeeeeeva.module.impl.render.inspect;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.registry.Registries;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.goobaa.port.GModule;
import ru.avdeeeeeva.goobaa.port.Setting;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.utils.colors.ColorUtil;

@ModuleInfo(
   name = "Weapon Inspect",
   desc = "Knife skins for your sword with CS-style inspect animations",
   category = Category.VISUALS,
   subcategory = Subcategory.SCREEN
)
@Environment(EnvType.CLIENT)
public class WeaponInspect extends GModule {
   public static final Identifier KNIFE_TEXTURE = Identifier.of("goobaa", "textures/misc/white.png");
   private static final String SWORDS = "Swords";
   private static final String WEAPONS = "Weapons";
   private static final String ANY_ITEM = "Any Item";
   private static final String SPECIFIC = "Specific Item";
   static final String[] COLOUR_NAMES = new String[]{"Red", "Pink", "Purple", "Blue", "Teal", "Green", "Orange", "Gold", "Custom", "Chrome", "White", "Black"};
   static final int[] WHOLE_KNIFE = new int[]{-3288359, -1184272, -15329766};
   static final String[] DESIGN_NAMES = new String[]{"Gem", "Tie Dye", "Plasma", "Wave", "Fade", "Damascus", "Chrome", "Original"};
   static final int PATTERN_DESIGNS = 6;
   private static final int ORIGINAL_LOOK = 14;
   private static final float EASE_OUT_SECONDS = 0.26F;
   private static final float WIND_UP_SECONDS = 0.22F;
   private static final float SETTLE_SECONDS = 0.4F;
   private static final int IDLE = 0;
   private static final int INSPECT = 1;
   private static final int DEPLOY = 2;
   private static final int SLASH = 3;
   private static final int STAB = 4;
   private static final float[] REST = new float[20];
   private static final float SPARKLE_SIZE = 0.07F;
   public final Setting.Key key = this.add(new Setting.Key("Inspect Key", "Inspects the weapon (hold to keep the flips going)", 70));
   static final String[] SKINS = skins();
   public final Setting.Mode skin = this.add(new Setting.Mode("Knife Skin", "The knife your sword turns into", 1, SKINS));
   public final Setting.Mode knifeModel;
   public final Setting.Mode style;
   public final Setting.Bool naturalColours;
   public final Setting.Mode finish;
   public final Setting.Mode colour;
   public final ColorSetting customColour;
   public final Setting.Slider designSpeed;
   public final Setting.Slider patternSeed;
   public final Setting.Mode items;
   public final StringSetting specificItem;
   public final Setting.Slider speed;
   public final Setting.Slider knifeSize;
   public final Setting.Bool showArm;
   public final Setting.Mode gloves;
   public final Setting.Mode grip;
   public final Setting.Bool deploy;
   public final Setting.Bool slashTrail;
   public final Setting.Bool motionGlow;
   public final Setting.Slider trailLength;
   public final Setting.Bool smoke;
   public final Setting.Slider smokeIntensity;
   public final Setting.Slider smokeSize;
   public final Setting.Slider smokeLength;
   public final Setting.Mode smokeColour;
   public final ColorSetting smokeCustomColour;
   public final Setting.Bool sparkles;
   public final Setting.Bool gpuDraw;
   public final Setting.Bool knifeSounds;
   public final Setting.Bool walkTricks;
   public final Setting.Slider trickFrequency;
   public final Setting.Bool sneakSkips;
   private int mode;
   private CsgoInspectAnimation.Clip clip;
   private CsgoKnifeSkin clipKnife;
   private long startedAt;
   private float seconds;
   private boolean easingOut;
   private long easeStartedAt;
   private float easeFrom;
   private int slot;
   private Item item;
   private int heldSlot;
   private Item heldItem;
   private final float[] state;
   private long clipStartedAt;
   private boolean settling;
   private long settleStartedAt;
   private final float[] endState;
   private final float[] trailSample;
   private final CsgoSlashTrail[] trails;
   private final Matrix4f base;
   private final Matrix4f baseInverse;
   private final Matrix3f baseNormal;
   private boolean baseKnown;
   private static WeaponInspect instance;
   private static PackKnife lastHeldPack;
   private static float offhandDip;
   private static long offhandDipAt;
   public static boolean testVanillaOffhand;
   public static volatile long packFrames;
   public static boolean testInspectHeld;
   private boolean keyWasDown;
   public static long renderNanos;
   public static long renderCalls;
   public static long drawNanos;
   public static long emitNanos;
   private boolean wasSwinging;
   private boolean useWasDown;
   private boolean forehand;
   private int lastSwingTicks;
   private float frozen;
   private float halo;
   private static long designClockAt;
   private static boolean warmedUp;
   private long haloTime;

   public WeaponInspect() {
      this.skin.aliases.putAll(PackKnife.DUPLICATES);
      this.knifeModel = this.add(
            new Setting.Mode(
               "Knife Model",
               "Detailed: a high-detail model of the knife with real metal, moved by the pack's animations; Pack: the pack's own block model",
               0,
               "Detailed",
               "Pack"
            )
         )
         .visibleWhen(() -> this.packDetail());
      this.style = this.add(new Setting.Mode("Style", "Inspect for items without a knife skin", 0, "Classic", "Twirl"));
      this.naturalColours = this.add(new Setting.Bool("Natural Colours", "The blade takes the colour of what the item is made of", true))
         .visibleWhen(() -> !this.skin.is("None") && this.designs());
      this.finish = this.add(new Setting.Mode("Design", "The finish pattern on the blade", 0, DESIGN_NAMES))
         .visibleWhen(() -> !this.skin.is("None") && this.designs() && !this.naturalColours.value);
      this.colour = this.add(new Setting.Mode("Colour", "The finish colour", 0, COLOUR_NAMES))
         .visibleWhen(() -> !this.skin.is("None") && this.designs() && !this.naturalColours.value);
      this.customColour = new ColorSetting(this, "Custom Colour", -7722008).setVisible(() -> false);
      this.designSpeed = this.add(new Setting.Slider("Design Speed", "How fast the design drifts across the blade", 1.0, 0.0, 3.0, 0.1, "x"))
         .visibleWhen(() -> !this.skin.is("None") && !this.packSkin() && !this.naturalColours.value);
      this.patternSeed = this.add(new Setting.Slider("Pattern Seed", "Slides the pattern so each knife looks a bit different", 0.0, 0.0, 100.0, 1.0, ""))
         .visibleWhen(() -> !this.skin.is("None") && this.designs() && !this.naturalColours.value);
      this.items = this.add(new Setting.Mode("Items", "Which items get the knife and the inspect", 0, "Swords", "Weapons", "Any Item", "Specific Item"));
      this.specificItem = new StringSetting(this, "Item", "diamond_sword").setVisible(() -> this.items.is("Specific Item"));
      this.speed = this.add(new Setting.Slider("Speed", "Inspect speed", 1.0, 0.5, 2.0, 0.05, "x"));
      this.knifeSize = this.add(new Setting.Slider("Knife Size", "Size of the knife in your hand", 1.0, 0.5, 2.0, 0.05, "x"))
         .visibleWhen(() -> !this.skin.is("None"));
      this.showArm = this.add(new Setting.Bool("Show Arm", "Draws your arm holding the weapon", true));
      this.gloves = this.add(new Setting.Mode("Hand", "Your own skin's arm, or black tactical gloves like CS", 1, "Skin", "Black Gloves"))
         .visibleWhen(() -> this.showArm.value);
      this.grip = this.add(new Setting.Mode("Grip", "The knife's handle: its own colours, or black / graphite", 1, "Original", "Black", "Graphite"))
         .visibleWhen(() -> !this.skin.is("None"));
      this.deploy = this.add(new Setting.Bool("Deploy Animation", "Plays a draw animation when you pull the knife out", true))
         .visibleWhen(() -> !this.skin.is("None"));
      this.slashTrail = this.add(new Setting.Bool("Slash Trail", "A soft streak behind the blade when you swing", true)).visibleWhen(() -> !this.packSkin());
      this.motionGlow = this.add(new Setting.Bool("Motion Glow", "A soft halo round the knife while it moves", true)).visibleWhen(() -> !this.packSkin());
      this.trailLength = this.add(new Setting.Slider("Trail Length", "How long the slash trail lasts", 0.14, 0.05, 0.35, 0.01, "s"))
         .visibleWhen(() -> this.slashTrail.value && !this.packSkin());
      this.smoke = this.add(new Setting.Bool("Knife Smoke", "A smoky trail in your theme colour behind the knife on every movement", true))
         .visibleWhen(() -> this.packSkin());
      this.smokeIntensity = this.add(new Setting.Slider("Smoke Intensity", "How much smoke the knife leaves", 1.0, 0.1, 3.0, 0.05, "x"))
         .visibleWhen(() -> this.packSkin() && this.smoke.value);
      this.smokeSize = this.add(new Setting.Slider("Smoke Size", "How big the puffs are", 1.0, 0.3, 3.0, 0.05, "x"))
         .visibleWhen(() -> this.packSkin() && this.smoke.value);
      this.smokeLength = this.add(new Setting.Slider("Smoke Length", "How long the smoke hangs in the air", 0.55, 0.15, 3.0, 0.05, "s"))
         .visibleWhen(() -> false);
      this.smokeColour = this.add(
            new Setting.Mode(
               "Smoke Colour",
               "Your GUI theme colour, a custom colour, the knife's own colour, or grey, white or dark",
               0,
               "Theme",
               "Custom",
               "Knife",
               "Grey",
               "White",
               "Dark"
            )
         )
         .visibleWhen(() -> this.packSkin() && this.smoke.value);
      this.smokeCustomColour = new ColorSetting(this, "Smoke Custom Colour", -7722008)
         .setVisible(() -> this.packSkin() && this.smoke.value && this.smokeColour.is("Custom"));
      this.sparkles = this.add(new Setting.Bool("Blade Sparkle", "A glint at the tip as light runs along the blade", true))
         .visibleWhen(() -> !this.skin.is("None") && !this.packSkin());
      this.gpuDraw = this.add(
            new Setting.Bool("GPU Rendering", "Draws the knife on the graphics card with real-time metal shading (fastest, best looking)", true)
         )
         .visibleWhen(() -> !this.packSkin());
      this.knifeSounds = this.add(new Setting.Bool("Knife Sounds", "The knife pack's draw, inspect and slash sounds (only you hear them)", true))
         .visibleWhen(() -> this.packSkin());
      this.walkTricks = this.add(new Setting.Bool("Walk Tricks", "Now and then, while you walk, the knife does a quick flip or spin from its inspects", true))
         .visibleWhen(() -> this.packTricks());
      this.trickFrequency = this.add(
            new Setting.Slider("Trick Frequency", "How often the walk tricks come (1x: one every 4 to 10 seconds of walking)", 1.0, 0.25, 3.0, 0.05, "x")
         )
         .visibleWhen(() -> this.packTricks() && this.walkTricks.value);
      this.sneakSkips = this.add(new Setting.Bool("Sneak Skips Inspect", "No inspect while sneaking", true));
      this.mode = 0;
      this.heldSlot = -1;
      this.state = new float[20];
      this.endState = new float[20];
      this.trailSample = new float[12];
      this.trails = new CsgoSlashTrail[2];
      this.base = new Matrix4f();
      this.baseInverse = new Matrix4f();
      this.baseNormal = new Matrix3f();
      this.forehand = true;
      this.frozen = -1.0F;
      instance = this;

      for (int i = 0; i < this.trails.length; i++) {
         this.trails[i] = new CsgoSlashTrail();
      }
   }

   public static WeaponInspect get() {
      return instance;
   }

   public static WeaponInspect active() {
      WeaponInspect module = get();
      return module != null && module.isEnabled() ? module : null;
   }

   private static String[] skins() {
      List<String> list = new ArrayList<>();
      list.add("None");
      list.addAll(Arrays.asList(PackKnife.CS2_NAMES));
      list.addAll(Arrays.asList(PackKnife.DF_NAMES));
      return list.toArray(new String[0]);
   }

   boolean packSkin() {
      return PackKnife.KNIVES.containsKey(this.skin.get());
   }

   boolean designs() {
      return !this.packSkin() || PackKnife.finishable(this.skin.get()) || this.packDetail() && this.knifeModel.is("Detailed");
   }

   boolean packTricks() {
      PackKnife pack = this.packSkin() ? this.pack() : null;
      return pack != null && !pack.tricks.isEmpty();
   }

   boolean packDetail() {
      PackKnife pack = this.packSkin() ? this.pack() : null;
      return pack != null && pack.hasDetail();
   }

   PackKnife pack() {
      return PackKnife.of(this.skin.get());
   }

   CsgoKnifeSkin procedural() {
      return this.pack() != null ? null : CsgoKnifeSkin.of(this.skin.get());
   }

   Identifier packTexture(PackKnife pack, ItemStack stack) {
      int look = this.naturalColours.value ? -1 : this.finishIndex(stack);
      if (pack.splitParts()) {
         int seed = Math.round((float)this.patternSeed.value);
         boolean push = "push".equals(pack.key);
         int outline = push ? (this.gripArgb() != 0 ? this.gripArgb() : -15329766) : 0;
         boolean designs = look >= 32 && (!push || CsgoKnifeMesh.chromeFinish);
         pack.bladeTexture = designs ? PackFinish.part(pack.dir, pack.key, true, look, seed, 0, outline) : null;
         pack.gripTexture = PackFinish.part(pack.dir, pack.key, false, -1, seed, this.gripArgb());
         return pack.texture;
      } else {
         Identifier finished = PackFinish.texture(pack.dir, pack.key, look, Math.round((float)this.patternSeed.value), this.gripArgb());
         return finished != null ? finished : pack.texture;
      }
   }

   int gripArgb() {
      int whole = Arrays.asList(COLOUR_NAMES).indexOf(this.colour.get());
      if (!this.naturalColours.value && this.finish.is("Chrome")) {
         return WHOLE_KNIFE[0];
      } else if (!this.naturalColours.value && !this.finish.is("Original") && whole >= 9) {
         return WHOLE_KNIFE[whole - 9];
      } else {
         return this.grip.is("Original") ? 0 : (this.grip.is("Black") ? -15724269 : -13749962);
      }
   }

   boolean hasKnife() {
      return this.pack() != null || CsgoKnifeSkin.of(this.skin.get()) != null;
   }

   @Override
   protected void onEnable() {
      this.mode = 0;
      this.heldItem = null;
      this.clearTrails();
      CsgoKnifeSkin.warmUp();
      PackKnife.warmUp();
   }

   @Override
   protected void onDisable() {
      this.mode = 0;
      this.clearTrails();
   }

   public static void handsBegin(MatrixStack pose) {
      WeaponInspect module = active();
      if (module != null) {
         module.base.set(pose.peek().getPositionMatrix());
         module.base.invert(module.baseInverse);
         module.baseNormal.set(pose.peek().getNormalMatrix());
         module.baseKnown = true;
      }
   }

   public static boolean renderItem(MatrixStack pose, LivingEntity holder, ItemStack stack, ItemDisplayContext context, OrderedRenderCommandQueue collector, int light, boolean mainHand) {
      WeaponInspect module = active();
      if (module == null) {
         return false;
      } else {
         long t0 = System.nanoTime();
         boolean drawn = module.render(pose, holder, stack, context, collector, light, mainHand);
         renderNanos = renderNanos + (System.nanoTime() - t0);
         renderCalls++;
         return drawn;
      }
   }

   public static boolean renderPackHand(
      AbstractClientPlayerEntity player, float tickProgress, Hand hand, ItemStack stack, MatrixStack matrices, OrderedRenderCommandQueue queue, int light
   ) {
      WeaponInspect module = active();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (!(module != null && player instanceof ClientPlayerEntity self) || self != mc.player) {
         return false;
      } else if (!module.knifeItem(self.getMainHandStack(), true)) {
         return false;
      } else {
         PackKnife pack = module.pack();
         if (pack == null) {
            return false;
         } else if (hand != Hand.MAIN_HAND) {
            return pack.twoKnives();
         } else if (!module.knifeItem(stack, true)) {
            return false;
         } else {
            if (lastHeldPack != null && lastHeldPack != pack) {
               pack.draw();
               KnifeSmoke.clear();
            }

            lastHeldPack = pack;
            long t0 = System.nanoTime();
            Entry base = new Entry();
            if (module.baseKnown) {
               base.getPositionMatrix().set(module.base);
               base.getNormalMatrix().set(module.baseNormal);
            } else {
               base.copy(matrices.peek());
            }

            float swayX = self.getPitch(tickProgress) - MathHelper.lerp(tickProgress, self.lastRenderPitch, self.renderPitch);
            float swayY = MathHelper.wrapDegrees(self.getYaw(tickProgress) - MathHelper.lerp(tickProgress, self.lastRenderYaw, self.renderYaw));
            CsgoKnifeArm.Arm arm = module.showArm.value ? CsgoKnifeArm.arm(module.gloves.is("Black Gloves")) : null;
            pack.sounds = module.knifeSounds.value;
            pack.walkTricks = module.walkTricks.value;
            pack.detailed = module.knifeModel.is("Detailed");
            pack.finishLook = module.naturalColours.value ? -1 : module.finishIndex(stack);
            pack.finishSeed = Math.round((float)module.patternSeed.value);
            pack.gripColor = module.gripArgb();
            pack.trickFrequency = (float)module.trickFrequency.value;
            KnifeSmoke.enabled = module.smoke.value;
            KnifeSmoke.intensity = (float)module.smokeIntensity.value;
            KnifeSmoke.size = (float)module.smokeSize.value;
            KnifeSmoke.length = 0.55F;
            int design = CsgoKnifeMesh.designColour(pack.finishLook);
            int guiTheme = ColorUtil.client() | 0xFF000000;
            String var19 = module.smokeColour.get();

            KnifeSmoke.colour = switch (var19) {
               case "White" -> -854793;
               case "Dark" -> -12960446;
               case "Theme" -> guiTheme;
               case "Custom" -> module.smokeCustomColour.getValue() | 0xFF000000;
               case "Knife" -> design != -1 ? design : guiTheme;
               default -> -4670268;
            };
            KnifeFire.enabled = false;
            KnifeSmoke.enabled = module.smoke.value;
            pack.vanillaHand = new Matrix4f(matrices.peek().getPositionMatrix());
            pack.renderFirstPerson(
               base,
               queue,
               light,
               arm,
               self.getMainArm() == Arm.LEFT,
               (float)module.knifeSize.value,
               swayX,
               swayY,
               module.packTexture(pack, stack)
            );
            renderNanos = renderNanos + (System.nanoTime() - t0);
            renderCalls++;
            packFrames++;
            return true;
         }
      }
   }

   public static float offhandDip(Arm arm) {
      WeaponInspect module = active();
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientPlayerEntity self = mc.player;
      boolean up = false;
      if (module != null && self != null && arm != self.getMainArm() && module.knifeItem(self.getMainHandStack(), true)) {
         PackKnife pack = module.pack();
         up = pack != null && pack.leftShown;
      }

      long now = System.nanoTime();
      float dt = offhandDipAt == 0L ? 0.0F : Math.min(0.1F, (float)(now - offhandDipAt) / 1.0E9F);
      offhandDipAt = now;
      offhandDip = offhandDip + ((up ? 1.0F : 0.0F) - offhandDip) * (1.0F - (float)Math.exp(-dt * 11.0F));
      return offhandDip < 0.001F ? 0.0F : offhandDip;
   }

   public static boolean renderPreview(String skinName, MatrixStack pose, VertexConsumerProvider consumers, float size, float yaw, float pitch) {
      WeaponInspect module = get();
      PackKnife pack = PackKnife.of(skinName);
      if (module != null && pack != null) {
         ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
         pack.detailed = module.knifeModel.is("Detailed");
         pack.finishLook = module.naturalColours.value ? -1 : module.finishIndex(stack);
         pack.finishSeed = Math.round((float)module.patternSeed.value);
         pack.gripColor = module.gripArgb();
         pack.ensureMask();
         Identifier texture = module.packTexture(pack, stack);
         pack.renderPreview(pose, consumers, texture, size, yaw, pitch, 15728880);
         return true;
      } else {
         return false;
      }
   }

   public static boolean testLeftShown() {
      WeaponInspect module = get();
      PackKnife pack = module == null ? null : module.pack();
      return pack != null && pack.leftShown;
   }

   public static boolean chromeOnly(String skin) {
      return "Twin Daggers".equals(skin);
   }

   public static String testLeftFist() {
      return PackKnife.testLeftFist.toString() + " | " + PackKnife.testOff;
   }

   public void testPack(String anim, float seconds) {
      PackKnife pack = this.pack();
      if (pack != null) {
         if (anim == null) {
            pack.frozenAt = -1.0F;
            pack.reset();
         } else {
            pack.freeze(anim, seconds);
         }
      }
   }

   public float testPackLength(String anim) {
      PackKnife pack = this.pack();
      return pack == null ? 0.0F : pack.length(anim);
   }

   public String[] testPackInspects() {
      PackKnife pack = this.pack();
      return pack == null ? new String[0] : pack.inspectNames();
   }

   public static void testPackIdTexture(boolean on) {
      PackKnife.debugIdTexture = on;
   }

   public static void testPackDump(Path dir) {
      PackKnife.testDump(dir);
   }

   public static void testOldFaceUv(boolean old) {
      PackGeo.testOldFaceUv = old;
      PackKnife.testReload();
   }

   public String[] testPackTricks() {
      PackKnife pack = this.pack();
      return pack == null ? new String[0] : pack.tricks.stream().map(t -> t.anim() + " " + t.from() + " " + t.to()).toArray(String[]::new);
   }

   public void testPackTrick(int i, float fraction) {
      PackKnife pack = this.pack();
      if (pack != null) {
         pack.freezeTrick(i, fraction);
      }
   }

   public boolean testPackTricking() {
      PackKnife pack = this.pack();
      return pack != null && pack.tricking();
   }

   public static void testWalking(Boolean walking) {
      PackKnife.testWalking = walking;
   }

   public void testPackRun(String anim, float seconds) {
      PackKnife pack = this.pack();
      if (pack != null) {
         pack.freeze("", 0.0F);
         pack.freezeMove(anim, seconds);
      }
   }

   public static void testRunDonor(String dfKey) {
      PackKnife.testRunDonor(dfKey);
   }

   public static String[] testCs2Skins() {
      return (String[])PackKnife.CS2_NAMES.clone();
   }

   public static String[] testPackSkins() {
      return Arrays.stream(SKINS).filter(PackKnife.KNIVES::containsKey).toArray(String[]::new);
   }

   public boolean testPackHasRun() {
      PackKnife pack = this.pack();
      return pack != null && pack.hasRun();
   }

   public static void testSprint(Boolean sprint) {
      PackKnife.testSprint = sprint;
   }

   public String testPackMoving() {
      PackKnife pack = this.pack();
      return pack == null ? "none" : pack.moving();
   }

   public String testPackPlaying() {
      PackKnife pack = this.pack();
      return pack == null ? "none" : pack.playing();
   }

   public void testPackTrigger(String what) {
      PackKnife pack = this.pack();
      if (pack != null) {
         pack.frozenAt = -1.0F;
         switch (what) {
            case "draw":
               pack.draw();
               break;
            case "inspect":
               pack.inspect((float)this.speed.value);
               break;
            case "slash":
               pack.slash();
               break;
            case "stab":
               pack.stab();
               break;
            default:
               pack.reset();
         }
      }
   }

   public void testInspect() {
      this.pressed(this.key.code);
   }

   public boolean testIdle() {
      return this.mode == 0;
   }

   public void testSkin(String name) {
      this.skin.set(name);
   }

   public String bench(int frames) {
      CsgoKnifeSkin knife = this.procedural();
      if (knife == null) {
         return "no knife";
      } else {
         float[] at = new float[20];
         final int[] palette = CsgoKnifeMaterial.named("iron_sword").palette;
         final VertexConsumer sinkOut = new VertexConsumer() {
            float acc;

            public VertexConsumer vertex(float x, float y, float z) {
               this.acc += x;
               return this;
            }

            public VertexConsumer color(int r, int g, int b, int a) {
               return this;
            }

            public VertexConsumer color(int argb) {
               return this;
            }

            public VertexConsumer texture(float u, float v) {
               return this;
            }

            public VertexConsumer overlay(int u, int v) {
               return this;
            }

            public VertexConsumer light(int u, int v) {
               return this;
            }

            public VertexConsumer normal(float x, float y, float z) {
               return this;
            }

            public VertexConsumer lineWidth(float w) {
               return this;
            }
         };
         long[] cost = new long[2];

         for (int mode = 0; mode < 2; mode++) {
            final boolean gpu = mode == 0;
            CsgoKnifeSkin.Sink sink = new CsgoKnifeSkin.Sink() {
               @Override
               public void model(MatrixStack part, GkmModel.Part model, CsgoKnifeMesh.Shine shine) {
                  if (gpu) {
                     KnifeGpu.queue(
                        new KnifeGpu.Draw(
                           model.mesh, new Matrix4f(part.peek().getPositionMatrix()), shine.at(), shine.gain(), shine.tail(), 0.0F, 0, false, false, 0, 0
                        )
                     );
                  } else {
                     model.emit(part.peek(), sinkOut, 15728880);
                  }
               }

               @Override
               public void part(MatrixStack part, CsgoKnifeMesh mesh, CsgoKnifeMesh.Shine shine) {
                  if (gpu) {
                     KnifeGpu.queue(
                        new KnifeGpu.Draw(
                           mesh.gpu(palette),
                           new Matrix4f(part.peek().getPositionMatrix()),
                           shine.at(),
                           shine.gain(),
                           shine.tail(),
                           0.0F,
                           0,
                           false,
                           false,
                           0,
                           0
                        )
                     );
                  } else {
                     mesh.emit(part.peek(), sinkOut, palette, 15728880, shine);
                  }
               }

               @Override
               public void glow(MatrixStack part, CsgoKnifeMesh mesh, CsgoKnifeMesh.Shine shine) {
               }

               @Override
               public void arm(MatrixStack hand, boolean other) {
               }
            };

            for (int round = 0; round < 2; round++) {
               long t0 = System.nanoTime();

               for (int f = 0; f < frames; f++) {
                  knife.inspect.sample(f % 100 / 100.0F, at);
                  MatrixStack pose = new MatrixStack();
                  knife.draw(pose, at, 1.0F, false, 1.0F, sink, null);
                  KnifeGpu.discard();
               }

               cost[mode] = (System.nanoTime() - t0) / frames;
            }
         }

         return String.format(Locale.ROOT, "%s: GPU path %.1f us per frame, old CPU path %.1f us per frame", knife.name, cost[0] / 1000.0, cost[1] / 1000.0);
      }
   }

   @Override
   public void onFrame(float dt) {
      boolean down = this.held();
      if (down && !this.keyWasDown) {
         this.pressed(this.key.code);
      }

      this.keyWasDown = down;
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientPlayerEntity player = mc.player;
      if (player != null) {
         ItemStack held = player.getMainHandStack();
         boolean knife = this.knifeItem(held, true) && this.hasKnife();
         PackKnife pack = knife ? this.pack() : null;
         boolean swinging = player.handSwinging && player.preferredHand != Hand.OFF_HAND;
         if (knife && swinging && (!this.wasSwinging || player.handSwingTicks < this.lastSwingTicks)) {
            if (pack != null) {
               pack.slash();
            } else {
               this.start(3, player.getInventory().getSelectedSlot(), held);
            }
         }

         this.wasSwinging = swinging;
         this.lastSwingTicks = player.handSwingTicks;
         boolean use = mc.options.useKey.isPressed();
         if (knife
            && use
            && !this.useWasDown
            && mc.currentScreen == null
            && !player.isUsingItem()
            && (mc.crosshairTarget == null || mc.crosshairTarget.getType() == Type.MISS)) {
            if (pack != null) {
               pack.stab();
            } else {
               this.start(4, player.getInventory().getSelectedSlot(), held);
            }
         }

         this.useWasDown = use;
         if (pack != null) {
            pack.holdInspect((down || testInspectHeld) && (!this.sneakSkips.value || !player.isSneaking()), (float)this.speed.value);
         }
      }
   }

   public static boolean ownsHand(Arm arm) {
      WeaponInspect m = active();
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return m != null && player != null && arm == player.getMainArm() ? m.knifeItem(player.getMainHandStack(), true) && m.hasKnife() : false;
   }

   public void testPose(int kind, float progress) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (!(progress < 0.0F) && player != null) {
         ItemStack held = player.getMainHandStack();
         if (kind == 2) {
            this.forehand = true;
         }

         if (kind == 3) {
            this.forehand = false;
         }

         this.start(new int[]{1, 2, 3, 3, 4}[kind], player.getInventory().getSelectedSlot(), held);
         this.frozen = progress;
      } else {
         this.frozen = -1.0F;
         this.mode = 0;
      }
   }

   private boolean pressed(int pressed) {
      int bound = this.key.code;
      if (bound != -1 && pressed == bound) {
         MinecraftClient mc = MinecraftClient.getInstance();
         ClientPlayerEntity player = mc.player;
         if (mc.currentScreen != null || player == null || player.isSpectator()) {
            return false;
         } else if (this.sneakSkips.value && player.isSneaking()) {
            return false;
         } else {
            ItemStack held = player.getMainHandStack();
            if (!this.inspectable(held)) {
               return false;
            } else {
               if (!player.isUsingItem()) {
                  PackKnife pack = this.knifeItem(held, true) ? this.pack() : null;
                  if (pack != null) {
                     pack.inspect((float)this.speed.value);
                  } else {
                     this.start(1, player.getInventory().getSelectedSlot(), held);
                  }
               }

               return true;
            }
         }
      } else {
         return false;
      }
   }

   private boolean held() {
      int bound = this.key.code;
      MinecraftClient mc = MinecraftClient.getInstance();
      if (bound != -1 && mc.currentScreen == null) {
         return bound <= -100 ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), -100 - bound) == 1 : InputUtil.isKeyPressed(mc.getWindow(), bound);
      } else {
         return false;
      }
   }

   private boolean inspectable(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else {
         return !this.items.is("Any Item") && !isSword(stack)
            ? this.items.is("Weapons")
               && (
                  stack.isIn(ItemTags.AXES)
                     || stack.isIn(ItemTags.SPEARS)
                     || stack.isOf(Items.MACE)
                     || stack.isOf(Items.TRIDENT)
                     || stack.isIn(ItemTags.PICKAXES)
                     || stack.isIn(ItemTags.SHOVELS)
                     || stack.isIn(ItemTags.HOES)
               )
            : true;
      }
   }

   private boolean knifeItem(ItemStack stack, boolean mainHand) {
      return this.items.is("Specific Item") ? mainHand && this.specific(stack) : isSword(stack) || mainHand && this.inspectable(stack);
   }

   private boolean specific(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else {
         String id = Registries.ITEM.getId(stack.getItem()).toString();
         String path = Registries.ITEM.getId(stack.getItem()).getPath();

         for (String want : this.specificItem.getValue().split(",")) {
            String w = want.trim().toLowerCase(Locale.ROOT).replace(" ", "_");
            if (!w.isEmpty() && (w.equals(id) || w.equals(path))) {
               return true;
            }
         }

         return false;
      }
   }

   private static int materialLook(ItemStack stack) {
      String path = Registries.ITEM.getId(stack.getItem()).getPath();
      if (path.contains("netherite")) {
         return 10;
      } else if (path.contains("diamond")) {
         return 9;
      } else if (path.contains("gold")) {
         return 11;
      } else if (path.contains("copper")) {
         return 13;
      } else if (path.contains("emerald")) {
         return 16;
      } else if (path.contains("amethyst")) {
         return 17;
      } else if (!path.contains("wood")
         && !path.contains("oak")
         && !path.contains("spruce")
         && !path.contains("birch")
         && !path.contains("jungle")
         && !path.contains("acacia")
         && !path.contains("cherry")
         && !path.contains("mangrove")
         && !path.contains("bamboo")
         && !path.contains("stick")
         && !path.contains("plank")
         && !path.contains("log")) {
         return !path.contains("stone")
               && !path.contains("cobble")
               && !path.contains("andesite")
               && !path.contains("granite")
               && !path.contains("diorite")
               && !path.contains("deepslate")
               && !path.contains("flint")
            ? 12
            : 14;
      } else {
         return 15;
      }
   }

   private int finishIndex(ItemStack stack) {
      CsgoKnifeMesh.chromeFinish = false;
      if (this.naturalColours.value) {
         return materialLook(stack);
      } else {
         int design = Math.max(0, Arrays.asList(DESIGN_NAMES).indexOf(this.finish.get()));
         if (this.finish.is("Original")) {
            CsgoKnifeMesh.wholeKnife = false;
            CsgoKnifeMesh.customColour = 0;
            return 14;
         } else if (this.finish.is("Chrome")) {
            CsgoKnifeMesh.wholeKnife = true;
            CsgoKnifeMesh.customColour = WHOLE_KNIFE[0];
            CsgoKnifeMesh.chromeFinish = true;
            return 39;
         } else {
            int colour = Math.max(0, Arrays.asList(COLOUR_NAMES).indexOf(this.colour.get()));
            CsgoKnifeMesh.chromeFinish = colour == 9;
            CsgoKnifeMesh.wholeKnife = colour >= 9;
            CsgoKnifeMesh.customColour = colour == 8 ? this.customColour.getValue() | 0xFF000000 : (colour >= 9 ? WHOLE_KNIFE[colour - 9] : 0);
            return 32 + design * 8 + Math.min(7, colour);
         }
      }
   }

   private int energyColor(ItemStack stack) {
      int look = this.finishIndex(stack);
      if (look < 9 || look >= 16) {
         look = materialLook(stack);
      }
      return switch (look) {
         case 9 -> 6092543;
         case 10 -> 11553791;
         case 11 -> 16765498;
         default -> 16747546;
         case 13 -> 16738877;
         case 14 -> 13226716;
         case 15 -> 12614202;
      };
   }

   private static boolean isSword(ItemStack stack) {
      return !stack.isEmpty()
         && (stack.isIn(ItemTags.SWORDS) || Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_sword"));
   }

   private static boolean handheld(ItemStack stack) {
      return isSword(stack)
         || stack.isIn(ItemTags.AXES)
         || stack.isIn(ItemTags.PICKAXES)
         || stack.isIn(ItemTags.SHOVELS)
         || stack.isIn(ItemTags.HOES);
   }

   private void start(int next, int selected, ItemStack held) {
      CsgoKnifeSkin knife = this.knifeItem(held, true) ? this.procedural() : null;
      if (next != 2 && next != 3 && next != 4 || knife != null) {
         if (next == 3) {
            this.clip = this.forehand ? CsgoInspectAnimation.SLASH_FORE : CsgoInspectAnimation.SLASH_BACK;
            this.forehand = !this.forehand;
         } else if (next == 4) {
            this.clip = CsgoInspectAnimation.STAB;
         } else {
            this.clip = next == 2 ? knife.deploy : (knife != null ? knife.inspect : CsgoInspectAnimation.clip(this.style.get()));
         }

         this.clipKnife = knife;
         this.mode = next;
         this.seconds = this.clip.seconds;
         this.easingOut = false;
         this.settling = false;
         this.startedAt = System.nanoTime();
         this.clipStartedAt = this.startedAt;
         this.slot = selected;
         this.item = held.getItem();
      }
   }

   private void easeOut() {
      long now = System.nanoTime();
      this.easeFrom = Math.min(this.progress(now), 1.0F);
      this.easeStartedAt = now;
      this.easingOut = true;
   }

   @Override
   public void onTick() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (player == null) {
         this.mode = 0;
         this.heldItem = null;
      } else if (!(this.frozen >= 0.0F)) {
         ItemStack held = player.getMainHandStack();
         int selected = player.getInventory().getSelectedSlot();
         if (selected != this.heldSlot || !held.isOf(this.heldItem)) {
            this.heldSlot = selected;
            this.heldItem = held.getItem();
            PackKnife pack = this.knifeItem(held, true) ? this.pack() : null;
            if (pack != null) {
               this.mode = 0;
               if (this.deploy.value) {
                  pack.draw();
               } else {
                  pack.reset();
               }
            } else if (this.deploy.value && this.knifeItem(held, true) && this.procedural() != null) {
               this.start(2, selected, held);
            } else if (this.mode != 0 && !this.easingOut) {
               this.easeOut();
            }
         } else if (this.mode != 0 && !this.easingOut) {
            if (player.isUsingItem()) {
               this.easeOut();
            } else if (this.loopedProgress(System.nanoTime()) >= 1.0F + 0.6F / (this.seconds / (float)this.speed.value)) {
               this.mode = 0;
            }
         }
      }
   }

   private float progress(long now) {
      return (float)(now - this.startedAt) / 1.0E9F / (this.seconds / (float)this.speed.value);
   }

   private float loopedProgress(long now) {
      float progress = this.progress(now);
      if (this.mode == 1 && this.clip.loops() && !(progress < this.clip.loopExit) && this.held()) {
         float duration = this.seconds / (float)this.speed.value;
         long cycle = (long)((this.clip.loopExit - this.clip.loopEnter) * duration * 1.0E9F);
         if (cycle <= 0L) {
            return progress;
         } else {
            long over = (long)((progress - this.clip.loopExit) * duration * 1.0E9F);
            this.startedAt += (over / cycle + 1L) * cycle;
            return this.progress(now);
         }
      } else {
         return progress;
      }
   }

   private float animate(ItemStack stack, CsgoKnifeSkin knife, long now) {
      if (this.mode == 0 || !stack.isOf(this.item)) {
         return 0.0F;
      } else if (knife != this.clipKnife) {
         this.mode = 0;
         return 0.0F;
      } else if (this.frozen >= 0.0F) {
         this.clip.sample(this.frozen, this.state);
         return 1.0F;
      } else {
         float weight = 1.0F;
         float progress;
         if (this.easingOut) {
            float t = (float)(now - this.easeStartedAt) / 1.0E9F / 0.26F;
            if (t >= 1.0F) {
               this.mode = 0;
               return 0.0F;
            }

            progress = this.easeFrom;
            weight = 1.0F - t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
         } else {
            progress = this.loopedProgress(now);
            if (progress >= 1.0F) {
               return this.settle(now);
            }
         }

         this.clip.sample(progress, this.state);
         if (this.mode == 1 && !this.easingOut) {
            this.polish(progress, now);
         }

         return weight;
      }
   }

   private void polish(float progress, long now) {
      float elapsed = (float)(now - this.clipStartedAt) / 1.0E9F;
      float speed = (float)this.speed.value;
      float u = elapsed * speed / 0.22F;
      if (u < 1.0F) {
         float bump = (float)Math.sin(Math.PI * u);
         bump *= bump;
         this.state[1] = this.state[1] - 0.018F * bump;
         this.state[4] = this.state[4] - 5.0F * bump;
      }

      float in = Math.min(1.0F, Math.max(0.0F, (progress - 0.1F) / 0.12F));
      float out = Math.min(1.0F, Math.max(0.0F, (0.86F - progress) / 0.12F));
      float sway = in * in * (3.0F - 2.0F * in) * out * out * (3.0F - 2.0F * out);
      if (sway > 0.0F) {
         double t = elapsed * Math.PI * 2.0;
         this.state[0] = this.state[0] + sway * 0.004F * (float)Math.sin(t * 0.55);
         this.state[1] = this.state[1] + sway * 0.003F * (float)Math.sin(t * 1.1 + 1.0);
         this.state[3] = this.state[3] + sway * 1.2F * (float)Math.sin(t * 0.45 + 0.5);
         this.state[5] = this.state[5] + sway * 0.9F * (float)Math.sin(t * 0.6 + 2.0);
      }
   }

   private float settle(long now) {
      if (!this.settling) {
         this.settling = true;
         this.settleStartedAt = now;
         this.clip.sample(1.0F, this.endState);
      }

      float s = (float)(now - this.settleStartedAt) / 1.0E9F;
      if (s >= 0.4F) {
         this.mode = 0;
         this.settling = false;
         return 0.0F;
      } else {
         System.arraycopy(this.endState, 0, this.state, 0, this.state.length);
         float fade = 1.0F - s / 0.4F;
         float wobble = (float)(Math.sin(s * Math.PI * 2.0 * 3.0) * Math.exp(-s * 8.0)) * fade;
         this.state[1] = this.state[1] + 0.012F * wobble;
         this.state[4] = this.state[4] + 4.0F * wobble;
         this.state[5] = this.state[5] - 2.0F * wobble;
         return 1.0F;
      }
   }

   private boolean render(MatrixStack pose, LivingEntity holder, ItemStack stack, ItemDisplayContext context, OrderedRenderCommandQueue collector, int light, boolean mainHand) {
      int side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
      if (!mainHand && !this.knifeItem(stack, false)) {
         return false;
      } else {
         if (!warmedUp) {
            warmedUp = true;
            CsgoKnifeSkin.warmUp();
         }

         boolean sword = this.knifeItem(stack, mainHand);
         CsgoKnifeSkin knife = sword ? this.procedural() : null;
         CsgoKnifeMesh.finish = this.finishIndex(stack);
         CsgoKnifeMesh.energyColor = this.energyColor(stack);
         CsgoKnifeMesh.seed = this.naturalColours.value ? 0 : Math.round((float)this.patternSeed.value);
         if (knife != null) {
            CsgoKnifePattern.update(CsgoKnifeMesh.finish, CsgoKnifeMesh.seed);
         }

         long now = System.nanoTime();
         if (designClockAt != 0L) {
            CsgoKnifeMesh.designClock = CsgoKnifeMesh.designClock + Math.min(0.1, (now - designClockAt) / 1.0E9) * (float)this.designSpeed.value;
         }

         designClockAt = now;
         float weight = mainHand ? this.animate(stack, knife, now) : 0.0F;
         float[] at = weight > 0.0F ? this.state : REST;
         boolean trailing = mainHand && sword && this.slashTrail.value && this.baseKnown;
         if (mainHand && !trailing) {
            this.clearTrails();
         }

         if (knife == null) {
            if (this.showArm.value && handheld(stack)) {
               CsgoKnifeArm.Arm arm = CsgoKnifeArm.arm(this.gloves.is("Black Gloves"));
               if (arm != null) {
                  CsgoKnifeArm.hold(pose, arm, stack, context, holder, collector, light, at[0] * weight, at[1] * weight, at[2] * weight);
               }
            }

            if (weight > 0.0F) {
               CsgoInspectAnimation.place(pose, at, weight, side, 0.07F, 0.2F, 0.07F);
            }

            if (trailing) {
               this.swordTrail(pose.peek().getPositionMatrix(), side);
               this.record(now, 1);
               this.submitGlow(collector, now, CsgoKnifeMaterial.of(stack).glow, 0.0F, null);
            }

            return false;
         } else {
            CsgoKnifeMaterial material = CsgoKnifeMaterial.of(stack);
            int glowColor = this.glowColor(stack);
            float haloTarget = mainHand && this.motionGlow.value && this.mode != 0 ? weight : 0.0F;
            if (mainHand) {
               float dt = this.haloTime == 0L ? 0.0F : Math.min(0.1F, (float)(now - this.haloTime) / 1.0E9F);
               this.haloTime = now;
               this.halo = this.halo + (haloTarget - this.halo) * Math.min(1.0F, dt * 6.0F);
            }

            float halo = mainHand ? this.halo : 0.0F;
            CsgoKnifeArm.Arm arm = this.showArm.value ? CsgoKnifeArm.arm(this.gloves.is("Black Gloves")) : null;
            boolean slim = arm != null && arm.slim();
            pose.push();
            if (side < 0) {
               pose.scale(-1.0F, 1.0F, 1.0F);
            }

            long tDraw = System.nanoTime();
            knife.draw(
               pose,
               at,
               weight,
               slim,
               (float)this.knifeSize.value,
               sink(
                  collector,
                  light,
                  side,
                  arm,
                  mainHand && offHandFree(),
                  material,
                  stack.hasGlint(),
                  glowColor,
                  halo,
                  this.gpuDraw.value,
                  !this.naturalColours.value
               ),
               mainHand ? this.trailSample : null
            );
            pose.pop();
            drawNanos = drawNanos + (System.nanoTime() - tDraw);
            if (trailing) {
               this.record(now, knife.streakCount());
               float flash = this.sparkles.value && weight > 0.0F ? knife.sparkle(at, weight) : 0.0F;
               this.submitGlow(collector, now, glowColor, flash, knife);
            }

            return true;
         }
      }
   }

   private static CsgoKnifeSkin.Sink sink(
      OrderedRenderCommandQueue collector, int light, int side, CsgoKnifeArm.Arm arm, boolean otherFree, CsgoKnifeMaterial material, boolean foil, int glowColor, float halo
   ) {
      return sink(collector, light, side, arm, otherFree, material, foil, glowColor, halo, false, false);
   }

   private static CsgoKnifeSkin.Sink sink(
      OrderedRenderCommandQueue collector,
      int light,
      int side,
      CsgoKnifeArm.Arm arm,
      boolean otherFree,
      CsgoKnifeMaterial material,
      boolean foil,
      int glowColor,
      float halo,
      boolean gpu,
      boolean finish
   ) {
      WeaponInspect self = active();
      final int gripColor = self == null ? 0 : self.gripArgb();
      final RenderLayer solid = RenderLayers.entityCutoutNoCull(CsgoKnifePattern.ID);
      final int[] palette = material.palette;
      return new CsgoKnifeSkin.Sink() {
         @Override
         public void model(MatrixStack part, GkmModel.Part model, CsgoKnifeMesh.Shine shine) {
            if (gpu) {
               KnifeGpu.queue(
                  new KnifeGpu.Draw(
                     model.mesh,
                     new Matrix4f(part.peek().getPositionMatrix()),
                     shine.at(),
                     shine.gain(),
                     shine.tail(),
                     halo,
                     glowColor,
                     foil,
                     finish,
                     light,
                     gripColor
                  )
               );
            } else {
               RenderLayer layer = RenderLayers.entityCutoutNoCull(model.texture != null ? model.texture : WeaponInspect.KNIFE_TEXTURE);
               collector.submitCustom(part, layer, (p, out) -> {
                  long t = System.nanoTime();
                  model.emit(p, out, light);
                  WeaponInspect.emitNanos = WeaponInspect.emitNanos + (System.nanoTime() - t);
               });
            }
         }

         @Override
         public void part(MatrixStack part, CsgoKnifeMesh mesh, CsgoKnifeMesh.Shine shine) {
            if (gpu) {
               KnifeGpu.queue(
                  new KnifeGpu.Draw(
                     mesh.gpu(palette),
                     new Matrix4f(part.peek().getPositionMatrix()),
                     shine.at(),
                     shine.gain(),
                     shine.tail(),
                     halo,
                     glowColor,
                     foil,
                     false,
                     light,
                     gripColor
                  )
               );
            } else {
               collector.submitCustom(part, solid, (p, out) -> mesh.emit(p, out, palette, light, shine));
               if (halo > 0.02F) {
                  WeaponInspect.effect(
                     collector, part, RenderLayers.eyes(WeaponInspect.KNIFE_TEXTURE), (p, out) -> mesh.emitHalo(p, out, glowColor, halo)
                  );
               }

               if (foil) {
                  collector.getBatchingQueue(1).submitCustom(part, RenderLayers.entityGlint(), (p, out) -> mesh.emitGlint(p, out, palette, light));
               }
            }
         }

         @Override
         public void glow(MatrixStack part, CsgoKnifeMesh mesh, CsgoKnifeMesh.Shine shine) {
            if (!gpu) {
               WeaponInspect.effect(collector, part, RenderLayers.eyes(WeaponInspect.KNIFE_TEXTURE), (p, out) -> mesh.emitGlow(p, out, glowColor, shine));
            }
         }

         @Override
         public void arm(MatrixStack hand, boolean other) {
            if (arm != null && (!other || otherFree)) {
               arm.draw(hand, side < 0 != other, collector, light);
            }
         }
      };
   }

   private static void effect(OrderedRenderCommandQueue collector, MatrixStack pose, RenderLayer layer, BiConsumer<Entry, VertexConsumer> draw) {
      collector.getBatchingQueue(1).submitCustom(pose, layer, (p, out) -> draw.accept(p, out));
   }

   public static boolean renderThirdPerson(MatrixStack pose, ArmedEntityRenderState state, ItemStack stack, Arm arm, OrderedRenderCommandQueue collector, int light) {
      WeaponInspect module = active();
      MinecraftClient mc = MinecraftClient.getInstance();
      if (module != null && mc.player != null && stack != null && !stack.isEmpty()) {
         if (!(state instanceof PlayerEntityRenderState player && player.id == mc.player.getId())) {
            return false;
         } else if (!module.knifeItem(stack, arm == state.mainArm)) {
            return false;
         } else {
            PackKnife pack = module.pack();
            if (pack != null) {
               pack.renderHeld(pose, collector, light, arm == Arm.LEFT, module.packTexture(pack, stack));
               return true;
            } else {
               CsgoKnifeSkin knife = module.procedural();
               if (knife == null) {
                  return false;
               } else {
                  CsgoKnifeMesh.finish = module.finishIndex(stack);
                  CsgoKnifeMesh.energyColor = module.energyColor(stack);
                  CsgoKnifeMesh.seed = module.naturalColours.value ? 0 : Math.round((float)module.patternSeed.value);
                  CsgoKnifePattern.update(CsgoKnifeMesh.finish, CsgoKnifeMesh.seed);
                  int side = arm == Arm.LEFT ? -1 : 1;
                  pose.push();
                  pose.translate(0.0F, 0.25F, 0.03125F);
                  pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90.0F * side));
                  pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(55.0F * side));
                  pose.scale(0.85F, 0.85F, 0.85F);
                  knife.drawHeld(
                     pose,
                     (float)module.knifeSize.value,
                     sink(collector, light, side, null, false, CsgoKnifeMaterial.of(stack), stack.hasGlint(), module.glowColor(stack), 0.0F)
                  );
                  pose.pop();
                  return true;
               }
            }
         }
      } else {
         return false;
      }
   }

   private int glowColor(ItemStack stack) {
      if (!this.naturalColours.value) {
         return 11893759;
      } else {
         return switch (materialLook(stack)) {
            case 9 -> 6092543;
            case 10 -> 11553791;
            case 11 -> 16765498;
            default -> 14543103;
            case 13 -> 16747093;
            case 14 -> 13226716;
            case 15 -> 12614202;
            case 16 -> 3997550;
            case 17 -> 11893759;
         };
      }
   }

   private static VertexConsumer immediate(RenderLayer layer) {
      return MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers().getBuffer(layer);
   }

   private static boolean offHandFree() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return player != null && player.getOffHandStack().isEmpty();
   }

   private void swordTrail(Matrix4f pose, int side) {
      Matrix4f m = new Matrix4f(pose)
         .translate(side * 1.13F / 16.0F, 0.2F, 0.070625F)
         .rotate(new Quaternionf().rotationXYZ(0.0F, (float) (-Math.PI / 2), 0.43633232F))
         .scale(0.68F)
         .translate(-0.5F, -0.5F, -0.5F);
      Vector3f p = m.transformPosition(0.3125F, 0.3125F, 0.5F, new Vector3f());
      this.trailSample[0] = p.x;
      this.trailSample[1] = p.y;
      this.trailSample[2] = p.z;
      m.transformPosition(0.96875F, 0.96875F, 0.5F, p);
      this.trailSample[3] = p.x;
      this.trailSample[4] = p.y;
      this.trailSample[5] = p.z;
   }

   private void record(long now, int streaks) {
      Vector3f p = new Vector3f();

      for (int s = 0; s < this.trails.length; s++) {
         if (s >= streaks) {
            this.trails[s].clear();
         } else {
            for (int i = s * 6; i < s * 6 + 6; i += 3) {
               this.baseInverse.transformPosition(this.trailSample[i], this.trailSample[i + 1], this.trailSample[i + 2], p);
               this.trailSample[i] = p.x;
               this.trailSample[i + 1] = p.y;
               this.trailSample[i + 2] = p.z;
            }

            this.trails[s].add(now, this.trailSample, s * 6);
         }
      }
   }

   private void clearTrails() {
      for (CsgoSlashTrail trail : this.trails) {
         trail.clear();
      }
   }

   private void submitGlow(OrderedRenderCommandQueue collector, long now, int glow, float flash, CsgoKnifeSkin knife) {
      long lifetime = (long)((float)this.trailLength.value * 1.0E9F);
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      boolean swinging = this.slashTrail.value && player != null && player.handSwinging && this.mode == 0;
      int streaks = !swinging ? 0 : (knife != null ? knife.streakCount() : 1);
      boolean showing = flash > 0.0F;

      for (int s = 0; s < streaks && !showing; s++) {
         showing = !this.trails[s].isEmpty(now, lifetime);
      }

      if (showing) {
         float tipX = this.trailSample[3];
         float tipY = this.trailSample[4];
         float tipZ = this.trailSample[5];
         float turn = (float)(now % 6283185307L) / 1.0E9F * 1.5F;
         MatrixStack hand = new MatrixStack();
         hand.peek().getPositionMatrix().set(this.base);
         hand.peek().getNormalMatrix().set(this.baseNormal);
         effect(collector, hand, RenderLayers.eyes(KNIFE_TEXTURE), (p, out) -> {
            for (int s = 0; s < streaks; s++) {
               this.trails[s].emit(p, out, now, lifetime, glow, knife != null ? knife.streakStrength(s) : 1.0F);
            }

            if (flash > 0.0F) {
               CsgoSlashTrail.sparkle(p, out, tipX, tipY, tipZ, 0.07F * flash, turn, glow, flash);
            }
         });
      }
   }
}
