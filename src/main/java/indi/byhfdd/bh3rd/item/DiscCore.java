package indi.byhfdd.bh3rd.item;

import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import indi.byhfdd.bh3rd.music.MusicTrack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.Objects;

public class DiscCore extends Item {

    private final MusicTrack track;

    public DiscCore(String name) {
        track = Objects.requireNonNull(MusicTrack.byId(name), name);
        setUnlocalizedName(name);
        setTextureName("bh3rd:" + name);
        setCreativeTab(CreativeTabsLoader.tabFMLTutor);
        setMaxStackSize(1);
    }

    public static MusicTrack trackOf(ItemStack stack) {
        return stack != null && stack.getItem() instanceof DiscCore ? ((DiscCore) stack.getItem()).track : null;
    }
}
