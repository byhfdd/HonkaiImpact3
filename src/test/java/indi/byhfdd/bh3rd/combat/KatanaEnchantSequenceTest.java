package indi.byhfdd.bh3rd.combat;

import static org.junit.Assert.*;
import org.junit.Test;

public class KatanaEnchantSequenceTest {

    @Test
    public void firingWindowEndsExactlyAtTenSecondsBeforeAnyFurtherShotCanBeAccepted() {
        KatanaEnchantSequence sequence = new KatanaEnchantSequence();
        assertTrue(sequence.activate(100));
        assertEquals(200, sequence.activeTicks(100));
        assertTrue(sequence.isActive(299));
        assertEquals(1, sequence.activeTicks(299));
        assertFalse(sequence.isActive(300));
        assertEquals(0, sequence.activeTicks(300));
        assertEquals(300, sequence.cooldownTicks(300));
        assertFalse(sequence.activate(300));
    }

    @Test
    public void normalExpiryRequiresFifteenMoreSecondsBeforeTheNextWindow() {
        KatanaEnchantSequence sequence = new KatanaEnchantSequence();
        assertTrue(sequence.activate(100));
        assertFalse(sequence.isActive(300));
        assertFalse(sequence.activate(599));
        assertEquals(1, sequence.cooldownTicks(599));
        assertTrue(sequence.activate(600));
        assertEquals(200, sequence.activeTicks(600));
    }

    @Test
    public void repeatingActivationOrReadingStateNeverRefreshesAnExistingWindow() {
        KatanaEnchantSequence sequence = new KatanaEnchantSequence();
        assertTrue(sequence.activate(100));
        for (int now = 101; now < 300; now++) {
            assertFalse(sequence.activate(now));
            assertEquals(300 - now, sequence.activeTicks(now));
            assertEquals(0, sequence.cooldownTicks(now));
        }
        assertFalse(sequence.isActive(300));
    }

    @Test
    public void togglingOffChangingWeaponOrDisconnectingStartsTheSamePlayerCooldown() {
        KatanaEnchantSequence sequence = new KatanaEnchantSequence();
        assertTrue(sequence.activate(100));
        sequence.finish(150);
        assertFalse(sequence.isActive(150));
        assertEquals(300, sequence.cooldownTicks(150));
        assertFalse(sequence.activate(151));
        assertFalse(sequence.activate(449));
        assertTrue(sequence.activate(450));
    }

    @Test
    public void repeatedCancelOrFailedActivationDoesNotMoveTheRecoveryDeadline() {
        KatanaEnchantSequence sequence = new KatanaEnchantSequence();
        assertTrue(sequence.activate(100));
        sequence.finish(150);
        for (int now = 151; now < 450; now++) {
            sequence.finish(now);
            assertFalse(sequence.activate(now));
            assertEquals(450 - now, sequence.cooldownTicks(now));
        }
        assertTrue(sequence.isReady(450));
    }

    @Test
    public void lateExpiryObservationDoesNotRestartCooldownWhenThePlayerReturns() {
        KatanaEnchantSequence sequence = new KatanaEnchantSequence();
        assertTrue(sequence.activate(100));
        sequence.finish(400);
        assertEquals(200, sequence.cooldownTicks(400));
        assertFalse(sequence.activate(599));
        assertTrue(sequence.isReady(600));
        assertEquals(0, sequence.cooldownTicks(50000));
        assertTrue(sequence.activate(50000));
    }
}
