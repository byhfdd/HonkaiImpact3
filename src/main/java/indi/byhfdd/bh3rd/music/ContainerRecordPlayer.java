package indi.byhfdd.bh3rd.music;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

public final class ContainerRecordPlayer extends Container {

    public static final int GUI_ID = 74;
    public static final int STOP = 127;
    private final EntityPlayer owner;
    private final TileRecordPlayer tile;

    public ContainerRecordPlayer(EntityPlayer owner, TileRecordPlayer tile) {
        this.owner = owner;
        this.tile = tile;
    }

    public TileRecordPlayer tile() { return tile; }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player == owner && tile.canUse(player);
    }

    @Override
    public boolean enchantItem(EntityPlayer player, int action) {
        if (player.worldObj.isRemote || player.openContainer != this || !canInteractWith(player)) return false;
        if (action == STOP) {
            tile.stop();
            return true;
        }
        return tile.play(action);
    }

    @Override
    public ItemStack slotClick(int slotId, int clickedButton, int mode, EntityPlayer player) {
        return null;
    }
}
