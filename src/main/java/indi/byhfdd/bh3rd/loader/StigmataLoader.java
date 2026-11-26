package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import indi.byhfdd.bh3rd.network.StigmataNetwork;
import indi.byhfdd.bh3rd.stigmata.StigmataInventory;
import net.minecraftforge.common.util.FakePlayer;

public final class StigmataLoader {

    private static boolean initialized;

    private StigmataLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        StigmataNetwork.init();
        FMLCommonHandler.instance().bus().register(new StigmataLoader());
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.player.worldObj.isRemote
            && !(event.player instanceof FakePlayer)) StigmataInventory.migrateLegacyEquipment(event.player);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) StigmataNetwork.processOpenRequests();
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        StigmataInventory.migrateLegacyEquipment(event.player);
        StigmataNetwork.sync(event.player);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        StigmataNetwork.sync(event.player);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        StigmataNetwork.discardOpenRequests(event.player);
        StigmataNetwork.sync(event.player);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        StigmataNetwork.discardOpenRequests(event.player);
    }
}
