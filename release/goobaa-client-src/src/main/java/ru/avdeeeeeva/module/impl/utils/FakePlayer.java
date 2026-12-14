package ru.avdeeeeeva.module.impl.utils;

import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.mob.ZombieHorseEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.mob.CaveSpiderEntity;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.EndermiteEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.PhantomEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.SilverfishEntity;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.Registry;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZoglinEntity;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket.Handler;
import ru.avdeeeeeva.manager.event_impl.EventPacket;
import ru.avdeeeeeva.manager.event_impl.EventRender3D;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.ColorSetting;
import ru.avdeeeeeva.module.api.settings.impl.ModeSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.module.api.settings.impl.StringSetting;
import ru.avdeeeeeva.module.impl.render.TotemGhost;
import ru.avdeeeeeva.utils.colors.ColorUtil;
import ru.avdeeeeeva.utils.other.Instance;

@ModuleInfo(
   name = "Fake Player",
   desc = "Spawns a local fake player for combat and visual-effect testing",
   category = Category.OTHER,
   subcategory = Subcategory.CLIENT
)
@Environment(EnvType.CLIENT)
public class FakePlayer extends Module {
   private static final long SKIN_RETRY_MS = 5000L;
   public static OtherClientPlayerEntity fakePlayer;
   public final StringSetting name = new StringSetting(this, "Name", "GOOBAA_NPC");
   public final ModeSetting rank = new ModeSetting(this, "Rank", "None", "None", "Staff", "Developer", "Media");
   public final BooleanSetting knockback = new BooleanSetting(this, "Knockback", true);
   public final ModeSetting knockbackMode = new ModeSetting(this, "Knockback Mode", "Vanilla", "1.8", "Custom").setVisible(() -> this.knockback.getValue());
   public final SliderSetting knockbackStrength = new SliderSetting(this, "Knockback Strength", 1.0F, 0.1F, 3.0F, 0.1F)
      .setVisible(() -> this.knockback.getValue() && this.knockbackMode.is("Custom"));
   public final ModeSetting armor = new ModeSetting(this, "Armor", "Netherite", "Diamond", "Iron", "Gold", "Chainmail", "Leather", "None");
   public final BooleanSetting armorGlint = new BooleanSetting(this, "Enchant Glint", true).setVisible(() -> !this.armor.is("None"));
   public final ModeSetting skinMode = new ModeSetting(this, "Skin", "Username", "Mine", "Default");
   public final StringSetting skinName = new StringSetting(this, "Skin Username", "GoofyGoobaa")
      .setVisible(() -> this.skinMode.is("Username"))
      .onAction(this::reloadSkin);
   public final BooleanSetting totemGhost = new BooleanSetting(this, "Totem Ghost", true);
   public final ModeSetting ghostColorMode = new ModeSetting(this, "Ghost Color Mode", "Theme", "Custom").setVisible(() -> this.totemGhost.getValue());
   public final ColorSetting ghostColor = new ColorSetting(this, "Ghost Color", -16711681)
      .setVisible(() -> this.totemGhost.getValue() && this.ghostColorMode.is("Custom"));
   public final SliderSetting ghostRise = new SliderSetting(this, "Ghost Rise Height", 2.0F, 0.5F, 4.0F, 0.1F).setVisible(() -> this.totemGhost.getValue());
   public final SliderSetting ghostDuration = new SliderSetting(this, "Ghost Duration", 2.0F, 1.0F, 4.0F, 0.1F).setVisible(() -> this.totemGhost.getValue());
   private final TotemGhost ghost = new TotemGhost();
   private int fakeRegenTicks = 0;
   private long lastSoundTime = 0L;
   private String appliedArmor = "";
   private boolean knockbackActive;
   private volatile SkinTextures skin;
   private volatile String skinLoadingName = "";
   private volatile boolean skinLoading;
   private volatile long skinLastAttempt;
   private int lastKnockbackAge = -1073741824;

   public String displayName() {
      String value = this.name.getValue() == null ? "" : this.name.getValue().trim();
      if (value.isEmpty()) {
         value = "GOOBAA_NPC";
      }

      return value.length() > 16 ? value.substring(0, 16) : value;
   }

   public static boolean isFake(Object entity) {
      return fakePlayer != null && entity == fakePlayer;
   }

   public static FakePlayer getInstance() {
      return Instance.get(FakePlayer.class);
   }

   public SkinTextures skinFor(AbstractClientPlayerEntity player) {
      if (fakePlayer == null || player != fakePlayer || mc.player == null) {
         return null;
      } else if (this.skinMode.is("Mine")) {
         return mc.player.getSkin();
      } else if (this.skinMode.is("Username")) {
         if (this.skin == null) {
            this.ensureSkin();
         }

         return this.skin;
      } else {
         return null;
      }
   }

   private String requestedSkinName() {
      return this.skinName.getValue() == null ? "" : this.skinName.getValue().trim();
   }

   private void ensureSkin() {
      String requested = this.requestedSkinName();
      if (!requested.isEmpty()
         && !this.skinLoading
         && (!requested.equalsIgnoreCase(this.skinLoadingName) || System.currentTimeMillis() - this.skinLastAttempt >= 5000L)) {
         this.reloadSkin();
      }
   }

   public void reloadSkin() {
      String requested = this.requestedSkinName();
      this.skin = null;
      this.skinLoadingName = requested;
      this.skinLastAttempt = System.currentTimeMillis();
      if (!requested.isEmpty() && mc.getApiServices() != null && mc.getSkinProvider() != null) {
         this.skinLoading = true;
         CompletableFuture.<Optional<GameProfile>>supplyAsync(() -> mc.getApiServices().profileResolver().getProfileByName(requested))
            .thenCompose(
               profile -> profile
                  .map(value -> mc.getSkinProvider().fetchSkinTextures(value))
                  .orElseGet(() -> CompletableFuture.completedFuture(Optional.<SkinTextures>empty()))
            )
            .whenComplete((result, error) -> {
               if (requested.equalsIgnoreCase(this.skinLoadingName)) {
                  this.skin = error == null && result != null ? (SkinTextures)result.orElse(null) : null;
                  this.skinLoading = false;
                  this.skinLastAttempt = System.currentTimeMillis();
               }
            });
      } else {
         this.skinLoading = false;
      }
   }

   private void applyArmor() {
      String key = this.armor.getValue() + "|" + this.armorGlint.getValue();
      if (fakePlayer != null && !key.equals(this.appliedArmor)) {
         this.appliedArmor = key;
         String armorSet = this.armor.getValue();

         Item[] set = switch (armorSet) {
            case "Netherite" -> new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
            case "Diamond" -> new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
            case "Iron" -> new Item[]{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
            case "Gold" -> new Item[]{Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
            case "Chainmail" -> new Item[]{Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
            case "Leather" -> new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
            default -> null;
         };
         EquipmentSlot[] slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

         for (int i = 0; i < slots.length; i++) {
            ItemStack stack = set == null ? ItemStack.EMPTY : new ItemStack(set[i]);
            if (!stack.isEmpty() && this.armorGlint.getValue()) {
               stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            }

            fakePlayer.equipStack(slots[i], stack);
         }
      }
   }

   private int ghostColorValue() {
      return this.ghostColorMode.is("Theme") ? ColorUtil.getClientColor1(1) : this.ghostColor.getValue();
   }

   @EventHandler
   public void onRender(EventRender3D event) {
      if (mc.player != null && mc.world != null) {
         this.ghost.render(event, this.ghostColorValue(), this.ghostRise.getValue(), this.ghostDuration.getValue());
      }

      if (mc.player != null && mc.world != null && fakePlayer != null) {
         this.applyArmor();
         fakePlayer.setYaw(0.0F);
         fakePlayer.setPitch(0.0F);
         fakePlayer.setHeadYaw(0.0F);
         fakePlayer.setBodyYaw(0.0F);
         fakePlayer.setMainArm(mc.player.getMainArm());
         if (this.fakeRegenTicks > 0) {
            this.fakeRegenTicks--;
            if (this.fakeRegenTicks % 20 == 0) {
               fakePlayer.setHealth(Math.min(fakePlayer.getHealth() + 1.0F, 20.0F));
            }
         }
      }
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (mc.player != null && mc.world != null && fakePlayer != null && event.isSend()) {
         if (event.getPacket() instanceof PlayerInteractEntityC2SPacket packet && mc.crosshairTarget instanceof EntityHitResult entityHit) {
            Entity targetEntity = entityHit.getEntity();
            if (targetEntity != null && targetEntity.getId() == fakePlayer.getId()) {
               packet.handle(new Handler() {
                  public void attack() {
                     FakePlayer.this.handleAttack();
                  }

                  public void interact(Hand hand) {
                  }

                  public void interactAt(Hand hand, Vec3d pos) {
                  }
               });
            }
         }

         if (event.getPacket() instanceof ExplosionS2CPacket explosion) {
            this.handleExplosion(explosion);
         }
      }
   }

   private void handleAttack() {
      if (!(mc.player.squaredDistanceTo(fakePlayer) > 36.0)) {
         float damage = this.calculateDamage(mc.player, fakePlayer);
         long currentTime = System.currentTimeMillis();
         if (currentTime - this.lastSoundTime >= 100L) {
            boolean crit = mc.player.getVelocity().y < -0.08 && !mc.player.isOnGround() && !mc.player.isSprinting();
            mc.player.playSound(crit ? SoundEvents.ENTITY_PLAYER_ATTACK_CRIT : SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
            this.lastSoundTime = currentTime;
         }

         this.applyFakeDamage(fakePlayer, damage);
         if (this.knockback.getValue()) {
            this.applyKnockback();
         }
      }
   }

   private void applyKnockback() {
      int age = mc.player.age;
      if (age - this.lastKnockbackAge >= 10) {
         this.lastKnockbackAge = age;
         int enchant = 0;

         try {
            Registry<Enchantment> registry = mc.player.getEntityWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            enchant = registry.getEntry(Enchantments.KNOCKBACK.getValue())
               .map(entry -> EnchantmentHelper.getLevel(entry, mc.player.getMainHandStack()))
               .orElse(0);
         } catch (RuntimeException var26) {
         }

         boolean strong = mc.player.getAttackCooldownProgress(0.5F) > 0.9F;
         boolean sprintHit = mc.player.isSprinting() && strong;
         float scale = this.knockbackMode.is("Custom") ? this.knockbackStrength.getValue() : 1.0F;
         double yaw = Math.toRadians(mc.player.getYaw());
         double lookX = -Math.sin(yaw);
         double lookZ = Math.cos(yaw);
         if (this.knockbackMode.is("1.8")) {
            double dx = fakePlayer.getX() - mc.player.getX();
            double dz = fakePlayer.getZ() - mc.player.getZ();
            double d = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
            Vec3d v = fakePlayer.getVelocity();
            double vx = v.x / 2.0 + dx / d * 0.4;
            double vy = Math.min(0.4, v.y / 2.0 + 0.4);
            double vz = v.z / 2.0 + dz / d * 0.4;
            int extra = (sprintHit ? 1 : 0) + enchant;
            if (extra > 0) {
               vx += lookX * extra * 0.5;
               vz += lookZ * extra * 0.5;
               vy += 0.1;
            }

            fakePlayer.setVelocity(vx, vy, vz);
            this.knockbackActive = true;
         } else {
            float resistance = (float)this.armorKnockbackResistance();
            double ax = fakePlayer.getX() - mc.player.getX();

            double az;
            for (az = fakePlayer.getZ() - mc.player.getZ(); ax * ax + az * az < 1.0E-5; az = (Math.random() - Math.random()) * 0.01) {
               ax = (Math.random() - Math.random()) * 0.01;
            }

            this.takeKnockback(0.4 * scale * (1.0 - resistance), ax, az);
            int extra = (sprintHit ? 1 : 0) + enchant;
            if (extra > 0) {
               this.takeKnockback(extra * 0.5 * scale * (1.0 - resistance), lookX, lookZ);
            }

            this.knockbackActive = true;
         }
      }
   }

   private void takeKnockback(double strength, double dirX, double dirZ) {
      if (!(strength <= 0.0)) {
         double len = Math.sqrt(dirX * dirX + dirZ * dirZ);
         if (!(len < 1.0E-7)) {
            Vec3d v = fakePlayer.getVelocity();
            double px = dirX / len * strength;
            double pz = dirZ / len * strength;
            double vy = fakePlayer.isOnGround() ? Math.min(0.4, v.y / 2.0 + strength) : v.y;
            fakePlayer.setVelocity(v.x / 2.0 + px, vy, v.z / 2.0 + pz);
         }
      }
   }

   private double armorKnockbackResistance() {
      return this.armor.is("Netherite") ? 0.4 : 0.0;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (fakePlayer != null && mc.world != null && this.knockbackActive) {
         Vec3d velocity = fakePlayer.getVelocity();
         fakePlayer.move(MovementType.SELF, velocity);
         boolean onGround = fakePlayer.isOnGround();
         double friction = onGround ? 0.546 : 0.91;
         double vy = (velocity.y - 0.08) * 0.98;
         if (onGround && vy < 0.0) {
            vy = 0.0;
         }

         Vec3d next = new Vec3d(velocity.x * friction, vy, velocity.z * friction);
         fakePlayer.setVelocity(next);
         if (onGround && next.horizontalLengthSquared() < 1.0E-5) {
            fakePlayer.setVelocity(Vec3d.ZERO);
            this.knockbackActive = false;
         }
      }
   }

   private float calculateDamage(PlayerEntity attacker, LivingEntity target) {
      ItemStack weapon = attacker.getMainHandStack();
      double base = attacker.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
      float cooled = attacker.getAttackCooldownProgress(0.5F);
      float damage = (float)(base * (0.2F + cooled * cooled * 0.8F));
      boolean crit = attacker.getVelocity().y < -0.08 && !attacker.isOnGround() && !attacker.isSprinting();
      if (crit) {
         damage *= 1.5F;
      }

      DynamicRegistryManager registryManager = attacker.getEntityWorld().getRegistryManager();
      Registry<Enchantment> enchantmentRegistry = registryManager.getOrThrow(RegistryKeys.ENCHANTMENT);
      int sharp = enchantmentRegistry.getEntry(Enchantments.SHARPNESS.getValue()).map(entry -> EnchantmentHelper.getLevel(entry, weapon)).orElse(0);
      if (sharp > 0) {
         float sharpBonus = 0.5F + 0.5F * sharp;
         damage += sharpBonus;
      }

      int smite = enchantmentRegistry.getEntry(Enchantments.SMITE.getValue()).map(entry -> EnchantmentHelper.getLevel(entry, weapon)).orElse(0);
      if (smite > 0 && this.isUndead(target)) {
         float smiteBonus = 2.5F * smite;
         damage += smiteBonus;
      }

      int bane = enchantmentRegistry.getEntry(Enchantments.BANE_OF_ARTHROPODS.getValue()).map(entry -> EnchantmentHelper.getLevel(entry, weapon)).orElse(0);
      if (bane > 0 && this.isArthropod(target)) {
         float baneBonus = 2.5F * bane;
         damage += baneBonus;
      }

      return damage;
   }

   private boolean isUndead(Entity e) {
      return e instanceof ZombieEntity
         || e instanceof SkeletonEntity
         || e instanceof WitherSkeletonEntity
         || e instanceof WitherEntity
         || e instanceof ZoglinEntity
         || e instanceof ZombieHorseEntity
         || e instanceof ZombieVillagerEntity
         || e instanceof HuskEntity
         || e instanceof StrayEntity
         || e instanceof DrownedEntity
         || e instanceof PhantomEntity;
   }

   private boolean isArthropod(Entity e) {
      return e instanceof SpiderEntity || e instanceof CaveSpiderEntity || e instanceof SilverfishEntity || e instanceof EndermiteEntity || e instanceof BeeEntity;
   }

   private void applyFakeDamage(OtherClientPlayerEntity target, float damage) {
      float absorption = target.getAbsorptionAmount();
      if (absorption > 0.0F) {
         float used = Math.min(absorption, damage);
         target.setAbsorptionAmount(absorption - used);
         damage -= used;
      }

      if (damage > 0.0F) {
         float oldHealth = target.getHealth();
         float newHealth = Math.max(target.getHealth() - damage, 0.5F);
         target.setHealth(newHealth);
      }

      target.hurtTime = 10;
      target.timeUntilRegen = 10;
      if (!target.hasStatusEffect(StatusEffects.REGENERATION) || target.getStatusEffect(StatusEffects.REGENERATION).getDuration() < 100) {
         target.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 900, 1));
      }

      if (!target.hasStatusEffect(StatusEffects.ABSORPTION) || target.getStatusEffect(StatusEffects.ABSORPTION).getDuration() < 20) {
         target.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 100, 1));
      }

      if (target.getHealth() <= 1.0F && target.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
         this.triggerTotem(target);
      }
   }

   private void triggerTotem(OtherClientPlayerEntity target) {
      mc.player.playSound(SoundEvents.ITEM_TOTEM_USE, 1.0F, 1.0F);
      if (this.totemGhost.getValue()) {
         this.ghost.spawnGhost(target);
      }

      mc.particleManager.addEmitter(target, ParticleTypes.TOTEM_OF_UNDYING, 30);
      target.clearStatusEffects();
      target.setHealth(4.0F);
      target.setAbsorptionAmount(12.0F);
      this.fakeRegenTicks = 1400;
   }

   private void handleExplosion(ExplosionS2CPacket explosion) {
      Vec3d expPos = explosion.center();
      double dist = fakePlayer.getEntityPos().distanceTo(expPos);
      if (!(dist > 11.0)) {
         float damage = (float)((1.0 - dist / 11.0) * 12.0);
         this.applyFakeDamage(fakePlayer, damage);
         mc.player.playSound((SoundEvent)SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.7F, 1.0F);
      }
   }

   public void onToggled(boolean active) {
      if (mc.player != null && mc.world != null) {
         if (!active) {
            this.ghost.clear();
            if (fakePlayer != null) {
               fakePlayer.discard();
               fakePlayer = null;
            }
         } else {
            GameProfile profile = new GameProfile(UUID.fromString("32d0a964-137a-2c03-7cc9-df6700000000"), this.displayName());
            fakePlayer = new OtherClientPlayerEntity(mc.world, profile);
            fakePlayer.refreshPositionAndAngles(
               mc.player.getX(),
               mc.player.getY(),
               mc.player.getZ(),
               mc.player.getYaw(),
               mc.player.getPitch()
            );
            fakePlayer.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
            fakePlayer.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            fakePlayer.setHealth(20.0F);
            fakePlayer.setAbsorptionAmount(0.0F);
            this.appliedArmor = "";
            this.knockbackActive = false;
            this.applyArmor();
            if (this.skinMode.is("Username") && this.skin == null) {
               this.reloadSkin();
            }

            mc.world.addEntity(fakePlayer);
         }
      }
   }

   @Override
   public void onEnable() {
      this.onToggled(true);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.onToggled(false);
      super.onDisable();
   }
}
