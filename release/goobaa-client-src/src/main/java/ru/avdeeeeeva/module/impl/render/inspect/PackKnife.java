package ru.avdeeeeeva.module.impl.render.inspect;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.util.Hand;
import net.minecraft.util.Arm;
import net.minecraft.item.ItemStack;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.math.random.Random;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.slf4j.LoggerFactory;
import ru.avdeeeeeva.manager.event_impl.RenderItemEvent;
import ru.avdeeeeeva.mixin.CsgoKnifeItemLayerAccessor;
import ru.avdeeeeeva.mixin.CsgoKnifeItemRenderStateAccessor;
import ru.avdeeeeeva.theme.ThemeColor;

@Environment(EnvType.CLIENT)
final class PackKnife {
   static final int LOOP = 0;
   static final int HOLD = 1;
   static final int STOP = 2;
   private static final float TRANSITION = 0.2F;
   private static final String[] HIDDEN_ROOTS = new String[]{"camera", "view", "positioning"};
   final String name;
   final String key;
   final String dir;
   final PackGeo geo;
   final Map<String, PackAnim> anims;
   final Identifier texture;
   private final List<PackGeo.Bone> drawRoots = new ArrayList<>();
   private final Matrix4f idleInverse = new Matrix4f();
   private final PackGeo.Bone root;
   private final PackGeo.Bone rightHandPos;
   private final PackGeo.Bone leftHandPos;
   private final Set<PackGeo.Bone> knifeBones = new HashSet<>();
   private final String[] draws;
   private String[] inspects;
   private PackKnife.Runner inspecting;
   private int inspectIndex;
   private final boolean chainOn;
   private boolean chained;
   private final boolean[] inspectSnap;
   private final String[] idles;
   private final boolean twoSwings;
   final boolean ownRun;
   private final boolean twoForms;
   private boolean angel;
   private final float[][] thirdPerson = new float[2][];
   final List<PackKnife.Trick> tricks = new ArrayList<>();
   private final List<String> trickBones = new ArrayList<>();
   private static final float TRICK_SPEED = 1.2F;
   private static final float TRICK_BLEND = 0.22F;
   private PackKnife.Trick trick;
   private float trickT;
   private boolean trickFading;
   private float trickFade;
   private long nextTrick;
   private boolean trickFrozen;
   boolean walkTricks;
   float trickFrequency = 1.0F;
   static Boolean testWalking;
   private static final Set<String> DF_TWO_INSPECTS = Set.of("annihil", "null_annihil", "cobra_vanguard", "executor");
   static final Map<String, String> KNIVES = new LinkedHashMap<>();
   static final String[] CS2_NAMES = new String[]{"Butterfly", "Karambit", "Skeleton", "M9 Bayonet", "Huntsman", "Twin Daggers"};
   static final String[] DF_NAMES = new String[]{"TAC Dagger"};
   static final Map<String, String> DUPLICATES = Map.ofEntries(
      Map.entry("Talon", "Karambit"),
      Map.entry("Shadow Daggers", "Twin Daggers"),
      Map.entry("Shank Daggers", "Twin Daggers"),
      Map.entry("Sea Gleam", "Butterfly"),
      Map.entry("Gleamed Axe", "Butterfly"),
      Map.entry("Bayonet", "M9 Bayonet"),
      Map.entry("Tactical", "Huntsman"),
      Map.entry("Push", "Twin Daggers"),
      Map.entry("Stiletto", "Butterfly"),
      Map.entry("Classic", "Butterfly"),
      Map.entry("Katana", "Butterfly"),
      Map.entry("Cobra Vanguard", "Butterfly"),
      Map.entry("Creed", "Butterfly"),
      Map.entry("Dark Star", "Butterfly"),
      Map.entry("Free Dark Star", "Butterfly"),
      Map.entry("Desmoulins' Edge", "Butterfly"),
      Map.entry("Dragon's Fang", "Butterfly"),
      Map.entry("Executor", "Butterfly"),
      Map.entry("Fiery Owl", "Butterfly"),
      Map.entry("Mercy", "Butterfly")
   );
   static final Map<String, String> RUN_DONOR;
   private static final Map<String, Map<String, PackAnim>> RUNS;
   private static final Map<String, PackKnife> LOADED;
   private static final Set<String> FAILED;
   private static final Map<String, String> SHIPPED_DONORS;
   private final PackKnife.Slot base = new PackKnife.Slot();
   private final PackKnife.Slot main = new PackKnife.Slot();
   private final PackKnife.Slot move = new PackKnife.Slot();
   private static final int MOVE_IDLE = 0;
   private static final int MOVE_RUN = 1;
   private static final int MOVE_WALK = 2;
   private int moveState = 0;
   private boolean runLooping;
   private float runAnchor;
   private boolean moveFrozen;
   static Boolean testSprint;
   private int idleIndex;
   private int attack;
   private long lastNanos;
   float frozenAt = -1.0F;
   boolean sounds = true;
   private final Quaternionf camera = new Quaternionf();
   private final float[] parkedLeft = new float[9];
   private final Quaternionf[] parkedLeftQ = new Quaternionf[]{new Quaternionf(), new Quaternionf(), new Quaternionf()};
   private boolean leftInUse;
   private static double lastX;
   private static double lastZ;
   private static float walkedSum;
   private static final PackKnife.JumpSway JUMP;
   private boolean maskDone;
   private boolean facesTagged;
   Identifier bladeTexture;
   Identifier gripTexture;
   private final List<float[]> gripRects = new ArrayList<>();
   boolean leftShown;
   private float[] previewBounds;
   static boolean debugIdTexture;
   boolean detailed;
   int finishLook = -1;
   int gripColor;
   int finishSeed;
   private PackDetail detail;
   private boolean detailTried;
   private Set<PackGeo.Bone> knifeTree;
   private static final Map<PackDetail.Part, Vector3f[]> SMOKE_POINTS;
   private static final Map<PackDetail.Part, Vector3f[]> BLADE_ENDS;
   private static final Vector3f[] NO_BLADE;
   static final float TOSS_LEN = 2.75F;
   private float tossT = -1.0F;
   private float tossW;
   private boolean tossLive;
   private float tossSpeed = 1.0F;
   private Vector3f tossGrip;
   private long leftAt;
   static volatile String testOff;
   static final Vector3f testLeftFist;
   private static final ItemRenderState OFF_DRAW;
   private static final ItemRenderState OFF_PROBE;
   private float offBlend;
   private long offAt;
   Matrix4f vanillaHand;

   private PackKnife(String name, String dir, String key, JsonObject geo, JsonObject anims, JsonObject display) {
      this.name = name;
      this.dir = dir;
      this.key = key;
      this.geo = new PackGeo(geo);
      this.anims = PackAnim.readFile(anims);
      this.texture = Identifier.of("goobaa", "textures/" + dir + "/" + key + ".png");
      boolean df = dir.equals("df");
      this.twoSwings = df;
      this.anims.remove("run_start");
      this.anims.remove("run");
      this.anims.remove("run_end");
      this.ownRun = false;
      this.twoForms = this.anims.containsKey("static_idle_angel") && this.geo.bone("angel") != null && this.geo.bone("devil") != null;
      this.thirdPerson[0] = new float[]{0.0F, 0.0F, 1.0F, 90.0F, 0.0F, 0.0F, 0.7F, 0.7F, 0.7F};
      this.thirdPerson[1] = new float[]{0.0F, 0.0F, 2.0F, 90.0F, 0.0F, 0.0F, 0.7F, 0.7F, 0.7F};
      if (display != null) {
         String[] hands = new String[]{"thirdperson_righthand", "thirdperson_lefthand"};

         for (int i = 0; i < 2; i++) {
            if (display.has(hands[i])) {
               JsonObject t = display.getAsJsonObject(hands[i]);
               float[] tr = PackGeo.vec(t.get("translation"), 0.0F);
               float[] rot = PackGeo.vec(t.get("rotation"), 0.0F);
               float[] sc = PackGeo.vec(t.get("scale"), 1.0F);
               this.thirdPerson[i] = new float[]{tr[0], tr[1], tr[2], rot[0], rot[1], rot[2], sc[0], sc[1], sc[2]};
            }
         }
      }

      for (PackGeo.Bone r : this.geo.roots) {
         if (!Arrays.asList(HIDDEN_ROOTS).contains(r.name) && r.hasCubes()) {
            this.drawRoots.add(r);
         }
      }

      this.root = this.geo.bone("root");
      this.rightHandPos = this.geo.bone("righthand_pos");
      this.leftHandPos = this.geo.bone("lefthand_pos");

      for (PackGeo.Bone b : this.geo.bones.values()) {
         if (b.parent != null && b.parent.name != null && b.parent.name.startsWith("knife_and_") && !"righthand".equals(b.name) && !"lefthand".equals(b.name)) {
            this.knifeBones.add(b);
         }
      }

      List<PackGeo.Bone> path = new ArrayList<>();

      for (PackGeo.Bone bx = this.geo.bone("idle_view"); bx != null; bx = bx.parent) {
         path.add(0, bx);
      }

      for (int ix = path.size() - 1; ix >= 0; ix--) {
         PackGeo.Bone bx = path.get(ix);
         this.idleInverse.rotate(new Quaternionf().rotationX(-bx.rx));
         this.idleInverse.rotate(new Quaternionf().rotationY(-bx.ry));
         this.idleInverse.rotate(new Quaternionf().rotationZ(-bx.rz));
         if (bx.parent != null) {
            this.idleInverse.translate(-bx.x / 16.0F, -bx.y / 16.0F, -bx.z / 16.0F);
         } else {
            this.idleInverse.translate(-bx.x / 16.0F, 1.5F - bx.y / 16.0F, -bx.z / 16.0F);
         }
      }

      this.draws = this.variants("draw");
      this.inspects = this.variants("inspect");
      this.inspectSnap = new boolean[this.inspects.length];
      boolean random = key.equals("butterfly") || key.equals("skeleton") || key.equals("talon") || df && !key.equals("annihil");

      for (int ixx = 0; ixx < this.inspects.length; ixx++) {
         this.inspectSnap[ixx] = random;
      }

      this.idles = this.variants("static_idle");
      if (!df) {
         List<String> order = new ArrayList<>(Arrays.asList(this.inspects));
         order.sort((a, bx) -> Float.compare(this.anims.get(bx).length, this.anims.get(a).length));
         if (key.equals("talon") && order.remove("inspect_1")) {
            order.add(0, "inspect_1");
         }

         for (int ixx = 0; ixx < this.inspects.length; ixx++) {
            this.inspectSnap[order.indexOf(this.inspects[ixx])] = this.inspectSnap[ixx];
         }

         this.inspects = order.toArray(new String[0]);
      }

      this.chainOn = key.equals("talon");
      this.findTricks();
   }

   private void findTricks() {
      PackGeo.Bone holder = this.geo.bone("knife_and_right");
      if (holder != null && !this.dir.equals("df")) {
         for (PackGeo.Bone c : holder.children) {
            if (c.name != null && !isHand(c)) {
               ArrayDeque<PackGeo.Bone> todo = new ArrayDeque<>(List.of(c));

               while (!todo.isEmpty()) {
                  PackGeo.Bone b = todo.poll();
                  if (b.name != null) {
                     this.trickBones.add(b.name);
                  }

                  todo.addAll(b.children);
               }
            }
         }

         record Window(String anim, float from, float to, float score) {
         }

         List<Window> found = new ArrayList<>();
         float step = 0.033333335F;

         for (String name : this.inspects) {
            PackAnim a = this.anims.get(name);
            if (a != null && !(a.length < 1.5F)) {
               int n = (int)(a.length / step) + 1;
               float[] turned = new float[n];
               Quaternionf[] last = new Quaternionf[this.trickBones.size()];

               for (int i = 0; i < n; i++) {
                  float sum = i == 0 ? 0.0F : turned[i - 1];

                  for (int k = 0; k < this.trickBones.size(); k++) {
                     Quaternionf q = rotation(a, this.trickBones.get(k), i * step);
                     if (q != null) {
                        if (last[k] != null) {
                           sum += 2.0F * (float)Math.acos(Math.min(1.0F, Math.abs(last[k].dot(q))));
                        }

                        last[k] = q;
                     }
                  }

                  turned[i] = sum;
               }

               for (float len : new float[]{0.7F, 1.0F, 1.3F}) {
                  int span = Math.round(len / step);

                  for (int i = Math.round(0.2F / step); i + span < n; i++) {
                     float spin = turned[i + span] - turned[i];
                     if (!(spin < 2.5F)) {
                        found.add(new Window(name, i * step, (i + span) * step, spin / (float)Math.sqrt(len)));
                     }
                  }
               }
            }
         }

         found.sort((x, y) -> Float.compare(y.score, x.score));

         for (Window w : found) {
            boolean clash = false;

            for (PackKnife.Trick t : this.tricks) {
               clash |= t.anim.equals(w.anim) && w.from < t.to + 0.3F && w.to > t.from - 0.3F;
            }

            if (!clash) {
               this.tricks.add(new PackKnife.Trick(w.anim, w.from, w.to));
               if (this.tricks.size() == 3) {
                  break;
               }
            }
         }
      }
   }

   private static Quaternionf rotation(PackAnim a, String bone, float t) {
      PackAnim.Track[] tr = a.bones.get(bone);
      if (tr != null && tr[1] != null) {
         float[] v = new float[3];
         tr[1].sample(t, v);
         return new Quaternionf().rotationZYX(v[2], v[1], v[0]);
      } else {
         return null;
      }
   }

   boolean trick(int which) {
      if (this.tricks.isEmpty()) {
         return false;
      } else {
         this.trick = this.tricks.get(which >= 0 ? which % this.tricks.size() : ThreadLocalRandom.current().nextInt(this.tricks.size()));
         this.trickT = this.trick.from;
         this.trickFading = false;
         this.trickFrozen = false;
         return true;
      }
   }

   boolean tricking() {
      return this.trick != null;
   }

   void freezeTrick(int i, float fraction) {
      this.freeze("", 0.0F);
      if (!this.tricks.isEmpty()) {
         this.trick = this.tricks.get(i % this.tricks.size());
         this.trickT = this.trick.from + (this.trick.to - this.trick.from) * fraction;
         this.trickFrozen = true;
         this.trickFading = false;
      }
   }

   private void walkTricks(long now, float dt) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      boolean sprinting = testSprint != null ? testSprint : player != null && player.isSprinting();
      if (this.trick != null && !this.trickFrozen) {
         if (this.busy() || sprinting || this.moveState == 1) {
            this.trickFading = true;
         }

         this.trickT += dt * 1.2F;
         if (this.trickT >= this.trick.to) {
            this.trick = null;
         }
      }

      if (!this.trickFrozen && !(this.frozenAt >= 0.0F)) {
         boolean walking = testWalking != null
            ? testWalking
            : player != null && player.isOnGround() && !sprinting && player.getVelocity().horizontalLengthSquared() > 4.0E-4;
         if (this.walkTricks && !this.tricks.isEmpty()) {
            float freq = Math.max(0.1F, this.trickFrequency);
            if (walking && !this.busy() && this.moveState == 0 && this.trick == null) {
               if (this.nextTrick == 0L) {
                  this.nextTrick = now + (long)((4.0 + 6.0 * ThreadLocalRandom.current().nextDouble()) * 1.0E9 / freq);
               }

               if (now >= this.nextTrick) {
                  this.trick(-1);
                  this.nextTrick = now + (long)((4.0 + 6.0 * ThreadLocalRandom.current().nextDouble()) * 1.0E9 / freq);
               }
            } else {
               this.nextTrick = Math.max(this.nextTrick, now + (long)(2.0E9 / freq));
            }
         }
      }
   }

   private void applyTrick(float dt) {
      if (this.trick != null) {
         PackAnim a = this.anims.get(this.trick.anim);
         if (a == null) {
            this.trick = null;
         } else {
            float in = (this.trickT - this.trick.from) / 0.264F;
            float out = (this.trick.to - this.trickT) / 0.264F;
            float w = this.trickFrozen ? 1.0F : Math.max(0.0F, Math.min(1.0F, Math.min(in, out)));
            if (this.trickFading) {
               this.trickFade = Math.min(1.0F, this.trickFade + dt / 0.15F);
               w *= 1.0F - this.trickFade;
               if (this.trickFade >= 1.0F) {
                  this.trick = null;
                  return;
               }
            } else {
               this.trickFade = 0.0F;
            }

            w = w * w * (3.0F - 2.0F * w);
            float[] v = new float[3];

            for (String name : this.trickBones) {
               PackAnim.Track[] tr = a.bones.get(name);
               PackGeo.Bone bone = this.geo.bone(name);
               if (tr != null && bone != null) {
                  if (tr[1] != null) {
                     tr[1].sample(this.trickT, v);
                     bone.q.slerp(new Quaternionf().rotationZYX(v[2], v[1], v[0]), w);
                  }

                  if (tr[0] != null) {
                     tr[0].sample(this.trickT, v);
                     bone.ox = bone.ox + (v[0] - bone.ox) * w;
                     bone.oy = bone.oy + (-v[1] - bone.oy) * w;
                     bone.oz = bone.oz + (v[2] - bone.oz) * w;
                  }

                  if (tr[2] != null) {
                     tr[2].sample(this.trickT, v);
                     bone.sx = bone.sx + (v[0] - bone.sx) * w;
                     bone.sy = bone.sy + (v[1] - bone.sy) * w;
                     bone.sz = bone.sz + (v[2] - bone.sz) * w;
                  }
               }
            }
         }
      }
   }

   private String[] variants(String base) {
      List<String> found = new ArrayList<>();
      if (this.anims.containsKey(base)) {
         found.add(base);
      }

      for (int i = 1; i < 10; i++) {
         if (this.anims.containsKey(base + "_" + i)) {
            found.add(base + "_" + i);
         }
      }

      if (this.dir.equals("df")) {
         if (base.equals("inspect") && !DF_TWO_INSPECTS.contains(this.key) && found.size() > 1) {
            found = found.subList(0, 1);
         }

         if (base.equals("static_idle") && found.size() > 1) {
            found = found.subList(0, 1);
         }

         return found.toArray(new String[0]);
      } else {
         if (base.equals("draw") && !this.key.equals("butterfly") && !this.key.equals("skeleton") && found.size() > 1) {
            found = found.subList(0, 1);
         }

         if (base.equals("inspect") && !this.key.equals("butterfly") && !this.key.equals("skeleton") && !this.key.equals("talon") && found.size() > 1) {
            found = found.subList(0, 1);
         }

         if (base.equals("static_idle") && !this.key.equals("css") && found.size() > 1) {
            found = found.subList(0, 1);
         }

         return found.toArray(new String[0]);
      }
   }

   private static synchronized Map<String, PackAnim> runOf(String dfKey) {
      if (RUNS.containsKey(dfKey)) {
         return RUNS.get(dfKey);
      } else {
         Map<String, PackAnim> run = null;

         try {
            Map<String, PackAnim> all = PackAnim.readFile(json("/assets/goobaa/df/anim/" + dfKey + ".json"));
            if (all.containsKey("run_start") && all.containsKey("run") && all.containsKey("run_end")) {
               run = new HashMap<>();

               for (String n : new String[]{"run_start", "run", "run_end"}) {
                  run.put(n, all.get(n));
               }
            }
         } catch (Throwable var7) {
            LoggerFactory.getLogger("Goobaa").warn("Weapon Inspect: couldn't read the {} run", dfKey, var7);
         }

         RUNS.put(dfKey, run);
         return run;
      }
   }

   static boolean finishable(String name) {
      String path = name == null ? null : KNIVES.get(name);
      return path != null;
   }

   static synchronized PackKnife of(String name) {
      String path = name == null ? null : KNIVES.get(name);
      if (path != null && !FAILED.contains(path)) {
         PackKnife knife = LOADED.get(path);
         if (knife != null) {
            return knife;
         } else {
            String dir = path.substring(0, path.indexOf(47));
            String key = path.substring(path.indexOf(47) + 1);

            try {
               JsonObject display = PackKnife.class.getResource("/assets/goobaa/" + dir + "/display/" + key + ".json") == null
                  ? null
                  : json("/assets/goobaa/" + dir + "/display/" + key + ".json");
               knife = new PackKnife(
                  name, dir, key, json("/assets/goobaa/" + dir + "/geo/" + key + ".json"), json("/assets/goobaa/" + dir + "/anim/" + key + ".json"), display
               );
               LOADED.put(path, knife);
               return knife;
            } catch (Throwable var6) {
               FAILED.add(path);
               LoggerFactory.getLogger("Goobaa").warn("Weapon Inspect: couldn't load the {} knife from the pack", name, var6);
               return null;
            }
         }
      } else {
         return null;
      }
   }

   static synchronized void testRunDonor(String dfKey) {
      if (SHIPPED_DONORS.isEmpty()) {
         SHIPPED_DONORS.putAll(RUN_DONOR);
      }

      RUN_DONOR.clear();
      if (dfKey == null) {
         RUN_DONOR.putAll(SHIPPED_DONORS);
      } else {
         for (String path : KNIVES.values()) {
            if (path.startsWith("cs2/")) {
               RUN_DONOR.put(path.substring(4), dfKey);
            }
         }
      }

      LOADED.keySet().removeIf(p -> p.startsWith("cs2/"));
   }

   static synchronized void testReload() {
      LOADED.clear();
      FAILED.clear();
   }

   static void testDump(Path dir) {
      try {
         Files.createDirectories(dir);

         for (String name : CS2_NAMES) {
            PackKnife k = of(name);
            if (k != null) {
               for (PackGeo.Bone b : k.geo.bones.values()) {
                  b.reset();
               }

               StringBuilder bones = new StringBuilder();
               StringBuilder quads = new StringBuilder();

               for (String holder : new String[]{"knife_and_right", "knife_and_left"}) {
                  PackGeo.Bone h = k.geo.bone(holder);
                  if (h != null) {
                     for (PackGeo.Bone c : h.children) {
                        if (!isHand(c)) {
                           k.dump(c, new MatrixStack(), holder, holder, bones, quads);
                        }
                     }
                  }
               }

               StringBuilder det = new StringBuilder();
               PackDetail d = PackDetail.of(k.key);
               if (d != null) {
                  for (PackGeo.Bone b : k.geo.bones.values()) {
                     b.reset();
                  }

                  for (PackGeo.Bone cx : k.geo.bone("knife_and_right").children) {
                     if (!isHand(cx)) {
                        k.dumpDetail(cx, new MatrixStack(), d, det);
                     }
                  }
               }

               String json = "{\"bones\":{" + bones + "},\"detail\":[" + det + "],\"quads\":[" + quads + "]}";
               Files.writeString(dir.resolve(k.key + ".json"), json.replace(",}", "}").replace(",]", "]"));
            }
         }
      } catch (IOException var15) {
         throw new IllegalStateException(var15);
      }
   }

   private void dumpDetail(PackGeo.Bone bone, MatrixStack pose, PackDetail d, StringBuilder out) {
      pose.push();
      bone.transform(pose);

      for (PackDetail.Part part : d.parts(bone.name)) {
         Matrix4f m = new Matrix4f(pose.peek().getPositionMatrix()).mul(part.frame());
         float[] p = part.mesh().positions();
         Vector3f v = new Vector3f();

         for (int i = 0; i < p.length; i += 21) {
            m.transformPosition(p[i], p[i + 1], p[i + 2], v);
            out.append(v.x).append(',').append(v.y).append(',').append(v.z).append(',');
         }
      }

      for (PackGeo.Bone c : bone.children) {
         this.dumpDetail(c, pose, d, out);
      }

      pose.pop();
   }

   private void dump(PackGeo.Bone bone, MatrixStack pose, String owner, String holder, StringBuilder bones, StringBuilder quads) {
      pose.push();
      bone.transform(pose);
      String name = bone.name != null ? bone.name : owner;
      Matrix4f m = pose.peek().getPositionMatrix();
      if (bone.name != null) {
         float[] f = new float[16];
         m.get(f);
         bones.append('"')
            .append(bone.name)
            .append("\":{\"holder\":\"")
            .append(holder)
            .append("\",\"parent\":\"")
            .append(bone.parent == null ? "" : bone.parent.name)
            .append("\",\"matrix\":")
            .append(Arrays.toString(f))
            .append("},");
      }

      Vector3f p = new Vector3f();

      for (int i = 0; i < bone.quadCount; i++) {
         quads.append("[\"").append(name).append("\",\"").append(holder).append('"');

         for (int v = 0; v < 4; v++) {
            int o = i * 23 + v * 5;
            m.transformPosition(bone.quads[o] / 16.0F, bone.quads[o + 1] / 16.0F, bone.quads[o + 2] / 16.0F, p);
            quads.append(',').append(p.x).append(',').append(p.y).append(',').append(p.z);
         }

         quads.append("],");
      }

      for (PackGeo.Bone c : bone.children) {
         this.dump(c, pose, name, holder, bones, quads);
      }

      pose.pop();
   }

   static void warmUp() {
      Thread t = new Thread(() -> {
         for (String n : KNIVES.keySet()) {
            of(n);
         }
      }, "Goobaa-PackKnives");
      t.setDaemon(true);
      t.setPriority(1);
      t.start();
   }

   private static JsonObject json(String path) throws IOException {
      JsonObject var2;
      try (InputStream in = PackKnife.class.getResourceAsStream(path)) {
         if (in == null) {
            throw new FileNotFoundException(path);
         }

         var2 = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
      }

      return var2;
   }

   void reset() {
      this.trick = null;
      this.trickFrozen = false;
      this.main.runner = null;
      this.main.transition = null;
      this.idleIndex = 0;
      this.base.runner = this.idles.length == 0 ? null : new PackKnife.Runner(this.anim(this.idles[0]), this.idles.length > 1 ? 1 : 0, 1.0F);
      this.base.transition = null;
      this.move.runner = null;
      this.move.transition = null;
      this.moveState = 0;
      this.runLooping = false;
      this.moveFrozen = false;
      this.lastNanos = 0L;
   }

   void draw() {
      this.interruptToss();
      if (this.twoForms) {
         this.angel = ThreadLocalRandom.current().nextBoolean();
      }

      this.reset();
      if (this.draws.length > 0) {
         this.play(this.main, this.draws[ThreadLocalRandom.current().nextInt(this.draws.length)], 2, 1.0F, 0.0F);
      }
   }

   private PackAnim anim(String name) {
      if (this.angel) {
         PackAnim a = this.anims.get(name + "_angel");
         if (a != null) {
            return a;
         }
      }

      return this.anims.get(name);
   }

   boolean hasRun() {
      return this.anims.containsKey("run_start") && this.anims.containsKey("run") && this.anims.containsKey("run_end");
   }

   void inspect(float speed) {
      if ("m9".equals(this.key)) {
         this.startToss(speed);
      } else if (this.inspects.length != 0) {
         int i = this.dir.equals("df") ? ThreadLocalRandom.current().nextInt(this.inspects.length) : 0;
         this.startInspect(i, speed, this.inspectSnap[i] ? 0.0F : 0.2F);
         this.chained = false;
      }
   }

   private void startInspect(int i, float speed, float transition) {
      this.play(this.main, this.inspects[i], 2, speed, transition);
      this.inspecting = this.main.transition != null ? this.main.transition.to : this.main.runner;
      this.inspectIndex = i;
   }

   void holdInspect(boolean held, float speed) {
      PackKnife.Runner now = this.main.transition != null ? this.main.transition.to : this.main.runner;
      if (this.inspecting != null && now == this.inspecting && !(this.frozenAt >= 0.0F)) {
         boolean auto = this.chainOn && !this.chained && this.inspectIndex == 0;
         if ((held || auto) && !(now.progress < now.anim.length - 0.2F * now.speed)) {
            this.chained = true;
            this.startInspect((this.inspectIndex + 1) % this.inspects.length, speed, 0.2F);
         }
      } else {
         this.inspecting = null;
      }
   }

   void slash() {
      int n = this.attack % (this.twoSwings ? 2 : 3) + 1;
      this.attack++;
      this.melee(n);
   }

   void stab() {
      this.melee(3);
   }

   private void melee(int n) {
      this.interruptToss();
      String name = "melee_" + n;
      if (!this.anims.containsKey(name)) {
         name = "melee_1";
      }

      this.play(this.main, name, 2, 1.0F, 0.2F);
   }

   boolean busy() {
      if (this.tossT >= 0.0F && this.tossLive) {
         return true;
      } else {
         PackKnife.Runner r = this.main.transition != null ? this.main.transition.to : this.main.runner;
         return r != null && !r.stopped;
      }
   }

   String playing() {
      if (this.tossT >= 0.0F && this.tossLive) {
         return "inspect";
      } else {
         PackKnife.Runner r = this.main.transition != null ? this.main.transition.to : this.main.runner;
         return r != null && !r.stopped ? r.anim.name : "static_idle";
      }
   }

   void freeze(String anim, float seconds) {
      this.reset();
      this.tossT = -1.0F;
      this.tossW = 0.0F;
      if ("m9".equals(this.key) && "inspect".equals(anim)) {
         this.tossT = Math.min(seconds, 2.749F);
         this.tossLive = true;
         this.tossW = 1.0F;
         this.frozenAt = seconds;
      } else {
         if (anim != null && !anim.isEmpty() && this.anim(anim) != null) {
            this.main.runner = new PackKnife.Runner(this.anim(anim), 2, 1.0F);
            this.main.runner.progress = Math.min(seconds, this.anim(anim).length);
         }

         this.frozenAt = seconds;
      }
   }

   void freezeMove(String anim, float seconds) {
      this.move.transition = null;
      this.move.runner = null;
      if (anim != null && this.anim(anim) != null) {
         this.move.runner = new PackKnife.Runner(this.anim(anim), anim.equals("run") ? 0 : 1, 1.0F);
         this.move.runner.progress = Math.min(seconds, this.anim(anim).length);
      }

      this.moveFrozen = true;
      this.frozenAt = Math.max(0.0F, this.frozenAt);
   }

   String moving() {
      PackKnife.Runner r = this.move.transition != null ? this.move.transition.to : this.move.runner;
      return r == null ? "none" : r.anim.name + (this.runLooping ? " (loop)" : "");
   }

   float length(String anim) {
      PackAnim a = this.anim(anim);
      return a == null ? 0.0F : a.length;
   }

   String[] inspectNames() {
      return this.inspects;
   }

   String[] drawNames() {
      return this.draws;
   }

   private void play(PackKnife.Slot slot, String name, int play, float speed, float transition) {
      PackAnim anim = this.anim(name);
      if (anim != null) {
         PackKnife.Runner next = new PackKnife.Runner(anim, play, speed);
         if (!(transition <= 0.0F) && slot.runner != null) {
            PackKnife.Transition t = new PackKnife.Transition(next, transition);
            if (slot.transition != null) {
               PackKnife.Transition was = slot.transition;
               float p = ease(was.elapsed / was.duration);

               for (Map.Entry<String, float[]> e : was.from.entrySet()) {
                  float[] now = this.blended(e.getKey(), e.getValue(), was.to, p);
                  String bone = e.getKey().substring(0, e.getKey().indexOf(35));
                  int type = e.getKey().charAt(e.getKey().length() - 1) - '0';
                  if (has(anim, bone, type)) {
                     t.from.put(e.getKey(), now);
                  } else if (slot.runner.play != 2) {
                     t.recover.put(e.getKey(), now);
                  }
               }
            } else {
               PackKnife.Runner old = slot.runner;
               float[] v = new float[3];

               for (Map.Entry<String, PackAnim.Track[]> ex : old.anim.bones.entrySet()) {
                  for (int type = 0; type < 3; type++) {
                     PackAnim.Track track = ex.getValue()[type];
                     if (track != null) {
                        track.sample(old.progress, v);
                        float[] value = type == 1 ? quat(v) : (float[])v.clone();
                        String k = ex.getKey() + "#" + type;
                        if (has(anim, ex.getKey(), type)) {
                           t.from.put(k, value);
                        } else if (old.play != 2) {
                           t.recover.put(k, value);
                        }
                     }
                  }
               }
            }

            slot.transition = t;
         } else {
            slot.runner = next;
            slot.transition = null;
         }
      }
   }

   private static boolean has(PackAnim anim, String bone, int type) {
      PackAnim.Track[] tracks = anim.bones.get(bone);
      return tracks != null && tracks[type] != null;
   }

   private static float ease(float x) {
      x = Math.max(0.0F, Math.min(1.0F, x));
      float y = 1.0F - x;
      return 1.0F - y * y * y * y;
   }

   private float[] blended(String key, float[] from, PackKnife.Runner to, float p) {
      String bone = key.substring(0, key.indexOf(35));
      int type = key.charAt(key.length() - 1) - '0';
      float[] v = new float[3];
      to.anim.bones.get(bone)[type].sample(to.progress, v);
      if (type == 1) {
         float[] q = quat(v);
         return slerp(from, q, p);
      } else {
         return new float[]{from[0] + (v[0] - from[0]) * p, from[1] + (v[1] - from[1]) * p, from[2] + (v[2] - from[2]) * p};
      }
   }

   static float[] quat(float[] euler) {
      Quaternionf q = new Quaternionf().rotationZYX(euler[2], euler[1], euler[0]);
      return new float[]{q.x, q.y, q.z, q.w};
   }

   private static float[] slerp(float[] a, float[] b, float t) {
      float bx = b[0];
      float by = b[1];
      float bz = b[2];
      float bw = b[3];
      float dot = a[0] * bx + a[1] * by + a[2] * bz + a[3] * bw;
      if (dot < 0.0F) {
         bx = -bx;
         by = -by;
         bz = -bz;
         bw = -bw;
         dot = -dot;
      }

      float s0;
      float s1;
      if (1.0F - dot > 1.0E-6F) {
         float omega = (float)Math.acos(Math.min(1.0F, dot));
         float inv = 1.0F / (float)Math.sin(omega);
         s0 = (float)Math.sin((1.0F - t) * omega) * inv;
         s1 = (float)Math.sin(t * omega) * inv;
      } else {
         s0 = 1.0F - t;
         s1 = t;
      }

      return new float[]{s0 * a[0] + s1 * bx, s0 * a[1] + s1 * by, s0 * a[2] + s1 * bz, s0 * a[3] + s1 * bw};
   }

   private void animate(long now) {
      float dt = this.lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      if (this.frozenAt >= 0.0F) {
         dt = 0.0F;
      }

      this.updateToss(dt);

      for (PackGeo.Bone b : this.geo.bones.values()) {
         b.reset();
      }

      this.camera.identity();
      if (this.base.runner == null && this.base.transition == null) {
         this.reset();
      }

      PackKnife.Runner idle = this.base.transition != null ? this.base.transition.to : this.base.runner;
      if (this.idles.length > 1 && idle != null && idle.holding()) {
         this.idleIndex = (this.idleIndex + 1) % this.idles.length;
         this.play(this.base, this.idles[this.idleIndex], 1, 1.0F, 0.2F);
      }

      this.update(this.base, dt, false);
      this.walkTricks(now, dt);
      String[] chain = new String[]{"fn_lefthand", "lefthand", "lefthand_1"};

      for (int i = 0; i < 3; i++) {
         PackGeo.Bone b = this.geo.bone(chain[i]);
         if (b != null) {
            this.parkedLeft[i * 3] = b.ox;
            this.parkedLeft[i * 3 + 1] = b.oy;
            this.parkedLeft[i * 3 + 2] = b.oz;
            this.parkedLeftQ[i].set(b.q);
         }
      }

      this.update(this.main, dt, false);
      this.leftInUse = false;

      for (int ix = 0; ix < 3; ix++) {
         PackGeo.Bone b = this.geo.bone(chain[ix]);
         if (b != null) {
            this.leftInUse = this.leftInUse
               | (
                  Math.abs(b.ox - this.parkedLeft[ix * 3]) + Math.abs(b.oy - this.parkedLeft[ix * 3 + 1]) + Math.abs(b.oz - this.parkedLeft[ix * 3 + 2])
                        > 0.125F
                     || Math.abs(b.q.dot(this.parkedLeftQ[ix])) < 0.99F
               );
         }
      }

      if (this.hasRun()) {
         if (!this.moveFrozen) {
            this.movement();
         }

         this.update(this.move, dt, true);
         if (this.runLooping && !this.moveFrozen) {
            PackKnife.Runner r = this.move.transition != null ? this.move.transition.to : this.move.runner;
            if (r != null && r.play == 0) {
               r.progress = (walked() - this.runAnchor) % 2.0F / 2.0F * r.anim.length;
            }
         }
      }

      this.applyTrick(dt);
      if (this.twoForms) {
         PackGeo.Bone hide = this.geo.bone(this.angel ? "devil" : "angel");
         hide.sx = hide.sy = hide.sz = 0.0F;
      }
   }

   private void movement() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      boolean sprint = testSprint != null ? testSprint : player != null && player.isSprinting() && !player.isSpectator();
      switch (this.moveState) {
         case 0:
         case 2:
            if (!sprint) {
               this.moveState = 0;
            } else if (!this.busy()) {
               this.moveState = 1;
               this.runLooping = false;
               this.play(this.move, "run_start", 1, 1.0F, 0.2F);
            } else {
               this.moveState = 2;
            }
            break;
         default:
            if (!sprint || this.busy()) {
               this.moveState = sprint ? 2 : 0;
               this.runLooping = false;
               this.play(this.move, "run_end", 1, 1.0F, 0.3F);
            } else if (!this.runLooping && this.move.transition == null && this.move.runner != null && this.move.runner.holding()) {
               this.play(this.move, "run", 0, 1.0F, 0.2F);
               this.runLooping = true;
               this.runAnchor = walked();
            }
      }
   }

   private static float walked() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (player != null && testSprint == null) {
         double x = player.getX();
         double z = player.getZ();
         if (!Double.isNaN(lastX)) {
            double d = Math.hypot(x - lastX, z - lastZ);
            if (d < 2.0) {
               walkedSum += (float)d * 0.6F;
            }
         }

         lastX = x;
         lastZ = z;
         return walkedSum;
      } else {
         return (float)System.nanoTime() / 1.0E9F % 1000.0F * 3.4F;
      }
   }

   private void update(PackKnife.Slot slot, float dt, boolean add) {
      PackKnife.Transition t = slot.transition;
      if (t != null) {
         t.elapsed += dt;
         t.to.advance(dt);
         this.sound(t.to);
         if (!(t.elapsed >= t.duration)) {
            float p = ease(t.elapsed / t.duration);

            for (Map.Entry<String, float[]> e : t.from.entrySet()) {
               this.write(e.getKey(), this.blended(e.getKey(), e.getValue(), t.to, p), true, add);
            }

            for (Map.Entry<String, float[]> e : t.recover.entrySet()) {
               int type = e.getKey().charAt(e.getKey().length() - 1) - '0';
               float[] v = e.getValue();
               float[] r;
               if (type == 1) {
                  r = slerp(v, new float[]{0.0F, 0.0F, 0.0F, 1.0F}, p);
               } else {
                  float rest = type == 2 ? 1.0F : 0.0F;
                  r = new float[]{v[0] + (rest - v[0]) * p, v[1] + (rest - v[1]) * p, v[2] + (rest - v[2]) * p};
               }

               this.write(e.getKey(), r, true, add);
            }

            if (!t.to.stopped) {
               this.apply(t.to, t.from, add);
            }

            return;
         }

         slot.runner = t.to;
         slot.transition = null;
      } else if (slot.runner != null) {
         slot.runner.advance(dt);
         this.sound(slot.runner);
      }

      PackKnife.Runner r = slot.runner;
      if (r != null && !r.stopped) {
         this.apply(r, null, add);
      }
   }

   private void apply(PackKnife.Runner r, Map<String, float[]> skip, boolean add) {
      float[] v = new float[3];

      for (Map.Entry<String, PackAnim.Track[]> e : r.anim.bones.entrySet()) {
         PackAnim.Track[] tracks = e.getValue();

         for (int type = 0; type < 3; type++) {
            if (tracks[type] != null) {
               String k = e.getKey() + "#" + type;
               if (skip == null || !skip.containsKey(k)) {
                  if (add && r.play == 0) {
                     tracks[type].sampleLoop(r.progress, r.anim.length, v);
                  } else {
                     tracks[type].sample(r.progress, v);
                  }

                  this.write(k, v, false, add);
               }
            }
         }
      }
   }

   private void write(String key, float[] value, boolean quaternion, boolean add) {
      int cut = key.indexOf(35);
      String boneName = key.substring(0, cut);
      int type = key.charAt(key.length() - 1) - '0';
      if (boneName.equals("camera")) {
         if (type == 1) {
            float[] e = quaternion && value.length == 4 ? euler(value) : value;
            if (add) {
               this.camera.mul(new Quaternionf().rotationZYX(-e[2], e[1], e[0]));
            } else {
               this.camera.rotationZYX(-e[2], e[1], e[0]);
            }
         }
      } else {
         PackGeo.Bone bone = this.geo.bone(boneName);
         if (bone != null) {
            if (add) {
               switch (type) {
                  case 0:
                     bone.ox = bone.ox + value[0];
                     bone.oy = bone.oy + -value[1];
                     bone.oz = bone.oz + value[2];
                     break;
                  case 1:
                     float[] e = value.length == 4 ? euler(value) : value;
                     float[] now = euler(new float[]{bone.q.x, bone.q.y, bone.q.z, bone.q.w});
                     bone.q.rotationZYX(now[2] + e[2], now[1] + e[1], now[0] + e[0]);
                     break;
                  default:
                     bone.sx = bone.sx * value[0];
                     bone.sy = bone.sy * value[1];
                     bone.sz = bone.sz * value[2];
               }
            } else {
               switch (type) {
                  case 0:
                     bone.ox = value[0];
                     bone.oy = -value[1];
                     bone.oz = value[2];
                     break;
                  case 1:
                     if (value.length == 4) {
                        bone.q.set(value[0], value[1], value[2], value[3]).normalize();
                     } else {
                        bone.q.rotationZYX(value[2], value[1], value[0]);
                     }
                     break;
                  default:
                     bone.sx = value[0];
                     bone.sy = value[1];
                     bone.sz = value[2];
               }
            }
         }
      }
   }

   private static float[] euler(float[] q) {
      float[] a = new float[3];
      double sinr = 2.0F * (q[3] * q[0] + q[1] * q[2]);
      double cosr = 1.0F - 2.0F * (q[0] * q[0] + q[1] * q[1]);
      a[0] = (float)Math.atan2(sinr, cosr);
      double sinp = 2.0F * (q[3] * q[1] - q[2] * q[0]);
      a[1] = Math.abs(sinp) >= 1.0 ? (float)Math.copySign(Math.PI / 2, sinp) : (float)Math.asin(sinp);
      double siny = 2.0F * (q[3] * q[2] + q[1] * q[0]);
      double cosy = 1.0F - 2.0F * (q[1] * q[1] + q[2] * q[2]);
      a[2] = (float)Math.atan2(siny, cosy);
      return a;
   }

   private void sound(PackKnife.Runner r) {
      if (r.anim.sounds.length != 0) {
         if (r.progress < r.heard) {
            r.heard = -1.0F;
         }

         float from = r.heard;
         r.heard = r.progress;
         if (this.sounds && !(this.frozenAt >= 0.0F)) {
            MinecraftClient mc = MinecraftClient.getInstance();
            ClientPlayerEntity player = mc.player;
            if (player != null) {
               for (int i = 0; i < r.anim.sounds.length; i++) {
                  float t = r.anim.soundTimes[i];
                  if (t > from && t <= r.progress) {
                     SoundEvent event = SoundEvent.of(Identifier.of("goobaa", this.soundId(r.anim.sounds[i])));
                     mc.getSoundManager()
                        .play(
                           new PositionedSoundInstance(
                              event,
                              SoundCategory.PLAYERS,
                              0.7F,
                              1.0F,
                              Random.create(),
                              player.getX(),
                              player.getEyeY(),
                              player.getZ()
                           )
                        );
                  }
               }
            }
         }
      }
   }

   private String soundId(String effect) {
      String[] parts = effect.substring(effect.indexOf(58) + 1).split("/");
      String file = parts[parts.length - 1];
      return this.dir.equals("df") && parts.length >= 2 ? "df." + parts[parts.length - 2] + "." + file : "cs2." + file;
   }

   void renderFirstPerson(
      Entry base, OrderedRenderCommandQueue queue, int light, CsgoKnifeArm.Arm arm, boolean leftHanded, float knifeSize, float swayX, float swayY, Identifier texture
   ) {
      if (!this.maskDone) {
         this.maskDone = true;
         byte[] mask = this.partMask();
         PackFinish.partMask(this.dir + "/" + this.key, mask, this.gripRects);
      }

      this.animate(System.nanoTime());
      if (this.root != null) {
         float x = (float)Math.tanh(swayX / 25.0F) * 25.0F;
         float y = (float)Math.tanh(swayY / 25.0F) * 25.0F;
         this.root.ox += y * 0.1F / 16.0F / 3.0F;
         this.root.oy += -x * 0.1F / 16.0F / 3.0F;
         this.root.q.mul(new Quaternionf().rotationX((float)Math.toRadians(x * 0.05F)));
         this.root.q.mul(new Quaternionf().rotationY((float)Math.toRadians(y * 0.05F)));
         this.root.oy = this.root.oy + -JUMP.update() / 16.0F;
      }

      MatrixStack pose = new MatrixStack();
      pose.peek().copy(base);
      pose.multiply(this.camera);
      if (leftHanded) {
         pose.scale(-1.0F, 1.0F, 1.0F);
      }

      pose.translate(0.0F, 1.5F, 0.0F);
      pose.multiply(new Quaternionf().rotationZ((float) Math.PI));
      pose.translate(0.0F, 1.5F, 0.0F);
      pose.multiplyPositionMatrix(this.idleInverse);
      pose.translate(0.0F, -1.5F, 0.0F);
      List<PackKnife.Piece> pieces = new ArrayList<>();
      PackKnife.Hands hands = new PackKnife.Hands(queue, light, arm, leftHanded, knifeSize);
      hands.showLeft = this.geo.bone("knife_and_left") != null;
      this.leftShown = hands.showLeft;
      hands.detail = this.detailed ? this.detail() : null;
      hands.finish = this.finishLook >= 32;
      if (hands.detail != null) {
         if (hands.finish) {
            CsgoKnifePattern.update(this.finishLook, this.finishSeed);
         }

         KnifeGpu.inFront = false;
      }

      this.detail();
      hands.smoke = !KnifeSmoke.enabled && !KnifeSmoke.active() && !KnifeFire.enabled ? null : new ArrayList<>();
      hands.smokeLeft = hands.smoke != null ? new ArrayList<>() : null;
      hands.bladeEnds = null;
      hands.leftFist = null;
      hands.side = 0;

      for (PackGeo.Bone r : this.drawRoots) {
         this.walk(r, pose, pieces, hands);
      }

      if (hands.smoke != null) {
         KnifeFire.track(hands.smoke, hands.fist);
         KnifeSmoke.beginFrame();
         KnifeSmoke.track(0, hands.smoke, hands.fist, orient(hands.bladeEnds, hands.fist));
         if (!hands.smokeLeft.isEmpty()) {
            KnifeSmoke.track(1, hands.smokeLeft, hands.leftFist != null ? hands.leftFist : hands.fist, null);
         }

         KnifeSmoke.endFrame();
         KnifeSmoke.renderInHand(queue, light);
      }

      this.leftShown = false;
      this.submitPieces(
         queue,
         pieces,
         debugIdTexture && finishable(this.name) ? Identifier.of("goobaa", "textures/" + this.dir + "/" + this.key + "_id.png") : texture,
         light
      );
   }

   boolean splitParts() {
      return PackFinish.mapless(this.dir, this.key);
   }

   private void submitPieces(OrderedRenderCommandQueue queue, List<PackKnife.Piece> pieces, Identifier texture, int light) {
      if (this.facesTagged && (this.bladeTexture != null || this.gripTexture != null)) {
         Identifier[] tex = new Identifier[]{
            this.texture, this.bladeTexture != null ? this.bladeTexture : this.texture, this.gripTexture != null ? this.gripTexture : this.texture
         };

         for (int part = 0; part < 3; part++) {
            int only = part;
            queue.submitCustom(new MatrixStack(), RenderLayers.entityCutoutNoCull(tex[part]), (entry, out) -> {
               for (PackKnife.Piece p : pieces) {
                  p.bone.emit(p.entry, out, -1, OverlayTexture.DEFAULT_UV, light, only);
               }
            });
         }
      } else {
         queue.submitCustom(new MatrixStack(), RenderLayers.entityCutoutNoCull(texture), (entry, out) -> {
            for (PackKnife.Piece p : pieces) {
               p.bone.emit(p.entry, out, -1, OverlayTexture.DEFAULT_UV, light);
            }
         });
      }
   }

   private void emitPieces(VertexConsumerProvider consumers, List<PackKnife.Piece> pieces, Identifier texture, int light) {
      if (!this.facesTagged || this.bladeTexture == null && this.gripTexture == null) {
         VertexConsumer out = consumers.getBuffer(RenderLayers.entityCutoutNoCull(texture));

         for (PackKnife.Piece p : pieces) {
            p.bone.emit(p.entry, out, -1, OverlayTexture.DEFAULT_UV, light);
         }
      } else {
         Identifier[] tex = new Identifier[]{
            this.texture, this.bladeTexture != null ? this.bladeTexture : this.texture, this.gripTexture != null ? this.gripTexture : this.texture
         };

         for (int part = 0; part < 3; part++) {
            VertexConsumer out = consumers.getBuffer(RenderLayers.entityCutoutNoCull(tex[part]));

            for (PackKnife.Piece p : pieces) {
               p.bone.emit(p.entry, out, -1, OverlayTexture.DEFAULT_UV, light, part);
            }
         }
      }
   }

   private byte[] partMask() {
      for (PackGeo.Bone b : this.geo.bones.values()) {
         b.reset();
      }

      Map<PackGeo.Bone, Matrix4f> world = new HashMap<>();
      MatrixStack pose = new MatrixStack();

      for (PackGeo.Bone r : this.drawRoots) {
         this.restPose(r, pose, world);
      }

      List<Vector3f> handsAt = new ArrayList<>();

      for (PackGeo.Bone h : new PackGeo.Bone[]{this.rightHandPos, this.leftHandPos}) {
         if (h != null && world.containsKey(h)) {
            handsAt.add(world.get(h).transformPosition(new Vector3f()));
         }
      }

      if (handsAt.isEmpty()) {
         return null;
      } else {
         Set<PackGeo.Bone> knife = new HashSet<>();
         Map<PackGeo.Bone, Integer> owner = new HashMap<>();
         boolean rightAt = this.rightHandPos != null && world.containsKey(this.rightHandPos);
         String[] holders = new String[]{"knife_and_right", "knife_and_left"};

         for (int hi = 0; hi < 2; hi++) {
            PackGeo.Bone hx = this.geo.bone(holders[hi]);
            if (hx != null) {
               int handIndex = Math.min(handsAt.size() - 1, hi != 0 && rightAt ? 1 : 0);
               ArrayDeque<PackGeo.Bone> todo = new ArrayDeque<>();

               for (PackGeo.Bone c : hx.children) {
                  if (!isHand(c) && (c.name == null || !c.name.startsWith("righthand") && !c.name.startsWith("lefthand"))) {
                     todo.add(c);
                  }
               }

               while (!todo.isEmpty()) {
                  PackGeo.Bone b = todo.poll();
                  knife.add(b);
                  owner.put(b, handIndex);
                  todo.addAll(b.children);
               }
            }
         }

         List<float[]> faces = new ArrayList<>();
         List<PackGeo.Bone> faceBone = new ArrayList<>();
         float far = 0.0F;

         for (PackGeo.Bone b : knife) {
            Matrix4f m = world.get(b);
            if (m != null) {
               for (int q = 0; q < b.quadCount; q++) {
                  faceBone.add(b);
                  int o = q * 23;
                  Vector3f cx = new Vector3f();
                  float u0 = 1.0F;
                  float v0 = 1.0F;
                  float u1 = 0.0F;
                  float v1 = 0.0F;

                  for (int k = 0; k < 4; k++) {
                     int at = o + k * 5;
                     cx.add(m.transformPosition(b.quads[at] / 16.0F, b.quads[at + 1] / 16.0F, b.quads[at + 2] / 16.0F, new Vector3f()));
                     u0 = Math.min(u0, b.quads[at + 3]);
                     u1 = Math.max(u1, b.quads[at + 3]);
                     v0 = Math.min(v0, b.quads[at + 4]);
                     v1 = Math.max(v1, b.quads[at + 4]);
                  }

                  cx.mul(0.25F);
                  int near = owner.getOrDefault(b, 0);
                  float d = cx.distance((Vector3fc)handsAt.get(near));
                  far = Math.max(far, d);
                  faces.add(new float[]{d, u0, v0, u1, v1, cx.x, cx.y, cx.z, near});
               }
            }
         }

         if (!faces.isEmpty() && !(far <= 0.0F)) {
            int hn = handsAt.size();
            float[] reach = new float[hn];
            Vector3f[] axis = new Vector3f[hn];

            for (float[] f : faces) {
               int hx = (int)f[8];
               if (f[0] > reach[hx]) {
                  reach[hx] = f[0];
                  axis[hx] = new Vector3f(f[5], f[6], f[7]).sub((Vector3fc)handsAt.get(hx)).normalize();
               }
            }

            float[] guardEnd = new float[hn];

            for (int hx = 0; hx < hn; hx++) {
               guardEnd[hx] = Float.NaN;
               if (axis[hx] != null && !(reach[hx] <= 0.0F)) {
                  int bins = 40;
                  float tMin = Float.MAX_VALUE;

                  for (float[] fx : faces) {
                     if ((int)fx[8] == hx) {
                        tMin = Math.min(tMin, new Vector3f(fx[5], fx[6], fx[7]).sub((Vector3fc)handsAt.get(hx)).dot(axis[hx]));
                     }
                  }

                  float span = Math.max(1.0E-4F, reach[hx] - tMin);
                  float[] wide = new float[bins];

                  for (float[] fxx : faces) {
                     if ((int)fxx[8] == hx) {
                        Vector3f p = new Vector3f(fxx[5], fxx[6], fxx[7]).sub((Vector3fc)handsAt.get(hx));
                        float t = p.dot(axis[hx]);
                        float perp = new Vector3f(p).fma(-t, axis[hx]).length();
                        int k = Math.min(bins - 1, Math.max(0, (int)((t - tMin) / span * bins)));
                        wide[k] = Math.max(wide[k], perp);
                     }
                  }

                  int best = -1;

                  for (int k = bins / 8; k < bins * 7 / 8; k++) {
                     if (best < 0 || wide[k] > wide[best]) {
                        best = k;
                     }
                  }

                  if (best >= 0) {
                     int end = best;

                     while (end + 1 < bins && wide[end + 1] > wide[best] * 0.55F) {
                        end++;
                     }

                     guardEnd[hx] = tMin + (end + 1) * span / bins;
                  }
               }
            }

            for (float[] fxxx : faces) {
               int hxx = (int)fxxx[8];
               float along = axis[hxx] == null ? 0.0F : new Vector3f(fxxx[5], fxxx[6], fxxx[7]).sub((Vector3fc)handsAt.get(hxx)).dot(axis[hxx]);
               if (!Float.isNaN(guardEnd[hxx]) && !"push".equals(this.key)) {
                  fxxx[0] = along > guardEnd[hxx] ? far : 0.0F;
               } else {
                  fxxx[0] = !"push".equals(this.key) && !(along > reach[hxx] * 0.18F) ? 0.0F : far;
               }
            }

            for (PackGeo.Bone bx : knife) {
               if (bx.quadCount > 0) {
                  bx.part = new byte[bx.quadCount];
               }
            }

            Map<PackGeo.Bone, Integer> next = new HashMap<>();

            for (int i = 0; i < faces.size(); i++) {
               PackGeo.Bone bxx = faceBone.get(i);
               int q = next.merge(bxx, 1, Integer::sum) - 1;
               bxx.part[q] = (byte)(((float[])faces.get(i))[0] > far * 0.38F ? 1 : 2);
            }

            this.facesTagged = true;
            byte[] mask = new byte[65536];

            for (float[] fxxxx : faces) {
               if (!(fxxxx[0] > far * 0.38F)) {
                  this.gripRects.add(new float[]{fxxxx[1], fxxxx[2], fxxxx[3], fxxxx[4]});
               }
            }

            for (int pass = 0; pass < 2; pass++) {
               for (float[] fxxxxx : faces) {
                  boolean blade = fxxxxx[0] > far * 0.38F;
                  if (blade == (pass == 1)) {
                     int x0 = Math.max(0, (int)Math.floor(fxxxxx[1] * 256.0F));
                     int x1 = Math.min(255, (int)Math.ceil(fxxxxx[3] * 256.0F) - 1);
                     int y0 = Math.max(0, (int)Math.floor(fxxxxx[2] * 256.0F));
                     int y1 = Math.min(255, (int)Math.ceil(fxxxxx[4] * 256.0F) - 1);

                     for (int y = y0; y <= y1; y++) {
                        for (int x = x0; x <= x1; x++) {
                           mask[y * 256 + x] = (byte)(blade ? 1 : 2);
                        }
                     }
                  }
               }
            }

            return mask;
         } else {
            return null;
         }
      }
   }

   private void restPose(PackGeo.Bone bone, MatrixStack pose, Map<PackGeo.Bone, Matrix4f> world) {
      pose.push();
      bone.transform(pose);
      world.put(bone, new Matrix4f(pose.peek().getPositionMatrix()));

      for (PackGeo.Bone child : bone.children) {
         this.restPose(child, pose, world);
      }

      pose.pop();
   }

   boolean twoKnives() {
      return this.geo.bone("knife_and_left") != null;
   }

   private List<PackGeo.Bone> knifeRoots() {
      List<PackGeo.Bone> roots = new ArrayList<>();

      for (String holder : new String[]{"knife_and_right", "knife_and_left"}) {
         PackGeo.Bone h = this.geo.bone(holder);
         if (h != null) {
            for (PackGeo.Bone c : h.children) {
               if (!isHand(c) && (c.name == null || !c.name.startsWith("righthand") && !c.name.startsWith("lefthand"))) {
                  roots.add(c);
               }
            }
         }
      }

      return roots;
   }

   private float[] previewBounds(PackKnife.Hands hands) {
      if (this.previewBounds != null) {
         return this.previewBounds;
      } else {
         float[] lo = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
         float[] hi = new float[]{-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
         List<PackKnife.Piece> pieces = new ArrayList<>();
         List<Matrix4f> detailFrames = new ArrayList<>();
         List<float[]> detailPos = new ArrayList<>();
         this.collect(pieces, detailFrames, detailPos, hands);
         Vector3f v = new Vector3f();

         for (PackKnife.Piece p : pieces) {
            float[] d = p.bone.quads;

            for (int q = 0; q < p.bone.quadCount; q++) {
               for (int k = 0; k < 4; k++) {
                  int at = q * 23 + k * 5;
                  p.entry.getPositionMatrix().transformPosition(d[at] / 16.0F, d[at + 1] / 16.0F, d[at + 2] / 16.0F, v);
                  lo[0] = Math.min(lo[0], v.x);
                  lo[1] = Math.min(lo[1], v.y);
                  lo[2] = Math.min(lo[2], v.z);
                  hi[0] = Math.max(hi[0], v.x);
                  hi[1] = Math.max(hi[1], v.y);
                  hi[2] = Math.max(hi[2], v.z);
               }
            }
         }

         for (int i = 0; i < detailFrames.size(); i++) {
            float[] pos = detailPos.get(i);

            for (int k = 0; k + 2 < pos.length; k += 9) {
               detailFrames.get(i).transformPosition(pos[k], pos[k + 1], pos[k + 2], v);
               lo[0] = Math.min(lo[0], v.x);
               lo[1] = Math.min(lo[1], v.y);
               lo[2] = Math.min(lo[2], v.z);
               hi[0] = Math.max(hi[0], v.x);
               hi[1] = Math.max(hi[1], v.y);
               hi[2] = Math.max(hi[2], v.z);
            }
         }

         if (lo[0] > hi[0]) {
            return new float[]{0.0F, 0.0F, 0.0F, 1.0F, 0.0F};
         } else {
            int longest = 0;

            for (int k = 1; k < 3; k++) {
               if (hi[k] - lo[k] > hi[longest] - lo[longest]) {
                  longest = k;
               }
            }

            this.previewBounds = new float[]{
               (lo[0] + hi[0]) * 0.5F, (lo[1] + hi[1]) * 0.5F, (lo[2] + hi[2]) * 0.5F, Math.max(0.001F, hi[longest] - lo[longest]), longest
            };
            return this.previewBounds;
         }
      }
   }

   private void collect(List<PackKnife.Piece> pieces, List<Matrix4f> detailFrames, List<float[]> detailPos, PackKnife.Hands hands) {
      for (PackGeo.Bone b : this.geo.bones.values()) {
         b.reset();
      }

      if (this.twoForms) {
         PackGeo.Bone hide = this.geo.bone(this.angel ? "devil" : "angel");
         hide.sx = hide.sy = hide.sz = 0.0F;
      }

      MatrixStack pose = new MatrixStack();

      for (PackGeo.Bone r : this.knifeRoots()) {
         this.collectWalk(r, pose, pieces, detailFrames, detailPos, hands);
      }
   }

   private void collectWalk(
      PackGeo.Bone bone, MatrixStack pose, List<PackKnife.Piece> pieces, List<Matrix4f> detailFrames, List<float[]> detailPos, PackKnife.Hands hands
   ) {
      pose.push();
      bone.transform(pose);
      boolean detailed = hands.detail != null && this.knifeTree != null && this.knifeTree.contains(bone);
      if (bone.quadCount > 0 && !detailed) {
         pieces.add(new PackKnife.Piece(pose.peek().copy(), bone));
      }

      if (detailed) {
         for (PackDetail.Part part : hands.detail.parts(bone.name)) {
            detailFrames.add(new Matrix4f(pose.peek().getPositionMatrix()).mul(part.frame()));
            detailPos.add(part.mesh().positions());
         }
      }

      for (PackGeo.Bone child : bone.children) {
         if (!isHand(child)) {
            this.collectWalk(child, pose, pieces, detailFrames, detailPos, hands);
         }
      }

      pose.pop();
   }

   void ensureMask() {
      if (!this.maskDone) {
         this.maskDone = true;
         byte[] mask = this.partMask();
         PackFinish.partMask(this.dir + "/" + this.key, mask, this.gripRects);
      }
   }

   void renderPreview(MatrixStack pose, VertexConsumerProvider consumers, Identifier texture, float size, float yaw, float pitch, int light) {
      PackKnife.Hands hands = new PackKnife.Hands(null, light, null, false, 1.0F);
      hands.detail = this.detailed ? this.detail() : null;
      hands.finish = this.finishLook >= 32;
      if (hands.detail != null && hands.finish) {
         CsgoKnifePattern.update(this.finishLook, this.finishSeed);
      }

      float[] bounds = this.previewBounds(hands);
      List<PackKnife.Piece> pieces = new ArrayList<>();
      new ArrayList();
      new ArrayList();
      new ArrayList();

      for (PackGeo.Bone b : this.geo.bones.values()) {
         b.reset();
      }

      MatrixStack walk = new MatrixStack();
      pose.push();
      pose.multiply(new Quaternionf().rotationX((float)Math.toRadians(pitch)));
      pose.multiply(new Quaternionf().rotationY((float)Math.toRadians(yaw)));
      int longest = (int)bounds[4];
      if (longest == 1) {
         pose.multiply(new Quaternionf().rotationZ((float) (Math.PI / 2)));
      }

      if (longest == 2) {
         pose.multiply(new Quaternionf().rotationY((float) (Math.PI / 2)));
      }

      float s = size / bounds[3];
      pose.scale(s, s, s);
      pose.translate(-bounds[0], -bounds[1], -bounds[2]);

      for (PackGeo.Bone r : this.knifeRoots()) {
         this.previewWalk(r, walk, pose.peek().getPositionMatrix(), pieces, hands);
      }

      pose.pop();
      KnifeGpu.inFront = true;
      this.emitPieces(consumers, pieces, texture, light);
   }

   private void previewWalk(PackGeo.Bone bone, MatrixStack local, Matrix4f view, List<PackKnife.Piece> pieces, PackKnife.Hands hands) {
      local.push();
      bone.transform(local);
      boolean detailed = hands.detail != null && this.knifeTree != null && this.knifeTree.contains(bone);
      Matrix4f m = new Matrix4f(view).mul(local.peek().getPositionMatrix());
      if (bone.quadCount > 0 && !detailed) {
         Entry e = local.peek().copy();
         e.getPositionMatrix().set(m);
         pieces.add(new PackKnife.Piece(e, bone));
      }

      if (detailed) {
         for (PackDetail.Part part : hands.detail.parts(bone.name)) {
            KnifeGpu.queue(
               new KnifeGpu.Draw(
                  part.mesh().mesh,
                  new Matrix4f(m).mul(part.frame()),
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  this.accentColour(),
                  false,
                  hands.finish,
                  hands.light,
                  this.handleColor(),
                  this.themedGrip(),
                  this.gripStyle()
               )
            );
         }
      }

      for (PackGeo.Bone child : bone.children) {
         if (!isHand(child)) {
            this.previewWalk(child, local, view, pieces, hands);
         }
      }

      local.pop();
   }

   private int accentColour() {
      int c = CsgoKnifeMesh.designColour(this.finishLook);
      return c != -1 ? c : ThemeColor.getHudColor();
   }

   boolean themedGrip() {
      return themedGrip(this.key);
   }

   int gripStyle() {
      String var1 = this.key;

      return switch (var1) {
         case "talon" -> 1;
         case "skeleton" -> 5;
         case "m9" -> 3;
         case "tactical" -> 4;
         default -> 0;
      };
   }

   int handleColor() {
      return "skeleton".equals(this.key) ? -7564388 : this.gripColor;
   }

   static boolean themedGrip(String key) {
      return "butterfly".equals(key);
   }

   PackDetail detail() {
      if (!this.detailTried) {
         this.detailTried = true;
         this.detail = this.dir.equals("cs2") ? PackDetail.of(this.key) : null;
         this.knifeTree = new HashSet<>();

         for (String holder : new String[]{"knife_and_right", "knife_and_left"}) {
            PackGeo.Bone h = this.geo.bone(holder);
            if (h != null) {
               ArrayDeque<PackGeo.Bone> todo = new ArrayDeque<>();

               for (PackGeo.Bone c : h.children) {
                  if (!isHand(c)) {
                     todo.add(c);
                  }
               }

               while (!todo.isEmpty()) {
                  PackGeo.Bone b = todo.poll();
                  this.knifeTree.add(b);
                  todo.addAll(b.children);
               }
            }
         }
      }

      return this.detail;
   }

   boolean hasDetail() {
      return this.dir.equals("cs2") && PackDetail.has(this.key);
   }

   void renderHeld(MatrixStack pose, OrderedRenderCommandQueue queue, int light, boolean leftHand, Identifier texture) {
      for (PackGeo.Bone b : this.geo.bones.values()) {
         b.reset();
      }

      if (this.twoForms) {
         PackGeo.Bone hide = this.geo.bone(this.angel ? "devil" : "angel");
         hide.sx = hide.sy = hide.sz = 0.0F;
      }

      pose.push();
      float[] t = this.thirdPerson[leftHand ? 1 : 0];
      pose.translate(t[0] / 16.0F, t[1] / 16.0F, t[2] / 16.0F);
      pose.multiply(new Quaternionf().rotationXYZ((float)Math.toRadians(t[3]), (float)Math.toRadians(t[4]), (float)Math.toRadians(t[5])));
      pose.scale(t[6], t[7], t[8]);
      pose.translate(-0.5F, -0.5F, -0.5F);
      pose.translate(0.5F, 1.5F, 0.5F);
      pose.multiply(new Quaternionf().rotationZ((float) Math.PI));
      List<PackKnife.Piece> pieces = new ArrayList<>();

      for (PackGeo.Bone r : this.drawRoots) {
         this.walk(r, pose, pieces, null);
      }

      pose.pop();
      RenderLayer layer = RenderLayers.entityCutoutNoCull(texture);
      queue.submitCustom(new MatrixStack(), layer, (entry, out) -> {
         for (PackKnife.Piece p : pieces) {
            p.bone.emit(p.entry, out, -1, OverlayTexture.DEFAULT_UV, light);
         }
      });
   }

   private void walk(PackGeo.Bone bone, MatrixStack pose, List<PackKnife.Piece> pieces, PackKnife.Hands hands) {
      int sideWas = hands == null ? 0 : hands.side;
      if (hands != null && bone.name != null && bone.name.startsWith("knife_and_left")) {
         hands.side = 1;
      }

      this.walkBone(bone, pose, pieces, hands);
      if (hands != null) {
         hands.side = sideWas;
      }
   }

   private void walkBone(PackGeo.Bone bone, MatrixStack pose, List<PackKnife.Piece> pieces, PackKnife.Hands hands) {
      pose.push();
      if (hands != null && hands.fist != null && Math.abs(hands.knifeSize - 1.0F) > 0.001F && this.knifeBones.contains(bone)) {
         Matrix4f m = pose.peek().getPositionMatrix();
         Vector3f f = hands.fist;
         new Matrix4f().translation(f).scale(hands.knifeSize).translate(-f.x, -f.y, -f.z).mul(m, m);
      }

      bone.transform(pose);
      if (hands != null && "m9".equals(this.key)) {
         this.applyToss(bone, pose);
      }

      boolean right = bone == this.rightHandPos;
      boolean left = bone == this.leftHandPos;
      if (!right && !left) {
         boolean detailed = hands != null && hands.detail != null && this.knifeTree.contains(bone);
         if (bone.quadCount > 0 && !detailed) {
            pieces.add(new PackKnife.Piece(pose.peek().copy(), bone));
         }

         if (hands != null && hands.smoke != null && this.knifeTree != null && this.knifeTree.contains(bone)) {
            List<Vector3f> into = hands.side == 1 ? hands.smokeLeft : hands.smoke;
            if (detailed) {
               for (PackDetail.Part part : hands.detail.parts(bone.name)) {
                  Matrix4f pm = new Matrix4f(pose.peek().getPositionMatrix()).mul(part.frame());

                  for (Vector3f s : smokePoints(part)) {
                     into.add(pm.transformPosition(s, new Vector3f()));
                  }

                  Vector3f[] ends = bladeEnds(part);
                  if (ends != null) {
                     if (hands.bladeEnds == null) {
                        hands.bladeEnds = new ArrayList<>();
                     }

                     for (Vector3f e : ends) {
                        hands.bladeEnds.add(pm.transformPosition(e, new Vector3f()));
                     }
                  }
               }
            } else if (bone.quadCount > 0) {
               Matrix4f bm = pose.peek().getPositionMatrix();
               boolean anyBlade = false;
               if (bone.part != null) {
                  for (int q = 0; q < bone.quadCount && q < bone.part.length; q++) {
                     if (bone.part[q] == 1) {
                        anyBlade = true;

                        for (int k = 0; k < 4; k++) {
                           int at = q * 23 + k * 5;
                           into.add(bm.transformPosition(bone.quads[at] / 16.0F, bone.quads[at + 1] / 16.0F, bone.quads[at + 2] / 16.0F, new Vector3f()));
                        }
                     }
                  }
               }

               if (!anyBlade && bone.part == null) {
                  int[] picks = new int[]{0, bone.quadCount / 2, bone.quadCount - 1};

                  for (int qx : picks) {
                     int at = qx * 23;
                     into.add(bm.transformPosition(bone.quads[at] / 16.0F, bone.quads[at + 1] / 16.0F, bone.quads[at + 2] / 16.0F, new Vector3f()));
                  }
               }
            }
         }

         if (detailed) {
            for (PackDetail.Part part : hands.detail.parts(bone.name)) {
               Matrix4f m = new Matrix4f(pose.peek().getPositionMatrix()).mul(part.frame());
               KnifeGpu.queue(
                  new KnifeGpu.Draw(
                     part.mesh().mesh,
                     m,
                     0.0F,
                     0.0F,
                     0.0F,
                     0.0F,
                     this.accentColour(),
                     false,
                     hands.finish,
                     hands.light,
                     this.handleColor(),
                     this.themedGrip(),
                     this.gripStyle()
                  )
               );
            }
         }

         for (PackGeo.Bone child : bone.children) {
            if (isHand(child)) {
               this.walk(child, pose, pieces, hands);
            }
         }

         for (PackGeo.Bone childx : bone.children) {
            if (!isHand(childx)) {
               this.walk(childx, pose, pieces, hands);
            }
         }
      } else if (hands != null) {
         this.arm(pose, hands, right);
      }

      pose.pop();
   }

   private static Vector3f[] orient(List<Vector3f> ends, Vector3f fist) {
      if (ends != null && ends.size() >= 2 && fist != null) {
         Vector3f near = null;
         Vector3f far = null;
         float dn = Float.MAX_VALUE;
         float df = -1.0F;

         for (Vector3f e : ends) {
            float d = e.distanceSquared(fist);
            if (d < dn) {
               dn = d;
               near = e;
            }

            if (d > df) {
               df = d;
               far = e;
            }
         }

         return near != null && far != null && near != far ? new Vector3f[]{near, far} : null;
      } else {
         return null;
      }
   }

   private static Vector3f[] bladeEnds(PackDetail.Part part) {
      Vector3f[] got = BLADE_ENDS.computeIfAbsent(part, p -> {
         float[] pos = p.mesh().positions();
         boolean[] blade = p.mesh().bladeFlags();
         if (pos != null && blade != null) {
            int n = Math.min(pos.length / 3, blade.length);
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;
            int count = 0;

            for (int i = 0; i < n; i++) {
               if (blade[i]) {
                  lo = Math.min(lo, pos[i * 3]);
                  hi = Math.max(hi, pos[i * 3]);
                  count++;
               }
            }

            if (count >= 3 && !(hi - lo < 1.0E-4F)) {
               float plo = Float.MAX_VALUE;
               float phi = -Float.MAX_VALUE;

               for (int ix = 0; ix < n; ix++) {
                  plo = Math.min(plo, pos[ix * 3]);
                  phi = Math.max(phi, pos[ix * 3]);
               }

               int bins = 24;
               int[] all = new int[bins];
               int[] bl = new int[bins];

               for (int ix = 0; ix < n; ix++) {
                  int k = Math.min(bins - 1, (int)((pos[ix * 3] - plo) / Math.max(1.0E-5F, phi - plo) * bins));
                  all[k]++;
                  if (blade[ix]) {
                     bl[k]++;
                  }
               }

               int bestFrom = -1;
               int bestTo = -1;
               int from = -1;

               for (int k = 0; k <= bins; k++) {
                  boolean on = k < bins && all[k] > 0 && bl[k] * 2 >= all[k];
                  boolean empty = k < bins && all[k] == 0 && from >= 0;
                  if (!on && !empty) {
                     if (from >= 0) {
                        if (k - from > bestTo - bestFrom) {
                           bestFrom = from;
                           bestTo = k;
                        }

                        from = -1;
                     }
                  } else if (from < 0) {
                     from = k;
                  }
               }

               if (bestFrom >= 0) {
                  float cut0 = plo + (phi - plo) * bestFrom / bins;
                  float cut1 = plo + (phi - plo) * bestTo / bins;
                  float nlo = Float.MAX_VALUE;
                  float nhi = -Float.MAX_VALUE;

                  for (int ixx = 0; ixx < n; ixx++) {
                     if (blade[ixx] && pos[ixx * 3] >= cut0 && pos[ixx * 3] <= cut1) {
                        nlo = Math.min(nlo, pos[ixx * 3]);
                        nhi = Math.max(nhi, pos[ixx * 3]);
                     }
                  }

                  if (nhi - nlo > 1.0E-4F) {
                     lo = nlo;
                     hi = nhi;
                  }
               }

               float band = (hi - lo) * 0.06F;
               Vector3f a = new Vector3f();
               Vector3f b = new Vector3f();
               int na = 0;
               int nb = 0;

               for (int ixxx = 0; ixxx < n; ixxx++) {
                  if (blade[ixxx]) {
                     float x = pos[ixxx * 3];
                     if (!(x < lo - 1.0E-5F) && !(x > hi + 1.0E-5F)) {
                        if (x <= lo + band) {
                           a.add(x, pos[ixxx * 3 + 1], pos[ixxx * 3 + 2]);
                           na++;
                        }

                        if (x >= hi - band) {
                           b.add(x, pos[ixxx * 3 + 1], pos[ixxx * 3 + 2]);
                           nb++;
                        }
                     }
                  }
               }

               if (na != 0 && nb != 0) {
                  a.div(na);
                  b.div(nb);
                  a.x = lo;
                  b.x = hi;
                  return new Vector3f[]{a, b};
               } else {
                  return NO_BLADE;
               }
            } else {
               return NO_BLADE;
            }
         } else {
            return NO_BLADE;
         }
      });
      return got.length == 0 ? null : got;
   }

   private static Vector3f[] smokePoints(PackDetail.Part part) {
      return SMOKE_POINTS.computeIfAbsent(part, p -> {
         float[] pos = p.mesh().positions();
         int n = pos.length / 9;
         if (n == 0) {
            return new Vector3f[0];
         } else {
            float[] lo = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
            float[] hi = new float[]{-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

            for (int i = 0; i < n; i++) {
               for (int k = 0; k < 3; k++) {
                  lo[k] = Math.min(lo[k], pos[i * 9 + k]);
                  hi[k] = Math.max(hi[k], pos[i * 9 + k]);
               }
            }

            int ax = 0;

            for (int k = 1; k < 3; k++) {
               if (hi[k] - lo[k] > hi[ax] - lo[ax]) {
                  ax = k;
               }
            }

            Vector3f[] out = new Vector3f[6];

            for (int s = 0; s < 6; s++) {
               float want = lo[ax] + (hi[ax] - lo[ax]) * (s + 0.5F) / 6.0F;
               int best = 0;
               float bd = Float.MAX_VALUE;

               for (int i = 0; i < n; i++) {
                  float d = Math.abs(pos[i * 9 + ax] - want);
                  if (d < bd) {
                     bd = d;
                     best = i;
                  }
               }

               out[s] = new Vector3f(pos[best * 9], pos[best * 9 + 1], pos[best * 9 + 2]);
            }

            return out;
         }
      });
   }

   private void startToss(float speed) {
      this.main.runner = null;
      this.main.transition = null;
      this.inspecting = null;
      this.tossT = 0.0F;
      this.tossW = 1.0F;
      this.tossLive = true;
      this.tossSpeed = Math.max(0.1F, speed);
   }

   private void interruptToss() {
      if (this.tossT >= 0.0F) {
         this.tossLive = false;
      }
   }

   private void updateToss(float dt) {
      if (!(this.tossT < 0.0F)) {
         if (this.tossLive) {
            this.tossT = this.tossT + dt * this.tossSpeed;
            if (this.tossT >= 2.75F) {
               this.tossT = -1.0F;
               this.tossW = 0.0F;
               this.tossLive = false;
            }
         } else {
            this.tossW -= dt / 0.15F;
            if (this.tossW <= 0.0F) {
               this.tossT = -1.0F;
               this.tossW = 0.0F;
            }
         }
      }
   }

   private static float seg(float t, float a, float b) {
      return Math.max(0.0F, Math.min(1.0F, (t - a) / (b - a)));
   }

   private static float easeIO(float x) {
      return x < 0.5F ? 4.0F * x * x * x : 1.0F - (float)Math.pow(-2.0F * x + 2.0F, 3.0) / 2.0F;
   }

   private static float easeSine(float x) {
      return (float)(-(Math.cos(Math.PI * x) - 1.0) / 2.0);
   }

   private static float[] tossPose(float t) {
      float hx = 0.0F;
      float hy = 0.0F;
      float hz = 0.0F;
      float roll = 0.0F;
      float turn = 0.0F;
      float tilt = 0.0F;
      roll += 16.0F * easeSine(seg(t, 0.0F, 0.24F)) - 28.0F * easeIO(seg(t, 0.22F, 0.34F)) + 12.0F * easeSine(seg(t, 0.4F, 0.98F));
      hy += -0.022F * easeSine(seg(t, 0.0F, 0.24F)) + 0.08F * easeIO(seg(t, 0.22F, 0.34F)) - 0.058F * easeSine(seg(t, 0.38F, 0.98F));
      float s = seg(t, 0.3F, 0.98F);
      boolean air = t > 0.3F && t < 0.98F;
      float ky = air ? 2.0F * s * (1.0F - s) : 0.0F;
      float spin = air ? -720.0F * s : 0.0F;
      float tumble = air ? 6.0F * (float)Math.sin(Math.PI * s) : 0.0F;
      float airRoll = air ? 360.0F * s : 0.0F;
      hy += 0.02F * easeSine(seg(t, 0.72F, 0.98F)) * (1.0F - seg(t, 0.98F, 1.3F));
      float c = seg(t, 0.98F, 1.4F);
      float absorb = (float)(Math.sin(Math.PI * c) * Math.exp(-2.5 * c));
      hy -= 0.04F * absorb;
      roll += 6.0F * absorb;
      tilt += 4.0F * absorb;
      float follow = (float)(Math.sin((Math.PI * 3.0 / 2.0) * c) * Math.exp(-4.0 * c)) * (t >= 0.98F ? 1.0F : 0.0F);
      spin -= 22.0F * follow;
      ky -= 0.012F * absorb;
      float r = easeSine(seg(t, 1.18F, 1.6F)) - easeSine(seg(t, 2.2F, 2.72F));
      turn += 42.0F * r;
      roll -= 8.0F * r;
      tilt += 6.0F * r;
      hx -= 0.1F * r;
      hy += 0.06F * r;
      hz += 0.05F * r;
      float hold = seg(t, 1.55F, 2.25F);
      hy += 0.005F * (float)Math.sin(hold * Math.PI * 2.0) * r;
      float barrel = airRoll + 360.0F * easeSine(seg(t, 1.65F, 2.15F));
      return new float[]{hx, hy, hz, roll, turn, tilt, 0.0F, ky, 0.0F, spin, tumble, barrel};
   }

   private void applyToss(PackGeo.Bone bone, MatrixStack pose) {
      boolean hand = "knife_and_right".equals(bone.name);
      boolean knife = "m9".equals(bone.name);
      if (hand || knife) {
         Matrix4f m = pose.peek().getPositionMatrix();
         if (knife) {
            Vector3f grip = m.transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());
            if (this.tossT < 0.0F || this.tossW <= 0.0F) {
               this.tossGrip = grip;
               return;
            }
         }

         if (!(this.tossT < 0.0F) && !(this.tossW <= 0.0F)) {
            float w = this.tossW * this.tossW * (3.0F - 2.0F * this.tossW);
            float[] p = tossPose(this.tossT);
            float rad = (float) (Math.PI / 180.0);
            if (hand) {
               PackGeo.Bone k = this.geo.bone("m9");
               if (k == null) {
                  return;
               }

               Vector3f c = m.transformPosition(k.ox + k.x / 16.0F, k.oy + k.y / 16.0F, k.oz + k.z / 16.0F, new Vector3f());
               Quaternionf q = new Quaternionf().rotateZ(p[3] * rad).rotateY(p[4] * rad).rotateX(p[5] * rad);
               q = new Quaternionf().slerp(q, w);
               Matrix4f v = new Matrix4f().translation(c.x + p[0] * w, c.y + p[1] * w, c.z + p[2] * w).rotate(q).translate(-c.x, -c.y, -c.z);
               m.mulLocal(v);
               pose.peek().getNormalMatrix().set(new Matrix3f().rotation(q).mul(pose.peek().getNormalMatrix()));
            } else {
               Vector3f c = m.transformPosition(0.0F, 0.0F, -0.18F, new Vector3f());
               Quaternionf q = new Quaternionf().rotateZ(p[9] * rad).rotateX(p[10] * rad);
               q = new Quaternionf().slerp(q, w);
               Matrix4f v = new Matrix4f().translation(c.x + p[6] * w, c.y + p[7] * w, c.z + p[8] * w).rotate(q).translate(-c.x, -c.y, -c.z);
               m.mulLocal(v);
               pose.peek().getNormalMatrix().set(new Matrix3f().rotation(q).mul(pose.peek().getNormalMatrix()));
               if (p[11] != 0.0F) {
                  pose.translate(0.0F, 0.0F, -0.18F);
                  pose.multiply(new Quaternionf().rotationZ(p[11] * rad * w));
                  pose.translate(0.0F, 0.0F, 0.18F);
               }
            }
         }
      }
   }

   private static boolean isHand(PackGeo.Bone b) {
      return "righthand".equals(b.name) || "lefthand".equals(b.name);
   }

   private void arm(MatrixStack pose, PackKnife.Hands hands, boolean right) {
      pose.push();
      pose.multiply(new Quaternionf().rotationZ((float) Math.PI));
      Matrix4f m = new Matrix4f(pose.peek().getPositionMatrix());
      float s = right ? 1.0F : -1.0F;
      m.translate(-5.0F * s / 16.0F, 0.125F, 0.0F).rotateZ(0.1F * s);
      Vector3f fist = m.transformPosition(-1.0F * s / 16.0F, 0.5F, 0.0F, new Vector3f());
      if (right) {
         hands.fist = fist;
      } else {
         hands.leftFist = fist;
      }

      if (!right) {
         testLeftFist.set(fist.x, fist.y, hands.showLeft ? fist.z : Float.NaN);
      }

      if (!right && hands.showLeft && fist.z < -0.05F) {
         float aspect = (float)MinecraftClient.getInstance().getWindow().getFramebufferWidth() / Math.max(1, MinecraftClient.getInstance().getWindow().getFramebufferHeight());
         float reach = 0.25F / -fist.z;
         hands.leftVisible = Math.abs(fist.x / -fist.z) < 0.7F * aspect + reach && Math.abs(fist.y / -fist.z) < 0.7F + reach;
      }

      if (!right) {
         hands.leftArmPose = new Matrix4f(pose.peek().getPositionMatrix());
      }

      if (hands.arm != null && (right || hands.showLeft)) {
         PlayerEntityRenderer<AbstractClientPlayerEntity> renderer = hands.arm.renderer();
         if (hands.leftHanded) {
            pose.scale(-1.0F, 1.0F, 1.0F);
            if (right) {
               renderer.renderLeftArm(pose, hands.queue, hands.light, hands.arm.texture(), hands.arm.leftSleeve());
            } else {
               renderer.renderRightArm(pose, hands.queue, hands.light, hands.arm.texture(), hands.arm.rightSleeve());
            }
         } else if (right) {
            renderer.renderRightArm(pose, hands.queue, hands.light, hands.arm.texture(), hands.arm.rightSleeve());
         } else {
            renderer.renderLeftArm(pose, hands.queue, hands.light, hands.arm.texture(), hands.arm.leftSleeve());
         }
      }

      pose.pop();
   }

   private boolean holdsOffhand() {
      MinecraftClient mc = MinecraftClient.getInstance();
      return mc.player != null && !this.twoKnives() && !mc.player.getOffHandStack().isEmpty();
   }

   private static Matrix4f fistFrame(Matrix4f armPose, boolean leftHanded) {
      float g = leftHanded ? -1.0F : 1.0F;
      Matrix4f m = new Matrix4f(armPose);
      if (leftHanded) {
         m.scale(-1.0F, 1.0F, 1.0F);
      }

      return m.translate(5.0F * g / 16.0F, 0.125F, 0.0F)
         .rotateZ(-0.1F * g)
         .rotateX((float)Math.toRadians(-90.0))
         .rotateY((float) Math.PI)
         .translate(-g / 16.0F, 0.125F, -0.625F)
         .scale(0.75F);
   }

   private void drawOffhand(Entry base, PackKnife.Hands hands, OrderedRenderCommandQueue queue, int light) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && this.holdsOffhand()) {
         long now = System.nanoTime();
         float dt = this.leftAt == 0L ? 0.0F : Math.min(0.1F, (float)(now - this.leftAt) / 1.0E9F);
         this.leftAt = now;
         ItemStack stack = mc.player.getOffHandStack();
         boolean lh = hands.leftHanded;
         int seed = mc.player.getId() + 77;
         MatrixStack vs = new MatrixStack();
         Matrix4f start = this.vanillaHand != null ? this.vanillaHand : base.getPositionMatrix();
         vs.peek().getPositionMatrix().set(start);
         vs.peek().getNormalMatrix().set(start.normal(new Matrix3f()));
         vs.push();
         Arm offArm = mc.player.getMainArm().getOpposite();
         new RenderItemEvent(vs, Hand.OFF_HAND, offArm).hook();
         Matrix4f rest = new Matrix4f(vs.peek().getPositionMatrix())
            .translate(lh ? 0.56F : -0.56F, -0.52F, -0.72F)
            .mul(displayOf(mc, stack, lh ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND, seed));
         Matrix4f arm = hands.leftArmPose;
         boolean inView = false;
         if (hands.showLeft && arm != null) {
            Vector3f fist = fistPoint(arm, lh);
            float aspect = (float)mc.getWindow().getFramebufferWidth() / Math.max(1, mc.getWindow().getFramebufferHeight());
            float d = -fist.z;
            inView = d > 0.2F && Math.abs(fist.x / d) < 0.55F * aspect && Math.abs(fist.y / d) < 0.5F;
         }

         this.offBlend = this.offBlend + ((inView ? 1.0F : 0.0F) - this.offBlend) * (1.0F - (float)Math.exp(-dt * (inView ? 10.0F : 12.0F)));
         Matrix4f m = rest;
         float w = this.offBlend * this.offBlend * (3.0F - 2.0F * this.offBlend);
         if (w > 0.001F && arm != null) {
            Matrix4f inFist = fistFrame(arm, lh).mul(displayOf(mc, stack, lh ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, seed));
            m = blend(rest, inFist, w);
         }

         mc.getItemModelManager().clearAndUpdate(OFF_DRAW, stack, ItemDisplayContext.NONE, mc.world, mc.player, seed);
         MatrixStack ms = new MatrixStack();
         ms.peek().getPositionMatrix().set(m);
         ms.peek().getNormalMatrix().set(m.normal(new Matrix3f()));
         OFF_DRAW.render(ms, queue, light, OverlayTexture.DEFAULT_UV, 0);
      }
   }

   private static Vector3f fistPoint(Matrix4f armPose, boolean leftHanded) {
      float g = leftHanded ? -1.0F : 1.0F;
      return new Matrix4f(armPose).translate(5.0F * g / 16.0F, 0.125F, 0.0F).rotateZ(-0.1F * g).transformPosition(g / 16.0F, 0.5625F, 0.0F, new Vector3f());
   }

   private static Matrix4f displayOf(MinecraftClient mc, ItemStack stack, ItemDisplayContext context, int seed) {
      mc.getItemModelManager().clearAndUpdate(OFF_PROBE, stack, context, mc.world, mc.player, seed);
      CsgoKnifeItemRenderStateAccessor state = (CsgoKnifeItemRenderStateAccessor)OFF_PROBE;
      Entry e = new Entry();
      if (state.goobaa$csgoKnifeLayerCount() > 0) {
         Transformation t = ((CsgoKnifeItemLayerAccessor)state.goobaa$csgoKnifeLayers()[0]).goobaa$csgoKnifeTransform();
         if (t != null) {
            t.apply(context.isLeftHand(), e);
         }
      }

      return new Matrix4f(e.getPositionMatrix());
   }

   private static Matrix4f blend(Matrix4f a, Matrix4f b, float t) {
      if (a.determinant() * b.determinant() < 0.0F) {
         return new Matrix4f(t < 0.5F ? a : b);
      } else {
         Vector3f ta = a.getTranslation(new Vector3f());
         Vector3f tb = b.getTranslation(new Vector3f());
         Vector3f sa = a.getScale(new Vector3f());
         Vector3f sb = b.getScale(new Vector3f());
         Quaternionf qa = a.getUnnormalizedRotation(new Quaternionf()).normalize();
         Quaternionf qb = b.getUnnormalizedRotation(new Quaternionf()).normalize();
         Vector3f tr = ta.lerp(tb, t);
         Vector3f sc = sa.lerp(sb, t);
         Quaternionf q = qa.slerp(qb, t);
         if (a.determinant() < 0.0F) {
            sc.x = -sc.x;
         }

         return new Matrix4f().translationRotateScale(tr, q, sc);
      }
   }

   static {
      String[] cs2 = new String[]{"butterfly", "talon", "skeleton", "m9", "tactical", "push"};

      for (int i = 0; i < cs2.length; i++) {
         KNIVES.put(CS2_NAMES[i], "cs2/" + cs2[i]);
      }

      String[] df = new String[]{"silencefd"};

      for (int i = 0; i < df.length; i++) {
         KNIVES.put(DF_NAMES[i], "df/" + df[i]);
      }

      RUN_DONOR = new HashMap<>();
      RUN_DONOR.put("talon", "shadowkiller");
      RUNS = new HashMap<>();
      LOADED = new HashMap<>();
      FAILED = new HashSet<>();
      SHIPPED_DONORS = new HashMap<>();
      lastX = Double.NaN;
      JUMP = new PackKnife.JumpSway();
      SMOKE_POINTS = new IdentityHashMap<>();
      BLADE_ENDS = new IdentityHashMap<>();
      NO_BLADE = new Vector3f[0];
      testOff = "";
      testLeftFist = new Vector3f();
      OFF_DRAW = new ItemRenderState();
      OFF_PROBE = new ItemRenderState();
   }

   private static final class Hands {
      final OrderedRenderCommandQueue queue;
      final int light;
      final CsgoKnifeArm.Arm arm;
      final boolean leftHanded;
      final float knifeSize;
      Vector3f fist;
      boolean showLeft = true;
      boolean leftVisible;
      List<Vector3f> smoke;
      List<Vector3f> bladeEnds;
      List<Vector3f> smokeLeft;
      Vector3f leftFist;
      int side;
      Matrix4f fistFrame;
      Matrix4f leftArmPose;
      PackDetail detail;
      boolean finish;

      Hands(OrderedRenderCommandQueue queue, int light, CsgoKnifeArm.Arm arm, boolean leftHanded, float knifeSize) {
         this.queue = queue;
         this.light = light;
         this.arm = arm;
         this.leftHanded = leftHanded;
         this.knifeSize = knifeSize;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class JumpSway {
      private static final float K1 = 1.136821F;
      private static final float K2 = 0.32309052F;
      private static final float K3 = 0.36946684F;
      private float progress;
      private boolean lastOnGround;
      private long lastMillis = -1L;
      private float py;
      private float pyd;
      private float px;
      private double carry;

      float update() {
         long now = System.currentTimeMillis();
         if (this.lastMillis < 0L) {
            this.lastMillis = now;
         }

         long elapsed = Math.min(200L, now - this.lastMillis);
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         if (player != null) {
            float vy = (float)player.getVelocity().y;
            if (player.isOnGround()) {
               if (!this.lastOnGround) {
                  this.progress = Math.min(1.0F, vy / -0.1F);
                  this.lastOnGround = true;
               } else {
                  this.progress = Math.max(0.0F, this.progress - (float)elapsed / 150.0F);
               }
            } else if (this.lastOnGround) {
               this.progress = Math.min(1.0F, vy / 0.42F);
               this.lastOnGround = false;
            } else {
               this.progress = Math.max(0.0F, this.progress - (float)elapsed / 300.0F);
            }
         }

         this.lastMillis = now;
         float target = -2.0F * this.progress;
         this.carry += elapsed / 6.0;
         int steps = (int)Math.min(40.0, this.carry);
         this.carry -= steps;

         for (int i = 0; i < steps; i++) {
            float t = 0.05F;
            float xd = (target - this.px) / t;
            float y = this.py + t * this.pyd;
            this.pyd = this.pyd + t * (this.px + 0.36946684F * xd - this.py - 1.136821F * this.pyd) / 0.32309052F;
            this.px = target;
            this.py = y;
         }

         if (Float.isNaN(this.py) || Float.isNaN(this.pyd)) {
            this.py = this.pyd = 0.0F;
         }

         return this.py + 0.05F * this.pyd;
      }
   }

   private record Piece(Entry entry, PackGeo.Bone bone) {
   }

   @Environment(EnvType.CLIENT)
   static final class Runner {
      final PackAnim anim;
      final int play;
      final float speed;
      float progress;
      boolean stopped;
      float heard = -1.0F;

      Runner(PackAnim anim, int play, float speed) {
         this.anim = anim;
         this.play = play;
         this.speed = speed;
      }

      float advance(float dt) {
         float before = this.progress;
         if (this.stopped) {
            return before;
         } else {
            this.progress = this.progress + dt * this.speed;
            if (this.progress > this.anim.length) {
               if (this.play == 0) {
                  this.progress = this.anim.length <= 0.0F ? 0.0F : this.progress % this.anim.length;
               } else if (this.play == 1) {
                  this.progress = this.anim.length;
               } else {
                  this.progress = this.anim.length;
                  this.stopped = true;
               }
            }

            return before;
         }
      }

      boolean holding() {
         return this.play == 1 && this.progress >= this.anim.length;
      }
   }

   @Environment(EnvType.CLIENT)
   static final class Slot {
      PackKnife.Runner runner;
      PackKnife.Transition transition;
   }

   @Environment(EnvType.CLIENT)
   static final class Transition {
      final PackKnife.Runner to;
      final float duration;
      float elapsed;
      final Map<String, float[]> from = new LinkedHashMap<>();
      final Map<String, float[]> recover = new LinkedHashMap<>();

      Transition(PackKnife.Runner to, float duration) {
         this.to = to;
         this.duration = duration;
      }
   }

   record Trick(String anim, float from, float to) {
   }
}
