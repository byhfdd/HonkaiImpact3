package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import indi.byhfdd.bh3rd.combat.GreatswordSlam;
import indi.byhfdd.bh3rd.network.GreatswordSlamNetwork;
import net.minecraftforge.common.MinecraftForge;

public final class GreatswordSlamLoader {
    private static boolean initialized;
    private GreatswordSlamLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        GreatswordSlamNetwork.init();
        GreatswordSlam events = new GreatswordSlam();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
    }
}
