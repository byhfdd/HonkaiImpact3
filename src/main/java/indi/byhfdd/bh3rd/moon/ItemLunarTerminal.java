package indi.byhfdd.bh3rd.moon;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

public final class ItemLunarTerminal extends Item {

    public ItemLunarTerminal() {
        setUnlocalizedName("lunar_terminal");
        setTextureName("bh3rd:lunar_terminal");
        setCreativeTab(CreativeTabsLoader.tabFMLTutor);
        setMaxStackSize(1);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote && player instanceof EntityPlayerMP) {
            MoonTravel.useTerminal((EntityPlayerMP) player);
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("rawtypes")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(StatCollector.translateToLocal("item.lunar_terminal.tip"));
        lines.add(StatCollector.translateToLocal("item.lunar_terminal.tip2"));
    }
}
