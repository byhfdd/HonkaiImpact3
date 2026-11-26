package indi.byhfdd.bh3rd.network;

import static org.junit.Assert.*;

import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.INetHandler;
import net.minecraft.util.IChatComponent;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Constructor;

public class StigmataNetworkTest {

    @Before
    public void clearBeforeTest() { StigmataNetwork.clearClientSync(); }

    @After
    public void clearAfterTest() { StigmataNetwork.clearClientSync(); }

    @Test
    public void emptyEquipmentPacketExplicitlyClearsTheSlotAndPreservesWorldIdentity() {
        StigmataNetwork.SlotSyncMessage original = new StigmataNetwork.SlotSyncMessage(-9, 123456, null);
        ByteBuf buffer = Unpooled.buffer();
        try {
            original.toBytes(buffer);
            StigmataNetwork.SlotSyncMessage decoded = new StigmataNetwork.SlotSyncMessage();
            decoded.fromBytes(buffer);
            assertEquals(-9, decoded.dimension);
            assertEquals(123456, decoded.entityId);
            assertNull(decoded.stack);
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void queuedSyncRetainsTheConnectionThatReceivedIt() throws ReflectiveOperationException {
        INetHandler connection = new TestConnection();
        StigmataNetwork.SlotSyncMessage message = new StigmataNetwork.SlotSyncMessage(0, 100, null);

        assertNull(new StigmataNetwork.SyncHandler().onMessage(message, context(connection, Side.CLIENT)));

        ClientPacket<StigmataNetwork.SlotSyncMessage> pending = StigmataNetwork.peekClientSync();
        assertNotNull(pending);
        assertSame(message, pending.message);
        assertSame(connection, pending.connection);
    }

    @Test
    public void staleTickSnapshotCannotDiscardANewerEquipmentSync() throws ReflectiveOperationException {
        StigmataNetwork.SyncHandler handler = new StigmataNetwork.SyncHandler();
        MessageContext context = context(new TestConnection(), Side.CLIENT);
        handler.onMessage(new StigmataNetwork.SlotSyncMessage(0, 100, null), context);
        ClientPacket<StigmataNetwork.SlotSyncMessage> previous = StigmataNetwork.peekClientSync();
        StigmataNetwork.SlotSyncMessage latest = new StigmataNetwork.SlotSyncMessage(-1, 101, null);
        handler.onMessage(latest, context);

        StigmataNetwork.discardClientSync(previous);
        ClientPacket<StigmataNetwork.SlotSyncMessage> pending = StigmataNetwork.peekClientSync();
        assertNotNull(pending);
        assertSame(latest, pending.message);
        StigmataNetwork.discardClientSync(pending);
        assertNull(StigmataNetwork.peekClientSync());
    }

    @Test
    public void equipmentSyncDeliveredToTheServerCannotChangeTheClientQueue() throws ReflectiveOperationException {
        StigmataNetwork.SlotSyncMessage message = new StigmataNetwork.SlotSyncMessage(0, 100, null);
        assertNull(new StigmataNetwork.SyncHandler().onMessage(message, context(null, Side.SERVER)));
        assertNull(StigmataNetwork.peekClientSync());
    }

    @Test
    public void openingRequestIdentifiesItsSourceWindowWithoutSupplyingEquipment() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            new StigmataNetwork.OpenMessage(73).toBytes(buffer);
            assertEquals(4, buffer.readableBytes());
            StigmataNetwork.OpenMessage decoded = new StigmataNetwork.OpenMessage();
            decoded.fromBytes(buffer);
            assertEquals(73, decoded.windowId);
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    private static MessageContext context(INetHandler connection, Side side) throws ReflectiveOperationException {
        Constructor<MessageContext> constructor = MessageContext.class
            .getDeclaredConstructor(INetHandler.class, Side.class);
        constructor.setAccessible(true);
        return constructor.newInstance(connection, side);
    }

    private static final class TestConnection implements INetHandler {
        @Override
        public void onDisconnect(IChatComponent reason) {}
        @Override
        public void onConnectionStateTransition(EnumConnectionState oldState, EnumConnectionState newState) {}
        @Override
        public void onNetworkTick() {}
    }
}
