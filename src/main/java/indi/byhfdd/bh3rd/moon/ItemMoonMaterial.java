package indi.byhfdd.bh3rd.moon;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public class ItemMoonMaterial extends Item {

    private final String name;

    public ItemMoonMaterial(String name) {
        this.name = name;
        setUnlocalizedName(name);
        setTextureName("bh3rd:" + name);
        setCreativeTab(CreativeTabsLoader.tabFMLTutor);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("rawtypes")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(StatCollector.translateToLocal("item." + name + ".tip"));
    }
}
