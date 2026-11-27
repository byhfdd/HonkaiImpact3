package indi.byhfdd.bh3rd.music;

import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.item.DiscCore;
import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockRecordPlayer extends BlockContainer {

    public BlockRecordPlayer() {
        super(Material.iron);
        setBlockName("record_player");
        setBlockTextureName(Main.MODID + ":record_player");
        setCreativeTab(CreativeTabsLoader.tabFMLTutor);
        setHardness(2.5F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) { return new TileRecordPlayer(); }

    public static TileRecordPlayer at(World world, int x, int y, int z) {
        TileEntity tile = world.blockExists(x, y, z) ? world.getTileEntity(x, y, z) : null;
        return tile instanceof TileRecordPlayer ? (TileRecordPlayer) tile : null;
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side,
        float hitX, float hitY, float hitZ) {
        if (world.isRemote) return true;
        TileRecordPlayer tile = at(world, x, y, z);
        if (tile == null || !tile.canUse(player)) return false;
        ItemStack held = player.getHeldItem();
        if (DiscCore.trackOf(held) != null) tile.insert(player, held);
        else player.openGui(Main.instance, ContainerRecordPlayer.GUI_ID, world, x, y, z);
        return true;
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block oldBlock, int metadata) {
        if (!world.isRemote) {
            TileRecordPlayer tile = at(world, x, y, z);
            if (tile != null) tile.dropDiscs();
        }
        super.breakBlock(world, x, y, z, oldBlock, metadata);
    }
}
