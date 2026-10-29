package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.network.IGuiHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.shop.ContainerCrystalShop;
import indi.byhfdd.bh3rd.stigmata.ContainerStigmata;
import indi.byhfdd.bh3rd.stigmata.StigmataInventory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

public class GuiLoader implements IGuiHandler {

    public static void init() {
        NetworkRegistry.INSTANCE.registerGuiHandler(Main.instance, new GuiLoader());
    }

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == ContainerStigmata.GUI_ID && StigmataInventory.isAvailable(player)) return new ContainerStigmata(player);
        if (id == ContainerCrystalShop.GUI_ID && world.getBlock(x, y, z) == BlockLoader.CrystalShop) {
            return new ContainerCrystalShop(player, world, x, y, z);
        }
        return null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return null;
    }
}
