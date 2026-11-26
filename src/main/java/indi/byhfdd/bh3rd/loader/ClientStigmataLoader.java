package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.item.AccessoryCore;
import indi.byhfdd.bh3rd.network.ClientPacket;
import indi.byhfdd.bh3rd.network.StigmataNetwork;
import indi.byhfdd.bh3rd.stigmata.StigmataInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.client.GuiManaItem;
import project.studio.manametalmod.inventory.ContainerManaItem;

@SideOnly(Side.CLIENT)
public final class ClientStigmataLoader {

    private static final int BUTTON_ID = 0xB330;
    private static boolean initialized;

    private ClientStigmataLoader() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        ClientStigmataLoader events = new ClientStigmataLoader();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
    }

    @SubscribeEvent
    public void onEquipmentGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.gui instanceof GuiManaItem)) return;
        // Keep the button inside the native panel: GuiContainer still processes mouse clicks after button events.
        int left = (event.gui.width - 256) / 2;
        int top = (event.gui.height - 256) / 2;
        event.buttonList.add(new GuiButton(BUTTON_ID, left + 198, top + 128, 46, 20,
            I18n.format("gui.bh3rd.stigmata.button")));
    }

    @SubscribeEvent
    public void onButton(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!(event.gui instanceof GuiManaItem) || event.button.id != BUTTON_ID) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && mc.thePlayer.openContainer instanceof ContainerManaItem) {
            StigmataNetwork.requestOpen(mc.thePlayer.openContainer.windowId);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getNetHandler() == null) {
            StigmataNetwork.clearClientSync();
            return;
        }
        ClientPacket<StigmataNetwork.SlotSyncMessage> pending = StigmataNetwork.peekClientSync();
        if (pending == null) return;
        if (pending.connection != mc.getNetHandler()) {
            StigmataNetwork.discardClientSync(pending);
            return;
        }
        if (mc.thePlayer == null || mc.theWorld == null) return;
        StigmataNetwork.SlotSyncMessage message = pending.message;
        if (message.dimension != mc.thePlayer.dimension || message.entityId != mc.thePlayer.getEntityId()) return;
        ManaMetalModRoot root = MMM.getEntityNBT(mc.thePlayer);
        if (root == null || root.item == null || root.item.items.length <= StigmataInventory.NATIVE_SLOT) return;
        for (int index = 0; index < root.item.items.length; index++) {
            if (index != StigmataInventory.NATIVE_SLOT && root.item.items[index] != null
                && root.item.items[index].getItem() instanceof AccessoryCore) root.item.items[index] = null;
        }
        root.item.items[StigmataInventory.NATIVE_SLOT] = message.stack;
        StigmataNetwork.discardClientSync(pending);
    }
}
