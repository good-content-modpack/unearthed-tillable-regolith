package com.goodcontent.tillableregolith.compat;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class RegolithFarmlandTilling {
    private static final Logger LOGGER = LogManager.getLogger();

    private RegolithFarmlandTilling() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRightClickBlock(final PlayerInteractEvent.RightClickBlock event) {
        final Level level = event.getLevel();
        final Player player = event.getEntity();
        final ItemStack stack = event.getItemStack();
        if (event.isCanceled() || event.getUseItem() == Event.Result.DENY || player.isSpectator()
                || event.getFace() == null || !stack.canPerformAction(ToolActions.HOE_TILL)) {
            return;
        }
        if (event.getFace().getAxis().isVertical() && event.getFace().getStepY() < 0) {
            return;
        }

        final BlockPos pos = event.getPos();
        if (!level.mayInteract(player, pos) || (!player.mayBuild()
                && !stack.hasAdventureModePlaceTagForBlock(level.registryAccess().registryOrThrow(Registries.BLOCK),
                        new BlockInWorld(level, pos, false))) || !level.getBlockState(pos.above()).isAir()) {
            return;
        }

        final BlockState state = level.getBlockState(pos);
        final ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (blockId == null) {
            return;
        }

        final Optional<RegolithFarmlandDefinitions.Entry> entry = RegolithFarmlandPalette.lookupByTillableRegolith(blockId);
        if (entry.isEmpty()) {
            return;
        }

        final Optional<Block> farmlandBlock = RegolithFarmlandPalette.getFarmlandBlock(entry.get().farmlandId());
        if (farmlandBlock.isEmpty()) {
            if (level.isClientSide) return;
            var diagnostics = com.goodcontent.tillableregolith.diagnostics.RuntimeDiagnostics.LOG;
            if (diagnostics.enabled("tilling")) com.goodcontent.tillableregolith.diagnostics.FeatureObservation.missingMapping(diagnostics,
                () -> com.goodcontent.tillableregolith.diagnostics.RuntimeDiagnostics.tillContext(level, pos), blockId.toString(), entry.get().farmlandId().toString());
            LOGGER.warn("Missing registered regolith farmland block {}", entry.get().farmlandId());
            return;
        }

        InteractionResult outcome = InteractionResult.SUCCESS;
        if (!level.isClientSide) {
            final BlockState farmlandState = farmlandBlock.get().defaultBlockState();
            boolean placed = level.setBlockAndUpdate(pos, farmlandState) && level.getBlockState(pos).is(farmlandState.getBlock());
            var diagnostics = com.goodcontent.tillableregolith.diagnostics.RuntimeDiagnostics.LOG;
            if (diagnostics.enabled("tilling")) com.goodcontent.tillableregolith.diagnostics.FeatureObservation.till(diagnostics,
                () -> com.goodcontent.tillableregolith.diagnostics.RuntimeDiagnostics.tillContext(level, pos), placed, blockId.toString(), entry.get().farmlandId().toString());
            outcome = completeTilling(placed, () -> {
                level.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, farmlandState));
                stack.hurtAndBreak(1, player, living -> living.broadcastBreakEvent(event.getHand()));
            });
        }

        event.setCancellationResult(outcome);
        event.setCanceled(true);
    }

    static InteractionResult completeTilling(boolean placed, Runnable committedEffects) {
        if (!placed) return InteractionResult.FAIL;
        committedEffects.run();
        return InteractionResult.CONSUME;
    }
}
