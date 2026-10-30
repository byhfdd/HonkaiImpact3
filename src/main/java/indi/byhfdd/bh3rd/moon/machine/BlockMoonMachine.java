package indi.byhfdd.bh3rd.moon.machine;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

public class BlockMoonMachine extends BlockContainer {

    public static final String[] NAMES = { "core", "notice", "refinery", "workshop", "vault", "recovery", "anchor",
        "monolith" };

    @SideOnly(Side.CLIENT)
    private IIcon[] fronts;
    @SideOnly(Side.CLIENT)
    private IIcon top;

    public BlockMoonMachine() {
        super(Material.iron);
        setBlockName("moonMachine");
        setCreativeTab(CreativeTabsLoader.tabFMLTutor);
        setHardness(5.0F);
        setResistance(2000.0F);
        setStepSound(soundTypeMetal);
        setHarvestLevel("pickaxe", 1);
        setLightLevel(0.35F);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileMoonMachine();
    }

    @Override
    public int damageDropped(int metadata) {
        return Math.max(0, Math.min(7, metadata));
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (!world.isRemote && world.getTileEntity(x, y, z) instanceof TileMoonMachine) {
            TileMoonMachine machine = (TileMoonMachine) world.getTileEntity(x, y, z);
            if (player.isSneaking()) machine.help(player);
            else player.openGui(Main.instance, ContainerMoonMachine.GUI_ID, world, x, y, z);
        }
        return true;
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, net.minecraft.block.Block block, int metadata) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!world.isRemote && tile instanceof TileMoonMachine) ((TileMoonMachine) tile).onRemoved();
        super.breakBlock(world, x, y, z, block, metadata);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {
        for (int i = 0; i < NAMES.length; i++) list.add(new ItemStack(item, 1, i));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon("bh3rd:moon_machine_side");
        top = register.registerIcon("bh3rd:moon_machine_top");
        fronts = new IIcon[NAMES.length];
        for (int i = 0; i < fronts.length; i++) fronts[i] = register.registerIcon("bh3rd:moon_machine_" + NAMES[i]);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int metadata) {
        if (side == 0 || side == 1) return top;
        return side == 3 ? fronts[Math.max(0, Math.min(7, metadata))] : blockIcon;
    }
}
