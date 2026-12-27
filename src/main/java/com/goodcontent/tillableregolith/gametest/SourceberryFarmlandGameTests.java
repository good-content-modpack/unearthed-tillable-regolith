package com.goodcontent.tillableregolith.gametest;

import com.goodcontent.tillableregolith.ModMain;
import com.goodcontent.tillableregolith.compat.RegolithFarmlandDefinitions;
import com.goodcontent.tillableregolith.compat.RegolithFarmlandPalette;
import com.goodcontent.tillableregolith.compat.SourceberryFarmlandCompat;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.world.level.GameType;
import java.util.UUID;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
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
            var item = ForgeRegistries.ITEMS.getValue(entry.farmlandId());
            helper.assertTrue(item instanceof BlockItem blockItem && blockItem.getBlock() == farmland.getBlock(),
                    "World block and inventory item must share their persisted family ID: " + entry.farmlandId());
            var level = helper.getLevel();
            level.setBlockAndUpdate(plantPos.above(), Blocks.STONE.defaultBlockState()); // exclude rain, not plant space
            var dry = farmland.setValue(FarmBlock.MOISTURE, 0);
            level.setBlockAndUpdate(farmlandPos, dry);
            level.setBlockAndUpdate(plantPos, sourceberry.defaultBlockState());
            dry.randomTick(level, farmlandPos, level.random);
            helper.assertTrue(level.getBlockState(farmlandPos) == dry && level.getBlockState(plantPos).is(sourceberry),
                    "A native planted sourceberry must retain dry farmland: " + entry.farmlandId());
            level.removeBlock(plantPos, false);
            dry.randomTick(level, farmlandPos, level.random);
            helper.assertTrue(entry.plainRegolithId().equals(ForgeRegistries.BLOCKS.getKey(level.getBlockState(farmlandPos).getBlock())),
                    "Bare dry farmland must revert to the same native regolith family, not dirt");
            level.removeBlock(plantPos.above(), false);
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
                    denied = till(player, pos, Direction.UP, Event.Result.DENY);
                    helper.assertTrue(level.getBlockState(pos).is(source) && hoe.getDamageValue() == 0,
                            "An earlier Forge item DENY must not be overridden: " + id);
                    if (entry.equals(RegolithFarmlandPalette.entries().get(0)) && id.equals(entry.plainRegolithId())) {
                        var adventureHoe = new ItemStack(Items.IRON_HOE);
                        player.setItemInHand(InteractionHand.MAIN_HAND, adventureHoe);
                        player.setGameMode(GameType.ADVENTURE);
                        till(player, pos, Direction.UP);
                        helper.assertTrue(level.getBlockState(pos).is(source) && adventureHoe.getDamageValue() == 0,
                                "Adventure cannot till without permission on the clicked block");
                        var allowed = new ListTag(); allowed.add(StringTag.valueOf(id.toString()));
                        // Vanilla caches the last adventure predicate per stack and block.
                        // Equip an independently authored tool rather than mutate a cached denial.
                        var permittedHoe = new ItemStack(Items.IRON_HOE);
                        permittedHoe.getOrCreateTag().put("CanPlaceOn", allowed);
                        player.setItemInHand(InteractionHand.MAIN_HAND, permittedHoe);
                        var permitted = till(player, pos, Direction.UP);
                        helper.assertTrue(permitted.isCanceled() && permitted.getCancellationResult() == InteractionResult.CONSUME
                                && level.getBlockState(pos).is(farmland.getBlock()) && permittedHoe.getDamageValue() == 1
                                && adventureHoe.getDamageValue() == 0,
                                "Adventure with explicit clicked-block CanPlaceOn gets the same native result");
                        player.setGameMode(GameType.SURVIVAL);
                        level.setBlockAndUpdate(pos, source.defaultBlockState());
                        player.setItemInHand(InteractionHand.MAIN_HAND, hoe);
                    }
                    var accepted = till(player, pos, Direction.UP);
                    helper.assertTrue(accepted.isCanceled() && accepted.getCancellationResult() == InteractionResult.CONSUME
                                    && level.getBlockState(pos).is(farmland.getBlock())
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
        return till(player, pos, face, Event.Result.DEFAULT);
    }

    private static PlayerInteractEvent.RightClickBlock till(net.minecraft.world.entity.player.Player player,
                                                            BlockPos pos, Direction face, Event.Result allowItem) {
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
        event.setUseItem(allowItem);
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
