package indi.byhfdd.bh3rd.music;

import indi.byhfdd.bh3rd.item.DiscCore;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class RecordLibrary {

    private final Map<MusicTrack, ItemStack> discs = new LinkedHashMap<>();

    boolean store(ItemStack stack) {
        MusicTrack track = DiscCore.trackOf(stack);
        if (track == null || stack.stackSize <= 0 || discs.containsKey(track)) return false;
        ItemStack stored = stack.copy();
        stored.stackSize = 1;
        discs.put(track, stored);
        return true;
    }

    List<MusicTrack> tracks() { return new ArrayList<>(discs.keySet()); }

    List<ItemStack> removeAll() {
        List<ItemStack> removed = new ArrayList<>(discs.values());
        discs.clear();
        return removed;
    }

    NBTTagList serialize() {
        NBTTagList items = new NBTTagList();
        for (ItemStack disc : discs.values()) items.appendTag(disc.writeToNBT(new NBTTagCompound()));
        return items;
    }

    void deserialize(NBTTagList items) {
        discs.clear();
        for (int i = 0; i < items.tagCount(); i++) {
            store(ItemStack.loadItemStackFromNBT(items.getCompoundTagAt(i)));
        }
    }
}
