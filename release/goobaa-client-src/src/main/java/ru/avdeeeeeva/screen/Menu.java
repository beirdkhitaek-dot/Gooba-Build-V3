package ru.avdeeeeeva.screen;

import java.awt.Color;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Arm;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.EntityPose;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.registry.Registries;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.AssetInfo.TextureAssetInfo;
import net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.cosmetic.CosmeticRegistry;
import ru.avdeeeeeva.cosmetic.Emote;
import ru.avdeeeeeva.cosmetic.GoobaaPet;
import ru.avdeeeeeva.manager.Theme;
import ru.avdeeeeeva.mixin.DrawContextStateAccessor;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.Setting;
import ru.avdeeeeeva.module.api.settings.impl.AreaPanelSetting;
import ru.avdeeeeeva.module.api.settings.impl.BindSetting;
import ru.avdeeeeeva.module.api.settings.impl.BlockColorListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BlockListSetting;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.FriendListSetting;
import ru.avdeeeeeva.module.api.settings.impl.ListInputSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.MultiBooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.PixelCanvasSetting;
import ru.avdeeeeeva.module.api.settings.impl.RegionKeysSetting;
import ru.avdeeeeeva.module.api.settings.impl.SkyGallerySetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.SlotGridSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.module.impl.client.Friends;
import ru.avdeeeeeva.module.impl.cosmetics.Cosmetics;
import ru.avdeeeeeva.module.impl.cosmetics.Emotes;
import ru.avdeeeeeva.module.impl.display.ClickGui;
import ru.avdeeeeeva.module.impl.display.DiscordPresence;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.hud.DiscordProfile;
import ru.avdeeeeeva.module.impl.display.hud.RegionMapElement;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.RegionMapHud;
import ru.avdeeeeeva.module.impl.display.interfaceimpl.WaterMark;
import ru.avdeeeeeva.module.impl.donut.AreaDig;
import ru.avdeeeeeva.module.impl.donut.AreaPreview;
import ru.avdeeeeeva.module.impl.donut.AutoAreaDigger;
import ru.avdeeeeeva.module.impl.donut.TunnelBaseFinder;
import ru.avdeeeeeva.module.impl.render.ChinaHat;
import ru.avdeeeeeva.module.impl.render.CrossHair;
import ru.avdeeeeeva.module.impl.render.CustomModels;
import ru.avdeeeeeva.module.impl.render.ShaderSky;
import ru.avdeeeeeva.module.impl.render.Wings;
import ru.avdeeeeeva.module.impl.render.inspect.KnifeGpuAccess;
import ru.avdeeeeeva.module.impl.render.inspect.WeaponInspect;
import ru.avdeeeeeva.rpc.RPC;
import ru.avdeeeeeva.screen.editor.OverlayEditor;
import ru.avdeeeeeva.screen.editor.OverlayEditors;
import ru.avdeeeeeva.theme.ThemeColor;
import ru.avdeeeeeva.utils.animation.Easing;
import ru.avdeeeeeva.utils.animation.Easings;
import ru.avdeeeeeva.utils.animation.satoshi.Animation;
import ru.avdeeeeeva.utils.animation.satoshi.EaseInOutQuad;
import ru.avdeeeeeva.utils.annotation.IMinecraft;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.math.Keyboard;
import ru.avdeeeeeva.utils.other.GuiMusicPlayer;
import ru.avdeeeeeva.utils.other.GuiSounds;
import ru.avdeeeeeva.utils.other.Instance;
import ru.avdeeeeeva.utils.other.Prof;
import ru.avdeeeeeva.utils.render.AreaView;
import ru.avdeeeeeva.utils.render.Draw;
import ru.avdeeeeeva.utils.render.DrawBatcher;
import ru.avdeeeeeva.utils.render.Render2D;
import ru.avdeeeeeva.utils.render.RenderUtil;
import ru.avdeeeeeva.utils.render.Scissor;
import ru.avdeeeeeva.utils.render.ScreenBlur;
import ru.avdeeeeeva.utils.render.SkinCache;
import ru.avdeeeeeva.utils.render.TexturePipeline;
import ru.avdeeeeeva.utils.render.custommodels.CustomPlayerModelRenderer;
import ru.avdeeeeeva.utils.render.custommodels.ICustomPlayerModelState;
import ru.avdeeeeeva.utils.render.customsky.SkyPreviews;
import ru.avdeeeeeva.utils.render.font.Font;
import ru.avdeeeeeva.utils.render.font.FontPipeline;
import ru.avdeeeeeva.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class Menu extends Screen implements IMinecraft {
   public static float S = 1.0F;
   public static Theme selectedTheme;
   public static Theme preSelectedTheme;
   public static Theme[] themes;
   public static final Animation animation14 = new EaseInOutQuad(300, 1.0);
   public static boolean searchActive;
   private static final float W = 800.0F;
   private static final float H = 504.0F;
   private static final float SIDEBAR = 170.0F;
   private static final float SCROLL_H = 396.0F;
   private static final int TEXT = -3223598;
   private static final int TEXT_MUTED = -9276551;
   private static final int LABEL_COLOR = -10525068;
   private static final String ICON_LOGO = "\ue000";
   private long entranceStarted;
   private long transitionStarted;
   private float transitionFrom;
   private float windowPhase;
   private final Map<Object, String> typedValues = new IdentityHashMap<>();
   private final Map<Object, long[]> typedStarts = new IdentityHashMap<>();
   private float cardAlpha = 1.0F;
   private float frameDelta = 0.016666668F;
   private long lastFrame;
   private boolean scrollbarDragging;
   private float scrollbarGrab;
   private float scrollbarY;
   private float scrollbarHeight;
   private final ru.avdeeeeeva.utils.animation.Animation focusAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private Module focusedModule;
   private float focus;
   private float focusedX;
   private float focusedY;
   private float focusedWidth;
   private float focusedScale = 1.0F;
   private final Map<Category, Float> categoryScroll = new EnumMap<>(Category.class);
   private String renderedSearch = "";
   private final ru.avdeeeeeva.utils.animation.Animation contentAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(1.0F);
   private final ru.avdeeeeeva.utils.animation.Animation modalAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation scrollAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation caretAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation dropAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final Map<Category, ru.avdeeeeeva.utils.animation.Animation> tabAnim = new EnumMap<>(Category.class);
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> cardAnim = new HashMap<>();
   private final Map<String, Float> cardProgress = new HashMap<>();
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> checkAnim = new HashMap<>();
   private final Map<Setting<?>, ru.avdeeeeeva.utils.animation.Animation> settingAnim = new IdentityHashMap<>();
   private final Map<Setting<?>, Float> settingVis = new IdentityHashMap<>();
   private StringSetting editing;
   private final ru.avdeeeeeva.utils.animation.Animation editCaret = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private Setting<?> popupSetting;
   private final ru.avdeeeeeva.utils.animation.Animation popupAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation popupScrollAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation listCaret = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> listItemAnim = new HashMap<>();
   private boolean listInputFocused;
   private boolean selectAll;
   private float popupX;
   private float popupY;
   private float popupW;
   private float popupH;
   private float popupScroll;
   private String lastListQuery = "";
   private float popupMax;
   private boolean pickerOpen;
   private IntSupplier pickerGet;
   private IntConsumer pickerSet;
   private Object pickerOwner;
   private final ru.avdeeeeeva.utils.animation.Animation pickerAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private float pickerX;
   private float pickerY;
   private int pickerDrag;
   private float svX;
   private float svY;
   private float svW;
   private float svH;
   private float barX;
   private float barW;
   private float hueY;
   private float alphaY;
   private final Map<Module, ru.avdeeeeeva.utils.animation.Animation> descriptionOffsets = new IdentityHashMap<>();
   private final Map<Module, Float> descriptionTimes = new IdentityHashMap<>();
   private final Map<Module, ru.avdeeeeeva.utils.animation.Animation> knobAnim = new IdentityHashMap<>();
   private final Map<Setting<?>, ru.avdeeeeeva.utils.animation.Animation> sliderAnim = new IdentityHashMap<>();
   private final List<Menu.Region> regions = new ArrayList<>();
   private Category active = Category.COMBAT;
   private Category displayed = Category.COMBAT;
   private Module settingsTarget;
   private Module modalModule;
   private Module bindOwner;
   private BindSetting bindSetting;
   private Setting<?> dropdownSetting;
   private Setting<?> soloSetting;
   private float dropX;
   private float dropY;
   private float dropW;
   private float dropDrawX;
   private float dropDrawY;
   private float dropDrawH;
   private String dropdownKey = "";
   private List<String> dropItems = new ArrayList<>();
   private List<Runnable> dropActions = new ArrayList<>();
   private List<Boolean> dropChecked = new ArrayList<>();
   private SliderSetting dragging;
   private float dragTrackX;
   private float dragTrackW;
   private String search = "";
   private boolean searchFocused;
   private boolean closing;
   private boolean started;
   private float scaleFix = 1.0F;
   private float screenW;
   private float screenH;
   private float unit = 1.0F;
   private float ox;
   private float oy;
   private float alpha;
   private boolean compositePending;
   private float content = 1.0F;
   private float rawMouseX;
   private float rawMouseY;
   private float mouseX;
   private float mouseY;
   private float scrollTarget;
   private float scroll;
   private float maxScroll;
   private float modalX;
   private float modalY;
   private float modalH;
   private float modalWidth;
   private float modalDrawHeight;
   private static final String RESET_GLYPH = "\ue000";
   private static final Identifier ROBOT_ICON = Identifier.of("client", "textures/combat_icons/robot.png");
   private static final Identifier BACK_ICON = Identifier.of("client", "textures/combat_icons/back_arrow.png");
   private static final Identifier DOWN_ICON = Identifier.of("client", "textures/combat_icons/down_arrow.png");
   private boolean blankView;
   private final ru.avdeeeeeva.utils.animation.Animation blankAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation robotIconAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation backIconAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private static final String[] BOT_NAMES = new String[]{"Builder Bot", "Digger Bot", "Trapper Bot", "Base Finder Bot", "SelfPromote Bot"};
   private static final String[] BOT_DESCRIPTIONS = new String[]{
      "Automatically builds schematics from your .linematic folder perfectly on DonutSMP",
      "Automatically digs out areas selected in freecam or first person using Drill / Pickaxe on DonutSMP",
      "Automatically teleports all users 1 by 1 and spam hits them with sweeping edge in a bedrock hole till they die on DonutSMP",
      "Automatically finds bases by rtping and digging down or tunneling underground under sus chunks and avoiding caves on DonutSMP (UNDETECTED)",
      "Does /RTP and places signs around the whole of DonutSMP of text of your own choice"
   };
   private static final Identifier[] BOT_ICONS = new Identifier[]{
      Identifier.of("client", "textures/bots/builder.png"),
      Identifier.of("client", "textures/bots/digger.png"),
      Identifier.of("client", "textures/bots/trapper.png"),
      Identifier.of("client", "textures/bots/base_finder.png"),
      Identifier.of("client", "textures/bots/self_promote.png")
   };
   private static final Boolean[] BOT_ICON_FOUND = new Boolean[BOT_ICONS.length];
   private int botSelected;
   private long botSwitchedAt;
   private final ru.avdeeeeeva.utils.animation.Animation[] botSelectAnims = new ru.avdeeeeeva.utils.animation.Animation[]{
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(1.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F)
   };
   private final ru.avdeeeeeva.utils.animation.Animation[] botHoverAnims = new ru.avdeeeeeva.utils.animation.Animation[]{
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F),
      new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F)
   };
   private final ru.avdeeeeeva.utils.animation.Animation botBarX = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(-1.0F);
   private final ru.avdeeeeeva.utils.animation.Animation botBarR = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private boolean botBarPlaced;
   private int botList;
   private long botListAt;
   private final Map<Object, ru.avdeeeeeva.utils.animation.Animation> botAnims = new HashMap<>();
   private final Map<Object, Menu.SwapWord> swapWords = new HashMap<>();
   private SliderSetting botSliderDrag;
   private static final String[] BOT_KEYS = new String[]{"builder", "digger", "trapper", "base_finder", "self_promote"};
   private static final String[] BOT_DEFAULT_SKINS = new String[]{"steve", "kai", "noor", "zuri", "sunny"};
   private static final Identifier[] BOT_SKINS = new Identifier[BOT_KEYS.length];
   private static final Item[] BOT_ITEMS = new Item[]{
      Items.STONE_AXE, Items.STONE_SHOVEL, Items.IRON_SWORD, Items.NETHERITE_PICKAXE, Items.PAPER
   };
   private static final Item[] BOT_OFFHAND = new Item[]{null, null, Items.ARMOR_STAND, Items.TOTEM_OF_UNDYING, Items.PAPER};
   private static final Identifier[] BOT_ITEM_LOOKS = new Identifier[]{null, null, null, null, Identifier.of("client", "youtube_logo")};
   private static final Identifier[] BOT_OFFHAND_LOOKS = new Identifier[]{null, null, null, null, Identifier.of("client", "tiktok_logo")};
   private final PlayerEntityRenderState[] botRenderStates = new PlayerEntityRenderState[BOT_KEYS.length];
   private int botPrevious;
   private static final float BOT_FADE_MS = 170.0F;
   private static final Boolean[] BOT_SLIM = new Boolean[BOT_KEYS.length];
   private static final Identifier WARNING_ICON = Identifier.of("client", "textures/combat_icons/warning.png");
   private boolean anticheatDialog;
   private long anticheatDialogAt;
   private final ru.avdeeeeeva.utils.animation.Animation warnIconAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private static final long ANTICHEAT_DIALOG_MS = 5000L;
   private static final String[] COSMETIC_SECTIONS = new String[]{"Model", "3D", "Hat", "Wings", "Backpack", "Pet", "Cape", "Emotes"};
   private static final String[] COSMETIC_TITLES = new String[]{"Custom Skins", "3D Models", "Hats", "Wings", "Backpacks", "Pets", "Capes", "Emotes"};
   private static final String[] COSMETIC_ICONS = new String[]{
      "custom_models", "section_3d", "section_hats", "section_wings", "section_backpacks", "section_pets", "section_capes", "section_emotes"
   };
   private int cosmeticSection = -1;
   private int emotePicking = -1;
   private static final Identifier EMOTE_PLAY = Identifier.of("client", "textures/emotes/button_play.png");
   private static final Identifier EMOTE_PAUSE = Identifier.of("client", "textures/emotes/button_pause.png");
   private static final String[] MODEL_NAMES = new String[]{"Crazy Rabbit", "Freddy Bear", "Tung Tung Sahur", "Benjamin Netanyahu"};
   private DrawContext overlayContext;
   private Screen returnScreen;
   private final ru.avdeeeeeva.utils.animation.Animation profileScroll = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private float profileHoverTime;
   private long resetArmedAt;
   private long resetDoneAt;
   private String cornerLabel;
   private final ru.avdeeeeeva.utils.animation.Animation cornerLabelAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation settingsIconAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation resetIconAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private boolean friendInputFocused;
   private String friendInput = "";
   private static final long FRIEND_REMOVE_MS = 260L;
   private final Map<String, Long> friendBorn = new HashMap<>();
   private final Map<String, Long> friendRemoving = new HashMap<>();
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> friendRowY = new HashMap<>();
   private final Set<String> friendRowYSeen = new HashSet<>();
   private final Set<String> friendKnown = new HashSet<>();
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> friendRowX = new HashMap<>();
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> friendHover = new HashMap<>();
   private final ru.avdeeeeeva.utils.animation.Animation friendGridRows = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation friendEmptyAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private boolean friendKnownReady;
   private boolean configInputFocused;
   private String configInput = "";
   private boolean communityView;
   private final ru.avdeeeeeva.utils.animation.Animation configViewAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private long configListSwitched;
   private static final long CONFIG_DELETE_MS = 260L;
   private final Map<String, Long> configBorn = new HashMap<>();
   private final Map<String, Long> configDeleting = new HashMap<>();
   private final Map<String, Long> configFlash = new HashMap<>();
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> configRowY = new HashMap<>();
   private final Set<String> configRowYSeen = new HashSet<>();
   private final Set<String> configKnown = new HashSet<>();
   private boolean configKnownReady;
   private final Map<String, Long> buttonPressed = new HashMap<>();
   private final Map<String, String> revealValues = new HashMap<>();
   private final Map<String, Long> revealStarts = new HashMap<>();
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> placeholderFade = new HashMap<>();
   private final Set<String> configRenamed = new HashSet<>();
   private String renamingConfig;
   private String renameInput = "";
   private String configNotice;
   private long configNoticeTime;
   private final Map<String, PlayerEntityRenderState> menuPlayers = new HashMap<>();
   private Supplier<SkinTextures> menuSkin;
   private static final float PREVIEW_SPIN = 25.714285F;
   private float previewAngle;
   private float previewTilt;
   private float previewSpeed = 25.714285F;
   private boolean previewDragging;
   private float previewLastX;
   private float previewLastY;
   private float previewZoom = 1.0F;
   private float previewZoomTarget = 1.0F;
   private float previewFrameX;
   private float previewFrameY;
   private float previewFrameW;
   private float previewFrameH;
   private float guiSize = -1.0F;
   private float botAngle;
   private boolean drawingTile;
   private static final float PREVIEW_SWAY = 12.0F;
   private boolean dragTurnsBot;
   private String previewEmote;
   private boolean previewEmotePlaying;
   private float previewEmoteTime;
   private boolean previewStraighten;
   private String previewEmoteFrom;
   private float previewEmoteFromTime;
   private float previewBlend = 1.0F;
   private final ru.avdeeeeeva.utils.animation.Animation playButtonShow = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation playButtonPause = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation playButtonHover = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final Map<Integer, ru.avdeeeeeva.utils.animation.Animation> cosmeticHover = new HashMap<>();
   private final Map<Integer, ru.avdeeeeeva.utils.animation.Animation> cosmeticSelection = new HashMap<>();
   private int cosmeticTileOrdinal;
   private final Map<Integer, Boolean> cosmeticLastSelected = new HashMap<>();
   private final Map<Integer, Long> cosmeticPulse = new HashMap<>();
   private String communitySearch = "";
   private static String loadedConfigKey;
   private static String loadedSnapshot;
   private static long loadedCheckAt;
   private final Map<String, ru.avdeeeeeva.utils.animation.Animation> configLoadedAnim = new HashMap<>();
   private boolean communitySearchFocused;
   private final ru.avdeeeeeva.utils.animation.Animation configSearchAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private boolean profileShownAnonymous = DiscordProfile.anonymous();
   private long profileSwitchAt;
   private String publishPrompt;
   private String publishPromptKey;
   private long publishPromptAt;
   private boolean pickerSide;
   private final Map<String, ItemStack> blockIconCache = new HashMap<>();
   private static final float CANVAS_CELL = 11.0F;
   private static final int[] CANVAS_PALETTE = new int[]{
      -1, -16777216, -50373, -26066, -6853, -8585413, -14759846, -13703425, -14774017, -12891137, -5092353, -46126, -7566196, -16735745
   };
   private int canvasColor = -1;
   private boolean canvasEraser;
   private boolean canvasMirror;
   private int canvasPaintButton = -1;
   private PixelCanvasSetting canvasPainting;
   private float canvasGridX;
   private float canvasGridY;
   private float canvasCellSize;
   private float canvasPanelX;
   private float canvasPanelY;
   private float canvasPanelW;
   private float canvasPanelH;
   private final ru.avdeeeeeva.utils.animation.Animation canvasPanelAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private boolean canvasDismissed;
   private Module canvasOwner;
   private Setting<?> sideCanvas;
   private Module sideCanvasModule;
   private Setting<?> lastCanvas;
   private Setting<?> galleryCanvas;
   private Module galleryModule;
   private Setting<?> lastGallery;
   private final ru.avdeeeeeva.utils.animation.Animation galleryAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private final ru.avdeeeeeva.utils.animation.Animation galleryScrollAnim = new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F);
   private float galleryScrollTarget;
   private float galleryMaxScroll;
   private boolean galleryDragging;
   private boolean galleryHidden = true;
   private long galleryOpenedAt;
   private float galleryX;
   private float galleryY;
   private float galleryW;
   private float galleryH;
   private static final int GALLERY_COLUMNS = 1;
   private static final float DIGGER_PANEL_X = 806.0F;
   private static final float DIGGER_PANEL_WIDTH = 246.0F;
   private float diggerViewX;
   private float diggerViewY;
   private float diggerViewS;
   private float diggerViewH;
   private final List<Menu.Region> diggerButtons = new ArrayList<>();
   private long diggerViewAt;
   private boolean areaDragging;
   private float areaDragX;
   private float areaDragY;
   private float areaViewX;
   private float areaViewY;
   private float areaViewW;
   private float areaViewH;
   private static final float SKY_ASPECT = 0.5625F;
   private static final float SLOT_CELL = 46.0F;
   private static final float SLOT_GAP = 6.0F;
   private static final float SLOT_RADIUS = 11.0F;
   private static final int SLOT_RED = -1750963;
   private int slotPaintButton = -1;
   private SlotGridSetting slotPainting;
   private static final float KEY_CELL = 17.0F;
   private static final float KEY_ROW = 24.0F;
   private int selectedKey;
   private StringSetting keyNameEdit;
   private static final float SECTION_HEADER = 36.0F;
   private static final Subcategory[] COMBAT_SECTIONS = new Subcategory[]{Subcategory.CRYSTAL_PVP, Subcategory.MACE_PVP, Subcategory.SWORD_PVP};
   private static final float EMPTY_SECTION = 20.0F;
   private boolean swallowBindChar;
   private static final float P_RAIL = 64.0F;
   private static final Identifier LOGO_MASK = Identifier.of("client", "textures/gui/goobaa_logo_mask.png");
   private static final int P_DEEP = -14014920;
   private static final int P_RAILBG = -14541010;
   private static final int P_ROW = -13225398;
   private static final int P_ROW_HOVER = -12765102;
   private static final int P_MUTED = -6514514;
   private static final int P_DIM = -7698791;
   static boolean panelNow = true;
   private float paneScroll;
   private float paneScrollTarget;
   private float paneMaxScroll;
   private float popX;
   private float popY;
   private float popW;
   private float popH;
   private float anchorX = -1.0F;
   private float anchorY;
   private float anchorW;
   private float anchorH;
   private Module popModule;
   private float sideShift;
   private final Map<Module, Long> toggledAt = new IdentityHashMap<>();
   private Category railHover;
   private float railHoverY;
   private String lastRailLabel;
   private boolean avatarHover;
   private float lastRailY;
   private final Map<Category, Subcategory> panelSub = new EnumMap<>(Category.class);
   private final Map<Object, ru.avdeeeeeva.utils.animation.Animation> panelAnim = new HashMap<>();
   private final Map<Object, float[]> eases = new HashMap<>();
   private float anonMix;
   private Module revealModule;
   private float lastActiveY = -1.0F;
   public static boolean inGuiEntity;
   private static final String[] KNIFE_THEME_NAMES = new String[]{"Crimson", "Rose", "Amethyst", "Sapphire", "Ice", "Emerald", "Blaze", "Gold"};
   private static final int[] KNIFE_THEME_COLOURS = new int[]{-2091988, -49766, -7722008, -14722049, -15415116, -15285163, -34278, -871137};
   private final Map<String, Identifier> designTiles = new HashMap<>();
   private long designTileFrame;
   private float knifeYaw = -25.0F;
   private float knifePitch = 12.0F;
   private boolean knifeDragging;
   private String knifeShown;
   private String knifePrev;
   private long knifeSwitchAt;
   private boolean knifeSmokeLenDrag;
   private boolean knifeSmokeDrag;
   private int knifeBarDrag;
   private StringSetting knifeHexEdit;
   private float knifeHue = -1.0F;
   private float knifeLight = -1.0F;
   private double knifeDragX;
   private double knifeDragY;
   private long knifeDraggedAt;
   private float knifeZoom = 1.0F;
   private float knifeZoomTarget = 1.0F;
   private float knifeViewX;
   private float knifeViewY;
   private float knifeViewW;
   private float knifeViewH;
   private final Map<Integer, long[]> regionCellAnim = new HashMap<>();
   private float regionCell;
   private static final Identifier MC_PANORAMA = Identifier.of("minecraft", "textures/gui/title/background/panorama_0.png");
   private float skyStripX;
   private float skyStripY;
   private float skyStripW;
   private float skyStripH;
   private float skyScrollTarget;
   private float skyMaxScroll;
   private String skyHover;
   private String lastSkyShown;
   private boolean discordPage;
   private static final Category[][] RAIL_GROUPS = new Category[][]{
      {Category.COMBAT, Category.RENDER, Category.OTHER},
      {Category.DONUT, Category.VISUALS, Category.COSMETICS},
      {Category.CLIENT, Category.FRIENDS, Category.CONFIGS}
   };
   private String prevRailLabel;
   private String shownRailLabel;
   private String lastSearchShown = "";
   private final Map<String, String[]> chipText = new HashMap<>();
   private static final boolean TEXT_ANIMATION_OFF = true;
   private Setting<?> lastPopupSetting;
   private float popupOpenNow;
   private float dropScroll;
   private float dropScrollTarget;
   private float dropMaxScroll;
   private boolean dropScrollReset;
   private float canvasCellOverride;
   private boolean canvasGridOnly;

   public Menu() {
      super(Text.literal("Goobaa"));
   }

   protected void init() {
      if (!this.started || this.closing) {
         float previousPhase = this.closing ? this.windowPhase : 0.0F;
         this.started = true;
         this.closing = false;
         this.searchFocused = false;
         this.windowPhase = previousPhase;
         this.transitionFrom = previousPhase;
         this.typedValues.clear();
         this.typedStarts.clear();
         this.settingsTarget = null;
         this.soloSetting = null;
         this.bindSetting = null;
         this.bindOwner = null;
         this.dropdownSetting = null;
         this.popupSetting = null;
         this.pickerOpen = false;
         this.editing = null;
         this.focusedModule = null;
         this.focusedWidth = 0.0F;
         this.focusAnim.resetSmooth(0.0F);
         this.focus = 0.0F;
         this.transitionStarted = System.nanoTime();
         this.entranceStarted = this.transitionStarted - 1000000000L;
         this.descriptionTimes.clear();
         this.descriptionOffsets.clear();
         this.renderedSearch = this.search;
         GuiSounds.open();
         GuiMusicPlayer.start(0.15F);
      }
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      if (mc.world == null) {
         Screen back = this.returnScreen;
         if (back != null) {
            if (back.width != this.width || back.height != this.height) {
               back.resize(this.width, this.height);
            }

            back.renderBackground(context, -1, -1, deltaTicks);
            context.createNewRootLayer();
            back.render(context, -1, -1, deltaTicks);
         }
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      this.rawMouseX = mouseX / this.scaleFix;
      this.rawMouseY = mouseY / this.scaleFix;
   }

   public void renderOverlay(DrawContext context, RenderTickCounter tickCounter) {
      long profAll = Prof.start();

      try {
         this.renderOverlay0(context, tickCounter);
      } finally {
         Prof.end("menu", profAll);
         Prof.frame();
      }
   }

   private void renderOverlay0(DrawContext context, RenderTickCounter tickCounter) {
      panelNow = panelStyle();
      this.compositePending = false;
      this.overlayContext = context;
      long now = System.nanoTime();
      this.frameDelta = this.lastFrame == 0L ? 0.016666668F : Math.min(0.05F, (float)(now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      if (this.settingsTarget == null && this.soloSetting == null && !this.blankView) {
         this.dropdownSetting = null;
         this.popupSetting = null;
         this.pickerOpen = false;
         this.editing = null;
      }

      this.focus = this.animate(this.focusAnim, this.settingsTarget != null && this.soloSetting == null ? 1.0F : 0.0F, 8.0F, Easings.CUBIC_OUT);
      if (this.focus <= 0.001F && (this.settingsTarget == null || this.soloSetting != null)) {
         this.focusedModule = null;
      }

      this.scaleFix = 2.0F / mc.getWindow().getScaleFactor();
      float sw = mc.getWindow().getScaledWidth() / this.scaleFix;
      float sh = mc.getWindow().getScaledHeight() / this.scaleFix;
      this.screenW = sw;
      this.screenH = sh;
      float phase = clamp((float)(now - this.transitionStarted) / 2.2E8F);
      float remaining = 1.0F - phase;
      float eased = 1.0F - remaining * remaining * remaining * remaining;
      this.windowPhase = this.transitionFrom + ((this.closing ? 0.0F : 1.0F) - this.transitionFrom) * eased;
      this.alpha = this.windowPhase;
      if (this.closing && phase >= 1.0F) {
         this.closing = false;
         this.started = false;
         this.searchFocused = false;
         this.settingsTarget = null;
         this.soloSetting = null;
         this.bindSetting = null;
         this.bindOwner = null;
         this.dropdownSetting = null;
         this.popupSetting = null;
         this.listInputFocused = false;
         this.pickerOpen = false;
         this.editing = null;
         this.focusedModule = null;
         this.focusedWidth = 0.0F;
         this.focusAnim.resetSmooth(0.0F);
         this.focus = 0.0F;
         this.scrollTarget = 0.0F;
         this.scroll = 0.0F;
         this.scrollAnim.resetSmooth(0.0F);
         GuiMusicPlayer.stop();
      } else {
         Render2D.beginOverlay();
         OverlayEditor editor = OverlayEditors.active();
         if (editor != null) {
            editor.render(sw, sh, this.rawMouseX, this.rawMouseY, 1.0F);
            Client.get().render2D().flushAll();
            Render2D.endOverlay();
         } else {
            ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
            float wantSize = gui == null ? 1.0F : gui.size.getValue();
            this.guiSize = this.guiSize < 0.0F ? wantSize : this.guiSize + (wantSize - this.guiSize) * Math.min(1.0F, this.frameDelta * 10.0F);
            if (Math.abs(wantSize - this.guiSize) < 0.001F) {
               this.guiSize = wantSize;
            }

            S = this.guiSize;
            float pop = 0.94F + 0.06F * this.alpha;
            float baseUnit = Math.max(0.05F, Math.min(0.5F * S, Math.min((sw - 16.0F) / 800.0F, (sh - 16.0F) / 504.0F)));
            float layoutWidth = this.blankView && this.botSelected == 1 ? 1052.0F : 800.0F;
            boolean sidePanel = panelNow && !this.blankView && this.popModule != null && this.settingsTarget == this.popModule && this.soloSetting == null;
            float sideTarget = sidePanel ? 1.0F : 0.0F;
            float sideOpen = this.ease("layout:side", sideTarget, 10.0F);
            float sideW = 246.0F * sideOpen;
            this.unit = Math.min(baseUnit, (sw - 16.0F) / Math.max(layoutWidth, 800.0F + sideW)) * pop;
            this.ox = Math.min((sw - (800.0F + sideW) * this.unit) * 0.5F, sw - 8.0F - Math.max(layoutWidth, 800.0F + sideW) * this.unit);
            this.oy = (sh - 504.0F * this.unit) * 0.5F;
            this.mouseX = this.closing ? -10000.0F : this.rawMouseX;
            this.mouseY = this.closing ? -10000.0F : this.rawMouseY;
            this.updatePreviewSpin();
            if (panelNow && !this.closing) {
               if (this.displayed != this.active) {
                  this.displayed = this.active;
                  this.scrollTarget = this.categoryScroll.getOrDefault(this.active, 0.0F);
                  this.scroll = this.scrollTarget;
                  this.scrollAnim.resetSmooth(this.scrollTarget);
                  this.restartPage();
               }

               this.content = this.ease("page:content", 1.0F, 11.0F);
            } else if (!this.closing && this.displayed != this.active) {
               this.content = this.smooth(this.contentAnim, 0.0F, 10.0F);
               if (this.content <= 0.03F) {
                  this.displayed = this.active;
                  this.scrollTarget = this.categoryScroll.getOrDefault(this.active, 0.0F);
                  this.scroll = this.scrollTarget;
                  this.scrollAnim.resetSmooth(this.scrollTarget);
                  this.entranceStarted = System.nanoTime();
               }
            } else if (!this.closing) {
               this.content = this.smooth(this.contentAnim, 1.0F, 10.0F);
            }

            if (!this.closing && !this.renderedSearch.equals(this.search)) {
               this.renderedSearch = this.search;
               this.scrollTarget = 0.0F;
               this.scroll = 0.0F;
               this.maxScroll = 0.0F;
               this.scrollAnim.resetSmooth(0.0F);
               this.settingsTarget = null;
               this.soloSetting = null;
               this.focusedModule = null;
               this.focusedWidth = 0.0F;
               this.focusAnim.resetSmooth(0.0F);
               this.focus = 0.0F;
               this.entranceStarted = System.nanoTime();
            }

            this.regions.clear();
            this.diggerButtons.clear();
            this.cardProgress.clear();
            this.settingVis.clear();
            XmasTheme.frame(
               this.ox, this.oy, 800.0F * this.unit, 504.0F * this.unit, this.unit, this.ox + 64.0F * this.unit * 0.5F, this.oy + 34.0F * this.unit
            );
            if (InterFace.isBlurEnabled() || XmasTheme.mix() > 0.001F || XmasTheme.sweeping()) {
               ScreenBlur.capture();
            }

            float visibility = this.alpha;
            TexturePipeline textures = Client.get().render2D().getTexturePipeline();
            boolean composite = visibility < 0.999F && textures.captureLayerBackground();
            if (composite) {
               this.alpha = 1.0F;
            }

            XmasTheme.inMenu = true;

            try {
               long p0 = Prof.start();
               XmasTheme.background(sw, sh, this.alpha);
               Prof.end("xbg", p0);
               this.drawWindow();
               p0 = Prof.start();
               XmasTheme.wash(this.alpha);
               Prof.end("xwash", p0);
               float blank = this.smooth(this.blankAnim, this.blankView ? 1.0F : 0.0F, 0.9F);
               float guiShow = clamp(1.0F - blank * 2.0F);
               float botShow = clamp(blank * 2.0F - 1.0F);
               if (guiShow > 0.005F) {
                  float full = this.alpha;
                  this.alpha = full * guiShow;

                  try {
                     if (panelNow) {
                        this.drawPanelGui();
                     } else {
                        this.drawSidebar();
                        this.drawContent();
                     }

                     this.drawFocus();
                     this.drawModal();
                     this.drawDropdown();
                     this.drawPopup();
                     this.drawPicker();
                     this.drawAnticheatDialog();
                  } finally {
                     this.alpha = full;
                  }
               }

               long p1 = Prof.start();
               XmasTheme.decorations(this.alpha * guiShow);
               XmasTheme.botDecorations(this.alpha * botShow);
               XmasTheme.line(this.alpha);
               Prof.end("xdeco", p1);
               if (this.blankView) {
                  this.regions.clear();
               }

               if (botShow > 0.005F) {
                  this.drawBlankView(cubicOut(botShow));
                  Draw.flush();
                  DrawBatcher.flushPending();
                  this.drawDropdown();
               }

               DrawBatcher.flushPending();
               this.compositePending = composite;
            } finally {
               XmasTheme.inMenu = false;
               this.alpha = visibility;
               Render2D.endOverlay();
            }
         }
      }
   }

   public void finishOverlay() {
      if (this.compositePending) {
         this.compositePending = false;
         Render2D.beginOverlay();

         try {
            Client.get().render2D().getTexturePipeline().fadeLayer(this.alpha);
         } finally {
            Render2D.endOverlay();
         }
      }
   }

   private void drawWindow() {
      float w = 800.0F * this.unit;
      float h = 504.0F * this.unit;
      WaterMark.drawPill(this.ox, this.oy, w, h, this.unit, this.alpha);
      if (panelNow) {
         Draw.outline(this.ox, this.oy, w, h, this.unit, this.fade(XmasTheme.edge(587202559)), 12.0F * this.unit);
      }
   }

   static boolean panelStyle() {
      Client client = Client.get();
      if (client != null && client.moduleManager() != null) {
         ClickGui gui = client.moduleManager().get(ClickGui.class);
         return true;
      } else {
         return true;
      }
   }

   private float ease(Object key, float target, float speed) {
      float[] value = this.eases.computeIfAbsent(key, k -> new float[]{target});
      if (!this.closing) {
         float step = 1.0F - (float)Math.exp(-this.frameDelta * speed);
         value[0] += (target - value[0]) * step;
         if (Math.abs(target - value[0]) < 8.0E-4F) {
            value[0] = target;
         }
      }

      return value[0];
   }

   private ru.avdeeeeeva.utils.animation.Animation panelAnim(Object key, float start) {
      return this.panelAnim.computeIfAbsent(key, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(start));
   }

   private boolean over(float x, float y, float w, float h) {
      return !this.closing && this.mouseX >= x && this.mouseX <= x + w && this.mouseY >= y && this.mouseY <= y + h;
   }

   public static boolean isGuiPreview(LivingEntityRenderState state) {
      return inGuiEntity || state instanceof PlayerEntityRenderState player && player.id < 0;
   }

   public static boolean xrayExcluded(LivingEntityRenderState state) {
      return isGuiPreview(state) || state.entityType == EntityType.ARMOR_STAND;
   }

   public static boolean isBotPreview(LivingEntityRenderState state) {
      return state instanceof PlayerEntityRenderState player && player.id < 0 && player.id != -2;
   }

   private void restartPage() {
      this.eases.put("page:content", new float[]{0.0F});
      this.eases.put("discord:in", new float[]{0.0F});
      this.entranceStarted = System.nanoTime();
   }

   private float pageRise() {
      float c = this.closing ? 1.0F : clamp(this.content);
      return (1.0F - c) * 10.0F * this.unit;
   }

   private void drawPanelGui() {
      float u = this.unit;
      this.anonMix = this.ease("avatar:anon", DiscordProfile.anonymous() ? 1.0F : 0.0F, 7.0F);
      this.sideShift = 0.0F;
      this.drawRail();
      float x = this.ox + 64.0F * u;
      float w = 736.0F * u;
      boolean special = (this.displayed == Category.COSMETICS || this.displayed == Category.FRIENDS || this.displayed == Category.CONFIGS)
         && this.search.isBlank();
      this.drawHeader(x, this.oy, w);
      SkyGallerySetting sky = this.skyDisplay();
      this.skyStripW = 0.0F;
      if (!this.search.isBlank()) {
         this.discordPage = false;
      }

      float pageOy = this.oy;
      this.oy = pageOy + this.pageRise();
      if (this.discordPage) {
         this.drawDiscordPage(x, w);
         this.oy = pageOy;
         this.drawPanelHint(x);
         this.drawPopover();
      } else if (this.regionDisplay() != null) {
         this.drawRegionDisplay(x, w, this.regionDisplay());
         this.oy = pageOy;
      } else if (this.knifeDisplay() != null) {
         this.drawKnifeDisplay(x, w, this.knifeDisplay());
         this.oy = pageOy;
         this.drawPopover();
      } else if (this.crosshairDisplay() != null) {
         this.drawCrosshairDisplay(x, w, this.crosshairDisplay());
         this.oy = pageOy;
         this.drawPopover();
      } else if (sky != null) {
         this.drawSkyDisplay(x, w, sky);
         this.oy = pageOy;
         this.drawPopover();
      } else if (special) {
         this.drawPanelTitle(x, false);
         this.drawScroll(x, this.oy + (this.displayed == Category.COSMETICS ? 60.0F : 70.0F) * u, w);
         this.oy = pageOy;
         this.drawPanelHint(x);
      } else {
         this.drawPanelTitle(x, true);
         float top = this.oy + 70.0F * u;
         this.drawPanelRows(x, top, w, this.oy + 462.0F * u - top);
         this.oy = pageOy;
         this.drawPanelHint(x);
         this.drawPopover();
      }

      this.oy = pageOy;
      this.drawRailLabel();
   }

   private RegionMapElement regionDisplay() {
      Module module = this.popModule;
      return module instanceof RegionMapElement map && this.settingsTarget == module && this.soloSetting == null && !this.blankView ? map : null;
   }

   private Identifier designTile(int look) {
      int custom = WeaponInspect.get() == null ? 0 : designTileColour();
      String key = look + ":" + custom;
      Identifier id = this.designTiles.get(key);
      if (id != null) {
         return id;
      } else {
         long frame = System.nanoTime() / 16000000L;
         if (frame == this.designTileFrame) {
            return null;
         } else {
            this.designTileFrame = frame;
            int w = 96;
            int h = 40;
            WeaponInspect knifeMod = WeaponInspect.get();
            int tileArgb = knifeMod == null
               ? 0
               : KnifeGpuAccess.tileColour(knifeMod.colour.values.indexOf(knifeMod.colour.get()), knifeMod.customColour.getValue());
            NativeImage image = new NativeImage(w, h, false);

            for (int y = 0; y < h; y++) {
               float v = (y + 0.5F) / h;

               for (int x = 0; x < w; x++) {
                  float uu = (x + 0.5F) / w;
                  image.setColorArgb(x, y, 0xFF000000 | KnifeGpuAccess.tilePattern(look, tileArgb, uu, uu * 9.0F, (v - 0.5F) * 3.75F));
               }
            }

            id = Identifier.of("goobaa", "knife_design_tile/" + Integer.toHexString(key.hashCode()));
            mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "goobaa knife design tile", image));
            this.designTiles.put(key, id);
            return id;
         }
      }
   }

   private static int designTileColour() {
      WeaponInspect knife = WeaponInspect.get();
      if (knife == null) {
         return 0;
      } else {
         int idx = knife.colour.values.indexOf(knife.colour.get());
         return idx == 8 ? knife.customColour.getValue() : (idx >= 9 ? -idx : 0);
      }
   }

   private static String knifeColourName(int index) {
      return index < 8 ? KNIFE_THEME_NAMES[Math.max(0, index)] : new String[]{"Custom", "Chrome", "White", "Black"}[Math.min(3, index - 8)];
   }

   private static int knifeColourRgb(int index, int custom) {
      return index < 8
         ? KNIFE_THEME_COLOURS[Math.max(0, index)]
         : (index == 8 ? custom | 0xFF000000 : new int[]{-3288359, -1184272, -15329766}[Math.min(2, index - 9)]);
   }

   private WeaponInspect knifeDisplay() {
      Module module = this.popModule;
      return module instanceof WeaponInspect knife && this.settingsTarget == module && this.soloSetting == null && !this.blankView ? knife : null;
   }

   private boolean onKnifePage(Module module, Setting<?> setting) {
      return module instanceof WeaponInspect knife && (setting == knife.skin || setting == knife.finish || setting == knife.naturalColours);
   }

   private void knifePicture(String skin, float x, float y, float w, float h, float yaw, float pitch, float fill, float a) {
      if (!(a < 0.05F) && this.overlayContext != null) {
         WeaponInspect knife = WeaponInspect.get();
         if (knife != null) {
            float s = this.scaleFix;
            long look = Objects.hash(
               knife.colour.get(),
               knife.finish.get(),
               knife.naturalColours.getValue(),
               knife.grip.get(),
               knife.knifeModel.get(),
               knife.patternSeed.getValue(),
               knife.customColour.getValue(),
               KnifeGpuAccess.patternKey(),
               System.currentTimeMillis() / 400L
            );
            DrawContext context = this.overlayContext;
            GuiRenderState state = ((DrawContextStateAccessor)context).goobaa$state();
            int x1 = Math.round(x * s);
            int y1 = Math.round(y * s);
            int x2 = Math.round((x + w) * s);
            int y2 = Math.round((y + h) * s);
            Draw.flush();
            DrawBatcher.flushPending();
            state.addSpecialElement(new KnifePreviewRenderer.State(x1, y1, x2, y2, null, skin, yaw, pitch, fill, look));
         }
      }
   }

   private void drawKnifeDisplay(float x, float w, WeaponInspect knife) {
      float u = this.unit;
      this.modalModule = knife;
      this.eases.putIfAbsent("knife:in", new float[]{0.0F});
      float in = this.ease("knife:in", 1.0F, 9.0F);
      float a = clamp(this.innerAlpha() * in);
      float tx = x + 22.0F * u;
      float ty = this.oy + 22.0F * u;
      float back = 18.0F * u;
      boolean overBack = this.over(tx - 4.0F * u, ty - 4.0F * u, 230.0F * u, 30.0F * u);
      float backHover = this.ease("knife:back", overBack ? 1.0F : 0.0F, 16.0F);
      Draw.antialiasedTexture(
         BACK_ICON, tx - 3.0F * backHover * u, ty + 2.0F * u, back, back, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-6514514, -1, backHover), a)
      );
      String title = "Knife Customizer";
      float titleW = Fonts.interSemibold.getWidth(title, 21.0F * u);
      this.text(Fonts.interSemibold, title, tx + back + 10.0F * u, ty, 21.0F * u, ColorUtil.applyOpacity(-1, a));
      this.regions.add(new Menu.Region(tx - 4.0F * u, ty - 4.0F * u, back + 16.0F * u + titleW, 30.0F * u, 0, () -> {
         this.closePopover();
         GuiSounds.expand(false);
      }));
      float left = x + 22.0F * u;
      float width = w - 44.0F * u;
      float top = this.oy + 62.0F * u + (1.0F - in) * 10.0F * u;
      float barH = 40.0F * u;
      float bottom = this.oy + 468.0F * u - barH - 10.0F * u;
      float gap = 12.0F * u;
      float listW = 168.0F * u;
      float themeW = 196.0F * u;
      float midW = width - listW - themeW - gap * 2.0F;
      String picked = knife.skin.get();
      this.panelBox(left, top, listW, bottom - top, a);
      this.text(Fonts.interSemibold, "KNIFE MODEL", left + 12.0F * u, top + 12.0F * u, 11.0F * u, ColorUtil.applyOpacity(-3223598, a));
      List<String> skins = new ArrayList<>();

      for (String s : knife.skin.values) {
         if (!s.equals("None")) {
            skins.add(s);
         }
      }

      float cardY = top + 32.0F * u;
      float cardH = Math.min(44.0F * u, (bottom - cardY - 8.0F * u) / Math.max(1, skins.size()) - 5.0F * u);

      for (String skin : skins) {
         float cx = left + 8.0F * u;
         float cw = listW - 16.0F * u;
         boolean sel = skin.equals(picked);
         boolean hov = this.over(cx, cardY, cw, cardH);
         float sv = this.ease("knife:card:" + skin, sel ? 1.0F : 0.0F, 14.0F);
         float hv = this.ease("knife:cardh:" + skin, hov ? 1.0F : 0.0F, 16.0F);
         this.barFill(cx, cardY, cw, cardH, a, 9.0F * u);
         if (hv > 0.01F) {
            Draw.rect(cx, cardY, cw, cardH, ColorUtil.applyOpacity(218103807, a * hv), 9.0F * u);
         }

         if (sv > 0.01F) {
            Draw.rect(cx, cardY, cw, cardH, ColorUtil.applyOpacity(accent(), a * 0.18F * sv), 9.0F * u);
            Draw.outline(cx, cardY, cw, cardH, 1.4F * u, ColorUtil.applyOpacity(accent(), a * sv), 9.0F * u);
         }

         this.knifePicture(skin, cx + 4.0F * u, cardY + 2.0F * u, 70.0F * u, cardH - 4.0F * u, -20.0F, 8.0F, 0.92F, a);
         float ns = 12.0F * u;
         this.text(
            Fonts.interSemibold,
            skin,
            cx + 78.0F * u,
            cardY + (cardH - Fonts.interSemibold.getHeight(ns)) * 0.5F,
            ns,
            ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-3159078, -1, sv), a)
         );
         this.regions.add(new Menu.Region(cx, cardY, cw, cardH, 0, () -> {
            if (!knife.skin.is(skin)) {
               knife.skin.set(skin);
               GuiSounds.toggle(true);
            }
         }));
         cardY += cardH + 5.0F * u;
      }

      float mx = left + listW + gap;
      this.panelBox(mx, top, midW, bottom - top, a);
      int themeIndex = Math.max(0, Arrays.asList(knife.colour.values.toArray(new String[0])).indexOf(knife.colour.get()));
      String themeName = knife.naturalColours.getValue() ? "Natural" : knifeColourName(themeIndex);
      this.swapText("knife title", picked.equals("None") ? "No knife" : picked, mx + midW * 0.5F, top + 16.0F * u, 22.0F * u, ColorUtil.applyOpacity(-1, a), 1);
      boolean chromeOnly = WeaponInspect.chromeOnly(picked);
      String themeLine = !chromeOnly
         ? themeName + "  ·  " + knife.finish.get()
         : (!knife.naturalColours.getValue() && knife.finish.is("Chrome") ? "Chrome" : "Original look  ·  designs off");
      this.swapText("knife theme", themeLine, mx + midW * 0.5F, top + 44.0F * u, 13.0F * u, ColorUtil.applyOpacity(-6514514, a), 1);
      float px = mx + 10.0F * u;
      float py = top + 66.0F * u;
      float pw = midW - 20.0F * u;
      float ph = bottom - top - 66.0F * u - 34.0F * u;
      boolean overPreview = this.over(px, py, pw, ph);
      if (this.knifeDragging) {
         boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
         if (!held) {
            this.knifeDragging = false;
         } else {
            this.knifeYaw = this.knifeYaw + (float)(this.mouseX - this.knifeDragX) / u * 0.9F;
            this.knifePitch = Math.max(-60.0F, Math.min(60.0F, this.knifePitch + (float)(this.mouseY - this.knifeDragY) / u * 0.6F));
            this.knifeDragX = this.mouseX;
            this.knifeDragY = this.mouseY;
            this.knifeDraggedAt = System.currentTimeMillis();
         }
      } else if (System.currentTimeMillis() - this.knifeDraggedAt > 2500L) {
         this.knifeYaw = this.knifeYaw + this.frameDelta * 14.0F;
      }

      this.knifeViewX = px;
      this.knifeViewY = py;
      this.knifeViewW = pw;
      this.knifeViewH = ph;
      this.knifeZoom = this.knifeZoom + (this.knifeZoomTarget - this.knifeZoom) * (1.0F - (float)Math.exp(-Math.min(0.1F, this.frameDelta) * 10.0F));
      if (Math.abs(this.knifeZoomTarget - this.knifeZoom) < 1.0E-4F) {
         this.knifeZoom = this.knifeZoomTarget;
      }

      this.railPill(px, py, pw, ph, a);
      if (!picked.equals(this.knifeShown)) {
         if (this.knifeShown != null) {
            this.knifePrev = this.knifeShown;
            this.knifeSwitchAt = System.currentTimeMillis();
         }

         this.knifeShown = picked;
      }

      float sw = clamp((float)(System.currentTimeMillis() - this.knifeSwitchAt) / 520.0F);
      if (sw < 0.4F && this.knifePrev != null && !this.knifePrev.equals("None")) {
         float o = sw / 0.4F;
         float out = 1.0F - o * o;
         this.knifePicture(this.knifePrev, px, py, pw, ph, this.knifeYaw + o * 140.0F, this.knifePitch, 0.82F * this.knifeZoom * Math.max(0.05F, out), a);
      } else if (!picked.equals("None")) {
         float i = this.knifePrev == null ? 1.0F : clamp((sw - 0.4F) / 0.6F);
         float c1 = 1.70158F;
         float c3 = c1 + 1.0F;
         float grow = 1.0F + c3 * (float)Math.pow(i - 1.0F, 3.0) + c1 * (float)Math.pow(i - 1.0F, 2.0);
         this.knifePicture(picked, px, py, pw, ph, this.knifeYaw - (1.0F - i) * 160.0F, this.knifePitch, 0.82F * this.knifeZoom * Math.max(0.05F, grow), a);
      }

      this.regions.add(new Menu.Region(px, py, pw, ph, 0, () -> {
         this.knifeDragging = true;
         this.knifeDragX = this.mouseX;
         this.knifeDragY = this.mouseY;
      }));
      String drag = "Drag to rotate  ·  Scroll to zoom";
      float dragW = Fonts.inter_medium.getWidth(drag, 11.0F * u);
      this.text(
         Fonts.inter_medium, drag, mx + (midW - dragW) * 0.5F, bottom - 24.0F * u, 11.0F * u, ColorUtil.applyOpacity(-6514514, a * (overPreview ? 1.0F : 0.7F))
      );
      float rx = mx + midW + gap;
      this.panelBox(rx, top, themeW, bottom - top, a);
      this.text(Fonts.interSemibold, "THEME", rx + 12.0F * u, top + 12.0F * u, 11.0F * u, ColorUtil.applyOpacity(-3223598, a));
      boolean natural = knife.naturalColours.getValue();
      boolean custom = knife.colour.is("Custom");
      int current = natural ? -6643544 : knifeColourRgb(themeIndex, knife.customColour.getValue());
      float colX = rx + 12.0F * u;
      float colW = themeW - 24.0F * u;
      float ty2 = top + 30.0F * u;
      this.text(Fonts.inter_medium, "Design", colX, ty2, 10.5F * u, ColorUtil.applyOpacity(-6514514, a));
      if (chromeOnly) {
         String only = "Chrome only on this knife";
         float os = 9.5F * u;
         this.text(Fonts.inter_medium, only, colX + colW - Fonts.inter_medium.getWidth(only, os), ty2 + 1.0F * u, os, ColorUtil.applyOpacity(accent(), a));
      }

      ty2 += 14.0F * u;
      List<String> designs = knife.finish.values;
      float dW = (colW - 6.0F * u) * 0.5F;
      float dH = 34.0F * u;

      for (int i = 0; i < designs.size(); i++) {
         String design = designs.get(i);
         float cxx = colX + i % 2 * (dW + 6.0F * u);
         float cy = ty2 + i / 2 * (dH + 6.0F * u);
         boolean chromeTile = design.equals("Chrome");
         boolean off = chromeOnly && !chromeTile;
         float ta = off ? a * 0.25F : a;
         boolean selx = !natural && knife.finish.is(design) && !off;
         boolean hovx = !off && this.over(cxx, cy, dW, dH);
         float svx = this.ease("knife:design:" + i, selx ? 1.0F : 0.0F, 14.0F);
         float hvx = this.ease("knife:designh:" + i, hovx ? 1.0F : 0.0F, 16.0F);
         int colourIdx = Math.max(0, Math.min(7, themeIndex));
         boolean chrome = design.equals("Chrome");
         boolean original = design.equals("Original");
         Identifier tileTex = !chrome && !original ? this.designTile(32 + i * 8 + colourIdx) : null;
         if (!chrome && !original) {
            if (tileTex != null) {
               Draw.texture(tileTex, cxx, cy, dW, dH * 0.64F, 0.0F, 0.0F, 1.0F, 1.0F, ColorUtil.applyOpacity(-1, ta), 1.0F, 8.0F * u);
            } else {
               Draw.rect(cxx, cy, dW, dH * 0.64F, ColorUtil.applyOpacity(current, ta), 8.0F * u);
            }
         } else {
            int[] g = chrome ? new int[]{-723206, -6643026, -1906964, -8616817} : new int[]{-10854552, -14013133, -12828600, -14934494};
            float r = 8.0F * u;
            Draw.gradientRect(
               cxx,
               cy,
               dW,
               dH * 0.64F,
               new int[]{
                  ColorUtil.applyOpacity(g[0], ta), ColorUtil.applyOpacity(g[1], ta), ColorUtil.applyOpacity(g[2], ta), ColorUtil.applyOpacity(g[3], ta)
               },
               r,
               r,
               0.0F,
               0.0F
            );
         }

         this.barFill(cxx, cy + dH * 0.64F, dW, dH * 0.36F, ta, 0.0F);
         float ns = 10.5F * u;
         this.text(
            Fonts.interSemibold,
            design,
            cxx + (dW - Fonts.interSemibold.getWidth(design, ns)) * 0.5F,
            cy + dH * 0.64F + (dH * 0.36F - Fonts.interSemibold.getHeight(ns)) * 0.5F,
            ns,
            ColorUtil.applyOpacity(-1, ta)
         );
         Draw.outline(
            cxx,
            cy,
            dW,
            dH,
            (1.0F + 0.6F * svx) * u,
            ColorUtil.applyOpacity(ColorUtil.interpolateColor2(587202559, accent(), Math.max(svx, hvx * 0.5F)), ta),
            8.0F * u
         );
         if (!off) {
            this.regions.add(new Menu.Region(cxx, cy, dW, dH, 0, () -> {
               knife.naturalColours.set(false);
               knife.finish.set(design);
               GuiSounds.toggle(true);
            }));
         }
      }

      ty2 += (designs.size() + 1) / 2 * (dH + 6.0F * u) + 4.0F * u;
      this.text(Fonts.inter_medium, chromeOnly ? "Colour  ·  off on this knife" : "Colour", colX, ty2, 10.5F * u, ColorUtil.applyOpacity(-6514514, a));
      ty2 += 14.0F * u;
      int pickedRgb = knifeColourRgb(Math.max(0, themeIndex), knife.customColour.getValue());
      float[] hsb = Color.RGBtoHSB(pickedRgb >> 16 & 0xFF, pickedRgb >> 8 & 0xFF, pickedRgb & 0xFF, null);
      float hue = this.knifeHue >= 0.0F ? this.knifeHue : hsb[0];
      float lightness = this.knifeLight >= 0.0F
         ? this.knifeLight
         : (hsb[1] > 0.95F ? clamp((hsb[2] - 0.15F) / 0.85F) * 0.5F : 0.5F + clamp((1.0F - hsb[1]) / 0.7F) * 0.5F);
      float cbH = 16.0F * u;
      float lightH = 8.0F * u;
      float barW = colW;
      float hueY = ty2;
      float lightY = ty2 + cbH + 8.0F * u;

      for (int k = 0; k < 6; k++) {
         float sx = colX + barW * k / 6.0F;
         float segW = barW / 6.0F;
         int c0 = Color.HSBtoRGB(k / 6.0F, 1.0F, 1.0F) | 0xFF000000;
         int c1 = Color.HSBtoRGB((k + 1) / 6.0F, 1.0F, 1.0F) | 0xFF000000;
         float rl = k == 0 ? 6.0F * u : 0.0F;
         float rr = k == 5 ? 6.0F * u : 0.0F;
         Draw.gradientRect(
            sx,
            hueY,
            segW + (k < 5 ? 0.5F * u : 0.0F),
            cbH,
            new int[]{ColorUtil.applyOpacity(c0, a), ColorUtil.applyOpacity(c1, a), ColorUtil.applyOpacity(c1, a), ColorUtil.applyOpacity(c0, a)},
            rl,
            rr,
            rr,
            rl
         );
      }

      int darkC = Color.HSBtoRGB(hue, 1.0F, 0.15F) | 0xFF000000;
      int fullC = Color.HSBtoRGB(hue, 1.0F, 1.0F) | 0xFF000000;
      int paleC = Color.HSBtoRGB(hue, 0.3F, 1.0F) | 0xFF000000;
      Draw.gradientRect(
         colX,
         lightY,
         barW * 0.5F + 0.5F * u,
         lightH,
         new int[]{ColorUtil.applyOpacity(darkC, a), ColorUtil.applyOpacity(fullC, a), ColorUtil.applyOpacity(fullC, a), ColorUtil.applyOpacity(darkC, a)},
         6.0F * u,
         0.0F,
         0.0F,
         6.0F * u
      );
      Draw.gradientRect(
         colX + barW * 0.5F,
         lightY,
         barW * 0.5F,
         lightH,
         new int[]{ColorUtil.applyOpacity(fullC, a), ColorUtil.applyOpacity(paleC, a), ColorUtil.applyOpacity(paleC, a), ColorUtil.applyOpacity(fullC, a)},
         0.0F,
         6.0F * u,
         6.0F * u,
         0.0F
      );
      Draw.outline(colX, hueY, barW, cbH, u, ColorUtil.applyOpacity(822083583, a), 6.0F * u);
      Draw.outline(colX, lightY, barW, lightH, u, ColorUtil.applyOpacity(822083583, a), 5.0F * u);
      boolean live = !natural && (custom || themeIndex < 8);
      float hx = colX + barW * hue;
      float lx = colX + barW * lightness;
      Draw.rect(hx - 7.0F * u, hueY + cbH * 0.5F - 7.0F * u, 14.0F * u, 14.0F * u, ColorUtil.applyOpacity(-1, a * (live ? 1.0F : 0.5F)), 7.0F * u);
      Draw.rect(
         hx - 5.0F * u, hueY + cbH * 0.5F - 5.0F * u, 10.0F * u, 10.0F * u, ColorUtil.applyOpacity(Color.HSBtoRGB(hue, 1.0F, 1.0F) | 0xFF000000, a), 5.0F * u
      );
      Draw.rect(lx - 6.0F * u, lightY + lightH * 0.5F - 6.0F * u, 12.0F * u, 12.0F * u, ColorUtil.applyOpacity(-1, a * (live ? 1.0F : 0.5F)), 6.0F * u);
      Draw.rect(lx - 4.0F * u, lightY + lightH * 0.5F - 4.0F * u, 8.0F * u, 8.0F * u, ColorUtil.applyOpacity(pickedRgb | 0xFF000000, a), 4.0F * u);
      boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
      if (!held) {
         this.knifeBarDrag = 0;
      }

      if (this.knifeBarDrag != 0) {
         float t2 = clamp((this.mouseX - colX) / barW);
         if (this.knifeBarDrag == 1) {
            this.knifeHue = t2;
         } else {
            this.knifeLight = t2;
         }

         float h2 = this.knifeBarDrag == 1 ? t2 : hue;
         float l2 = this.knifeBarDrag == 2 ? t2 : lightness;
         if (this.knifeHue < 0.0F) {
            this.knifeHue = h2;
         }

         if (this.knifeLight < 0.0F) {
            this.knifeLight = l2;
         }

         int rgb = l2 < 0.5F ? Color.HSBtoRGB(h2, 1.0F, 0.15F + 0.85F * (l2 / 0.5F)) : Color.HSBtoRGB(h2, 1.0F - 0.7F * ((l2 - 0.5F) / 0.5F), 1.0F);
         knife.naturalColours.set(false);
         if (!knife.colour.is("Custom")) {
            knife.colour.set("Custom");
         }

         knife.customColour.set(rgb | 0xFF000000);
      } else if (!custom) {
         this.knifeHue = -1.0F;
         this.knifeLight = -1.0F;
      }

      this.regions.add(new Menu.Region(colX, hueY - 3.0F * u, barW, cbH + 6.0F * u, 0, () -> {
         this.knifeBarDrag = 1;
         GuiSounds.sliderGrab();
      }));
      this.regions.add(new Menu.Region(colX, lightY - 5.0F * u, barW, lightH + 10.0F * u, 0, () -> {
         this.knifeBarDrag = 2;
         GuiSounds.sliderGrab();
      }));
      ty2 = lightY + lightH + 12.0F * u;
      float hexW = 84.0F * u;
      float hexH = 20.0F * u;
      float hexY = ty2 - 4.0F * u;
      boolean typing = this.editing != null && this.editing == this.knifeHexEdit;
      this.barFill(colX, hexY, hexW, hexH, a, 6.0F * u);
      Draw.outline(colX, hexY, hexW, hexH, u, ColorUtil.applyOpacity(typing ? accent() : 654311423, a), 6.0F * u);
      Draw.rect(colX + 6.0F * u, hexY + (hexH - 10.0F * u) * 0.5F, 10.0F * u, 10.0F * u, ColorUtil.applyOpacity(pickedRgb | 0xFF000000, a), 3.0F * u);
      float hs = 11.0F * u;
      if (typing) {
         String value = this.knifeHexEdit.getValue();
         this.typingText(
            this.knifeHexEdit,
            value,
            colX + 21.0F * u,
            hexY + (hexH - Fonts.inter_medium.getHeight(hs)) * 0.5F,
            hexW - 26.0F * u,
            hs,
            ColorUtil.applyOpacity(-1, a),
            true
         );
         float caretX = Math.min(hexW - 26.0F * u, Fonts.inter_medium.getWidth(value, hs));
         Draw.rect(colX + 21.0F * u + caretX + u, hexY + (hexH - hs) * 0.5F, Math.max(1.0F, 1.5F * u), hs, ColorUtil.applyOpacity(-1, a), 0.75F * u);
      } else {
         String hexText = natural ? "Natural" : String.format("#%06X", pickedRgb & 16777215);
         this.text(
            Fonts.inter_medium, hexText, colX + 21.0F * u, hexY + (hexH - Fonts.inter_medium.getHeight(hs)) * 0.5F, hs, ColorUtil.applyOpacity(-3223598, a)
         );
      }

      this.regions.add(new Menu.Region(colX, hexY, hexW, hexH, 0, () -> {
         StringSetting edit = new StringSetting("Colour code", String.format("#%06X", pickedRgb & 16777215));
         edit.onAction(() -> {
            String v = edit.getValue().trim().replace("#", "");
            if (v.matches("[0-9a-fA-F]{6}")) {
               knife.naturalColours.set(false);
               if (!knife.colour.is("Custom")) {
                  knife.colour.set("Custom");
               }

               knife.customColour.set(Integer.parseInt(v, 16) | 0xFF000000);
               this.knifeHue = -1.0F;
               this.knifeLight = -1.0F;
            }
         });
         this.knifeHexEdit = edit;
         this.editing = edit;
         GuiSounds.editStart();
      }));
      ty2 += 4.0F * u;
      float nW = 76.0F * u;
      float nH = 20.0F * u;
      float nX = colX + colW - nW;
      float nY = ty2 - 4.0F * u;
      float nv = this.ease("knife:natural", natural ? 1.0F : 0.0F, 14.0F);
      this.barFill(nX, nY, nW, nH, a, nH * 0.5F);
      if (nv > 0.01F) {
         Draw.rect(nX, nY, nW, nH, ColorUtil.applyOpacity(accent(), a * nv * 0.85F), nH * 0.5F);
      }

      String nl = "Natural";
      this.text(
         Fonts.inter_medium,
         nl,
         nX + (nW - Fonts.inter_medium.getWidth(nl, 10.5F * u)) * 0.5F,
         nY + (nH - Fonts.inter_medium.getHeight(10.5F * u)) * 0.5F,
         10.5F * u,
         ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-4672314, -1, nv), a)
      );
      this.regions.add(new Menu.Region(nX, nY, nW, nH, 0, () -> {
         knife.naturalColours.set(!knife.naturalColours.getValue());
         GuiSounds.toggle(knife.naturalColours.getValue());
      }));
      float smY = nY + nH + 7.0F * u;
      boolean smokeOn = knife.smoke.value;
      double smMax = 3.0;
      float smT = smokeOn ? clamp((float)(knife.smokeIntensity.value / smMax)) : 0.0F;
      this.text(Fonts.inter_medium, "Smoke Intensity", colX, smY, 10.5F * u, ColorUtil.applyOpacity(-6514514, a));
      String smVal = smokeOn ? String.format(Locale.ROOT, "%.1fx", knife.smokeIntensity.value) : "Off";
      this.text(
         Fonts.inter_medium,
         smVal,
         colX + colW - Fonts.inter_medium.getWidth(smVal, 10.5F * u),
         smY,
         10.5F * u,
         ColorUtil.applyOpacity(smokeOn ? -1 : -6514514, a)
      );
      float smTrackY = smY + 13.0F * u;
      float smH = 5.0F * u;
      this.barFill(colX, smTrackY, colW, smH, a, smH * 0.5F);
      if (smT > 0.0F) {
         Draw.rect(colX, smTrackY, Math.max(smH, colW * smT), smH, ColorUtil.applyOpacity(accent(), a), smH * 0.5F);
      }

      float knobX = colX + colW * smT;
      Draw.rect(knobX - 6.0F * u, smTrackY + smH * 0.5F - 6.0F * u, 12.0F * u, 12.0F * u, ColorUtil.applyOpacity(-1, a), 6.0F * u);
      if (this.knifeSmokeDrag) {
         if (GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) != 1) {
            this.knifeSmokeDrag = false;
         } else {
            float t3 = clamp((this.mouseX - colX) / colW);
            if (t3 < 0.03F) {
               knife.smoke.set(false);
            } else {
               knife.smoke.set(true);
               knife.smokeIntensity.set(Math.max(0.1, t3 * smMax));
            }
         }
      }

      this.regions.add(new Menu.Region(colX, smTrackY - 6.0F * u, colW, smH + 12.0F * u, 0, () -> {
         this.knifeSmokeDrag = true;
         GuiSounds.sliderGrab();
      }));
      String note = "Applies to blade and handle accents";
      float noteS = 9.5F * u;
      float by = bottom + 10.0F * u;
      this.panelBox(left, by, width, barH, a);
      String summary = (picked.equals("None") ? "No knife" : picked) + "  /  " + themeName;
      this.swapText(
         "knife summary", summary, left + 14.0F * u, by + (barH - Fonts.interSemibold.getHeight(14.0F * u)) * 0.5F, 14.0F * u, ColorUtil.applyOpacity(-1, a), 0
      );
      float bw = 128.0F * u;
      float bh = 28.0F * u;
      float bY = by + (barH - bh) * 0.5F;
      float equipX = left + width - 8.0F * u - bw;
      float inspectX = equipX - 8.0F * u - bw;
      boolean hovI = this.over(inspectX, bY, bw, bh);
      boolean hovE = this.over(equipX, bY, bw, bh);
      float hi = this.ease("knife:btnI", hovI ? 1.0F : 0.0F, 16.0F);
      float he = this.ease("knife:btnE", hovE ? 1.0F : 0.0F, 16.0F);
      this.barFill(inspectX, bY, bw, bh, a, 8.0F * u);
      Draw.outline(inspectX, bY, bw, bh, u, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(822083583, -2130706433, hi), a), 8.0F * u);
      Draw.rect(equipX, bY, bw, bh, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(accent(), -1, 0.12F * he), a), 8.0F * u);
      float bs = 12.0F * u;
      String li = "Preview Inspect";
      String le = knife.isEnabled() ? "Equipped" : "Equip";
      this.text(
         Fonts.interSemibold,
         li,
         inspectX + (bw - Fonts.interSemibold.getWidth(li, bs)) * 0.5F,
         bY + (bh - Fonts.interSemibold.getHeight(bs)) * 0.5F,
         bs,
         ColorUtil.applyOpacity(-1, a)
      );
      this.text(
         Fonts.interSemibold,
         le,
         equipX + (bw - Fonts.interSemibold.getWidth(le, bs)) * 0.5F,
         bY + (bh - Fonts.interSemibold.getHeight(bs)) * 0.5F,
         bs,
         ColorUtil.applyOpacity(-1, a)
      );
      this.regions.add(new Menu.Region(inspectX, bY, bw, bh, 0, () -> {
         if (mc.player != null) {
            if (!knife.isEnabled()) {
               knife.setEnabled(true, false);
            }

            mc.setScreen(null);
            knife.testInspect();
         }

         GuiSounds.toggle(true);
      }));
      this.regions.add(new Menu.Region(equipX, bY, bw, bh, 0, () -> {
         if (!knife.isEnabled()) {
            knife.setEnabled(true, false);
         }

         GuiSounds.toggle(true);
      }));
   }

   private void drawRegionDisplay(float x, float w, RegionMapElement map) {
      float u = this.unit;
      this.modalModule = map;
      this.eases.putIfAbsent("region:in", new float[]{0.0F});
      float in = this.ease("region:in", 1.0F, 9.0F);
      float a = clamp(this.innerAlpha() * in);
      float tx = x + 22.0F * u;
      float ty = this.oy + 22.0F * u;
      float back = 18.0F * u;
      boolean overBack = this.over(tx - 4.0F * u, ty - 4.0F * u, 220.0F * u, 30.0F * u);
      float backHover = this.ease("region:back", overBack ? 1.0F : 0.0F, 16.0F);
      Draw.antialiasedTexture(
         BACK_ICON, tx - 3.0F * backHover * u, ty + 2.0F * u, back, back, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-6514514, -1, backHover), a)
      );
      String title = "Region Map";
      float titleW = Fonts.interSemibold.getWidth(title, 21.0F * u);
      this.text(Fonts.interSemibold, title, tx + back + 10.0F * u, ty, 21.0F * u, ColorUtil.applyOpacity(-1, a));
      this.regions.add(new Menu.Region(tx - 4.0F * u, ty - 4.0F * u, back + 16.0F * u + titleW, 30.0F * u, 0, () -> {
         this.closePopover();
         GuiSounds.expand(false);
      }));
      float on = this.ease("knob:" + System.identityHashCode(map), map.isEnabled() ? 1.0F : 0.0F, 14.0F);
      this.drawPanelSwitch(tx + back + 22.0F * u + titleW, ty + 3.0F * u, 34.0F * u, 20.0F * u, on, (int)(a * 255.0F), () -> map.toggle());
      String sub = "Mini map of server regions round you, with your own colour keys";
      this.text(Fonts.inter_medium, sub, tx, ty + 30.0F * u, 11.0F * u, ColorUtil.applyOpacity(-6514514, a));
      float left = x + 22.0F * u;
      float width = w - 44.0F * u;
      float top = this.oy + 70.0F * u + (1.0F - in) * 10.0F * u;
      float bottom = this.oy + 468.0F * u;
      float gap = 12.0F * u;
      float leftW = width * 0.62F;
      float rightW = width - leftW - gap;
      float cell = 25.0F;
      float leftH = (32.0F + cell * 9.0F + 16.0F + 40.0F) * u;
      float rightH = 38.0F * u + 16.0F * u + 60.0F * u + 8.0F * u;

      for (Setting<?> setting : map.getSettings()) {
         if (setting != map.display && setting != map.keys && setting != map.showKeyEditor && supported(setting)) {
            rightH += this.popRowHeight(setting) * u * this.settingProgress(setting);
         }
      }

      rightH += 10.0F * u;
      float cardH = Math.min(bottom - top, Math.max(leftH, rightH));
      this.pill(left, top, leftW, cardH, u, a);
      this.regionCell = cell;

      try {
         this.drawRegionKeys(left, top + 10.0F * u, leftW, map.keys, a);
      } finally {
         this.regionCell = 0.0F;
      }

      int var521 = 0;

      for (RegionKeysSetting.Key key : map.keys.keys()) {
         var521 += key.regions.size();
      }

      float fy = top + (32.0F + cell * 9.0F + 14.0F) * u;
      Draw.rect(left + 12.0F * u, fy - 6.0F * u, leftW - 24.0F * u, u, ColorUtil.applyOpacity(352321535, a), 0.0F);
      String stats = map.keys.keys().size() + " keys  ·  " + var521 + " / 81 regions coloured";
      this.text(Fonts.inter_medium, stats, left + 12.0F * u, fy + 2.0F * u, 11.0F * u, ColorUtil.applyOpacity(-3223598, a));
      String tip = "Left click paints  ·  right click clears";
      float tipW = Fonts.inter_medium.getWidth(tip, 10.5F * u);
      this.text(Fonts.inter_medium, tip, left + leftW - 12.0F * u - tipW, fy + 2.5F * u, 10.5F * u, ColorUtil.applyOpacity(-6514514, a));
      float veil = this.ease("region:veil", map.advancedMap.getValue() ? 0.0F : 1.0F, 8.0F);
      if (veil > 0.01F) {
         float va = a * veil * veil * (3.0F - 2.0F * veil);
         Draw.rect(left, top, leftW, cardH, ColorUtil.applyOpacity(-234025713, va), 11.0F * u);
         Draw.rect(left, top, leftW, cardH, ColorUtil.applyOpacity(184549375, va), 11.0F * u);
         Draw.outline(left, top, leftW, cardH, u, ColorUtil.applyOpacity(XmasTheme.edge(318767103), va), 11.0F * u);
         float lift = (1.0F - veil) * 14.0F * u;
         String msg = "Your own colour keys";
         String msg2 = "Turn on Advanced Map to paint regions with them";
         float mw = Fonts.interSemibold.getWidth(msg, 15.0F * u);
         float mw2 = Fonts.inter_medium.getWidth(msg2, 11.0F * u);
         float cy = top + cardH * 0.5F - 30.0F * u - lift;
         this.text(Fonts.interSemibold, msg, left + (leftW - mw) * 0.5F, cy, 15.0F * u, ColorUtil.applyOpacity(-1, va));
         this.text(Fonts.inter_medium, msg2, left + (leftW - mw2) * 0.5F, cy + 22.0F * u, 11.0F * u, ColorUtil.applyOpacity(-6514514, va));
         float bw = 150.0F * u;
         float bh = 28.0F * u;
         float bx = left + (leftW - bw) * 0.5F;
         float by = cy + 46.0F * u;
         boolean hov = this.over(bx, by, bw, bh);
         float hv = this.ease("region:adv", hov ? 1.0F : 0.0F, 14.0F);
         Draw.rect(bx, by, bw, bh, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(accent(), -1, 0.12F * hv), va), bh * 0.5F);
         String bl = "Turn on Advanced Map";
         this.text(
            Fonts.interSemibold,
            bl,
            bx + (bw - Fonts.interSemibold.getWidth(bl, 11.5F * u)) * 0.5F,
            by + (bh - Fonts.interSemibold.getHeight(11.5F * u)) * 0.5F,
            11.5F * u,
            ColorUtil.applyOpacity(-1, va)
         );
         if (veil > 0.5F) {
            this.regions.removeIf(r -> r.x >= left && r.x < left + leftW && r.y >= top && r.y < top + cardH);
            this.regions.add(new Menu.Region(bx, by, bw, bh, 0, () -> {
               map.advancedMap.set(true);
               GuiSounds.toggle(true);
            }));
         }
      }

      float rx = left + leftW + gap;
      this.pill(rx, top, rightW, cardH, u, a);
      float px = rx + 14.0F * u;
      float pw = rightW - 28.0F * u;
      float py = top + 14.0F * u;
      this.text(Fonts.interSemibold, "Settings", px, py, 13.0F * u, ColorUtil.applyOpacity(-1, a));
      py += 24.0F * u;
      this.text(Fonts.inter_medium, "Show on the map", px, py, 11.0F * u, ColorUtil.applyOpacity(-6514514, a));
      py += 16.0F * u;
      List<BooleanSetting> parts = new ArrayList<>(map.display.getValues());
      float chipW = (pw - 6.0F * u) * 0.5F;
      float chipH = 24.0F * u;

      for (int i = 0; i < parts.size(); i++) {
         BooleanSetting part = parts.get(i);
         float cx = px + i % 2 * (chipW + 6.0F * u);
         float cy = py + i / 2 * (chipH + 6.0F * u);
         float pick = this.ease("region:chip:" + i, part.getValue() ? 1.0F : 0.0F, 14.0F);
         boolean hov = this.over(cx, cy, chipW, chipH);
         this.barFill(cx, cy, chipW, chipH, a, 8.0F * u);
         if (pick > 0.01F) {
            Draw.rect(cx, cy, chipW, chipH, ColorUtil.applyOpacity(accent(), a * pick * 0.85F), 8.0F * u);
         }

         if (hov) {
            Draw.outline(cx, cy, chipW, chipH, u, ColorUtil.applyOpacity(1090519039, a), 8.0F * u);
         }

         String name = part.getName();
         float ns = 11.0F * u;
         this.text(
            Fonts.inter_medium,
            name,
            cx + (chipW - Fonts.inter_medium.getWidth(name, ns)) * 0.5F,
            cy + (chipH - Fonts.inter_medium.getHeight(ns)) * 0.5F,
            ns,
            ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-4672314, -1, pick), a)
         );
         this.regions.add(new Menu.Region(cx, cy, chipW, chipH, 0, () -> {
            part.set(!part.getValue());
            GuiSounds.toggle(part.getValue());
         }));
      }

      py += (parts.size() + 1) / 2 * (chipH + 6.0F * u) + 8.0F * u;

      for (Setting<?> settingx : map.getSettings()) {
         if (settingx != map.display && settingx != map.keys && settingx != map.showKeyEditor && supported(settingx)) {
            float vis = this.settingProgress(settingx);
            if (!(vis <= 0.01F)) {
               float rowH = this.popRowHeight(settingx) * u;
               this.drawPopRow(px, py, pw, rowH, settingx, a * vis, vis);
               py += rowH * vis;
            }
         }
      }
   }

   private CrossHair crosshairDisplay() {
      Module module = this.popModule;
      return module instanceof CrossHair cross && this.settingsTarget == module && this.soloSetting == null && !this.blankView ? cross : null;
   }

   private void drawGameScene(float x, float y, float w, float h, float a, float r) {
      Draw.rect(x, y, w, h, ColorUtil.applyOpacity(-15064528, a), r);
      float span = Math.min(1.0F, h / Math.max(1.0F, w));
      float v0 = 0.5F - span * 0.5F;
      Draw.texture(MC_PANORAMA, x, y, w, h, 0.0F, v0, 1.0F, v0 + span, ColorUtil.applyOpacity(-1, a), 1.0F, r);
      Draw.flush();
      DrawBatcher.flushPending();
   }

   private void drawCrosshairAt(CrossHair cross, boolean custom, float cx, float cy, float scale, float a) {
      if (!custom) {
         float radius = 4.0F * scale;
         float thick = Math.max(1.0F, 1.0F * scale);
         MinecraftClient mcx = MinecraftClient.getInstance();
         float chargeTicks = mcx.player != null ? Math.max(1.0F, mcx.player.getAttackCooldownProgressPerTick()) : 12.5F;
         long cycle = (long)(chargeTicks * 50.0F) + 700L;
         float sinceHit = (float)(System.currentTimeMillis() % cycle) / 50.0F;
         float charge = Math.min(1.0F, sinceHit / chargeTicks);
         float progress = 1.0F - charge;
         Draw.flush();
         DrawBatcher.flushPending();
         RenderUtil.Render2D.roundedCircleProgress(
            this.overlayContext,
            cx,
            cy,
            radius,
            thick,
            progress,
            ColorUtil.applyOpacity(ThemeColor.getHudColor(), a),
            ColorUtil.applyOpacity(ColorUtil.getColor(0), a),
            ColorUtil.applyOpacity(ColorUtil.getColor(0), a)
         );
      } else {
         int[] cells = cross.design.cells();
         int n = cross.design.size;
         float p = cross.pixelSize.getValue() * scale;
         int half = n / 2;

         for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
               int c = cells[j * n + i];
               if (c >>> 24 != 0) {
                  Draw.rect(cx + (i - half) * p - p / 2.0F, cy + (j - half) * p - p / 2.0F, p, p, ColorUtil.applyOpacity(c, a * ((c >>> 24) / 255.0F)));
               }
            }
         }
      }
   }

   private void drawCrosshairDisplay(float x, float w, CrossHair cross) {
      float u = this.unit;
      this.eases.putIfAbsent("cross:in", new float[]{0.0F});
      float in = this.ease("cross:in", 1.0F, 9.0F);
      float a = clamp(this.innerAlpha() * in);
      float tx = x + 22.0F * u;
      float ty = this.oy + 22.0F * u;
      float back = 18.0F * u;
      boolean overBack = this.over(tx - 4.0F * u, ty - 4.0F * u, 200.0F * u, 30.0F * u);
      float backHover = this.ease("cross:back", overBack ? 1.0F : 0.0F, 16.0F);
      Draw.antialiasedTexture(
         BACK_ICON, tx - 3.0F * backHover * u, ty + 2.0F * u, back, back, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-6514514, -1, backHover), a)
      );
      this.text(Fonts.interSemibold, "Crosshair", tx + back + 10.0F * u, ty, 21.0F * u, ColorUtil.applyOpacity(-1, a));
      this.regions
         .add(new Menu.Region(tx - 4.0F * u, ty - 4.0F * u, back + 16.0F * u + Fonts.interSemibold.getWidth("Crosshair", 21.0F * u), 30.0F * u, 0, () -> {
            this.closePopover();
            GuiSounds.expand(false);
         }));
      boolean custom = cross.style.is("Custom");
      float left = x + 22.0F * u;
      float width = w - 44.0F * u;
      float top = this.oy + 64.0F * u + (1.0F - in) * 10.0F * u;
      float gap = 12.0F * u;
      float tileW = (width - gap) * 0.5F;
      float tileH = this.ease("cross:tileh", custom ? 104.0F : 160.0F, 12.0F) * u;
      String[] styles = new String[]{"Main", "Custom"};
      float pickX = this.ease("cross:pick", custom ? 1.0F : 0.0F, 13.0F);

      for (int i = 0; i < 2; i++) {
         float sx = left + i * (tileW + gap);
         boolean hovered = this.over(sx, top, tileW, tileH);
         float hv = this.ease("cross:h" + i, hovered ? 1.0F : 0.0F, 16.0F);
         float r = 11.0F * u;
         this.drawGameScene(sx, top - hv * 2.0F * u, tileW, tileH, a, r);
         Draw.outline(sx, top - hv * 2.0F * u, tileW, tileH, u, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(520093695, -1711276033, hv), a), r);
         this.drawCrosshairAt(cross, i == 1, sx + tileW * 0.5F, top - hv * 2.0F * u + tileH * 0.5F, tileH > 130.0F * u ? 3.0F : 2.5F, a);
         float ls = 12.0F * u;
         Draw.rect(
            sx + 10.0F * u,
            top - hv * 2.0F * u + tileH - 30.0F * u,
            Fonts.interSemibold.getWidth(styles[i], ls) + 18.0F * u,
            20.0F * u,
            ColorUtil.applyOpacity(-1728053248, a),
            10.0F * u
         );
         this.text(
            Fonts.interSemibold,
            styles[i],
            sx + 19.0F * u,
            top - hv * 2.0F * u + tileH - 30.0F * u + (20.0F * u - Fonts.interSemibold.getHeight(ls)) * 0.5F,
            ls,
            ColorUtil.applyOpacity(-1, a)
         );
         String style = styles[i];
         this.regions.add(new Menu.Region(sx, top, tileW, tileH, 0, () -> {
            if (!cross.style.is(style)) {
               cross.style.set(style);
               GuiSounds.toggle(true);
            }
         }));
      }

      float ox2 = left + pickX * (tileW + gap);
      Draw.outline(ox2 - 1.5F * u, top - 1.5F * u, tileW + 3.0F * u, tileH + 3.0F * u, 2.0F * u, ColorUtil.applyOpacity(accent(), a), 12.5F * u);
      float lowTop = top + tileH + 14.0F * u;
      float lowBottom = this.oy + 468.0F * u;
      if (!custom) {
         float ph = lowBottom - lowTop;
         this.drawGameScene(left, lowTop, width, ph, a, 11.0F * u);
         this.drawCrosshairAt(cross, false, left + width * 0.5F, lowTop + ph * 0.5F, 1.0F, a);
         this.sceneLabel("In game  ·  actual size", left, lowTop, a);
      } else {
         float ph = lowBottom - lowTop;
         float cs = (ph - 48.0F * u) / cross.design.size;
         float designW = cs * cross.design.size + 24.0F * u;
         float previewW = width - designW - gap;
         this.pill(left, lowTop, designW, ph, u, a);
         float rowH = this.modalRowHeight(cross.design) * u;
         this.canvasCellOverride = cs;
         this.canvasGridOnly = true;

         try {
            this.drawCanvasRow(left, lowTop + 6.0F * u - 12.0F * u + rowH * 0.5F, designW, cross.design, a);
         } finally {
            this.canvasCellOverride = 0.0F;
            this.canvasGridOnly = false;
         }

         float px2 = left + designW + gap;
         this.drawGameScene(px2, lowTop, previewW, ph, a, 11.0F * u);
         this.drawCrosshairAt(cross, true, px2 + previewW * 0.5F, lowTop + ph * 0.5F, 1.0F, a);
         this.sceneLabel("In game  ·  actual size", px2, lowTop, a);
      }
   }

   private void sceneLabel(String label, float x, float y, float a) {
      float u = this.unit;
      float ls = 11.0F * u;
      float lw = Fonts.inter_medium.getWidth(label, ls) + 16.0F * u;
      Draw.rect(x + 10.0F * u, y + 10.0F * u, lw, 20.0F * u, ColorUtil.applyOpacity(-1728053248, a), 10.0F * u);
      this.text(
         Fonts.inter_medium, label, x + 18.0F * u, y + 10.0F * u + (20.0F * u - Fonts.inter_medium.getHeight(ls)) * 0.5F, ls, ColorUtil.applyOpacity(-1, a)
      );
   }

   private SkyGallerySetting skyDisplay() {
      Module module = this.popModule;
      if (module != null && this.settingsTarget == module && this.soloSetting == null && !this.blankView) {
         for (Setting<?> setting : module.getSettings()) {
            if (setting instanceof SkyGallerySetting gallery && (setting.getVisible() == null || setting.getVisible().get())) {
               return gallery;
            }
         }
      }

      return null;
   }

   private void drawSkyDisplay(float x, float w, SkyGallerySetting gallery) {
      float u = this.unit;
      this.eases.putIfAbsent("sky:in", new float[]{0.0F});
      float in = this.ease("sky:in", 1.0F, 9.0F);
      float a = clamp(this.innerAlpha() * in);
      List<String> skies = gallery.target.values;
      String selected = gallery.target.getValue();
      float tx = x + 22.0F * u;
      float ty = this.oy + 22.0F * u;
      float back = 18.0F * u;
      boolean overBack = this.over(tx - 4.0F * u, ty - 4.0F * u, 200.0F * u, 30.0F * u);
      float backHover = this.ease("sky:back", overBack ? 1.0F : 0.0F, 16.0F);
      float nudge = -3.0F * backHover * u;
      Draw.antialiasedTexture(BACK_ICON, tx + nudge, ty + 2.0F * u, back, back, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-6514514, -1, backHover), a));
      String title = this.popModule.getBigName();
      this.text(Fonts.interSemibold, title, tx + back + 10.0F * u, ty, 21.0F * u, ColorUtil.applyOpacity(-1, a));
      this.regions.add(new Menu.Region(tx - 4.0F * u, ty - 4.0F * u, back + 16.0F * u + Fonts.interSemibold.getWidth(title, 21.0F * u), 30.0F * u, 0, () -> {
         this.closePopover();
         GuiSounds.expand(false);
      }));
      float left = x + 22.0F * u;
      float width = w - 44.0F * u;
      float top = this.oy + 64.0F * u;
      float bottom = this.oy + 466.0F * u;
      float gap = 10.0F * u;
      int columns = 3;
      float tileW = (width - gap * (columns - 1)) / columns;
      float thumbH = tileW * 9.0F / 16.0F;
      float tileH = thumbH + 22.0F * u;
      int rows = (skies.size() + columns - 1) / columns;
      float total = rows * (tileH + gap) - gap;
      this.skyMaxScroll = Math.max(0.0F, (total - (bottom - top)) / u);
      this.skyScrollTarget = Math.max(0.0F, Math.min(this.skyMaxScroll, this.skyScrollTarget));
      float scroll = this.ease("sky:scroll", this.skyScrollTarget, 12.0F);
      this.skyStripX = left;
      this.skyStripY = top;
      this.skyStripW = width;
      this.skyStripH = bottom - top;
      Scissor.enable(left - 4.0F * u, top - 4.0F * u, width + 8.0F * u, bottom - top + 8.0F * u, 2.0F);
      int first = this.regions.size();
      String hoverNow = null;
      float pickX = -1.0F;
      float pickY = 0.0F;
      float pickLift = 0.0F;
      float pickAlpha = a;

      for (int i = 0; i < skies.size(); i++) {
         String name = skies.get(i);
         int column = i % columns;
         int row = i / columns;
         float sx = left + column * (tileW + gap);
         float baseY = top + row * (tileH + gap) - scroll * u;
         if (!(baseY + tileH < top - 4.0F * u) && !(baseY > bottom + 4.0F * u)) {
            float rise = clamp(in * 1.5F - (row * 0.08F + column * 0.04F));
            rise = rise * rise * (3.0F - 2.0F * rise);
            float sy = baseY + (1.0F - rise) * 12.0F * u;
            boolean hovered = this.over(sx, sy, tileW, tileH) && this.mouseY >= top && this.mouseY <= bottom;
            if (hovered) {
               hoverNow = name;
            }

            boolean picked = name.equals(selected);
            float hv = this.ease("sky:h:" + name, hovered ? 1.0F : 0.0F, 16.0F);
            float lift = hv * 3.0F * u;
            float ta = a * rise;
            float tr = 11.0F * u;
            float py = sy - lift;
            Draw.rect(sx, py, tileW, thumbH, ColorUtil.applyOpacity(-15922412, ta), tr);
            Identifier picture = SkyPreviews.picture(name, hovered);
            if (picture != null) {
               Draw.texture(picture, sx, py, tileW, thumbH, 0.0F, 1.0F, 1.0F, 0.0F, ColorUtil.applyOpacity(-1, ta), 1.0F, tr);
            }

            float use = this.ease("sky:use:" + name, picked ? 1.0F : 0.0F, 12.0F);
            Draw.outline(sx, py, tileW, thumbH, u, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(520093695, -1711276033, hv), ta * (1.0F - use)), tr);
            if (picked) {
               pickX = (sx - left) / u;
               pickY = (baseY - top) / u + scroll;
               pickLift = lift;
               pickAlpha = ta;
            }

            if (use > 0.01F) {
               String chip = "In use";
               float cs = 10.5F * u;
               float cw = Fonts.inter_medium.getWidth(chip, cs) + 14.0F * u;
               float ch = 18.0F * u;
               float cx = sx + tileW - cw - 7.0F * u;
               float cy = py + 7.0F * u - (1.0F - use) * 4.0F * u;
               Draw.rect(cx, cy, cw, ch, ColorUtil.applyOpacity(accent(), ta * use), ch * 0.5F);
               this.text(Fonts.inter_medium, chip, cx + 7.0F * u, cy + (ch - Fonts.inter_medium.getHeight(cs)) * 0.5F, cs, ColorUtil.applyOpacity(-1, ta * use));
            }

            float ns = 12.0F * u;
            this.marquee(
               Fonts.inter_medium,
               name,
               sx + 2.0F * u,
               py + thumbH + 6.0F * u,
               tileW - 4.0F * u,
               ns,
               ColorUtil.applyOpacity(picked ? light() : ColorUtil.interpolateColor2(-3882798, -1, hv), ta)
            );
            this.regions.add(new Menu.Region(sx, py, tileW, tileH, 0, () -> {
               if (!gallery.target.is(name)) {
                  gallery.target.set(name);
                  GuiSounds.toggle(true);
               }
            }));
         }
      }

      if (pickX < 0.0F) {
         int index = skies.indexOf(selected);
         if (index >= 0) {
            pickX = index % columns * (tileW + gap) / u;
            pickY = index / columns * (tileH + gap) / u;
         }
      }

      if (pickX >= 0.0F) {
         float ox2 = this.ease("sky:pick:x", pickX, 13.0F);
         float oy2 = this.ease("sky:pick:y", pickY, 13.0F);
         float ow = 2.0F * u;
         float px2 = left + ox2 * u;
         float py2 = top + (oy2 - scroll) * u - pickLift;
         Draw.outline(px2 - 1.5F * u, py2 - 1.5F * u, tileW + 3.0F * u, thumbH + 3.0F * u, ow, ColorUtil.applyOpacity(accent(), pickAlpha), 12.5F * u);
      }

      this.skyHover = hoverNow;
      this.clipRegions(first, left - 4.0F * u, top - 4.0F * u, width + 8.0F * u, bottom - top + 8.0F * u);
      Scissor.disable();
      if (this.skyMaxScroll > 0.0F) {
         float viewH = bottom - top;
         float barH = Math.max(24.0F * u, viewH * viewH / Math.max(1.0F, total));
         float barY = top + (viewH - barH) * (scroll / this.skyMaxScroll);
         Draw.rect(x + w - 9.0F * u, barY, 3.0F * u, barH, ColorUtil.applyOpacity(1442840575, a), 1.5F * u);
      }

      String hint = "Hover a sky to see it move  ·  click to use it";
      this.text(Fonts.inter_medium, hint, left, this.oy + 478.0F * u, 11.5F * u, ColorUtil.applyOpacity(XmasTheme.muted(-7698791), a));
   }

   private void drawBotsButton(float fieldX, float fieldY, float fieldH) {
      float u = this.unit;
      float icon = 15.0F * u;
      float bx = fieldX - fieldH - 6.0F * u;
      boolean hovered = this.over(bx, fieldY, fieldH, fieldH);
      float hover = this.ease("bots:hover", hovered ? 1.0F : 0.0F, 16.0F);
      this.railPill(bx, fieldY, fieldH, fieldH, this.innerAlpha());
      if (hover > 0.01F) {
         Draw.rect(bx, fieldY, fieldH, fieldH, this.inner(ColorUtil.applyOpacity(-1, 0.07F * hover)), Math.min(11.0F * u, fieldH * 0.5F));
      }

      int ink = this.inner(ColorUtil.interpolateColor2(-6514514, -1, hover));
      float ix = bx + (fieldH - icon) * 0.5F;
      float iy = fieldY + (fieldH - icon) * 0.5F;
      float headY = iy + 4.0F * u;
      float headH = icon - 4.0F * u;
      Draw.rect(ix + icon * 0.5F - 0.75F * u, iy + 1.0F * u, 1.5F * u, 3.0F * u, ink);
      Draw.rect(ix + icon * 0.5F - 1.5F * u, iy, 3.0F * u, 3.0F * u, this.inner(ColorUtil.interpolateColor2(-6514514, accent(), hover)), 1.5F * u);
      Draw.outline(ix, headY, icon, headH, 1.5F * u, ink, 4.0F * u);
      float eye = 2.4F * u;
      float eyeY = headY + headH * 0.5F - eye * 0.5F;
      Draw.rect(ix + icon * 0.32F - eye * 0.5F, eyeY, eye, eye, ink, eye * 0.5F);
      Draw.rect(ix + icon * 0.68F - eye * 0.5F, eyeY, eye, eye, ink, eye * 0.5F);
      this.regions.add(new Menu.Region(bx, fieldY, fieldH, fieldH, 0, () -> {
         this.showBots();
         GuiSounds.expand(true);
      }));
   }

   private void drawDiscordPage(float x, float w) {
      float u = this.unit;
      float a = this.innerAlpha() * this.content;
      this.eases.putIfAbsent("discord:in", new float[]{0.0F});
      float in = this.ease("discord:in", 1.0F, 9.0F);
      float rise = (1.0F - in) * 8.0F * u;
      float left = x + 22.0F * u;
      float width = w - 44.0F * u;
      this.text(Fonts.interSemibold, "Discord", left, this.oy + 16.0F * u, 21.0F * u, ColorUtil.applyOpacity(-1, clamp(a)));
      this.text(
         Fonts.inter_medium,
         "Your profile and Discord settings",
         left,
         this.oy + 42.0F * u,
         11.5F * u,
         ColorUtil.applyOpacity(XmasTheme.muted(-7698791), clamp(a))
      );
      boolean anonymous = DiscordProfile.anonymous();
      String discordName = DiscordProfile.name(anonymous);
      if (mc.getSession() == null) {
         String connected = "Player";
      } else {
         mc.getSession().getUsername();
      }

      boolean connected = RPC.started;
      float cardA = clamp(a * in);
      float y = this.oy + 70.0F * u + rise;
      float profileH = 92.0F * u;
      this.pill(left, y, width, profileH, u, cardA);
      float pic = 64.0F * u;
      float px = left + 16.0F * u;
      float py = y + (profileH - pic) * 0.5F;
      Draw.outline(px - 3.0F * u, py - 3.0F * u, pic + 6.0F * u, pic + 6.0F * u, 2.0F * u, ColorUtil.applyOpacity(accent(), cardA), pic * 0.5F + 3.0F * u);
      int white = ColorUtil.applyOpacity(-1, cardA);
      this.drawAvatar(px, py, pic, ColorUtil.alpha(white) / 255.0F);
      Draw.flush();
      DrawBatcher.flushPending();
      float bigDot = 16.0F * u;
      float bigReach = (pic * 0.5F + 3.0F * u) * 0.7071F;
      float bdx = px + pic * 0.5F + bigReach - bigDot * 0.5F;
      float bdy = py + pic * 0.5F + bigReach - bigDot * 0.5F;
      Draw.rect(bdx - 3.0F * u, bdy - 3.0F * u, bigDot + 6.0F * u, bigDot + 6.0F * u, ColorUtil.applyOpacity(surface(), cardA), (bigDot + 6.0F * u) * 0.5F);
      Draw.rect(bdx, bdy, bigDot, bigDot, ColorUtil.applyOpacity(connected ? -12856438 : XmasTheme.muted(-7698791), cardA), bigDot * 0.5F);
      float tx = px + pic + 18.0F * u;
      float nameMix = this.anonMix;
      this.text(Fonts.interSemibold, profileTitle(), tx, y + 22.0F * u - nameMix * 4.0F * u, 19.0F * u, ColorUtil.applyOpacity(-1, cardA * (1.0F - nameMix)));
      this.text(Fonts.interSemibold, "Anonymous", tx, y + 22.0F * u + (1.0F - nameMix) * 4.0F * u, 19.0F * u, ColorUtil.applyOpacity(-1, cardA * nameMix));
      this.text(Fonts.inter_medium, anonymous ? "Hidden from the client" : profileRole(), tx, y + 48.0F * u, 12.0F * u, ColorUtil.applyOpacity(-6514514, cardA));
      String status = connected ? "Connected to Discord" : "Not connected";
      float ss = 11.0F * u;
      float sw = Fonts.inter_medium.getWidth(status, ss) + 30.0F * u;
      float sh = 22.0F * u;
      float sx = left + width - 16.0F * u - sw;
      float sy = y + 16.0F * u;
      Draw.rect(sx, sy, sw, sh, ColorUtil.applyOpacity(connected ? 641454986 : 452984831, cardA), sh * 0.5F);
      Draw.rect(
         sx + 10.0F * u,
         sy + (sh - 7.0F * u) * 0.5F,
         7.0F * u,
         7.0F * u,
         ColorUtil.applyOpacity(connected ? -12856438 : XmasTheme.muted(-7698791), cardA),
         3.5F * u
      );
      this.text(
         Fonts.inter_medium,
         status,
         sx + 22.0F * u,
         sy + (sh - Fonts.inter_medium.getHeight(ss)) * 0.5F,
         ss,
         ColorUtil.applyOpacity(connected ? -7343934 : -4935484, cardA)
      );
      y += profileH + 12.0F * u;
      float cellGap = 10.0F * u;
      float cellW = (width - cellGap * 2.0F) / 3.0F;
      float cellH = 62.0F * u;
      String[][] cells = new String[][]{{"Version", "1.0.0"}, {"Source", "Included"}, {"Status", "Offline"}};

      for (int i = 0; i < cells.length; i++) {
         float cx = left + i * (cellW + cellGap);
         float ca = clamp(a * clamp(in * 1.4F - i * 0.12F));
         this.pill(cx, y, cellW, cellH, u, ca);
         this.text(Fonts.inter_medium, cells[i][0], cx + 14.0F * u, y + 13.0F * u, 11.5F * u, ColorUtil.applyOpacity(-6514514, ca));
         this.text(Fonts.interSemibold, cells[i][1], cx + 14.0F * u, y + 32.0F * u, 17.0F * u, ColorUtil.applyOpacity(i == 2 ? light() : -1, ca));
      }

      y += cellH + 12.0F * u;
      DiscordProfile profile = Client.get().moduleManager().get(DiscordProfile.class);
      DiscordPresence presence = Client.get().moduleManager().get(DiscordPresence.class);
      float rowH = 44.0F * u;
      float setA = clamp(a * clamp(in * 1.4F - 0.3F));
      boolean presenceOn = presence != null && presence.isEnabled();
      float colW = width * 0.5F;
      this.pill(left, y, width, rowH * 3.0F, u, setA);

      for (int i = 1; i < 3; i++) {
         Draw.rect(left + 14.0F * u, y + rowH * i, width - 28.0F * u, u, ColorUtil.applyOpacity(318767103, setA));
      }

      Draw.rect(left + colW, y + 10.0F * u, u, rowH * 3.0F - 20.0F * u, ColorUtil.applyOpacity(318767103, setA));
      this.discordRow(left, y, colW, rowH, "Show picture and name", "Off shows Anonymous", profile != null && !anonymous, setA, () -> {
         if (profile != null) {
            profile.username.set(profile.username.is("Anonymous") ? "Real User" : "Anonymous");
            GuiSounds.toggle(!profile.username.is("Anonymous"));
         }
      });
      this.discordRow(left + colW, y, colW, rowH, "Discord presence", "Show Goobaa on your Discord", presenceOn, setA, () -> {
         if (presence != null) {
            presence.toggle();
         }
      });
      if (presence != null) {
         float subA = setA * (presenceOn ? 1.0F : 0.45F);
         this.discordBool(left, y + rowH, colW, rowH, presence.showServer, "Server name, or Playing Minecraft", subA);
         this.discordBool(left + colW, y + rowH, colW, rowH, presence.showTime, "The timer on your profile", subA);
         this.discordBool(left, y + rowH * 2.0F, colW, rowH, presence.showButtons, "Web and Discord buttons", subA);
         this.discordBool(left + colW, y + rowH * 2.0F, colW, rowH, presence.showVersion, "Goobaa version on the picture", subA);
      }
   }

   private static String profileTitle() {
      String name = DiscordProfile.name(false);
      return name != null && name.equalsIgnoreCase("founderofgoobaa") ? "Goobaa" : name;
   }

   private static String profileRole() {
      String name = DiscordProfile.name(false);
      return name != null && !name.isBlank() ? name.toLowerCase(Locale.ROOT) : "Discord account";
   }

   private void discordBool(float x, float y, float w, float h, BooleanSetting setting, String sub, float a) {
      this.discordRow(x, y, w, h, setting.getName(), sub, setting.getValue(), a, () -> {
         setting.set(!setting.getValue());
         GuiSounds.toggle(setting.getValue());
      });
   }

   private void discordRow(float x, float y, float w, float h, String title, String sub, boolean on, float a, Runnable action) {
      float u = this.unit;
      this.text(Fonts.inter_medium, title, x + 16.0F * u, y + 10.0F * u, 13.5F * u, ColorUtil.applyOpacity(-1, a));
      this.text(Fonts.inter_medium, sub, x + 16.0F * u, y + 28.0F * u, 11.5F * u, ColorUtil.applyOpacity(XmasTheme.muted(-7698791), a));
      float knob = this.ease("discord:" + title, on ? 1.0F : 0.0F, 14.0F);
      float sw = 34.0F * u;
      float sh = 20.0F * u;
      this.drawPanelSwitch(x + w - 16.0F * u - sw, y + (h - sh) * 0.5F, sw, sh, knob, (int)(a * 255.0F), action);
      this.regions.add(new Menu.Region(x, y, w - 60.0F * u, h, 0, action));
   }

   private void drawRail() {
      float u = this.unit;
      float rw = 64.0F * u;
      float inset = 7.0F * u;
      int railColor = railTint();
      WaterMark.drawPillTinted(
         this.ox + inset,
         this.oy + inset,
         rw - inset * 2.0F + 2.0F * u,
         504.0F * u - inset * 2.0F,
         u,
         this.innerAlpha(),
         ColorUtil.applyOpacity(railColor, 0.85F),
         10.0F * u,
         false
      );
      Draw.rect(
         this.ox + inset,
         this.oy + inset,
         rw - inset * 2.0F + 2.0F * u,
         504.0F * u - inset * 2.0F,
         ColorUtil.applyOpacity(railColor, 0.85F * this.innerAlpha() * XmasTheme.at(this.ox + rw * 0.5F)),
         10.0F * u
      );
      XmasTheme.barCookie(this.ox + inset, this.oy + inset, rw - inset * 2.0F + 2.0F * u, 504.0F * u - inset * 2.0F, 10.0F * u, this.innerAlpha());
      Draw.outline(
         this.ox + inset, this.oy + inset, rw - inset * 2.0F + 2.0F * u, 504.0F * u - inset * 2.0F, u, this.inner(XmasTheme.edge(268435455)), 10.0F * u
      );
      float logo = 42.0F * u;
      XmasTheme.logo(LOGO_MASK, logo, this.inner(accent()), this.innerAlpha());
      float lineY = this.oy + 61.0F * u;
      float lineW = rw - inset * 2.0F - 14.0F * u;
      float lineX = this.ox + (rw - lineW) * 0.5F;
      Draw.gradientRect(
         lineX,
         lineY,
         lineW * 0.5F,
         u,
         new int[]{this.inner(16777215), this.inner(620756991), this.inner(620756991), this.inner(16777215)},
         0.0F,
         0.0F,
         0.0F,
         0.0F
      );
      Draw.gradientRect(
         lineX + lineW * 0.5F,
         lineY,
         lineW * 0.5F,
         u,
         new int[]{this.inner(620756991), this.inner(16777215), this.inner(16777215), this.inner(620756991)},
         0.0F,
         0.0F,
         0.0F,
         0.0F
      );
      Draw.rect(this.ox + rw * 0.5F - 5.0F * u, lineY, 10.0F * u, u, this.inner(ColorUtil.applyOpacity(accent(), 0.8F)), 0.5F * u);
      this.railHover = null;
      this.avatarHover = false;
      float icon = 34.0F * u;
      float ix = this.ox + (rw - icon) * 0.5F;
      float by = this.oy + 70.0F * u;
      float findY = 70.0F;
      float activeY = -1.0F;

      for (int g = 0; g < RAIL_GROUPS.length; g++) {
         if (g > 0) {
            findY += 17.0F;
         }

         for (Category category : RAIL_GROUPS[g]) {
            if (category == this.active && !this.discordPage) {
               activeY = findY;
            }

            findY += 36.0F;
         }
      }

      float avatarSlot = findY + 12.0F;
      float boxShow = this.ease("rail:box", activeY >= 0.0F ? 1.0F : 0.0F, 13.0F);
      if (activeY >= 0.0F) {
         this.lastActiveY = activeY;
      }

      float barTarget = this.discordPage ? avatarSlot : this.lastActiveY;
      float sy = this.ease("rail:slide", barTarget, 13.0F);
      float boxY = this.ease("rail:boxy", this.lastActiveY, 13.0F);
      if (boxShow > 0.01F) {
         Draw.rect(ix, this.oy + boxY * u, icon, icon, this.inner(ColorUtil.applyOpacity(deep(), boxShow)), 10.0F * u);
      }

      if (this.lastActiveY >= 0.0F) {
         Draw.rect(this.ox + 3.0F * u, this.oy + (sy + 9.0F) * u, 3.0F * u, icon - 18.0F * u, this.inner(accent()), 1.5F * u);
      }

      for (int g = 0; g < RAIL_GROUPS.length; g++) {
         if (g > 0) {
            Draw.rect(ix + 7.0F * u, by + 8.0F * u, icon - 14.0F * u, u, this.inner(536870911));
            by += 17.0F * u;
         }

         for (Category category : RAIL_GROUPS[g]) {
            this.drawRailIcon(category, ix, by, icon);
            by += 36.0F * u;
         }
      }

      float divY = by + 2.0F * u;
      Draw.rect(ix + 7.0F * u, divY, icon - 14.0F * u, u, this.inner(536870911));
      float avatar = 30.0F * u;
      float ax = this.ox + (rw - avatar) * 0.5F;
      float ay = divY + 12.0F * u;
      boolean overAvatar = this.over(ax - 4.0F * u, ay - 4.0F * u, avatar + 8.0F * u, avatar + 8.0F * u);
      float avatarHover = this.ease("avatar:hover", overAvatar ? 1.0F : 0.0F, 16.0F);
      if (overAvatar) {
         this.avatarHover = true;
         this.lastRailLabel = DiscordProfile.name(this.profileShownAnonymous);
         this.lastRailY = ay + avatar * 0.5F;
      }

      float picked = this.ease("avatar:picked", this.discordPage ? 1.0F : 0.0F, 14.0F);
      float ring = 2.5F * u + Math.max(avatarHover, picked) * 0.8F * u;
      Draw.outline(
         ax - ring,
         ay - ring,
         avatar + ring * 2.0F,
         avatar + ring * 2.0F,
         (1.5F + picked * 0.7F) * u,
         this.inner(ColorUtil.applyOpacity(accent(), 0.55F + 0.45F * Math.max(avatarHover, picked))),
         avatar * 0.5F + ring
      );
      this.regions.add(new Menu.Region(ax - 4.0F * u, ay - 4.0F * u, avatar + 8.0F * u, avatar + 8.0F * u, 0, () -> {
         if (!this.discordPage) {
            this.discordPage = true;
            this.search = "";
            this.restartPage();
            this.closePopover();
            this.entranceStarted = System.nanoTime();
            GuiSounds.expand(true);
         }
      }));
      int avatarColor = this.inner(-1);
      float radius = avatar * 0.5F;
      this.drawAvatar(ax, ay, avatar, ColorUtil.alpha(avatarColor) / 255.0F);
      Draw.flush();
      DrawBatcher.flushPending();
      float dot = 10.0F * u;
      float reach = (avatar * 0.5F + ring) * 0.7071F;
      float dx = ax + avatar * 0.5F + reach - dot * 0.5F;
      float dy = ay + avatar * 0.5F + reach - dot * 0.5F;
      Draw.rect(dx - 1.5F * u, dy - 1.5F * u, dot + 3.0F * u, dot + 3.0F * u, this.inner(darkTint(0.45F)), (dot + 3.0F * u) * 0.5F);
      Draw.rect(dx, dy, dot, dot, this.inner(RPC.started ? -12856438 : XmasTheme.muted(-7698791)), dot * 0.5F);
   }

   private void drawRailIcon(Category category, float x, float y, float box) {
      float u = this.unit;
      ru.avdeeeeeva.utils.animation.Animation animation = this.tabAnim
         .computeIfAbsent(category, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(key == this.active ? 1.0F : 0.0F));
      float on = this.animate(animation, category == this.active ? 1.0F : 0.0F, 10.0F, Easings.LINEAR);
      boolean hovered = this.over(x, y, box, box);
      float hover = this.ease("rail:" + category.name(), hovered ? 1.0F : 0.0F, 16.0F);
      if (hovered) {
         this.railHover = category;
         this.railHoverY = y + box * 0.5F;
      }

      if (hover > 0.01F) {
         Draw.rect(x, y, box, box, this.inner(ColorUtil.applyOpacity(-1, 0.07F * hover)), 10.0F * u);
      }

      int iconColor = this.inner(ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(XmasTheme.muted(-7698791), -1777931, hover * 0.8F), light(), on));
      float size = 17.0F * u;
      Font font;
      String glyph;
      if (category == Category.FRIENDS) {
         font = Fonts.friends_icon;
         glyph = "\ue000";
      } else if (category == Category.VISUALS) {
         font = Fonts.visuals_icon;
         glyph = "\ue000";
      } else if (category == Category.CONFIGS) {
         font = Fonts.config_icon;
         glyph = "\ue000";
      } else {
         font = Fonts.menu_icons;
         glyph = glyph(category.getMenuIcon());
      }

      float iconW = font.getWidth(glyph, size);
      font.draw(glyph, x + (box - iconW) * 0.5F, y + (box - size) * 0.5F, size, iconColor);
      this.regions.add(new Menu.Region(x, y, box, box, 0, () -> {
         if (!this.search.isEmpty()) {
            this.search = "";
            this.selectAll = false;
            this.searchFocused = false;
            this.typedValues.remove(this);
            this.typedStarts.remove(this);
         }

         if (this.discordPage) {
            this.discordPage = false;
            this.closePopover();
            this.restartPage();
            GuiSounds.expand(true);
         }

         if (this.active != category) {
            this.categoryScroll.put(this.displayed, this.scrollTarget);
            this.active = category;
            this.closePopover();
            this.focusedModule = null;
            this.focusedWidth = 0.0F;
            this.focusAnim.resetSmooth(0.0F);
            this.focus = 0.0F;
            this.scrollbarDragging = false;
            this.entranceStarted = System.nanoTime();
            GuiSounds.expand(true);
         }
      }));
   }

   private void drawRailLabel() {
      float u = this.unit;
      boolean showing = this.railHover != null || this.avatarHover;
      float show = this.ease("rail:label", showing ? 1.0F : 0.0F, 14.0F);
      if (this.railHover != null) {
         this.lastRailLabel = this.railHover.getName();
         this.lastRailY = this.railHoverY;
      }

      if (this.lastRailLabel != null) {
         if (show <= 0.02F) {
            this.eases.put("rail:labely", new float[]{this.lastRailY / u});
            this.shownRailLabel = this.lastRailLabel;
            this.prevRailLabel = null;
         } else {
            if (!this.lastRailLabel.equals(this.shownRailLabel)) {
               this.prevRailLabel = this.shownRailLabel;
               this.shownRailLabel = this.lastRailLabel;
               this.eases.put("rail:labelswap", new float[]{0.0F});
            }

            float swap = this.ease("rail:labelswap", 1.0F, 14.0F);
            float labelY = this.ease("rail:labely", this.lastRailY / u, 16.0F) * u;
            float size = 12.0F * u;
            float padX = 9.0F * u;
            float wantW = Fonts.inter_medium.getWidth(this.shownRailLabel, size) + padX * 2.0F;
            float boxW = this.ease("rail:labelw", wantW / u, 16.0F) * u;
            float ph = 24.0F * u;
            float px = this.ox + (62.0F + 4.0F * show) * u;
            float py = labelY - ph * 0.5F;
            this.railPill(px, py, boxW, ph, this.innerAlpha() * show);
            Scissor.enable(px, py, boxW, ph, 2.0F);
            float ty = py + (ph - Fonts.inter_medium.getHeight(size)) * 0.5F;
            if (this.prevRailLabel != null && swap < 0.999F) {
               this.text(
                  Fonts.inter_medium, this.prevRailLabel, px + padX, ty - swap * 6.0F * u, size, this.inner(ColorUtil.applyOpacity(-1, show * (1.0F - swap)))
               );
            }

            this.text(
               Fonts.inter_medium, this.shownRailLabel, px + padX, ty + (1.0F - swap) * 6.0F * u, size, this.inner(ColorUtil.applyOpacity(-1, show * swap))
            );
            Scissor.disable();
         }
      }
   }

   private List<Module> panelModules(boolean filtered) {
      List<Module> modules = new ArrayList<>();
      boolean searching = !this.search.isBlank();
      Subcategory only = filtered && !searching ? this.panelSub.get(this.displayed) : null;

      for (Module module : searching ? Client.get().moduleManager().search(this.search) : Client.get().moduleManager().get(this.displayed)) {
         if (!module.isHidden()
            && !(module instanceof DiscordProfile)
            && !(module instanceof DiscordPresence)
            && !(module instanceof AutoAreaDigger)
            && !(module instanceof AreaDig)
            && (searching || this.displayed != Category.DONUT || module.getSubcategory() != Subcategory.ANTICHEAT_OFF || anticheatOff())
            && (only == null || module.getSubcategory() == only)) {
            modules.add(module);
         }
      }

      return modules;
   }

   private static String categoryAbout(Category category) {
      return switch (category) {
         case COMBAT -> "Enhances your PvP experience";
         case RENDER -> "See players, blocks and more through the world";
         case OTHER -> "Handy tools that don't fit anywhere else";
         case DONUT -> "Helps you get rich on the DonutSMP";
         case VISUALS -> "Change how the world looks: skies, light and effects";
         case COSMETICS -> "Skins, hats, wings, pets and emotes for your player";
         case CLIENT -> "Everything that shows on your screen while you play";
         case FRIENDS -> "Players the client will never target or attack";
         case CONFIGS -> "Save, load and share your settings";
      };
   }

   private static String sectionAbout(Subcategory sub) {
      String var1 = sub.name();

      return (String)(switch (var1) {
         case "CRYSTAL_PVP" -> null;
         case "MACE_PVP" -> null;
         case "SWORD_PVP" -> null;
         default -> null;
      });
   }

   private void drawSectionTitle(float x, float y, float w, Subcategory subcategory) {
      float u = this.unit;
      float iconSize = 15.0F * u;
      float textSize = 13.5F * u;
      float rowH = 22.0F * u;
      float iconY = y + (rowH - iconSize) * 0.5F;
      Identifier icon = Identifier.of("client", "textures/combat_icons/" + subcategory.getIcon() + ".png");
      Draw.antialiasedTexture(icon, x + 4.0F * u, iconY, iconSize, iconSize, this.contentFade(accent()));
      float textX = x + 4.0F * u + iconSize + 8.0F * u;
      float titleY = y + (rowH - Fonts.interSemibold.getHeight(textSize)) * 0.5F;
      if (!this.animText(
         Fonts.interSemibold,
         "st:" + subcategory.name(),
         String.valueOf(this.entranceStarted),
         subcategory.getTitle(),
         textX,
         titleY,
         textSize,
         this.contentFade(-1645840)
      )) {
         this.text(Fonts.interSemibold, subcategory.getTitle(), textX, titleY, textSize, this.contentFade(-1645840));
      }
   }

   private void drawPanelTitle(float x, boolean count) {
      float u = this.unit;
      boolean searching = !this.search.isBlank();
      if (searching) {
         this.lastSearchShown = this.search.trim();
      }

      float m = this.ease("title:search", searching ? 1.0F : 0.0F, 13.0F);
      m = m * m * (3.0F - 2.0F * m);
      float size = 21.0F * u;
      float ty = this.oy + 16.0F * u;
      Font font = Fonts.interSemibold;
      float tx = x + 22.0F * u;
      float slide = 7.0F * u;
      float ay = ty + font.getHeight(size) + 5.0F * u;
      String catTitle = this.displayed.getName();
      String catAbout = categoryAbout(this.displayed);
      String searchAbout = "Results for \"" + this.lastSearchShown + "\"";
      int catCount = 0;
      int catOn = 0;
      if (count) {
         List<Module> all = this.panelModulesFor(this.displayed);
         catCount = all.size();

         for (Module module : all) {
            if (module.isEnabled()) {
               catOn++;
            }
         }
      }

      if (m < 0.999F) {
         float a = 1.0F - m;
         float dy = -slide * m;
         this.text(font, catTitle, tx, ty + dy, size, this.contentFade(ColorUtil.applyOpacity(-1, a)));
         if (catAbout != null) {
            this.text(Fonts.inter_medium, catAbout, tx, ay + dy, 11.5F * u, this.contentFade(ColorUtil.applyOpacity(XmasTheme.muted(-7698791), a)));
         }

         if (count) {
            this.drawCountChip(tx + font.getWidth(catTitle, size) + 10.0F * u, ty + dy, size, catOn + "/" + catCount, a);
         }
      }

      if (m > 0.001F) {
         float dyx = slide * (1.0F - m);
         this.text(font, "Search", tx, ty + dyx, size, this.contentFade(ColorUtil.applyOpacity(-1, m)));
         this.text(Fonts.inter_medium, searchAbout, tx, ay + dyx, 11.5F * u, this.contentFade(ColorUtil.applyOpacity(XmasTheme.muted(-7698791), m)));
         if (count) {
            List<Module> found = this.panelModules(false);
            int on = 0;

            for (Module modulex : found) {
               if (modulex.isEnabled()) {
                  on++;
               }
            }

            this.drawCountChip(tx + font.getWidth("Search", size) + 10.0F * u, ty + dyx, size, on + "/" + found.size(), m);
         }
      }
   }

   private List<Module> panelModulesFor(Category category) {
      List<Module> modules = new ArrayList<>();

      for (Module module : Client.get().moduleManager().get(category)) {
         if (!module.isHidden()
            && !(module instanceof DiscordProfile)
            && !(module instanceof DiscordPresence)
            && !(module instanceof AutoAreaDigger)
            && !(module instanceof AreaDig)
            && (category != Category.DONUT || module.getSubcategory() != Subcategory.ANTICHEAT_OFF || anticheatOff())) {
            modules.add(module);
         }
      }

      return modules;
   }

   private void drawCountChip(float cx, float ty, float titleSize, String chip, float alpha) {
      float u = this.unit;
      float cs = 11.5F * u;
      String key = "chip:" + (this.search.isBlank() ? this.displayed.name() : "search") + ":" + Math.round(cx);
      String[] state = this.chipText.computeIfAbsent(key, k -> new String[]{chip, null});
      if (!chip.equals(state[0])) {
         state[1] = state[0];
         state[0] = chip;
         this.eases.put(key + ":swap", new float[]{0.0F});
      }

      float swap = this.ease(key + ":swap", 1.0F, 13.0F);
      float wantW = Fonts.interSemibold.getWidth(chip, cs) + 14.0F * u;
      float cw = this.ease(key + ":w", wantW / u, 16.0F) * u;
      float ch = 20.0F * u;
      float cy = ty + (Fonts.interSemibold.getHeight(titleSize) - ch) * 0.5F;
      Draw.rect(cx, cy, cw, ch, this.contentFade(ColorUtil.applyOpacity(deep(), alpha)), 10.0F * u);
      Scissor.enable(cx, cy, cw, ch, 2.0F);
      float textY = cy + (ch - Fonts.interSemibold.getHeight(cs)) * 0.5F;
      if (state[1] != null && swap < 0.999F) {
         this.text(
            Fonts.interSemibold, state[1], cx + 7.0F * u, textY - swap * 6.0F * u, cs, this.contentFade(ColorUtil.applyOpacity(light(), alpha * (1.0F - swap)))
         );
      }

      this.text(Fonts.interSemibold, chip, cx + 7.0F * u, textY + (1.0F - swap) * 6.0F * u, cs, this.contentFade(ColorUtil.applyOpacity(light(), alpha * swap)));
      Scissor.disable();
   }

   private float drawPanelTabs(float x, float y) {
      float u = this.unit;
      if (!this.search.isBlank()) {
         return this.oy + 70.0F * u;
      } else {
         List<Subcategory> present = new ArrayList<>();

         for (Module module : this.panelModules(false)) {
            Subcategory sub = module.getSubcategory();
            if (sub != null && sub.getTitle() != null && !present.contains(sub)) {
               present.add(sub);
            }
         }

         if (present.size() < 2) {
            this.panelSub.remove(this.displayed);
            return this.oy + 70.0F * u;
         } else {
            Subcategory chosen = this.panelSub.get(this.displayed);
            if (chosen != null && !present.contains(chosen)) {
               this.panelSub.remove(this.displayed);
               chosen = null;
            }

            List<Subcategory> tabs = new ArrayList<>();
            tabs.add(null);
            tabs.addAll(present);
            float cx = x;
            float h = 26.0F * u;
            float size = 13.0F * u;
            float lineX = -1.0F;
            float lineW = 0.0F;

            for (Subcategory sub : tabs) {
               String label = sub == null ? "All" : sub.getTitle();
               float tw = Fonts.inter_medium.getWidth(label, size);
               boolean picked = sub == chosen;
               boolean hovered = this.over(cx - 6.0F * u, y, tw + 12.0F * u, h);
               float pick = this.ease("tab:" + this.displayed.name() + ":" + (sub == null ? "all" : sub.name()), picked ? 1.0F : 0.0F, 14.0F);
               float hv = this.ease("tabh:" + this.displayed.name() + ":" + (sub == null ? "all" : sub.name()), hovered ? 1.0F : 0.0F, 16.0F);
               int color = ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(XmasTheme.muted(-7698791), -2698526, hv), -1, pick);
               this.text(Fonts.inter_medium, label, cx, y + (h - Fonts.inter_medium.getHeight(size)) * 0.5F - 2.0F * u, size, this.contentFade(color));
               if (picked) {
                  lineX = cx - this.ox;
                  lineW = tw;
               }

               this.regions.add(new Menu.Region(cx - 6.0F * u, y, tw + 12.0F * u, h, 0, () -> {
                  if (sub == null) {
                     this.panelSub.remove(this.displayed);
                  } else {
                     this.panelSub.put(this.displayed, sub);
                  }

                  this.scrollTarget = 0.0F;
                  this.closePopover();
                  this.entranceStarted = System.nanoTime();
                  GuiSounds.chip(0, 2);
               }));
               cx += tw + 22.0F * u;
            }

            Draw.rect(x, y + h - 1.0F * u, cx - x - 22.0F * u, u, this.contentFade(352321535));
            if (lineX >= 0.0F) {
               String key = "tabline:" + this.displayed.name();
               float lx = this.ease(key + ":x", lineX / u, 14.0F);
               float lw = this.ease(key + ":w", lineW / u, 14.0F);
               Draw.rect(this.ox + lx * u, y + h - 2.0F * u, lw * u, 2.0F * u, this.contentFade(accent()), u);
            }

            return y + h + 14.0F * u;
         }
      }
   }

   private void drawPanelRows(float x, float y, float w, float h) {
      float u = this.unit;
      List<Module> modules = this.panelModules(false);
      float pad = 22.0F;
      float gap = 10.0F;
      float rowH = 58.0F;
      float headH = 30.0F;
      float colW = (w / u - pad * 2.0F - gap) * 0.5F;
      List<Subcategory> order = new ArrayList<>();
      Map<Subcategory, List<Module>> groups = new HashMap<>();

      for (Module module : modules) {
         Subcategory sub = module.getSubcategory();
         if (!groups.containsKey(sub)) {
            groups.put(sub, new ArrayList<>());
            order.add(sub);
         }

         groups.get(sub).add(module);
      }

      boolean headings = this.search.isBlank() && this.displayed == Category.COMBAT && order.size() > 1;
      if (headings) {
         List<Subcategory> sorted = new ArrayList<>();

         for (Subcategory section : COMBAT_SECTIONS) {
            if (order.contains(section)) {
               sorted.add(section);
            }
         }

         for (Subcategory sectionx : order) {
            if (!sorted.contains(sectionx)) {
               sorted.add(sectionx);
            }
         }

         order = sorted;
      } else {
         order = new ArrayList<>();
         order.add(null);
         groups = new HashMap<>();
         groups.put(null, modules);
      }

      List<Object> items = new ArrayList<>();
      List<float[]> spots = new ArrayList<>();
      float cursor = 0.0F;

      for (int g = 0; g < order.size(); g++) {
         Subcategory sub = order.get(g);
         List<Module> list = groups.get(sub);
         if (headings && sub != null && sub.getIcon() != null) {
            if (g > 0) {
               cursor += 20.0F;
            }

            items.add(sub);
            spots.add(new float[]{pad, cursor, items.size() == 0 ? 0.0F : 1.0F});
            cursor += headH;
         }

         for (int i = 0; i < list.size(); i++) {
            items.add(list.get(i));
            spots.add(new float[]{pad + i % 2 * (colW + gap), cursor + i / 2 * (rowH + gap), 0.0F});
         }

         cursor += (list.size() + 1) / 2 * (rowH + gap);
      }

      float total = Math.max(0.0F, cursor - gap + 4.0F);
      this.maxScroll = Math.max(0.0F, total - h / u);
      if (!Float.isFinite(this.scrollTarget)) {
         this.scrollTarget = 0.0F;
      }

      if (!Float.isFinite(this.scroll)) {
         this.scroll = 0.0F;
      }

      this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
      if (!this.closing) {
         this.scroll = this.scroll + (this.scrollTarget - this.scroll) * (1.0F - (float)Math.exp(-this.frameDelta * 12.0F));
      }

      if (Math.abs(this.scrollTarget - this.scroll) < 0.05F) {
         this.scroll = this.scrollTarget;
      }

      float clipY = y - 4.0F * u;
      float clipH = h + 8.0F * u;
      Scissor.enable(x + 2.0F * u, clipY, w - 4.0F * u, clipH, 2.0F);
      int first = this.regions.size();
      float elapsed = (float)((this.closing ? this.transitionStarted : System.nanoTime()) - this.entranceStarted) / 1.0E9F;
      int shown = 0;
      boolean anchored = false;

      for (int i = 0; i < items.size(); i++) {
         Object item = items.get(i);
         float[] spot = spots.get(i);
         float tx = x + spot[0] * u;
         float ty = y + (spot[1] - this.scroll) * u;
         float itemH = (item instanceof Subcategory ? headH : rowH) * u;
         if (!(ty + itemH < clipY) && !(ty > clipY + clipH)) {
            float t = clamp((elapsed - shown * 0.018F) / 0.38F);
            float reveal = 1.0F - (float)Math.pow(1.0F - t, 5.0);
            shown++;
            this.cardAlpha = reveal;
            float dy = ty + 6.0F * (1.0F - reveal) * u;
            if (item instanceof Subcategory sub) {
               if (spot[2] > 0.5F) {
                  Draw.rect(tx, dy - 11.0F * u, w - pad * 2.0F * u, u, this.contentFade(352321535));
               }

               this.drawSectionTitle(tx - 4.0F * u, dy, w - pad * 2.0F * u + 4.0F * u, sub);
            } else {
               Module module = (Module)item;
               this.drawPanelRow(tx, dy, colW * u, rowH * u, module);
               if (module == this.popModule) {
                  this.anchorX = tx;
                  this.anchorY = Math.max(clipY, Math.min(clipY + clipH - rowH * u, ty));
                  this.anchorW = colW * u;
                  this.anchorH = rowH * u;
                  anchored = true;
               }
            }
         }
      }

      if (!anchored && this.popModule != null && this.anchorX < 0.0F) {
         this.anchorX = x + pad * u;
         this.anchorY = y;
         this.anchorW = colW * u;
         this.anchorH = rowH * u;
      }

      this.cardAlpha = 1.0F;
      this.clipRegions(first, x + 2.0F * u, clipY, w - 4.0F * u, clipH);
      Scissor.disable();
      if (this.maxScroll > 0.0F) {
         float thumb = Math.max(24.0F * u, h * h / Math.max(1.0F, total * u));
         float thumbY = y + (h - thumb) * this.scroll / this.maxScroll;
         Draw.rect(x + w - 9.0F * u, thumbY, 3.0F * u, thumb, this.contentFade(1728053247), 1.5F * u);
         XmasTheme.candyBar(x + w - 9.0F * u, thumbY, 3.0F * u, thumb, this.contentFade(-1) >>> 24);
      }

      if (modules.isEmpty()) {
         this.text(Fonts.inter_medium, "No modules found.", x + 22.0F * u, y + 8.0F * u, 13.0F * u, this.contentFade(-6514514));
      }
   }

   private void drawPanelRow(float x, float y, float w, float h, Module module) {
      float u = this.unit;
      boolean hovered = this.over(x, y, w, h);
      float on = this.ease("knob:" + System.identityHashCode(module), module.isEnabled() ? 1.0F : 0.0F, 14.0F);
      float hover = this.ease("row:" + System.identityHashCode(module), hovered ? 1.0F : 0.0F, 16.0F);
      boolean open = this.popModule == module && this.settingsTarget == module;
      float pick = this.ease("open:" + System.identityHashCode(module), open ? 1.0F : 0.0F, 14.0F);
      float r = 12.0F * u;
      int card = surface();
      Integer customCard = customCard();
      if (customCard != null) {
         WaterMark.drawPillTinted(x, y, w, h, u, clamp(this.innerAlpha() * this.content * this.cardAlpha), customCard, r, true);
         Draw.outline(x, y, w, h, u, this.contentFade(XmasTheme.edge(318767103)), r);
      } else {
         WaterMark.drawPill(x, y, w, h, u, clamp(this.innerAlpha() * this.content * this.cardAlpha));
         XmasTheme.card(x, y, w, h, r, clamp(this.innerAlpha() * this.content * this.cardAlpha));
         Draw.rect(x, y, w, h, this.contentFade(184549375), r);
         Draw.outline(x, y, w, h, u, this.contentFade(XmasTheme.edge(318767103)), r);
      }

      if (hover > 0.01F) {
         Draw.rect(x, y, w, h, this.blend(234881023, hover), r);
      }

      if (pick > 0.01F) {
         Draw.outline(x, y, w, h, 1.2F * u, this.blend(ColorUtil.applyOpacity(accent(), 0.85F), pick), r);
      }

      String name = module.getBigName() == null ? "" : module.getBigName();
      float ns = 14.0F * u;
      float switchW = 34.0F * u;
      float switchH = 20.0F * u;
      float sx = x + w - 14.0F * u - switchW;
      float sy = y + 11.0F * u;
      float right = sx - 8.0F * u;
      int key = module.getKey();
      if (key > 0 && !(module instanceof ClickGui)) {
         String keyLabel = keyName(key);
         if (keyLabel != null && !keyLabel.isEmpty() && keyLabel.length() <= 6) {
            float ks = 10.5F * u;
            float kw = Math.max(20.0F * u, Fonts.inter_medium.getWidth(keyLabel, ks) + 10.0F * u);
            float kh = 20.0F * u;
            float kx = right - kw;
            Draw.rect(kx, sy, kw, kh, this.contentFade(855638016), 6.0F * u);
            this.text(
               Fonts.inter_medium,
               keyLabel,
               kx + (kw - Fonts.inter_medium.getWidth(keyLabel, ks)) * 0.5F,
               sy + (kh - Fonts.inter_medium.getHeight(ks)) * 0.5F,
               ks,
               this.contentFade(-3882798)
            );
            right = kx - 8.0F * u;
         }
      }

      Font font = Fonts.inter_medium;
      float nameY = sy + (switchH - font.getHeight(ns)) * 0.5F;
      if (!this.animText(
         font, "rn:" + System.identityHashCode(module), String.valueOf(this.entranceStarted), name, x + 16.0F * u, nameY, ns, this.contentFade(-1)
      )) {
         this.marquee(font, name, x + 16.0F * u, nameY, Math.max(10.0F * u, right - x - 20.0F * u), ns, this.contentFade(-1));
      }

      this.drawDescription(module, x + 3.0F * u, y, w - 6.0F * u, h);
      Runnable toggle = () -> module.toggle();
      this.regions.add(new Menu.Region(x, y, w, h, 0, toggle));
      this.regions.add(new Menu.Region(x, y, w, h, 1, () -> this.openPopover(module)));
      this.drawPanelSwitch(sx, sy, switchW, switchH, on, this.contentFade(-1) >>> 24, toggle);
   }

   private void drawPanelSwitch(float x, float y, float w, float h, float on, int alpha255, Runnable action) {
      float u = this.unit;
      float a = alpha255 / 255.0F;
      Draw.rect(x, y, w, h, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(trackOff(), accent(), on), a), h * 0.5F);
      float knob = h - 6.0F * u;
      Draw.rect(
         x + 3.0F * u + (w - h) * on,
         y + 3.0F * u,
         knob,
         knob,
         ColorUtil.applyOpacity(ColorUtil.interpolateColor2(XmasTheme.muted(-7435620), -1, on), a),
         knob * 0.5F
      );
      XmasTheme.knobHat(x + 3.0F * u + (w - h) * on, y + 3.0F * u, knob, on, a);
      this.regions.add(new Menu.Region(x - 3.0F * u, y - 4.0F * u, w + 6.0F * u, h + 8.0F * u, 0, action));
   }

   private void drawPanelHint(float x) {
      float u = this.unit;
      int total = 0;

      for (Module module : Client.get().moduleManager().values()) {
         if (!module.isHidden()
            && !(module instanceof DiscordProfile)
            && !(module instanceof DiscordPresence)
            && !(module instanceof AutoAreaDigger)
            && !(module instanceof AreaDig)) {
            total++;
         }
      }

      String[][] parts = new String[][]{{"175", " modules"}, {"Left click", "  on / off"}, {"Right click", "  settings"}};
      float size = 11.5F * u;
      float cx = x + 22.0F * u;
      float cy = this.oy + 478.0F * u;
      int strong = this.contentFade(-2698526);
      int soft = this.contentFade(XmasTheme.muted(-8488304));

      for (int i = 0; i < parts.length; i++) {
         if (i > 0) {
            Draw.rect(cx, cy + 1.0F * u, u, Fonts.inter_medium.getHeight(size) - 1.0F * u, this.contentFade(654311423));
            cx += 12.0F * u;
         }

         this.text(Fonts.inter_medium, parts[i][0], cx, cy, size, strong);
         cx += Fonts.inter_medium.getWidth(parts[i][0], size);
         this.text(Fonts.inter_medium, parts[i][1], cx, cy, size, soft);
         cx += Fonts.inter_medium.getWidth(parts[i][1], size) + 12.0F * u;
      }
   }

   private void openPopover(Module module) {
      if (this.popModule == module && this.settingsTarget == module) {
         this.closePopover();
         GuiSounds.expand(false);
      } else {
         this.settingsTarget = module;
         this.modalModule = module;
         this.popModule = module;
         this.soloSetting = null;
         this.bindSetting = null;
         this.bindOwner = null;
         this.dropdownSetting = null;
         this.popupSetting = null;
         this.listInputFocused = false;
         this.pickerOpen = false;
         this.editing = null;
         this.paneScroll = 0.0F;
         this.paneScrollTarget = 0.0F;
         this.anchorX = -1.0F;
         this.eases.put("pop:in", new float[]{0.0F});
         this.eases.remove("sky:in");
         this.eases.remove("cross:in");
         this.skyScrollTarget = 0.0F;
         this.eases.remove("sky:scroll");
         GuiSounds.expand(true);
      }
   }

   private void closePopover() {
      this.settingsTarget = null;
      this.soloSetting = null;
      this.popModule = null;
      this.dropdownSetting = null;
      this.popupSetting = null;
      this.pickerOpen = false;
      this.editing = null;
      this.bindSetting = null;
      this.bindOwner = null;
   }

   private boolean insidePane(float px, float py) {
      return this.popModule != null && px >= this.popX && px <= this.popX + this.popW && py >= this.popY && py <= this.popY + this.popH;
   }

   private float popRowHeight(Setting<?> setting) {
      if (setting instanceof SliderSetting) {
         return 40.0F;
      } else if (setting instanceof ModeSetting mode && this.segmentsFit(mode)) {
         return 52.0F;
      } else {
         return !(setting instanceof BooleanSetting) && !(setting instanceof BindSetting) ? this.modalRowHeight(setting) + 4.0F : 30.0F;
      }
   }

   private boolean segmentsFit(ModeSetting mode) {
      if (mode.values.size() >= 2 && mode.values.size() <= 4) {
         float size = 12.0F;
         float total = 0.0F;

         for (String option : mode.values) {
            total += Fonts.inter_medium.getWidth(option, size) + 24.0F;
         }

         return total + 6.0F <= 212.0F;
      } else {
         return false;
      }
   }

   private void drawPopover() {
      Module module = this.popModule;
      if (module != null && this.settingsTarget == module && this.soloSetting == null && !this.blankView) {
         float u = this.unit;
         this.modalModule = module;
         List<Setting<?>> settings = new ArrayList<>();

         for (Setting<?> setting : module.getSettings()) {
            if (isSidePanel(setting)) {
               if (!(setting instanceof SkyGallerySetting) && !(module instanceof CrossHair)) {
                  if (setting instanceof AreaPanelSetting) {
                     this.galleryCanvas = setting;
                     this.galleryModule = module;
                  } else {
                     this.sideCanvas = setting;
                     this.sideCanvasModule = module;
                  }
               }
            } else if (supported(setting) && !this.onKnifePage(module, setting)) {
               settings.add(setting);
            }
         }

         String description = module.getDesc() == null ? "" : module.getDesc().trim();
         float pw = 240.0F * u;
         List<String> lines = description.isEmpty() ? List.of() : wrap(description, 11.5F * u, pw - 32.0F * u);
         int descLines = Math.min(3, lines.size());
         float head = 54.0F + descLines * 14.0F + (descLines > 0 ? 12.0F : 0.0F);
         float body = 0.0F;

         for (Setting<?> settingx : settings) {
            body += this.popRowHeight(settingx) * this.settingProgress(settingx);
         }

         if (module instanceof CrossHair crossBody && crossBody.style.is("Custom")) {
            body += 110.0F;
         }

         float ph = 504.0F * u;
         float gap = 6.0F * u;
         float px = this.ox + 800.0F * u + this.sideShift + gap;
         boolean left = false;
         if (px + pw > this.screenW) {
            px = Math.max(0.0F, this.ox - gap - pw);
            left = true;
         }

         float py = this.oy;
         float in = this.ease("pop:in", 1.0F, 11.0F);
         float a = clamp(this.innerAlpha() * in);
         float shift = (1.0F - in) * 18.0F * u * (left ? 1.0F : -1.0F);
         px += shift;
         this.popX = px;
         this.popY = py;
         this.popW = pw;
         this.popH = ph;
         this.sideShift = left ? 0.0F : pw + gap;
         WaterMark.drawPill(px, py, pw, ph, u, a);
         XmasTheme.card(px, py, pw, ph, 12.0F * u, a);
         XmasTheme.panelDecor(px, py, pw, ph, a);
         Draw.outline(px, py, pw, ph, u, ColorUtil.applyOpacity(XmasTheme.edge(587202559), a), 12.0F * u);
         float cx = px + 16.0F * u;
         float cy = py + 16.0F * u;
         float icon = 26.0F * u;
         Draw.rect(cx, cy, icon, icon, ColorUtil.applyOpacity(deep(), a), 8.0F * u);
         Font iconFont = module.getCategory() == Category.VISUALS ? Fonts.visuals_icon : Fonts.menu_icons;
         String iconGlyph = module.getCategory() == Category.VISUALS ? "\ue000" : glyph(module.getCategory().getMenuIcon());
         float gs = 14.0F * u;
         iconFont.draw(iconGlyph, cx + (icon - iconFont.getWidth(iconGlyph, gs)) * 0.5F, cy + (icon - gs) * 0.5F, gs, ColorUtil.applyOpacity(light(), a));
         float on = this.ease("knob:" + System.identityHashCode(module), module.isEnabled() ? 1.0F : 0.0F, 14.0F);
         float popNameY = cy + (icon - Fonts.interSemibold.getHeight(15.0F * u)) * 0.5F;
         if (!this.animText(
            Fonts.interSemibold,
            "pn",
            System.identityHashCode(module) + "",
            module.getBigName(),
            cx + icon + 10.0F * u,
            popNameY,
            15.0F * u,
            ColorUtil.applyOpacity(-1, a)
         )) {
            this.marquee(
               Fonts.interSemibold,
               module.getBigName(),
               cx + icon + 10.0F * u,
               popNameY,
               pw - 32.0F * u - icon - 10.0F * u - 46.0F * u,
               15.0F * u,
               ColorUtil.applyOpacity(-1, a)
            );
         }

         this.drawPanelSwitch(
            px + pw - 16.0F * u - 34.0F * u, cy + (icon - 20.0F * u) * 0.5F, 34.0F * u, 20.0F * u, on, (int)(a * 255.0F), () -> module.toggle()
         );
         float cursor = cy + icon + 10.0F * u;

         for (int i = 0; i < descLines; i++) {
            String line = lines.get(i);
            if (i == 2 && lines.size() > 3) {
               line = line + "...";
            }

            if (!this.animText(
               Fonts.inter_medium, "pd" + i, System.identityHashCode(module) + "", line, cx, cursor, 11.5F * u, ColorUtil.applyOpacity(-6514514, a)
            )) {
               this.text(Fonts.inter_medium, line, cx, cursor, 11.5F * u, ColorUtil.applyOpacity(-6514514, a));
            }

            cursor += 14.0F * u;
         }

         if (descLines > 0) {
            cursor += 12.0F * u;
         }

         float top = cursor;
         float bottom = py + ph - 8.0F * u;
         this.paneMaxScroll = Math.max(0.0F, body - (bottom - cursor) / u);
         this.paneScrollTarget = Math.max(0.0F, Math.min(this.paneMaxScroll, this.paneScrollTarget));
         if (!this.closing) {
            this.paneScroll = this.paneScroll + (this.paneScrollTarget - this.paneScroll) * (1.0F - (float)Math.exp(-this.frameDelta * 12.0F));
         }

         if (Math.abs(this.paneScrollTarget - this.paneScroll) < 0.05F) {
            this.paneScroll = this.paneScrollTarget;
         }

         Scissor.enable(px, cursor, pw, Math.max(1.0F, bottom - cursor), 2.0F);
         int first = this.regions.size();
         float rowY = cursor - this.paneScroll * u;
         float rx = px + 16.0F * u;
         float rw = pw - 32.0F * u;
         int index = 0;

         for (Setting<?> settingx : settings) {
            float vis = this.settingProgress(settingx);
            float rowH = this.popRowHeight(settingx) * u;
            if (vis > 0.01F && rowY + rowH > top - 2.0F * u && rowY < bottom) {
               float stagger = clamp(in * 1.6F - Math.min(index, 10) * 0.05F);
               float ra = a * vis * stagger;
               if (this.paneMaxScroll > 0.0F && vis > 0.01F && rowY + rowH > top - 2.0F * u && rowY < bottom) {
                  float mid = rowY + rowH * 0.5F;
                  float edge = 26.0F * u;
                  float fadeTop = this.paneScroll > 0.5F ? clamp((mid - top) / edge) : 1.0F;
                  float fadeBottom = this.paneScroll < this.paneMaxScroll - 0.5F ? clamp((bottom - mid) / edge) : 1.0F;
                  ra *= fadeTop * fadeBottom;
               }

               this.drawPopRow(rx, rowY, rw, rowH, settingx, ra, vis * stagger);
            }

            if (vis > 0.01F) {
               index++;
            }

            rowY += rowH * vis;
         }

         if (module instanceof CrossHair crossTools && crossTools.style.is("Custom")) {
            this.drawCanvasTools(px + 16.0F * u, rowY + 6.0F * u, pw - 32.0F * u, crossTools.design, a);
         }

         this.clipRegions(first, px, top, pw, Math.max(1.0F, bottom - top));
         Scissor.disable();
         if (this.paneMaxScroll > 0.0F) {
            float viewH = bottom - top;
            float thumb = Math.max(18.0F * u, viewH * viewH / Math.max(1.0F, body * u));
            float thumbY = top + (viewH - thumb) * this.paneScroll / this.paneMaxScroll;
            Draw.rect(px + pw - 6.0F * u, thumbY, 3.0F * u, thumb, ColorUtil.applyOpacity(1728053247, a), 1.5F * u);
            XmasTheme.candyBar(px + pw - 6.0F * u, thumbY, 3.0F * u, thumb, (int)(a * 255.0F));
         }

         this.modalX = px;
         this.modalWidth = pw;
         this.modalY = py;
         this.modalH = ph / u;
         this.modalDrawHeight = ph;
         this.drawCanvasPanel(this.sideCanvas, this.sideCanvasModule, clamp(this.innerAlpha() * this.content));
         this.sideCanvas = null;
         this.sideCanvasModule = null;
         this.drawSkyGallery(this.galleryCanvas, clamp(this.innerAlpha() * this.content));
         this.galleryCanvas = null;
         this.galleryModule = null;
      } else if (this.settingsTarget == null || this.soloSetting != null) {
         this.popModule = null;
      }
   }

   private void drawPopRow(float x, float y, float w, float h, Setting<?> setting, float a, float open) {
      float u = this.unit;
      float size = 12.5F * u;
      int label = ColorUtil.applyOpacity(-1645840, a);
      if (setting instanceof SliderSetting slider) {
         this.popLabel(setting.getName(), x, y + 2.0F * u, size, label);
         String value = format(slider.getValue());
         if (this.dragging == slider) {
            this.swapWords.put("pop slider " + System.identityHashCode(slider), new Menu.SwapWord(value));
            this.text(Fonts.inter_medium, value, x + w - Fonts.inter_medium.getWidth(value, size), y + 2.0F * u, size, ColorUtil.applyOpacity(-6514514, a));
         } else {
            this.swapText("pop slider " + System.identityHashCode(slider), value, x + w, y + 2.0F * u, size, ColorUtil.applyOpacity(-6514514, a), 2);
         }

         float ratio = this.ease("fill:" + System.identityHashCode(slider), ratio(slider), 22.0F);
         float trackY = y + 24.0F * u;
         float knob = 14.0F * u;
         float trackX = x + knob * 0.5F;
         float trackW = w - knob;
         Draw.rect(x, trackY, w, 5.0F * u, ColorUtil.applyOpacity(trackOff(), a), 2.5F * u);
         Draw.rect(x, trackY, knob * 0.5F + trackW * ratio, 5.0F * u, ColorUtil.applyOpacity(accent(), a), 2.5F * u);
         Draw.rect(trackX + trackW * ratio - knob * 0.5F, trackY + 2.5F * u - knob * 0.5F, knob, knob, ColorUtil.applyOpacity(-1, a), knob * 0.5F);
         this.regions.add(new Menu.Region(x, y + 14.0F * u, w, 22.0F * u, 0, () -> {
            this.dragging = slider;
            this.dragTrackX = trackX;
            this.dragTrackW = trackW;
            GuiSounds.sliderGrab();
            this.applySlider(slider, trackX, trackW);
         }));
      } else if (setting instanceof ModeSetting mode && this.segmentsFit(mode)) {
         this.popLabel(setting.getName(), x, y + 2.0F * u, size, label);
         float sy = y + 20.0F * u;
         float sh = 26.0F * u;
         Draw.rect(x, sy, w, sh, ColorUtil.applyOpacity(railTint(), a), 9.0F * u);
         XmasTheme.barCookie(x, sy, w, sh, 9.0F * u, a);
         Draw.outline(x, sy, w, sh, u, ColorUtil.applyOpacity(XmasTheme.edge(352321535), a), 9.0F * u);
         float total = 0.0F;

         for (String option : mode.values) {
            total += Fonts.inter_medium.getWidth(option, 12.0F * u) + 24.0F * u;
         }

         float extra = Math.max(0.0F, (w - 6.0F * u - total) / mode.values.size());
         float ox2 = x + 3.0F * u;

         for (String option : mode.values) {
            float ow = Fonts.inter_medium.getWidth(option, 12.0F * u) + 24.0F * u + extra;
            boolean picked = option.equals(mode.getValue());
            float pick = this.ease("seg:" + System.identityHashCode(mode) + ":" + option, picked ? 1.0F : 0.0F, 16.0F);
            if (pick > 0.01F) {
               Draw.rect(ox2, sy + 3.0F * u, ow, sh - 6.0F * u, ColorUtil.applyOpacity(accent(), a * pick), 7.0F * u);
            }

            Font font = picked ? Fonts.interSemibold : Fonts.inter_medium;
            this.text(
               font,
               option,
               ox2 + (ow - font.getWidth(option, 12.0F * u)) * 0.5F,
               sy + (sh - font.getHeight(12.0F * u)) * 0.5F,
               12.0F * u,
               ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-4672314, -1, pick), a)
            );
            this.regions.add(new Menu.Region(ox2, sy, ow, sh, 0, () -> {
               if (!option.equals(mode.getValue())) {
                  mode.set(option);
                  GuiSounds.chip(mode.getIndex(), mode.values.size());
               }
            }));
            ox2 += ow;
         }
      } else if (setting instanceof BooleanSetting bool) {
         this.popLabel(setting.getName(), x, y + (h - Fonts.inter_medium.getHeight(size)) * 0.5F, size, label);
         float on = this.ease("bool:" + System.identityHashCode(bool), bool.getValue() ? 1.0F : 0.0F, 14.0F);
         this.drawPanelSwitch(x + w - 34.0F * u, y + (h - 20.0F * u) * 0.5F, 34.0F * u, 20.0F * u, on, (int)(a * 255.0F), () -> {
            bool.set(!bool.getValue());
            GuiSounds.toggle(bool.getValue());
         });
      } else if (setting instanceof BindSetting bind) {
         String name = bind == this.modalModule.keybind ? "Key" : setting.getName();
         this.popLabel(name, x, y + (h - Fonts.inter_medium.getHeight(size)) * 0.5F, size, label);
         boolean listening = this.bindSetting == bind;
         String value = listening ? "Press a key" : (bind.getValue() < 0 ? "None" : keyName(bind.getValue()));
         float vs = 11.5F * u;
         float vw = this.ease("pop bind w " + System.identityHashCode(bind), Fonts.inter_medium.getWidth(value, vs) + 18.0F * u, 16.0F);
         float vh = 22.0F * u;
         float vx = x + w - vw;
         float vy = y + (h - vh) * 0.5F;
         float listen = this.ease("pop bind l " + System.identityHashCode(bind), listening ? 1.0F : 0.0F, 14.0F);
         Draw.rect(vx, vy, vw, vh, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(trackOff(), deep(), listen), a), 7.0F * u);
         this.swapText(
            "pop bind " + System.identityHashCode(bind),
            value,
            vx + vw * 0.5F,
            vy + (vh - Fonts.inter_medium.getHeight(vs)) * 0.5F,
            vs,
            ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-2698526, light(), listen), a),
            1
         );
         this.regions.add(new Menu.Region(vx, vy, vw, vh, 0, () -> {
            this.bindSetting = bind;
            this.bindOwner = this.modalModule;
            this.searchFocused = false;
            this.editing = null;
            GuiSounds.bindStart();
         }));
      } else {
         this.drawModalRow(x - 12.0F * u, y + 2.0F * u, w + 24.0F * u, setting, a, open);
      }
   }

   private void drawSidebar() {
      float u = this.unit;
      float logoSize = 70.0F * u;
      float logoWidth = Fonts.gooba_logo.getWidth("\ue000", logoSize);
      Fonts.gooba_logo.draw("\ue000", this.ox + (170.0F * u - logoWidth) * 0.5F, this.oy + 3.0F * u, logoSize, this.inner(accent()));
      this.text(Fonts.inter_medium, "CLIENT", this.ox + 24.0F * u, this.oy + 78.0F * u, 11.0F * u, this.inner(XmasTheme.muted(-10525068)));
      this.drawTab(this.ox + 14.0F * u, this.oy + 93.0F * u, Category.CLIENT);
      this.drawTab(this.ox + 14.0F * u, this.oy + 128.5F * u, Category.FRIENDS);
      this.drawTab(this.ox + 14.0F * u, this.oy + 164.0F * u, Category.CONFIGS);
      this.text(Fonts.inter_medium, "COMMON", this.ox + 24.0F * u, this.oy + 202.0F * u, 11.0F * u, this.inner(XmasTheme.muted(-10525068)));
      this.drawTab(this.ox + 14.0F * u, this.oy + 217.0F * u, Category.COMBAT);
      this.drawTab(this.ox + 14.0F * u, this.oy + 252.5F * u, Category.RENDER);
      this.drawTab(this.ox + 14.0F * u, this.oy + 288.0F * u, Category.OTHER);
      this.text(Fonts.inter_medium, "OTHER", this.ox + 24.0F * u, this.oy + 326.0F * u, 11.0F * u, this.inner(XmasTheme.muted(-10525068)));
      this.drawTab(this.ox + 14.0F * u, this.oy + 341.0F * u, Category.DONUT);
      this.drawTab(this.ox + 14.0F * u, this.oy + 376.5F * u, Category.COSMETICS);
      this.drawTab(this.ox + 14.0F * u, this.oy + 412.0F * u, Category.VISUALS);
      float y = this.oy + 446.0F * u;
      float avatarSize = 38.0F * u;
      boolean wantAnonymous = DiscordProfile.anonymous();
      long nowMs = System.currentTimeMillis();
      if (wantAnonymous != this.profileShownAnonymous && this.profileSwitchAt == 0L) {
         this.profileSwitchAt = nowMs;
      }

      float profileAlpha = 1.0F;
      if (this.profileSwitchAt != 0L) {
         float elapsed = (float)(nowMs - this.profileSwitchAt) / 180.0F;
         if (elapsed >= 1.0F && this.profileShownAnonymous != wantAnonymous) {
            this.profileShownAnonymous = wantAnonymous;
         }

         if (elapsed >= 2.0F) {
            this.profileSwitchAt = 0L;
         } else {
            profileAlpha = elapsed < 1.0F ? 1.0F - elapsed : elapsed - 1.0F;
            profileAlpha = profileAlpha * profileAlpha * (3.0F - 2.0F * profileAlpha);
         }
      }

      int avatarColor = this.inner(-1);
      float avatarRadius = 12.0F * u;
      Client.get()
         .render2D()
         .getTexturePipeline()
         .drawAntialiasedTexture(
            DiscordProfile.picture(false),
            this.ox + 15.0F * u,
            y + 9.0F * u,
            avatarSize,
            avatarSize,
            0.0F,
            0.0F,
            1.0F,
            1.0F,
            new int[]{avatarColor, avatarColor, avatarColor, avatarColor},
            new float[]{avatarRadius, avatarRadius, avatarRadius, avatarRadius},
            1.0F
         );
      String profileName = DiscordProfile.name(this.profileShownAnonymous);
      float nameX = this.ox + 60.0F * u;
      float nameY = y + 12.0F * u;
      float maxW = 98.0F * u;
      float nameSize = 14.0F * u;
      float over = Math.max(0.0F, Fonts.inter_medium.getWidth(profileName, nameSize) - maxW);
      boolean hovered = this.mouseX >= this.ox + 8.0F * u && this.mouseX <= this.ox + 162.0F * u && this.mouseY >= y && this.mouseY <= y + 56.0F * u;
      float target = 0.0F;
      if (hovered && over > 0.0F) {
         this.profileHoverTime = this.profileHoverTime + this.frameDelta;
         float period = 2.4F + over / Math.max(0.001F, u) * 0.022F;
         float phase = Math.max(0.0F, this.profileHoverTime - 0.25F) % period / period;
         float travel = phase < 0.5F ? phase * 2.0F : (1.0F - phase) * 2.0F;
         target = over * travel * travel * (3.0F - 2.0F * travel);
      } else {
         this.profileHoverTime = 0.0F;
      }

      float offset = this.smooth(this.profileScroll, target, 6.0F);
      Scissor.enable(nameX, nameY - nameSize * 0.5F, maxW, nameSize * 2.0F, 2.0F);
      Fonts.inter_medium.draw(profileName, nameX - offset, nameY, nameSize, this.inner(ColorUtil.applyOpacity(-3223598, profileAlpha)));
      Scissor.disable();
      this.text(Fonts.inter_medium, "Test", this.ox + 60.0F * u, y + 32.0F * u, 12.0F * u, this.inner(XmasTheme.muted(-9276551)));
      this.line(this.ox + 170.0F * u, this.oy + 10.0F * u, u, 484.0F * u);
   }

   private void drawTab(float x, float y, Category category) {
      float w = 144.0F * this.unit;
      float h = 30.0F * this.unit;
      ru.avdeeeeeva.utils.animation.Animation animation = this.tabAnim
         .computeIfAbsent(category, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(key == this.active ? 1.0F : 0.0F));
      float on = this.animate(animation, category == this.active ? 1.0F : 0.0F, 10.0F, Easings.LINEAR);
      this.pill(x, y, w, h, this.unit, this.innerAlpha());
      Draw.rect(x, y, w, h, this.inner(ColorUtil.applyOpacity(accent(), 0.1F * on)), 12.0F * this.unit);
      int color = ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), -3223598, on);
      int iconColor = this.inner(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), accent(), on));
      if (category == Category.FRIENDS) {
         Fonts.friends_icon.draw("\ue000", x + 10.0F * this.unit, y + 7.0F * this.unit, 16.0F * this.unit, iconColor);
      } else if (category == Category.VISUALS) {
         Fonts.visuals_icon.draw("\ue000", x + 10.0F * this.unit, y + 7.0F * this.unit, 16.0F * this.unit, iconColor);
      } else if (category == Category.CONFIGS) {
         Fonts.config_icon.draw("\ue000", x + 10.0F * this.unit, y + 7.0F * this.unit, 16.0F * this.unit, iconColor);
      } else {
         Fonts.menu_icons.draw(glyph(category.getMenuIcon()), x + 10.0F * this.unit, y + 7.0F * this.unit, 16.0F * this.unit, iconColor);
      }

      this.text(
         Fonts.inter_medium,
         category.getName(),
         x + 36.0F * this.unit,
         y + (h - Fonts.inter_medium.getHeight(15.0F * this.unit)) * 0.5F,
         15.0F * this.unit,
         this.inner(color)
      );
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         if (this.active != category) {
            this.categoryScroll.put(this.displayed, this.scrollTarget);
            this.active = category;
            this.settingsTarget = null;
            this.soloSetting = null;
            this.focusedModule = null;
            this.focusedWidth = 0.0F;
            this.focusAnim.resetSmooth(0.0F);
            this.focus = 0.0F;
            this.scrollbarDragging = false;
            this.entranceStarted = System.nanoTime();
            GuiSounds.expand(true);
         }
      }));
   }

   private void drawContent() {
      float x = this.ox + 170.0F * this.unit;
      float w = 630.0F * this.unit;
      this.drawHeader(x, this.oy, w);
      this.line(x + 10.0F * this.unit, this.oy + 60.0F * this.unit, w - 20.0F * this.unit, this.unit);
      this.drawScroll(x, this.oy + 74.0F * this.unit, w);
   }

   private void drawHeader(float x, float y, float w) {
      float u = this.unit;
      int muted = this.inner(XmasTheme.muted(-9276551));
      float fieldW = (panelNow ? 200.0F : 288.0F) * u;
      float fieldH = 30.0F * u;
      float fieldX = x + w - 12.0F * u - fieldW;
      float fieldY = y + 18.0F * u;
      if (panelNow) {
         this.railPill(fieldX, fieldY, fieldW, fieldH, this.innerAlpha());
      } else {
         this.pill(fieldX, fieldY, fieldW, fieldH, u, this.innerAlpha());
      }

      Fonts.menu_icons.draw(glyph("search"), fieldX + 10.0F * u, fieldY + 9.0F * u, 13.0F * u, muted);
      float textX = fieldX + 30.0F * u;
      float size = 13.0F * u;
      float textY = fieldY + (fieldH - Fonts.inter_medium.getHeight(size)) * 0.5F;
      Scissor.enable(textX, fieldY, fieldW - 40.0F * u, fieldH, 2.0F);
      if (this.selectAll && this.searchFocused && !this.search.isEmpty()) {
         Draw.rect(textX, textY, Fonts.inter_medium.getWidth(this.search, size), 16.0F * u, this.inner(ColorUtil.applyOpacity(accent(), 0.35F)), 2.0F * u);
      }

      this.typingText(this, this.search, textX, textY, fieldW - 42.0F * u, size, this.inner(-3223598), true);
      if (this.search.isEmpty()) {
         this.text(Fonts.inter_medium, this.searchFocused ? "Search" : "CTRL + F", textX, textY, size, this.inner(XmasTheme.muted(-9276551)));
      }

      if (this.searchFocused) {
         String caretText = this.search.isEmpty() ? "Search" : this.search;
         float caretTarget = Math.min(fieldW - 42.0F * u, Fonts.inter_medium.getWidth(caretText, size));
         float caret = this.smooth(this.caretAnim, caretTarget, 3.2F);
         Draw.rect(textX + caret + u, textY, u, 14.0F * u, this.inner(-3223598));
      }

      Scissor.disable();
      this.regions.add(new Menu.Region(fieldX, fieldY, fieldW, fieldH, 0, this::focusSearch));
      if (panelNow) {
         this.drawBotsButton(fieldX, fieldY, fieldH);
      } else {
         float robotBox = 30.0F * u;
         float robotX = fieldX - robotBox - 1.0F * u;
         float robotY = fieldY + (fieldH - robotBox) * 0.5F;
         boolean overRobot = this.mouseX >= robotX && this.mouseX <= robotX + robotBox && this.mouseY >= robotY && this.mouseY <= robotY + robotBox;
         float robotHover = this.smooth(this.robotIconAnim, overRobot ? 1.0F : 0.0F, 7.0F);
         float robotSize = 24.0F * u;
         Draw.antialiasedTexture(
            ROBOT_ICON,
            robotX + (robotBox - robotSize) * 0.5F,
            robotY + (robotBox - robotSize) * 0.5F,
            robotSize,
            robotSize,
            this.inner(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), accent(), robotHover))
         );
         this.regions.add(new Menu.Region(robotX, robotY, robotBox, robotBox, 0, () -> {
            this.showBots();
            GuiSounds.expand(true);
         }));
      }

      float buttonY = this.oy + 477.0F * u;
      float boxW = 28.0F * u;
      float boxH = 24.0F * u;
      float boxY = buttonY - 4.0F * u;
      float settingsX = x + w - 38.0F * u;
      float resetX = settingsX - boxW - 5.5F * u;
      float warnX = resetX - boxW - 5.5F * u;
      boolean overSettings = this.cornerButton(settingsX, boxY, boxW, boxH);
      boolean overReset = this.cornerButton(resetX, boxY, boxW, boxH);
      boolean overWarn = this.cornerButton(warnX, boxY, boxW, boxH);
      float warnHover = this.smooth(this.warnIconAnim, overWarn ? 1.0F : 0.0F, 7.0F);
      int warnColor = anticheatOff() ? warningRed(0.6F) : ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), accent(), warnHover);
      Draw.antialiasedTexture(WARNING_ICON, warnX + (boxW - 16.0F * u) * 0.5F, buttonY, 16.0F * u, 16.0F * u, this.inner(warnColor));
      this.regions.add(new Menu.Region(warnX, boxY, boxW, boxH, 0, () -> {
         this.anticheatDialogAt = System.currentTimeMillis();
         this.anticheatDialog = true;
         GuiSounds.expand(true);
      }));
      float settingsHover = this.smooth(this.settingsIconAnim, overSettings ? 1.0F : 0.0F, 7.0F);
      float resetHover = this.smooth(this.resetIconAnim, overReset ? 1.0F : 0.0F, 7.0F);
      Fonts.menu_icons
         .draw(
            glyph("client-settings"),
            x + w - 30.0F * u,
            buttonY,
            16.0F * u,
            this.inner(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), accent(), settingsHover))
         );
      Fonts.reset_icon
         .draw(
            "\ue000",
            resetX + (boxW - 16.0F * u) * 0.5F,
            buttonY,
            16.0F * u,
            this.inner(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), accent(), resetHover))
         );
      this.regions.add(new Menu.Region(settingsX, boxY, boxW, boxH, 0, () -> {
         ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
         if (gui != null) {
            if (panelNow) {
               if (this.popModule != gui || this.settingsTarget != gui) {
                  this.openPopover(gui);
               }
            } else {
               this.openSettings(gui, x + w, buttonY);
               this.soloSetting = gui.size;
            }
         }
      }));
      this.regions.add(new Menu.Region(resetX, boxY, boxW, boxH, 0, () -> {
         long clickedAt = System.currentTimeMillis();
         if (clickedAt - this.resetArmedAt < 3000L) {
            Client.get().configManager().resetToDefaults();
            this.resetArmedAt = 0L;
            this.resetDoneAt = clickedAt;
            GuiSounds.chipMulti(false);
         } else {
            this.resetArmedAt = clickedAt;
            GuiSounds.expand(true);
         }
      }));
      long now = System.currentTimeMillis();
      boolean armed = now - this.resetArmedAt < 3000L;
      String label = now - this.resetDoneAt < 2000L
         ? "Everything reset to default"
         : (
            overReset
               ? (armed ? "Click again to reset everything" : "Resets All Settings / Modules")
               : (
                  overSettings
                     ? "Settings"
                     : (overWarn ? (anticheatOff() ? "Anti-Cheat Off: ON" : "Anti-Cheat Off") : (armed ? "Click again to reset everything" : null))
               )
         );
      if (label != null) {
         this.cornerLabel = label;
      }

      float show = this.smooth(this.cornerLabelAnim, label != null ? 1.0F : 0.0F, 5.0F);
      if (show > 0.01F && this.cornerLabel != null) {
         float labelSize = 13.0F * u;
         float padX = 9.0F * u;
         float padY = 5.0F * u;
         float textW = Fonts.inter_medium.getWidth(this.cornerLabel, labelSize);
         float pillW = textW + padX * 2.0F;
         float pillH = Fonts.inter_medium.getHeight(labelSize) + padY * 2.0F;
         float pillX = settingsX + boxW - pillW;
         float pillY = this.oy + 504.0F * u + (6.0F + 3.0F * (1.0F - show)) * u;
         this.pill(pillX, pillY, pillW, pillH, u, clamp(this.alpha * show));
         this.text(Fonts.inter_medium, this.cornerLabel, pillX + padX, pillY + padY, labelSize, ColorUtil.applyOpacity(-3223598, clamp(this.alpha * show)));
      }
   }

   private static Identifier botIcon(int index) {
      if (BOT_ICON_FOUND[index] == null) {
         BOT_ICON_FOUND[index] = mc.getResourceManager().getResource(BOT_ICONS[index]).isPresent();
      }

      return BOT_ICON_FOUND[index] ? BOT_ICONS[index] : ROBOT_ICON;
   }

   private void drawBots(float a) {
      float u = this.unit;
      float left = this.ox + 20.0F * u;
      float right = this.ox + 800.0F * u - 20.0F * u;
      float bottom = this.oy + 504.0F * u - 18.0F * u;
      int accent = accent();
      float rise = 14.0F * u * (1.0F - clamp(a / Math.max(0.001F, this.alpha)));
      float barY = this.oy + 70.0F * u + rise;
      float barH = 44.0F * u;
      float tabGap = 6.0F * u;
      float tabW = (right - left - tabGap * (BOT_NAMES.length - 1)) / BOT_NAMES.length;
      float selX = left;

      for (int i = 0; i < BOT_NAMES.length; i++) {
         int index = i;
         float tx = left + i * (tabW + tabGap);
         boolean selected = i == this.botSelected;
         if (selected) {
            selX = tx;
         }

         boolean over = this.blankView && this.mouseX >= tx && this.mouseX <= tx + tabW && this.mouseY >= barY && this.mouseY <= barY + barH;
         float hover = this.smooth(this.botHoverAnims[i], over ? 1.0F : 0.0F, 7.0F);
         float sel = this.smooth(this.botSelectAnims[i], selected ? 1.0F : 0.0F, 9.0F);
         if (panelNow) {
            WaterMark.drawPillTinted(tx, barY, tabW, barH, u, a, ColorUtil.applyOpacity(railTint(), 0.85F), Math.min(12.0F * u, barH * 0.5F), true);
            Draw.outline(tx, barY, tabW, barH, u, ColorUtil.applyOpacity(XmasTheme.edge(268435455), a), Math.min(12.0F * u, barH * 0.5F));
         } else {
            this.pill(tx, barY, tabW, barH, u, a);
         }

         float xm = XmasTheme.at(tx + tabW * 0.5F);
         if (xm > 0.003F) {
            float tr = Math.min(12.0F * u, barH * 0.5F);
            Draw.rect(tx, barY, tabW, barH, ColorUtil.applyOpacity(railTint(), a * xm), tr);
            XmasTheme.barCookie(tx, barY, tabW, barH, tr, a * xm);
         }

         float tint = 0.1F * sel + 0.04F * hover * (1.0F - sel);
         if (tint > 0.004F) {
            Draw.rect(tx, barY, tabW, barH, ColorUtil.applyOpacity(accent, a * tint), 12.0F * u);
         }

         float icon = 18.0F * u;
         float ns = 12.5F * u;
         String name = BOT_NAMES[i];
         float nw = Fonts.inter_medium.getWidth(name, ns);
         float contentW = icon + 7.0F * u + nw;
         float cx = tx + (tabW - contentW) * 0.5F;
         int idle = ColorUtil.interpolateColor2(XmasTheme.muted(-6513496), -1644822, hover);
         Draw.antialiasedTexture(
            botIcon(i), cx, barY + (barH - icon) * 0.5F, icon, icon, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(idle, accent, sel), a)
         );
         this.text(
            Fonts.inter_medium,
            name,
            cx + icon + 7.0F * u,
            barY + (barH - ns) * 0.5F + 1.0F * u,
            ns,
            ColorUtil.applyOpacity(ColorUtil.interpolateColor2(idle, accent, sel), a)
         );
         if (this.blankView) {
            this.regions.add(new Menu.Region(tx, barY, tabW, barH, 0, () -> {
               if (this.botSelected != index) {
                  this.botPrevious = this.botSelected;
                  this.botSelected = index;
                  this.botSwitchedAt = System.currentTimeMillis();
                  GuiSounds.toggle(true);
               }
            }));
         }
      }

      float lineW = tabW * 0.42F;
      float wantL = selX + (tabW - lineW) * 0.5F;
      float wantR = wantL + lineW;
      if (!this.botBarPlaced) {
         this.botBarX.resetSmooth(wantL);
         this.botBarR.resetSmooth(wantR);
         this.botBarPlaced = true;
      }

      float lx = this.smooth(this.botBarX, wantL, 1.5F);
      float rx = lx + lineW;
      Draw.rect(lx, barY + barH - 3.0F * u, Math.max(2.0F * u, rx - lx), 2.0F * u, ColorUtil.applyOpacity(accent, a), 1.0F * u);
      float cardY = barY + barH + 12.0F * u;
      float cardH = bottom + rise - cardY;
      this.pill(left, cardY, right - left, cardH, u, a);
      float swap = cubicOut(clamp((float)(System.currentTimeMillis() - this.botSwitchedAt) / 260.0F));
      float ca = a * swap;
      float slide = 8.0F * u * (1.0F - swap);
      float picW = (right - left) * 0.42F;
      AutoAreaDigger areaBot = Client.get().moduleManager().get(AutoAreaDigger.class);
      this.drawBotPicture(left + 12.0F * u, cardY + 12.0F * u, picW - 24.0F * u, cardH - 24.0F * u, a, ca, slide);
      Draw.rect(left + picW, cardY + 16.0F * u, 1.0F * u, cardH - 32.0F * u, ColorUtil.applyOpacity(-1, a * 0.06F));
      float sx = left + picW + 20.0F * u;
      float sRight = right - 20.0F * u;
      float icon = 22.0F * u;
      float hy = cardY + 18.0F * u + slide;
      Draw.antialiasedTexture(botIcon(this.botSelected), sx, hy, icon, icon, ColorUtil.applyOpacity(accent, ca));
      float ts = 16.0F * u;
      this.text(Fonts.inter_medium, BOT_NAMES[this.botSelected], sx + icon + 9.0F * u, hy + (icon - ts) * 0.5F + 1.0F * u, ts, ColorUtil.applyOpacity(-1, ca));
      float lineY = cardY + 52.0F * u;
      String desc = BOT_DESCRIPTIONS[this.botSelected];
      if (!desc.isEmpty()) {
         float ds = 11.0F * u;
         float dy = cardY + 50.0F * u + slide;

         for (String line : wrap(desc, ds, sRight - sx)) {
            this.text(Fonts.inter_medium, line, sx, dy, ds, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), ca));
            dy += ds + 5.0F * u;
         }

         lineY = dy - slide + 8.0F * u;
      }

      Draw.rect(sx, lineY, sRight - sx, 1.0F * u, ColorUtil.applyOpacity(-1, a * 0.06F));
      if (BOT_KEYS[this.botSelected].equals("base_finder")) {
         this.drawTunnelBot(sx, sRight, lineY + 12.0F * u + slide, cardY + cardH - 12.0F * u, ca);
      } else if (this.botSelected == 1) {
         this.drawAreaDigger(sx, sRight, lineY + 12.0F * u + slide, cardY + cardH - 12.0F * u, ca);
         AutoAreaDigger digger = Client.get().moduleManager().get(AutoAreaDigger.class);
         if (digger != null) {
            this.drawDiggerPanel(digger, rise, ca);
         }
      } else {
         String empty = "Settings coming soon";
         float es = 11.0F * u;
         float ew = Fonts.inter_medium.getWidth(empty, es);
         this.text(
            Fonts.inter_medium,
            empty,
            sx + (sRight - sx - ew) * 0.5F,
            (lineY + cardY + cardH - es) * 0.5F + slide,
            es,
            ColorUtil.applyOpacity(XmasTheme.muted(-9276551), ca)
         );
      }
   }

   private void drawTunnelBot(float x, float right, float y, float bottom, float a) {
      float u = this.unit;
      float w = right - x;
      float h = 26.0F * u;
      TunnelBaseFinder bot = Client.get().moduleManager().get(TunnelBaseFinder.class);
      if (bot != null) {
         int accent = accent();
         float ts = 11.5F * u;
         this.text(Fonts.inter_medium, "Tunnel mode", x, y, ts, ColorUtil.applyOpacity(-1, a));
         this.swapText("bot status", bot.status(), x + 90.0F * u, y + 1.0F * u, 10.5F * u, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a), 0);
         float by = y + 20.0F * u;
         boolean on = bot.isEnabled();
         String start = on ? "Stop" : (mc.player == null ? "Join a world" : "Start");
         float running = this.botEase("bot running", on ? 1.0F : 0.0F, 5.0F);
         float startHover = this.botEase("bot start hover", this.botOver(x, by, w, h) ? 1.0F : 0.0F, 7.0F);
         Draw.rect(x, by, w, h, ColorUtil.applyOpacity(accent, a * clamp(0.9F - 0.58F * running + 0.1F * startHover)), 9.0F * u);
         float ss = 12.0F * u;
         this.swapText("bot start", start, x + w * 0.5F, by + (h - ss) * 0.5F + 1.0F * u, ss, ColorUtil.applyOpacity(-1, a), 1);
         this.regions.add(new Menu.Region(x, by, w, h, 0, () -> {
            if (mc.player != null) {
               bot.setEnabled(!bot.isEnabled(), false);
               GuiSounds.toggle(bot.isEnabled());
            }
         }));
         List<Setting<?>> settings = bot.quickSettings();
         float top = by + h + 8.0F * u;
         float colGap = 14.0F * u;
         float colW = (w - colGap * 2.0F) / 3.0F;
         float barH = 24.0F * u;
         float barY = bottom - barH;
         this.drawBotListButtons(bot, x, right, barY, barH, a);
         bottom = barY - 6.0F * u;
         long now = System.currentTimeMillis();
         if (this.botList != 0) {
            float fade = cubicOut(clamp((float)(now - this.botListAt) / 260.0F));
            this.drawBotList(bot, x, top + 2.0F * u + (1.0F - fade) * 8.0F * u, right, bottom, a * fade);
         } else {
            this.drawBotSettings(settings, x, right, top, bottom, a);
         }
      }
   }

   private void drawDiggerPanel(AutoAreaDigger dig, float rise, float a) {
      float u = this.unit;
      float pad = 13.0F * u;
      float panelX = this.ox + 806.0F * u;
      float panelY = this.oy + rise;
      float panelW = 246.0F * u;
      float x = panelX + pad;
      float w = panelW - 2.0F * pad;
      float header = 18.0F * u;
      float mapH = 184.0F * u;
      float row = 13.0F * u;
      float panelH = pad + header + mapH + 9.0F * u + row * 2.0F + 12.0F * u + 12.0F * u + pad;
      if (panelNow) {
         this.sidePanelBg(panelX, panelY, panelW, panelH, a);
      } else {
         this.pill(panelX, panelY, panelW, panelH, u, a);
      }

      int light = ColorUtil.applyOpacity(-3223598, a);
      int muted = ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a);
      float y = panelY + pad;
      this.text(panelNow ? Fonts.interSemibold : Fonts.inter_medium, "Selected area", x, y, 12.0F * u, panelNow ? ColorUtil.applyOpacity(-1, a) : light);
      String status = dig.statusText();
      if (panelNow) {
         float ss = 9.5F * u;
         float sw = Math.min(w * 0.5F, Fonts.inter_medium.getWidth(status, ss)) + 12.0F * u;
         float sh = 16.0F * u;
         Draw.rect(x + w - sw, y - 2.0F * u, sw, sh, ColorUtil.applyOpacity(deep(), a), sh * 0.5F);
         this.marquee(
            Fonts.inter_medium,
            status,
            x + w - sw + 6.0F * u,
            y - 2.0F * u + (sh - Fonts.inter_medium.getHeight(ss)) * 0.5F,
            sw - 12.0F * u,
            ss,
            ColorUtil.applyOpacity(light(), a)
         );
      } else {
         float statusW = Math.min(w * 0.55F, Fonts.inter_medium.getWidth(status, 10.0F * u));
         this.marquee(Fonts.inter_medium, status, x + w - statusW, y + u, statusW, 10.0F * u, muted);
      }

      float top = y + header;
      if (panelNow) {
         Draw.rect(x, top, w, mapH, ColorUtil.applyOpacity(railTint(), a), 9.0F * u);
         Draw.outline(x, top, w, mapH, u, ColorUtil.applyOpacity(XmasTheme.edge(268435455), a), 9.0F * u);
      } else {
         Draw.rect(x - 3.0F * u, top - 3.0F * u, w + 6.0F * u, mapH + 6.0F * u, ColorUtil.applyOpacity(352321535, a), 7.0F * u);
         Draw.rect(x, top, w, mapH, ColorUtil.applyOpacity(-15724523, a), 4.0F * u);
      }

      BlockPos one = dig.corner(1);
      BlockPos two = dig.corner(2);
      AreaPreview preview = mc.world != null && one != null && two != null ? dig.preview() : null;
      if (preview != null && preview.viewGrid()[0] > 0) {
         Identifier picture = AreaView.picture(preview);
         if (picture != null) {
            Draw.texture(picture, x + (w - mapH) * 0.5F, top, mapH, mapH, 0.0F, 1.0F, 1.0F, 0.0F, ColorUtil.applyOpacity(-1, a), 1.0F, 4.0F * u);
         }

         this.diggerViewX = x;
         this.diggerViewY = top;
         this.diggerViewS = w;
         this.diggerViewH = mapH;
         this.diggerViewAt = System.currentTimeMillis();
         if (this.areaDragging) {
            boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
            if (!held) {
               this.areaDragging = false;
            } else {
               AreaView.drag((this.mouseX - this.areaDragX) / u, (this.mouseY - this.areaDragY) / u);
               this.areaDragX = this.mouseX;
               this.areaDragY = this.mouseY;
            }
         }

         this.regions.add(new Menu.Region(x, top, w, mapH, 0, () -> {
            this.areaDragging = true;
            this.areaDragX = this.mouseX;
            this.areaDragY = this.mouseY;
         }));
         if (preview.viewStep() > 1) {
            this.text(Fonts.inter_medium, "1 cube = " + preview.viewStep() + " blocks", x + 6.0F * u, top + 6.0F * u, 8.5F * u, muted);
         }

         String hint = "Drag to spin  ·  scroll to zoom";
         float hw = Fonts.inter_medium.getWidth(hint, 8.5F * u);
         this.text(Fonts.inter_medium, hint, x + (w - hw) * 0.5F, top + mapH - 14.0F * u, 8.5F * u, muted);
      } else {
         this.diggerViewS = 0.0F;
         String hint = one == null && two == null ? "Select two corners to preview the blocks" : "Now pick the other corner";
         float tw = Fonts.inter_medium.getWidth(hint, 10.0F * u);
         this.text(Fonts.inter_medium, hint, x + (w - tw) * 0.5F, top + mapH * 0.5F - 5.0F * u, 10.0F * u, muted);
      }

      float line = top + mapH + 9.0F * u;
      this.drawCornerRow("Corner 1", one, -10813581, x, line, w, a);
      this.drawCornerRow("Corner 2", two, -38055, x, line + row, w, a);
      line += row * 2.0F;
      this.marquee(Fonts.inter_medium, dig.sizeText(), x, line, w, 9.5F * u, muted);
      String note = dig.reason().isEmpty() ? dig.webhookNote() : dig.reason();
      if (!note.isEmpty()) {
         this.marquee(Fonts.inter_medium, note, x, line + 12.0F * u, w, 9.0F * u, dig.reason().isEmpty() ? light : ColorUtil.applyOpacity(accent(), a));
      }
   }

   private void drawDiggerArea(AutoAreaDigger dig, float x, float y, float w, float h, float a) {
      float u = this.unit;
      float r = 12.0F * u;
      WaterMark.drawPillTinted(x, y, w, h, u, a, ColorUtil.applyOpacity(railTint(), 0.85F), r, false);
      Draw.outline(x, y, w, h, u, ColorUtil.applyOpacity(XmasTheme.edge(268435455), a), r);
      float pad = 12.0F * u;
      int light = ColorUtil.applyOpacity(-1, a);
      int muted = ColorUtil.applyOpacity(XmasTheme.muted(-7698791), a);
      this.text(Fonts.interSemibold, "Selected area", x + pad, y + pad, 13.0F * u, light);
      String status = dig.statusText();
      float ss = 10.0F * u;
      float sw = Math.min(w * 0.45F, Fonts.inter_medium.getWidth(status, ss)) + 14.0F * u;
      float sh = 18.0F * u;
      float sx = x + w - pad - sw;
      Draw.rect(sx, y + pad - 2.0F * u, sw, sh, ColorUtil.applyOpacity(deep(), a), sh * 0.5F);
      this.marquee(
         Fonts.inter_medium,
         status,
         sx + 7.0F * u,
         y + pad - 2.0F * u + (sh - Fonts.inter_medium.getHeight(ss)) * 0.5F,
         sw - 14.0F * u,
         ss,
         ColorUtil.applyOpacity(light(), a)
      );
      BlockPos one = dig.corner(1);
      BlockPos two = dig.corner(2);
      float bottomH = 48.0F * u;
      float top = y + pad + 24.0F * u;
      float mapH = h - (top - y) - bottomH - pad;
      float mapW = w - pad * 2.0F;
      float mx = x + pad;
      Draw.rect(mx, top, mapW, mapH, ColorUtil.applyOpacity(1073741824, a), 9.0F * u);
      AreaPreview preview = mc.world != null && one != null && two != null ? dig.preview() : null;
      if (preview != null && preview.viewGrid()[0] > 0) {
         Identifier picture = AreaView.picture(preview);
         float side = Math.min(mapW, mapH);
         if (picture != null) {
            Draw.texture(
               picture,
               mx + (mapW - side) * 0.5F,
               top + (mapH - side) * 0.5F,
               side,
               side,
               0.0F,
               1.0F,
               1.0F,
               0.0F,
               ColorUtil.applyOpacity(-1, a),
               1.0F,
               9.0F * u
            );
         }

         this.diggerViewX = mx;
         this.diggerViewY = top;
         this.diggerViewS = mapW;
         this.diggerViewH = mapH;
         this.diggerViewAt = System.currentTimeMillis();
         if (this.areaDragging) {
            boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
            if (!held) {
               this.areaDragging = false;
            } else {
               AreaView.drag((this.mouseX - this.areaDragX) / u, (this.mouseY - this.areaDragY) / u);
               this.areaDragX = this.mouseX;
               this.areaDragY = this.mouseY;
            }
         }

         this.regions.add(new Menu.Region(mx, top, mapW, mapH, 0, () -> {
            this.areaDragging = true;
            this.areaDragX = this.mouseX;
            this.areaDragY = this.mouseY;
         }));
         String hint = "Drag to spin  ·  scroll to zoom";
         float hs = 9.5F * u;
         this.text(Fonts.inter_medium, hint, mx + (mapW - Fonts.inter_medium.getWidth(hint, hs)) * 0.5F, top + mapH - 16.0F * u, hs, muted);
      } else {
         this.diggerViewS = 0.0F;
         String hint = one == null && two == null ? "Pick two corners to see the area here" : "Now pick the other corner";
         float hs = 11.0F * u;
         this.text(Fonts.inter_medium, hint, mx + (mapW - Fonts.inter_medium.getWidth(hint, hs)) * 0.5F, top + mapH * 0.5F - 5.0F * u, hs, muted);
      }

      float cy = top + mapH + 10.0F * u;
      float chipW = (mapW - 8.0F * u) * 0.5F;
      this.cornerChip("Corner 1", one, -10824820, mx, cy, chipW, a);
      this.cornerChip("Corner 2", two, -38054, mx + chipW + 8.0F * u, cy, chipW, a);
      this.marquee(Fonts.inter_medium, dig.sizeText(), mx, cy + 28.0F * u, mapW, 10.0F * u, muted);
   }

   private void cornerChip(String label, BlockPos pos, int color, float x, float y, float w, float a) {
      float u = this.unit;
      float h = 22.0F * u;
      Draw.rect(x, y, w, h, ColorUtil.applyOpacity(805306368, a), 7.0F * u);
      Draw.rect(x + 8.0F * u, y + (h - 7.0F * u) * 0.5F, 7.0F * u, 7.0F * u, ColorUtil.applyOpacity(pos != null ? color : -10856856, a), 3.5F * u);
      String value = pos == null ? label + "  ·  not set" : pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
      this.marquee(
         Fonts.inter_medium,
         value,
         x + 21.0F * u,
         y + (h - Fonts.inter_medium.getHeight(10.0F * u)) * 0.5F,
         w - 28.0F * u,
         10.0F * u,
         ColorUtil.applyOpacity(pos != null ? -1645840 : XmasTheme.muted(-7698791), a)
      );
   }

   private void drawCornerRow(String label, BlockPos pos, int color, float x, float y, float w, float a) {
      float u = this.unit;
      boolean set = pos != null;
      this.text(Fonts.inter_medium, label, x, y, 10.0F * u, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a));
      String where = set ? pos.getX() + ", " + pos.getY() + ", " + pos.getZ() : "not set";
      float cx = x + 50.0F * u;
      this.marquee(Fonts.inter_medium, where, cx, y, x + w - cx, 10.0F * u, ColorUtil.applyOpacity(set ? -3223598 : XmasTheme.muted(-9276551), a));
   }

   private boolean insideDiggerView(float x, float y) {
      return this.diggerViewS > 0.0F
         && System.currentTimeMillis() - this.diggerViewAt < 250L
         && x >= this.diggerViewX
         && x <= this.diggerViewX + this.diggerViewS
         && y >= this.diggerViewY
         && y <= this.diggerViewY + this.diggerViewH;
   }

   private void drawAreaDigger(float x, float right, float y, float bottom, float a) {
      AutoAreaDigger dig = Client.get().moduleManager().get(AutoAreaDigger.class);
      if (dig != null) {
         float u = this.unit;
         float w = right - x;
         float ts = 11.5F * u;
         this.text(Fonts.inter_medium, "Area digger", x, y, ts, ColorUtil.applyOpacity(-1, a));
         this.swapText("digger status", dig.statusText(), x + 90.0F * u, y + 1.0F * u, 10.5F * u, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a), 0);
         boolean paused = dig.paused();
         boolean running = dig.running();
         boolean joined = mc.player != null;
         String[] names = new String[]{
            dig.selecting() ? "Pick Corners" : "Select Area", paused ? "Resume" : "Start", "Pause", "Stop", "Reset Points", "Test Webhook"
         };
         Runnable[] actions = new Runnable[]{() -> {
            if (!dig.selecting()) {
               dig.beginSelecting();
            }

            this.beginClose();
         }, () -> {
            if (dig.paused()) {
               dig.resume();
            } else {
               dig.start();
            }

            if (dig.running()) {
               this.beginClose();
            }
         }, () -> dig.pause("Paused by you"), dig::stop, dig::resetPoints, dig::testWebhook};
         boolean[] usable = new boolean[]{joined && !running && !paused, joined && !running, running, running || paused, joined, true};
         float by = y + 19.0F * u;
         float gap = 6.0F * u;
         float bh = 22.0F * u;
         float bw = (w - gap * (names.length - 1)) / names.length;
         float ss = 9.5F * u;

         for (int i = 0; i < names.length; i++) {
            float bx = x + i * (bw + gap);
            boolean main = i == 1;
            float hover = this.botEase("digger button " + i, usable[i] && this.botOver(bx, by, bw, bh) ? 1.0F : 0.0F, 7.0F);
            float alpha = a * (usable[i] ? 1.0F : 0.45F);
            if (main) {
               Draw.rect(bx, by, bw, bh, ColorUtil.applyOpacity(accent(), alpha * (0.85F + 0.15F * hover)), Math.min(9.0F * u, bh * 0.5F));
            } else {
               this.railPill(bx, by, bw, bh, alpha);
               if (hover > 0.01F) {
                  Draw.rect(bx, by, bw, bh, ColorUtil.applyOpacity(accent(), alpha * 0.14F * hover), Math.min(12.0F * u, bh * 0.5F));
               }
            }

            float room = bw - 12.0F * u;
            if (Fonts.inter_medium.getWidth(names[i], ss) > room) {
               this.marquee(Fonts.inter_medium, names[i], bx + 6.0F * u, by + (bh - ss) * 0.5F + 0.5F * u, room, ss, ColorUtil.applyOpacity(-1, alpha));
            } else {
               this.swapText("digger label " + i, names[i], bx + bw * 0.5F, by + (bh - ss) * 0.5F + 0.5F * u, ss, ColorUtil.applyOpacity(-1, alpha), 1);
            }

            if (usable[i]) {
               Runnable action = actions[i];
               Menu.Region button = new Menu.Region(bx, by, bw, bh, 0, () -> {
                  action.run();
                  GuiSounds.toggle(true);
               });
               this.diggerButtons.add(button);
               this.regions.add(button);
            }
         }

         float line = by + bh + 8.0F * u;
         float ls = 10.5F * u;
         this.swapText("digger size", dig.sizeText(), x, line, ls, ColorUtil.applyOpacity(-3223598, a), 0);
         String note = !dig.reason().isEmpty() ? dig.reason() : dig.webhookNote();
         if (!note.isEmpty()) {
            this.marquee(
               Fonts.inter_medium, note, x, line + 14.0F * u, w, ls, ColorUtil.applyOpacity(dig.reason().isEmpty() ? XmasTheme.muted(-9276551) : accent(), a)
            );
         }

         this.drawBotSettings(dig.quickSettings(), x, right, line + 30.0F * u, bottom, a);
      }
   }

   private void drawBotSettings(List<Setting<?>> settings, float x, float right, float top, float bottom, float a) {
      float u = this.unit;
      float w = right - x;
      float colGap = 14.0F * u;
      float colW = (w - colGap * 2.0F) / 3.0F;
      int accent = accent();
      long now = System.currentTimeMillis();
      List<StringSetting> fields = new ArrayList<>();

      for (Setting<?> setting : settings) {
         if (setting instanceof StringSetting field) {
            fields.add(field);
         }
      }

      List<Setting<?>> var41 = new ArrayList<>(settings);
      var41.removeAll(fields);
      float fieldH = 24.0F * u;
      float fieldGap = 8.0F * u;
      float fieldW = (w - fieldGap * (fields.size() - 1)) / Math.max(1, fields.size());
      bottom -= fieldH + 6.0F * u;
      int rows = (var41.size() + 2) / 3;
      float rowH = Math.min(30.0F * u, (bottom - top) / rows);
      boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
      if (!held) {
         this.botSliderDrag = null;
      }

      long shownAt = Math.max(this.botSwitchedAt + 260L, this.botListAt);

      for (int i = 0; i < fields.size(); i++) {
         float reveal = cubicOut(clamp((float)(now - shownAt - (var41.size() + i) * 18L) / 300.0F));
         this.drawBotField(fields.get(i), x + i * (fieldW + fieldGap), bottom + 6.0F * u + (1.0F - reveal) * 8.0F * u, fieldW, fieldH, a * reveal);
      }

      for (int i = 0; i < var41.size(); i++) {
         float reveal = cubicOut(clamp((float)(now - shownAt - i * 18L) / 300.0F));
         float ra = a * reveal;
         float cx = x + i / rows * (colW + colGap) + (1.0F - reveal) * 10.0F * u;
         float cy = top + i % rows * rowH;
         Setting<?> settingx = var41.get(i);
         float ns = 10.5F * u;
         if (!(settingx instanceof ModeSetting)) {
            this.text(
               Fonts.inter_medium,
               settingx.getName(),
               cx,
               cy + (settingx instanceof SliderSetting ? 1.0F * u : (rowH - ns) * 0.5F),
               ns,
               ColorUtil.applyOpacity(-3223598, ra)
            );
         }

         if (settingx instanceof BooleanSetting toggle) {
            float tw = 26.0F * u;
            float th = 14.0F * u;
            float tx = cx + colW - tw;
            float ty = cy + (rowH - th) * 0.5F;
            float value = this.botEase(toggle, toggle.getValue() ? 1.0F : 0.0F, 6.0F);
            Draw.rect(tx, ty, tw, th, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(trackOff(), accent, value), ra), th * 0.5F);
            float knob = 10.0F * u;
            Draw.rect(
               tx + 2.0F * u + (tw - knob - 4.0F * u) * value,
               ty + 2.0F * u,
               knob,
               knob,
               ColorUtil.applyOpacity(ColorUtil.interpolateColor2(XmasTheme.muted(-7435620), -1, value), ra),
               knob * 0.5F
            );
            this.regions.add(new Menu.Region(cx, cy, colW, rowH, 0, () -> {
               toggle.set(!toggle.getValue());
               GuiSounds.toggle(toggle.getValue());
            }));
         } else if (!(settingx instanceof ModeSetting mode)) {
            if (settingx instanceof SliderSetting slider) {
               String value = String.valueOf(Math.round(slider.getValue()));
               float vs = 10.5F * u;
               float trackY = cy + rowH - 8.0F * u;
               this.text(Fonts.inter_medium, value, cx + colW - Fonts.inter_medium.getWidth(value, vs), cy + 1.0F * u, vs, ColorUtil.applyOpacity(-1, ra));
               if (this.botSliderDrag == slider) {
                  float t = clamp((this.mouseX - cx) / colW);
                  float raw = slider.min + (slider.max - slider.min) * t;
                  float stepped = Math.round(raw / slider.increment) * slider.increment;
                  if (Math.abs(stepped - slider.getValue()) > 0.001F) {
                     slider.set(stepped);
                     GuiSounds.sliderTick(t);
                  }
               }

               float t = this.botEase(slider, clamp((slider.getValue() - slider.min) / Math.max(0.001F, slider.max - slider.min)), 9.0F);
               float grab = this.botEase(Map.entry(slider, "grab"), this.botSliderDrag == slider ? 1.0F : 0.0F, 7.0F);
               Draw.rect(cx, trackY, colW, 3.0F * u, ColorUtil.applyOpacity(-1, ra * 0.1F), 1.5F * u);
               Draw.rect(cx, trackY, Math.max(3.0F * u, colW * t), 3.0F * u, ColorUtil.applyOpacity(accent, ra), 1.5F * u);
               float knob = (9.0F + 2.0F * grab) * u;
               Draw.rect(cx + colW * t - knob * 0.5F, trackY + 1.5F * u - knob * 0.5F, knob, knob, ColorUtil.applyOpacity(-1, ra), knob * 0.5F);
               this.regions.add(new Menu.Region(cx, cy, colW, rowH, 0, () -> {
                  this.botSliderDrag = slider;
                  GuiSounds.sliderGrab();
               }));
            }
         } else {
            float ph = Math.min(rowH - 3.0F * u, 24.0F * u);
            float py = cy + (rowH - ph) * 0.5F;
            float hover = this.botEase(mode, !this.botOver(cx, py, colW, ph) && this.dropdownSetting != mode ? 0.0F : 1.0F, 7.0F);
            float px = cx + hover * 2.0F * u;
            this.railPill(px, py, colW, ph, ra);
            if (hover > 0.01F) {
               Draw.rect(px, py, colW, ph, ColorUtil.applyOpacity(accent, ra * 0.12F * hover), Math.min(12.0F * u, ph * 0.5F));
            }

            float vs = 10.5F * u;
            float textY = py + (ph - vs) * 0.5F + 0.5F * u;
            this.text(
               Fonts.inter_medium, settingx.getName(), px + 10.0F * u, textY, vs, ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-3223598, -1, hover), ra)
            );
            this.swapText(mode, mode.getValue(), px + colW - 10.0F * u, textY, vs, ColorUtil.applyOpacity(accent, ra), 2);
            this.regions.add(new Menu.Region(cx, cy, colW, rowH, 0, () -> this.toggleDropdown(mode)));
            if (this.dropdownSetting == mode) {
               this.dropItems.clear();
               this.dropActions.clear();
               this.dropChecked.clear();

               for (String option : mode.values) {
                  this.dropItems.add(option);
                  this.dropChecked.add(option.equals(mode.getValue()));
                  this.dropActions.add(() -> {
                     mode.set(option);
                     this.dropdownSetting = null;
                     GuiSounds.chip(mode.getIndex(), mode.values.size());
                  });
               }

               this.dropX = cx + colW;
               this.dropY = py + ph;
            }
         }
      }
   }

   private void drawBotField(StringSetting text, float x, float y, float w, float h, float a) {
      float u = this.unit;
      int accent = accent();
      boolean typing = this.editing == text;
      float focus = this.botEase(text, typing ? 1.0F : 0.0F, 6.0F);
      float hover = this.botEase(Map.entry(text, "hover"), this.botOver(x, y, w, h) ? 1.0F : 0.0F, 7.0F);
      float radius = Math.min(12.0F * u, h * 0.5F);
      this.railPill(x, y, w, h, a);
      if (hover > 0.01F) {
         Draw.rect(x, y, w, h, ColorUtil.applyOpacity(accent, a * 0.08F * hover), radius);
      }

      if (focus > 0.01F) {
         Draw.outline(x, y, w, h, Math.max(1.0F, u), ColorUtil.applyOpacity(accent, a * focus * 0.8F), radius);
      }

      String value = text.getValue() == null ? "" : text.getValue();
      boolean empty = value.isEmpty();
      float size = 11.0F * u;
      float textX = x + 11.0F * u;
      float room = w - 22.0F * u;
      float textY = y + (h - Fonts.inter_medium.getHeight(size)) * 0.5F;
      float valueW = Math.min(room, Fonts.inter_medium.getWidth(value, size));
      Scissor.enable(textX - 1.0F * u, y, room + 3.0F * u, h, 2.0F);
      if (typing && this.selectAll && !empty) {
         Draw.rect(textX, textY, valueW, size * 1.25F, ColorUtil.applyOpacity(accent, 0.35F * a), 2.0F * u);
      }

      this.typingText(text, value, textX, textY, room, size, ColorUtil.applyOpacity(typing ? -3223598 : -3223598, a), typing);
      if (empty) {
         this.text(Fonts.inter_medium, text.getName(), textX, textY, size, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a));
      }

      if (typing) {
         float caret = this.smooth(this.editCaret, valueW, 7.0F);
         Draw.rect(textX + caret, textY, Math.max(1.0F, u), size * 1.1F, ColorUtil.applyOpacity(-3223598, a));
      }

      Scissor.disable();
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         this.editing = text;
         this.editCaret.resetSmooth(valueW);
         GuiSounds.editStart();
      }));
   }

   private float botEase(Object key, float target, float speed) {
      return this.smooth(this.botAnims.computeIfAbsent(key, ignored -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(target)), target, speed);
   }

   private boolean botOver(float x, float y, float w, float h) {
      return this.mouseX >= x && this.mouseX <= x + w && this.mouseY >= y && this.mouseY <= y + h;
   }

   private void swapText(Object key, String value, float x, float y, float size, int color, int align) {
      Menu.SwapWord word = this.swapWords.computeIfAbsent(key, ignored -> new Menu.SwapWord(value));
      long now = System.currentTimeMillis();
      if (!value.equals(word.now)) {
         if (now - word.at > 90L) {
            word.before = word.now;
            word.at = now;
         }

         word.now = value;
      }

      float progress = cubicOut(clamp((float)(now - word.at) / 240.0F));
      float rise = 7.0F * this.unit;
      if (progress < 1.0F && !word.before.isEmpty()) {
         float beforeX = x - Fonts.inter_medium.getWidth(word.before, size) * align * 0.5F;
         this.text(Fonts.inter_medium, word.before, beforeX, y - progress * rise, size, ColorUtil.applyOpacity(color, 1.0F - progress));
      }

      float nowX = x - Fonts.inter_medium.getWidth(word.now, size) * align * 0.5F;
      this.text(Fonts.inter_medium, word.now, nowX, y + (1.0F - progress) * rise, size, ColorUtil.applyOpacity(color, progress));
   }

   private void drawBotListButtons(TunnelBaseFinder bot, float x, float right, float y, float h, float a) {
      float u = this.unit;
      float gap = 8.0F * u;
      float w = (right - x - gap) * 0.5F;

      for (int i = 1; i <= 2; i++) {
         int list = i;
         float bx = x + (i - 1) * (w + gap);
         float size = 11.0F * u;
         float arrow = 9.0F * u;
         boolean open = this.botList == i;
         boolean used = i == 1 ? !bot.detect.is("Block ESP") : !bot.detect.is("Storage");
         float opened = this.botEase("bot list " + i, open ? 1.0F : 0.0F, 6.0F);
         float hover = this.botEase("bot list hover " + i, this.botOver(bx, y, w, h) ? 1.0F : 0.0F, 7.0F);
         this.railPill(bx, y, w, h, a);
         float tint = Math.max(0.22F * opened, 0.12F * hover);
         if (tint > 0.002F) {
            Draw.rect(bx, y, w, h, ColorUtil.applyOpacity(accent(), a * tint), Math.min(12.0F * u, h * 0.5F));
         }

         this.text(
            Fonts.inter_medium,
            i == 1 ? "Storage ESP" : "Block ESP",
            bx + 10.0F * u,
            y + (h - size) * 0.5F + 0.5F * u,
            size,
            ColorUtil.applyOpacity(-1, a * (used ? 1.0F : 0.5F))
         );
         float tall = arrow * Math.max(0.08F, Math.abs(1.0F - opened * 2.0F));
         float ax = bx + w - arrow - 9.0F * u;
         float ay = y + (h - tall) * 0.5F;
         int arrowColor = ColorUtil.applyOpacity(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), -1, Math.max(opened, hover)), a);
         if (opened > 0.5F) {
            Draw.texture(DOWN_ICON, ax, ay, arrow, tall, 0.0F, 1.0F, 1.0F, 0.0F, arrowColor, 1.0F, 0.0F);
         } else {
            Draw.texture(DOWN_ICON, ax, ay, arrow, tall, 0.0F, 0.0F, 1.0F, 1.0F, arrowColor, 1.0F, 0.0F);
         }

         this.regions.add(new Menu.Region(bx, y, w, h, 0, () -> {
            this.botList = open ? 0 : list;
            this.botListAt = System.currentTimeMillis();
            GuiSounds.expand(!open);
         }));
      }
   }

   private void drawBotList(TunnelBaseFinder bot, float x, float top, float right, float bottom, float a) {
      float u = this.unit;
      float line = 17.0F * u;
      float size = 11.0F * u;
      float gap = 12.0F * u;
      float colW = (right - x - gap * 2.0F) / 3.0F;
      List<String> names = this.botList == 1 ? bot.storageBlocks() : bot.espBlocks();
      if (names.isEmpty()) {
         this.text(Fonts.inter_medium, "No blocks added in Block ESP yet", x, top + 4.0F * u, size, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a));
      } else {
         int rows = Math.max(1, (int)((bottom - top) / line));
         int fits = rows * 3;

         for (int i = 0; i < names.size() && i < fits; i++) {
            boolean last = i == fits - 1 && names.size() > fits;
            this.text(
               Fonts.inter_medium,
               last ? "+" + (names.size() - i) + " more" : names.get(i),
               x + i / rows * (colW + gap),
               top + i % rows * line,
               size,
               ColorUtil.applyOpacity(last ? XmasTheme.muted(-9276551) : -3223598, a)
            );
         }
      }
   }

   private static List<String> wrap(String text, float size, float maxW) {
      List<String> lines = new ArrayList<>();
      StringBuilder line = new StringBuilder();

      for (String word : text.split(" ")) {
         String next = line.length() == 0 ? word : line + " " + word;
         if (line.length() > 0 && Fonts.inter_medium.getWidth(next, size) > maxW) {
            lines.add(line.toString());
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(next);
         }
      }

      if (line.length() > 0) {
         lines.add(line.toString());
      }

      return lines;
   }

   private static ItemStack enchanted(Item item) {
      ItemStack stack = new ItemStack(item);
      stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
      return stack;
   }

   private PlayerEntityRenderState botState(int index) {
      boolean slim = botSlim(index);
      if (this.botRenderStates[index] != null) {
         return this.botRenderStates[index];
      } else {
         PlayerEntityRenderState state = new PlayerEntityRenderState();
         Identifier skin = botSkin(index);
         state.skinTextures = SkinTextures.create(new TextureAssetInfo(skin, skin), null, null, slim ? PlayerSkinType.SLIM : PlayerSkinType.WIDE);
         state.entityType = EntityType.PLAYER;
         state.id = -1;
         state.width = 0.6F;
         state.height = 1.8F;
         state.standingEyeHeight = 1.62F;
         state.baseScale = 1.0F;
         state.ageScale = 1.0F;
         state.light = 15728880;
         state.outlineColor = 0;
         state.pose = EntityPose.STANDING;
         state.hatVisible = state.jacketVisible = state.leftPantsLegVisible = state.rightPantsLegVisible = true;
         state.leftSleeveVisible = state.rightSleeveVisible = true;
         state.capeVisible = false;
         state.mainArm = Arm.RIGHT;
         ItemStack stack = new ItemStack(BOT_ITEMS[index]);
         if (BOT_ITEM_LOOKS[index] != null) {
            stack.set(DataComponentTypes.ITEM_MODEL, BOT_ITEM_LOOKS[index]);
         }

         if (index == 3) {
            stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            state.equippedChestStack = enchanted(Items.NETHERITE_CHESTPLATE);
            state.equippedLegsStack = enchanted(Items.NETHERITE_LEGGINGS);
            state.equippedFeetStack = enchanted(Items.NETHERITE_BOOTS);
         }

         if (BOT_OFFHAND[index] != null) {
            ItemStack off = new ItemStack(BOT_OFFHAND[index]);
            if (BOT_OFFHAND_LOOKS[index] != null) {
               off.set(DataComponentTypes.ITEM_MODEL, BOT_OFFHAND_LOOKS[index]);
            }

            state.leftHandItem = off;
            state.leftArmPose = ArmPose.ITEM;

            try {
               mc.getItemModelManager().clearAndUpdate(state.leftHandItemState, off, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, mc.world, null, 0);
            } catch (Throwable var9) {
            }
         }

         state.rightHandItem = stack;
         state.rightArmPose = ArmPose.ITEM;

         try {
            mc.getItemModelManager().clearAndUpdate(state.rightHandItemState, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, mc.world, null, 0);
         } catch (Throwable var8) {
         }

         this.botRenderStates[index] = state;
         return state;
      }
   }

   private static boolean botSlim(int index) {
      if (BOT_SLIM[index] == null) {
         boolean slim = false;

         try (InputStream in = mc.getResourceManager().getResourceOrThrow(botSkin(index)).getInputStream()) {
            NativeImage image = NativeImage.read(in);

            try {
               slim = image.getHeight() == 64 && image.getColorArgb(54, 20) >>> 24 == 0;
            } catch (Throwable var8) {
               if (image != null) {
                  try {
                     image.close();
                  } catch (Throwable var7) {
                     var8.addSuppressed(var7);
                  }
               }

               throw var8;
            }

            if (image != null) {
               image.close();
            }
         } catch (Throwable var10) {
         }

         BOT_SLIM[index] = slim;
      }

      return BOT_SLIM[index];
   }

   private static Identifier botSkin(int index) {
      if (BOT_SKINS[index] == null) {
         Identifier own = Identifier.of("client", "textures/bots/skins/" + BOT_KEYS[index] + ".png");
         BOT_SKINS[index] = mc.getResourceManager().getResource(own).isPresent()
            ? own
            : Identifier.ofVanilla("textures/entity/player/wide/" + BOT_DEFAULT_SKINS[index] + ".png");
      }

      return BOT_SKINS[index];
   }

   private void drawBotPicture(float x, float y, float w, float h, float a, float ca, float slide) {
      float radius = 10.0F * this.unit;
      Identifier picture = this.drawSkyFrame(x, y, w, h, radius, a);
      if (this.blankView) {
         this.addPreviewDrag(x, y, w, h, true);
      }

      if (this.overlayContext != null && !(a < 0.55F)) {
         float since = (float)(System.currentTimeMillis() - this.botSwitchedAt);
         int shown = since < 170.0F ? this.botPrevious : this.botSelected;
         float cover = clamp(since < 170.0F ? since / 170.0F : 1.0F - (since - 170.0F) / 170.0F);
         cover = cover * cover * (3.0F - 2.0F * cover);

         try {
            PlayerEntityRenderState state = this.botState(shown);
            float s = this.scaleFix;
            int x1 = Math.round(x * s);
            int y1 = Math.round(y * s);
            int x2 = Math.round((x + w) * s);
            int y2 = Math.round((y + h) * s);
            float t = (float)(System.currentTimeMillis() % 9000L) / 9000.0F * (float) (Math.PI * 2);
            state.bodyYaw = 180.0F + this.botAngle + 30.0F * (float)Math.sin(t);
            Quaternionf camera = this.previewCamera();
            Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
            camera.conjugate();
            float size = (y2 - y1) * 0.78F / 2.05F;
            this.overlayContext.enableScissor(Math.round(x * s), Math.round(y * s), Math.round((x + w) * s), Math.round((y + h) * s));

            try {
               if (cover < 0.995F) {
                  this.overlayContext.addEntity(state, size, new Vector3f(0.0F, state.height / 2.0F + 0.0625F, 0.0F), rotation, camera, x1, y1, x2, y2);
               }

               if (cover > 0.005F) {
                  this.coverBot(picture, x, y, w, h, a * cover);
               }
            } finally {
               this.overlayContext.disableScissor();
            }
         } catch (Throwable var27) {
         }
      }
   }

   private Identifier drawSkyFrame(float x, float y, float w, float h, float radius, float a) {
      ShaderSky sky = ShaderSky.getInstance();
      boolean custom = sky != null && sky.isEnabled();
      String skyName = custom ? sky.shaderSkyMode.getValue() : "Normal Sky";
      Identifier picture = custom ? SkyPreviews.livePicture(skyName) : null;
      if (picture != null) {
         float frame = w / h;
         float pic = 1.7777778F;
         float u0 = 0.0F;
         float u1 = 1.0F;
         float v0 = 1.0F;
         float v1 = 0.0F;
         if (frame < pic) {
            float part = frame / pic;
            u0 = 0.5F - part * 0.5F;
            u1 = 0.5F + part * 0.5F;
         } else {
            float part = pic / frame;
            v0 = 0.5F + part * 0.5F;
            v1 = 0.5F - part * 0.5F;
         }

         Draw.texture(picture, x, y, w, h, u0, v0, u1, v1, ColorUtil.applyOpacity(-1, a), 1.0F, radius);
      } else {
         int top = ColorUtil.applyOpacity(-9527561, a);
         int bottom = ColorUtil.applyOpacity(-3941633, a);
         Draw.gradientRect(x, y, w, h, new int[]{top, top, bottom, bottom}, radius);
      }

      return picture;
   }

   private void coverBot(Identifier picture, float x, float y, float w, float h, float alpha) {
      int layers = 6;
      float layer = 1.0F - (float)Math.pow(1.0F - Math.min(alpha, 0.985F), 1.0F / layers);

      for (int i = 0; i < layers; i++) {
         float inset = (4.0F + i * 2.0F) * this.unit;
         this.skyPart(picture, x, y, w, h, x + inset, y + inset, x + w - inset, y + h - inset, layer);
      }
   }

   private void skyPart(Identifier picture, float x, float y, float w, float h, float px0, float py0, float px1, float py1, float alpha) {
      float s = this.scaleFix;
      int x1 = Math.round(px0 * s);
      int x2 = Math.round(px1 * s);
      int y1 = Math.round(py0 * s);
      int y2 = Math.round(py1 * s);
      if (x2 > x1 && y2 > y1) {
         float fx0 = (x1 / s - x) / w;
         float fx1 = (x2 / s - x) / w;
         float fy0 = (y1 / s - y) / h;
         float fy1 = (y2 / s - y) / h;
         if (picture != null) {
            float frame = w / h;
            float pic = 1.7777778F;
            float u0 = 0.0F;
            float u1 = 1.0F;
            float v0 = 1.0F;
            float v1 = 0.0F;
            if (frame < pic) {
               float part = frame / pic;
               u0 = 0.5F - part * 0.5F;
               u1 = 0.5F + part * 0.5F;
            } else {
               float part = pic / frame;
               v0 = 0.5F + part * 0.5F;
               v1 = 0.5F - part * 0.5F;
            }

            int tex = 32000;
            float uL = u0 + (u1 - u0) * fx0;
            float uR = u0 + (u1 - u0) * fx1;
            float vT = v0 + (v1 - v0) * fy0;
            float vB = v0 + (v1 - v0) * fy1;
            this.overlayContext
               .drawTexture(
                  RenderPipelines.GUI_TEXTURED,
                  picture,
                  x1,
                  y1,
                  uL * tex,
                  vT * tex,
                  x2 - x1,
                  y2 - y1,
                  Math.round((uR - uL) * tex),
                  Math.round((vB - vT) * tex),
                  tex,
                  tex,
                  ColorUtil.applyOpacity(-1, alpha)
               );
         } else {
            int topC = ColorUtil.interpolateColor2(-9527561, -3941633, fy0);
            int bottomC = ColorUtil.interpolateColor2(-9527561, -3941633, fy1);
            this.overlayContext.fillGradient(x1, y1, x2, y2, ColorUtil.applyOpacity(topC, alpha), ColorUtil.applyOpacity(bottomC, alpha));
         }
      }
   }

   private void drawBlankView(float blank) {
      float u = this.unit;
      float box = 30.0F * u;
      float bx = this.ox + 14.0F * u;
      float by = this.oy + 14.0F * u;
      boolean over = this.blankView && this.mouseX >= bx && this.mouseX <= bx + box && this.mouseY >= by && this.mouseY <= by + box;
      float hover = this.smooth(this.backIconAnim, over ? 1.0F : 0.0F, 7.0F);
      float a = clamp(this.alpha * blank);
      if (hover > 0.01F) {
         Draw.rect(bx, by, box, box, ColorUtil.applyOpacity(-1, a * 0.07F * hover), 8.0F * u);
      }

      float size = 18.0F * u;
      Draw.antialiasedTexture(
         BACK_ICON,
         bx + (box - size) * 0.5F,
         by + (box - size) * 0.5F,
         size,
         size,
         ColorUtil.applyOpacity(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), accent(), hover), a)
      );
      float logoSize = 73.0F * u;
      float logoX = this.ox + 400.0F * u - logoSize * 132.0F / 256.0F;
      float logoY = this.oy + 64.0F * u - logoSize * 226.0F / 256.0F;
      XmasTheme.logoAt(LOGO_MASK, logoX, logoY, logoSize, ColorUtil.applyOpacity(accent(), a), a);
      this.drawBots(a);
      if (this.blankView) {
         this.regions.add(new Menu.Region(bx, by, box, box, 0, () -> {
            this.blankView = false;
            GuiSounds.expand(false);
         }));
      }
   }

   private static boolean anticheatOff() {
      ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
      return gui != null && gui.anticheatOff.getValue();
   }

   private static int warningRed(float depth) {
      return warningRed(depth, 0.55F);
   }

   private static int warningRed(float depth, float speed) {
      double wave = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 1000.0 * Math.PI * 2.0 * speed);
      return ColorUtil.interpolateColor2(-2413788, -9562862, (float)((1.0 - wave) * depth));
   }

   private void drawAnticheatDialog() {
      if (this.anticheatDialog) {
         Client.get().render2D().flushAll();
         float u = this.unit;
         long open = System.currentTimeMillis() - this.anticheatDialogAt;
         if (open >= 5000L) {
            this.anticheatDialog = false;
         } else {
            float show = cubicOut(clamp((float)open / 220.0F));
            show *= clamp((float)(5000L - open) / 250.0F);
            float a = clamp(this.alpha * show);
            float gw = 800.0F * u;
            float gh = 504.0F * u;
            Draw.rect(this.ox, this.oy, gw, gh, ColorUtil.applyOpacity(-16777216, 0.45F * a), 14.0F * u);
            Runnable dismiss = () -> {
               this.anticheatDialog = false;
               GuiSounds.expand(false);
            };
            this.regions.add(new Menu.Region(this.ox, this.oy, gw, gh, 0, dismiss));
            this.regions.add(new Menu.Region(this.ox, this.oy, gw, gh, 1, dismiss));
            float pw = 268.0F * u;
            float ph = 132.0F * u;
            float px = this.ox + (gw - pw) * 0.5F;
            float py = this.oy + (gh - ph) * 0.5F + 10.0F * (1.0F - show) * u;
            this.pill(px, py, pw, ph, u, a);
            this.regions.add(new Menu.Region(px, py, pw, ph, 0, () -> {}));
            float left = 1.0F - clamp((float)open / 5000.0F);
            float barW = (pw - 36.0F * u) * left;
            Draw.rect(px + 18.0F * u, py, pw - 36.0F * u, 1.5F * u, ColorUtil.applyOpacity(-1, a * 0.06F), 1.0F * u);
            if (barW > 0.5F * u) {
               Draw.rect(px + 18.0F * u, py, barW, 1.5F * u, ColorUtil.applyOpacity(warningRed(0.35F, 0.6F), a * 0.9F), 1.0F * u);
            }

            int red = ColorUtil.applyOpacity(warningRed(0.3F, 0.9F), a);
            float disc = 30.0F * u;
            float discX = px + (pw - disc) * 0.5F;
            float discY = py + 14.0F * u;
            Draw.rect(discX, discY, disc, disc, ColorUtil.applyOpacity(-2413788, a * 0.16F), disc * 0.5F);
            float icon = 16.0F * u;
            Draw.antialiasedTexture(WARNING_ICON, discX + (disc - icon) * 0.5F, discY + (disc - icon) * 0.5F - 0.5F * u, icon, icon, red);
            String question = "Is the anti-cheat off?";
            float qs = 15.0F * u;
            float qw = Fonts.inter_medium.getWidth(question, qs);
            this.text(Fonts.inter_medium, question, px + (pw - qw) * 0.5F, discY + disc + 8.0F * u, qs, red);
            String hint = "Shows the ANTI-CHEAT OFF section in Donut";
            float hs = 10.5F * u;
            float hw = Fonts.inter_medium.getWidth(hint, hs);
            this.text(Fonts.inter_medium, hint, px + (pw - hw) * 0.5F, discY + disc + 27.0F * u, hs, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a));
            float bw = 104.0F * u;
            float bh = 26.0F * u;
            float by = py + ph - bh - 14.0F * u;
            float noX = px + pw * 0.5F - bw - 5.0F * u;
            float yesX = px + pw * 0.5F + 5.0F * u;
            this.dialogButton(noX, by, bw, bh, "No", false, a);
            this.dialogButton(yesX, by, bw, bh, "Yes", true, a);
         }
      }
   }

   private void dialogButton(float x, float y, float w, float h, String label, boolean yes, float a) {
      float u = this.unit;
      boolean hover = this.cornerButton(x, y, w, h);
      float r = h * 0.5F;
      if (yes) {
         Draw.rect(x, y, w, h, ColorUtil.applyOpacity(-3660257, a * (hover ? 1.0F : 0.85F)), r);
      } else {
         Draw.rect(x, y, w, h, ColorUtil.applyOpacity(-1, a * (hover ? 0.12F : 0.06F)), r);
         Draw.outline(x, y, w, h, 1.0F * u, ColorUtil.applyOpacity(-1, a * (hover ? 0.3F : 0.14F)), r);
      }

      float size = 13.0F * u;
      float lw = Fonts.inter_medium.getWidth(label, size);
      this.text(Fonts.inter_medium, label, x + (w - lw) * 0.5F, y + (h - size) * 0.5F + 1.0F * u, size, ColorUtil.applyOpacity(-1, a));
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         ClickGui gui = Client.get().moduleManager().get(ClickGui.class);
         if (gui != null) {
            gui.anticheatOff.set(yes);
         }

         this.anticheatDialog = false;
         GuiSounds.toggle(yes);
      }));
   }

   private boolean cornerButton(float bx, float by, float bw, float bh) {
      return this.mouseX >= bx && this.mouseX <= bx + bw && this.mouseY >= by && this.mouseY <= by + bh;
   }

   private void focusSearch() {
      if (!this.searchFocused) {
         String caretText = this.search.isEmpty() ? "Search" : this.search;
         this.caretAnim.resetSmooth(Math.min(246.0F * this.unit, Fonts.inter_medium.getWidth(caretText, 13.0F * this.unit)));
      }

      this.searchFocused = true;
   }

   private static float backOut(float value) {
      float t = value - 1.0F;
      return 1.0F + 2.70158F * t * t * t + 1.70158F * t * t;
   }

   private static float cubicOut(float value) {
      float t = 1.0F - clamp(value);
      return 1.0F - t * t * t;
   }

   private static Module effectModule(String type) {
      return (Module)(switch (type) {
         case "Hat" -> ChinaHat.getInstance();
         case "Wings" -> (Wings)Instance.get(Wings.class);
         default -> null;
      });
   }

   private static Identifier effectIcon(String type) {
      return Identifier.of("client", type.equals("Hat") ? "textures/cosmetic_icons/china_hat.png" : "textures/cosmetic_icons/wings.png");
   }

   private void drawModelPreview(String model, float x, float y, float size, float clipY, float clipH) {
      if (this.overlayContext != null) {
         float s = this.scaleFix;
         int x1 = Math.round(x * s);
         int y1 = Math.round(y * s);
         int x2 = Math.round((x + size) * s);
         int y2 = Math.round((y + size) * s);
         int cy1 = Math.max(y1, Math.round(clipY * s));
         int cy2 = Math.min(y2, Math.round((clipY + clipH) * s));
         if (cy2 > cy1) {
            this.overlayContext.enableScissor(x1, cy1, x2, cy2);
            this.drawingTile = true;

            try {
               this.drawMenuPlayer(model, false, x1, y1, x2, y2);
            } catch (Throwable var18) {
            } finally {
               this.drawingTile = false;
               this.overlayContext.disableScissor();
            }
         }
      }
   }

   private void drawMenuPlayer(String model, boolean wearing, int x1, int y1, int x2, int y2) {
      if (this.menuSkin == null) {
         this.menuSkin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
      }

      PlayerEntityRenderState state = this.menuPlayers.computeIfAbsent((wearing ? "+" : "-") + (model == null ? "" : model), key -> {
         PlayerEntityRenderState fresh = new PlayerEntityRenderState();
         fresh.entityType = EntityType.PLAYER;
         fresh.id = wearing ? -2 : -3;
         fresh.width = 0.6F;
         fresh.height = 1.8F;
         fresh.standingEyeHeight = 1.62F;
         fresh.baseScale = 1.0F;
         fresh.ageScale = 1.0F;
         fresh.light = 15728880;
         fresh.outlineColor = 0;
         fresh.pose = EntityPose.STANDING;
         fresh.hatVisible = fresh.jacketVisible = fresh.leftPantsLegVisible = fresh.rightPantsLegVisible = true;
         fresh.leftSleeveVisible = fresh.rightSleeveVisible = true;
         fresh.capeVisible = false;
         fresh.mainArm = Arm.RIGHT;
         ((ICustomPlayerModelState)fresh).goobaa$setCustomModel(model != null, model == null ? "" : model);
         return fresh;
      });
      state.skinTextures = this.menuSkin.get();
      this.placePreviewPlayer(state, x1, y1, x2, y2);
   }

   private void drawWornPlayer(int x1, int y1, int x2, int y2) {
      if (mc.getEntityRenderDispatcher().getRenderer(mc.player).getAndUpdateRenderState(mc.player, 1.0F) instanceof PlayerEntityRenderState state) {
         state.id = -2;
         state.light = 15728880;
         state.outlineColor = 0;
         state.shadowPieces.clear();
         state.relativeHeadYaw = 0.0F;
         state.pitch = 0.0F;
         state.playerName = null;
         state.displayName = null;
         if (CustomModels.previewModel == null) {
            CustomModels models = Client.get().moduleManager().get(CustomModels.class);
            boolean shown = models != null && models.isEnabled();
            ((ICustomPlayerModelState)state).goobaa$setCustomModel(shown, shown ? models.getModelName() : "");
         }

         this.placePreviewPlayer(state, x1, y1, x2, y2);
      }
   }

   private void updatePreviewSpin() {
      float delta = this.frameDelta;
      if (this.closing) {
         this.previewDragging = false;
      }

      this.previewBlend = Math.min(1.0F, this.previewBlend + delta * 4.0F);
      this.previewZoom = this.previewZoom + (this.previewZoomTarget - this.previewZoom) * Math.min(1.0F, delta * 10.0F);
      Emote emote = Emote.byName(this.previewEmote);
      if (emote != null && this.previewEmotePlaying) {
         this.previewEmoteTime = (this.previewEmoteTime + delta) % emote.duration();
      }

      boolean emoting = emote != null && (this.previewEmotePlaying || this.previewEmoteTime > 0.0F);
      if (this.previewDragging) {
         float turn = -(this.mouseX - this.previewLastX) / this.unit * 1.1F;
         if (this.dragTurnsBot) {
            this.botAngle = (this.botAngle + turn) % 360.0F;
         } else {
            this.previewAngle += turn;
         }

         this.previewStraighten = false;
         this.previewTilt = Math.max(-70.0F, Math.min(70.0F, this.previewTilt - (this.mouseY - this.previewLastY) / this.unit * 0.6F));
         this.previewLastX = this.mouseX;
         this.previewLastY = this.mouseY;
         if (delta > 0.0F) {
            this.previewSpeed = this.previewSpeed + (turn / delta - this.previewSpeed) * 0.35F;
         }
      } else {
         boolean calm = this.calmPreview();
         this.previewSpeed = this.previewSpeed + ((!emoting && !calm ? 25.714285F : 0.0F) - this.previewSpeed) * Math.min(1.0F, delta * 2.5F);
         this.previewAngle = this.previewAngle + this.previewSpeed * delta;
         if (this.previewStraighten || calm) {
            this.previewAngle = this.previewAngle - MathHelper.wrapDegrees(this.previewAngle) * Math.min(1.0F, delta * 8.0F);
         }

         this.previewTilt = this.previewTilt - this.previewTilt * Math.min(1.0F, delta * 2.0F);
      }

      this.previewAngle %= 360.0F;
   }

   private float previewYaw() {
      return 180.0F + this.previewAngle;
   }

   private boolean calmPreview() {
      return this.cosmeticSection >= 0 && COSMETIC_SECTIONS[this.cosmeticSection].equals("Model");
   }

   private Quaternionf previewCamera() {
      return new Quaternionf().rotateX((float)Math.toRadians(8.0F + this.previewTilt));
   }

   private void addPreviewDrag(float x, float y, float w, float h, boolean swaying) {
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         this.previewDragging = true;
         this.dragTurnsBot = swaying;
         this.previewSpeed = 0.0F;
         this.previewLastX = this.mouseX;
         this.previewLastY = this.mouseY;
      }));
   }

   private void placePreviewPlayer(PlayerEntityRenderState state, int x1, int y1, int x2, int y2) {
      float sway = 12.0F * (float)Math.sin((float)(System.currentTimeMillis() % 7000L) / 7000.0F * (float) (Math.PI * 2));
      if (state.id == -2) {
         state.bodyYaw = this.previewYaw() + (this.calmPreview() ? sway : 0.0F);
      } else {
         state.bodyYaw = 180.0F + (this.drawingTile ? 0.0F : this.botAngle) + sway;
      }

      float bottom = 0.0F;
      float top = 2.1F;
      ICustomPlayerModelState custom = (ICustomPlayerModelState)state;
      boolean emoting = state.id == -2 && (this.previewEmotePlaying || this.previewEmoteTime > 0.0F);
      custom.goobaa$setEmote(emoting ? this.previewEmote : null, this.previewEmoteTime);
      custom.goobaa$setEmoteBlend(this.previewEmoteFrom, this.previewEmoteFromTime, emoting ? this.previewBlend : 1.0F);
      if (emoting) {
         Emote.hideItems(state);
      }

      if (emoting) {
         top = Math.max(top, 2.4F);
      }

      float[] bounds = custom.goobaa$hasCustomModel() ? CustomPlayerModelRenderer.bounds(custom.goobaa$getCustomModel()) : null;
      if (bounds != null) {
         bottom = bounds[0];
         top = bounds[1];
      }

      float size = (y2 - y1) / (Math.max(0.5F, top - bottom) * 1.12F);
      Wings wings = Instance.get(Wings.class);
      if (state.id == -2 && wings != null && wings.showsInPreview()) {
         size = Math.min(size, (x2 - x1) / (2.9F * wings.size.getValue()));
      }

      if (state.id == -2) {
         size *= this.previewZoom;
      }

      Quaternionf camera = this.previewCamera();
      Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
      camera.conjugate();
      this.overlayContext.addEntity(state, size, new Vector3f(0.0F, (top + bottom) / 2.0F + 0.0625F, 0.0F), rotation, camera, x1, y1, x2, y2);
   }

   private void drawCosmetics(float x, float y, float w) {
      float h = 396.0F * this.unit;
      if (this.cosmeticSection < 0 || !COSMETIC_SECTIONS[this.cosmeticSection].equals("Emotes")) {
         this.previewEmote = null;
         this.previewEmotePlaying = false;
         this.previewEmoteTime = 0.0F;
      }

      Cosmetics cosmetics = Cosmetics.get();
      float tile = 112.0F;
      float tileH = 102.0F;
      float gap = 10.0F;
      float listW = w * 0.5F;
      float innerW = listW / this.unit - 40.0F;
      int perRow = Math.max(1, (int)((innerW + gap) / (tile + gap)));
      float tileW = (innerW - gap * (perRow - 1)) / perRow;
      float total = 0.0F;
      if (this.cosmeticSection < 0) {
         total = 0.0F;
      } else if (COSMETIC_SECTIONS[this.cosmeticSection].equals("Emotes") && this.emotePicking < 0) {
         total = 0.0F;
      } else {
         total = 34.0F + (float)Math.ceil((double)cosmeticCount(COSMETIC_SECTIONS[this.cosmeticSection]) / perRow) * (tileH + gap) + 8.0F;
      }

      this.maxScroll = Math.max(0.0F, total + 30.0F - 396.0F);
      this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
      this.scroll = this.smooth(this.scrollAnim, this.scrollTarget, 8.0F);
      float slide = (1.0F - this.content) * 30.0F * this.unit;
      float cursor = y + (14.0F - this.scroll) * this.unit + slide;
      this.cosmeticTileOrdinal = 0;
      Scissor.enable(x, y, listW, h, 2.0F);
      if (this.cosmeticSection < 0) {
         this.drawCosmeticSections(x, y, h, cursor, listW);
      }

      for (int s = 0; s < COSMETIC_SECTIONS.length; s++) {
         if (s == this.cosmeticSection) {
            if (COSMETIC_SECTIONS[s].equals("Emotes")) {
               this.drawEmotesPage(x, y, h, cursor, listW, perRow, tileW, tileH, gap);
            } else if (COSMETIC_SECTIONS[s].equals("Model")) {
               this.drawModelSection(x, y, h, cursor, perRow, tileW, tileH, gap);
            } else {
               List<CosmeticRegistry.Entry> entries = CosmeticRegistry.entries(COSMETIC_SECTIONS[s]);
               boolean pets = COSMETIC_SECTIONS[s].equals("Pet");
               Module effect = effectModule(COSMETIC_SECTIONS[s]);
               Identifier effectIcon = effectIcon(COSMETIC_SECTIONS[s]);
               int sectionIndex = s;
               int skinPets = pets ? GoobaaPet.SKIN_OWNERS.size() : 0;
               String[] skinPetNames = GoobaaPet.SKIN_OWNERS.keySet().toArray(new String[0]);
               int extra = skinPets + (effect != null ? 1 : 0);
               int count = entries.size() + extra;
               this.drawCosmeticBack(COSMETIC_TITLES[s], x, y, cursor);
               cursor += 34.0F * this.unit;
               if (count == 0) {
                  this.text(
                     Fonts.inter_medium,
                     "Not added yet",
                     x + 20.0F * this.unit,
                     cursor + 6.0F * this.unit,
                     13.0F * this.unit,
                     this.contentFade(ColorUtil.applyOpacity(XmasTheme.muted(-9276551), this.cosmeticTextFade()))
                  );
               } else {
                  for (int i = 0; i < count; i++) {
                     int col = i % perRow;
                     int row = i / perRow;
                     float tx = x + (20.0F + col * (tileW + gap)) * this.unit;
                     float ty = cursor + row * (tileH + gap) * this.unit;
                     float tw = tileW * this.unit;
                     float th = tileH * this.unit;
                     if (!(ty + th < y) && !(ty > y + h)) {
                        if (i < skinPets) {
                           String petName = skinPetNames[i];
                           this.drawCosmeticTile(
                              -1 - i,
                              petName,
                              cosmetics != null && cosmetics.isSkinPet(petName),
                              (ix, iy, size, color) -> this.drawModelPreview(GoobaaPet.previewModel(petName), ix, iy, size, y, h),
                              cosmetics == null ? null : () -> {
                                 cosmetics.toggleSkinPet(petName);
                                 GuiSounds.toggle(cosmetics.isSkinPet(petName));
                              },
                              tx,
                              ty,
                              tw,
                              th,
                              y,
                              h
                           );
                        } else if (effect != null && i == 0) {
                           this.drawCosmeticTile(
                              -200 - sectionIndex,
                              effect.getBigName(),
                              effect.isEnabled(),
                              (ix, iy, size, color) -> RenderUtil.Images.sharpTexture(effectIcon, ix, iy, size, size, 0.0F, 0.0F, 1.0F, 1.0F, color, 0.0F),
                              () -> {
                                 effect.setEnabled(!effect.isEnabled(), false);
                                 GuiSounds.toggle(effect.isEnabled());
                              },
                              tx,
                              ty,
                              tw,
                              th,
                              y,
                              h
                           );
                           if (ty + th > y && ty < y + h) {
                              float right = tx + tw;
                              this.regions
                                 .add(
                                    new Menu.Region(
                                       tx, Math.max(ty, y), tw, Math.min(ty + th, y + h) - Math.max(ty, y), 1, () -> this.openSettings(effect, right, ty)
                                    )
                                 );
                           }
                        } else {
                           CosmeticRegistry.Entry entry = entries.get(i - extra);
                           this.drawCosmeticTile(
                              entry.index(),
                              entry.name(),
                              cosmetics != null && cosmetics.isSelected(entry),
                              (ix, iy, size, color) -> RenderUtil.Images.sharpTexture(entry.icon(), ix, iy, size, size, 0.0F, 0.0F, 1.0F, 1.0F, color, 0.0F),
                              cosmetics == null ? null : () -> {
                                 cosmetics.toggle(entry);
                                 GuiSounds.toggle(cosmetics.isSelected(entry));
                              },
                              tx,
                              ty,
                              tw,
                              th,
                              y,
                              h
                           );
                        }
                     }
                  }

                  cursor += ((float)Math.ceil((double)count / perRow) * (tileH + gap) + 8.0F) * this.unit;
               }
            }
         }
      }

      Scissor.disable();
      this.drawCosmeticPreview(x + listW + 4.0F * this.unit, y + 14.0F * this.unit + slide, w - listW - 24.0F * this.unit, h - 28.0F * this.unit);
   }

   private static int cosmeticCount(String type) {
      if (type.equals("Model")) {
         return MODEL_NAMES.length;
      } else {
         return type.equals("Emotes")
            ? Emote.names().length
            : CosmeticRegistry.entries(type).size() + (type.equals("Pet") ? GoobaaPet.SKIN_OWNERS.size() : 0) + (effectModule(type) != null ? 1 : 0);
      }
   }

   private void openCosmeticSection(int section) {
      if (section < 0 && this.emotePicking >= 0) {
         this.emotePicking = -1;
         section = this.cosmeticSection;
      }

      this.cosmeticSection = section;
      this.scrollTarget = 0.0F;
      this.scrollAnim.resetSmooth(0.0F);
      this.entranceStarted = System.nanoTime();
      GuiSounds.expand(section >= 0);
   }

   private void drawCosmeticSections(float x, float y, float h, float cursor, float listW) {
      float u = this.unit;
      float gap = 6.0F * u;
      int rows = COSMETIC_SECTIONS.length;
      float rowH = Math.min(50.0F * u, (h - 28.0F * u - gap * (rows - 1)) / rows);

      for (int s = 0; s < rows; s++) {
         this.drawCosmeticSectionRow(s, x + 20.0F * u, cursor + s * (rowH + gap), listW - 40.0F * u, rowH, y, h);
      }
   }

   private void drawCosmeticSectionRow(int section, float x, float y, float w, float h, float clipY, float clipH) {
      float u = this.unit;
      boolean hovered = this.mouseX >= x
         && this.mouseX <= x + w
         && this.mouseY >= y
         && this.mouseY <= y + h
         && this.mouseY >= clipY
         && this.mouseY <= clipY + clipH;
      ru.avdeeeeeva.utils.animation.Animation hoverAnimation = this.cosmeticHover
         .computeIfAbsent(-300 - section, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
      float hover = this.animate(hoverAnimation, hovered ? 1.0F : 0.0F, 10.0F, Easings.SINE_OUT);
      long nowNanos = this.closing ? this.transitionStarted : System.nanoTime();
      int ordinal = this.cosmeticTileOrdinal++;
      float reveal = cubicOut(clamp(((float)(nowNanos - this.entranceStarted) / 1.0E9F - ordinal * 0.03F) / 0.3F));
      float rowX = x + (1.0F - reveal) * 14.0F * u + hover * 3.0F * u;
      this.pill(rowX, y, w, h, u, clamp(this.innerAlpha() * this.content * reveal));
      if (hover > 0.01F) {
         Draw.rect(rowX, y, w, h, this.contentFade(ColorUtil.applyOpacity(accent(), 0.12F * hover * reveal)), 12.0F * u);
      }

      int textColor = ColorUtil.interpolateColor2(-3223598, -1, hover);
      float icon = h - 20.0F * u;
      Identifier iconId = Identifier.of("client", "textures/cosmetic_icons/" + COSMETIC_ICONS[section] + ".png");
      Draw.antialiasedTexture(
         iconId,
         rowX + 12.0F * u,
         y + (h - icon) * 0.5F,
         icon,
         icon,
         this.contentFade(ColorUtil.applyOpacity(ColorUtil.interpolateColor2(FontPipeline.textTheme(-3223598), accent(), hover), reveal))
      );
      float ts = 14.0F * u;
      this.text(
         Fonts.inter_medium,
         COSMETIC_TITLES[section],
         rowX + 24.0F * u + icon,
         y + (h - ts) * 0.5F + 1.0F * u,
         ts,
         this.contentFade(ColorUtil.applyOpacity(textColor, reveal))
      );
      float arrow = 11.0F * u;
      float arrowX = rowX + w - 12.0F * u - arrow;
      Draw.texture(
         BACK_ICON,
         arrowX,
         y + (h - arrow) * 0.5F,
         arrow,
         arrow,
         1.0F,
         0.0F,
         0.0F,
         1.0F,
         this.contentFade(ColorUtil.applyOpacity(FontPipeline.textTheme(XmasTheme.muted(-9276551)), reveal)),
         1.0F,
         0.0F
      );
      int count = cosmeticCount(COSMETIC_SECTIONS[section]);
      String detail = count == 0 ? "Not added yet" : String.valueOf(count);
      float ds = 12.0F * u;
      this.text(
         Fonts.inter_medium,
         detail,
         arrowX - 8.0F * u - Fonts.inter_medium.getWidth(detail, ds),
         y + (h - ds) * 0.5F + 1.0F * u,
         ds,
         this.contentFade(ColorUtil.applyOpacity(XmasTheme.muted(-9276551), reveal))
      );
      if (reveal > 0.15F) {
         this.regions.add(new Menu.Region(x, y, w, h, 0, () -> this.openCosmeticSection(section)));
      }
   }

   private void selectEmote(String name) {
      boolean showing = this.previewEmotePlaying || this.previewEmoteTime > 0.0F;
      this.previewEmoteFrom = showing ? this.previewEmote : null;
      this.previewEmoteFromTime = this.previewEmoteTime;
      this.previewBlend = showing ? 0.0F : 1.0F;
      this.previewEmote = name;
      this.previewEmoteTime = 0.0F;
      if (Emote.byName(name) == null) {
         this.previewEmotePlaying = false;
      }
   }

   private void drawEmotesPage(float x, float y, float h, float cursor, float listW, int perRow, float tileW, float tileH, float gap) {
      Emotes emotes = Emotes.getInstance();
      if (emotes != null) {
         float u = this.unit;
         if (this.emotePicking >= 0) {
            int slot = this.emotePicking;
            this.drawCosmeticBack("Slot " + (slot + 1), x, y, cursor);
            cursor += 34.0F * u;
            String[] names = Emote.names();

            for (int i = 0; i < names.length; i++) {
               String name = names[i];
               float tx = x + (20.0F + i % perRow * (tileW + gap)) * u;
               float ty = cursor + i / perRow * (tileH + gap) * u;
               if (!(ty + tileH * u < y) && !(ty > y + h)) {
                  this.drawCosmeticTile(
                     -400 - i, name, name.equals(emotes.slots[slot].getValue()), (ix, iy, size, color) -> this.drawEmoteBody(name, ix, iy, size, y, h), () -> {
                        emotes.slots[slot].set(name);
                        this.selectEmote(name);
                        GuiSounds.toggle(true);
                        this.openCosmeticSection(-1);
                     }, tx, ty, tileW * u, tileH * u, y, h
                  );
               }
            }
         } else {
            this.drawCosmeticBack("Emotes", x, y, cursor);
            cursor += 34.0F * u;
            float rowX = x + 20.0F * u;
            float rowW = listW - 40.0F * u;
            float rowH = 34.0F * u;
            float rowGap = 4.0F * u;
            this.drawEmoteKeyRow("Wheel Key", emotes.wheelKey, emotes, rowX, cursor, rowW, rowH);

            for (int slot = 0; slot < 8; slot++) {
               this.drawEmoteRow(emotes, slot, rowX, cursor + (slot + 1) * (rowH + rowGap), rowW, rowH, y, h);
            }
         }
      }
   }

   private void drawEmoteRow(Emotes emotes, int slot, float x, float y, float w, float h, float clipY, float clipH) {
      float u = this.unit;
      String name = emotes.slots[slot].getValue();
      float fade = this.cosmeticTextFade();
      this.pill(x, y, w, h, u, clamp(this.innerAlpha() * this.content * fade));
      boolean picked = name.equals(this.previewEmote);
      if (picked) {
         Draw.rect(x, y, w, h, this.contentFade(ColorUtil.applyOpacity(accent(), 0.22F * fade)), 12.0F * u);
      }

      this.drawEmoteBody(name, x + 6.0F * u, y + 2.0F * u, h - 4.0F * u, clipY, clipH);
      float ts = 13.0F * u;
      this.text(
         Fonts.inter_medium,
         name,
         x + h + 12.0F * u,
         y + (h - ts) * 0.5F + 1.0F * u,
         ts,
         this.contentFade(ColorUtil.applyOpacity(picked ? -1 : -3223598, fade))
      );
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         this.selectEmote(name);
         GuiSounds.toggle(true);
      }));
      float keyW = this.drawEmoteKey(emotes.slotKeys[slot], emotes, x + w - 12.0F * u, y, h);
      String change = "Change";
      float cs = 12.0F * u;
      float cw = Fonts.inter_medium.getWidth(change, cs);
      float cx = x + w - 12.0F * u - keyW - 14.0F * u - cw;
      boolean over = this.mouseX >= cx && this.mouseX <= cx + cw && this.mouseY >= y && this.mouseY <= y + h;
      this.text(
         Fonts.inter_medium,
         change,
         cx,
         y + (h - cs) * 0.5F + 1.0F * u,
         cs,
         this.contentFade(ColorUtil.applyOpacity(over ? accent() : XmasTheme.muted(-9276551), fade))
      );
      this.regions.add(new Menu.Region(cx - 4.0F * u, y, cw + 8.0F * u, h, 0, () -> {
         this.emotePicking = slot;
         this.scrollTarget = 0.0F;
         this.scrollAnim.resetSmooth(0.0F);
         this.entranceStarted = System.nanoTime();
         GuiSounds.expand(true);
      }));
   }

   private void drawEmoteKeyRow(String label, BindSetting bind, Module owner, float x, float y, float w, float h) {
      float u = this.unit;
      float fade = this.cosmeticTextFade();
      this.pill(x, y, w, h, u, clamp(this.innerAlpha() * this.content * fade));
      float ts = 13.0F * u;
      this.text(Fonts.inter_medium, label, x + 12.0F * u, y + (h - ts) * 0.5F + 1.0F * u, ts, this.contentFade(ColorUtil.applyOpacity(-3223598, fade)));
      this.drawEmoteKey(bind, owner, x + w - 12.0F * u, y, h);
   }

   private float drawEmoteKey(BindSetting bind, Module owner, float right, float y, float h) {
      float u = this.unit;
      float ks = 12.0F * u;
      boolean listening = this.bindSetting == bind;
      String value = listening ? "..." : keyName(bind.getValue());
      float kw = Fonts.inter_medium.getWidth(value, ks);
      float kx = right - kw;
      this.text(
         Fonts.inter_medium,
         value,
         kx,
         y + (h - ks) * 0.5F + 1.0F * u,
         ks,
         this.contentFade(ColorUtil.applyOpacity(listening ? accent() : -6513496, this.cosmeticTextFade()))
      );
      this.regions.add(new Menu.Region(kx - 4.0F * u, y, kw + 8.0F * u, h, 0, () -> {
         this.bindSetting = bind;
         this.bindOwner = owner;
         this.searchFocused = false;
         this.editing = null;
         GuiSounds.bindStart();
      }));
      return kw;
   }

   private void drawEmoteBody(String name, float x, float y, float size, float clipY, float clipH) {
      Emote emote = Emote.byName(name);
      if (emote != null) {
         Draw.antialiasedTexture(
            emote.icon(), x, y, size, size, this.contentFade(ColorUtil.applyOpacity(FontPipeline.textTheme(-2697506), this.cosmeticTextFade()))
         );
      }
   }

   private float cosmeticTextFade() {
      long now = this.closing ? this.transitionStarted : System.nanoTime();
      return cubicOut(clamp((float)(now - this.entranceStarted) / 1.0E9F / 0.35F));
   }

   private void drawCosmeticBack(String title, float x, float clipY, float cursor) {
      float u = this.unit;
      float size = 18.0F * u;
      float ax = x + 20.0F * u;
      float ts = 18.0F * u;
      float textX = ax + size + 8.0F * u;
      float rowH = 30.0F * u;
      boolean over = this.mouseX >= ax
         && this.mouseX <= textX + Fonts.inter_medium.getWidth(title, ts)
         && this.mouseY >= cursor
         && this.mouseY <= cursor + rowH;
      int tint = ColorUtil.applyOpacity(over ? accent() : FontPipeline.textTheme(-3223598), this.cosmeticTextFade());
      Draw.antialiasedTexture(BACK_ICON, ax, cursor + 6.0F * u, size, size, this.contentFade(tint));
      this.text(Fonts.inter_medium, title, textX, cursor + 6.0F * u, ts, this.contentFade(tint));
      if (cursor + rowH > clipY) {
         float top = Math.max(cursor, clipY);
         this.regions
            .add(new Menu.Region(ax, top, textX + Fonts.inter_medium.getWidth(title, ts) - ax, cursor + rowH - top, 0, () -> this.openCosmeticSection(-1)));
      }
   }

   private void drawCosmeticPreview(float x, float y, float w, float h) {
      float a = clamp(this.innerAlpha() * this.content);
      float radius = 10.0F * this.unit;
      this.drawSkyFrame(x, y, w, h, radius, a);
      this.addPreviewDrag(x, y, w, h, false);
      this.previewFrameX = x;
      this.previewFrameY = y;
      this.previewFrameW = w;
      this.previewFrameH = h;
      float button = 20.0F * this.unit;
      float buttonX = x + w - button - 9.0F * this.unit;
      float buttonY = y + 9.0F * this.unit;
      boolean showButton = Emote.byName(this.previewEmote) != null;
      boolean overButton = showButton && this.mouseX >= buttonX && this.mouseX <= buttonX + button && this.mouseY >= buttonY && this.mouseY <= buttonY + button;
      float buttonShow = this.smooth(this.playButtonShow, showButton ? 1.0F : 0.0F, 6.0F);
      float buttonPause = this.smooth(this.playButtonPause, this.previewEmotePlaying ? 1.0F : 0.0F, 8.0F);
      float buttonHover = this.smooth(this.playButtonHover, overButton ? 1.0F : 0.0F, 9.0F);
      if (buttonShow > 0.01F) {
         int tint = ColorUtil.interpolateColor2(-1, accent(), buttonHover);
         float grow = (0.9F + 0.1F * buttonShow) * button;
         float gx = buttonX + (button - grow) * 0.5F;
         float gy = buttonY + (button - grow) * 0.5F;
         Draw.antialiasedTexture(EMOTE_PLAY, gx, gy, grow, grow, ColorUtil.applyOpacity(tint, a * buttonShow * (1.0F - buttonPause)));
         Draw.antialiasedTexture(EMOTE_PAUSE, gx, gy, grow, grow, ColorUtil.applyOpacity(tint, a * buttonShow * buttonPause));
      }

      if (showButton) {
         this.regions.add(new Menu.Region(buttonX, buttonY, button, button, 0, () -> {
            this.previewEmotePlaying = !this.previewEmotePlaying;
            if (this.previewEmotePlaying) {
               this.previewStraighten = true;
               if (this.previewEmoteTime <= 0.0F) {
                  this.previewEmoteFrom = null;
                  this.previewBlend = 0.0F;
               }
            }

            GuiSounds.toggle(this.previewEmotePlaying);
         }));
      }

      if (this.overlayContext != null && !(a < 0.55F) && !this.anticheatDialog) {
         float s = this.scaleFix;
         int x1 = Math.round(x * s);
         int y1 = Math.round(y * s);
         int x2 = Math.round((x + w) * s);
         int y2 = Math.round((y + h) * s);
         this.overlayContext.enableScissor(x1, y1, x2, y2);

         try {
            if (mc.player == null) {
               CustomModels models = Client.get().moduleManager().get(CustomModels.class);
               this.drawMenuPlayer(models != null && models.isEnabled() ? models.getModelName() : null, true, x1, y1, x2, y2);
            } else {
               this.drawWornPlayer(x1, y1, x2, y2);
            }
         } catch (Throwable var24) {
         } finally {
            this.overlayContext.disableScissor();
         }
      }
   }

   private void drawModelSection(float x, float y, float h, float cursor, int perRow, float tileW, float tileH, float gap) {
      CustomModels models = Client.get().moduleManager().get(CustomModels.class);
      this.drawCosmeticBack(COSMETIC_TITLES[0], x, y, cursor);
      cursor += 34.0F * this.unit;

      for (int i = 0; i < MODEL_NAMES.length; i++) {
         String name = MODEL_NAMES[i];
         float tx = x + (20.0F + i % perRow * (tileW + gap)) * this.unit;
         float ty = cursor + i / perRow * (tileH + gap) * this.unit;
         float tw = tileW * this.unit;
         float th = tileH * this.unit;
         if (!(ty + th < y) && !(ty > y + h)) {
            boolean worn = models != null && models.isEnabled() && name.equals(models.models.getValue());
            this.drawCosmeticTile(
               -100 - i, name, worn, (ix, iy, size, color) -> this.drawModelPreview(name, ix, iy, size, y, h), models == null ? null : () -> {
                  if (models.isEnabled() && name.equals(models.models.getValue())) {
                     models.setEnabled(false, false);
                  } else {
                     models.models.set(name);
                     if (!models.isEnabled()) {
                        models.setEnabled(true, false);
                     }
                  }

                  GuiSounds.toggle(models.isEnabled());
               }, tx, ty, tw, th, y, h
            );
         }
      }
   }

   private void drawCosmeticTile(
      int hoverKey, String tileName, boolean selected, Menu.TileIcon iconDrawer, Runnable onClick, float x, float y, float w, float h, float clipY, float clipH
   ) {
      boolean hovered = this.mouseX >= x
         && this.mouseX <= x + w
         && this.mouseY >= y
         && this.mouseY <= y + h
         && this.mouseY >= clipY
         && this.mouseY <= clipY + clipH;
      ru.avdeeeeeva.utils.animation.Animation hoverAnimation = this.cosmeticHover
         .computeIfAbsent(hoverKey, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
      float hover = this.animate(hoverAnimation, hovered ? 1.0F : 0.0F, 10.0F, Easings.SINE_OUT);
      ru.avdeeeeeva.utils.animation.Animation selectionAnimation = this.cosmeticSelection
         .computeIfAbsent(hoverKey, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(selected ? 1.0F : 0.0F));
      float selection = this.animate(selectionAnimation, selected ? 1.0F : 0.0F, 10.0F, Easings.SINE_OUT);
      float r = 12.0F * this.unit;
      int accent = accent();
      long nowNanos = this.closing ? this.transitionStarted : System.nanoTime();
      int ordinal = this.cosmeticTileOrdinal++;
      float enter = clamp(((float)(nowNanos - this.entranceStarted) / 1.0E9F - ordinal * 0.03F) / 0.35F);
      float reveal = cubicOut(enter);
      Boolean wasSelected = this.cosmeticLastSelected.put(hoverKey, selected);
      if (wasSelected != null && wasSelected != selected) {
         this.cosmeticPulse.put(hoverKey, System.currentTimeMillis());
      }

      Long pulseAt = this.cosmeticPulse.get(hoverKey);
      float pulse = 0.0F;
      if (pulseAt != null) {
         float p = clamp((float)(System.currentTimeMillis() - pulseAt) / 380.0F);
         if (p >= 1.0F) {
            this.cosmeticPulse.remove(hoverKey);
         } else {
            pulse = 1.0F - p;
         }
      }

      float scale = (0.86F + 0.14F * backOut(enter)) * (1.0F + 0.05F * (float)Math.sin(Math.PI * (1.0F - pulse)) * (pulse > 0.0F ? 1.0F : 0.0F));
      float cx = x + w * 0.5F;
      float cy = y + h * 0.5F;
      w *= scale;
      h *= scale;
      x = cx - w * 0.5F;
      y = cy - h * 0.5F + (1.0F - reveal) * 16.0F * this.unit;
      float savedCardAlpha = this.cardAlpha;
      this.cardAlpha = savedCardAlpha * reveal;
      float lift = hover * 2.0F * this.unit;
      this.pill(x, y - lift, w, h, this.unit, clamp(this.innerAlpha() * this.content * reveal));
      if (pulse > 0.0F) {
         Draw.outline(x, y - lift, w, h, Math.max(1.0F, 1.5F * this.unit), this.contentFade(ColorUtil.applyOpacity(accent, 0.8F * pulse)), r);
      }

      if (hover > 0.01F) {
         Draw.rect(x, y - lift, w, h, this.contentFade(ColorUtil.applyOpacity(-1, 0.06F * hover)), r);
      }

      if (selection > 0.001F) {
         Draw.rect(x, y - lift, w, h, this.contentFade(ColorUtil.applyOpacity(accent, 0.28F * selection)), r);
      }

      float icon = Math.min(w - 20.0F * this.unit, h - 34.0F * this.unit) * (0.92F + 0.08F * hover);
      float ix = x + (w - icon) * 0.5F;
      float iy = y - lift + 8.0F * this.unit + (h - 34.0F * this.unit - icon) * 0.5F;
      iconDrawer.draw(ix, iy, icon, this.contentFade(-1));
      float size = 13.0F * this.unit;
      String name = tileName;
      float maxW = w - 10.0F * this.unit;
      if (Fonts.inter_medium.getWidth(tileName, size) > maxW) {
         String base = tileName;

         while (base.length() > 1 && Fonts.inter_medium.getWidth(base + "...", size) > maxW) {
            base = base.substring(0, base.length() - 1);
         }

         name = base.stripTrailing() + "...";
      }

      float nw = Fonts.inter_medium.getWidth(name, size);
      this.text(
         Fonts.inter_medium,
         name,
         x + (w - nw) * 0.5F,
         y - lift + h - 22.0F * this.unit,
         size,
         this.contentFade(
            ColorUtil.applyOpacity(ColorUtil.interpolateColor2(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), -3223598, hover), -1, selection), reveal)
         )
      );
      if (onClick != null && y + h > clipY && y < clipY + clipH && reveal > 0.15F) {
         this.regions.add(new Menu.Region(x, Math.max(y, clipY), w, Math.min(y + h, clipY + clipH) - Math.max(y, clipY), 0, onClick));
      }

      this.cardAlpha = savedCardAlpha;
   }

   private void drawScroll(float x, float y, float w) {
      if (this.displayed == Category.COSMETICS && this.search.isBlank()) {
         this.drawCosmetics(x, y, w);
      } else if (this.displayed == Category.FRIENDS && this.search.isBlank()) {
         this.drawFriends(x, y, w);
      } else if (this.displayed == Category.CONFIGS && this.search.isBlank()) {
         this.drawConfigs(x, y, w);
      } else {
         float h = 396.0F * this.unit;
         this.focusedWidth = 0.0F;
         List<Menu.Section> sections = this.sections();
         float tallest = 0.0F;

         for (Menu.Section section : sections) {
            tallest += this.sectionHeight(section);
         }

         tallest = Math.max(0.0F, tallest - 8.0F);
         this.maxScroll = Math.max(0.0F, tallest - 396.0F);
         if (!Float.isFinite(this.scrollTarget)) {
            this.scrollTarget = 0.0F;
         }

         if (!Float.isFinite(this.scroll)) {
            this.scroll = 0.0F;
         }

         this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
         if (!this.closing) {
            this.scroll = this.scroll + (this.scrollTarget - this.scroll) * (1.0F - (float)Math.exp(-this.frameDelta * 10.0F));
         }

         if (Math.abs(this.scrollTarget - this.scroll) < 0.05F) {
            this.scroll = this.scrollTarget;
         }

         float colW = (w - 38.0F * this.unit) * 0.5F;
         float clipY = y - 6.0F * this.unit;
         float clipH = h + 12.0F * this.unit;
         Scissor.enable(x + 2.0F * this.unit, clipY, w - 4.0F * this.unit, clipH, 2.0F);
         Map<String, Integer> entranceOrder = new HashMap<>();
         int ordinal = 0;
         float sectionTop = -this.scroll;

         for (Menu.Section section : sections) {
            List<List<Menu.Group>> columns = section.columns();
            float start = sectionTop + this.sectionHeaderHeight(section);
            float[] positions = new float[]{start, start};
            int rows = Math.max(columns.get(0).size(), columns.get(1).size());

            for (int row = 0; row < rows; row++) {
               for (int column = 0; column < 2; column++) {
                  if (row < columns.get(column).size()) {
                     Menu.Group group = columns.get(column).get(row);
                     float height = this.cardHeight(group);
                     if (positions[column] + height > -6.0F && positions[column] < 402.0F) {
                        entranceOrder.put(group.key(), ordinal++);
                     }

                     positions[column] += height + 8.0F;
                  }
               }
            }

            sectionTop += this.sectionHeight(section);
         }

         int visibleIndex = 0;
         float sectionY = y - this.scroll * this.unit;

         for (Menu.Section section : sections) {
            float headerH = this.sectionHeaderHeight(section) * this.unit;
            if (headerH > 0.0F && sectionY + headerH > clipY && sectionY < clipY + clipH) {
               this.drawSectionHeader(x + 14.0F * this.unit, sectionY, w - 38.0F * this.unit, section.subcategory());
            }

            List<List<Menu.Group>> columns = section.columns();

            for (int index = 0; index < columns.size(); index++) {
               float colX = x + 14.0F * this.unit + index * (colW + 8.0F * this.unit);
               float cursor = sectionY + headerH;

               for (Menu.Group group : columns.get(index)) {
                  float cardH = this.cardHeight(group) * this.unit;
                  if (cursor + cardH > clipY && cursor < clipY + clipH) {
                     visibleIndex++;
                     float phase = clamp(
                        (
                              (float)((this.closing ? this.transitionStarted : System.nanoTime()) - this.entranceStarted) / 1.0E9F
                                 - entranceOrder.getOrDefault(group.key(), 0).intValue() * 0.045F
                           )
                           / 0.32F
                     );
                     float reveal = cubicOut(phase);
                     float pop = 0.88F + 0.12F * backOut(phase);
                     float cardW = colW * pop;
                     float cardX = colX + (colW - cardW) * 0.5F + (index == 0 ? -18.0F : 18.0F) * (1.0F - reveal) * this.unit;
                     float cardY = cursor + cardH * (1.0F - pop) * 0.5F + 24.0F * (1.0F - reveal) * this.unit;
                     this.cardAlpha = reveal;
                     int firstRegion = this.regions.size();
                     if (group.modules().getFirst() == this.focusedModule && this.focus > 0.001F) {
                        this.focusedX = cardX;
                        this.focusedY = cardY;
                        this.focusedWidth = cardW;
                        this.focusedScale = pop;
                     } else {
                        float baseUnit = this.unit;
                        this.unit *= pop;
                        this.drawCard(cardX, cardY, cardW, group);
                        this.unit = baseUnit;
                     }

                     if (reveal < 0.15F) {
                        this.regions.subList(firstRegion, this.regions.size()).clear();
                     } else {
                        this.clipRegions(firstRegion, x + 2.0F * this.unit, clipY, w - 4.0F * this.unit, clipH);
                     }
                  }

                  cursor += (this.cardHeight(group) + 8.0F) * this.unit;
               }
            }

            sectionY += this.sectionHeight(section) * this.unit;
         }

         this.cardAlpha = 1.0F;
         Scissor.disable();
         if (this.maxScroll > 0.0F) {
            float thumb = Math.max(28.0F, 156816.0F / tallest) * this.unit;
            float thumbY = y + (h - thumb) * this.scroll / this.maxScroll;
            this.scrollbarY = thumbY;
            this.scrollbarHeight = thumb;
            this.regions.add(new Menu.Region(this.ox + 784.0F * this.unit, thumbY, 12.0F * this.unit, thumb, 0, () -> {
               this.scrollbarDragging = true;
               this.scrollbarGrab = this.mouseY - this.scrollbarY;
            }));
            Draw.rect(this.ox + 788.0F * this.unit, thumbY, 3.0F * this.unit, thumb, this.contentFade(XmasTheme.muted(-9276551)), 1.5F * this.unit);
         }

         this.drawCanvasPanel(this.sideCanvas, this.sideCanvasModule, clamp(this.innerAlpha() * this.content));
         this.sideCanvas = null;
         this.sideCanvasModule = null;
         this.drawSkyGallery(this.galleryCanvas, clamp(this.innerAlpha() * this.content));
         this.galleryCanvas = null;
         this.galleryModule = null;
         if (visibleIndex == 0) {
            this.text(
               Fonts.inter_medium,
               "No modules found.",
               x + 26.0F * this.unit,
               y + 18.0F * this.unit,
               13.0F * this.unit,
               this.contentFade(XmasTheme.muted(-9276551))
            );
         }
      }
   }

   private void drawCard(float x, float y, float w, Menu.Group group) {
      Module module = group.modules().getFirst();
      float open = this.expandProgress(group);
      float base = cardBase(group);
      float h = this.cardHeight(group) * this.unit;
      this.pill(x, y, w, h, this.unit, clamp(this.innerAlpha() * this.content * this.cardAlpha));
      this.drawRow(x, y, w, h, module, 1.0F);
      if (open > 0.01F) {
         int firstSettingRegion = this.regions.size();
         Scissor.enable(x, y + base * this.unit, w, Math.max(0.0F, h - base * this.unit), 2.0F);
         List<Setting<?>> settings = new ArrayList<>();

         for (Setting<?> setting : module.getSettings()) {
            if (isSidePanel(setting)) {
               if (open > 0.5F) {
                  if (!(setting instanceof SkyGallerySetting) && !(setting instanceof AreaPanelSetting)) {
                     this.sideCanvas = setting;
                     this.sideCanvasModule = module;
                  } else {
                     this.galleryCanvas = setting;
                     this.galleryModule = module;
                  }
               }
            } else if (supported(setting)) {
               settings.add(setting);
            }
         }

         float cursor = 0.0F;
         int index = 0;

         for (Setting<?> settingx : settings) {
            float vis = this.settingProgress(settingx);
            float stagger = clamp(open * 1.5F - (settings.size() <= 1 ? 0.0F : (float)index / (settings.size() - 1)) * 0.5F);
            float offset = (1.0F - stagger) * 9.0F * this.unit;
            float rowY = y + (base + cursor * open + (1.0F - stagger) * 10.0F) * this.unit;
            if (vis > 0.01F) {
               float a = this.innerAlpha() * this.content * this.cardAlpha * stagger * vis;
               this.drawModalRow(x + offset, rowY, w - offset * 2.0F, settingx, a, stagger * vis);
            }

            cursor += (this.modalRowHeight(settingx) + 5.0F) * vis;
            index++;
         }

         this.clipRegions(firstSettingRegion, x, y + base * this.unit, w, Math.max(0.0F, h - base * this.unit));
         Scissor.disable();
      }

      if (this.settingsTarget == module) {
         this.modalX = x;
         this.modalWidth = w;
         this.modalY = y;
         this.modalH = h / this.unit;
         this.modalDrawHeight = h;
      }
   }

   private void drawRow(float x, float y, float w, float cardHeight, Module module, float reveal) {
      float u = this.unit;
      float h = 50.0F * u;
      boolean addFriends = module instanceof Friends;
      if (!addFriends) {
         this.regions.add(new Menu.Region(x, y, w, h, 0, () -> module.toggle()));
      }

      this.marquee(Fonts.inter_medium, module.getBigName(), x + 12.0F * u, y + 8.5F * u, w - 60.0F * u, 15.0F * u, this.contentFade(-3223598));
      if (module instanceof Friends) {
         this.drawFriendInput(x, y, w);
      } else {
         this.drawDescription(module, x, y, w, cardHeight);
      }

      ru.avdeeeeeva.utils.animation.Animation toggle = this.knobAnim
         .computeIfAbsent(module, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(key.isEnabled() ? 1.0F : 0.0F));
      float on = this.smooth(toggle, module.isEnabled() ? 1.0F : 0.0F, 3.2F);
      if (!addFriends) {
         this.drawSwitchBody(x + w - 42.0F * u, y + 10.0F * u, on, reveal, () -> module.toggle());
      }

      this.regions.add(new Menu.Region(x, y, w, h, 1, () -> {
         if (hasSettings(module)) {
            this.openSettings(module, x + w, y);
         }
      }));
   }

   private void drawFriendInput(float x, float y, float w) {
      float u = this.unit;
      float boxX = x + 10.0F * u;
      float boxY = y + 33.0F * u;
      float boxW = w - 20.0F * u;
      float boxH = 21.0F * u;
      float size = 13.0F * u;
      if (panelNow) {
         Draw.rect(boxX, boxY, boxW, boxH, this.contentFade(805306368), Math.min(9.0F * u, boxH * 0.5F));
      } else {
         this.pill(boxX, boxY, boxW, boxH, u, clamp(this.innerAlpha() * this.content * this.cardAlpha));
      }

      boolean empty = this.friendInput.isEmpty();
      float textX = boxX + 8.0F * u;
      float textY = boxY + (boxH - Fonts.inter_medium.getHeight(size)) * 0.5F;
      float plusX = boxX + boxW - boxH;
      float plusLen = 9.0F * u;
      float plusThick = Math.max(2.0F, 2.2F * u);
      float pcx = plusX + boxH * 0.5F;
      float pcy = boxY + boxH * 0.5F;
      int green = this.contentFade(empty ? -1722034581 : -10758549);
      Draw.rect(pcx - plusLen * 0.5F, pcy - plusThick * 0.5F, plusLen, plusThick, green, plusThick * 0.5F);
      Draw.rect(pcx - plusThick * 0.5F, pcy - plusLen * 0.5F, plusThick, plusLen, green, plusThick * 0.5F);
      Scissor.enable(boxX, boxY, boxW - boxH, boxH, 2.0F);
      this.text(Fonts.inter_medium, empty ? "Username" : this.friendInput, textX, textY, size, this.contentFade(empty ? XmasTheme.muted(-9276551) : -3223598));
      if (this.friendInputFocused && System.currentTimeMillis() / 530L % 2L == 0L) {
         float caretX = textX + (empty ? 0.0F : Fonts.inter_medium.getWidth(this.friendInput, size)) + 1.0F * u;
         Draw.rect(caretX, boxY + 5.0F * u, Math.max(1.0F, 1.5F * u), boxH - 10.0F * u, this.contentFade(accent()), 0.5F * u);
      }

      Scissor.disable();
      this.regions.add(new Menu.Region(boxX, boxY, boxW - boxH, boxH, 0, () -> {
         this.friendInputFocused = true;
         this.searchFocused = false;
      }));
      this.regions.add(new Menu.Region(plusX, boxY, boxH, boxH, 0, this::addTypedFriend));
   }

   private void saveTypedConfig() {
      String name = this.configInput.trim();
      if (!name.isEmpty()) {
         Client.get().configManager().saveNamedConfig(name, Client.get().configManager().exportConfig());
         GuiSounds.chipMulti(true);
      }

      this.configInput = "";
   }

   private void drawPillButton(float x, float y, float w, float h, String label, int color, Runnable action) {
      float u = this.unit;
      this.pill(x, y, w, h, u, clamp(this.innerAlpha() * this.content * this.cardAlpha));
      boolean hovered = this.mouseX >= x && this.mouseX <= x + w && this.mouseY >= y && this.mouseY <= y + h;
      float radius = Math.min(12.0F * u, h * 0.5F);
      if (hovered) {
         Draw.rect(x, y, w, h, this.contentFade(318767103), radius);
      }

      String pressKey = label + "@" + Math.round(x) + "," + Math.round(y);
      Long pressedAt = this.buttonPressed.get(pressKey);
      if (pressedAt != null) {
         float p = clamp((float)(System.currentTimeMillis() - pressedAt) / 280.0F);
         if (p >= 1.0F) {
            this.buttonPressed.remove(pressKey);
         } else {
            Draw.rect(x, y, w, h, this.contentFade(ColorUtil.applyOpacity(color, 0.35F * (1.0F - p))), radius);
         }
      }

      float size = 13.0F * u;
      this.revealText(
         "button@" + Math.round(x / Math.max(0.001F, u)) + "," + Math.round(y / Math.max(0.001F, u)),
         label,
         label,
         x + (w - Fonts.inter_medium.getWidth(label, size)) * 0.5F,
         y + (h - Fonts.inter_medium.getHeight(size)) * 0.5F,
         size,
         this.contentFade(color),
         false
      );
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         this.buttonPressed.put(pressKey, System.currentTimeMillis());
         action.run();
      }));
   }

   private void drawConfigs(float x, float y, float w) {
      float u = this.unit;
      float h = 396.0F * u;
      long finishedAt = System.currentTimeMillis();
      Iterator<Entry<String, Long>> it = this.configDeleting.entrySet().iterator();

      while (it.hasNext()) {
         Entry<String, Long> entry = it.next();
         if (finishedAt - entry.getValue() >= 260L) {
            String key = entry.getKey();
            if (key.startsWith("Y:")) {
               Client.get().configManager().deleteNamedConfig(key.substring(2));
            } else {
               Client.get().configManager().unpublishConfig(key.substring(2));
            }

            this.configRowY.remove(key);
            this.configRowYSeen.remove(key);
            this.configFlash.remove(key);
            it.remove();
         }
      }

      Map<String, String> saved = Client.get().configManager().savedConfigs();
      Map<String, String[]> community = Client.get().configManager().communityConfigs();
      List<String> names = new ArrayList<>(this.communityView ? community.keySet() : saved.keySet());
      String query = this.communitySearch.trim().toLowerCase(Locale.ROOT);
      boolean filtered = this.communityView && !query.isEmpty();
      if (filtered) {
         names.removeIf(n -> {
            String[] info = community.get(n);
            String authorx = info != null && info[0] != null ? info[0] : "";
            return !n.toLowerCase(Locale.ROOT).contains(query) && !authorx.toLowerCase(Locale.ROOT).contains(query);
         });
      }

      float cardH = 68.0F;
      float tabsH = 24.0F;
      float rowH = 56.0F;
      float rowGap = 6.0F;
      float listTop = cardH + 10.0F + tabsH + 8.0F;
      float total = listTop + Math.max(1, names.size()) * (rowH + rowGap);
      this.maxScroll = Math.max(0.0F, total - 396.0F);
      if (!Float.isFinite(this.scrollTarget)) {
         this.scrollTarget = 0.0F;
      }

      if (!Float.isFinite(this.scroll)) {
         this.scroll = 0.0F;
      }

      this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
      if (!this.closing) {
         this.scroll = this.scroll + (this.scrollTarget - this.scroll) * (1.0F - (float)Math.exp(-this.frameDelta * 10.0F));
      }

      if (Math.abs(this.scrollTarget - this.scroll) < 0.05F) {
         this.scroll = this.scrollTarget;
      }

      this.focusedWidth = 0.0F;
      float colW = (w - 38.0F * u) * 0.5F;
      float clipY = y - 6.0F * u;
      float clipH = h + 12.0F * u;
      float left = x + 14.0F * u;
      float fullW = colW * 2.0F + 8.0F * u;
      Scissor.enable(x + 2.0F * u, clipY, w - 4.0F * u, clipH, 2.0F);
      float top = y - this.scroll * u;
      float phase = clamp((float)((this.closing ? this.transitionStarted : System.nanoTime()) - this.entranceStarted) / 1.0E9F / 0.32F);
      float reveal = cubicOut(phase);
      this.cardAlpha = reveal;
      float cardY = top + 16.0F * (1.0F - reveal) * u;
      int firstRegion = this.regions.size();
      this.pill(left, cardY, fullW, cardH * u, u, clamp(this.innerAlpha() * this.content * reveal));
      float searchMix = this.smooth(this.configSearchAnim, this.communityView ? 1.0F : 0.0F, 6.0F);
      float saveA = 1.0F - searchMix;
      if (saveA > 0.01F) {
         int saveRegions = this.regions.size();
         this.cardAlpha = reveal * saveA;
         this.text(Fonts.inter_medium, "Save Config", left + 12.0F * u, cardY + 8.5F * u, 15.0F * u, this.contentFade(-3223598));
         this.drawConfigTextBox(
            left + 10.0F * u, cardY + 33.0F * u, fullW - 20.0F * u, 21.0F * u, this.configInput, "Config name", this.configInputFocused, true, () -> {
               this.configInputFocused = true;
               this.communitySearchFocused = false;
               this.renamingConfig = null;
               this.searchFocused = false;
            }, this::saveTypedConfig
         );
         if (this.communityView) {
            this.regions.subList(saveRegions, this.regions.size()).clear();
         }
      }

      if (searchMix > 0.01F) {
         int searchRegions = this.regions.size();
         this.cardAlpha = reveal * searchMix;
         this.text(Fonts.inter_medium, "Search Configs", left + 12.0F * u, cardY + 8.5F * u, 15.0F * u, this.contentFade(-3223598));
         this.drawConfigTextBox(
            left + 10.0F * u,
            cardY + 33.0F * u,
            fullW - 20.0F * u,
            21.0F * u,
            this.communitySearch,
            "Config name or creator",
            this.communitySearchFocused,
            false,
            () -> {
               this.communitySearchFocused = true;
               this.configInputFocused = false;
               this.renamingConfig = null;
               this.searchFocused = false;
            },
            () -> {}
         );
         if (!this.communityView) {
            this.regions.subList(searchRegions, this.regions.size()).clear();
         }
      }

      this.cardAlpha = reveal;
      long noticeAge = System.currentTimeMillis() - this.configNoticeTime;
      if (this.configNotice != null && noticeAge < 2500L) {
         float noticeSize = 12.0F * u;
         float fadeIn = clamp((float)noticeAge / 160.0F);
         float fadeOut = clamp((float)(2500L - noticeAge) / 450.0F);
         float noticeAlpha = Math.min(fadeIn, fadeOut);
         this.revealText(
            "config-notice",
            this.configNotice + "#" + this.configNoticeTime,
            this.configNotice,
            left + fullW - 12.0F * u - Fonts.inter_medium.getWidth(this.configNotice, noticeSize),
            cardY + (10.5F + 4.0F * (1.0F - cubicOut(fadeIn))) * u,
            noticeSize,
            this.contentFade(ColorUtil.applyOpacity(XmasTheme.muted(-9276551), noticeAlpha)),
            true
         );
      }

      float tabsY = cardY + (cardH + 10.0F) * u;
      float tabW = (fullW - 6.0F * u) * 0.5F;
      float slide = this.smooth(this.configViewAnim, this.communityView ? 1.0F : 0.0F, 3.4F);
      float eased = slide * slide * (3.0F - 2.0F * slide);
      this.drawConfigViewTab(left, tabsY, tabW, tabsH * u, "Your Configs", 1.0F - eased, false);
      this.drawConfigViewTab(left + tabW + 6.0F * u, tabsY, tabW, tabsH * u, "Community Configs", eased, true);
      float hx = left + eased * (tabW + 6.0F * u);
      float radius = Math.min(12.0F * u, tabsH * u * 0.5F);
      if (panelNow) {
         Draw.rect(hx, tabsY, tabW, tabsH * u, this.contentFade(268435455), radius);
         Draw.rect(hx + tabW * 0.5F - 14.0F * u, tabsY + tabsH * u - 2.5F * u, 28.0F * u, 2.0F * u, this.contentFade(accent()), u);
      } else {
         Draw.rect(hx, tabsY, tabW, tabsH * u, this.contentFade(ColorUtil.applyOpacity(accent(), 0.22F)), radius);
      }

      Draw.outline(hx, tabsY, tabW, tabsH * u, 1.0F * u, this.contentFade(ColorUtil.applyOpacity(accent(), 0.55F)), radius);
      this.clipRegions(firstRegion, x + 2.0F * u, clipY, w - 4.0F * u, clipH);
      hx = top + listTop * u;
      long nowNanos = this.closing ? this.transitionStarted : System.nanoTime();
      float listPhase = this.configListSwitched > this.entranceStarted ? clamp((float)(nowNanos - this.configListSwitched) / 1.0E9F / 0.32F) : phase;
      String prefix = this.communityView ? "C:" : "Y:";
      long nowMs = System.currentTimeMillis();
      Set<String> allKeys = new HashSet<>();

      for (String key : saved.keySet()) {
         allKeys.add("Y:" + key);
      }

      for (String key : community.keySet()) {
         allKeys.add("C:" + key);
      }

      if (this.configKnownReady) {
         for (String key : allKeys) {
            if (!this.configKnown.contains(key)) {
               this.configBorn.put(key, nowMs);
            }
         }
      }

      this.configKnown.clear();
      this.configKnown.addAll(allKeys);
      this.configKnownReady = true;
      if (names.isEmpty()) {
         String empty = filtered
            ? "No configs match \"" + this.communitySearch.trim() + "\""
            : (
               this.communityView
                  ? "No community configs yet - press Publish on one of your configs"
                  : "No configs yet - type a name above and press +, or press Add to paste one"
            );
         this.revealText(
            "config-empty",
            empty + "#" + this.configListSwitched,
            empty,
            left + 4.0F * u,
            hx + 6.0F * u,
            13.0F * u,
            this.contentFade(XmasTheme.muted(-9276551)),
            true
         );
      }

      if (loadedConfigKey != null && nowMs - loadedCheckAt > 500L) {
         loadedCheckAt = nowMs;
         if (!Client.get().configManager().snapshot().equals(loadedSnapshot)) {
            loadedConfigKey = null;
            loadedSnapshot = null;
         }
      }

      float layoutY = 0.0F;

      for (int index = 0; index < names.size(); index++) {
         String name = names.get(index);
         String keyx = prefix + name;
         Long deletingAt = this.configDeleting.get(keyx);
         float gone = deletingAt == null ? 0.0F : clamp((float)(nowMs - deletingAt) / 260.0F);
         float keep = 1.0F - gone * gone * (3.0F - 2.0F * gone);
         Long bornAt = this.configBorn.get(keyx);
         float born = bornAt == null ? 1.0F : clamp((float)(nowMs - bornAt) / 320.0F);
         if (born >= 1.0F && bornAt != null) {
            this.configBorn.remove(keyx);
         }

         float pop = backOut(born);
         ru.avdeeeeeva.utils.animation.Animation glide = this.configRowY
            .computeIfAbsent(keyx, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
         if (!this.configRowYSeen.contains(keyx)) {
            glide.resetSmooth(layoutY);
         }

         this.configRowYSeen.add(keyx);
         float slotY = this.smooth(glide, layoutY, 12.0F);
         layoutY += (rowH + rowGap) * keep;
         float rowReveal = cubicOut(clamp(listPhase * 1.4F - index * 0.06F)) * keep * keep * clamp(born * 1.6F);
         float rowLeft = left + (1.0F - cubicOut(clamp(listPhase * 1.4F - index * 0.06F))) * 26.0F * u * (this.communityView ? 1.0F : -1.0F);
         float scaleH = rowH * (0.86F + 0.14F * pop) * keep;
         float rowY = hx + slotY * u + (rowH - scaleH) * 0.5F * u;
         float rowW = fullW * (0.94F + 0.06F * pop);
         rowLeft += (fullW - rowW) * 0.5F;
         if (!(rowY + scaleH * u < clipY) && !(rowY > clipY + clipH) && !(rowReveal <= 0.01F) && !(scaleH < 6.0F)) {
            int rowRegion = this.regions.size();
            this.cardAlpha = rowReveal;
            this.pill(rowLeft, rowY, rowW, scaleH * u, u, clamp(this.innerAlpha() * this.content * rowReveal));
            Long flashAt = this.configFlash.get(keyx);
            if (flashAt != null) {
               float f = clamp((float)(nowMs - flashAt) / 650.0F);
               if (f >= 1.0F) {
                  this.configFlash.remove(keyx);
               } else {
                  float radiusx = Math.min(12.0F * u, scaleH * u * 0.5F);
                  Draw.rect(rowLeft, rowY, rowW, scaleH * u, this.contentFade(ColorUtil.applyOpacity(accent(), 0.28F * (1.0F - f))), radiusx);
                  float band = 70.0F * u;
                  float bandX = rowLeft - band + (rowW + band) * cubicOut(f);
                  Scissor.enable(rowLeft, rowY, rowW, scaleH * u, 2.0F);
                  Draw.rect(bandX, rowY, band, scaleH * u, this.contentFade(ColorUtil.applyOpacity(-1, 0.1F * (1.0F - f))), radiusx);
                  Scissor.disable();
               }
            }

            boolean collapsing = deletingAt != null;
            if (collapsing) {
               Scissor.enable(rowLeft, rowY, rowW, scaleH * u, 2.0F);
            }

            float icon = 15.0F * u;
            float nameY = rowY + 8.0F * u;
            String author = this.communityView && community.containsKey(name) ? community.get(name)[0] : "";
            boolean mine = author.isEmpty();
            String poster = mine ? DiscordProfile.name() : author;
            float nameX = rowLeft + 10.0F * u + icon + 8.0F * u;
            if (!this.communityView) {
               Fonts.config_icon.draw("\ue000", rowLeft + 10.0F * u, nameY, icon, this.contentFade(accent()));
            } else {
               float pad = 5.0F * u;
               float avatar = Math.max(0.0F, scaleH * u - pad * 2.0F);
               int avatarTint = this.contentFade(-1);
               float avatarRadius = Math.min(12.0F * u, avatar * 0.5F);
               Client.get()
                  .render2D()
                  .getTexturePipeline()
                  .drawAntialiasedTexture(
                     DiscordProfile.picture(!mine || DiscordProfile.anonymous()),
                     rowLeft + pad,
                     rowY + pad,
                     avatar,
                     avatar,
                     0.0F,
                     0.0F,
                     1.0F,
                     1.0F,
                     new int[]{avatarTint, avatarTint, avatarTint, avatarTint},
                     new float[]{avatarRadius, avatarRadius, avatarRadius, avatarRadius},
                     1.0F
                  );
               nameX = rowLeft + pad + avatar + 10.0F * u;
            }

            float nameSize = 14.0F * u;
            String data = this.communityView ? (community.containsKey(name) ? community.get(name)[1] : null) : saved.get(name);
            Runnable load = () -> {
               boolean ok = data != null && Client.get().configManager().importConfig(data);
               this.notice(ok ? "Loaded " + name : "Couldn't load " + name);
               if (ok) {
                  this.configFlash.put(keyx, System.currentTimeMillis());
                  loadedConfigKey = keyx;
                  loadedSnapshot = Client.get().configManager().snapshot();
               }

               GuiSounds.chipMulti(ok);
            };
            boolean interactive = deletingAt == null;
            if (!this.communityView && name.equals(this.renamingConfig)) {
               this.drawConfigTextBox(
                  nameX - 4.0F * u,
                  rowY + 5.0F * u,
                  Math.min(rowW * 0.5F, 260.0F * u),
                  21.0F * u,
                  this.renameInput,
                  "New name",
                  true,
                  true,
                  () -> this.renamingConfig = name,
                  this::finishRename
               );
            } else {
               this.revealText(
                  "name:" + keyx,
                  name + "#" + this.configListSwitched,
                  name,
                  nameX,
                  nameY + (icon - Fonts.inter_medium.getHeight(nameSize)) * 0.5F,
                  nameSize,
                  this.contentFade(-3223598),
                  bornAt != null || this.configRenamed.remove(keyx) || this.configListSwitched > this.entranceStarted
               );
               if (this.communityView) {
                  String byLine = "by " + poster;
                  float bySize = 12.0F * u;
                  this.revealText(
                     "by:" + keyx,
                     byLine + "#" + this.configListSwitched,
                     byLine,
                     nameX,
                     nameY + icon + 3.0F * u,
                     bySize,
                     this.contentFade(XmasTheme.muted(-9276551)),
                     bornAt != null || this.configListSwitched > this.entranceStarted
                  );
               }

               float hintSize = 11.5F * u;
               boolean hovered = this.mouseX >= rowLeft && this.mouseX <= rowLeft + rowW && this.mouseY >= rowY && this.mouseY <= rowY + 26.0F * u;
               String hint = "Click to load";
               float hintY = nameY + (icon - Fonts.inter_medium.getHeight(hintSize)) * 0.5F;
               ru.avdeeeeeva.utils.animation.Animation loadedAnim = this.configLoadedAnim
                  .computeIfAbsent(keyx, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
               float loadedMix = this.smooth(loadedAnim, keyx.equals(loadedConfigKey) ? 1.0F : 0.0F, 7.0F);
               if (loadedMix <= 0.01F) {
                  this.revealText(
                     "hint:" + keyx,
                     hint + "#" + this.configListSwitched,
                     hint,
                     rowLeft + rowW - 12.0F * u - Fonts.inter_medium.getWidth(hint, hintSize),
                     hintY,
                     hintSize,
                     this.contentFade(hovered ? accent() : XmasTheme.muted(-9276551)),
                     false
                  );
               } else {
                  this.text(
                     Fonts.inter_medium,
                     hint,
                     rowLeft + rowW - 12.0F * u - Fonts.inter_medium.getWidth(hint, hintSize),
                     hintY,
                     hintSize,
                     this.contentFade(ColorUtil.applyOpacity(hovered ? accent() : XmasTheme.muted(-9276551), 1.0F - loadedMix))
                  );
                  String loadedText = "Loaded Config";
                  this.text(
                     Fonts.inter_medium,
                     loadedText,
                     rowLeft + rowW - 12.0F * u - Fonts.inter_medium.getWidth(loadedText, hintSize),
                     hintY,
                     hintSize,
                     this.contentFade(ColorUtil.applyOpacity(accent(), loadedMix))
                  );
               }

               if (interactive) {
                  this.regions.add(new Menu.Region(rowLeft, rowY, rowW, 26.0F * u, 0, load));
               }
            }

            float by = rowY + (scaleH - 26.0F) * u;
            float bh = 19.0F * u;
            float bw = 70.0F * u;
            float bx = rowLeft + 10.0F * u;
            int regionsBeforeButtons = this.regions.size();
            if (this.communityView) {
               this.drawPillButton(rowLeft + rowW - 10.0F * u - bw, by, bw, bh, "Remove", -45747, () -> {
                  this.configDeleting.putIfAbsent(keyx, System.currentTimeMillis());
                  GuiSounds.chipMulti(false);
               });
            } else {
               this.drawPillButton(bx, by, bw, bh, "Edit", -3223598, () -> {
                  this.renamingConfig = name;
                  this.renameInput = name;
                  this.configInputFocused = false;
                  this.searchFocused = false;
               });
               boolean published = Client.get().configManager().isPublished(name);
               this.drawPillButton(bx + bw + 6.0F * u, by, bw, bh, published ? "Unpublish" : "Publish", published ? -24786 : accent(), () -> {
                  if (Client.get().configManager().isPublished(name)) {
                     Client.get().configManager().unpublishConfig(name);
                     this.configFlash.put(keyx, System.currentTimeMillis());
                     this.notice("Unpublished " + name);
                     GuiSounds.chipMulti(false);
                  } else if (DiscordProfile.anonymous()) {
                     this.finishPublish(name, keyx, "Anonymous");
                  } else {
                     this.publishPrompt = name;
                     this.publishPromptKey = keyx;
                     this.publishPromptAt = System.currentTimeMillis();
                     GuiSounds.expand(true);
                  }
               });
               this.drawPillButton(bx + (bw + 6.0F * u) * 2.0F, by, bw, bh, "Update", -12723068, () -> {
                  boolean ok = Client.get().configManager().updateNamedConfig(name);
                  if (ok) {
                     this.configFlash.put(keyx, System.currentTimeMillis());
                  }

                  this.notice(ok ? "Updated " + name : "Couldn't update " + name);
                  GuiSounds.chipMulti(ok);
               });
               this.drawPillButton(bx + (bw + 6.0F * u) * 3.0F, by, bw, bh, "Delete", -45747, () -> {
                  this.configDeleting.putIfAbsent(keyx, System.currentTimeMillis());
                  if (name.equals(this.renamingConfig)) {
                     this.renamingConfig = null;
                  }

                  GuiSounds.chipMulti(false);
               });
            }

            if (collapsing) {
               Scissor.disable();
            }

            if (!interactive) {
               this.regions.subList(rowRegion, this.regions.size()).clear();
            }

            this.clipRegions(rowRegion, x + 2.0F * u, clipY, w - 4.0F * u, clipH);
         }
      }

      this.configRowYSeen.removeIf(k -> !allKeys.contains(k));
      this.configRowY.keySet().removeIf(k -> !allKeys.contains(k));
      this.cardAlpha = 1.0F;
      Scissor.disable();
      if (this.maxScroll > 0.0F) {
         float thumb = Math.max(28.0F, 156816.0F / total) * u;
         float thumbY = y + (h - thumb) * this.scroll / this.maxScroll;
         this.scrollbarY = thumbY;
         this.scrollbarHeight = thumb;
         this.regions.add(new Menu.Region(this.ox + 784.0F * u, thumbY, 12.0F * u, thumb, 0, () -> {
            this.scrollbarDragging = true;
            this.scrollbarGrab = this.mouseY - this.scrollbarY;
         }));
         Draw.rect(this.ox + 788.0F * u, thumbY, 3.0F * u, thumb, this.contentFade(XmasTheme.muted(-9276551)), 1.5F * u);
      }

      this.drawPublishPrompt();
   }

   private void drawPublishPrompt() {
      if (this.publishPrompt != null) {
         String name = this.publishPrompt;
         String key = this.publishPromptKey;
         float u = this.unit;
         float p = cubicOut(clamp((float)(System.currentTimeMillis() - this.publishPromptAt) / 200.0F));
         Draw.rect(this.ox, this.oy, 800.0F * u, 504.0F * u, ColorUtil.applyOpacity(-1073741824, p * this.content), 12.0F * u);
         this.regions.add(new Menu.Region(this.ox, this.oy, 800.0F * u, 504.0F * u, 0, () -> {}));
         float cw = 300.0F * u;
         float ch = 150.0F * u;
         float cx = this.ox + (800.0F * u - cw) * 0.5F;
         float cy = this.oy + (504.0F * u - ch) * 0.5F + (1.0F - p) * 10.0F * u;
         this.pill(cx, cy, cw, ch, u, clamp(p * this.content));
         int warn = -24786;
         float badge = 22.0F * u;
         Draw.rect(cx + 16.0F * u, cy + 16.0F * u, badge, badge, ColorUtil.applyOpacity(warn, 0.22F * p), badge * 0.5F);
         float bangSize = 15.0F * u;
         Fonts.inter_semi
            .draw(
               "!",
               cx + 16.0F * u + (badge - Fonts.inter_semi.getWidth("!", bangSize)) * 0.5F,
               cy + 16.0F * u + (badge - Fonts.inter_semi.getHeight(bangSize)) * 0.5F,
               bangSize,
               ColorUtil.applyOpacity(warn, p)
            );
         Fonts.inter_semi.draw("What do you want to be?", cx + 46.0F * u, cy + 18.0F * u, 15.0F * u, ColorUtil.applyOpacity(-3223598, p));
         Fonts.inter_medium.draw("Anonymous or Public", cx + 46.0F * u, cy + 38.0F * u, 12.5F * u, ColorUtil.applyOpacity(warn, p));
         Fonts.inter_medium
            .draw(
               "Anonymous doesn't show your name, Public does.",
               cx + 16.0F * u,
               cy + 66.0F * u,
               11.5F * u,
               ColorUtil.applyOpacity(XmasTheme.muted(-9276551), p)
            );
         String shown = name.length() > 34 ? name.substring(0, 33) + "..." : name;
         Fonts.inter_medium.draw("Config: " + shown, cx + 16.0F * u, cy + 82.0F * u, 11.5F * u, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), p));
         float bh = 24.0F * u;
         float gap = 8.0F * u;
         float bw = (cw - 32.0F * u - gap * 2.0F) / 3.0F;
         float by = cy + ch - bh - 14.0F * u;
         this.drawPillButton(cx + 16.0F * u, by, bw, bh, "Anonymous", -3223598, () -> this.finishPublish(name, key, "Anonymous"));
         this.drawPillButton(cx + 16.0F * u + bw + gap, by, bw, bh, "Public", accent(), () -> this.finishPublish(name, key, DiscordProfile.name(false)));
         this.drawPillButton(cx + 16.0F * u + (bw + gap) * 2.0F, by, bw, bh, "Cancel", XmasTheme.muted(-9276551), () -> {
            this.publishPrompt = null;
            GuiSounds.expand(false);
         });
      }
   }

   private void finishPublish(String name, String key, String author) {
      this.publishPrompt = null;
      boolean ok = Client.get().configManager().publishConfig(name, author);
      if (ok) {
         this.configFlash.put(key, System.currentTimeMillis());
      }

      this.notice(ok ? ("Anonymous".equals(author) ? "Published " + name + " anonymously" : "Published " + name) : "Couldn't publish " + name);
      GuiSounds.chipMulti(ok);
   }

   private void drawConfigViewTab(float x, float y, float w, float h, String label, float lit, boolean community) {
      float u = this.unit;
      this.pill(x, y, w, h, u, clamp(this.innerAlpha() * this.content * this.cardAlpha));
      float size = 13.0F * u;
      this.text(
         Fonts.inter_medium,
         label,
         x + (w - Fonts.inter_medium.getWidth(label, size)) * 0.5F,
         y + (h - Fonts.inter_medium.getHeight(size)) * 0.5F,
         size,
         this.contentFade(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), -3223598, clamp(lit)))
      );
      this.regions.add(new Menu.Region(x, y, w, h, 0, () -> {
         if (this.communityView != community) {
            this.communityView = community;
            this.renamingConfig = null;
            this.scrollTarget = 0.0F;
            this.configListSwitched = System.nanoTime();
            GuiSounds.expand(true);
         }
      }));
   }

   private void drawConfigTextBox(
      float boxX, float boxY, float boxW, float boxH, String value, String placeholder, boolean focused, boolean plus, Runnable onFocus, Runnable onPlus
   ) {
      float u = this.unit;
      float size = 13.0F * u;
      if (panelNow) {
         Draw.rect(boxX, boxY, boxW, boxH, this.contentFade(805306368), Math.min(9.0F * u, boxH * 0.5F));
      } else {
         this.pill(boxX, boxY, boxW, boxH, u, clamp(this.innerAlpha() * this.content * this.cardAlpha));
      }

      if (focused) {
         Draw.outline(boxX, boxY, boxW, boxH, 1.0F * u, this.contentFade(ColorUtil.applyOpacity(accent(), 0.6F)), 6.0F * u);
      }

      boolean empty = value.isEmpty();
      float plusHit = plus ? boxH : 0.0F;
      if (plus) {
         float plusX = boxX + boxW - plusHit;
         float plusLen = 9.0F * u;
         float plusThick = Math.max(2.0F, 2.2F * u);
         float pcx = plusX + plusHit * 0.5F;
         float pcy = boxY + boxH * 0.5F;
         int green = this.contentFade(empty ? -1722034581 : -10758549);
         Draw.rect(pcx - plusLen * 0.5F, pcy - plusThick * 0.5F, plusLen, plusThick, green, plusThick * 0.5F);
         Draw.rect(pcx - plusThick * 0.5F, pcy - plusLen * 0.5F, plusThick, plusLen, green, plusThick * 0.5F);
         this.regions.add(new Menu.Region(plusX, boxY, plusHit, boxH, 0, onPlus));
      }

      float textX = boxX + 8.0F * u;
      float textY = boxY + (boxH - Fonts.inter_medium.getHeight(size)) * 0.5F;
      Scissor.enable(boxX, boxY, boxW - plusHit, boxH, 2.0F);
      ru.avdeeeeeva.utils.animation.Animation hint = this.placeholderFade
         .computeIfAbsent(placeholder, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(empty ? 1.0F : 0.0F));
      float hintAlpha = this.smooth(hint, empty ? 1.0F : 0.0F, 6.0F);
      if (hintAlpha > 0.01F) {
         this.text(
            Fonts.inter_medium,
            placeholder,
            textX + (1.0F - hintAlpha) * 6.0F * u,
            textY,
            size,
            this.contentFade(ColorUtil.applyOpacity(XmasTheme.muted(-9276551), hintAlpha))
         );
      }

      this.typingText("config-box:" + placeholder, value, textX, textY, boxW - plusHit - 12.0F * u, size, this.contentFade(-3223598), focused);
      if (focused && System.currentTimeMillis() / 530L % 2L == 0L) {
         float caretX = textX + (empty ? 0.0F : Fonts.inter_medium.getWidth(value, size)) + 1.0F * u;
         Draw.rect(caretX, boxY + 5.0F * u, Math.max(1.0F, 1.5F * u), boxH - 10.0F * u, this.contentFade(accent()), 0.5F * u);
      }

      Scissor.disable();
      this.regions.add(new Menu.Region(boxX, boxY, boxW - plusHit, boxH, 0, onFocus));
   }

   private void popLabel(String text, float x, float y, float size, int color) {
      if (!this.animText(Fonts.inter_medium, "pl:" + text, this.popModule == null ? "" : System.identityHashCode(this.popModule) + "", text, x, y, size, color)
         )
       {
         this.text(Fonts.inter_medium, text, x, y, size, color);
      }
   }

   private boolean animText(Font font, String key, String signature, String text, float x, float y, float size, int color) {
      return false;
   }

   private void revealText(String key, String signature, String text, float x, float y, float size, int color, boolean animateFirst) {
      long now = System.nanoTime();
      if (this.revealValues.size() > 400) {
         this.revealValues.clear();
         this.revealStarts.clear();
      }

      String previous = this.revealValues.get(key);
      if (previous == null ? animateFirst : !previous.equals(signature)) {
         this.revealStarts.put(key, now);
      }

      this.revealValues.put(key, signature);
      Long start = this.revealStarts.get(key);
      float elapsed = start == null ? 99.0F : (float)(now - start) / 1.0E9F;
      float perLetter = 0.022F;
      float letterTime = 0.2F;
      if (elapsed > text.length() * perLetter + letterTime) {
         this.revealStarts.remove(key);
         this.text(Fonts.inter_medium, text, x, y, size, color);
      } else {
         float cursor = x;
         int baseAlpha = color >>> 24;
         int[] letters = text.codePoints().toArray();

         for (int index = 0; index < letters.length; index++) {
            String letter = new String(Character.toChars(letters[index]));
            float p = clamp((elapsed - index * perLetter) / letterTime);
            float eased = cubicOut(p);
            if (p > 0.0F) {
               int faded = Math.round(baseAlpha * eased) << 24 | color & 16777215;
               Fonts.inter_medium.draw(letter, cursor, y + (1.0F - eased) * 3.5F * this.unit, size, faded);
            }

            cursor += Fonts.inter_medium.getWidth(letter, size);
         }
      }
   }

   private void notice(String text) {
      this.configNotice = text;
      this.configNoticeTime = System.currentTimeMillis();
   }

   private void addClipboardConfig() {
      String name = this.configInput.trim();
      if (name.isEmpty()) {
         Map<String, String> saved = Client.get().configManager().savedConfigs();
         int number = 1;

         while (saved.containsKey("Config " + number)) {
            number++;
         }

         name = "Config " + number;
      }

      boolean ok = Client.get().configManager().saveNamedConfig(name, mc.keyboard.getClipboard());
      if (ok) {
         this.configInput = "";
         this.communityView = false;
      }

      this.notice(ok ? "Added " + name : "No config on your clipboard");
      GuiSounds.chipMulti(ok);
   }

   private void finishRename() {
      if (this.renamingConfig != null) {
         String target = this.renameInput.trim();
         boolean ok = Client.get().configManager().renameNamedConfig(this.renamingConfig, target);
         if (ok && !target.equals(this.renamingConfig)) {
            this.configRenamed.add("Y:" + target);
         }

         if (!ok && !target.isEmpty()) {
            this.notice("Name already used");
         }

         GuiSounds.chipMulti(ok);
      }

      this.renamingConfig = null;
   }

   private void addTypedFriend() {
      String name = this.friendInput.trim();
      if (!name.isEmpty()) {
         Long pending = this.friendRemoving.remove(name);
         boolean added = Client.get().friendManager().add(name) || pending != null;
         if (added) {
            this.friendBorn.put(name, System.currentTimeMillis());
         }

         GuiSounds.chipMulti(added);
      }

      this.friendInput = "";
   }

   private void drawFriends(float x, float y, float w) {
      float u = this.unit;
      float h = 396.0F * u;
      long nowMs = System.currentTimeMillis();
      Iterator<Entry<String, Long>> it = this.friendRemoving.entrySet().iterator();

      while (it.hasNext()) {
         Entry<String, Long> entry = it.next();
         if (nowMs - entry.getValue() >= 260L) {
            Client.get().friendManager().remove(entry.getKey());
            it.remove();
         }
      }

      List<Menu.Group> groups = this.groups();
      List<String> friends = new ArrayList<>(Client.get().friendManager().getFriends());
      friends.sort(String::compareToIgnoreCase);
      if (this.friendKnownReady) {
         for (String name : friends) {
            if (!this.friendKnown.contains(name)) {
               this.friendBorn.putIfAbsent(name, nowMs);
            }
         }
      }

      this.friendKnown.clear();
      this.friendKnown.addAll(friends);
      this.friendKnownReady = true;
      this.friendRowY.keySet().removeIf(k -> !this.friendKnown.contains(k));
      this.friendRowX.keySet().removeIf(k -> !this.friendKnown.contains(k));
      this.friendHover.keySet().removeIf(k -> !this.friendKnown.contains(k));
      this.friendRowYSeen.removeIf(k -> !this.friendKnown.contains(k));
      this.friendBorn.keySet().removeIf(k -> !this.friendKnown.contains(k));
      this.friendRemoving.keySet().removeIf(k -> !this.friendKnown.contains(k));
      float cardTall = 0.0F;

      for (Menu.Group group : groups) {
         cardTall = Math.max(cardTall, this.cardHeight(group));
      }

      float tileH = 46.0F;
      float gap = 8.0F;
      int staying = 0;

      for (String friend : friends) {
         if (!this.friendRemoving.containsKey(friend)) {
            staying++;
         }
      }

      float cardsH = (groups.size() + 1) / 2 * (cardTall + 8.0F);
      float headerTop = cardsH + 6.0F;
      float gridTop = headerTop + 34.0F;
      float wantRows = staying == 0 ? 1.6F : (staying + 1) / 2;
      float rows = this.smooth(this.friendGridRows, wantRows, 10.0F);
      float total = gridTop + rows * (tileH + gap);
      this.maxScroll = Math.max(0.0F, total - 396.0F);
      if (!Float.isFinite(this.scrollTarget)) {
         this.scrollTarget = 0.0F;
      }

      if (!Float.isFinite(this.scroll)) {
         this.scroll = 0.0F;
      }

      this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
      if (!this.closing) {
         this.scroll = this.scroll + (this.scrollTarget - this.scroll) * (1.0F - (float)Math.exp(-this.frameDelta * 10.0F));
      }

      if (Math.abs(this.scrollTarget - this.scroll) < 0.05F) {
         this.scroll = this.scrollTarget;
      }

      this.focusedWidth = 0.0F;
      float colW = (w - 38.0F * u) * 0.5F;
      float clipY = y - 6.0F * u;
      float clipH = h + 12.0F * u;
      float left = x + 14.0F * u;
      float fullW = colW * 2.0F + 8.0F * u;
      Scissor.enable(x + 2.0F * u, clipY, w - 4.0F * u, clipH, 2.0F);
      float top = y - this.scroll * u;
      float phase = clamp((float)((this.closing ? this.transitionStarted : System.nanoTime()) - this.entranceStarted) / 1.0E9F / 0.32F);
      float reveal = cubicOut(phase);
      this.cardAlpha = reveal;

      for (int index = 0; index < groups.size(); index++) {
         int firstRegion = this.regions.size();
         float cardX = left + index % 2 * (colW + 8.0F * u);
         float cardY = top + index / 2 * (cardTall + 8.0F) * u + 16.0F * (1.0F - reveal) * u;
         this.drawCard(cardX, cardY, groups.size() == 1 ? fullW : colW, groups.get(index));
         this.clipRegions(firstRegion, x + 2.0F * u, clipY, w - 4.0F * u, clipH);
      }

      float headPhase = cubicOut(clamp(phase * 1.3F - 0.08F));
      this.cardAlpha = headPhase;
      float headY = top + headerTop * u + 8.0F * (1.0F - headPhase) * u;
      float iconSize = 17.0F * u;
      Fonts.friends_icon.draw("\ue000", left + 4.0F * u, headY + 5.0F * u, iconSize, this.contentFade(themed(-4609818)));
      float titleSize = 15.0F * u;
      float titleX = left + 4.0F * u + iconSize + 8.0F * u;
      float titleY = headY + 5.0F * u + (iconSize - Fonts.inter_medium.getHeight(titleSize)) * 0.5F + 1.0F * u;
      this.text(Fonts.inter_medium, "Friends", titleX, titleY, titleSize, this.contentFade(-1907994));
      float lineX = titleX + Fonts.inter_medium.getWidth("Friends", titleSize) + 10.0F * u;
      String count = String.valueOf(staying);
      float countSize = 11.5F * u;
      float badgeW = Math.max(20.0F * u, Fonts.inter_medium.getWidth(count, countSize) + 12.0F * u);
      float badgeH = 17.0F * u;
      float badgeY = headY + 5.0F * u + (iconSize - badgeH) * 0.5F;
      Draw.rect(lineX, badgeY, badgeW, badgeH, this.contentFade(ColorUtil.applyOpacity(accent(), 0.16F)), badgeH * 0.5F);
      this.revealText(
         "friends:count",
         count,
         count,
         lineX + (badgeW - Fonts.inter_medium.getWidth(count, countSize)) * 0.5F,
         badgeY + (badgeH - Fonts.inter_medium.getHeight(countSize)) * 0.5F,
         countSize,
         this.contentFade(accent()),
         true
      );
      lineX += badgeW + 10.0F * u;
      if (left + fullW > lineX) {
         Draw.rect(lineX, headY + 5.0F * u + iconSize * 0.5F, left + fullW - 4.0F * u - lineX, 1.0F * u, this.contentFade(452984831));
      }

      float gridY = top + gridTop * u;
      float empty = this.smooth(this.friendEmptyAnim, friends.isEmpty() ? 1.0F : 0.0F, 8.0F);
      if (empty > 0.01F) {
         float a = empty * cubicOut(clamp(phase * 1.3F - 0.15F));
         this.cardAlpha = a;
         float boxH = tileH * 1.6F * u;
         float boxY = gridY + 6.0F * (1.0F - a) * u;
         WaterMark.drawPill(left, boxY, fullW, boxH, u, clamp(this.innerAlpha() * this.content * a));
         XmasTheme.card(left, boxY, fullW, boxH, 12.0F * u, clamp(this.innerAlpha() * this.content * a));
         String line1 = "No friends yet";
         String line2 = "Type a username in Add Friends and press Enter";
         float s1 = 14.0F * u;
         float s2 = 12.0F * u;
         float blockH = Fonts.inter_medium.getHeight(s1) + 6.0F * u + Fonts.inter_medium.getHeight(s2);
         float ty = boxY + (boxH - blockH) * 0.5F;
         this.text(Fonts.inter_medium, line1, left + (fullW - Fonts.inter_medium.getWidth(line1, s1)) * 0.5F, ty, s1, this.contentFade(-3223598));
         this.text(
            Fonts.inter_medium,
            line2,
            left + (fullW - Fonts.inter_medium.getWidth(line2, s2)) * 0.5F,
            ty + Fonts.inter_medium.getHeight(s1) + 6.0F * u,
            s2,
            this.contentFade(XmasTheme.muted(-9276551))
         );
      }

      int slot = 0;

      for (int index = 0; index < friends.size(); index++) {
         String friendx = friends.get(index);
         Long removingAt = this.friendRemoving.get(friendx);
         float gone = removingAt == null ? 0.0F : clamp((float)(nowMs - removingAt) / 260.0F);
         float keep = 1.0F - gone * gone * (3.0F - 2.0F * gone);
         Long bornAt = this.friendBorn.get(friendx);
         float born = bornAt == null ? 1.0F : clamp((float)(nowMs - bornAt) / 320.0F);
         if (born >= 1.0F && bornAt != null) {
            this.friendBorn.remove(friendx);
         }

         int mySlot = removingAt == null ? slot++ : -1;
         ru.avdeeeeeva.utils.animation.Animation glideY = this.friendRowY
            .computeIfAbsent(friendx, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
         ru.avdeeeeeva.utils.animation.Animation glideX = this.friendRowX
            .computeIfAbsent(friendx, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
         float targetX = mySlot < 0 ? glideX.get() : mySlot % 2;
         float targetY = mySlot < 0 ? glideY.get() : mySlot / 2;
         if (!this.friendRowYSeen.contains(friendx)) {
            glideX.resetSmooth(targetX);
            glideY.resetSmooth(targetY);
         }

         this.friendRowYSeen.add(friendx);
         float colPos = this.smooth(glideX, targetX, 12.0F);
         float rowPos = this.smooth(glideY, targetY, 12.0F);
         int column = Math.round(colPos);
         float tileX = left + colPos * (colW + 8.0F * u);
         float tileY = gridY + rowPos * (tileH + gap) * u;
         float tilePhase = clamp(phase * 1.4F - 0.12F - (mySlot < 0 ? 0 : mySlot) * 0.04F);
         float enter = cubicOut(tilePhase);
         float pop = 0.92F + 0.08F * backOut(born);
         float scale = pop * (0.94F + 0.06F * keep);
         float a = enter * keep * clamp(born * 1.6F);
         if (!(a <= 0.01F)) {
            float tw = colW * scale;
            float th = tileH * scale * u;
            float tx = tileX + (colW - tw) * 0.5F + (column == 0 ? -14.0F : 14.0F) * (1.0F - enter) * u;
            float ty = tileY + (tileH * u - th) * 0.5F + 14.0F * (1.0F - enter) * u;
            if (!(ty + th < clipY) && !(ty > clipY + clipH)) {
               int firstRegion = this.regions.size();
               this.cardAlpha = a;
               float su = u * scale;
               boolean interactive = removingAt == null && enter > 0.6F;
               boolean over = interactive
                  && this.mouseX >= tx
                  && this.mouseX <= tx + tw
                  && this.mouseY >= ty
                  && this.mouseY <= ty + th
                  && this.mouseY >= clipY
                  && this.mouseY <= clipY + clipH;
               ru.avdeeeeeva.utils.animation.Animation hoverAnim = this.friendHover
                  .computeIfAbsent(friendx, k -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
               float hover = this.smooth(hoverAnim, over ? 1.0F : 0.0F, 7.0F);
               float radius = Math.min(12.0F * su, th * 0.5F);
               WaterMark.drawPill(tx, ty, tw, th, su, clamp(this.innerAlpha() * this.content * a));
               XmasTheme.card(tx, ty, tw, th, 12.0F * su, clamp(this.innerAlpha() * this.content * a));
               if (hover > 0.01F) {
                  Draw.rect(tx, ty, tw, th, this.contentFade(ColorUtil.applyOpacity(accent(), 0.07F * hover)), radius);
               }

               float head = 28.0F * su;
               float headX = tx + 9.0F * su;
               float headTop = ty + (th - head) * 0.5F;
               Identifier skin = SkinCache.texture(friendx);
               int tint = this.contentFade(-1);
               RenderUtil.Images.sharpTexture(skin, headX, headTop, head, head, 0.125F, 0.125F, 0.25F, 0.25F, tint, 5.0F * su);
               RenderUtil.Images.sharpTexture(skin, headX, headTop, head, head, 0.625F, 0.125F, 0.75F, 0.25F, tint, 5.0F * su);
               boolean online = SkinCache.isOnline(friendx);
               float nameSize = 14.0F * su;
               float stateSize = 11.5F * su;
               float textX = headX + head + 10.0F * su;
               float blockH = Fonts.inter_medium.getHeight(nameSize) + 4.0F * su + Fonts.inter_medium.getHeight(stateSize);
               float nameY = ty + (th - blockH) * 0.5F;
               float buttonBox = 24.0F * su;
               float buttonX = tx + tw - 10.0F * su - buttonBox;
               float nameMax = buttonX - 8.0F * su - textX;
               this.marquee(Fonts.inter_medium, SkinCache.displayName(friendx), textX, nameY, nameMax, nameSize, this.contentFade(-3223598));
               float stateY = nameY + Fonts.inter_medium.getHeight(nameSize) + 4.0F * su;
               float dot = 6.0F * su;
               int stateColor = online ? -10758549 : XmasTheme.muted(-9276551);
               Draw.rect(
                  textX,
                  stateY + (Fonts.inter_medium.getHeight(stateSize) - dot) * 0.5F,
                  dot,
                  dot,
                  this.contentFade(online ? stateColor : ColorUtil.applyOpacity(XmasTheme.muted(-9276551), 0.6F)),
                  dot * 0.5F
               );
               this.text(Fonts.inter_medium, online ? "Online" : "Offline", textX + dot + 6.0F * su, stateY, stateSize, this.contentFade(stateColor));
               float buttonY = ty + (th - buttonBox) * 0.5F;
               boolean overButton = over
                  && this.mouseX >= buttonX
                  && this.mouseX <= buttonX + buttonBox
                  && this.mouseY >= buttonY
                  && this.mouseY <= buttonY + buttonBox;
               float press = overButton ? 1.0F : 0.0F;
               int red = -45747;
               Draw.rect(buttonX, buttonY, buttonBox, buttonBox, this.contentFade(ColorUtil.applyOpacity(red, 0.1F * hover + 0.1F * press)), 7.0F * su);
               float barW = 10.0F * su;
               float barH = Math.max(2.0F, 2.4F * su);
               Draw.rect(
                  buttonX + (buttonBox - barW) * 0.5F,
                  buttonY + (buttonBox - barH) * 0.5F,
                  barW,
                  barH,
                  this.contentFade(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), red, 0.45F * hover + 0.55F * press)),
                  barH * 0.5F
               );
               if (interactive) {
                  this.regions.add(new Menu.Region(buttonX, buttonY, buttonBox, buttonBox, 0, () -> {
                     if (this.friendRemoving.putIfAbsent(friendx, System.currentTimeMillis()) == null) {
                        GuiSounds.chipMulti(false);
                     }
                  }));
               }

               this.clipRegions(firstRegion, x + 2.0F * u, clipY, w - 4.0F * u, clipH);
            }
         }
      }

      this.cardAlpha = 1.0F;
      Scissor.disable();
      if (this.maxScroll > 0.0F) {
         float thumb = Math.max(28.0F, 156816.0F / total) * u;
         float thumbY = y + (h - thumb) * this.scroll / this.maxScroll;
         this.scrollbarY = thumbY;
         this.scrollbarHeight = thumb;
         this.regions.add(new Menu.Region(this.ox + 784.0F * u, thumbY, 12.0F * u, thumb, 0, () -> {
            this.scrollbarDragging = true;
            this.revealModule = null;
            this.scrollbarGrab = this.mouseY - this.scrollbarY;
         }));
         Draw.rect(this.ox + 788.0F * u, thumbY, 3.0F * u, thumb, this.contentFade(XmasTheme.muted(-9276551)), 1.5F * u);
      }
   }

   private void drawDescription(Module module, float x, float y, float w, float h) {
      Font font = Fonts.inter_medium;
      String description = module.getDesc() == null ? "" : module.getDesc();
      float size = 13.0F * this.unit;
      float textX = x + 13.0F * this.unit;
      float textY = y + 32.0F * this.unit;
      float maxWidth = Math.max(0.0F, w - 26.0F * this.unit);
      float overflow = Math.max(0.0F, font.getWidth(description, size) - maxWidth);
      float viewportTop = this.oy + 68.0F * this.unit;
      float viewportBottom = this.oy + 476.0F * this.unit;
      boolean hovered = this.mouseX >= x
         && this.mouseX <= x + w
         && this.mouseY >= Math.max(y, viewportTop)
         && this.mouseY <= Math.min(y + h, viewportBottom)
         && (this.focus <= 0.001F || this.focusedModule == module);
      float elapsed = this.closing
         ? this.descriptionTimes.getOrDefault(module, 0.0F)
         : (hovered ? this.descriptionTimes.getOrDefault(module, 0.0F) + this.frameDelta : 0.0F);
      this.descriptionTimes.put(module, elapsed);
      float target = 0.0F;
      if (hovered && overflow > 0.0F) {
         float period = 2.4F + overflow / Math.max(0.001F, this.unit) * 0.022F;
         float phase = Math.max(0.0F, elapsed - 0.35F) % period / period;
         float travel = phase < 0.5F ? phase * 2.0F : (1.0F - phase) * 2.0F;
         target = overflow * travel * travel * (3.0F - 2.0F * travel);
      }

      ru.avdeeeeeva.utils.animation.Animation offset = this.descriptionOffsets
         .computeIfAbsent(module, key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
      float scroll = this.smooth(offset, target, 5.0F);
      Scissor.enable(textX, textY - size * 0.5F, maxWidth, size * 2.0F, 2.0F);
      font.draw(description, textX - scroll, textY, size, this.contentFade(XmasTheme.muted(-9276551)));
      Scissor.disable();
   }

   private void drawSwitchBody(float x, float y, float on, float rowAlpha, Runnable action) {
      float u = this.unit;
      if (panelNow) {
         this.drawPanelSwitch(x, y, 30.0F * u, 18.0F * u, on, (int)(clamp(this.innerAlpha() * this.content * this.cardAlpha * rowAlpha) * 255.0F), action);
      } else {
         this.pill(x, y, 30.0F * u, 18.0F * u, u, clamp(this.innerAlpha() * this.content * this.cardAlpha * rowAlpha));
         Draw.rect(x, y, 30.0F * u, 18.0F * u, this.blend(ColorUtil.applyOpacity(accent(), on), rowAlpha), 9.0F * u);
         Draw.rect(
            x + (2.0F + 12.0F * on) * u, y + 2.0F * u, 14.0F * u, 14.0F * u, this.blend(ColorUtil.interpolateColor2(-8550511, -1, on), rowAlpha), 6.0F * u
         );
         this.regions.add(new Menu.Region(x, y, 30.0F * u, 18.0F * u, 0, action));
      }
   }

   private void openSettings(Module module, float rowRight, float rowTop) {
      if (this.settingsTarget == module) {
         this.settingsTarget = null;
         GuiSounds.expand(false);
      } else {
         this.settingsTarget = module;
         this.modalModule = module;
         this.focusedModule = module;
         this.focusedWidth = 0.0F;
         this.soloSetting = null;
         this.bindSetting = null;
         this.bindOwner = null;
         this.dropdownSetting = null;
         this.popupSetting = null;
         this.listInputFocused = false;
         this.pickerOpen = false;
         this.editing = null;
         GuiSounds.expand(true);
      }
   }

   private float smooth(ru.avdeeeeeva.utils.animation.Animation animation, float target, float speed) {
      return this.closing ? animation.get() : animation.smooth(target, speed);
   }

   private float animate(ru.avdeeeeeva.utils.animation.Animation animation, float target, float speed, Easing easing) {
      if (!Float.isFinite(animation.get())) {
         animation.resetSmooth(target);
      }

      if (this.closing) {
         return animation.get();
      } else {
         if (animation.getToValue() != target) {
            animation.run(target, 2.0F / speed, easing);
         }

         if (animation.getDuration() <= 0.0) {
            animation.setValue(target);
            return target;
         } else {
            animation.update();
            return animation.get();
         }
      }
   }

   private void clipRegions(int first, float x, float y, float w, float h) {
      for (int index = this.regions.size() - 1; index >= first; index--) {
         Menu.Region region = this.regions.get(index);
         float left = Math.max(x, region.x);
         float top = Math.max(y, region.y);
         float right = Math.min(x + w, region.x + region.w);
         float bottom = Math.min(y + h, region.y + region.h);
         if (!(right <= left) && !(bottom <= top)) {
            this.regions.set(index, new Menu.Region(left, top, right - left, bottom - top, region.button, region.action));
         } else {
            this.regions.remove(index);
         }
      }
   }

   private void drawFocus() {
      if (!(this.focus <= 0.001F) && this.focusedModule != null && !(this.focusedWidth <= 0.0F)) {
         Draw.rect(this.ox, this.oy, 800.0F * this.unit, 504.0F * this.unit, this.fade(ColorUtil.applyOpacity(-2147285750, this.focus)), 12.0F * this.unit);
         Module module = this.focusedModule;
         Menu.Group group = new Menu.Group(module.getSubcategory(), module.getBigName(), List.of(module), module.getCategory());
         float x = this.ox + 172.0F * this.unit;
         float y = this.oy + 74.0F * this.unit;
         float clipY = y - 6.0F * this.unit;
         float clipH = 408.0F * this.unit;
         Scissor.enable(x, clipY, 626.0F * this.unit, clipH, 2.0F);
         int firstRegion = this.regions.size();
         float baseUnit = this.unit;
         this.unit = this.unit * this.focusedScale;
         this.drawCard(this.focusedX, this.focusedY, this.focusedWidth, group);
         this.unit = baseUnit;
         this.clipRegions(firstRegion, x, clipY, 626.0F * this.unit, clipH);
         Scissor.disable();
      }
   }

   private void drawModal() {
      if (this.soloSetting != null) {
         float open = this.smooth(this.modalAnim, this.settingsTarget != null ? 1.0F : 0.0F, 3.2F);
         if (this.settingsTarget == null) {
            this.dropdownSetting = null;
            this.popupSetting = null;
            this.listInputFocused = false;
            this.pickerOpen = false;
            this.editing = null;
         }

         if (!(open <= 0.01F) && this.modalModule != null) {
            Module target = this.settingsTarget == null ? this.modalModule : this.settingsTarget;
            this.modalModule = target;
            List<Setting<?>> visible = new ArrayList<>();
            Setting<?> sideCanvas = null;
            if (this.soloSetting != null) {
               visible.add(this.soloSetting);
            } else {
               for (Setting<?> setting : target.getSettings()) {
                  if (isSidePanel(setting)) {
                     if (setting instanceof SkyGallerySetting || setting instanceof AreaPanelSetting) {
                        this.galleryCanvas = setting;
                        this.galleryModule = target;
                     } else if (sideCanvas == null) {
                        sideCanvas = setting;
                     }
                  } else if (supported(setting)) {
                     visible.add(setting);
                  }
               }
            }

            float rows = 0.0F;
            int shown = 0;

            for (Setting<?> settingx : visible) {
               float vis = this.settingProgress(settingx);
               rows += this.modalRowHeight(settingx) * vis;
               if (vis > 0.01F) {
                  shown++;
               }
            }

            float h = Math.min(500.0F, rows + 8.0F + Math.max(0, shown - 1));
            this.modalH = h;
            this.modalDrawHeight = h * this.unit;
            float w = 368.0F * this.unit;
            float fullH = h * this.unit;
            float gap = 6.0F * this.unit;
            float x = this.ox + 800.0F * this.unit + gap;
            if (x + w > this.screenW) {
               x = Math.max(0.0F, this.screenW - w);
            }

            float y = Math.min(this.oy, Math.max(0.0F, this.screenH - fullH));
            this.modalX = x;
            this.modalWidth = w;
            this.modalY = y;
            float pop = 0.94F + 0.06F * open;
            float dw = w * pop;
            float dh = fullH * pop;
            float dx = x + (w - dw) * 0.5F;
            float dy = y + (fullH - dh) * 0.5F;
            float a = clamp(this.alpha * open);
            float r = 12.0F * this.unit;
            this.pill(dx, dy, dw, dh, this.unit, a);
            Scissor.enable(dx, dy, dw, dh, 2.0F);
            float cursor = dy + 4.0F * this.unit;
            float span = 1.0F + Math.max(0, shown - 1) * 0.06F;
            int drawn = 0;

            for (int index = 0; index < visible.size(); index++) {
               Setting<?> settingxx = visible.get(index);
               float vis = this.settingProgress(settingxx);
               if (!(vis <= 0.01F)) {
                  float rowH = this.modalRowHeight(settingxx) * this.unit * vis;
                  float stagger = clamp(open * span - drawn * 0.06F);
                  float eased = stagger * stagger * (3.0F - 2.0F * stagger);
                  drawn++;
                  float rowA = a * eased * vis;
                  float offset = (1.0F - eased) * 18.0F * this.unit;
                  Scissor.enable(dx, cursor, dw, Math.max(1.0F, rowH), 2.0F);
                  this.drawModalRow(dx + offset, cursor - (24.0F * this.unit - rowH) * 0.5F, dw, settingxx, rowA, eased * vis);
                  Scissor.disable();
                  cursor += rowH;
                  if (index != visible.size() - 1) {
                     Draw.rect(dx, cursor, dw, 1.0F * this.unit, ColorUtil.applyOpacity(234881023, rowA));
                     cursor += 1.0F * this.unit;
                  }
               }
            }

            Scissor.disable();
            if (sideCanvas != null && this.sideCanvas == null) {
               this.sideCanvas = sideCanvas;
               this.sideCanvasModule = target;
            }
         } else if (open <= 0.01F) {
            this.dropItems.clear();
            this.soloSetting = null;
         }
      }
   }

   private void drawModalRow(float x, float y, float w, Setting<?> setting, float a, float open) {
      if (setting instanceof PixelCanvasSetting canvas) {
         this.drawCanvasRow(x, y, w, canvas, a);
      } else {
         float left = x + 12.0F * this.unit;
         float right = x + w - 12.0F * this.unit;
         float textY = y + (24.0F * this.unit - Fonts.inter_medium.getHeight(13.0F * this.unit)) * 0.5F;
         float labelMax = Math.max(0.0F, this.controlLeft(setting, x, w) - left - 8.0F * this.unit);
         this.marquee(Fonts.inter_medium, setting.getName(), left, textY, labelMax, 13.0F * this.unit, ColorUtil.applyOpacity(-3223598, a));
         if (setting instanceof BooleanSetting bool) {
            float sw = 30.0F * this.unit;
            float sh = 18.0F * this.unit;
            ru.avdeeeeeva.utils.animation.Animation animation = this.cardAnim
               .computeIfAbsent(
                  "b:" + System.identityHashCode(bool), key -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(bool.getValue() ? 1.0F : 0.0F)
               );
            float on = this.smooth(animation, bool.getValue() ? 1.0F : 0.0F, 3.2F);
            this.drawSwitchBody(right - sw, y + (24.0F * this.unit - sh) * 0.5F, on, open, () -> {
               bool.set(!bool.getValue());
               GuiSounds.toggle(bool.getValue());
            });
         } else if (setting instanceof SliderSetting slider) {
            float track = (panelNow ? 84.0F : 124.0F) * this.unit;
            float trackX = right - track;
            float trackY = y + (24.0F * this.unit - 4.0F * this.unit) * 0.5F;
            ru.avdeeeeeva.utils.animation.Animation fill = this.sliderAnim
               .computeIfAbsent(slider, ignored -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(ratio(slider)));
            float ratio = this.smooth(fill, ratio(slider), 12.0F);
            String value = format(slider.getValue());
            float valueW = Fonts.inter_medium.getWidth(value, 13.0F * this.unit);
            this.text(
               Fonts.inter_medium, value, trackX - 8.0F * this.unit - valueW, textY, 13.0F * this.unit, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), a)
            );
            Draw.rect(trackX, trackY, track, 4.0F * this.unit, ColorUtil.applyOpacity(-181259726, a), 2.0F * this.unit);
            Draw.rect(trackX, trackY, track * ratio, 4.0F * this.unit, ColorUtil.applyOpacity(accent(), a), 2.0F * this.unit);
            float knob = 12.0F * this.unit;
            Draw.rect(
               trackX + Math.max(0.0F, track * ratio - knob * 0.5F),
               trackY + (4.0F * this.unit - knob) * 0.5F,
               knob,
               knob,
               ColorUtil.applyOpacity(accent(), a),
               knob * 0.5F
            );
            this.regions.add(new Menu.Region(trackX, y, track, 24.0F * this.unit, 0, () -> {
               this.dragging = slider;
               this.dragTrackX = trackX;
               this.dragTrackW = track;
               GuiSounds.sliderGrab();
               this.applySlider(slider, trackX, track);
            }));
         } else if (setting instanceof ModeSetting mode) {
            float maxW = (panelNow ? 84.0F : 124.0F) * this.unit;
            float valueW = Math.min(maxW, Fonts.inter_medium.getWidth(mode.getValue(), 13.0F * this.unit));
            float valueX = right - 6.0F * this.unit - valueW;
            this.marquee(Fonts.inter_medium, mode.getValue(), valueX, textY, valueW, 13.0F * this.unit, ColorUtil.applyOpacity(accent(), a));
            this.regions.add(new Menu.Region(valueX, y, valueW + 6.0F * this.unit, 24.0F * this.unit, 0, () -> this.toggleDropdown(mode)));
            if (this.dropdownSetting == mode) {
               this.dropItems.clear();
               this.dropActions.clear();
               this.dropChecked.clear();

               for (String option : mode.values) {
                  this.dropItems.add(option);
                  this.dropChecked.add(option.equals(mode.getValue()));
                  this.dropActions.add(() -> {
                     mode.set(option);
                     this.dropdownSetting = null;
                     GuiSounds.chip(mode.getIndex(), mode.values.size());
                  });
               }

               this.dropX = right - 6.0F * this.unit;
               this.dropY = y + 24.0F * this.unit;
            }
         } else if (setting instanceof ColorSetting color) {
            float size = 18.0F * this.unit;
            float sx = right - 6.0F * this.unit - size;
            float sy = y + (24.0F * this.unit - size) * 0.5F;
            int solid = 0xFF000000 | color.getValue() & 16777215;
            Draw.rect(sx, sy, size, size, ColorUtil.applyOpacity(solid, a), 6.0F * this.unit);
            Draw.outline(sx, sy, size, size, 1.0F * this.unit, ColorUtil.applyOpacity(234881023, a), 6.0F * this.unit);
            this.regions
               .add(new Menu.Region(sx, y, size + 6.0F * this.unit, 24.0F * this.unit, 0, () -> this.openPicker(color, color::getValue, color::set, y)));
         } else if (setting instanceof BindSetting bind) {
            boolean listening = this.bindSetting == bind;
            String value = listening ? "..." : keyName(bind.getValue());
            float valueW = Fonts.inter_medium.getWidth(value, 13.0F * this.unit);
            float valueX = right - 6.0F * this.unit - valueW;
            this.text(Fonts.inter_medium, value, valueX, textY, 13.0F * this.unit, ColorUtil.applyOpacity(listening ? accent() : XmasTheme.muted(-9276551), a));
            this.regions.add(new Menu.Region(valueX, y, valueW + 6.0F * this.unit, 24.0F * this.unit, 0, () -> {
               this.bindSetting = bind;
               this.bindOwner = this.modalModule;
               this.searchFocused = false;
               this.editing = null;
               GuiSounds.bindStart();
            }));
         } else if (setting instanceof StringSetting string) {
            boolean focused = this.editing == string;
            String value = string.getValue() == null ? "" : string.getValue();
            boolean empty = value.isEmpty();
            String shown = empty ? "Example" : value;
            float maxW = (panelNow ? 110.0F : 210.0F) * this.unit;
            float valueW = Math.min(maxW, Fonts.inter_medium.getWidth(shown, 13.0F * this.unit));
            float valueX = right - 6.0F * this.unit - valueW;
            if (focused && this.selectAll && !empty) {
               float selH = 13.0F * this.unit * 1.25F;
               Draw.rect(
                  valueX - 2.0F * this.unit,
                  y + (24.0F * this.unit - selH) * 0.5F,
                  valueW + 4.0F * this.unit,
                  selH,
                  ColorUtil.applyOpacity(accent(), 0.35F * a),
                  3.0F * this.unit
               );
            }

            this.typingText(
               string, value, valueX, textY, valueW, 13.0F * this.unit, ColorUtil.applyOpacity(focused ? -3223598 : XmasTheme.muted(-9276551), a), focused
            );
            if (empty) {
               this.marquee(Fonts.inter_medium, shown, valueX, textY, valueW, 13.0F * this.unit, ColorUtil.applyOpacity(XmasTheme.muted(-10525068), a));
            }

            if (focused) {
               float caretTarget = empty ? 0.0F : Math.min(valueW, Fonts.inter_medium.getWidth(value, 13.0F * this.unit));
               float caretX = this.smooth(this.editCaret, caretTarget, 7.0F);
               float caretH = 13.0F * this.unit;
               Draw.rect(
                  valueX + caretX + 1.0F * this.unit,
                  y + (24.0F * this.unit - caretH) * 0.5F,
                  Math.max(1.0F, 2.0F * this.unit),
                  caretH,
                  ColorUtil.applyOpacity(-3223598, a),
                  1.0F * this.unit
               );
            }

            this.regions.add(new Menu.Region(valueX, y, valueW + 6.0F * this.unit, 24.0F * this.unit, 0, () -> {
               this.editing = string;
               this.editCaret.resetSmooth(Fonts.inter_medium.getWidth(value, 13.0F * this.unit));
               GuiSounds.editStart();
            }));
         } else if (setting instanceof BlockListSetting list) {
            String valuex = list.getIds().size() + " blocks";
            float valueWx = Fonts.inter_medium.getWidth(valuex, 13.0F * this.unit);
            float valueXx = right - 6.0F * this.unit - valueWx;
            this.text(
               Fonts.inter_medium,
               valuex,
               valueXx,
               textY,
               13.0F * this.unit,
               ColorUtil.applyOpacity(this.popupSetting == list ? accent() : XmasTheme.muted(-9276551), a)
            );
            this.regions.add(new Menu.Region(valueXx, y, valueWx + 6.0F * this.unit, 24.0F * this.unit, 0, () -> this.togglePopup(list)));
         } else if (setting instanceof FriendListSetting list) {
            int count = list.friends().size();
            String valuex = count + (count == 1 ? " friend" : " friends");
            float valueWx = Fonts.inter_medium.getWidth(valuex, 13.0F * this.unit);
            float valueXx = right - 6.0F * this.unit - valueWx;
            this.text(
               Fonts.inter_medium,
               valuex,
               valueXx,
               textY,
               13.0F * this.unit,
               ColorUtil.applyOpacity(this.popupSetting == list ? accent() : XmasTheme.muted(-9276551), a)
            );
            this.regions.add(new Menu.Region(valueXx, y, valueWx + 6.0F * this.unit, 24.0F * this.unit, 0, () -> this.togglePopup(list)));
         } else if (setting instanceof BlockColorListSetting list) {
            String valuex = list.getEntries().size() + " blocks";
            float valueWx = Fonts.inter_medium.getWidth(valuex, 13.0F * this.unit);
            float valueXx = right - 6.0F * this.unit - valueWx;
            this.text(
               Fonts.inter_medium,
               valuex,
               valueXx,
               textY,
               13.0F * this.unit,
               ColorUtil.applyOpacity(this.popupSetting == list ? accent() : XmasTheme.muted(-9276551), a)
            );
            this.regions.add(new Menu.Region(valueXx, y, valueWx + 6.0F * this.unit, 24.0F * this.unit, 0, () -> this.togglePopup(list)));
         } else if (setting instanceof MultiBooleanSetting multi) {
            int total = multi.getValues().size();
            int enabled = 0;

            for (BooleanSetting option : multi.getValues()) {
               if (option.getValue()) {
                  enabled++;
               }
            }

            String valuex = enabled + "/" + total;
            float valueWx = Fonts.inter_medium.getWidth(valuex, 13.0F * this.unit);
            float valueXx = right - 6.0F * this.unit - valueWx;
            this.text(Fonts.inter_medium, valuex, valueXx, textY, 13.0F * this.unit, ColorUtil.applyOpacity(accent(), a));
            this.regions.add(new Menu.Region(valueXx, y, valueWx + 6.0F * this.unit, 24.0F * this.unit, 0, () -> this.toggleDropdown(multi)));
            if (this.dropdownSetting == multi) {
               this.dropItems.clear();
               this.dropActions.clear();
               this.dropChecked.clear();

               for (BooleanSetting optionx : multi.getValues()) {
                  this.dropItems.add(optionx.getName());
                  this.dropChecked.add(optionx.getValue());
                  this.dropActions.add(() -> {
                     optionx.set(!optionx.getValue());
                     GuiSounds.chipMulti(optionx.getValue());
                  });
               }

               this.dropX = right - 6.0F * this.unit;
               this.dropY = y + 24.0F * this.unit;
            }
         }
      }
   }

   private float controlLeft(Setting<?> setting, float x, float w) {
      float right = x + w - 12.0F * this.unit;
      float size = 13.0F * this.unit;
      if (setting instanceof BooleanSetting) {
         return right - 30.0F * this.unit;
      } else if (setting instanceof ColorSetting) {
         return right - 6.0F * this.unit - 18.0F * this.unit;
      } else if (setting instanceof SliderSetting slider) {
         float track = (panelNow ? 84.0F : 124.0F) * this.unit;
         return right - track - 8.0F * this.unit - Fonts.inter_medium.getWidth(format(slider.getValue()), size);
      } else if (setting instanceof ModeSetting mode) {
         float maxW = (panelNow ? 84.0F : 124.0F) * this.unit;
         return right - 6.0F * this.unit - Math.min(maxW, Fonts.inter_medium.getWidth(mode.getValue(), size));
      } else if (setting instanceof BindSetting bind) {
         String value = this.bindSetting == bind ? "..." : keyName(bind.getValue());
         return right - 6.0F * this.unit - Fonts.inter_medium.getWidth(value, size);
      } else if (!(setting instanceof StringSetting string)) {
         if (setting instanceof BlockListSetting list) {
            return right - 6.0F * this.unit - Fonts.inter_medium.getWidth(list.getIds().size() + " blocks", size);
         } else if (setting instanceof FriendListSetting list) {
            int count = list.friends().size();
            return right - 6.0F * this.unit - Fonts.inter_medium.getWidth(count + (count == 1 ? " friend" : " friends"), size);
         } else if (setting instanceof BlockColorListSetting list) {
            return right - 6.0F * this.unit - Fonts.inter_medium.getWidth(list.getEntries().size() + " blocks", size);
         } else if (setting instanceof MultiBooleanSetting multi) {
            int total = multi.getValues().size();
            int enabled = 0;

            for (BooleanSetting option : multi.getValues()) {
               if (option.getValue()) {
                  enabled++;
               }
            }

            return right - 6.0F * this.unit - Fonts.inter_medium.getWidth(enabled + "/" + total, size);
         } else {
            return right;
         }
      } else {
         String value = string.getValue() != null && !string.getValue().isEmpty() ? string.getValue() : "Example";
         return right - 6.0F * this.unit - Math.min((panelNow ? 110.0F : 210.0F) * this.unit, Fonts.inter_medium.getWidth(value, size));
      }
   }

   private void toggleDropdown(Setting<?> setting) {
      this.dropdownSetting = this.dropdownSetting == setting ? null : setting;
      if (this.dropdownSetting != null) {
         this.dropdownKey = setting.getName() + System.identityHashCode(setting) + ":";
         this.dropScrollReset = true;
      }

      GuiSounds.expand(this.dropdownSetting != null);
   }

   private void openSidePicker(Object owner, IntSupplier get, IntConsumer set, float anchorY) {
      this.openPicker(owner, get, set, anchorY);
      this.pickerSide = this.pickerOpen;
   }

   private void openPicker(Object owner, IntSupplier get, IntConsumer set, float anchorY) {
      this.pickerSide = false;
      if (this.pickerOpen && this.pickerOwner == owner) {
         this.pickerOpen = false;
         this.pickerOwner = null;
      } else {
         this.pickerOpen = true;
         this.pickerOwner = owner;
         this.pickerGet = get;
         this.pickerSet = set;
         this.pickerY = anchorY;
         GuiSounds.picker(true);
      }
   }

   private void togglePopup(Setting<?> setting) {
      if (this.popupSetting == setting) {
         this.popupSetting = null;
         this.listInputFocused = false;
         this.listItemAnim.clear();
      } else {
         this.popupSetting = setting;
         this.popupScroll = 0.0F;
         this.popupScrollAnim.resetSmooth(0.0F);
      }

      GuiSounds.expand(this.popupSetting != null);
   }

   private void drawPopup() {
      if (this.popupSetting != null) {
         this.lastPopupSetting = this.popupSetting;
      }

      this.popupOpenNow = panelNow
         ? this.ease("popup:open", this.popupSetting != null ? 1.0F : 0.0F, 12.0F)
         : this.smooth(this.popupAnim, this.popupSetting != null ? 1.0F : 0.0F, 3.2F);
      if (panelNow && this.popupSetting == null && this.lastPopupSetting != null && this.popupOpenNow > 0.01F) {
         int first = this.regions.size();
         this.popupSetting = this.lastPopupSetting;

         try {
            this.drawPopupBody();
         } finally {
            this.popupSetting = null;
            this.regions.subList(first, this.regions.size()).clear();
         }
      } else {
         this.drawPopupBody();
      }
   }

   private void drawPopupBody() {
      float open = this.popupOpenNow;
      if (!(open <= 0.01F) && this.popupSetting != null) {
         float rowH = 30.0F * this.unit;
         this.popupW = 268.0F * this.unit;
         float gap = 6.0F * this.unit;
         List<Runnable> actions = new ArrayList<>();
         List<String> labels = new ArrayList<>();
         List<String> keys = new ArrayList<>();
         List<Integer> swatches = new ArrayList<>();
         List<Runnable> removes = new ArrayList<>();
         List<Runnable> swatchClicks = new ArrayList<>();
         List<String> heads = new ArrayList<>();
         Map<Integer, String> iconIds = new HashMap<>();
         boolean hasInput = this.popupSetting instanceof ListInputSetting;
         if (this.popupSetting instanceof FriendListSetting list) {
            for (String friend : list.friends()) {
               keys.add("friend:" + friend);
               labels.add(SkinCache.displayName(friend));
               heads.add(friend);
               swatches.add(0);
               swatchClicks.add(null);
               removes.add(() -> {
                  list.remove(friend);
                  GuiSounds.chipMulti(false);
               });
               actions.add(null);
            }

            if (labels.isEmpty()) {
               keys.add("friends:empty");
               labels.add("No friends yet");
               heads.add(null);
               swatches.add(0);
               swatchClicks.add(null);
               removes.add(null);
               actions.add(null);
            }
         } else if (this.popupSetting instanceof BlockListSetting list) {
            String query = list.input == null ? "" : list.input;
            List<String> chosen = list.getIds();
            List<String> matches = list.searchAvailable(query);
            String q = query.trim().toLowerCase();
            if (!q.equals(this.lastListQuery)) {
               this.lastListQuery = q;
               this.popupScroll = 0.0F;
               this.popupScrollAnim.resetSmooth(0.0F);
            }

            int added = 0;
            if (!q.isEmpty()) {
               for (int index = 0; index < matches.size() && added < 60; index++) {
                  String id = matches.get(index);
                  if (!chosen.contains(id)) {
                     added++;
                     iconIds.put(labels.size(), id);
                     labels.add("+ " + BlockListSetting.displayName(id));
                     keys.add(id);
                     swatches.add(BlockListSetting.swatchColor(id));
                     swatchClicks.add(null);
                     removes.add(null);
                     actions.add(() -> {
                        list.addId(id);
                        GuiSounds.chipMulti(true);
                     });
                  }
               }

               if (added == 0 && matches.isEmpty()) {
                  keys.add("search:none");
                  labels.add("No blocks found");
                  swatches.add(0);
                  swatchClicks.add(null);
                  removes.add(null);
                  actions.add(null);
               }
            }

            for (String id : new ArrayList<>(list.getIds())) {
               if (q.isEmpty() || (BlockListSetting.shortName(id) + " " + BlockListSetting.displayName(id) + " " + id).toLowerCase().contains(q)) {
                  keys.add("sel:" + id);
                  iconIds.put(labels.size(), id);
                  labels.add(BlockListSetting.displayName(id));
                  swatches.add(list.getColor(id));
                  ColorSetting owned = list.colorSetting(id);
                  swatchClicks.add(() -> this.openPicker(owned, owned::getValue, owned::set, this.popupY));
                  removes.add(() -> {
                     list.remove(id);
                     GuiSounds.chipMulti(false);
                  });
                  actions.add(null);
               }
            }

            if (q.isEmpty()) {
               int listed = 0;

               for (String idx : matches) {
                  if (!chosen.contains(idx)) {
                     if (!list.isRestricted()) {
                        if (++listed > 60) {
                           break;
                        }
                     }

                     iconIds.put(labels.size(), idx);
                     labels.add("+ " + BlockListSetting.displayName(idx));
                     keys.add(idx);
                     swatches.add(list.getColor(idx));
                     swatchClicks.add(null);
                     removes.add(null);
                     actions.add(() -> {
                        list.addId(idx);
                        GuiSounds.chipMulti(true);
                     });
                  }
               }
            }
         } else if (this.popupSetting instanceof BlockColorListSetting list) {
            List<BlockColorListSetting.Entry> entries = new ArrayList<>(list.getEntries());

            for (int indexx = 0; indexx < entries.size(); indexx++) {
               BlockColorListSetting.Entry entry = entries.get(indexx);
               int idx = indexx;
               labels.add(entry.getBlockName());
               keys.add("e" + indexx + entry.blockId());
               swatches.add(entry.color());
               swatchClicks.add(
                  () -> this.openPicker(entry, () -> list.getEntries().get(idx).color(), value -> list.setEntryColor(idx, value), this.popupY)
               );
               removes.add(() -> {
                  list.removeEntry(idx);
                  GuiSounds.chipMulti(false);
               });
               actions.add(null);
            }

            labels.add("+ Add block");
            keys.add("addblock");
            swatches.add(0);
            swatchClicks.add(null);
            removes.add(null);
            actions.add(() -> {
               list.addEmptyEntry();
               GuiSounds.chipMulti(true);
            });
         }

         float headerH = hasInput ? rowH + 10.0F * this.unit : 0.0F;
         float bodyH = Math.min(330.0F * this.unit, rowH * labels.size() + 10.0F * this.unit);
         this.popupH = headerH + bodyH + 10.0F * this.unit;
         this.popupMax = Math.max(0.0F, rowH * labels.size() + 10.0F * this.unit - bodyH);
         this.popupScroll = Math.max(0.0F, Math.min(this.popupMax, this.popupScroll));
         float scrolled = this.smooth(this.popupScrollAnim, this.popupScroll, 8.0F);
         this.popupX = this.modalX - this.popupW - gap;
         if (this.popupX < 0.0F) {
            this.popupX = Math.min(this.screenW - this.popupW, this.modalX + this.modalWidth + gap);
         }

         this.popupY = Math.max(0.0F, Math.min(this.oy, this.screenH - this.popupH));
         float a = clamp(this.alpha * open);
         float drawY = this.popupY - (1.0F - open) * 12.0F * this.unit;
         float r = 10.0F * this.unit;
         if (panelNow) {
            WaterMark.drawPill(this.popupX, drawY, this.popupW, this.popupH, this.unit, a);
            XmasTheme.card(this.popupX, drawY, this.popupW, this.popupH, 12.0F * this.unit, a);
         } else {
            this.pill(this.popupX, drawY, this.popupW, this.popupH, this.unit, a);
         }

         float cursor = drawY + 5.0F * this.unit;
         if (hasInput && this.popupSetting instanceof ListInputSetting list) {
            float fieldX = this.popupX + 10.0F * this.unit;
            float fieldW = this.popupW - 20.0F * this.unit;
            if (panelNow) {
               this.railPill(fieldX, cursor, fieldW, rowH, a);
            } else {
               this.pill(fieldX, cursor, fieldW, rowH, this.unit, a);
            }

            String inputText = list.getInput();
            boolean empty = inputText == null || inputText.isEmpty();
            String queryx = empty ? list.inputHint() : inputText;
            float qy = cursor + (rowH - Fonts.inter_medium.getHeight(16.0F * this.unit)) * 0.5F;
            if (this.listInputFocused && this.selectAll && !empty) {
               float selW = Math.min(fieldW - 16.0F * this.unit, Fonts.inter_medium.getWidth(inputText, 16.0F * this.unit));
               float selH = 16.0F * this.unit * 1.25F;
               Draw.rect(
                  fieldX + 6.0F * this.unit,
                  cursor + (rowH - selH) * 0.5F,
                  selW + 4.0F * this.unit,
                  selH,
                  ColorUtil.applyOpacity(accent(), 0.35F * a),
                  3.0F * this.unit
               );
            }

            this.marquee(
               Fonts.inter_medium,
               queryx,
               fieldX + 8.0F * this.unit,
               qy,
               fieldW - 16.0F * this.unit,
               16.0F * this.unit,
               ColorUtil.applyOpacity(empty ? XmasTheme.muted(-9276551) : -3223598, a)
            );
            float caretTarget = empty ? 0.0F : Fonts.inter_medium.getWidth(inputText, 16.0F * this.unit);
            float caretX = this.smooth(this.listCaret, caretTarget, 7.0F);
            if (this.listInputFocused) {
               float caretH = 16.0F * this.unit;
               Draw.rect(
                  fieldX + 8.0F * this.unit + caretX + 1.0F * this.unit,
                  cursor + (rowH - caretH) * 0.5F,
                  Math.max(1.0F, 2.0F * this.unit),
                  caretH,
                  ColorUtil.applyOpacity(accent(), a),
                  1.0F * this.unit
               );
            }

            this.regions.add(new Menu.Region(fieldX, cursor, fieldW, rowH, 0, () -> this.listInputFocused = true));
            cursor += rowH + 10.0F * this.unit;
         }

         Scissor.enable(this.popupX, cursor, this.popupW, bodyH, 2.0F);
         float itemY = cursor - scrolled;

         for (int indexx = 0; indexx < labels.size(); indexx++) {
            float stagger = clamp(open * (1.0F + Math.max(0, labels.size() - 1) * 0.06F) - indexx * 0.06F);
            float eased = stagger * stagger * (3.0F - 2.0F * stagger);
            ru.avdeeeeeva.utils.animation.Animation appear = this.listItemAnim
               .computeIfAbsent(keys.get(indexx), ignored -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
            float shownAmount = this.smooth(appear, 1.0F, 2.8F);
            float itemA = a * eased * shownAmount;
            float slide = (1.0F - eased) * 12.0F * this.unit + (1.0F - shownAmount) * 14.0F * this.unit;
            float itemTextY = itemY + (rowH - Fonts.inter_medium.getHeight(16.0F * this.unit)) * 0.5F;
            float textX = this.popupX + 10.0F * this.unit + slide;
            int swatch = swatches.get(indexx);
            String head = indexx < heads.size() ? heads.get(indexx) : null;
            if (head != null) {
               float size = 18.0F * this.unit;
               float hy = itemY + (rowH - size) * 0.5F;
               Identifier skin = SkinCache.texture(head);
               int tint = ColorUtil.applyOpacity(-1, itemA);
               RenderUtil.Images.sharpTexture(skin, textX, hy, size, size, 0.125F, 0.125F, 0.25F, 0.25F, tint, 3.0F * this.unit);
               RenderUtil.Images.sharpTexture(skin, textX, hy, size, size, 0.625F, 0.125F, 0.75F, 0.25F, tint, 3.0F * this.unit);
               textX += size + 8.0F * this.unit;
            } else if (iconIds.containsKey(indexx)) {
               float size = 16.0F * this.unit;
               ItemStack icon = this.blockIcon(iconIds.get(indexx));
               if (icon.isEmpty()) {
                  Draw.rect(
                     textX + 2.0F * this.unit,
                     itemY + (rowH - 12.0F * this.unit) * 0.5F,
                     12.0F * this.unit,
                     12.0F * this.unit,
                     ColorUtil.applyOpacity(swatch, itemA),
                     3.0F * this.unit
                  );
               } else {
                  this.drawGuiItem(icon, textX, itemY + (rowH - size) * 0.5F, size, itemA, this.popupX, cursor, this.popupW, bodyH);
               }

               textX += size + 8.0F * this.unit;
            } else if (swatch != 0) {
               float size = 14.0F * this.unit;
               Draw.rect(textX, itemY + (rowH - size) * 0.5F, size, size, ColorUtil.applyOpacity(swatch, itemA), 4.0F * this.unit);
               Runnable pick = swatchClicks.get(indexx);
               if (pick != null) {
                  this.regions.add(new Menu.Region(textX, itemY, size, rowH, 0, pick));
               }

               textX += size + 8.0F * this.unit;
            }

            boolean blockRow = iconIds.containsKey(indexx);
            Runnable colorPick = blockRow ? swatchClicks.get(indexx) : null;
            float dotRoom = colorPick != null ? 20.0F * this.unit : 0.0F;
            if (colorPick != null) {
               float dot = 12.0F * this.unit;
               float dotX = this.popupX + this.popupW - 10.0F * this.unit - 14.0F * this.unit - 8.0F * this.unit - dot + slide;
               float dotY = itemY + (rowH - dot) * 0.5F;
               Draw.rect(
                  dotX - 1.0F * this.unit,
                  dotY - 1.0F * this.unit,
                  dot + 2.0F * this.unit,
                  dot + 2.0F * this.unit,
                  ColorUtil.applyOpacity(1090519039, itemA),
                  (dot + 2.0F * this.unit) * 0.5F
               );
               Draw.rect(dotX, dotY, dot, dot, ColorUtil.applyOpacity(swatch | 0xFF000000, itemA), dot * 0.5F);
               this.regions.add(new Menu.Region(dotX - 3.0F * this.unit, itemY, dot + 6.0F * this.unit, rowH, 0, colorPick));
            }

            float textMax = this.popupX + this.popupW - 10.0F * this.unit - textX - 18.0F * this.unit - dotRoom;
            this.marquee(Fonts.inter_medium, labels.get(indexx), textX, itemTextY, textMax, 16.0F * this.unit, ColorUtil.applyOpacity(-3223598, itemA));
            Runnable remove = removes.get(indexx);
            if (remove != null && head != null) {
               float hit = 18.0F * this.unit;
               float barW = 11.0F * this.unit;
               float barH = Math.max(2.0F, 2.6F * this.unit);
               float hx = this.popupX + this.popupW - 10.0F * this.unit - hit;
               float bx = hx + (hit - barW) * 0.5F + slide;
               Draw.rect(bx, itemY + (rowH - barH) * 0.5F, barW, barH, ColorUtil.applyOpacity(-45747, itemA), barH * 0.5F);
               this.regions.add(new Menu.Region(hx, itemY, hit, rowH, 0, remove));
            } else if (remove != null) {
               float cross = 14.0F * this.unit;
               float cx = this.popupX + this.popupW - 10.0F * this.unit - cross;
               Fonts.menu_icons
                  .draw(glyph("xmark"), cx + slide, itemY + (rowH - cross) * 0.5F, cross, ColorUtil.applyOpacity(XmasTheme.muted(-9276551), itemA));
               this.regions.add(new Menu.Region(cx, itemY, cross, rowH, 0, remove));
            }

            Runnable action = actions.get(indexx);
            if (action != null) {
               this.regions.add(new Menu.Region(this.popupX, itemY, this.popupW - 24.0F * this.unit, rowH, 0, action));
            }

            itemY += rowH;
         }

         Scissor.disable();
      }
   }

   private void drawGuiItem(ItemStack stack, float x, float y, float size, float alpha, float clipX, float clipY, float clipW, float clipH) {
      if (this.overlayContext != null && !stack.isEmpty() && !(alpha <= 0.01F)) {
         float s = this.scaleFix;
         DrawContext context = this.overlayContext;
         context.enableScissor(Math.round(clipX * s), Math.round(clipY * s), Math.round((clipX + clipW) * s), Math.round((clipY + clipH) * s));
         context.getMatrices().pushMatrix();

         try {
            context.getMatrices().translate(x * s, y * s);
            context.getMatrices().scale(size * s / 16.0F, size * s / 16.0F);
            context.drawItem(stack, 0, 0);
         } catch (Throwable var16) {
         } finally {
            context.getMatrices().popMatrix();
            context.disableScissor();
         }
      }
   }

   private ItemStack blockIcon(String id) {
      return this.blockIconCache
         .computeIfAbsent(
            id,
            key -> {
               Identifier ident = Identifier.tryParse(key);
               return ident == null
                  ? ItemStack.EMPTY
                  : Registries.BLOCK.getOptionalValue(ident).map(block -> new ItemStack(block.asItem())).orElse(ItemStack.EMPTY);
            }
         );
   }

   private void drawPicker() {
      float open = this.smooth(this.pickerAnim, this.pickerOpen ? 1.0F : 0.0F, 3.2F);
      if (!(open <= 0.01F) && this.pickerGet != null) {
         float w = 180.0F * this.unit;
         float pad = 10.0F * this.unit;
         float svHeight = 110.0F * this.unit;
         float bar = 12.0F * this.unit;
         float h = pad * 4.0F + svHeight + bar * 2.0F;
         float gap = 6.0F * this.unit;
         float x = this.popupSetting != null ? this.popupX - w - gap : this.modalX - w - gap;
         if (x < 0.0F) {
            x = Math.min(this.screenW - w, this.modalX + this.modalWidth + gap);
         }

         if (this.pickerSide && this.canvasPanelW > 0.0F) {
            x = this.canvasPanelX + this.canvasPanelW + gap;
            if (x + w > this.screenW) {
               x = Math.max(0.0F, this.canvasPanelX - w - gap);
            }
         }

         float y = Math.max(0.0F, Math.min(this.pickerY, this.screenH - h));
         this.pickerX = x;
         float a = clamp(this.alpha * open);
         float drawY = y - (1.0F - open) * 12.0F * this.unit;
         float r = 10.0F * this.unit;
         this.pill(x, drawY, w, h, this.unit, a);
         int current = this.pickerGet.getAsInt();
         int alphaByte = current >>> 24 & 0xFF;
         float[] hsb = Color.RGBtoHSB(current >> 16 & 0xFF, current >> 8 & 0xFF, current & 0xFF, null);
         this.svX = x + pad;
         this.svY = drawY + pad;
         this.svW = w - pad * 2.0F;
         this.svH = svHeight;
         int hue = Color.HSBtoRGB(hsb[0], 1.0F, 1.0F) | 0xFF000000;
         Draw.gradientRect(
            this.svX,
            this.svY,
            this.svW,
            this.svH,
            new int[]{
               ColorUtil.applyOpacity(-1, a), ColorUtil.applyOpacity(hue, a), ColorUtil.applyOpacity(-16777216, a), ColorUtil.applyOpacity(-16777216, a)
            },
            6.0F * this.unit
         );
         float dotX = this.svX + this.svW * hsb[1];
         float dotY = this.svY + this.svH * (1.0F - hsb[2]);
         Draw.outline(
            dotX - 4.0F * this.unit,
            dotY - 4.0F * this.unit,
            8.0F * this.unit,
            8.0F * this.unit,
            1.5F * this.unit,
            ColorUtil.applyOpacity(-1, a),
            4.0F * this.unit
         );
         this.regions.add(new Menu.Region(this.svX, this.svY, this.svW, this.svH, 0, () -> {
            this.pickerDrag = 1;
            this.applyPicker();
         }));
         this.barX = x + pad;
         this.barW = w - pad * 2.0F;
         this.hueY = this.svY + this.svH + pad;
         int steps = 6;

         for (int index = 0; index < steps; index++) {
            int from = Color.HSBtoRGB((float)index / steps, 1.0F, 1.0F) | 0xFF000000;
            int to = Color.HSBtoRGB((float)(index + 1) / steps, 1.0F, 1.0F) | 0xFF000000;
            float segW = this.barW / steps;
            Draw.gradientRect(
               this.barX + segW * index,
               this.hueY,
               segW,
               bar,
               new int[]{ColorUtil.applyOpacity(from, a), ColorUtil.applyOpacity(to, a), ColorUtil.applyOpacity(to, a), ColorUtil.applyOpacity(from, a)},
               0.0F
            );
         }

         Draw.rect(
            this.barX + this.barW * hsb[0] - 1.5F * this.unit,
            this.hueY - 2.0F * this.unit,
            3.0F * this.unit,
            bar + 4.0F * this.unit,
            ColorUtil.applyOpacity(-1, a),
            2.0F * this.unit
         );
         this.regions.add(new Menu.Region(this.barX, this.hueY, this.barW, bar, 0, () -> {
            this.pickerDrag = 2;
            this.applyPicker();
         }));
         this.alphaY = this.hueY + bar + pad;
         int solid = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) | 0xFF000000;
         Draw.gradientRect(
            this.barX,
            this.alphaY,
            this.barW,
            bar,
            new int[]{
               ColorUtil.applyOpacity(solid & 16777215, a),
               ColorUtil.applyOpacity(solid, a),
               ColorUtil.applyOpacity(solid, a),
               ColorUtil.applyOpacity(solid & 16777215, a)
            },
            bar * 0.5F
         );
         Draw.rect(
            this.barX + this.barW * (alphaByte / 255.0F) - 1.5F * this.unit,
            this.alphaY - 2.0F * this.unit,
            3.0F * this.unit,
            bar + 4.0F * this.unit,
            ColorUtil.applyOpacity(-1, a),
            2.0F * this.unit
         );
         this.regions.add(new Menu.Region(this.barX, this.alphaY, this.barW, bar, 0, () -> {
            this.pickerDrag = 3;
            this.applyPicker();
         }));
      }
   }

   private void applyPicker() {
      if (this.pickerGet != null && this.pickerSet != null && this.pickerDrag != 0) {
         int current = this.pickerGet.getAsInt();
         int alphaByte = current >>> 24 & 0xFF;
         float[] hsb = Color.RGBtoHSB(current >> 16 & 0xFF, current >> 8 & 0xFF, current & 0xFF, null);
         if (this.pickerDrag == 1) {
            hsb[1] = clamp((this.mouseX - this.svX) / Math.max(1.0E-4F, this.svW));
            hsb[2] = 1.0F - clamp((this.mouseY - this.svY) / Math.max(1.0E-4F, this.svH));
         } else if (this.pickerDrag == 2) {
            hsb[0] = clamp((this.mouseX - this.barX) / Math.max(1.0E-4F, this.barW));
         } else {
            alphaByte = Math.round(clamp((this.mouseX - this.barX) / Math.max(1.0E-4F, this.barW)) * 255.0F);
         }

         int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 16777215;
         this.pickerSet.accept(alphaByte << 24 | rgb);
      }
   }

   private void drawDropdown() {
      float open = this.smooth(this.dropAnim, this.dropdownSetting != null ? 1.0F : 0.0F, 3.2F);
      if (!(open <= 0.01F) && !this.dropItems.isEmpty()) {
         float rowH = 32.0F * this.unit;
         float widest = 120.0F * this.unit;

         for (String item : this.dropItems) {
            widest = Math.max(widest, Fonts.inter_medium.getWidth(item, 16.0F * this.unit) + 44.0F * this.unit);
         }

         this.dropW = Math.min(210.0F * this.unit, widest);
         float full = rowH * this.dropItems.size() + 10.0F * this.unit;
         float h = full;
         float x = this.dropX - this.dropW;
         float y = this.dropY + 4.0F * this.unit;
         float pad = 6.0F * this.unit;
         float panelTop = Math.max(0.0F, this.oy) + pad;
         float panelBottom = Math.min(this.screenH, this.oy + 504.0F * this.unit) - pad;
         float rowTop = this.dropY - 24.0F * this.unit;
         float below = panelBottom - y;
         float above = rowTop - 4.0F * this.unit - panelTop;
         if (full > below) {
            if (full <= above) {
               y = rowTop - 4.0F * this.unit - full;
            } else if (above > below) {
               h = Math.max(rowH * 3.0F, above);
               y = rowTop - 4.0F * this.unit - h;
            } else {
               h = Math.max(rowH * 3.0F, below);
            }
         }

         if (y + h > this.screenH) {
            y = Math.max(0.0F, this.screenH - h);
         }

         this.dropMaxScroll = Math.max(0.0F, full - h);
         if (this.dropScrollReset) {
            this.dropScrollReset = false;
            int picked = Math.max(0, this.dropChecked.indexOf(Boolean.TRUE));
            this.dropScrollTarget = Math.max(0.0F, Math.min(this.dropMaxScroll, picked * rowH - (h - rowH) * 0.5F));
            this.dropScroll = this.dropScrollTarget;
         }

         this.dropScrollTarget = Math.max(0.0F, Math.min(this.dropMaxScroll, this.dropScrollTarget));
         this.dropScroll = this.dropScroll + (this.dropScrollTarget - this.dropScroll) * Math.min(1.0F, this.frameDelta * 14.0F);
         if (Math.abs(this.dropScrollTarget - this.dropScroll) < 0.05F) {
            this.dropScroll = this.dropScrollTarget;
         }

         if (x < 0.0F) {
            x = 0.0F;
         }

         float a = clamp(this.alpha * open);
         y -= (1.0F - open) * 10.0F * this.unit;
         float r = 8.0F * this.unit;
         if (this.blankView) {
            Draw.rect(x, y, this.dropW, h, ColorUtil.applyOpacity(-15594982, a), Math.min(12.0F * this.unit, h * 0.5F));
         }

         this.pill(x, y, this.dropW, h, this.unit, a);
         this.dropDrawX = x;
         this.dropDrawY = y;
         this.dropDrawH = h;
         Scissor.enable(x, y, this.dropW, h, 2.0F);
         float cursor = y + 5.0F * this.unit - this.dropScroll;

         for (int index = 0; index < this.dropItems.size(); index++) {
            String item = this.dropItems.get(index);
            boolean checked = this.dropChecked.get(index);
            float stagger = clamp(open * (1.0F + Math.max(0, this.dropItems.size() - 1) * 0.06F) - index * 0.06F);
            float eased = stagger * stagger * (3.0F - 2.0F * stagger);
            float itemA = a * eased;
            float slide = (1.0F - eased) * 12.0F * this.unit;
            float itemTextY = cursor + (rowH - Fonts.inter_medium.getHeight(16.0F * this.unit)) * 0.5F;
            float textMax = this.dropW - 44.0F * this.unit;
            ru.avdeeeeeva.utils.animation.Animation tick = this.checkAnim
               .computeIfAbsent(this.dropdownKey + item, ignored -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(checked ? 1.0F : 0.0F));
            float on = this.smooth(tick, checked ? 1.0F : 0.0F, 3.2F);
            this.marquee(
               Fonts.inter_medium,
               item,
               x + 10.0F * this.unit + slide,
               itemTextY,
               textMax,
               16.0F * this.unit,
               ColorUtil.applyOpacity(ColorUtil.interpolateColor2(XmasTheme.muted(-9276551), -3223598, on), itemA)
            );
            if (on > 0.01F) {
               float check = 16.0F * this.unit;
               float pop = 0.7F + 0.3F * on;
               Fonts.menu_icons
                  .draw(
                     glyph("check"),
                     x + this.dropW - 10.0F * this.unit - check + (check - check * pop) * 0.5F + slide,
                     cursor + (rowH - check * pop) * 0.5F,
                     check * pop,
                     ColorUtil.applyOpacity(accent(), itemA * on)
                  );
            }

            if (this.dropdownSetting != null && cursor + rowH > y && cursor < y + h) {
               float top = Math.max(cursor, y);
               float bottom = Math.min(cursor + rowH, y + h);
               this.regions.add(new Menu.Region(x, top, this.dropW, bottom - top, 0, this.dropActions.get(index)));
            }

            cursor += rowH;
         }

         if (this.dropMaxScroll > 0.0F) {
            float track = h - 12.0F * this.unit;
            float bar = Math.max(18.0F * this.unit, track * h / full);
            float barY = y + 6.0F * this.unit + (track - bar) * (this.dropScroll / this.dropMaxScroll);
            float barW = 3.0F * this.unit;
            Draw.rect(x + this.dropW - 5.0F * this.unit, barY, barW, bar, ColorUtil.applyOpacity(-7697519, a * 0.6F), barW * 0.5F);
         }

         Scissor.disable();
      }
   }

   private void typingText(Object key, String value, float x, float y, float maxWidth, float size, int color, boolean focused) {
      long now = this.closing ? this.transitionStarted : System.nanoTime();
      String previous = this.typedValues.get(key);
      int[] letters = value.codePoints().toArray();
      long[] starts = this.typedStarts.get(key);
      if (previous == null || !previous.equals(value)) {
         long[] updated = new long[letters.length];
         if (previous != null) {
            int[] oldLetters = previous.codePoints().toArray();

            int common;
            for (common = 0; common < Math.min(oldLetters.length, letters.length) && oldLetters[common] == letters[common]; common++) {
               updated[common] = starts[common];
            }

            for (int index = common; index < letters.length; index++) {
               updated[index] = now + Math.min(index - common, 5) * 20000000L;
            }
         }

         starts = updated;
         this.typedValues.put(key, value);
         this.typedStarts.put(key, updated);
      }

      if (!value.isEmpty() && !(maxWidth <= 0.0F)) {
         boolean appearing = false;

         for (long start : starts) {
            if (start != 0L && now - start < 220000000L) {
               appearing = true;
            }
         }

         if (appearing || focused) {
            float overflow = Math.max(0.0F, Fonts.inter_medium.getWidth(value, size) - maxWidth);
            float offset = focused ? overflow : 0.0F;
            Scissor.enable(x, y - size * 0.5F, maxWidth, size * 2.0F, 2.0F);

            try {
               if (!appearing) {
                  Fonts.inter_medium.draw(value, x - offset, y, size, color);
                  return;
               }

               int position = 0;

               for (int index = 0; index < letters.length; index++) {
                  String letter = new String(Character.toChars(letters[index]));
                  float reveal = starts[index] == 0L ? 1.0F : cubicOut(clamp((float)(now - starts[index]) / 2.2E8F));
                  float letterX = x - offset + Fonts.inter_medium.getWidth(value.substring(0, position), size);
                  Fonts.inter_medium.draw(letter, letterX, y + (1.0F - reveal) * 5.0F * this.unit, size, ColorUtil.applyOpacity(color, reveal));
                  position += Character.charCount(letters[index]);
               }
            } finally {
               Scissor.disable();
            }

            return;
         }

         this.marquee(Fonts.inter_medium, value, x, y, maxWidth, size, color);
      }
   }

   private void marquee(Font font, String value, float x, float y, float maxWidth, float size, int color) {
      float width = font.getWidth(value, size);
      if (!(width <= maxWidth) && !(maxWidth <= 0.0F)) {
         float over = width - maxWidth;
         float period = 2400.0F + over * 22.0F;
         float t = (float)(System.currentTimeMillis() % (long)period) / period;
         float phase = t < 0.5F ? t * 2.0F : (1.0F - t) * 2.0F;
         phase = phase * phase * (3.0F - 2.0F * phase);
         Scissor.enable(x, y - size * 0.5F, maxWidth, size * 2.0F, 2.0F);
         font.draw(value, x - over * phase, y, size, color);
         Scissor.disable();
      } else {
         font.draw(value, x, y, size, color);
      }
   }

   private float modalRowHeight(Setting<?> setting) {
      return setting instanceof PixelCanvasSetting canvas ? 34.0F + canvas.size * 11.0F : 24.0F;
   }

   private void drawCanvasRow(float x, float y, float w, PixelCanvasSetting canvas, float a) {
      float u = this.unit;
      int n = canvas.size;
      float rowH = this.modalRowHeight(canvas) * u;
      float top = y + 12.0F * u - rowH * 0.5F;
      float left = x + 12.0F * u;
      this.text(Fonts.inter_medium, canvas.getName(), left, top + 2.5F * u, 13.0F * u, ColorUtil.applyOpacity(-3223598, a));
      String hint = "Left paint  ·  Right erase";
      float hintW = Fonts.inter_medium.getWidth(hint, 10.5F * u);
      this.text(Fonts.inter_medium, hint, x + w - 12.0F * u - hintW, top + 4.0F * u, 10.5F * u, ColorUtil.applyOpacity(-9737100, a));
      float cs = this.canvasCellOverride > 0.0F ? this.canvasCellOverride : 11.0F * u;
      float gx = left;
      float gy = top + 24.0F * u;
      float gs = cs * n;
      this.canvasGridX = left;
      this.canvasGridY = gy;
      this.canvasCellSize = cs;
      int[] cells = canvas.cells();
      if (this.canvasPainting == canvas && this.canvasPaintButton >= 0) {
         boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), this.canvasPaintButton) == 1;
         if (held) {
            this.canvasPaint(canvas, this.mouseX, this.mouseY, this.canvasPaintButton == 1 || this.canvasEraser);
         } else {
            this.canvasPaintButton = -1;
         }
      }

      Draw.rect(left - 4.0F * u, gy - 4.0F * u, gs + 8.0F * u, gs + 8.0F * u, ColorUtil.applyOpacity(352321535, a), 7.0F * u);
      Draw.rect(left, gy, gs, gs, ColorUtil.applyOpacity(railTint(), a), 3.0F * u);

      for (int j = 0; j < n; j++) {
         for (int i = 0; i < n; i++) {
            float cx = gx + i * cs;
            float cy = gy + j * cs;
            boolean axis = i == n / 2 || j == n / 2;
            int bg = axis ? -14540244 : -15000798;
            Draw.rect(cx + 0.5F * u, cy + 0.5F * u, cs - 1.0F * u, cs - 1.0F * u, ColorUtil.applyOpacity(bg, a), 1.5F * u);
            int c = cells[j * n + i];
            if (c >>> 24 != 0) {
               Draw.rect(cx + 0.5F * u, cy + 0.5F * u, cs - 1.0F * u, cs - 1.0F * u, ColorUtil.applyOpacity(c, a), 1.5F * u);
            }
         }
      }

      int hover = this.canvasCell(canvas, this.mouseX, this.mouseY);
      if (hover >= 0) {
         for (int t : this.canvasTargets(n, hover)) {
            Draw.outline(gx + t % n * cs, gy + t / n * cs, cs, cs, 1.0F * u, ColorUtil.applyOpacity(this.canvasEraser ? -42406 : -1, a), 1.5F * u);
         }
      }

      this.regions.add(new Menu.Region(gx, gy, gs, gs, 0, () -> this.canvasStart(canvas, 0)));
      this.regions.add(new Menu.Region(gx, gy, gs, gs, 1, () -> this.canvasStart(canvas, 1)));
      if (!this.canvasGridOnly) {
         float rx = gx + gs + 14.0F * u;
         float colW = x + w - 12.0F * u - rx;
         float labelSize = 10.5F * u;
         int labelColor = ColorUtil.applyOpacity(-9737100, a);
         this.text(Fonts.inter_medium, "Colour", rx, gy - 1.0F * u, labelSize, labelColor);
         float cy0 = gy + 12.0F * u;
         float ch = 24.0F * u;
         boolean pickerHere = this.pickerOpen && this.pickerOwner == canvas;
         boolean colorHover = this.mouseX >= rx && this.mouseX <= rx + colW && this.mouseY >= cy0 && this.mouseY <= cy0 + ch;
         Draw.rect(rx, cy0, colW, ch, ColorUtil.applyOpacity(!colorHover && !pickerHere ? 268435455 : 452984831, a), 6.0F * u);
         Draw.outline(rx, cy0, colW, ch, 1.0F * u, ColorUtil.applyOpacity(pickerHere ? accent() : 352321535, a), 6.0F * u);
         float sq = ch - 8.0F * u;
         Draw.rect(rx + 4.0F * u, cy0 + 4.0F * u, sq, sq, ColorUtil.applyOpacity(this.canvasColor | 0xFF000000, a), 4.0F * u);
         Draw.outline(rx + 4.0F * u, cy0 + 4.0F * u, sq, sq, 1.0F * u, ColorUtil.applyOpacity(587202559, a), 4.0F * u);
         String hex = String.format("#%06X", this.canvasColor & 16777215);
         this.text(
            Fonts.inter_medium,
            hex,
            rx + sq + 11.0F * u,
            cy0 + (ch - Fonts.inter_medium.getHeight(12.0F * u)) * 0.5F,
            12.0F * u,
            ColorUtil.applyOpacity(-3223598, a)
         );
         String pick = pickerHere ? "Close" : "Pick";
         float pickW = Fonts.inter_medium.getWidth(pick, 11.0F * u);
         this.text(
            Fonts.inter_medium,
            pick,
            rx + colW - 8.0F * u - pickW,
            cy0 + (ch - Fonts.inter_medium.getHeight(11.0F * u)) * 0.5F,
            11.0F * u,
            ColorUtil.applyOpacity(accent(), a)
         );
         this.regions.add(new Menu.Region(rx, cy0, colW, ch, 0, () -> this.openSidePicker(canvas, () -> this.canvasColor, cx -> {
            this.canvasColor = cx >>> 24 == 0 ? cx | 0xFF000000 : cx;
            this.canvasEraser = false;
         }, cy0)));
         float toolsY = cy0 + ch + 8.0F * u;
         this.text(Fonts.inter_medium, "Tools", rx, toolsY, labelSize, labelColor);
         float bg = 5.0F * u;
         float bw = (colW - bg) * 0.5F;
         float bh = 19.0F * u;
         float by = toolsY + 12.0F * u;
         this.drawPillButton(rx, by, bw, bh, "Eraser", this.canvasEraser ? accent() : -3223598, () -> this.canvasEraser = !this.canvasEraser);
         this.drawPillButton(
            rx + bw + bg,
            by,
            bw,
            bh,
            this.canvasMirror ? "Mirror On" : "Mirror Off",
            this.canvasMirror ? accent() : -3223598,
            () -> this.canvasMirror = !this.canvasMirror
         );
         this.drawPillButton(rx, by + bh + bg, bw, bh, "Clear", -45747, () -> {
            canvas.setCells(new int[n * n]);
            GuiSounds.chipMulti(false);
         });
         this.drawPillButton(rx + bw + bg, by + bh + bg, bw, bh, "Default", -3223598, () -> {
            canvas.setCells(canvas.defaults);
            GuiSounds.chipMulti(true);
         });
         float previewLabelY = by + 2.0F * bh + bg + 6.0F * u;
         this.text(Fonts.inter_medium, "Preview", rx, previewLabelY, labelSize, labelColor);
         float pvY = previewLabelY + 12.0F * u;
         float pvH = gy + gs - pvY;
         if (pvH > 16.0F * u) {
            Draw.rect(rx, pvY, colW, pvH, ColorUtil.applyOpacity(268435455, a), 6.0F * u);
            Draw.outline(rx, pvY, colW, pvH, 1.0F * u, ColorUtil.applyOpacity(352321535, a), 6.0F * u);
            float ps = canvas.previewPixel.get();
            float ccx = rx + colW * 0.5F;
            float ccy = pvY + pvH * 0.5F;
            Scissor.enable(rx, pvY, colW, pvH, 2.0F);

            for (int j = 0; j < n; j++) {
               for (int ix = 0; ix < n; ix++) {
                  int c = cells[j * n + ix];
                  if (c >>> 24 != 0) {
                     Draw.rect(ccx + (ix - n / 2) * ps - ps * 0.5F, ccy + (j - n / 2) * ps - ps * 0.5F, ps, ps, ColorUtil.applyOpacity(c, a));
                  }
               }
            }

            Scissor.disable();
         }
      }
   }

   private float drawCanvasTools(float rx, float top, float colW, PixelCanvasSetting canvas, float a) {
      float u = this.unit;
      int n = canvas.size;
      float labelSize = 10.5F * u;
      float gy = top + 1.0F * u;
      int labelColor = ColorUtil.applyOpacity(-9737100, a);
      this.text(Fonts.inter_medium, "Colour", rx, gy - 1.0F * u, labelSize, labelColor);
      float cy0 = gy + 12.0F * u;
      float ch = 24.0F * u;
      boolean pickerHere = this.pickerOpen && this.pickerOwner == canvas;
      boolean colorHover = this.mouseX >= rx && this.mouseX <= rx + colW && this.mouseY >= cy0 && this.mouseY <= cy0 + ch;
      Draw.rect(rx, cy0, colW, ch, ColorUtil.applyOpacity(!colorHover && !pickerHere ? 268435455 : 452984831, a), 6.0F * u);
      Draw.outline(rx, cy0, colW, ch, 1.0F * u, ColorUtil.applyOpacity(pickerHere ? accent() : 352321535, a), 6.0F * u);
      float sq = ch - 8.0F * u;
      Draw.rect(rx + 4.0F * u, cy0 + 4.0F * u, sq, sq, ColorUtil.applyOpacity(this.canvasColor | 0xFF000000, a), 4.0F * u);
      Draw.outline(rx + 4.0F * u, cy0 + 4.0F * u, sq, sq, 1.0F * u, ColorUtil.applyOpacity(587202559, a), 4.0F * u);
      String hex = String.format("#%06X", this.canvasColor & 16777215);
      this.text(
         Fonts.inter_medium,
         hex,
         rx + sq + 11.0F * u,
         cy0 + (ch - Fonts.inter_medium.getHeight(12.0F * u)) * 0.5F,
         12.0F * u,
         ColorUtil.applyOpacity(-3223598, a)
      );
      String pick = pickerHere ? "Close" : "Pick";
      float pickW = Fonts.inter_medium.getWidth(pick, 11.0F * u);
      this.text(
         Fonts.inter_medium,
         pick,
         rx + colW - 8.0F * u - pickW,
         cy0 + (ch - Fonts.inter_medium.getHeight(11.0F * u)) * 0.5F,
         11.0F * u,
         ColorUtil.applyOpacity(accent(), a)
      );
      this.regions.add(new Menu.Region(rx, cy0, colW, ch, 0, () -> this.openSidePicker(canvas, () -> this.canvasColor, cx -> {
         this.canvasColor = cx >>> 24 == 0 ? cx | 0xFF000000 : cx;
         this.canvasEraser = false;
      }, cy0)));
      float toolsY = cy0 + ch + 8.0F * u;
      this.text(Fonts.inter_medium, "Tools", rx, toolsY, labelSize, labelColor);
      float bg = 5.0F * u;
      float bw = (colW - bg) * 0.5F;
      float bh = 19.0F * u;
      float by = toolsY + 12.0F * u;
      this.drawPillButton(rx, by, bw, bh, "Eraser", this.canvasEraser ? accent() : -3223598, () -> this.canvasEraser = !this.canvasEraser);
      this.drawPillButton(
         rx + bw + bg,
         by,
         bw,
         bh,
         this.canvasMirror ? "Mirror On" : "Mirror Off",
         this.canvasMirror ? accent() : -3223598,
         () -> this.canvasMirror = !this.canvasMirror
      );
      this.drawPillButton(rx, by + bh + bg, bw, bh, "Clear", -45747, () -> {
         canvas.setCells(new int[n * n]);
         GuiSounds.chipMulti(false);
      });
      this.drawPillButton(rx + bw + bg, by + bh + bg, bw, bh, "Default", -3223598, () -> {
         canvas.setCells(canvas.defaults);
         GuiSounds.chipMulti(true);
      });
      return by + 2.0F * bh + bg - top;
   }

   private static boolean isSidePanel(Setting<?> setting) {
      return setting instanceof PixelCanvasSetting
         || setting instanceof RegionKeysSetting
         || setting instanceof SlotGridSetting
         || setting instanceof SkyGallerySetting
         || setting instanceof AreaPanelSetting;
   }

   private boolean insideGallery(float px, float py) {
      return this.galleryW > 0.0F && px >= this.galleryX && px <= this.galleryX + this.galleryW && py >= this.galleryY && py <= this.galleryY + this.galleryH;
   }

   private void drawSkyGallery(Setting<?> requested, float a) {
      boolean want = requested != null && this.settingProgress(requested) > 0.5F;
      if (requested != null) {
         this.lastGallery = requested;
      }

      float vis = this.smooth(this.galleryAnim, want ? 1.0F : 0.0F, 3.2F);
      if (!(this.lastGallery instanceof AreaPanelSetting)) {
         this.areaViewW = 0.0F;
      }

      if (this.lastGallery instanceof AreaPanelSetting && vis > 0.01F) {
         this.drawAreaPanel(a, vis, want);
      } else if (this.lastGallery instanceof SkyGallerySetting gallery && !(vis <= 0.01F)) {
         if (this.galleryHidden && want) {
            this.galleryHidden = false;
            this.galleryOpenedAt = System.currentTimeMillis();
         }

         List<String> skies = gallery.target.values;
         float u = this.unit;
         float pad = 10.0F * u;
         float gap = 7.0F * u;
         float header = 22.0F * u;
         float pw = 230.0F * u;
         float tileW = (pw - 2.0F * pad - 0.0F * gap) / 1.0F;
         float thumbH = tileW * 0.5625F;
         float nameH = 13.0F * u;
         float tileH = thumbH + nameH;
         float sideGap = 6.0F * u;
         float px = this.ox + 800.0F * u + this.sideShift + sideGap;
         if (px + pw > this.screenW) {
            px = Math.max(0.0F, this.ox - sideGap - pw);
         }

         float py = this.oy;
         float ph = 504.0F * u;
         this.galleryX = px;
         this.galleryY = py;
         this.galleryW = pw;
         this.galleryH = ph;
         float pa = clamp(a * vis);
         float slide = (1.0F - vis) * 14.0F * u;
         float pop = 0.94F + 0.06F * vis;
         float dw = pw * pop;
         float dh = ph * pop;
         float dx = px + (pw - dw) * 0.5F;
         float dy = py + (ph - dh) * 0.5F + slide;
         this.sidePanelBg(dx, dy, dw, dh, pa);
         int regionsBefore = this.regions.size();
         float savedCardAlpha = this.cardAlpha;
         this.cardAlpha = vis;
         this.text(Fonts.inter_medium, "Skies", px + pad, py + 6.0F * u + slide, 13.0F * u, ColorUtil.applyOpacity(-3223598, pa));
         String hint = "Hover to preview  ·  click to use";
         float hintW = Fonts.inter_medium.getWidth(hint, 10.0F * u);
         this.text(Fonts.inter_medium, hint, px + pw - pad - hintW, py + 8.0F * u + slide, 10.0F * u, ColorUtil.applyOpacity(-9737100, pa));
         float gx = px + pad;
         float gy = py + header + slide;
         float gw = pw - 2.0F * pad;
         float gh = ph - header - pad * 0.6F;
         int rows = (skies.size() + 1 - 1) / 1;
         this.galleryMaxScroll = Math.max(0.0F, rows * (tileH + gap) - gap - gh);
         this.galleryScrollTarget = Math.max(0.0F, Math.min(this.galleryMaxScroll, this.galleryScrollTarget));
         if (this.galleryDragging) {
            boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
            if (!held) {
               this.galleryDragging = false;
            } else if (this.galleryMaxScroll > 0.0F) {
               float f = clamp((this.mouseY - gy) / Math.max(1.0F, gh));
               this.galleryScrollTarget = f * this.galleryMaxScroll;
            }
         }

         float scroll = this.smooth(this.galleryScrollAnim, this.galleryScrollTarget, 12.0F);
         float sinceOpen = (float)(System.currentTimeMillis() - this.galleryOpenedAt) / 1000.0F;
         Scissor.enable(gx - 2.0F * u, gy - 2.0F * u, gw + 4.0F * u, gh + 4.0F * u, 2.0F);
         boolean mouseInGrid = this.mouseX >= gx && this.mouseX <= gx + gw && this.mouseY >= gy && this.mouseY <= gy + gh;

         for (int i = 0; i < skies.size(); i++) {
            String name = skies.get(i);
            float tx = gx + i % 1 * (tileW + gap);
            float ty = gy + i / 1 * (tileH + gap) - scroll;
            if (!(ty + tileH < gy) && !(ty > gy + gh)) {
               int visibleRow = (int)Math.max(0.0F, (ty - gy) / (tileH + gap));
               float fadeIn = clamp((sinceOpen - 0.05F - visibleRow * 0.07F) / 0.32F);
               fadeIn = fadeIn * fadeIn * (3.0F - 2.0F * fadeIn);
               ty += (1.0F - fadeIn) * 12.0F * u;
               float tilePa = pa * fadeIn;
               boolean hovered = want && mouseInGrid && this.mouseX >= tx && this.mouseX <= tx + tileW && this.mouseY >= ty && this.mouseY <= ty + tileH;
               boolean selected = gallery.target.is(name);
               Identifier picture = SkyPreviews.picture(name, hovered);
               float radius = 12.0F * u;
               Draw.rect(tx, ty, tileW, thumbH, ColorUtil.applyOpacity(railTint(), tilePa), radius);
               if (picture != null) {
                  Draw.texture(picture, tx, ty, tileW, thumbH, 0.0F, 1.0F, 1.0F, 0.0F, ColorUtil.applyOpacity(-1, tilePa), 1.0F, radius);
               }

               if (selected) {
                  Draw.outline(tx, ty, tileW, thumbH, 1.6F * u, ColorUtil.applyOpacity(accent(), tilePa), radius);
               } else if (hovered) {
                  Draw.outline(tx, ty, tileW, thumbH, 1.2F * u, ColorUtil.applyOpacity(-1996488705, tilePa), radius);
               } else {
                  Draw.outline(tx, ty, tileW, thumbH, 1.0F * u, ColorUtil.applyOpacity(352321535, tilePa), radius);
               }

               float size = 9.5F * u;
               float nw = Fonts.inter_medium.getWidth(name, size);
               if (nw > tileW) {
                  size *= tileW / nw;
                  nw = tileW;
               }

               int nameColor = selected ? accent() : (hovered ? -1 : -4934212);
               this.text(Fonts.inter_medium, name, tx + (tileW - nw) * 0.5F, ty + thumbH + 3.0F * u, size, ColorUtil.applyOpacity(nameColor, tilePa));
               float cy0 = Math.max(ty, gy);
               float cy1 = Math.min(ty + tileH, gy + gh);
               if (cy1 > cy0) {
                  this.regions.add(new Menu.Region(tx, cy0, tileW, cy1 - cy0, 0, () -> {
                     if (!gallery.target.is(name)) {
                        gallery.target.set(name);
                        GuiSounds.toggle(true);
                     }
                  }));
               }
            }
         }

         Scissor.disable();
         if (this.galleryMaxScroll > 0.5F) {
            float thumb = Math.max(18.0F * u, gh * gh / (gh + this.galleryMaxScroll));
            float thumbY = gy + (gh - thumb) * (scroll / this.galleryMaxScroll);
            boolean barHover = this.galleryDragging
               || this.mouseX >= px + pw - 10.0F * u && this.mouseX <= px + pw && this.mouseY >= gy && this.mouseY <= gy + gh;
            float barW = barHover ? 4.0F * u : 2.5F * u;
            Draw.rect(px + pw - 3.75F * u - barW * 0.5F, thumbY, barW, thumb, ColorUtil.applyOpacity(barHover ? -1711276033 : 1442840575, pa), barW * 0.5F);
            this.regions.add(new Menu.Region(px + pw - 10.0F * u, gy, 10.0F * u, gh, 0, () -> this.galleryDragging = true));
         }

         this.cardAlpha = savedCardAlpha;
         if (!want) {
            this.regions.subList(regionsBefore, this.regions.size()).clear();
         }
      } else {
         this.galleryW = 0.0F;
         this.areaViewW = 0.0F;
         this.galleryHidden = true;
         this.galleryDragging = false;
      }
   }

   private boolean insideAreaView(float x, float y) {
      return this.areaViewW > 0.0F
         && x >= this.areaViewX
         && x <= this.areaViewX + this.areaViewW
         && y >= this.areaViewY
         && y <= this.areaViewY + this.areaViewH;
   }

   private void drawAreaPanel(float a, float vis, boolean want) {
      AreaDig dig = AreaDig.get();
      if (dig == null) {
         this.galleryW = 0.0F;
      } else {
         float u = this.unit;
         float pad = 14.0F * u;
         float header = 44.0F * u;
         float pw = 230.0F * u;
         float sideGap = 6.0F * u;
         float px = this.ox + 800.0F * u + this.sideShift + sideGap;
         if (px + pw > this.screenW) {
            px = Math.max(0.0F, this.ox - sideGap - pw);
         }

         float py = this.oy;
         float ph = 504.0F * u;
         this.galleryX = px;
         this.galleryY = py;
         this.galleryW = pw;
         this.galleryH = ph;
         this.galleryMaxScroll = 0.0F;
         float pa = clamp(a * vis);
         float slide = (1.0F - vis) * 14.0F * u;
         float pop = 0.94F + 0.06F * vis;
         float dw = pw * pop;
         float dh = ph * pop;
         this.sidePanelBg(px + (pw - dw) * 0.5F, py + (ph - dh) * 0.5F + slide, dw, dh, pa);
         int regionsBefore = this.regions.size();
         float savedCardAlpha = this.cardAlpha;
         this.cardAlpha = vis;
         int muted = ColorUtil.applyOpacity(-7435878, pa);
         int light = ColorUtil.applyOpacity(-3223598, pa);
         float top = py + slide;
         this.text(Fonts.inter_medium, "Area", px + pad, top + 12.0F * u, 13.0F * u, light);
         String hint = "Drag to spin  ·  scroll to zoom";
         float hintW = Fonts.inter_medium.getWidth(hint, 10.0F * u);
         this.text(Fonts.inter_medium, hint, px + pad, top + 28.0F * u, 10.0F * u, muted);
         float mapW = pw - 2.0F * pad;
         float mx = px + pad;
         float my = top + header;
         Draw.rect(mx - 3.0F * u, my - 3.0F * u, mapW + 6.0F * u, mapW + 6.0F * u, ColorUtil.applyOpacity(352321535, pa), 7.0F * u);
         Draw.rect(mx, my, mapW, mapW, ColorUtil.applyOpacity(railTint(), pa), 4.0F * u);
         this.areaViewX = mx;
         this.areaViewY = my;
         this.areaViewW = mapW;
         this.areaViewH = mapW;
         if (dig.preview().viewGrid()[0] > 0) {
            Identifier picture = AreaView.picture(dig.preview());
            if (picture != null) {
               Draw.texture(picture, mx, my, mapW, mapW, 0.0F, 1.0F, 1.0F, 0.0F, ColorUtil.applyOpacity(-1, pa), 1.0F, 4.0F * u);
            }

            if (this.areaDragging) {
               boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) == 1;
               if (!held) {
                  this.areaDragging = false;
               } else {
                  AreaView.drag((this.mouseX - this.areaDragX) / u, (this.mouseY - this.areaDragY) / u);
                  this.areaDragX = this.mouseX;
                  this.areaDragY = this.mouseY;
               }
            }

            this.regions.add(new Menu.Region(mx, my, mapW, mapW, 0, () -> {
               this.areaDragging = true;
               this.areaDragX = this.mouseX;
               this.areaDragY = this.mouseY;
            }));
            if (dig.preview().viewStep() > 1) {
               String scale = "1 cube = " + dig.preview().viewStep() + " blocks";
               this.text(Fonts.inter_medium, scale, mx + 5.0F * u, my + mapW - 14.0F * u, 9.0F * u, muted);
            }
         } else {
            this.areaDragging = false;
            String none = "Turn on Freecam, left and right click two corners";
            float nw = Fonts.inter_medium.getWidth(none, 10.5F * u);
            this.text(Fonts.inter_medium, none, mx + (mapW - nw) * 0.5F, my + mapW * 0.5F - 5.0F * u, 10.5F * u, muted);
         }

         float ly = my + mapW + 12.0F * u;
         String[] names = new String[]{"Lava", "Water", "Area"};
         int[] colors = new int[]{-35816, -13669121, -5622785};
         float lx = mx;

         for (int i = 0; i < names.length; i++) {
            float sq = 7.0F * u;
            Draw.rect(lx, ly + 1.5F * u, sq, sq, ColorUtil.applyOpacity(colors[i], pa), 2.0F * u);
            Draw.outline(lx, ly + 1.5F * u, sq, sq, 0.8F * u, ColorUtil.applyOpacity(822083583, pa), 2.0F * u);
            this.text(Fonts.inter_medium, names[i], lx + sq + 3.0F * u, ly + 1.0F * u, 9.0F * u, muted);
            lx += sq + 6.0F * u + Fonts.inter_medium.getWidth(names[i], 9.0F * u);
         }

         String through = "seen through blocks";
         this.text(Fonts.inter_medium, through, mx, ly + 15.0F * u, 9.0F * u, muted);
         float ty = ly + 32.0F * u;
         int[] size = dig.areaSize();
         String sizeText = size == null ? "No area yet" : size[0] + " wide  ·  " + size[1] + " high  ·  " + size[2] + " long";
         this.text(Fonts.inter_medium, sizeText, mx, ty, 11.0F * u, light);
         if (size != null) {
            String vol = String.format("%,d blocks", (long)size[0] * size[1] * size[2]);
            this.text(Fonts.inter_medium, vol, mx, ty + 13.0F * u, 10.0F * u, muted);
         }

         ty += 30.0F * u;
         this.text(Fonts.inter_medium, "Corner 1", mx, ty, 10.0F * u, muted);
         this.text(Fonts.inter_medium, dig.cornerText(1), mx + 48.0F * u, ty, 10.0F * u, light);
         this.text(Fonts.inter_medium, "Corner 2", mx, ty + 13.0F * u, 10.0F * u, muted);
         this.text(Fonts.inter_medium, dig.cornerText(2), mx + 48.0F * u, ty + 13.0F * u, 10.0F * u, light);
         ty += 32.0F * u;
         this.text(Fonts.inter_medium, "Pickaxe", mx, ty, 10.0F * u, muted);
         float bh = 20.0F * u;
         float bgap = 5.0F * u;
         float bw = (mapW - bgap) * 0.5F;
         float by = ty + 16.0F * u;
         boolean drill = dig.drillMode();
         this.drawPillButton(mx, by, bw, bh, "Normal", !drill ? accent() : -3223598, () -> dig.setDrillMode(false));
         this.drawPillButton(mx + bw + bgap, by, bw, bh, "Drill", drill ? accent() : -3223598, () -> dig.setDrillMode(true));
         ty = by + bh + 14.0F * u;
         this.text(Fonts.inter_medium, "Drill slot", mx, ty, 10.0F * u, drill ? muted : ColorUtil.applyOpacity(-12237235, pa));
         int current = dig.drillSlot();
         float sy = ty + 12.0F * u;
         float slotGap = 3.0F * u;
         float slotW = (mapW - 9.0F * slotGap) / 10.0F;

         for (int i = 0; i <= 9; i++) {
            int value = i;
            float bx = mx + i * (slotW + slotGap);
            boolean active = current == i;
            boolean hover = this.mouseX >= bx && this.mouseX <= bx + slotW && this.mouseY >= sy && this.mouseY <= sy + slotW;
            Draw.rect(bx, sy, slotW, slotW, ColorUtil.applyOpacity(active ? 822083583 : (hover ? 419430399 : 218103807), pa), 4.0F * u);
            Draw.outline(bx, sy, slotW, slotW, (active ? 1.4F : 0.8F) * u, ColorUtil.applyOpacity(active ? accent() : 587202559, pa), 4.0F * u);
            if (i == 0) {
               String auto = "A";
               float aw = Fonts.inter_medium.getWidth(auto, 10.0F * u);
               this.text(
                  Fonts.inter_medium,
                  auto,
                  bx + (slotW - aw) * 0.5F,
                  sy + (slotW - Fonts.inter_medium.getHeight(10.0F * u)) * 0.5F,
                  10.0F * u,
                  ColorUtil.applyOpacity(active ? accent() : -3223598, pa)
               );
            } else {
               ItemStack stack = dig.hotbarStack(i - 1);
               if (!stack.isEmpty()) {
                  float isz = slotW * 0.78F;
                  this.drawGuiItem(stack, bx + (slotW - isz) * 0.5F, sy + (slotW - isz) * 0.5F, isz, pa, bx, sy, slotW, slotW);
               }

               String num = String.valueOf(i);
               this.text(Fonts.inter_medium, num, bx + 1.5F * u, sy + 0.5F * u, 7.0F * u, ColorUtil.applyOpacity(active ? accent() : -7697517, pa));
            }

            this.regions.add(new Menu.Region(bx, sy, slotW, slotW, 0, () -> {
               dig.setDrillSlot(value);
               GuiSounds.toggle(true);
            }));
         }

         String slotHint = current == 0 ? "Auto: finds the item with \"Drill\" in its name" : "Uses hotbar slot " + current;
         this.text(Fonts.inter_medium, slotHint, mx, sy + slotW + 7.0F * u, 9.0F * u, muted);
         this.cardAlpha = savedCardAlpha;
         if (!want) {
            this.regions.subList(regionsBefore, this.regions.size()).clear();
         }
      }
   }

   private float sidePanelHeight(Setting<?> setting) {
      float u = this.unit;
      if (setting instanceof SlotGridSetting) {
         return 188.0F * u;
      } else if (setting instanceof RegionKeysSetting keys) {
         float list = keys.keys().size() * 28.0F + 26.0F;
         return (22.0F + Math.max(153.0F, list) + 14.0F) * u;
      } else {
         return this.modalRowHeight(setting) * u + 8.0F * u;
      }
   }

   private void drawCanvasPanel(Setting<?> requested, Module module, float a) {
      float open = 1.0F;
      if (requested == null) {
         this.canvasDismissed = false;
      } else if (module != this.canvasOwner) {
         this.canvasOwner = module;
         this.canvasDismissed = false;
      }

      boolean want = requested != null && !this.canvasDismissed && this.settingProgress(requested) > 0.5F;
      if (requested != null) {
         this.lastCanvas = requested;
      }

      if (!want && this.pickerOpen && this.pickerSide) {
         this.pickerOpen = false;
         this.pickerOwner = null;
         this.pickerSide = false;
      }

      if (!want && this.editing == this.keyNameEdit && this.keyNameEdit != null) {
         this.editing = null;
      }

      Setting<?> canvas = this.lastCanvas;
      float vis = this.smooth(this.canvasPanelAnim, want ? 1.0F : 0.0F, 3.2F);
      if (canvas != null && !(vis <= 0.01F)) {
         float u = this.unit;
         float pw = 362.0F * u;
         float ph = this.sidePanelHeight(canvas);
         float gap = 6.0F * u;
         float px = this.ox + 800.0F * u + this.sideShift + gap;
         float py = this.oy;
         if (px + pw > this.screenW) {
            px = Math.max(0.0F, this.ox - gap - pw);
         }

         if (py + ph > this.screenH) {
            py = Math.max(0.0F, this.screenH - ph);
         }

         this.canvasPanelX = px;
         this.canvasPanelY = py;
         this.canvasPanelW = pw;
         this.canvasPanelH = ph;
         float pop = 0.92F + 0.08F * open * vis;
         float dw = pw * pop;
         float dh = ph * pop;
         float dx = px + (pw - dw) * 0.5F - (1.0F - vis) * 14.0F * u;
         float dy = py + (ph - dh) * 0.5F;
         float pa = clamp(a * vis);
         this.sidePanelBg(dx, dy, dw, dh, pa);
         Scissor.enable(dx, dy, dw, dh, 2.0F);
         float top = py + 4.0F * u;
         int regionsBefore = this.regions.size();
         float savedCardAlpha = this.cardAlpha;
         this.cardAlpha = vis;
         if (canvas instanceof PixelCanvasSetting pixel) {
            float rowH = this.modalRowHeight(pixel) * u;
            this.drawCanvasRow(px, top - 12.0F * u + rowH * 0.5F, pw, pixel, pa);
         } else if (canvas instanceof RegionKeysSetting keys) {
            this.drawRegionKeys(px, top, pw, keys, pa);
         } else if (canvas instanceof SlotGridSetting slots) {
            this.drawSlotGrid(px, top, pw, slots, pa);
         }

         this.cardAlpha = savedCardAlpha;
         if (!want) {
            this.regions.subList(regionsBefore, this.regions.size()).clear();
         }

         Scissor.disable();
      } else {
         this.canvasPanelW = 0.0F;
      }
   }

   private int slotAt(float gx, float gy, float cs, float gap, float mx, float my) {
      for (int i = 0; i < 9; i++) {
         float cx = gx + i % 3 * (cs + gap);
         float cy = gy + i / 3 * (cs + gap);
         if (mx >= cx && mx < cx + cs && my >= cy && my < cy + cs) {
            return i;
         }
      }

      return -1;
   }

   private void drawSlotGrid(float x, float top, float w, SlotGridSetting setting, float a) {
      float u = this.unit;
      float left = x + 12.0F * u;
      int muted = ColorUtil.applyOpacity(-9737100, a);
      this.text(Fonts.inter_medium, setting.getName(), left, top + 2.5F * u, 13.0F * u, ColorUtil.applyOpacity(-3223598, a));
      String hint = "Left select  ·  Right remove";
      float hintW = Fonts.inter_medium.getWidth(hint, 10.5F * u);
      this.text(Fonts.inter_medium, hint, x + w - 12.0F * u - hintW, top + 4.0F * u, 10.5F * u, muted);
      float cs = 46.0F * u;
      float gap = 6.0F * u;
      float gx = left;
      float gy = top + 22.0F * u;
      float gs = cs * 3.0F + gap * 2.0F;
      if (this.slotPainting == setting && this.slotPaintButton >= 0) {
         boolean held = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), this.slotPaintButton) == 1;
         int under = held ? this.slotAt(left, gy, cs, gap, this.mouseX, this.mouseY) : -1;
         if (!held) {
            this.slotPaintButton = -1;
         } else if (under >= 0 && setting.get(under) != (this.slotPaintButton == 0)) {
            setting.put(under, this.slotPaintButton == 0);
            GuiSounds.toggle(this.slotPaintButton == 0);
         }
      }

      Draw.rect(left - 4.0F * u, gy - 4.0F * u, gs + 8.0F * u, gs + 8.0F * u, ColorUtil.applyOpacity(352321535, a), 15.0F * u);
      int hover = this.slotAt(left, gy, cs, gap, this.mouseX, this.mouseY);

      for (int i = 0; i < 9; i++) {
         int slot = i;
         float cx = gx + i % 3 * (cs + gap);
         float cy = gy + i / 3 * (cs + gap);
         boolean on = setting.get(i);
         this.barFill(cx, cy, cs, cs, a, 11.0F * u);
         if (on) {
            Draw.rect(cx, cy, cs, cs, ColorUtil.applyOpacity(-1750963, a * 0.88F), 11.0F * u);
            Draw.outline(cx, cy, cs, cs, 1.2F * u, ColorUtil.applyOpacity(-34178, a), 11.0F * u);
            float dw = cs * 0.38F;
            float dh = 3.0F * u;
            Draw.rect(cx + (cs - dw) * 0.5F, cy + (cs - dh) * 0.5F, dw, dh, ColorUtil.applyOpacity(-1, a * 0.9F), dh * 0.5F);
         } else {
            Draw.outline(cx, cy, cs, cs, 1.0F * u, ColorUtil.applyOpacity(352321535, a), 11.0F * u);
         }

         if (hover == i) {
            Draw.outline(cx, cy, cs, cs, 1.2F * u, ColorUtil.applyOpacity(on ? -1 : -1996488705, a), 11.0F * u);
         }

         this.regions.add(new Menu.Region(cx, cy, cs, cs, 0, () -> {
            this.slotPainting = setting;
            this.slotPaintButton = 0;
            if (!setting.get(slot)) {
               setting.put(slot, true);
               GuiSounds.toggle(true);
            }
         }));
         this.regions.add(new Menu.Region(cx, cy, cs, cs, 1, () -> {
            this.slotPainting = setting;
            this.slotPaintButton = 1;
            if (setting.get(slot)) {
               setting.put(slot, false);
               GuiSounds.toggle(false);
            }
         }));
      }

      float rx = gx + gs + 16.0F * u;
      float colW = x + w - 12.0F * u - rx;
      this.text(Fonts.inter_medium, "Disabled", rx, gy - 1.0F * u, 10.5F * u, muted);
      String count = setting.count() + " / 9";
      this.text(Fonts.inter_medium, count, rx, gy + 12.0F * u, 20.0F * u, ColorUtil.applyOpacity(setting.count() > 0 ? -1750963 : -3223598, a));
      float infoY = gy + 40.0F * u;
      this.text(Fonts.inter_medium, "Opening a crafter", rx, infoY, 10.5F * u, muted);
      this.text(Fonts.inter_medium, "disables the red slots", rx, infoY + 13.0F * u, 10.5F * u, muted);
      float bh = 22.0F * u;
      this.drawPillButton(rx, gy + gs - bh, colW, bh, "Clear", -45747, () -> {
         setting.clear();
         GuiSounds.chipMulti(false);
      });
   }

   private void drawRegionKeys(float x, float top, float w, RegionKeysSetting setting, float a) {
      float u = this.unit;
      List<RegionKeysSetting.Key> keys = setting.keys();
      if (this.selectedKey >= keys.size()) {
         this.selectedKey = Math.max(0, keys.size() - 1);
      }

      RegionKeysSetting.Key selected = keys.isEmpty() ? null : keys.get(this.selectedKey);
      float left = x + 12.0F * u;
      int muted = ColorUtil.applyOpacity(-9737100, a);
      this.text(Fonts.inter_medium, "Map Keys", left, top + 2.5F * u, 13.0F * u, ColorUtil.applyOpacity(-3223598, a));
      String hint = selected == null ? "Add a key to start" : "Click squares to add to the selected key";
      float hintW = Fonts.inter_medium.getWidth(hint, 10.5F * u);
      this.text(Fonts.inter_medium, hint, x + w - 12.0F * u - hintW, top + 4.0F * u, 10.5F * u, muted);
      float cs = (this.regionCell > 0.0F ? this.regionCell : 17.0F) * u;
      float gx = left;
      float gy = top + 22.0F * u;
      float gs = cs * 9.0F;
      Draw.rect(left - 4.0F * u, gy - 4.0F * u, gs + 8.0F * u, gs + 8.0F * u, ColorUtil.applyOpacity(352321535, a), 7.0F * u);
      Draw.rect(left, gy, gs, gs, ColorUtil.applyOpacity(railTint(), a), 3.0F * u);
      float label = 7.5F * u;

      for (int index = 0; index < 81; index++) {
         int id = RegionMapHud.regionId(index);
         float cx = gx + index % 9 * cs;
         float cy = gy + index / 9 * cs;
         RegionKeysSetting.Key key = setting.keyFor(id);
         boolean hover = this.mouseX >= cx && this.mouseX < cx + cs && this.mouseY >= cy && this.mouseY < cy + cs;
         int fill = key == null ? -14803418 : key.color | 0xFF000000;
         long now = System.currentTimeMillis();
         long[] anim = this.regionCellAnim.computeIfAbsent(id, k -> new long[]{fill, fill, 0L});
         if (anim[1] != fill) {
            float doneBefore = anim[2] == 0L ? 1.0F : clamp((float)(now - anim[2]) / 220.0F);
            anim[0] = ColorUtil.interpolateColor2((int)anim[0], (int)anim[1], doneBefore);
            anim[1] = fill;
            anim[2] = now;
         }

         float done = anim[2] == 0L ? 1.0F : clamp((float)(now - anim[2]) / 220.0F);
         float eased = 1.0F - (1.0F - done) * (1.0F - done);
         int shown = ColorUtil.interpolateColor2((int)anim[0], (int)anim[1], eased);
         float pop = 1.0F + 0.18F * (float)Math.sin(Math.PI * done) * (done < 1.0F ? 1.0F : 0.0F);
         float inset = 0.75F * u - (pop - 1.0F) * cs * 0.5F;
         Draw.rect(
            cx + inset, cy + inset, cs - 2.0F * inset, cs - 2.0F * inset, ColorUtil.applyOpacity(shown, a * (key == null ? 1.0F : 0.88F)), 2.5F * u * pop
         );
         if (key != null && key == selected) {
            Draw.outline(cx + 0.75F * u, cy + 0.75F * u, cs - 1.5F * u, cs - 1.5F * u, 1.2F * u, ColorUtil.applyOpacity(-1, a), 2.5F * u);
         } else if (hover) {
            Draw.outline(cx + 0.75F * u, cy + 0.75F * u, cs - 1.5F * u, cs - 1.5F * u, 1.0F * u, ColorUtil.applyOpacity(1728053247, a), 2.5F * u);
         }

         String num = String.valueOf(id);
         this.text(
            Fonts.inter_medium,
            num,
            cx + (cs - Fonts.inter_medium.getWidth(num, label)) * 0.5F,
            cy + (cs - Fonts.inter_medium.getHeight(label)) * 0.5F,
            label,
            ColorUtil.applyOpacity(key == null ? -7697517 : -1, a)
         );
         this.regions.add(new Menu.Region(cx, cy, cs, cs, 0, () -> {
            if (selected != null) {
               boolean had = selected.regions.remove(id);
               if (!had) {
                  for (RegionKeysSetting.Key other : setting.keys()) {
                     other.regions.remove(id);
                  }

                  selected.regions.add(id);
               }

               setting.save();
               GuiSounds.toggle(!had);
            }
         }));
         this.regions.add(new Menu.Region(cx, cy, cs, cs, 1, () -> {
            for (RegionKeysSetting.Key other : setting.keys()) {
               other.regions.remove(id);
            }

            setting.save();
            GuiSounds.toggle(false);
         }));
      }

      float rx = gx + gs + 14.0F * u;
      float colW = x + w - 12.0F * u - rx;
      float rowH = 24.0F * u;
      float ry = gy;

      for (int i = 0; i < keys.size(); i++) {
         RegionKeysSetting.Key keyx = keys.get(i);
         int index = i;
         boolean isSel = i == this.selectedKey;
         boolean hoverx = this.mouseX >= rx && this.mouseX <= rx + colW && this.mouseY >= ry && this.mouseY <= ry + rowH;
         float sel = this.ease("rk:sel:" + i, isSel ? 1.0F : 0.0F, 14.0F);
         float hov = this.ease("rk:hov:" + i, hoverx ? 1.0F : 0.0F, 16.0F);
         Draw.rect(rx, ry, colW, rowH, ColorUtil.applyOpacity(184549375, a), 6.0F * u);
         if (hov > 0.01F) {
            Draw.rect(rx, ry, colW, rowH, ColorUtil.applyOpacity(285212671, a * hov), 6.0F * u);
         }

         if (sel > 0.01F) {
            Draw.rect(rx, ry, colW, rowH, ColorUtil.applyOpacity(accent(), a * 0.16F * sel), 6.0F * u);
            Draw.outline(rx, ry, colW, rowH, 1.0F * u, ColorUtil.applyOpacity(accent(), a * sel), 6.0F * u);
         }

         this.regions.add(new Menu.Region(rx, ry, colW, rowH, 0, () -> {
            if (this.selectedKey != index) {
               this.selectedKey = index;
               if (this.editing == this.keyNameEdit) {
                  this.editing = null;
               }

               GuiSounds.toggle(true);
            }
         }));
         float sq = 14.0F * u;
         float sx = rx + 5.0F * u;
         float sy = ry + (rowH - sq) * 0.5F;
         Draw.rect(sx, sy, sq, sq, ColorUtil.applyOpacity(keyx.color | 0xFF000000, a), 4.0F * u);
         Draw.outline(sx, sy, sq, sq, 1.0F * u, ColorUtil.applyOpacity(654311423, a), 4.0F * u);
         float rowTop = ry;
         this.regions.add(new Menu.Region(sx - 2.0F * u, ry, sq + 4.0F * u, rowH, 0, () -> {
            this.selectedKey = index;
            this.openSidePicker(keyx, () -> keyx.color, cxx -> {
               keyx.color = cxx | 0xFF000000;
               setting.save();
            }, rowTop);
         }));
         String count = String.valueOf(keyx.regions.size());
         float delS = 12.0F * u;
         float delX = rx + colW - 6.0F * u - delS;
         float delY = ry + (rowH - delS) * 0.5F;
         float countW = Fonts.inter_medium.getWidth(count, 10.5F * u);
         float nameX = sx + sq + 7.0F * u;
         float nameMax = delX - 6.0F * u - countW - 6.0F * u - nameX;
         float nameY = ry + (rowH - Fonts.inter_medium.getHeight(12.0F * u)) * 0.5F;
         boolean editingThis = isSel && this.editing != null && this.editing == this.keyNameEdit;
         if (editingThis) {
            String value = this.keyNameEdit.getValue();
            this.typingText(this.keyNameEdit, value, nameX, nameY, nameMax, 12.0F * u, ColorUtil.applyOpacity(-3223598, a), true);
            float caretX = this.smooth(this.editCaret, Math.min(nameMax, Fonts.inter_medium.getWidth(value, 12.0F * u)), 7.0F);
            Draw.rect(nameX + caretX + 1.0F * u, nameY, Math.max(1.0F, 1.5F * u), 12.0F * u, ColorUtil.applyOpacity(-3223598, a), 0.75F * u);
         } else {
            this.marquee(
               Fonts.inter_medium,
               keyx.name.isEmpty() ? "Unnamed" : keyx.name,
               nameX,
               nameY,
               nameMax,
               12.0F * u,
               ColorUtil.applyOpacity(keyx.name.isEmpty() ? -9737100 : -3223598, a)
            );
         }

         this.regions.add(new Menu.Region(nameX, ry, nameMax, rowH, 0, () -> {
            if (this.selectedKey != index) {
               this.selectedKey = index;
               GuiSounds.toggle(true);
            } else {
               StringSetting edit = new StringSetting("keyx Name", keyx.name);
               edit.onAction(() -> {
                  keyx.name = RegionKeysSetting.clean(edit.getValue());
                  setting.save();
               });
               this.keyNameEdit = edit;
               this.editing = edit;
               this.editCaret.resetSmooth(Fonts.inter_medium.getWidth(keyx.name, 12.0F * u));
               GuiSounds.editStart();
            }
         }));
         this.text(Fonts.inter_medium, count, delX - 6.0F * u - countW, ry + (rowH - Fonts.inter_medium.getHeight(10.5F * u)) * 0.5F, 10.5F * u, muted);
         boolean delHover = this.mouseX >= delX && this.mouseX <= delX + delS && this.mouseY >= delY && this.mouseY <= delY + delS;
         int xc = ColorUtil.applyOpacity(delHover ? -42406 : -7697517, a);
         float c = delS * 0.5F;
         float arm = 3.5F * u;
         float th = 1.4F * u;

         for (int s = -1; s <= 1; s += 2) {
            for (float t = -arm; t <= arm; t += 0.5F * u) {
               Draw.rect(delX + c + t - th * 0.5F, delY + c + s * t - th * 0.5F, th, th, xc, th * 0.5F);
            }
         }

         this.regions.add(new Menu.Region(delX - 3.0F * u, ry, delS + 6.0F * u, rowH, 0, () -> {
            setting.keys().remove(keyx);
            setting.save();
            if (this.selectedKey >= setting.keys().size()) {
               this.selectedKey = Math.max(0, setting.keys().size() - 1);
            }

            if (this.editing == this.keyNameEdit) {
               this.editing = null;
            }

            if (this.pickerOwner == keyx) {
               this.pickerOpen = false;
               this.pickerOwner = null;
            }

            GuiSounds.chipMulti(false);
         }));
         ry += rowH + 4.0F * u;
      }

      this.drawPillButton(rx, ry + 2.0F * u, colW, 20.0F * u, "+ New keyx", accent(), () -> {
         setting.addKey("New keyx", -4952833);
         this.selectedKey = setting.keys().size() - 1;
         GuiSounds.chipMulti(true);
      });
   }

   private void canvasStart(PixelCanvasSetting canvas, int button) {
      this.canvasPainting = canvas;
      this.canvasPaintButton = button;
      this.canvasPaint(canvas, this.mouseX, this.mouseY, button == 1 || this.canvasEraser);
   }

   private int canvasCell(PixelCanvasSetting canvas, float mx, float my) {
      if (this.canvasCellSize <= 0.0F) {
         return -1;
      } else {
         int i = (int)Math.floor((mx - this.canvasGridX) / this.canvasCellSize);
         int j = (int)Math.floor((my - this.canvasGridY) / this.canvasCellSize);
         return i >= 0 && j >= 0 && i < canvas.size && j < canvas.size ? j * canvas.size + i : -1;
      }
   }

   private int[] canvasTargets(int n, int idx) {
      int i = idx % n;
      int j = idx / n;
      if (!this.canvasMirror) {
         return new int[]{idx};
      } else {
         int mi = n - 1 - i;
         int mj = n - 1 - j;
         return new int[]{j * n + i, j * n + mi, mj * n + i, mj * n + mi};
      }
   }

   private void canvasPaint(PixelCanvasSetting canvas, float mx, float my, boolean erase) {
      int idx = this.canvasCell(canvas, mx, my);
      if (idx >= 0) {
         int[] cells = (int[])canvas.cells().clone();
         int value = erase ? 0 : this.canvasColor;
         boolean changed = false;

         for (int t : this.canvasTargets(canvas.size, idx)) {
            if (cells[t] != value) {
               cells[t] = value;
               changed = true;
            }
         }

         if (changed) {
            canvas.setCells(cells);
         }
      }
   }

   private float settingProgress(Setting<?> setting) {
      Float cached = this.settingVis.get(setting);
      if (cached != null) {
         return cached;
      } else {
         boolean shown = setting == this.soloSetting
            || panelNow && this.popModule instanceof ClickGui clickGui && setting == clickGui.size
            || setting.getVisible() == null
            || setting.getVisible().get();
         ru.avdeeeeeva.utils.animation.Animation animation = this.settingAnim
            .computeIfAbsent(setting, ignored -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(shown ? 1.0F : 0.0F));
         float value = this.smooth(animation, shown ? 1.0F : 0.0F, 3.2F);
         this.settingVis.put(setting, value);
         return value;
      }
   }

   private static boolean supported(Setting<?> setting) {
      return setting instanceof BooleanSetting
         || setting instanceof SliderSetting
         || setting instanceof ModeSetting
         || setting instanceof ColorSetting
         || setting instanceof BindSetting
         || setting instanceof StringSetting
         || setting instanceof BlockListSetting
         || setting instanceof BlockColorListSetting
         || setting instanceof FriendListSetting
         || setting instanceof MultiBooleanSetting;
   }

   private static boolean hasSettings(Module module) {
      for (Setting<?> setting : module.getSettings()) {
         if (supported(setting)) {
            return true;
         }
      }

      return false;
   }

   private boolean isExpanded(Menu.Group group) {
      return this.settingsTarget == group.modules().getFirst() && this.soloSetting == null;
   }

   private float expandProgress(Menu.Group group) {
      String key = group.key();
      Float cached = this.cardProgress.get(key);
      if (cached != null) {
         return cached;
      } else {
         ru.avdeeeeeva.utils.animation.Animation animation = this.cardAnim
            .computeIfAbsent(key, ignored -> new ru.avdeeeeeva.utils.animation.Animation().resetSmooth(0.0F));
         float value = this.animate(animation, this.isExpanded(group) ? 1.0F : 0.0F, 7.0F, Easings.CUBIC_OUT);
         this.cardProgress.put(key, value);
         return value;
      }
   }

   private static float cardBase(Menu.Group group) {
      return group.modules().getFirst() instanceof Friends ? 68.0F : 58.0F;
   }

   private float cardHeight(Menu.Group group) {
      float base = cardBase(group);
      return base + (this.targetHeight(group) - base) * this.expandProgress(group);
   }

   private float targetHeight(Menu.Group group) {
      float rows = 0.0F;

      for (Setting<?> setting : group.modules().getFirst().getSettings()) {
         if (!isSidePanel(setting) && supported(setting)) {
            rows += (this.modalRowHeight(setting) + 5.0F) * this.settingProgress(setting);
         }
      }

      return cardBase(group) + rows + 8.0F;
   }

   private List<Menu.Section> sections() {
      List<Menu.Group> groups = this.groups();
      List<Menu.Section> sections = new ArrayList<>();
      if (this.displayed == Category.COMBAT && this.search.isBlank()) {
         List<Menu.Group> rest = new ArrayList<>(groups);

         for (Subcategory subcategory : COMBAT_SECTIONS) {
            List<Menu.Group> part = new ArrayList<>();

            for (Menu.Group group : groups) {
               if (group.subcategory() == subcategory) {
                  part.add(group);
               }
            }

            rest.removeAll(part);
            if (!part.isEmpty()) {
               sections.add(new Menu.Section(subcategory, split(part)));
            }
         }

         if (!rest.isEmpty()) {
            sections.add(new Menu.Section(null, split(rest)));
         }
      } else if (this.displayed == Category.DONUT && this.search.isBlank()) {
         List<Menu.Group> off = new ArrayList<>();
         List<Menu.Group> rest = new ArrayList<>();

         for (Menu.Group groupx : groups) {
            (groupx.subcategory() == Subcategory.ANTICHEAT_OFF ? off : rest).add(groupx);
         }

         sections.add(new Menu.Section(null, split(rest)));
         if (anticheatOff()) {
            sections.add(new Menu.Section(Subcategory.ANTICHEAT_OFF, split(off)));
         }
      } else {
         sections.add(new Menu.Section(null, split(groups)));
      }

      return sections;
   }

   private static List<List<Menu.Group>> split(List<Menu.Group> groups) {
      List<List<Menu.Group>> columns = new ArrayList<>();
      columns.add(new ArrayList<>());
      columns.add(new ArrayList<>());
      int index = 0;

      for (Menu.Group group : groups) {
         columns.get(index++ % 2).add(group);
      }

      return columns;
   }

   private float sectionHeaderHeight(Menu.Section section) {
      return section.subcategory() != null && section.subcategory().getIcon() != null ? 36.0F : 0.0F;
   }

   private float sectionHeight(Menu.Section section) {
      float tallest = 0.0F;

      for (List<Menu.Group> column : section.columns()) {
         float sum = 0.0F;

         for (Menu.Group group : column) {
            sum += this.cardHeight(group) + 8.0F;
         }

         tallest = Math.max(tallest, sum);
      }

      if (tallest == 0.0F && section.subcategory() == Subcategory.ANTICHEAT_OFF) {
         tallest = 20.0F;
      }

      return this.sectionHeaderHeight(section) + tallest;
   }

   private void drawSectionHeader(float x, float y, float w, Subcategory subcategory) {
      float u = this.unit;
      float iconSize = 22.0F * u;
      float iconY = y + 4.0F * u;
      Identifier icon = Identifier.of("client", "textures/combat_icons/" + subcategory.getIcon() + ".png");
      boolean warning = subcategory == Subcategory.ANTICHEAT_OFF;
      int red = warning ? warningRed(0.65F, 0.45F) : 0;
      Draw.antialiasedTexture(icon, x + 4.0F * u, iconY, iconSize, iconSize, this.contentFade(warning ? red : themed(-4609818)));
      float textX = x + 4.0F * u + iconSize + 5.0F * u;
      float textSize = 15.0F * u;
      this.text(
         Fonts.inter_medium,
         subcategory.getTitle(),
         textX,
         iconY + (iconSize - textSize) * 0.5F + 1.0F * u,
         textSize,
         this.contentFade(warning ? red : -1907994)
      );
      float textW = Fonts.inter_medium.getWidth(subcategory.getTitle(), textSize);
      float lineX = textX + textW + 12.0F * u;
      if (x + w > lineX) {
         if (warning) {
            Draw.rect(lineX, iconY + iconSize * 0.5F - 0.5F * u, x + w - lineX, 1.5F * u, this.contentFade(ColorUtil.applyOpacity(red, 0.75F)));
         } else {
            Draw.rect(lineX, iconY + iconSize * 0.5F, x + w - lineX, 1.0F * u, this.contentFade(452984831));
         }
      }
   }

   private List<Menu.Group> groups() {
      List<Menu.Group> groups = new ArrayList<>();

      for (Module module : this.search.isBlank() ? Client.get().moduleManager().get(this.displayed) : Client.get().moduleManager().search(this.search)) {
         if (!module.isHidden()) {
            groups.add(new Menu.Group(module.getSubcategory(), module.getBigName(), List.of(module), module.getCategory()));
         }
      }

      return groups;
   }

   private void line(float x, float y, float w, float h) {
      Draw.rect(x, y, w, h, this.inner(452984831));
   }

   private void text(Font font, String value, float x, float y, float size, int color) {
      font.draw(value, x, y, size, color);
   }

   private int fade(int color) {
      return ColorUtil.applyOpacity(color, clamp(this.alpha));
   }

   private int inner(int color) {
      return ColorUtil.applyOpacity(color, this.innerAlpha());
   }

   private float innerAlpha() {
      return clamp(this.alpha);
   }

   private int contentFade(int color) {
      return ColorUtil.applyOpacity(color, clamp(this.innerAlpha() * this.content * this.cardAlpha));
   }

   private int blend(int color, float extra) {
      return ColorUtil.applyOpacity(color, clamp(this.innerAlpha() * this.content * this.cardAlpha * extra));
   }

   private static float clamp(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   private static int accent() {
      return XmasTheme.accent(ColorUtil.client());
   }

   private void sidePanelBg(float x, float y, float w, float h, float a) {
      WaterMark.drawPill(x, y, w, h, this.unit, a);
      XmasTheme.card(x, y, w, h, 12.0F * this.unit, a);
      Draw.outline(x, y, w, h, this.unit, ColorUtil.applyOpacity(XmasTheme.edge(587202559), a), 12.0F * this.unit);
   }

   private static int trackOff() {
      return ColorUtil.interpolateColor2(railTint(), -1, 0.1F);
   }

   private static int railTint() {
      return XmasTheme.control(darkTint(0.56F));
   }

   private static int darkTint(float full) {
      int bg = WaterMark.backgroundColor() | 0xFF000000;
      float[] hsb = Color.RGBtoHSB(bg >> 16 & 0xFF, bg >> 8 & 0xFF, bg & 0xFF, null);
      float colourful = easeTint((hsb[1] - 0.12F) / 0.33F) * easeTint((hsb[2] - 0.12F) / 0.28F);
      float light = 1.0F - 0.65F * easeTint((hsb[2] - 0.04F) / 0.16F);
      return ColorUtil.interpolateColor2(bg, -16777216, full * Math.min(1.0F - 0.58F * colourful, light));
   }

   private static float easeTint(float x) {
      x = Math.max(0.0F, Math.min(1.0F, x));
      return x * x * (3.0F - 2.0F * x);
   }

   private void barFill(float x, float y, float w, float h, float alpha, float radius) {
      WaterMark.drawPillTinted(x, y, w, h, this.unit, alpha, ColorUtil.applyOpacity(railTint(), 0.85F), radius, false);
      XmasTheme.barCookie(x, y, w, h, radius, alpha);
   }

   private void panelBox(float x, float y, float w, float h, float alpha) {
      float u = this.unit;
      float r = Math.min(12.0F * u, h * 0.5F);
      float a = clamp(alpha);
      Integer custom = customCard();
      if (custom != null) {
         WaterMark.drawPillTinted(x, y, w, h, u, a, custom, r, true);
      } else {
         WaterMark.drawPill(x, y, w, h, u, a);
         XmasTheme.card(x, y, w, h, r, a);
         Draw.rect(x, y, w, h, ColorUtil.applyOpacity(184549375, a), r);
      }

      Draw.outline(x, y, w, h, u, ColorUtil.applyOpacity(XmasTheme.edge(318767103), a), r);
   }

   private void railPill(float x, float y, float w, float h, float alpha) {
      float u = this.unit;
      Draw.flush();
      float r = Math.min(11.0F * u, h * 0.5F);
      WaterMark.drawPillTinted(x, y, w, h, u, alpha, ColorUtil.applyOpacity(railTint(), 0.85F), r, false);
      XmasTheme.barCookie(x, y, w, h, r, alpha);
      Draw.outline(x, y, w, h, u, ColorUtil.applyOpacity(XmasTheme.edge(268435455), alpha), r);
   }

   private void drawAvatar(float x, float y, float size, float alpha) {
      float anon = this.anonMix;
      float pop = 1.0F - 0.12F * (float)Math.sin(Math.PI * anon);
      float s = size * pop;
      float ox2 = x + (size - s) * 0.5F;
      float oy2 = y + (size - s) * 0.5F;
      float r = s * 0.5F;
      float[] radii = new float[]{r, r, r, r};
      if (anon < 0.999F) {
         int c = ColorUtil.applyOpacity(-1, alpha * (1.0F - anon));
         Client.get()
            .render2D()
            .getTexturePipeline()
            .drawAntialiasedTexture(DiscordProfile.picture(false), ox2, oy2, s, s, 0.0F, 0.0F, 1.0F, 1.0F, new int[]{c, c, c, c}, radii, 1.0F);
      }

      if (anon > 0.001F) {
         int c = ColorUtil.applyOpacity(-1, alpha * anon);
         Client.get()
            .render2D()
            .getTexturePipeline()
            .drawAntialiasedTexture(DiscordProfile.picture(true), ox2, oy2, s, s, 0.0F, 0.0F, 1.0F, 1.0F, new int[]{c, c, c, c}, radii, 1.0F);
      }
   }

   private static int light() {
      return ColorUtil.interpolateColor2(accent(), -1, 0.5F);
   }

   private static int deep() {
      return ColorUtil.interpolateColor2(-14014920, accent(), 0.42F);
   }

   private static int surface() {
      if (Client.get() != null && Client.get().moduleManager() != null) {
         ClickGui var1 = Client.get().moduleManager().get(ClickGui.class);
      } else {
         Object custom = null;
      }

      Integer custom = customCard();
      return custom != null ? custom : ColorUtil.interpolateColor2(-13751744, accent(), 0.06F);
   }

   private static Integer customCard() {
      InterFace hud = InterFace.getInstance();
      if (hud != null && hud.themeCards != null && hud.themeCards.getValue()) {
         return ColorUtil.applyOpacity(ColorUtil.interpolateColor2(-14936024, accent(), 0.3F), 0.9F);
      } else if (hud != null && hud.customCards != null && hud.customCards.getValue() && hud.cardColor != null) {
         int color = hud.cardColor.getValue();
         return color >>> 24 == 0 ? color | -436207616 : color;
      } else {
         return null;
      }
   }

   private static int rowOn() {
      return ColorUtil.interpolateColor2(surface(), accent(), 0.32F);
   }

   private static int popSurface() {
      return ColorUtil.interpolateColor2(-14541010, accent(), 0.05F);
   }

   private void pill(float x, float y, float w, float h, float scale, float alpha) {
      if (!panelNow) {
         WaterMark.drawPill(x, y, w, h, scale, alpha);
      } else if (!(w <= 0.0F) && !(h <= 0.0F) && !(alpha <= 0.01F)) {
         Integer custom = customCard();
         if (custom != null) {
            WaterMark.drawPillTinted(x, y, w, h, scale, alpha, custom, Math.min(11.0F * scale, h * 0.5F), true);
         } else {
            WaterMark.drawPill(x, y, w, h, scale, alpha);
            float pr = Math.min(11.0F * scale, h * 0.5F);
            XmasTheme.card(x, y, w, h, pr, clamp(alpha));
            Draw.rect(x, y, w, h, ColorUtil.applyOpacity(184549375, clamp(alpha)), pr);
            Draw.outline(x, y, w, h, scale, ColorUtil.applyOpacity(XmasTheme.edge(318767103), clamp(alpha)), pr);
         }
      }
   }

   private static int themed(int base) {
      int accent = accent();
      float[] baseHsb = Color.RGBtoHSB(base >> 16 & 0xFF, base >> 8 & 0xFF, base & 0xFF, null);
      float[] accentHsb = Color.RGBtoHSB(accent >> 16 & 0xFF, accent >> 8 & 0xFF, accent & 0xFF, null);
      int rgb = Color.HSBtoRGB(accentHsb[0], baseHsb[1], baseHsb[2]);
      return base & 0xFF000000 | rgb & 16777215;
   }

   private static String glyph(String name) {
      return switch (name) {
         case "combat" -> "\uea07";
         case "movement" -> "\uea0f";
         case "visuals" -> "\uea1d";
         case "player" -> "\uea12";
         case "misc" -> "\uea0e";
         case "presets" -> "\uea14";
         case "autobuy" -> "\uea03";
         case "accounts" -> "\uea01";
         case "sparkles" -> "\uea19";
         case "search" -> "\uea17";
         case "dots" -> "\uea0a";
         case "client-settings" -> "\uea06";
         case "expand" -> "\uea0b";
         case "squeeze" -> "\uea1a";
         case "check" -> "\uea05";
         case "xmark" -> "\uea1e";
         default -> "\uea0a";
      };
   }

   private static float ratio(SliderSetting slider) {
      float span = slider.max - slider.min;
      return span <= 0.0F ? 0.0F : clamp((slider.getValue() - slider.min) / span);
   }

   private void applySlider(SliderSetting slider, float trackX, float trackW) {
      float ratio = clamp((this.mouseX - trackX) / Math.max(1.0E-4F, trackW));
      float raw = slider.min + (slider.max - slider.min) * ratio;
      float step = slider.increment <= 0.0F ? 0.01F : slider.increment;
      float snapped = Math.round(raw / step) * step;
      slider.set(Math.max(slider.min, Math.min(slider.max, snapped)));
   }

   private static String format(float value) {
      return Math.abs(value - Math.round(value)) < 0.001F ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%.2f", value);
   }

   private void applyBind(int value) {
      if (this.bindOwner != null && this.bindSetting == this.bindOwner.keybind) {
         this.bindOwner.setKey(value);
      } else {
         this.bindSetting.set(value);
      }

      this.bindSetting = null;
      this.bindOwner = null;
      if (value < 0) {
         GuiSounds.bindReset();
      } else {
         GuiSounds.bindSet();
      }
   }

   public void showBots() {
      this.settingsTarget = null;
      this.dropdownSetting = null;
      this.popupSetting = null;
      this.pickerOpen = false;
      this.editing = null;
      this.blankView = true;
      this.botSwitchedAt = System.currentTimeMillis();
      this.searchFocused = false;
   }

   private static String keyName(int key) {
      return Keyboard.displayName(key);
   }

   private void beginClose() {
      if (!this.closing) {
         this.transitionFrom = this.windowPhase;
         this.transitionStarted = System.nanoTime();
         this.closing = true;
         this.scrollbarDragging = false;
         this.dragging = null;
         this.pickerDrag = 0;
         this.regions.clear();
         this.diggerButtons.clear();
         GuiSounds.close();
         if (mc.currentScreen == this) {
            ClickGui.releaseOverride();
            Screen back = this.returnScreen;
            this.returnScreen = null;
            mc.setScreen((Screen)(mc.world == null ? (back != null ? back : new TitleScreen()) : null));
         }
      }
   }

   public boolean clickDiggerButton(double mouseX, double mouseY) {
      if (!this.closing && this.blankView && this.botSelected == 1 && OverlayEditors.active() == null) {
         float x = (float)(mouseX / this.scaleFix);
         float y = (float)(mouseY / this.scaleFix);

         for (Menu.Region button : this.diggerButtons) {
            if (button.hit(x, y, 0)) {
               this.dropdownSetting = null;
               this.popupSetting = null;
               this.pickerOpen = false;
               this.editing = null;
               button.action.run();
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      StringSetting botTyping = this.blankView ? this.editing : null;
      if (botTyping != null) {
         this.editing = null;
      }

      this.selectAll = false;
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null) {
         return editor.mouseClicked((float)(click.x() / this.scaleFix), (float)(click.y() / this.scaleFix), click.button());
      } else if (this.closing) {
         return super.mouseClicked(click, doubled);
      } else {
         float px = (float)(click.x() / this.scaleFix);
         float py = (float)(click.y() / this.scaleFix);
         this.mouseX = px;
         this.mouseY = py;
         if (click.button() == 0 && this.clickDiggerButton(click.x(), click.y())) {
            return true;
         } else if (this.bindSetting != null && click.button() > 0 && click.button() <= 7) {
            this.applyBind(click.button());
            return true;
         } else {
            if (!this.blankView && this.settingsTarget != null) {
               boolean inside = px >= this.modalX && px <= this.modalX + this.modalWidth && py >= this.modalY && py <= this.modalY + this.modalDrawHeight
                  || this.canvasPanelW > 0.0F
                     && px >= this.canvasPanelX
                     && px <= this.canvasPanelX + this.canvasPanelW
                     && py >= this.canvasPanelY
                     && py <= this.canvasPanelY + this.canvasPanelH
                  || this.insideGallery(px, py)
                  || (this.skyDisplay() != null || this.crosshairDisplay() != null || this.regionDisplay() != null || this.knifeDisplay() != null)
                     && px >= this.ox
                     && px <= this.ox + 800.0F * this.unit
                     && py >= this.oy
                     && py <= this.oy + 504.0F * this.unit
                  || panelNow && px >= this.ox && px <= this.ox + 64.0F * this.unit && py >= this.oy && py <= this.oy + 504.0F * this.unit;
               boolean inDrop = this.dropdownSetting != null
                  && px >= this.dropDrawX
                  && px <= this.dropDrawX + this.dropW
                  && py >= this.dropDrawY
                  && py <= this.dropDrawY + this.dropDrawH;
               boolean inPopup = this.popupSetting != null
                  && px >= this.popupX
                  && px <= this.popupX + this.popupW
                  && py >= this.popupY - 20.0F * this.unit
                  && py <= this.popupY + this.popupH;
               boolean inPicker = this.pickerOpen
                  && px >= this.pickerX
                  && px <= this.pickerX + 180.0F * this.unit
                  && py >= this.pickerY - 20.0F * this.unit
                  && py <= this.pickerY + 200.0F * this.unit;
               if (!inside && !inDrop && !inPopup && !inPicker && click.button() == 0) {
                  if (this.settingsTarget != null) {
                     GuiSounds.expand(false);
                  }

                  this.settingsTarget = null;
                  this.dropdownSetting = null;
                  this.popupSetting = null;
                  this.pickerOpen = false;
                  this.editing = null;
                  return true;
               }
            }

            if (!this.blankView
               || this.dropdownSetting == null
               || click.button() != 0
               || px >= this.dropDrawX && px <= this.dropDrawX + this.dropW && py >= this.dropDrawY && py <= this.dropDrawY + this.dropDrawH) {
               if (click.button() == 0) {
                  this.friendInputFocused = false;
                  this.configInputFocused = false;
                  this.communitySearchFocused = false;
                  if (this.renamingConfig != null) {
                     this.finishRename();
                  }
               }

               for (int index = this.regions.size() - 1; index >= 0; index--) {
                  Menu.Region region = this.regions.get(index);
                  if (region.hit(px, py, click.button())) {
                     region.action.run();
                     if (botTyping != null && this.editing != botTyping) {
                        GuiSounds.editCommit();
                     }

                     return true;
                  }
               }

               if (botTyping != null) {
                  GuiSounds.editCommit();
               }

               if (click.button() == 0) {
                  this.searchFocused = false;
                  this.listInputFocused = false;
                  if (this.editing != null) {
                     this.editing = null;
                     GuiSounds.editCommit();
                  }
               }

               return super.mouseClicked(click, doubled);
            } else {
               this.dropdownSetting = null;
               GuiSounds.expand(false);
               return true;
            }
         }
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null) {
         return editor.mouseDragged((float)(offsetX / this.scaleFix), (float)(offsetY / this.scaleFix));
      } else {
         this.mouseX = (float)(click.x() / this.scaleFix);
         this.mouseY = (float)(click.y() / this.scaleFix);
         if (this.scrollbarDragging) {
            float track = 396.0F * this.unit - this.scrollbarHeight;
            this.scrollTarget = clamp((this.mouseY - this.scrollbarGrab - this.oy - 74.0F * this.unit) / Math.max(1.0F, track)) * this.maxScroll;
            this.scroll = this.scrollTarget;
            return true;
         } else if (this.dragging != null) {
            this.applySlider(this.dragging, this.dragTrackX, this.dragTrackW);
            return true;
         } else if (this.pickerDrag != 0) {
            this.applyPicker();
            return true;
         } else {
            return super.mouseDragged(click, offsetX, offsetY);
         }
      }
   }

   public boolean mouseReleased(Click click) {
      if (this.botSliderDrag != null) {
         this.botSliderDrag = null;
         GuiSounds.sliderRelease();
      }

      this.scrollbarDragging = false;
      this.previewDragging = false;
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null) {
         return editor.mouseReleased(click.button());
      } else {
         if (this.dragging != null) {
            this.dragging = null;
            GuiSounds.sliderRelease();
         }

         if (this.pickerDrag != 0) {
            this.pickerDrag = 0;
            GuiSounds.colorTick(1.0F);
         }

         return super.mouseReleased(click);
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null) {
         return editor.mouseScrolled((float)(mouseX / this.scaleFix), (float)(mouseY / this.scaleFix), verticalAmount);
      } else {
         float px = (float)(mouseX / this.scaleFix);
         float py = (float)(mouseY / this.scaleFix);
         if (this.knifeDisplay() != null
            && this.knifeViewW > 0.0F
            && px >= this.knifeViewX
            && px <= this.knifeViewX + this.knifeViewW
            && py >= this.knifeViewY
            && py <= this.knifeViewY + this.knifeViewH) {
            this.knifeZoomTarget = Math.max(0.6F, Math.min(3.0F, this.knifeZoomTarget * (float)Math.pow(1.15, verticalAmount)));
            return true;
         } else if (this.displayed == Category.COSMETICS
            && !this.blankView
            && this.search.isBlank()
            && px >= this.previewFrameX
            && px <= this.previewFrameX + this.previewFrameW
            && py >= this.previewFrameY
            && py <= this.previewFrameY + this.previewFrameH) {
            this.previewZoomTarget = Math.max(0.5F, Math.min(2.2F, this.previewZoomTarget + (float)verticalAmount * 0.12F));
            return true;
         } else if (this.blankView && !this.closing && this.botSelected == 1 && this.insideDiggerView(px, py)) {
            AreaView.zoom(verticalAmount);
            return true;
         } else if (this.lastGallery instanceof AreaPanelSetting && this.insideAreaView(px, py)) {
            AreaView.zoom(verticalAmount);
            return true;
         } else if (this.insideGallery(px, py)) {
            this.galleryScrollTarget = Math.max(0.0F, Math.min(this.galleryMaxScroll, (float)(this.galleryScrollTarget - verticalAmount * 30.0)));
            GuiSounds.scroll();
            return true;
         } else if (this.dropdownSetting != null
            && this.dropMaxScroll > 0.0F
            && px >= this.dropDrawX
            && px <= this.dropDrawX + this.dropW
            && py >= this.dropDrawY
            && py <= this.dropDrawY + this.dropDrawH) {
            this.dropScrollTarget = Math.max(0.0F, Math.min(this.dropMaxScroll, (float)(this.dropScrollTarget - verticalAmount * 32.0 * this.unit)));
            GuiSounds.scroll();
            return true;
         } else if (this.popupSetting != null && px >= this.popupX && px <= this.popupX + this.popupW && py >= this.popupY && py <= this.popupY + this.popupH) {
            this.popupScroll = Math.max(0.0F, Math.min(this.popupMax, (float)(this.popupScroll - verticalAmount * 30.0)));
            GuiSounds.scroll();
            return true;
         } else if (panelNow
            && !this.blankView
            && this.skyStripW > 0.0F
            && px >= this.skyStripX
            && px <= this.skyStripX + this.skyStripW
            && py >= this.skyStripY
            && py <= this.skyStripY + this.skyStripH) {
            this.skyScrollTarget = Math.max(0.0F, Math.min(this.skyMaxScroll, (float)(this.skyScrollTarget - verticalAmount * 60.0)));
            GuiSounds.scroll();
            return true;
         } else if (panelNow && !this.blankView && this.settingsTarget != null && this.soloSetting == null && this.insidePane(px, py)) {
            this.paneScrollTarget = Math.max(0.0F, Math.min(this.paneMaxScroll, (float)(this.paneScrollTarget - verticalAmount * 30.0)));
            GuiSounds.scroll();
            return true;
         } else {
            this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, (float)(this.scrollTarget - verticalAmount * 30.0)));
            GuiSounds.scroll();
            return true;
         }
      }
   }

   public boolean keyPressed(KeyInput input) {
      OverlayEditor editor = OverlayEditors.active();
      if (editor != null) {
         if (input.key() == 256) {
            editor.saveAndExit();
         }

         return true;
      } else {
         int key = input.key();
         this.swallowBindChar = false;
         if ((input.modifiers() & 2) != 0 && key == 70 && this.bindSetting == null) {
            this.settingsTarget = null;
            this.soloSetting = null;
            this.focusSearch();
            return true;
         } else if (this.bindSetting != null) {
            this.applyBind(key == 256 ? -1 : key);
            this.swallowBindChar = true;
            return true;
         } else if (this.editing != null && key != 256 && key != 257) {
            String value = this.editing.getValue() == null ? "" : this.editing.getValue();
            String edited = this.editText(value, input);
            if (edited != null && !edited.equals(value)) {
               this.editing.set(edited);
            }

            return true;
         } else if (this.renamingConfig != null) {
            if (key == 257 || key == 335) {
               this.finishRename();
            } else if (key == 256) {
               this.renamingConfig = null;
            } else {
               String edited = this.editText(this.renameInput, input);
               if (edited != null) {
                  this.renameInput = edited.length() > 24 ? edited.substring(0, 24) : edited;
               }
            }

            return true;
         } else if (this.communitySearchFocused) {
            if (key != 256 && key != 257 && key != 335) {
               String edited = this.editText(this.communitySearch, input);
               if (edited != null) {
                  this.communitySearch = edited.length() > 32 ? edited.substring(0, 32) : edited;
               }
            } else {
               this.communitySearchFocused = false;
            }

            return true;
         } else if (this.configInputFocused) {
            if (key == 257 || key == 335) {
               this.saveTypedConfig();
            } else if (key == 256) {
               this.configInputFocused = false;
            } else {
               String edited = this.editText(this.configInput, input);
               if (edited != null) {
                  this.configInput = edited.length() > 24 ? edited.substring(0, 24) : edited;
               }
            }

            return true;
         } else if (!this.friendInputFocused) {
            if (this.listInputFocused && this.popupSetting instanceof ListInputSetting list && key != 256 && key != 257) {
               String value = list.getInput() == null ? "" : list.getInput();
               String edited = this.editText(value, input);
               if (edited != null) {
                  list.setInput(edited);
               }

               return true;
            } else if (this.searchFocused && key != 256) {
               String edited = this.editText(this.search, input);
               if (edited != null) {
                  this.search = edited;
                  return true;
               } else {
                  return super.keyPressed(input);
               }
            } else if (this.editing != null) {
               if (key == 256 || key == 257) {
                  this.editing = null;
                  GuiSounds.editCommit();
                  return true;
               } else if (key == 259) {
                  String value = this.editing.getValue();
                  if (value != null && !value.isEmpty()) {
                     this.editing.set(value.substring(0, value.length() - 1));
                     GuiSounds.erase();
                  }

                  return true;
               } else {
                  return true;
               }
            } else if (this.listInputFocused && this.popupSetting instanceof ListInputSetting list) {
               if (key == 256) {
                  this.listInputFocused = false;
                  return true;
               } else if (key == 257) {
                  GuiSounds.chipMulti(list.submitInput());
                  return true;
               } else if (key == 259) {
                  String current = list.getInput();
                  if (current != null && !current.isEmpty()) {
                     list.setInput(current.substring(0, current.length() - 1));
                     GuiSounds.erase();
                  }

                  return true;
               } else {
                  return true;
               }
            } else if (key == 256) {
               if (this.pickerOpen) {
                  this.pickerOpen = false;
                  this.pickerOwner = null;
                  return true;
               } else if (this.popupSetting != null) {
                  this.popupSetting = null;
                  this.listInputFocused = false;
                  return true;
               } else if (this.searchFocused) {
                  this.searchFocused = false;
                  return true;
               } else if (this.dropdownSetting != null) {
                  this.dropdownSetting = null;
                  return true;
               } else if (this.settingsTarget != null) {
                  this.settingsTarget = null;
                  GuiSounds.expand(false);
                  return true;
               } else {
                  this.beginClose();
                  return true;
               }
            } else if (key == 259 && this.searchFocused) {
               if (!this.search.isEmpty()) {
                  this.search = this.search.substring(0, this.search.length() - 1);
                  GuiSounds.erase();
               }

               return true;
            } else {
               return super.keyPressed(input);
            }
         } else {
            if (key == 257 || key == 335) {
               this.addTypedFriend();
            } else if (key == 256) {
               this.friendInputFocused = false;
            } else {
               String edited = this.editText(this.friendInput, input);
               if (edited != null) {
                  this.friendInput = edited.length() > 16 ? edited.substring(0, 16) : edited;
               }
            }

            return true;
         }
      }
   }

   private String editText(String value, KeyInput input) {
      int key = input.key();
      boolean ctrl = (input.modifiers() & 2) != 0;
      if (ctrl && key == 65) {
         this.selectAll = !value.isEmpty();
         return value;
      } else if (ctrl && key == 67) {
         if (this.selectAll && !value.isEmpty()) {
            mc.keyboard.setClipboard(value);
         }

         return value;
      } else if (ctrl && key == 88) {
         if (this.selectAll && !value.isEmpty()) {
            mc.keyboard.setClipboard(value);
            this.selectAll = false;
            GuiSounds.erase();
            return "";
         } else {
            return value;
         }
      } else if (ctrl && key == 86) {
         String clip = mc.keyboard.getClipboard();
         clip = clip == null ? "" : clip.replace("\r", "").replace("\n", " ");
         String base = this.selectAll ? "" : value;
         this.selectAll = false;
         if (!clip.isEmpty()) {
            GuiSounds.type();
         }

         return base + clip;
      } else if (key != 259 && key != 261) {
         return null;
      } else if (value.isEmpty()) {
         this.selectAll = false;
         return value;
      } else {
         GuiSounds.erase();
         if (this.selectAll) {
            this.selectAll = false;
            return "";
         } else if (!ctrl) {
            return key == 259 ? value.substring(0, value.length() - 1) : value;
         } else {
            int end = value.length();

            while (end > 0 && value.charAt(end - 1) == ' ') {
               end--;
            }

            while (end > 0 && value.charAt(end - 1) != ' ') {
               end--;
            }

            return value.substring(0, end);
         }
      }
   }

   private String typeInto(String value, int codepoint) {
      String base = !this.selectAll && value != null ? value : "";
      this.selectAll = false;
      return base + new String(Character.toChars(codepoint));
   }

   public boolean charTyped(CharInput input) {
      int typed = input.codepoint();
      if (this.bindSetting != null || this.swallowBindChar) {
         this.swallowBindChar = false;
         return true;
      } else if (this.editing != null) {
         if (typed >= 32 && typed != 127) {
            this.editing.set(this.typeInto(this.editing.getValue(), typed));
            GuiSounds.type();
         }

         return true;
      } else if (this.renamingConfig != null) {
         if ((Character.isLetterOrDigit(typed) || typed == 95 || typed == 45 || typed == 32) && (this.selectAll || this.renameInput.length() < 24)) {
            this.renameInput = this.typeInto(this.renameInput, typed);
            GuiSounds.type();
         }

         return true;
      } else if (this.communitySearchFocused) {
         if (typed >= 32 && typed != 127 && (this.selectAll || this.communitySearch.length() < 32)) {
            this.communitySearch = this.typeInto(this.communitySearch, typed);
            GuiSounds.type();
         }

         return true;
      } else if (this.configInputFocused) {
         if ((Character.isLetterOrDigit(typed) || typed == 95 || typed == 45 || typed == 32) && (this.selectAll || this.configInput.length() < 24)) {
            this.configInput = this.typeInto(this.configInput, typed);
            GuiSounds.type();
         }

         return true;
      } else if (!this.friendInputFocused) {
         if (this.listInputFocused && this.popupSetting instanceof ListInputSetting list) {
            if (typed >= 32 && typed != 127) {
               list.setInput(this.typeInto(list.getInput(), typed));
               GuiSounds.type();
            }

            return true;
         } else if (!this.searchFocused) {
            return super.charTyped(input);
         } else {
            int codepoint = input.codepoint();
            if (codepoint >= 32 && codepoint != 127) {
               this.search = this.typeInto(this.search, codepoint);
               GuiSounds.type();
               return true;
            } else {
               return super.charTyped(input);
            }
         }
      } else {
         if ((Character.isLetterOrDigit(typed) || typed == 95) && typed < 128 && (this.selectAll || this.friendInput.length() < 16)) {
            this.friendInput = this.typeInto(this.friendInput, typed);
            GuiSounds.type();
         }

         return true;
      }
   }

   public boolean isClosingAnimation() {
      return this.closing;
   }

   public void setReturnScreen(Screen screen) {
      this.returnScreen = screen == this ? null : screen;
   }

   public void close() {
      this.beginClose();
   }

   public boolean shouldCloseOnEsc() {
      this.beginClose();
      return false;
   }

   public boolean shouldPause() {
      return false;
   }

   @Environment(EnvType.CLIENT)
   private record Group(Subcategory subcategory, String title, List<Module> modules, Category category) {
      private String key() {
         return this.category.name() + ":" + this.modules.getFirst().getName();
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class Region {
      private final float x;
      private final float y;
      private final float w;
      private final float h;
      private final int button;
      private final Runnable action;

      private Region(float x, float y, float w, float h, int button, Runnable action) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
         this.button = button;
         this.action = action;
      }

      private boolean hit(float px, float py, int btn) {
         return btn == this.button && px >= this.x && px <= this.x + this.w && py >= this.y && py <= this.y + this.h;
      }
   }

   private record Section(Subcategory subcategory, List<List<Menu.Group>> columns) {
   }

   private static final class SwapWord {
      private String now;
      private String before = "";
      private long at;

      private SwapWord(String now) {
         this.now = now;
      }
   }

   @FunctionalInterface
   private interface TileIcon {
      void draw(float var1, float var2, float var3, int var4);
   }
}
