package ru.avdeeeeeva.module.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.Client;
import ru.avdeeeeeva.manager.event_impl.EventKey;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.impl.client.Friends;
import ru.avdeeeeeva.module.impl.combat.AimAssist;
import ru.avdeeeeeva.module.impl.combat.AnchorMacro;
import ru.avdeeeeeva.module.impl.combat.AntiMace;
import ru.avdeeeeeva.module.impl.combat.AttackAura;
import ru.avdeeeeeva.module.impl.combat.AutoClicker;
import ru.avdeeeeeva.module.impl.combat.AutoCrystal;
import ru.avdeeeeeva.module.impl.combat.AutoDoubleHand;
import ru.avdeeeeeva.module.impl.combat.AutoInvTotem;
import ru.avdeeeeeva.module.impl.combat.AutoJumpReset;
import ru.avdeeeeeva.module.impl.combat.AutoMace;
import ru.avdeeeeeva.module.impl.combat.AutoPearlBoost;
import ru.avdeeeeeva.module.impl.combat.AutoStunSlam;
import ru.avdeeeeeva.module.impl.combat.AutoTotem;
import ru.avdeeeeeva.module.impl.combat.DoubleAnchor;
import ru.avdeeeeeva.module.impl.combat.ElytraMace;
import ru.avdeeeeeva.module.impl.combat.ElytraSwap;
import ru.avdeeeeeva.module.impl.combat.FakeLag;
import ru.avdeeeeeva.module.impl.combat.HitBoxes;
import ru.avdeeeeeva.module.impl.combat.HoverTotem;
import ru.avdeeeeeva.module.impl.combat.KeyPearl;
import ru.avdeeeeeva.module.impl.combat.MaceSwap;
import ru.avdeeeeeva.module.impl.combat.NoHitDelay;
import ru.avdeeeeeva.module.impl.combat.OptimizedCrystals;
import ru.avdeeeeeva.module.impl.combat.SafeAnchor;
import ru.avdeeeeeva.module.impl.combat.ShieldBreaker;
import ru.avdeeeeeva.module.impl.combat.SpearSwap;
import ru.avdeeeeeva.module.impl.combat.TriggerBot;
import ru.avdeeeeeva.module.impl.cosmetics.Cosmetics;
import ru.avdeeeeeva.module.impl.cosmetics.Emotes;
import ru.avdeeeeeva.module.impl.display.Arrows;
import ru.avdeeeeeva.module.impl.display.ClickGui;
import ru.avdeeeeeva.module.impl.display.DiscordPresence;
import ru.avdeeeeeva.module.impl.display.InterFace;
import ru.avdeeeeeva.module.impl.display.MusicHud;
import ru.avdeeeeeva.module.impl.display.hud.ArmorHudModule;
import ru.avdeeeeeva.module.impl.display.hud.ArrayListElement;
import ru.avdeeeeeva.module.impl.display.hud.CooldownsHud;
import ru.avdeeeeeva.module.impl.display.hud.DiscordProfile;
import ru.avdeeeeeva.module.impl.display.hud.KeybindsHud;
import ru.avdeeeeeva.module.impl.display.hud.KeystrokesHud;
import ru.avdeeeeeva.module.impl.display.hud.NotificationsHud;
import ru.avdeeeeeva.module.impl.display.hud.PotionsHud;
import ru.avdeeeeeva.module.impl.display.hud.RegionMapElement;
import ru.avdeeeeeva.module.impl.display.hud.StaffListHud;
import ru.avdeeeeeva.module.impl.display.hud.TargetHudModule;
import ru.avdeeeeeva.module.impl.display.hud.WatermarkHud;
import ru.avdeeeeeva.module.impl.donut.ActivityInspector;
import ru.avdeeeeeva.module.impl.donut.AmethystEsp;
import ru.avdeeeeeva.module.impl.donut.AreaDig;
import ru.avdeeeeeva.module.impl.donut.AutoAreaDigger;
import ru.avdeeeeeva.module.impl.donut.AutoRTP;
import ru.avdeeeeeva.module.impl.donut.AutoRelogMethod;
import ru.avdeeeeeva.module.impl.donut.AutoSell;
import ru.avdeeeeeva.module.impl.donut.AutoSellAxe;
import ru.avdeeeeeva.module.impl.donut.AutoSpawnerSell;
import ru.avdeeeeeva.module.impl.donut.AutoTpahere;
import ru.avdeeeeeva.module.impl.donut.BedrockVoidEsp;
import ru.avdeeeeeva.module.impl.donut.BetterTrident;
import ru.avdeeeeeva.module.impl.donut.ChunkFinder;
import ru.avdeeeeeva.module.impl.donut.ChunkScanner;
import ru.avdeeeeeva.module.impl.donut.FakeRanks;
import ru.avdeeeeeva.module.impl.donut.FakeScoreboard;
import ru.avdeeeeeva.module.impl.donut.HomeMethod;
import ru.avdeeeeeva.module.impl.donut.MotionScanner;
import ru.avdeeeeeva.module.impl.donut.PanicOrder;
import ru.avdeeeeeva.module.impl.donut.SilentHomeSetter;
import ru.avdeeeeeva.module.impl.donut.SpawnerBreaker;
import ru.avdeeeeeva.module.impl.donut.SpawnerDropper;
import ru.avdeeeeeva.module.impl.donut.SpawnerProtect;
import ru.avdeeeeeva.module.impl.donut.SusChunkFinder;
import ru.avdeeeeeva.module.impl.donut.SusChunkV2;
import ru.avdeeeeeva.module.impl.donut.TunnelBaseFinder;
import ru.avdeeeeeva.module.impl.misc.AutoEat;
import ru.avdeeeeeva.module.impl.misc.AutoFirework;
import ru.avdeeeeeva.module.impl.misc.AutoMine;
import ru.avdeeeeeva.module.impl.misc.AutoReconnect;
import ru.avdeeeeeva.module.impl.misc.AutoTrident;
import ru.avdeeeeeva.module.impl.misc.AutoWalk;
import ru.avdeeeeeva.module.impl.misc.ChatMacro;
import ru.avdeeeeeva.module.impl.misc.CrafterDisabler;
import ru.avdeeeeeva.module.impl.misc.CustomFOV;
import ru.avdeeeeeva.module.impl.misc.FastPlace;
import ru.avdeeeeeva.module.impl.misc.Freecam;
import ru.avdeeeeeva.module.impl.misc.NoInvLeak;
import ru.avdeeeeeva.module.impl.misc.WeatherNotifier;
import ru.avdeeeeeva.module.impl.misc.Zoom;
import ru.avdeeeeeva.module.impl.movement.AirStuck;
import ru.avdeeeeeva.module.impl.movement.AutoBridge;
import ru.avdeeeeeva.module.impl.movement.AutoCatch;
import ru.avdeeeeeva.module.impl.movement.Sprint;
import ru.avdeeeeeva.module.impl.player.AutoTool;
import ru.avdeeeeeva.module.impl.player.FreeLook;
import ru.avdeeeeeva.module.impl.player.NoDelay;
import ru.avdeeeeeva.module.impl.render.Ambience;
import ru.avdeeeeeva.module.impl.render.ArmStyle;
import ru.avdeeeeeva.module.impl.render.Atmosphere;
import ru.avdeeeeeva.module.impl.render.BetterMinecraft;
import ru.avdeeeeeva.module.impl.render.Performance;
import ru.avdeeeeeva.module.impl.render.BlockEsp;
import ru.avdeeeeeva.module.impl.render.BlockNotifier;
import ru.avdeeeeeva.module.impl.render.BlockOutlines;
import ru.avdeeeeeva.module.impl.render.Cape;
import ru.avdeeeeeva.module.impl.render.ChinaHat;
import ru.avdeeeeeva.module.impl.render.ColorGrading;
import ru.avdeeeeeva.module.impl.render.CreamyKeys;
import ru.avdeeeeeva.module.impl.render.CrossHair;
import ru.avdeeeeeva.module.impl.render.CustomGlint;
import ru.avdeeeeeva.module.impl.render.CustomModels;
import ru.avdeeeeeva.module.impl.render.FireFly;
import ru.avdeeeeeva.module.impl.render.Gamma;
import ru.avdeeeeeva.module.impl.render.Glass;
import ru.avdeeeeeva.module.impl.render.HandShader;
import ru.avdeeeeeva.module.impl.render.HandView;
import ru.avdeeeeeva.module.impl.render.HitEffect;
import ru.avdeeeeeva.module.impl.render.HolesEsp;
import ru.avdeeeeeva.module.impl.render.ItemPhysics;
import ru.avdeeeeeva.module.impl.render.JumpCircle;
import ru.avdeeeeeva.module.impl.render.JumpCube;
import ru.avdeeeeeva.module.impl.render.KeySpin;
import ru.avdeeeeeva.module.impl.render.KillEffect;
import ru.avdeeeeeva.module.impl.render.LightDebug;
import ru.avdeeeeeva.module.impl.render.NameTag;
import ru.avdeeeeeva.module.impl.render.NoRender;
import ru.avdeeeeeva.module.impl.render.Particles;
import ru.avdeeeeeva.module.impl.render.PlayerEsp;
import ru.avdeeeeeva.module.impl.render.ShaderEsp;
import ru.avdeeeeeva.module.impl.render.ShaderSky;
import ru.avdeeeeeva.module.impl.render.SkinProtect;
import ru.avdeeeeeva.module.impl.render.SpawnerNotifier;
import ru.avdeeeeeva.module.impl.render.StorageEsp;
import ru.avdeeeeeva.module.impl.render.SuspiciousEsp;
import ru.avdeeeeeva.module.impl.render.SwingAnimation;
import ru.avdeeeeeva.module.impl.render.SwingSpeed;
import ru.avdeeeeeva.module.impl.render.TargetEsp;
import ru.avdeeeeeva.module.impl.render.Tracers;
import ru.avdeeeeeva.module.impl.render.Trails;
import ru.avdeeeeeva.module.impl.render.Trajectories;
import ru.avdeeeeeva.module.impl.render.Wings;
import ru.avdeeeeeva.module.impl.render.XRay;
import ru.avdeeeeeva.module.impl.render.inspect.WeaponInspect;
import ru.avdeeeeeva.module.impl.utils.ArmorTrimProtect;
import ru.avdeeeeeva.module.impl.utils.FakePlayer;
import ru.avdeeeeeva.module.impl.utils.NameProtect;

@Environment(EnvType.CLIENT)
public final class ModuleManager extends LinkedHashMap<Class<? extends Module>, Module> {
   private transient volatile List<Module> sorted;
   private final transient Map<Class<?>, Optional<Module>> byClass = new ConcurrentHashMap<>();
   private final transient Map<String, Optional<Module>> byName = new ConcurrentHashMap<>();

   public void init() {
      this.addSorted(
         new AttackAura(),
         new KeyPearl(),
         new AnchorMacro(),
         new SafeAnchor(),
         new Cosmetics(),
         new DoubleAnchor(),
         new AutoCrystal(),
         new Zoom(),
         new CrafterDisabler(),
         new AreaDig(),
         new AutoBridge(),
         new AutoCatch(),
         new BedrockVoidEsp(),
         new ColorGrading(),
         new OptimizedCrystals(),
         new FakeLag(),
         new AutoTotem(),
         new AutoInvTotem(),
         new HitBoxes(),
         new AutoDoubleHand(),
         new AutoJumpReset(),
         new ElytraSwap(),
         new ElytraMace(),
         new AutoPearlBoost(),
         new AutoStunSlam(),
         new AutoMace(),
         new AntiMace(),
         new AutoClicker(),
         new HoverTotem(),
         new NoHitDelay(),
         new MaceSwap(),
         new SpearSwap(),
         new ShieldBreaker(),
         new AutoSell(),
         new AutoSellAxe(),
         new AutoSpawnerSell(),
         new AutoTpahere(),
         new BetterTrident(),
         new AmethystEsp(),
         new ChunkScanner(),
         new MotionScanner(),
         new ActivityInspector(),
         new FakeScoreboard(),
         new HandView(),
         new AutoRTP(),
         new Emotes(),
         new FakeRanks(),
         new SilentHomeSetter(),
         new TunnelBaseFinder(),
         new ChunkFinder(),
         new HomeMethod(),
         new AutoRelogMethod(),
         new KeySpin(),
         new AutoAreaDigger(),
         new PanicOrder(),
         new SpawnerBreaker(),
         new SpawnerDropper(),
         new SpawnerProtect(),
         new SusChunkFinder(),
         new SusChunkV2(),
         new TriggerBot(),
         new AimAssist(),
         new Sprint(),
         new AirStuck(),
         new ClickGui(),
         new Friends(),
         new DiscordPresence(),
         new Arrows(),
         new PlayerEsp(),
         new Tracers(),
         new NameTag(),
         new NoRender(),
         new SwingAnimation(),
         new ShaderEsp(),
         new Gamma(),
         new BlockEsp(),
         new StorageEsp(),
         new BlockOutlines(),
         new HolesEsp(),
         new LightDebug(),
         new SpawnerNotifier(),
         new SuspiciousEsp(),
         new SwingSpeed(),
         new SkinProtect(),
         new CustomModels(),
         new ChinaHat(),
         new JumpCircle(),
         new KillEffect(),
         new JumpCube(),
         new ItemPhysics(),
         new Wings(),
         new ShaderSky(),
         new Ambience(),
         new FireFly(),
         new HitEffect(),
         new HandShader(),
         new WeaponInspect(),
         new Glass(),
         new Atmosphere(),
         new XRay(),
         new CustomGlint(),
         new ArmStyle(),
         new Particles(),
         new Cape(),
         new CreamyKeys(),
         new BlockNotifier(),
         new BetterMinecraft(),
         new Performance(),
         new CrossHair(),
         new TargetEsp(),
         new Trails(),
         new Trajectories(),
         new InterFace(),
         new WatermarkHud(),
         new KeybindsHud(),
         new DiscordProfile(),
         new PotionsHud(),
         new StaffListHud(),
         new CooldownsHud(),
         new ArrayListElement(),
         new NotificationsHud(),
         new RegionMapElement(),
         new TargetHudModule(),
         new ArmorHudModule(),
         new KeystrokesHud(),
         new MusicHud(),
         new NoDelay(),
         new AutoTool(),
         new AutoEat(),
         new AutoFirework(),
         new AutoMine(),
         new AutoReconnect(),
         new AutoTrident(),
         new AutoWalk(),
         new ChatMacro(),
         new CustomFOV(),
         new FastPlace(),
         new NoInvLeak(),
         new Freecam(),
         new WeatherNotifier(),
         new FreeLook(),
         new NameProtect(),
         new ArmorTrimProtect(),
         new FakePlayer()
      );
      this.values().stream().filter(Module::isAutoEnabled).forEach(module -> module.setEnabled(true, false));
      Client.eventHandler().subscribe(this);
   }

   public void addSorted(Module... modules) {
      Arrays.stream(modules).forEach(module -> this.put((Class<? extends Module>)module.getClass(), module));
   }

   public void unregister(Module... modules) {
      Arrays.stream(modules).forEach(module -> this.remove(module.getClass()));
   }

   @EventHandler
   public void onKeyboardPress(EventKey event) {
      this.values().stream().filter(module -> module.getKey() == event.getKey()).forEach(Module::toggle);
   }

   public <T extends Module> T get(String name) {
      return (T)this.getModule(name);
   }

   public <T extends Module> T get(Class<T> clazz) {
      Optional<Module> cached = this.byClass.get(clazz);
      if (cached == null) {
         Module found = null;

         for (Module module : this.values()) {
            if (clazz.isAssignableFrom(module.getClass())) {
               found = module;
               break;
            }
         }

         cached = Optional.ofNullable(found);
         this.byClass.put(clazz, cached);
      }

      return clazz.cast(cached.orElse(null));
   }

   public List<Module> get(Category category) {
      return this.values().stream().filter(module -> module.getCategory() == category).collect(Collectors.toList());
   }

   public Module getModule(String name) {
      if (name == null) {
         return null;
      } else {
         String key = name.toLowerCase(Locale.ROOT);
         Optional<Module> cached = this.byName.get(key);
         if (cached == null) {
            Module found = null;

            for (Module module : this.values()) {
               if (module.getName().equalsIgnoreCase(name)) {
                  found = module;
                  break;
               }
            }

            cached = Optional.ofNullable(found);
            this.byName.put(key, cached);
         }

         return cached.orElse(null);
      }
   }

   public Map<Subcategory, List<Module>> grouped(Category category) {
      EnumMap<Subcategory, List<Module>> groups = new EnumMap<>(Subcategory.class);

      for (Module module : this.values()) {
         if (module.getCategory() == category && !module.isHidden()) {
            groups.computeIfAbsent(module.getSubcategory(), key -> new ArrayList<>()).add(module);
         }
      }

      return groups;
   }

   public List<Module> search(String query) {
      String needle = query.toLowerCase(Locale.ROOT);
      return this.values()
         .stream()
         .filter(module -> !module.isHidden())
         .filter(module -> module.getBigName().toLowerCase(Locale.ROOT).contains(needle))
         .collect(Collectors.toList());
   }

   private void invalidate() {
      this.sorted = null;
      if (this.byClass != null) {
         this.byClass.clear();
      }

      if (this.byName != null) {
         this.byName.clear();
      }
   }

   public Module put(Class<? extends Module> key, Module value) {
      this.invalidate();
      return super.put(key, value);
   }

   public Module remove(Object key) {
      this.invalidate();
      return (Module)super.remove(key);
   }

   @Override
   public Collection<Module> values() {
      List<Module> list = this.sorted;
      if (list == null) {
         list = Collections.unmodifiableList(
            super.values().stream().sorted(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER)).collect(Collectors.toList())
         );
         this.sorted = list;
      }

      return list;
   }

   static {
   }
}
