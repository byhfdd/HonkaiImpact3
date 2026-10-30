package indi.byhfdd.bh3rd.moon.machine;

import java.util.Arrays;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public class ContainerMoonMachine extends Container {

    public static final int GUI_ID = 73;
    public final int[] status = new int[13];
    private final int[] previous = new int[13];
    private final TileMoonMachine machine;
    private final EntityPlayer owner;

    public ContainerMoonMachine(InventoryPlayer inventory, TileMoonMachine machine) {
        this.machine = machine;
        owner = inventory.player;
        status[0] = machine.type();
        status[1] = 1;
        Arrays.fill(previous, -1);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlotToContainer(new Slot(inventory, 9 + row * 9 + column, 43 + column * 18, 161 + row * 18));
            }
        }
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i, 43 + 18 * i, 219));
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return machine.usable(player);
    }

    @Override
    public boolean enchantItem(EntityPlayer player, int action) {
        if (player.worldObj.isRemote || player.openContainer != this || !canInteractWith(player)) return false;
        if (action < 0 || action > 2) return false;
        machine.perform(player, action);
        detectAndSendChanges();
        return true;
    }

    @Override
    public void addCraftingToCrafters(ICrafting listener) {
        super.addCraftingToCrafters(listener);
        int[] current = machine.status(owner);
        for (int i = 0; i < current.length; i++) listener.sendProgressBarUpdate(this, i, current[i]);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (owner.worldObj.isRemote || machine.isInvalid()) return;
        int[] current = machine.status(owner);
        for (int i = 0; i < current.length; i++) {
            status[i] = current[i];
            if (current[i] == previous[i]) continue;
            for (ICrafting listener : crafters) listener.sendProgressBarUpdate(this, i, current[i]);
            previous[i] = current[i];
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int id, int value) {
        if (id >= 0 && id < status.length) status[id] = value;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size()) return null;
        Slot slot = inventorySlots.get(index);
        if (!slot.getHasStack()) return null;
        ItemStack stack = slot.getStack();
        ItemStack before = stack.copy();
        if (index < 27 ? !mergeItemStack(stack, 27, 36, false) : !mergeItemStack(stack, 0, 27, false)) return null;
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        slot.onPickupFromSlot(player, stack);
        return before;
    }
}
