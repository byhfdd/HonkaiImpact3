package indi.byhfdd.bh3rd.stigmata;

import static org.junit.Assert.*;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class StigmataInventoryTest {

    @Test
    public void oneDedicatedEntryNeverReplacesTheNativeTattoo() {
        ItemStack[] equipment = new ItemStack[56];
        ItemStack tattoo = new ItemStack(new Item());
        ItemStack stigmata = new ItemStack(new Item());
        equipment[20] = tattoo;
        AtomicInteger applications = new AtomicInteger();

        assertTrue(StigmataInventory.replaceEquipped(equipment, stigmata,
            old -> fail("There was no old stigmata"), added -> applications.incrementAndGet()));

        assertSame(tattoo, equipment[20]);
        assertSame(stigmata, equipment[55]);
        assertEquals(1, applications.get());
    }

    @Test
    public void swappingRemovesOldEffectsBeforeAddingNewEffects() {
        ItemStack[] equipment = new ItemStack[56];
        ItemStack previous = tagged(new ItemStack(new Item()), "old");
        ItemStack next = tagged(new ItemStack(new Item()), "new");
        equipment[55] = previous;
        List<String> calls = new ArrayList<>();

        StigmataInventory.replaceEquipped(equipment, next, removed -> {
            assertSame(previous, equipment[55]);
            assertNotSame(previous, removed);
            calls.add(removed.getTagCompound().getString("label"));
        }, added -> {
            assertSame(next, equipment[55]);
            assertNotSame(next, added);
            calls.add(added.getTagCompound().getString("label"));
            added.getTagCompound().setString("label", "callback copy");
        });

        assertEquals(Arrays.asList("old", "new"), calls);
        assertEquals("new", next.getTagCompound().getString("label"));
    }

    @Test
    public void identicalSlotUpdatesCannotApplyTheBonusTwice() {
        ItemStack[] equipment = new ItemStack[56];
        ItemStack stack = tagged(new ItemStack(new Item()), "unchanged");
        equipment[55] = stack;

        assertFalse(StigmataInventory.replaceEquipped(equipment, stack,
            old -> fail("No removal expected"), added -> fail("No addition expected")));
        ItemStack identicalCopy = stack.copy();
        assertFalse(StigmataInventory.replaceEquipped(equipment, identicalCopy,
            old -> fail("No removal expected"), added -> fail("No addition expected")));
        assertSame(identicalCopy, equipment[55]);
    }

    @Test
    public void changedNbtReplacesItsEffectsInsteadOfKeepingTheOldBonus() {
        ItemStack[] equipment = new ItemStack[56];
        ItemStack previous = tagged(new ItemStack(new Item()), "before");
        ItemStack next = previous.copy();
        next.getTagCompound().setString("label", "after");
        equipment[55] = previous;
        AtomicInteger removals = new AtomicInteger();
        AtomicInteger additions = new AtomicInteger();

        assertTrue(StigmataInventory.replaceEquipped(equipment, next,
            old -> removals.incrementAndGet(), added -> additions.incrementAndGet()));
        assertEquals(1, removals.get());
        assertEquals(1, additions.get());
    }

    @Test
    public void unequippingRemovesTheBonusOnceIncludingAfterShiftClickEmptiesTheStack() {
        ItemStack[] equipment = new ItemStack[56];
        equipment[55] = new ItemStack(new Item(), 0);
        AtomicInteger removals = new AtomicInteger();

        assertTrue(StigmataInventory.replaceEquipped(equipment, null,
            old -> removals.incrementAndGet(), added -> fail("No item to add")));
        assertFalse(StigmataInventory.replaceEquipped(equipment, null,
            old -> fail("Already removed"), added -> fail("No item to add")));
        assertNull(equipment[55]);
        assertEquals(1, removals.get());
    }

    @Test
    public void nativeLayoutExpansionCannotSilentlyOverwriteANativeSlot() {
        assertTrue(StigmataInventory.supportsLayout(56, 47));
        assertFalse(StigmataInventory.supportsLayout(55, 47));
        assertFalse(StigmataInventory.supportsLayout(57, 47));
        assertFalse(StigmataInventory.supportsLayout(56, 56));
    }

    private static ItemStack tagged(ItemStack stack, String label) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("label", label);
        stack.setTagCompound(tag);
        return stack;
    }
}
