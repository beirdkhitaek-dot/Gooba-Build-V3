package ru.avdeeeeeva.module.impl.donut;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.BlockState;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.ActionResult.Fail;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import ru.avdeeeeeva.manager.event_impl.EventTick;
import ru.avdeeeeeva.manager.events.orbit.EventHandler;
import ru.avdeeeeeva.module.api.Category;
import ru.avdeeeeeva.module.api.Module;
import ru.avdeeeeeva.module.api.ModuleInfo;
import ru.avdeeeeeva.module.api.Subcategory;
import ru.avdeeeeeva.module.api.settings.impl.BooleanSetting;
import ru.avdeeeeeva.module.api.settings.impl.SliderSetting;
import ru.avdeeeeeva.utils.notification.NotificationManager;

@ModuleInfo(
   name = "Spawner Breaker",
   category = Category.DONUT,
   subcategory = Subcategory.TOOLS,
   desc = "Breaks spawners through bedrock and walls"
)
@Environment(EnvType.CLIENT)
public class SpawnerBreaker extends Module {
   public final SliderSetting range = new SliderSetting(this, "Range", 4.5F, 1.0F, 6.0F, 0.1F);
   public final BooleanSetting ghostHand = new BooleanSetting(this, "Ghost Hand", true);
   private static final int STACK_SIZE = 64;
   private final Set<BlockPos> posList = new HashSet<>();
   private BlockPos currentBreakPos = null;
   private int breakProgress = 0;
   private int spawnersMined = 0;

   @Override
   protected void onEnable() {
      this.currentBreakPos = null;
      this.breakProgress = 0;
      this.spawnersMined = 0;
      this.info("§aEnabled §7— hold attack key while looking towards spawners.");
   }

   @Override
   protected void onDisable() {
      if (this.currentBreakPos != null && mc.getNetworkHandler() != null) {
         mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, this.currentBreakPos, Direction.UP));
      }

      this.currentBreakPos = null;
      this.breakProgress = 0;
      this.info("§cDisabled §7— mined §e" + this.spawnersMined + " §7spawners this session.");
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.world != null && mc.player != null && mc.getNetworkHandler() != null && mc.options != null) {
         if (this.ghostHand.getValue() && mc.options.useKey.isPressed() && !mc.player.isSneaking() && mc.currentScreen == null) {
            this.handleGhostHand();
         }

         if (!mc.options.attackKey.isPressed()) {
            if (this.currentBreakPos != null) {
               mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, this.currentBreakPos, Direction.UP));
               this.currentBreakPos = null;
               this.breakProgress = 0;
            }
         } else {
            float tickProgress = mc.getRenderTickCounter().getTickProgress(true);
            Vec3d direction = new Vec3d(0.0, 0.0, 0.1)
               .rotateX(-((float)Math.toRadians(mc.player.getPitch())))
               .rotateY(-((float)Math.toRadians(mc.player.getYaw())));
            this.posList.clear();
            BlockPos targetPos = null;
            double maxRange = this.range.getValue().floatValue();

            for (int i = 1; i < maxRange * 10.0; i++) {
               BlockPos pos = BlockPos.ofFloored(mc.player.getCameraPosVec(tickProgress).add(direction.multiply(i)));
               if (!this.posList.contains(pos)) {
                  this.posList.add(pos);
                  BlockState state = mc.world.getBlockState(pos);
                  if (!state.isAir() && state.isOf(Blocks.SPAWNER)) {
                     targetPos = pos;
                     break;
                  }
               }
            }

            if (targetPos == null) {
               if (this.currentBreakPos != null) {
                  mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, this.currentBreakPos, Direction.UP));
                  this.currentBreakPos = null;
                  this.breakProgress = 0;
               }
            } else {
               if (!targetPos.equals(this.currentBreakPos)) {
                  if (this.currentBreakPos != null) {
                     mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, this.currentBreakPos, Direction.UP));
                  }

                  this.currentBreakPos = targetPos;
                  this.breakProgress = 0;
                  mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, this.currentBreakPos, Direction.UP));
                  NotificationManager.send(
                     "Breaking spawner at "
                        + this.currentBreakPos.getX()
                        + ", "
                        + this.currentBreakPos.getY()
                        + ", "
                        + this.currentBreakPos.getZ(),
                     NotificationManager.Type.INFO
                  );
               }

               this.breakProgress++;
               if (this.breakProgress > 5) {
                  mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, this.currentBreakPos, Direction.UP));
                  this.spawnersMined++;
                  if (this.spawnersMined % 64 == 0) {
                     NotificationManager.send("Relog every 1 stack mined! (" + this.spawnersMined + " spawners total)", NotificationManager.Type.WARNING, 6000L);
                  }

                  this.currentBreakPos = null;
                  this.breakProgress = 0;
               }
            }
         }
      }
   }

   private void handleGhostHand() {
      if (mc.interactionManager != null && mc.player != null && mc.world != null) {
         float tickProgress = mc.getRenderTickCounter().getTickProgress(true);
         Vec3d direction = new Vec3d(0.0, 0.0, 0.1)
            .rotateX(-((float)Math.toRadians(mc.player.getPitch())))
            .rotateY(-((float)Math.toRadians(mc.player.getYaw())));
         this.posList.clear();
         double maxRange = this.range.getValue().floatValue();

         for (int i = 1; i < maxRange * 10.0; i++) {
            BlockPos pos = BlockPos.ofFloored(mc.player.getCameraPosVec(tickProgress).add(direction.multiply(i)));
            if (!this.posList.contains(pos)) {
               this.posList.add(pos);
               if (mc.world.getBlockState(pos).hasBlockEntity()) {
                  for (Hand hand : Hand.values()) {
                     ActionResult result = mc.interactionManager
                        .interactBlock(
                           mc.player,
                           hand,
                           new BlockHitResult(
                              new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), Direction.UP, pos, true
                           )
                        );
                     if (result instanceof Success || result instanceof Fail) {
                        mc.player.swingHand(hand);
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private void info(String message) {
      NotificationManager.send(message, NotificationManager.Type.INFO);
   }
}
