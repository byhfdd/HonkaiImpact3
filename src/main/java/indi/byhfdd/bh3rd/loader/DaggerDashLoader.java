package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import indi.byhfdd.bh3rd.combat.DaggerDash;
import indi.byhfdd.bh3rd.network.DaggerDashNetwork;
import net.minecraftforge.common.MinecraftForge;

public final class DaggerDashLoader {

    private static boolean initialized;

    private DaggerDashLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        DaggerDashNetwork.init();
        DaggerDash events = new DaggerDash();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
    }
}
