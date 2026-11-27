package indi.byhfdd.bh3rd;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import indi.byhfdd.bh3rd.loader.ClientEffectLoader;
import indi.byhfdd.bh3rd.loader.ClientGuiLoader;
import indi.byhfdd.bh3rd.loader.ClientStigmataLoader;
import indi.byhfdd.bh3rd.loader.ClientGreatswordSlamLoader;
import indi.byhfdd.bh3rd.loader.ClientDaggerDashLoader;
import indi.byhfdd.bh3rd.loader.ClientKatanaEnchantLoader;
import indi.byhfdd.bh3rd.loader.ClientRangedSkillLoader;
import indi.byhfdd.bh3rd.loader.RendererLoader;
import indi.byhfdd.bh3rd.moon.client.MoonClient;
import indi.byhfdd.bh3rd.moon.machine.EntityMarkTwo;
import indi.byhfdd.bh3rd.moon.robot.RenderMarkTwo;
import indi.byhfdd.bh3rd.music.TileRecordPlayer;
import indi.byhfdd.bh3rd.music.client.ClientRecordPlayback;
import cpw.mods.fml.client.registry.RenderingRegistry;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        RendererLoader.init();
        ClientEffectLoader.init();
        ClientGreatswordSlamLoader.init();
        ClientKatanaEnchantLoader.init();
        ClientDaggerDashLoader.init();
        ClientRangedSkillLoader.init();
        ClientStigmataLoader.init();
        ClientRecordPlayback.init();
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        MoonClient.init();
        RenderingRegistry.registerEntityRenderingHandler(EntityMarkTwo.class, new RenderMarkTwo());
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }

    @Override
    protected void initGuiLoader() {
        ClientGuiLoader.init();
    }

    @Override
    public void onRecordPlayerChanged(TileRecordPlayer tile) {
        ClientRecordPlayback.sync(tile);
    }
}
