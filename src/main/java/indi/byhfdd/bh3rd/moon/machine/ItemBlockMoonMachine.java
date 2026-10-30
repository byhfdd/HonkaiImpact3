package indi.byhfdd.bh3rd.moon.machine;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public class ItemBlockMoonMachine extends ItemBlock {

    public ItemBlockMoonMachine(Block block) {
        super(block);
        setHasSubtypes(true);
        setMaxDamage(0);
    }

    @Override
    public int getMetadata(int damage) {
        return Math.max(0, Math.min(7, damage));
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return "tile.moonMachine." + BlockMoonMachine.NAMES[getMetadata(stack.getItemDamage())];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(StatCollector.translateToLocal("moon.machine.tooltip"));
    }
}
