package indi.byhfdd.bh3rd.network;

import static org.junit.Assert.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;

public class GreatswordSlamNetworkTest {

    @Test
    public void clientRequestCarriesOnlyAnActionAndEquipmentIdentity() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            new GreatswordSlamNetwork.ControlMessage(GreatswordSlamNetwork.RELEASE, 8, 456).toBytes(buffer);
            assertEquals(6, buffer.readableBytes());
            GreatswordSlamNetwork.ControlMessage decoded = new GreatswordSlamNetwork.ControlMessage();
            decoded.fromBytes(buffer);
            assertTrue(decoded.isValid());
            assertEquals(GreatswordSlamNetwork.RELEASE, decoded.action);
            assertEquals(8, decoded.slot);
            assertEquals(456, decoded.sequence);
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }

    @Test
    public void invalidActionsAndSlotsCannotBecomeSkillRequests() {
        assertFalse(new GreatswordSlamNetwork.ControlMessage(GreatswordSlamNetwork.IMPACT, 0, 0).isValid());
        assertFalse(new GreatswordSlamNetwork.ControlMessage((byte) -1, 0, 0).isValid());
        assertFalse(new GreatswordSlamNetwork.ControlMessage(GreatswordSlamNetwork.START, -1, 0).isValid());
        assertFalse(new GreatswordSlamNetwork.ControlMessage(GreatswordSlamNetwork.START, 9, 0).isValid());
    }

    @Test
    public void authoritativeImpactPreservesItsWorldPositionAndCastIdentity() {
        GreatswordSlamNetwork.StateMessage original = new GreatswordSlamNetwork.StateMessage();
        original.dimension = -8; original.entityId = 73; original.sequence = 20;
        original.phase = GreatswordSlamNetwork.IMPACT;
        original.skill = GreatswordSlamNetwork.LANCE;
        original.hit = false;
        original.x = 12.25; original.y = 64; original.z = -29.75; original.yaw = 137; original.cooldown = 153;
        ByteBuf buffer = Unpooled.buffer();
        try {
            original.toBytes(buffer);
            GreatswordSlamNetwork.StateMessage decoded = new GreatswordSlamNetwork.StateMessage();
            decoded.fromBytes(buffer);
            assertTrue(decoded.isValid());
            assertEquals(original.dimension, decoded.dimension);
            assertEquals(original.entityId, decoded.entityId);
            assertEquals(original.sequence, decoded.sequence);
            assertEquals(original.phase, decoded.phase);
            assertEquals(original.skill, decoded.skill);
            assertFalse(decoded.hit);
            assertEquals(original.x, decoded.x, 0);
            assertEquals(original.y, decoded.y, 0);
            assertEquals(original.z, decoded.z, 0);
            assertEquals(original.yaw, decoded.yaw, 0);
            assertEquals(original.cooldown, decoded.cooldown);
            decoded.x = Double.NaN;
            assertFalse(decoded.isValid());
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
}
