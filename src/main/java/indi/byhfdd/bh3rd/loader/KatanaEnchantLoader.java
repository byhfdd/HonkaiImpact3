package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.EntityRegistry;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.combat.EntityKatanaSlash;
import indi.byhfdd.bh3rd.combat.KatanaEnchant;
import indi.byhfdd.bh3rd.network.KatanaEnchantNetwork;
import net.minecraftforge.common.MinecraftForge;

public final class KatanaEnchantLoader {
    private static boolean initialized;
    private KatanaEnchantLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        KatanaEnchantNetwork.init();
        EntityRegistry.registerModEntity(EntityKatanaSlash.class, "KatanaSlash", 72, Main.instance, 64, 1, true);
        KatanaEnchant events = new KatanaEnchant();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
    }
}
