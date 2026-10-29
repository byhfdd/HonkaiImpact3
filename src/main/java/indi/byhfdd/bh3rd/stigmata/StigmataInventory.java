package indi.byhfdd.bh3rd.stigmata;

import indi.byhfdd.bh3rd.item.AccessoryCore;
import indi.byhfdd.bh3rd.network.StigmataNetwork;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.inventory.ContainerManaItem;

import java.util.function.Consumer;

/** One dedicated equipment slot, backed by an unused native ManaMetal equipment entry. */
public final class StigmataInventory implements IInventory {

    // ManaMetal 8.0.8 has 56 persisted entries and uses 0..46 for its native equipment UI.
    public static final int NATIVE_SLOT = 55;
    public static final int REQUIRED_LEVEL = 50;

    private final EntityPlayer owner;
    private ItemStack clientStack;

    private StigmataInventory(EntityPlayer player) {
        owner = player;
        if (player.worldObj.isRemote) {
            ManaMetalModRoot root = root(player);
            if (hasLayout(root)) clientStack = ItemStack.copyItemStack(root.item.items[NATIVE_SLOT]);
        }
    }

    public static IInventory get(EntityPlayer player) {
        return new StigmataInventory(player);
    }

    private static ManaMetalModRoot root(EntityPlayer player) {
        return player == null ? null : MMM.getEntityNBT(player);
    }

    static boolean supportsLayout(int inventorySize, int nativeSlotCount) {
        return inventorySize == 56 && nativeSlotCount <= NATIVE_SLOT;
    }

    private static boolean hasLayout(ManaMetalModRoot root) {
        return root != null && root.item != null
            && supportsLayout(root.item.items.length, ContainerManaItem.slots.length);
    }

    public static boolean isStigmata(ItemStack stack) {
        return stack != null && stack.getItem() instanceof AccessoryCore;
    }

    public static boolean isAvailable(EntityPlayer player) {
        ManaMetalModRoot root = root(player);
        return hasLayout(root) && (root.item.items[NATIVE_SLOT] == null || isStigmata(root.item.items[NATIVE_SLOT]));
    }

    public static boolean canEquip(EntityPlayer player, ItemStack stack) {
        if (!isStigmata(stack) || stack.stackSize != 1 || stack.getItemDamage() != 0 || !isAvailable(player)) return false;
        ManaMetalModRoot root = root(player);
        return root.carrer != null && root.carrer.getLv() >= REQUIRED_LEVEL;
    }

    /** Changes attributes exactly once, like the native equipment slots; never call updateItem as well. */
    static boolean replaceEquipped(ItemStack[] equipment, ItemStack replacement,
        Consumer<ItemStack> removeEffects, Consumer<ItemStack> addEffects) {
        ItemStack previous = equipment[NATIVE_SLOT];
        if (previous == replacement) return false;
        if (ItemStack.areItemStacksEqual(previous, replacement)) {
            equipment[NATIVE_SLOT] = replacement;
            return false;
        }
        if (previous != null) removeEffects.accept(previous.copy());
        equipment[NATIVE_SLOT] = replacement;
        if (replacement != null) addEffects.accept(replacement.copy());
        return true;
    }

    private static void synchronize(EntityPlayer player, ManaMetalModRoot root) {
        root.item.send2();
        StigmataNetwork.sync(player);
    }

    /** Right-click convenience: move one held stigmata into the dedicated slot. */
    public static boolean equipHeld(EntityPlayer player, ItemStack held) {
        if (player.worldObj.isRemote || !player.isEntityAlive() || !canEquip(player, held)) return false;
        IInventory inventory = get(player);
        if (inventory.getStackInSlot(0) != null) return false;
        inventory.setInventorySlotContents(0, held.splitStack(1));
        player.inventory.markDirty();
        return true;
    }

    /** Move saved Tattoo/equipment-backpack stigmata without reapplying an already active bonus. */
    public static void migrateLegacyEquipment(EntityPlayer player) {
        if (player.worldObj.isRemote || !player.isEntityAlive() || !isAvailable(player)) return;
        ManaMetalModRoot root = root(player);
        boolean changed = false;
        for (int index = 0; index < root.item.items.length; index++) {
            if (index == NATIVE_SLOT || !isStigmata(root.item.items[index])) continue;
            ItemStack old = root.item.items[index];
            root.item.items[index] = null;
            if (root.item.items[NATIVE_SLOT] == null && old.getItemDamage() == 0 && old.stackSize == 1) {
                // It was already worn in the old slot; moving the same object keeps its one active bonus.
                root.item.items[NATIVE_SLOT] = old;
            } else {
                root.item.disrobeItem(old.copy());
                returnToPlayer(player, old);
            }
            changed = true;
        }
        ItemStack equipped = root.item.items[NATIVE_SLOT];
        if (equipped != null && (equipped.getItemDamage() != 0 || equipped.stackSize != 1)) {
            replaceEquipped(root.item.items, null, root.item::disrobeItem, item -> root.item.wearItem(item, true));
            returnToPlayer(player, equipped);
            changed = true;
        }
        if (changed) synchronize(player, root);
    }

    private static void returnToPlayer(EntityPlayer player, ItemStack stack) {
        if (!player.inventory.addItemStackToInventory(stack) && stack.stackSize > 0) {
            EntityItem dropped = player.entityDropItem(stack, 0.0F);
            if (dropped != null) {
                dropped.func_145797_a(player.getCommandSenderName());
                dropped.delayBeforeCanPickup = 10;
            }
        }
        player.inventory.markDirty();
    }

    @Override
    public int getSizeInventory() { return 1; }

    @Override
    public ItemStack getStackInSlot(int index) {
        if (index != 0) return null;
        if (owner.worldObj.isRemote) return clientStack;
        return isAvailable(owner) ? root(owner).item.items[NATIVE_SLOT] : null;
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        ItemStack stack = getStackInSlot(index);
        if (stack == null || count <= 0) return null;
        if (stack.stackSize <= count) {
            setInventorySlotContents(index, null);
            return stack;
        }
        ItemStack removed = stack.splitStack(count);
        markDirty();
        return removed;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int index) { return null; }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        if (index != 0) return;
        if (stack != null && stack.stackSize <= 0) stack = null;
        if (owner.worldObj.isRemote) {
            clientStack = stack;
            return;
        }
        if (!isAvailable(owner) || (stack != null && (stack.stackSize != 1 || !canEquip(owner, stack)))) return;
        ManaMetalModRoot root = root(owner);
        if (replaceEquipped(root.item.items, stack, root.item::disrobeItem, item -> root.item.wearItem(item, true))) {
            synchronize(owner, root);
        }
    }

    @Override
    public String getInventoryName() { return "gui.bh3rd.stigmata.title"; }

    @Override
    public boolean hasCustomInventoryName() { return false; }

    @Override
    public int getInventoryStackLimit() { return 1; }

    @Override
    public void markDirty() {}

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return player == owner && player.isEntityAlive() && (owner.worldObj.isRemote || isAvailable(owner));
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return index == 0 && canEquip(owner, stack);
    }
}
