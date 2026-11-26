package indi.byhfdd.bh3rd.network;

import static org.junit.Assert.*;

import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.INetHandler;
import net.minecraft.util.IChatComponent;
import indi.byhfdd.bh3rd.combat.KatanaEnchantSequence;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Constructor;

public class KatanaEnchantNetworkTest {

    @Before
    public void clearBeforeTest() { KatanaEnchantNetwork.clearStates(); }
    @After
    public void clearAfterTest() { KatanaEnchantNetwork.clearStates(); }

    @Test
    public void aClickCanSupplyOnlyItsActionAndCurrentHotbarSlot() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            new KatanaEnchantNetwork.ControlMessage(KatanaEnchantNetwork.SHOOT, 8).toBytes(buffer);
            assertEquals(2, buffer.readableBytes());
            KatanaEnchantNetwork.ControlMessage decoded = new KatanaEnchantNetwork.ControlMessage();
            decoded.fromBytes(buffer);
            assertTrue(decoded.isValid());
            assertEquals(KatanaEnchantNetwork.SHOOT, decoded.action);
            assertEquals(8, decoded.slot);
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }

    @Test
    public void invalidActionsAndNonHotbarSlotsCannotRequestAProjectile() {
        assertFalse(new KatanaEnchantNetwork.ControlMessage((byte) -1, 0).isValid());
        assertFalse(new KatanaEnchantNetwork.ControlMessage((byte) 2, 0).isValid());
        assertFalse(new KatanaEnchantNetwork.ControlMessage(KatanaEnchantNetwork.SHOOT, -1).isValid());
        assertFalse(new KatanaEnchantNetwork.ControlMessage(KatanaEnchantNetwork.SHOOT, 9).isValid());
    }

    @Test
    public void aDisabledModeReceiptExplicitlyClearsTheStateAndPreservesItsIdentity() {
        KatanaEnchantNetwork.StateMessage original = new KatanaEnchantNetwork.StateMessage();
        original.dimension = -9; original.entityId = 123; original.slot = 8; original.enabled = false;
        original.pulse = true; original.style = 3;
        original.cooldownTicks = 211;
        ByteBuf buffer = Unpooled.buffer();
        try {
            original.toBytes(buffer);
            KatanaEnchantNetwork.StateMessage decoded = new KatanaEnchantNetwork.StateMessage();
            decoded.fromBytes(buffer);
            assertTrue(decoded.isValid());
            assertEquals(-9, decoded.dimension);
            assertEquals(123, decoded.entityId);
            assertEquals(8, decoded.slot);
            assertFalse(decoded.enabled);
            assertTrue(decoded.pulse);
            assertEquals(3, decoded.style);
            assertEquals(0, decoded.activeTicks);
            assertEquals(211, decoded.cooldownTicks);
            assertEquals(0, buffer.readableBytes());
            decoded.style = 4;
            assertFalse(decoded.isValid());
        } finally { buffer.release(); }
    }

    @Test
    public void stateReceiptsRetainTheirReceivingConnectionAndOnlyQueueOnTheClient() throws ReflectiveOperationException {
        INetHandler connection = new TestConnection();
        KatanaEnchantNetwork.StateMessage message = new KatanaEnchantNetwork.StateMessage();
        message.entityId = 1; message.slot = 0; message.enabled = true;
        message.activeTicks = 17;
        KatanaEnchantNetwork.StateHandler handler = new KatanaEnchantNetwork.StateHandler();
        assertNull(handler.onMessage(message, context(connection, Side.SERVER)));
        assertNull(KatanaEnchantNetwork.pollState());
        assertNull(handler.onMessage(message, context(connection, Side.CLIENT)));
        ClientPacket<KatanaEnchantNetwork.StateMessage> pending = KatanaEnchantNetwork.pollState();
        assertSame(message, pending.message);
        assertSame(connection, pending.connection);
        assertNull(KatanaEnchantNetwork.pollState());
    }

    @Test
    public void invalidModeReceiptsNeverReachTheGameThread() throws ReflectiveOperationException {
        KatanaEnchantNetwork.StateMessage message = new KatanaEnchantNetwork.StateMessage();
        message.entityId = -1;
        new KatanaEnchantNetwork.StateHandler().onMessage(message, context(null, Side.CLIENT));
        assertNull(KatanaEnchantNetwork.pollState());
    }

    @Test
    public void pulsesAndLateTrackingReceiptsPreserveRemainingTimeInsteadOfStartingANewWindow() {
        KatanaEnchantNetwork.StateMessage original = new KatanaEnchantNetwork.StateMessage();
        original.entityId = 10;
        original.enabled = true;
        original.pulse = true;
        original.activeTicks = 7;
        ByteBuf buffer = Unpooled.buffer();
        try {
            original.toBytes(buffer);
            KatanaEnchantNetwork.StateMessage decoded = new KatanaEnchantNetwork.StateMessage();
            decoded.fromBytes(buffer);
            assertTrue(decoded.isValid());
            assertTrue(decoded.enabled);
            assertEquals(7, decoded.activeTicks);
            assertEquals(0, decoded.cooldownTicks);
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }

    @Test
    public void invalidOrContradictoryTimersCannotKeepEnchantmentActive() {
        KatanaEnchantNetwork.StateMessage message = new KatanaEnchantNetwork.StateMessage();
        message.entityId = 1;
        message.enabled = true;
        assertFalse(message.isValid());
        message.activeTicks = KatanaEnchantSequence.ACTIVE_TICKS + 1;
        assertFalse(message.isValid());
        message.activeTicks = 1;
        assertTrue(message.isValid());
        message.cooldownTicks = 1;
        assertFalse(message.isValid());
        message.enabled = false;
        assertFalse(message.isValid());
        message.activeTicks = 0;
        assertTrue(message.isValid());
        message.cooldownTicks = KatanaEnchantSequence.COOLDOWN_TICKS + 1;
        assertFalse(message.isValid());
        message.cooldownTicks = -1;
        assertFalse(message.isValid());
    }

    private static MessageContext context(INetHandler connection, Side side) throws ReflectiveOperationException {
        Constructor<MessageContext> constructor = MessageContext.class.getDeclaredConstructor(INetHandler.class, Side.class);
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
