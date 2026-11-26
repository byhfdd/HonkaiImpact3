package indi.byhfdd.bh3rd.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Standard player inventory and hotbar shared by mod containers. */
public abstract class PlayerInventoryContainer extends Container {

    private int mainStart;
    private int hotbarStart;
    private int hotbarEnd;

    protected final void addPlayerInventory(InventoryPlayer inventory, int left, int top, int hotbarTop) {
        mainStart = inventorySlots.size();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlotToContainer(new Slot(inventory, 9 + row * 9 + column, left + column * 18, top + row * 18));
            }
        }
        hotbarStart = inventorySlots.size();
        for (int column = 0; column < 9; column++) {
            addSlotToContainer(new Slot(inventory, column, left + column * 18, hotbarTop));
        }
        hotbarEnd = inventorySlots.size();
    }

    protected final boolean mergeIntoPlayerInventory(ItemStack stack) {
        return mergeItemStack(stack, mainStart, hotbarEnd, true);
    }

    @Override
    public ItemStack slotClick(int slotId, int clickedButton, int mode, EntityPlayer player) {
        if (slotId >= inventorySlots.size() || !canInteractWith(player)) return null;
        if (slotId < 0) {
            // Outside clicks and the beginning/end of a drag may lack an inventory slot.
            if (slotId != -999 && slotId != -1) return null;
            if (mode == 2 || (mode == 5 && func_94532_c(clickedButton) == 1)) return null;
        }
        return super.slotClick(slotId, clickedButton, mode, player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < mainStart || index >= hotbarEnd || !canInteractWith(player)) return null;
        Slot slot = getSlot(index);
        if (!slot.getHasStack() || !slot.canTakeStack(player)) return null;

        ItemStack stack = slot.getStack();
        ItemStack before = stack.copy();
        boolean moved = index < hotbarStart ? mergeItemStack(stack, hotbarStart, hotbarEnd, false)
            : mergeItemStack(stack, mainStart, hotbarStart, false);
        if (!moved || stack.stackSize == before.stackSize) return null;
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        slot.onPickupFromSlot(player, stack);
        return before;
    }
}
