package indi.byhfdd.bh3rd.moon.machine;

import java.util.Arrays;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.inventory.PlayerInventoryContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ICrafting;

public class ContainerMoonMachine extends PlayerInventoryContainer {

    public static final int GUI_ID = 73;
    private static final int LOAD = 2;
    private static final int LOAD_LOW = 13;
    private static final int LOAD_HIGH = 14;
    public final int[] status = new int[LOAD_LOW];
    private final int[] previous = new int[status.length];
    private final TileMoonMachine machine;
    private final EntityPlayer owner;
    private int loadLow;

    public ContainerMoonMachine(InventoryPlayer inventory, TileMoonMachine machine) {
        this.machine = machine;
        owner = inventory.player;
        status[0] = machine.type();
        status[1] = 1;
        addPlayerInventory(inventory, 43, 161, 219);
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player == owner && player.isEntityAlive() && machine.usable(player);
    }

    @Override
    public boolean enchantItem(EntityPlayer player, int action) {
        if (player.worldObj.isRemote || player.openContainer != this || !canInteractWith(player)) return false;
        if (action < 0 || action > 2) return false;
        machine.perform(player, action);
        if (player.openContainer == this) detectAndSendChanges();
        return true;
    }

    @Override
    public void addCraftingToCrafters(ICrafting listener) {
        boolean first = crafters.isEmpty();
        if (first) Arrays.fill(previous, -1);
        super.addCraftingToCrafters(listener);
        if (!first) {
            for (int i = 0; i < status.length; i++) sendStatus(listener, i, status[i]);
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (owner.worldObj.isRemote || crafters.isEmpty() || machine.isInvalid()) return;
        machine.readStatus(owner, status);
        for (int i = 0; i < status.length; i++) {
            if (status[i] == previous[i]) continue;
            for (ICrafting listener : crafters) sendStatus(listener, i, status[i]);
            previous[i] = status[i];
        }
    }

    private void sendStatus(ICrafting listener, int id, int value) {
        if (id == LOAD && value > 30000) {
            // Keep the original capped property for older clients, then send the full value in two shorts.
            listener.sendProgressBarUpdate(this, LOAD, 30000);
            listener.sendProgressBarUpdate(this, LOAD_LOW, value & 0xFFFF);
            listener.sendProgressBarUpdate(this, LOAD_HIGH, value >>> 16);
        } else {
            listener.sendProgressBarUpdate(this, id, value);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int id, int value) {
        if (id == LOAD_LOW) loadLow = value;
        else if (id == LOAD_HIGH) status[LOAD] = combineLoad(loadLow, value);
        else if (id >= 0 && id < status.length) status[id] = value;
    }

    static int combineLoad(int low, int high) {
        return (low & 0xFFFF) | (high << 16);
    }
}
