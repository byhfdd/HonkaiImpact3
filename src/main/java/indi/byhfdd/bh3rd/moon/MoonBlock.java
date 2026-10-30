package indi.byhfdd.bh3rd.moon;

import java.util.Random;

import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.world.World;

public class MoonBlock extends Block {

    private final Item resource;

    public MoonBlock(Material material, String name, float hardness, float resistance, Item resource) {
        super(material);
        this.resource = resource;
        setBlockName(name);
        setBlockTextureName("bh3rd:" + name);
        setCreativeTab(CreativeTabsLoader.tabFMLTutor);
        setHardness(hardness);
        setResistance(resistance);
        setHarvestLevel("pickaxe", material == Material.iron ? 1 : 0);
    }

    @Override
    public Item getItemDropped(int metadata, Random random, int fortune) {
        return resource == null ? super.getItemDropped(metadata, random, fortune) : resource;
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, int x, int y, int z, int metadata) {
        super.harvestBlock(world, player, x, y, z, metadata);
        if (!world.isRemote && this == MoonContent.relicCache && world.rand.nextInt(4) == 0) {
            dropBlockAsItem(world, x, y, z, new net.minecraft.item.ItemStack(MoonContent.salvageCircuit));
        }
    }

    @Override
    protected boolean canSilkHarvest() {
        return resource == null;
    }
}
