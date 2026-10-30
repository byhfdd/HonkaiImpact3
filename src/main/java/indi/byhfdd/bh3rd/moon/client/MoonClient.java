package indi.byhfdd.bh3rd.moon.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

/** Client-only installation; the shared provider never loads an OpenGL class on a dedicated server. */
@SideOnly(Side.CLIENT)
public final class MoonClient {

    private static final MoonSkyRenderer SKY = new MoonSkyRenderer();
    private static final IRenderHandler NO_CLOUDS = new IRenderHandler() {
        @Override
        public void render(float partialTicks, WorldClient world, Minecraft minecraft) {}
    };
    private static boolean initialized;
    private World currentWorld;

    private MoonClient() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        MoonClient handler = new MoonClient();
        FMLCommonHandler.instance().bus().register(handler);
        MinecraftForge.EVENT_BUS.register(handler);
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.world.isRemote) install(event.world);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        World world = Minecraft.getMinecraft().theWorld;
        if (world == currentWorld) return;
        currentWorld = world;
        install(world);
    }

    private static void install(World world) {
        if (world == null || world.provider.dimensionId != MoonContent.dimensionId) return;
        world.provider.setSkyRenderer(SKY);
        world.provider.setCloudRenderer(NO_CLOUDS);
    }
}
