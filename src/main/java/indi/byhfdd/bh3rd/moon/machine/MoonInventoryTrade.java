package indi.byhfdd.bh3rd.moon.machine;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Plans a complete transaction before touching the player's real inventory. */
public final class MoonInventoryTrade {

    private MoonInventoryTrade() {}

    public static boolean exchange(EntityPlayer player, ItemStack[] costs, ItemStack... rewards) {
        ItemStack[] result = plan(player.inventory.mainInventory, costs, rewards);
        if (result == null) return false;
        for (int i = 0; i < result.length; i++) player.inventory.mainInventory[i] = result[i];
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
        return true;
    }

    public static ItemStack[] plan(ItemStack[] inventory, ItemStack[] costs, ItemStack... rewards) {
        ItemStack[] result = new ItemStack[inventory.length];
        for (int i = 0; i < inventory.length; i++) result[i] = ItemStack.copyItemStack(inventory[i]);
        for (ItemStack cost : costs) {
            if (cost == null || cost.stackSize <= 0) return null;
            int missing = cost.stackSize;
            for (int i = 0; i < result.length && missing > 0; i++) {
                ItemStack stack = result[i];
                if (same(stack, cost)) {
                    int take = Math.min(missing, stack.stackSize);
                    stack.stackSize -= take;
                    missing -= take;
                    if (stack.stackSize <= 0) result[i] = null;
                }
            }
            if (missing > 0) return null;
        }
        for (ItemStack reward : rewards) {
            if (reward == null || reward.stackSize <= 0) return null;
            int remaining = reward.stackSize;
            int limit = Math.min(64, reward.getMaxStackSize());
            if (limit <= 0) return null;
            for (ItemStack stack : result) {
                if (!same(stack, reward)) continue;
                int add = Math.min(remaining, Math.max(0, limit - stack.stackSize));
                stack.stackSize += add;
                remaining -= add;
            }
            for (int i = 0; i < result.length && remaining > 0; i++) {
                if (result[i] != null) continue;
                result[i] = reward.copy();
                result[i].stackSize = Math.min(limit, remaining);
                remaining -= result[i].stackSize;
            }
            if (remaining > 0) return null;
        }
        return result;
    }

    private static boolean same(ItemStack left, ItemStack right) {
        return left != null && left.stackSize > 0 && left.getItem() == right.getItem()
            && left.getItemDamage() == right.getItemDamage() && ItemStack.areItemStackTagsEqual(left, right);
    }
}
