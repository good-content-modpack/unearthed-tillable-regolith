package com.bettercontent.betterregolithfarming.gametest;

import com.bettercontent.betterregolithfarming.ModMain;
import com.bettercontent.betterregolithfarming.compat.RegolithFarmlandDefinitions;
import com.bettercontent.betterregolithfarming.compat.RegolithFarmlandPalette;
import com.bettercontent.betterregolithfarming.compat.SourceberryFarmlandCompat;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.world.level.GameType;
import java.util.UUID;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@PrefixGameTestTemplate(false)
public final class SourceberryFarmlandGameTests {
    private static final ResourceLocation SOURCEBERRY_BUSH =
            new ResourceLocation("ars_nouveau", "sourceberry_bush");

    private SourceberryFarmlandGameTests() {
    }

    @GameTest(templateNamespace = ModMain.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void sourceberrySustainsOnEveryRegolithFarmland(final GameTestHelper helper) {
        final Block sourceberry = sourceberry(helper);
        if (sourceberry == null) {
            return;
        }
        final BlockPos farmlandPos = helper.absolutePos(new BlockPos(2, 2, 2));
        final BlockPos plantPos = farmlandPos.above();

        for (RegolithFarmlandDefinitions.Entry entry : RegolithFarmlandPalette.entries()) {
            final BlockState farmland = RegolithFarmlandPalette.getFarmlandBlock(entry.farmlandId())
                    .orElseThrow(() -> new AssertionError("Missing regolith farmland block " + entry.farmlandId()))
                    .defaultBlockState();
            helper.getLevel().setBlockAndUpdate(farmlandPos, farmland);
            if (!farmland.is(SourceberryFarmlandCompat.COMMON_FARMLAND)) {
                helper.fail(entry.farmlandId() + " is missing from #c:farmland");
                return;
            }
            if (!sourceberry.defaultBlockState().canSurvive(helper.getLevel(), plantPos)) {
                helper.fail("Expected sourceberry to survive on " + entry.farmlandId());
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = ModMain.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void sourceberryRetainsVanillaSubstratesAndRejectsStone(final GameTestHelper helper) {
        final Block sourceberry = sourceberry(helper);
        if (sourceberry == null) {
            return;
        }
        final BlockPos farmlandPos = helper.absolutePos(new BlockPos(2, 2, 2));
        final BlockPos plantPos = farmlandPos.above();

        helper.getLevel().setBlockAndUpdate(farmlandPos, Blocks.FARMLAND.defaultBlockState());
        if (!sourceberry.defaultBlockState().canSurvive(helper.getLevel(), plantPos)) {
            helper.fail("Expected sourceberry to retain vanilla farmland support");
            return;
        }

        helper.getLevel().setBlockAndUpdate(farmlandPos, Blocks.STONE.defaultBlockState());
        if (sourceberry.defaultBlockState().canSurvive(helper.getLevel(), plantPos)) {
            helper.fail("Expected sourceberry to reject stone");
            return;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = ModMain.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void commonFarmlandExceptionIsSourceberryOnly(final GameTestHelper helper) {
        final RegolithFarmlandDefinitions.Entry entry = RegolithFarmlandPalette.entries().get(0);
        final BlockState farmland = RegolithFarmlandPalette.getFarmlandBlock(entry.farmlandId())
                .orElseThrow(() -> new AssertionError("Missing regolith farmland block " + entry.farmlandId()))
                .defaultBlockState();
        final BlockPos farmlandPos = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.getLevel().setBlockAndUpdate(farmlandPos, farmland);

        if (Blocks.SWEET_BERRY_BUSH.defaultBlockState().canSurvive(helper.getLevel(), farmlandPos.above())) {
            helper.fail("Common farmland exception must not affect other bushes");
            return;
        }
        helper.succeed();
    }

    /** Two real Unearthed source blocks per registered family: registered server interaction,
     * exact one-point survival hoe wear, blocked-above and down-face negative controls.
     * Fixture blocks and held tool are restored even if an assertion fails; no client claim. */
    @GameTest(templateNamespace = ModMain.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void bothUnearthedSourcesTillOnceWithoutBlockedOrDownwardWear(final GameTestHelper helper) {
        // Ars Nouveau's registered interaction listener casts the event actor to ServerPlayer.
        // Exercise the actual event bus with a server player, not GameTestHelper's mock Player.
        final var player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "RegolithTill"));
        player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(),
                new Connection(PacketFlow.SERVERBOUND), player);
        player.setGameMode(GameType.SURVIVAL);
        final BlockPos relative = new BlockPos(2, 2, 2);
        final BlockPos pos = helper.absolutePos(relative);
        final var level = helper.getLevel();
        final BlockState original = level.getBlockState(pos);
        final BlockState above = level.getBlockState(pos.above());
        try {
            for (RegolithFarmlandDefinitions.Entry entry : RegolithFarmlandPalette.entries()) {
                final BlockState farmland = RegolithFarmlandPalette.getFarmlandBlock(entry.farmlandId())
                        .orElseThrow(() -> new AssertionError("Missing native farmland " + entry.farmlandId()))
                        .defaultBlockState();
                for (ResourceLocation id : new ResourceLocation[]{entry.grassyRegolithId(), entry.plainRegolithId()}) {
                    final Block source = ForgeRegistries.BLOCKS.getValue(id);
                    helper.assertTrue(source != null && source != Blocks.AIR,
                            "Native Unearthed tillable source missing: " + id);
                    final ItemStack hoe = new ItemStack(Items.IRON_HOE);
                    player.setItemInHand(InteractionHand.MAIN_HAND, hoe);
                    level.setBlockAndUpdate(pos, source.defaultBlockState());
                    level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
                    var denied = till(player, pos, Direction.UP);
                    helper.assertTrue(!denied.isCanceled() && level.getBlockState(pos).is(source)
                                    && hoe.getDamageValue() == 0,
                            "Blocked-above source must not till or debit a tool: " + id);
                    level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
                    denied = till(player, pos, Direction.DOWN);
                    helper.assertTrue(!denied.isCanceled() && level.getBlockState(pos).is(source)
                                    && hoe.getDamageValue() == 0,
                            "Down-face source must not till or debit a tool: " + id);
                    var accepted = till(player, pos, Direction.UP);
                    helper.assertTrue(accepted.isCanceled() && level.getBlockState(pos).is(farmland.getBlock())
                                    && hoe.getDamageValue() == 1,
                            "Registered server till must convert actual source once and spend one hoe point: " + id);
                }
            }
        } finally {
            level.setBlockAndUpdate(pos.above(), above);
            level.setBlockAndUpdate(pos, original);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    private static PlayerInteractEvent.RightClickBlock till(net.minecraft.world.entity.player.Player player,
                                                            BlockPos pos, Direction face) {
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
        MinecraftForge.EVENT_BUS.post(event);
        return event;
    }

    private static Block sourceberry(final GameTestHelper helper) {
        final Block sourceberry = ForgeRegistries.BLOCKS.getValue(SOURCEBERRY_BUSH);
        if (sourceberry == null || sourceberry == Blocks.AIR) {
            helper.fail("Missing required GameTest block " + SOURCEBERRY_BUSH);
            return null;
        }
        return sourceberry;
    }
}
