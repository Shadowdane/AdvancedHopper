package net.shadowdane.advancedhopper;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.shadowdane.advancedhopper.menu.AdvancedHopperMenu;

public class HopperGameTests {
    private static final BlockPos CENTER = new BlockPos(2, 2, 2);

    private HopperBlockEntity place(GameTestHelper test, Block block) {
        test.setBlock(CENTER, block);
        return test.getBlockEntity(CENTER, HopperBlockEntity.class);
    }

    private Slot upgradeSlot(GameTestHelper test, HopperBlockEntity hopper) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = hopper.createMenu(1, player.getInventory(), player);
        test.assertTrue(menu instanceof AdvancedHopperMenu, "Expected Advanced Hopper menu");
        return menu.getSlot(HopperBlockEntity.HOPPER_CONTAINER_SIZE);
    }

    private HopperBlockEntity advanced(GameTestHelper test, int tier) {
        var hopper = place(test, ModBlocks.ADVANCED_HOPPER);
        if (tier > 0) {
            upgradeSlot(test, hopper).set(ModItems.stackUpgradeForTier(tier));
        }
        return hopper;
    }

    private BarrelBlockEntity barrel(GameTestHelper test, BlockPos pos) {
        test.setBlock(pos, Blocks.BARREL);
        return test.getBlockEntity(pos, BarrelBlockEntity.class);
    }

    // Drive one actual vanilla ticker call at a time to observe individual transfers.
    private void tick(GameTestHelper test, HopperBlockEntity hopper) {
        HopperBlockEntity.pushItemsTick(test.getLevel(), hopper.getBlockPos(), hopper.getBlockState(), hopper);
    }

    private void expect(GameTestHelper test, Container container, int expected, String label) {
        int actual = container.countItem(Items.STONE);
        test.assertTrue(actual == expected, label + " expected " + expected + " stone, got " + actual);
    }

    private void transfer(GameTestHelper test, int tier, int amount, boolean push) {
        var hopper = advanced(test, tier);
        var storage = barrel(test, push ? CENTER.below() : CENTER.above());
        Container source = push ? hopper : storage;
        Container target = push ? storage : hopper;
        source.setItem(0, new ItemStack(Items.STONE, 64));
        tick(test, hopper);
        expect(test, source, 64 - amount, "Source");
        expect(test, target, amount, "Destination");
        test.succeed();
    }

    @GameTest
    public void pushWithoutUpgrade(GameTestHelper test) {
        transfer(test, 0, 1, true);
    }

    @GameTest
    public void pullWithoutUpgrade(GameTestHelper test) {
        transfer(test, 0, 1, false);
    }

    @GameTest
    public void pushTier1(GameTestHelper test) {
        transfer(test, 1, 4, true);
    }

    @GameTest
    public void pullTier1(GameTestHelper test) {
        transfer(test, 1, 4, false);
    }

    @GameTest
    public void pushTier2(GameTestHelper test) {
        transfer(test, 2, 8, true);
    }

    @GameTest
    public void pullTier2(GameTestHelper test) {
        transfer(test, 2, 8, false);
    }

    @GameTest
    public void pushTier3(GameTestHelper test) {
        transfer(test, 3, 16, true);
    }

    @GameTest
    public void pullTier3(GameTestHelper test) {
        transfer(test, 3, 16, false);
    }

    @GameTest
    public void pushTier4(GameTestHelper test) {
        transfer(test, 4, 32, true);
    }

    @GameTest
    public void pullTier4(GameTestHelper test) {
        transfer(test, 4, 32, false);
    }

    @GameTest
    public void pushTier5(GameTestHelper test) {
        transfer(test, 5, 64, true);
    }

    @GameTest
    public void pullTier5(GameTestHelper test) {
        transfer(test, 5, 64, false);
    }

    private void cooldown(GameTestHelper test, Block block, int interval) {
        var hopper = place(test, block);
        var output = barrel(test, CENTER.below());
        hopper.setItem(0, new ItemStack(Items.STONE, 10));
        tick(test, hopper);
        expect(test, output, 1, "First transfer");
        for (int i = 1; i <= interval; i++) {
            tick(test, hopper);
            expect(test, output, i == interval ? 2 : 1, "Tick " + i);
        }
        test.succeed();
    }

    @GameTest
    public void advancedCooldown(GameTestHelper test) {
        cooldown(test, ModBlocks.ADVANCED_HOPPER, 4);
    }

    @GameTest
    public void vanillaCooldownUnchanged(GameTestHelper test) {
        cooldown(test, Blocks.HOPPER, 8);
    }

    @GameTest
    public void redstoneStopsAndRestartsTransfers(GameTestHelper test) {
        var hopper = advanced(test, 1);
        var output = barrel(test, CENTER.below());
        test.setBlock(CENTER.east(), Blocks.REDSTONE_BLOCK);
        hopper.setItem(0, new ItemStack(Items.STONE, 10));
        test.runAfterDelay(6, () -> {
            expect(test, output, 0, "Powered output");
            expect(test, hopper, 10, "Powered hopper");
            test.setBlock(CENTER.east(), Blocks.AIR);
            test.runAfterDelay(2, () -> {
                expect(test, output, 4, "Unpowered output");
                expect(test, hopper, 6, "Unpowered hopper");
                test.succeed();
            });
        });
    }

    private void limitedSpace(GameTestHelper test, int free) {
        var hopper = advanced(test, 5);
        var output = barrel(test, CENTER.below());
        hopper.setItem(0, new ItemStack(Items.STONE, 20));
        for (int i = 0; i < output.getContainerSize(); i++) {
            output.setItem(i, new ItemStack(Items.STONE, i == 0 ? 64 - free : 64));
        }
        tick(test, hopper);
        expect(test, hopper, 20 - free, "Remainder");
        expect(test, output, 64 * output.getContainerSize(), "Filled barrel");
        test.succeed();
    }

    @GameTest
    public void fullBarrelRejectsTransfer(GameTestHelper test) {
        limitedSpace(test, 0);
    }

    @GameTest
    public void partialPushPreservesRemainder(GameTestHelper test) {
        limitedSpace(test, 3);
    }

    @GameTest
    public void pullLimitedBySource(GameTestHelper test) {
        var hopper = advanced(test, 5);
        var input = barrel(test, CENTER.above());
        input.setItem(0, new ItemStack(Items.STONE, 7));
        tick(test, hopper);
        expect(test, hopper, 7, "Hopper");
        expect(test, input, 0, "Input");
        test.succeed();
    }

    @GameTest
    public void upgradeSlotRestrictions(GameTestHelper test) {
        var slot = upgradeSlot(test, advanced(test, 0));
        test.assertTrue(!slot.mayPlace(new ItemStack(Items.STONE)), "Stone accepted as an upgrade");
        test.assertTrue(!slot.mayPlace(new ItemStack(ModItems.UPGRADE_BASE)), "Upgrade base accepted");
        test.assertTrue(slot.getMaxStackSize() == 1, "Upgrade slot must hold one item");
        for (int i = 1; i <= 5; i++) {
            test.assertTrue(slot.mayPlace(ModItems.stackUpgradeForTier(i)), "Rejected tier " + i);
        }
        test.succeed();
    }

    @GameTest
    public void removingUpgradeRestoresSingleTransfer(GameTestHelper test) {
        var hopper = advanced(test, 5);
        var output = barrel(test, CENTER.below());
        upgradeSlot(test, hopper).remove(1);
        hopper.setItem(0, new ItemStack(Items.STONE, 32));
        tick(test, hopper);
        expect(test, output, 1, "After removal");
        test.succeed();
    }

    @GameTest
    public void upgradeSurvivesSaveAndLoad(GameTestHelper test) {
        var hopper = advanced(test, 4);
        hopper.setItem(0, new ItemStack(Items.STONE, 11));
        var registry = test.getLevel().registryAccess();
        var data = hopper.saveWithFullMetadata(registry);
        var copy = BlockEntity.loadStatic(hopper.getBlockPos(), hopper.getBlockState(), data, registry);
        test.assertTrue(copy instanceof HopperBlockEntity, "Failed to reload hopper");
        test.assertTrue(((HopperUpgradeAccess) copy).advancedhopper$getStackUpgradeTier() == 4,
                "Lost diamond upgrade during reload");
        expect(test, (Container) copy, 11, "Reloaded inventory");
        test.succeed();
    }

    @GameTest
    public void breakingHopperDropsUpgradeOnce(GameTestHelper test) {
        advanced(test, 3);
        test.destroyBlock(CENTER);
        test.assertItemEntityCountIs(ModItems.STACK_UPGRADE_3, CENTER, 1.5, 1);
        test.succeed();
    }

    @GameTest
    public void hopperBelowFurnaceOnlyTakesOutput(GameTestHelper test) {
        var hopper = advanced(test, 5);
        test.setBlock(CENTER.above(), Blocks.FURNACE);
        var furnace = test.getBlockEntity(CENTER.above(), FurnaceBlockEntity.class);
        furnace.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        furnace.setItem(1, new ItemStack(Items.COAL, 5));
        furnace.setItem(2, new ItemStack(Items.STONE, 6));
        tick(test, hopper);
        expect(test, hopper, 6, "Smelted output");
        expect(test, furnace, 0, "Furnace");
        test.assertTrue(furnace.countItem(Items.COBBLESTONE) == 8, "Pulled furnace input");
        test.assertTrue(furnace.countItem(Items.COAL) == 5, "Pulled furnace fuel");
        test.succeed();
    }

    @GameTest
    public void emptyHopperCollectsLooseItems(GameTestHelper test) {
        var hopper = advanced(test, 2);
        test.spawnItem(Items.STONE, CENTER.above());
        test.runAfterDelay(15, () -> {
            expect(test, hopper, 1, "Loose item pickup");
            test.assertItemEntityNotPresent(Items.STONE);
            test.succeed();
        });
    }

    @GameTest
    public void emptyInventoryNeverPushesUpgrade(GameTestHelper test) {
        var hopper = advanced(test, 5);
        var output = barrel(test, CENTER.below());
        tick(test, hopper);
        test.assertTrue(output.isEmpty(), "Upgrade escaped into output");
        test.assertTrue(upgradeSlot(test, hopper).getItem().is(ModItems.STACK_UPGRADE_5),
                "Missing installed upgrade");
        test.succeed();
    }
}
