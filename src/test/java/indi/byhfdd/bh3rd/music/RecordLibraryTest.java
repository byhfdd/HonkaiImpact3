package indi.byhfdd.bh3rd.music;

import indi.byhfdd.bh3rd.item.DiscCore;
import net.minecraft.item.Item;
import net.minecraft.item.ItemRecord;
import net.minecraft.item.ItemStack;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RecordLibraryTest {

    private static final DiscCore MOON_HALO = new DiscCore("MoonHalo");
    private static final DiscCore RUBIA = new DiscCore("Rubia");

    @Test
    public void oldDiscIdsResolveToNonVanillaRecordsAndStablePackPaths() {
        assertFalse(ItemRecord.class.isAssignableFrom(DiscCore.class));
        assertEquals("bh3rd:records.MoonHalo", MusicTrack.MOONHALO.sound().toString());
        assertEquals("bh3rd:textures/music/covers/moonhalo.png", MusicTrack.MOONHALO.cover().toString());
        assertEquals(MusicTrack.MOONHALO, DiscCore.trackOf(new ItemStack(MOON_HALO)));
    }

    @Test
    public void storesOneCopyOfEachTrackInInsertionOrderAndReturnsTheOriginalItemData() {
        RecordLibrary library = new RecordLibrary();
        ItemStack named = new ItemStack(MOON_HALO, 2);
        named.setStackDisplayName("First copy");
        assertTrue(library.store(named));
        assertTrue(library.store(new ItemStack(RUBIA)));
        assertFalse(library.store(new ItemStack(MOON_HALO)));
        assertFalse(library.store(new ItemStack(new Item())));
        assertEquals(2, named.stackSize);
        named.setStackDisplayName("Changed afterward");

        assertEquals(Arrays.asList(MusicTrack.MOONHALO, MusicTrack.RUBIA), library.tracks());
        List<ItemStack> recovered = library.removeAll();
        assertEquals(2, recovered.size());
        assertEquals(1, recovered.get(0).stackSize);
        assertEquals("First copy", recovered.get(0).getDisplayName());
        assertTrue(library.removeAll().isEmpty());
    }
}
