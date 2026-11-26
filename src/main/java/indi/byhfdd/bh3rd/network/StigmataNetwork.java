package indi.byhfdd.bh3rd.network;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.stigmata.ContainerStigmata;
import indi.byhfdd.bh3rd.stigmata.StigmataInventory;
import io.netty.buffer.ByteBuf;
import indi.byhfdd.bh3rd.network.ServerCommandQueue.Command;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import project.studio.manametalmod.MMM;
import project.studio.manametalmod.entity.nbt.ManaMetalModRoot;
import project.studio.manametalmod.inventory.ContainerManaItem;

import java.util.concurrent.atomic.AtomicReference;

/** Handlers queue work so windows and equipment change only on the game thread. */
public final class StigmataNetwork {

    private static final int MAX_OPEN_REQUESTS = 256;
    private static final ServerCommandQueue<EntityPlayerMP, OpenMessage> OPEN_REQUESTS =
        new ServerCommandQueue<>(MAX_OPEN_REQUESTS, 1);
    private static final AtomicReference<ClientPacket<SlotSyncMessage>> CLIENT_SYNC = new AtomicReference<>();
    private static SimpleNetworkWrapper channel;

    private StigmataNetwork() {}

    public static void init() {
        if (channel != null) return;
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("bh3rd_stigmata");
        channel.registerMessage(OpenHandler.class, OpenMessage.class, 0, Side.SERVER);
        channel.registerMessage(SyncHandler.class, SlotSyncMessage.class, 1, Side.CLIENT);
    }

    public static void requestOpen(int sourceWindowId) {
        if (channel != null) channel.sendToServer(new OpenMessage(sourceWindowId));
    }

    public static void processOpenRequests() {
        for (int count = 0; count < MAX_OPEN_REQUESTS; count++) {
            Command<EntityPlayerMP, OpenMessage> request = OPEN_REQUESTS.poll();
            if (request == null) break;
            EntityPlayerMP player = request.player;
            // Only the native equipment window may open this screen; ignore delayed requests after it closes.
            if (!ServerPlayers.isOnline(player)
                || !(player.openContainer instanceof ContainerManaItem)
                || player.openContainer.windowId != request.message.windowId
                || !player.openContainer.canInteractWith(player)) continue;
            if (player.inventory.getItemStack() != null) {
                player.addChatMessage(new ChatComponentTranslation("message.bh3rd.stigmata.cursor"));
                continue;
            }
            StigmataInventory.migrateLegacyEquipment(player);
            if (!StigmataInventory.isAvailable(player)) {
                player.addChatMessage(new ChatComponentTranslation("message.bh3rd.stigmata.unavailable"));
                continue;
            }
            sync(player);
            player.openGui(Main.instance, ContainerStigmata.GUI_ID, player.worldObj, 0, 0, 0);
        }
    }

    public static void discardOpenRequests(EntityPlayer player) {
        if (player instanceof EntityPlayerMP) OPEN_REQUESTS.discard((EntityPlayerMP) player);
    }

    public static void clearOpenRequests() { OPEN_REQUESTS.clear(); }

    public static void sync(EntityPlayer player) {
        if (channel == null || !(player instanceof EntityPlayerMP) || !StigmataInventory.isAvailable(player)) return;
        ManaMetalModRoot root = MMM.getEntityNBT(player);
        channel.sendTo(new SlotSyncMessage(player.worldObj.provider.dimensionId, player.getEntityId(),
            root.item.items[StigmataInventory.NATIVE_SLOT]), (EntityPlayerMP) player);
    }

    public static ClientPacket<SlotSyncMessage> peekClientSync() { return CLIENT_SYNC.get(); }

    public static void discardClientSync(ClientPacket<SlotSyncMessage> pending) { CLIENT_SYNC.compareAndSet(pending, null); }

    public static void clearClientSync() { CLIENT_SYNC.set(null); }

    public static final class OpenMessage implements IMessage {
        public int windowId;

        public OpenMessage() {}

        public OpenMessage(int windowId) { this.windowId = windowId; }

        @Override
        public void fromBytes(ByteBuf buffer) { windowId = buffer.readInt(); }

        @Override
        public void toBytes(ByteBuf buffer) { buffer.writeInt(windowId); }
    }

    public static final class OpenHandler implements IMessageHandler<OpenMessage, IMessage> {
        @Override
        public IMessage onMessage(OpenMessage message, MessageContext context) {
            if (context.side == Side.SERVER) {
                OPEN_REQUESTS.offer(context.getServerHandler().playerEntity, message);
            }
            return null;
        }
    }

    public static final class SlotSyncMessage implements IMessage {
        public int dimension;
        public int entityId;
        public ItemStack stack;

        public SlotSyncMessage() {}

        public SlotSyncMessage(int dimension, int entityId, ItemStack stack) {
            this.dimension = dimension;
            this.entityId = entityId;
            this.stack = ItemStack.copyItemStack(stack);
        }

        @Override
        public void fromBytes(ByteBuf buffer) {
            dimension = buffer.readInt();
            entityId = buffer.readInt();
            stack = ByteBufUtils.readItemStack(buffer);
        }

        @Override
        public void toBytes(ByteBuf buffer) {
            buffer.writeInt(dimension);
            buffer.writeInt(entityId);
            ByteBufUtils.writeItemStack(buffer, stack);
        }
    }

    public static final class SyncHandler implements IMessageHandler<SlotSyncMessage, IMessage> {
        @Override
        public IMessage onMessage(SlotSyncMessage message, MessageContext context) {
            if (context.side == Side.CLIENT) CLIENT_SYNC.set(new ClientPacket<>(message, context.netHandler));
            return null;
        }
    }
}
