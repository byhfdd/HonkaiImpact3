package indi.byhfdd.bh3rd.stigmata;

import indi.byhfdd.bh3rd.inventory.PlayerInventoryContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** The player's dedicated equipment window; closing it never removes the equipped stigmata. */
public class ContainerStigmata extends PlayerInventoryContainer {

    public static final int GUI_ID = 1;
    public static final int STIGMATA_X = 80;
    public static final int STIGMATA_Y = 35;
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 102;
    public static final int HOTBAR_Y = 160;

    private final EntityPlayer owner;
    private final World world;
    private final IInventory stigmata;

    public ContainerStigmata(EntityPlayer player) {
        owner = player;
        world = player.worldObj;
        stigmata = StigmataInventory.get(player);
        stigmata.openInventory();

        addSlotToContainer(new Slot(stigmata, 0, STIGMATA_X, STIGMATA_Y) {

            @Override
            public boolean isItemValid(ItemStack stack) {
                return StigmataInventory.canEquip(owner, stack);
            }

            @Override
            public int getSlotStackLimit() { return 1; }

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return canInteractWith(player);
            }
        });

        addPlayerInventory(player.inventory, INVENTORY_X, INVENTORY_Y, HOTBAR_Y);
    }

    public ItemStack getEquippedStack() { return stigmata.getStackInSlot(0); }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player == owner && player.isEntityAlive() && player.worldObj == world
            && stigmata.isUseableByPlayer(player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (!canInteractWith(player) || index < 0 || index >= inventorySlots.size()) return null;
        Slot slot = getSlot(index);
        if (!slot.getHasStack() || !slot.canTakeStack(player)) return null;

        ItemStack stack = slot.getStack();
        if (index != 0 && (getSlot(0).getHasStack() || !StigmataInventory.canEquip(owner, stack))) {
            return super.transferStackInSlot(player, index);
        }
        ItemStack original = stack.copy();
        if (index == 0) {
            if (stack.stackSize != 1) return null;
            // Keep the equipped stack intact until clearing the slot removes its attributes.
            stack = stack.copy();
            if (!mergeIntoPlayerInventory(stack)) return null;
        } else {
            // Vanilla's empty-slot merge branch does not validate the dedicated equipment slot.
            getSlot(0).putStack(stack.splitStack(1));
        }

        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        if (stack.stackSize == original.stackSize) return null;
        slot.onPickupFromSlot(player, stack);
        return original;
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        stigmata.closeInventory();
    }
}
