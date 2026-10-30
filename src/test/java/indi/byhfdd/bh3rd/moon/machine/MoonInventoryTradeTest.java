package indi.byhfdd.bh3rd.moon.machine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

public class MoonInventoryTradeTest {

    private final Item dust = new Item();
    private final Item fragment = new Item();
    private final Item blank = new Item();

    @Test
    public void missingSecondCostNeverConsumesFirstCost() {
        ItemStack[] inventory = { new ItemStack(dust, 16), new ItemStack(fragment, 3), null };
        ItemStack[] result = MoonInventoryTrade.plan(inventory,
            new ItemStack[] { new ItemStack(dust, 8), new ItemStack(fragment, 4) }, new ItemStack(blank));
        assertNull(result);
        assertEquals(16, inventory[0].stackSize);
        assertEquals(3, inventory[1].stackSize);
    }

    @Test
    public void insufficientRewardSpaceRollsBackAllCostsAndRewards() {
        ItemStack[] inventory = { new ItemStack(dust, 64), new ItemStack(fragment, 64) };
        ItemStack[] result = MoonInventoryTrade.plan(inventory, new ItemStack[] { new ItemStack(dust, 8) },
            new ItemStack(fragment, 1), new ItemStack(blank, 1));
        assertNull(result);
        assertEquals(64, inventory[0].stackSize);
        assertEquals(64, inventory[1].stackSize);
    }

    @Test
    public void consumedCostCanFreeSpaceForTheOutputWithoutMutatingTheInput() {
        ItemStack[] inventory = { new ItemStack(fragment, 8) };
        ItemStack[] result = MoonInventoryTrade.plan(inventory, new ItemStack[] { new ItemStack(fragment, 8) },
            new ItemStack(blank));
        assertNotNull(result);
        assertSame(blank, result[0].getItem());
        assertSame(fragment, inventory[0].getItem());
        assertEquals(8, inventory[0].stackSize);
    }

    @Test
    public void rewardsMergeWithinStackLimitsAndPreserveTags() {
        ItemStack tagged = new ItemStack(blank, 63);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("owner", "kept");
        tagged.setTagCompound(tag);
        ItemStack reward = tagged.copy();
        reward.stackSize = 2;
        ItemStack[] inventory = { tagged, null };
        ItemStack[] result = MoonInventoryTrade.plan(inventory, new ItemStack[0], reward);
        assertEquals(64, result[0].stackSize);
        assertEquals(1, result[1].stackSize);
        result[1].getTagCompound().setString("owner", "changed");
        assertEquals("kept", tagged.getTagCompound().getString("owner"));
        assertEquals("kept", result[0].getTagCompound().getString("owner"));
        assertEquals(63, inventory[0].stackSize);
    }
}
